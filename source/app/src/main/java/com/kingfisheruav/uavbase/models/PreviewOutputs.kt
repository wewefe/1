package com.kingfisheruav.uavbase.models

import android.os.SystemClock
import android.view.Surface
import com.kingfisheruav.uavbase.BuildConfig
import com.kingfisheruav.uavbase.repository.StreamRepository
import com.kingfisheruav.uavbase.repository.PilotVideoSubscription
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.PreviewFault
import com.kingfisheruav.uavbase.utils.PreviewHealth
import com.kingfisheruav.uavbase.utils.PreviewRecovery
import com.kingfisheruav.uavbase.utils.PreviewAction
import com.kingfisheruav.uavbase.utils.VideoProblem
import com.kingfisheruav.uavbase.utils.KeyFrameLimiter
import dji.open.pilot.client.manager.remotecontrol.RemoteControlManager
import dji.v5.common.callback.CommonCallbacks.CompletionCallback
import dji.v5.common.error.IDJIError
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.v5.manager.datacenter.MediaDataCenter
import dji.v5.manager.interfaces.ICameraStreamManager.ScaleType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Main-thread owner of this page's SDK output targets. Other SDK consumers keep their subscriptions. */
internal data class PreviewNotice(val problem: VideoProblem, val needsOperator: Boolean)

internal class PreviewOutputs(private val streams: StreamRepository, private val scope: CoroutineScope,
                             private val diagnostics: PreviewIncidentLog,
                             private val primary: () -> ComponentIndexType?,
                             private val preferred: () -> ComponentIndexType?,
                             private val payloadName: () -> String?) {
    private companion object { val keyFrames = KeyFrameLimiter() }
    private class CameraRecovery(now: Long) {
        val clock = PreviewRecovery(now)
        var request: VideoProblem? = null
        var allowPilotSwitch = false
        var recovering = false
        var nextSample = now
        var lastProblem: VideoProblem? = null
    }
    private val cameras = mutableMapOf<ComponentIndexType, CameraRecovery>()
    private var recoverySession = 0L
    private var expectedPayload = false
    private var payloadAircraft = ""
    private var knownChannels = emptyMap<ComponentIndexType?, Int?>()
    private var enabledAtSnapshot: Map<ComponentIndexType, Boolean>? = null
    private val _notices = MutableStateFlow<Map<ComponentIndexType, PreviewNotice>>(emptyMap())
    val notices = _notices.asStateFlow()
    private fun enhanced(camera: ComponentIndexType?) = diagnostics.policy.value.manages(streams.productType.value, camera)
    private data class Output(val index: ComponentIndexType, val surface: Surface, val size: Pair<Int, Int>,
                              val scale: ScaleType) {
        @Volatile var attached = false
        @Volatile var binding = 0L
        var health = PreviewHealth(SystemClock.elapsedRealtime())
        var frames = 0
        var started = SystemClock.elapsedRealtime()
        var nextSample = started + 5000L
        var pilotSubscriptionReplayed = false
    }

    private val outputs = mutableMapOf<Surface, Output>()
    private val _faults = MutableStateFlow<Map<ComponentIndexType, PreviewFault>>(emptyMap())
    val faults = _faults.asStateFlow()
    private val foreground = MutableStateFlow(0L)
    private var nextForeground = 0L
    @Volatile private var observedForeground = 0L
    private val manualRetries = mutableSetOf<ComponentIndexType>()
    @Volatile private var session = 0L
    private val manager get() = MediaDataCenter.getInstance().cameraStreamManager

    fun put(index: ComponentIndexType, surface: Surface, size: Pair<Int, Int>, scale: ScaleType) {
        val next = Output(index, surface, size, scale)
        if (outputs[surface] == next) return
        remove(surface)
        outputs[surface] = next
        cameras[index]?.clock?.newWindow(SystemClock.elapsedRealtime())
        attach(next)
    }

    fun remove(surface: Surface) {
        outputs.remove(surface)?.let {
            detach(it)
            cameras[it.index]?.request = null
            _faults.value = _faults.value - it.index
        }
    }

    fun frame(surface: Surface) {
        val output = outputs[surface] ?: return
        if (!output.attached) return
        val now = SystemClock.elapsedRealtime()
        output.health.frame(now)
        if (enhanced(output.index) && isCurrent(session)) {
            cameras[output.index]?.clock?.let { clock ->
                val incident = clock.incidentAt
                clock.frame(now)
                if (incident >= 0 && clock.problem == null) {
                    _notices.value = _notices.value - output.index
                    diagnostics.record("session=$session camera=${output.index} incident=$incident recoveredMs=${now - incident}")
                }
            }
        }
        output.frames++
        if (output.frames == 3) {
            AppLog.i("PreviewOutputs", "rendered session=$session camera=${output.index} latencyMs=${now - output.started}")
        }
    }

    init {
        scope.launch {
            combine(foreground, streams.videoSession) { visible, id -> if (visible != 0L) visible to id else 0L to 0L }
                .distinctUntilChanged().collectLatest { (visible, current) ->
                observedForeground = visible
                session = current
                if (current == 0L) return@collectLatest
                if (recoverySession != current) {
                    recoverySession = current
                    cameras.clear()
                    enabledAtSnapshot = null
                    knownChannels = emptyMap()
                }
                cameras.values.forEach { it.clock.newWindow(SystemClock.elapsedRealtime()) }
                try {
                    outputs.values.forEach { restartClockAndAttach(it) }
                    while (true) {
                        delay(500)
                        checkOutputs(current)
                    }
                } finally {
                    session = 0L
                    outputs.values.forEach(::detach)
                    _faults.value = emptyMap()
                    _notices.value = emptyMap()
                    cameras.values.forEach { it.request = null }
                    manualRetries.clear()
                }
            }
        }
    }

    fun resume() {
        if (foreground.value == 0L) foreground.value = ++nextForeground
    }

    fun pause() {
        foreground.value = 0L
    }

    fun retry(index: ComponentIndexType, allowPilotSwitch: Boolean) {
        if (enhanced(index)) {
            val state = cameras[index] ?: return
            val notice = _notices.value[index] ?: return
            if (!state.recovering && isCurrent(recoverySession) && state.clock.ready(SystemClock.elapsedRealtime(), manual = true)) {
                state.request = notice.problem
                state.allowPilotSwitch = allowPilotSwitch && notice.problem == VideoProblem.STREAM_DISABLED && primary() == index
            }
            return
        }
        outputs.values.filter { it.index == index }.forEach {
            it.health = PreviewHealth(SystemClock.elapsedRealtime() - 5000L)
        }
        manualRetries.add(index)
    }

    private fun restartClockAndAttach(output: Output) {
        output.started = SystemClock.elapsedRealtime()
        output.frames = 0
        output.nextSample = output.started + 5000L
        output.health = PreviewHealth(output.started)
        output.pilotSubscriptionReplayed = false
        attach(output)
    }

    private fun attach(output: Output) {
        if (output.attached || !isCurrent(session) ||
            !output.surface.isValid || output.size.first <= 0 || output.size.second <= 0) return
        manager.putCameraStreamSurface(output.index, output.surface, output.size.first, output.size.second, output.scale)
        output.binding++
        output.attached = true
        AppLog.i("PreviewOutputs", "attach session=$session camera=${output.index} surface=${System.identityHashCode(output.surface)}")
    }

    private fun detach(output: Output) {
        if (!output.attached) return
        output.attached = false
        output.binding++
        manager.removeCameraStreamSurface(output.surface)
    }

    private fun isCurrent(current: Long) =
        current != 0L && session == current && observedForeground != 0L &&
            observedForeground == foreground.value && streams.videoSession.value == current

    private suspend fun refreshChannels(current: Long) {
        val enabled = streams.streamEnabled.value
        val channels = withContext(Dispatchers.IO) {
            try { PilotVideoSubscription.sources().toMap() } catch (_: RuntimeException) { emptyMap() }
        }
        if (isCurrent(current)) {
            knownChannels = channels
            enabledAtSnapshot = enabled
        }
    }

    private fun sourceProblem(camera: ComponentIndexType): VideoProblem? = when {
        camera !in streams.previewCameras.value -> VideoProblem.MISSING_SOURCE
        streams.streamEnabled.value[camera] != true -> VideoProblem.STREAM_DISABLED
        else -> null
    }

    private suspend fun checkRecovery(current: Long) {
        val port = ComponentIndexType.PORT_1
        if (!enhanced(port)) {
            cameras.clear()
            _notices.value = emptyMap()
            return
        }
        if (enabledAtSnapshot != streams.streamEnabled.value) refreshChannels(current)
        val identity = streams.aircraftIdentity
        if (identity.isNotBlank() && identity != payloadAircraft) {
            expectedPayload = false
            payloadAircraft = identity
        }
        val name = payloadName()?.takeIf { it.isNotBlank() && it != "null" && it != "PAYLOAD" }
        if (name != null) expectedPayload = name.contains("BL-CH4", ignoreCase = true)
        else if (port == primary() && port in streams.previewCameras.value) expectedPayload = true
        val selected = preferred()
        val expectPort = selected == port || (selected == null && expectedPayload)
        val bound = outputs.values.filter { it.surface.isValid && enhanced(it.index) }.associateBy { it.index }
        val targets = bound.keys.toMutableSet()
        if (expectPort && port !in streams.previewCameras.value) targets.add(port)
        val problems = mutableMapOf<ComponentIndexType, PreviewNotice>()
        for (camera in targets) {
            if (!isCurrent(current)) return
            val output = bound[camera]
            if (output != null && outputs[output.surface] !== output) continue
            val now = SystemClock.elapsedRealtime()
            val state = cameras.getOrPut(camera) { CameraRecovery(now) }
            val packet = streams.lastPacketMs(camera)
            val fault = state.clock.observe(now, packet, sourceProblem(camera))
            val id = "session=$current camera=$camera incident=${state.clock.incidentAt}"
            if (state.lastProblem != fault || now >= state.nextSample) {
                val age = if (packet > 0) now - packet else -1
                diagnostics.record("$id status=$fault selected=${primary()} preferred=$selected " +
                    "available=${streams.previewCameras.value} enabled=${streams.streamEnabled.value} " +
                    "channel=${knownChannels[camera]} packets=${streams.previewPacketCount(camera)} " +
                    "packetAgeMs=$age frameAgeMs=${state.clock.frameAge(now)} frames=${output?.frames ?: 0} aircraftFw=${streams.aircraftFirmware}")
                if (output != null) AppLog.i("PreviewOutputs", "sample session=$current camera=$camera " +
                    "frames=${output.frames} packetAgeMs=$age")
                state.nextSample = now + 5000
                state.lastProblem = fault
            }
            if (fault == null) {
                state.request = null
                continue
            }
            problems[camera] = PreviewNotice(fault, state.clock.needsOperator(now))
            val manual = state.request == fault
            if ((manual || diagnostics.policy.value.automatic) && state.clock.ready(now, manual)) {
                state.recovering = true
                try {
                    attemptRecovery(current, camera, output, state, fault, manual, id)
                } finally {
                    state.recovering = false
                }
            }
        }
        if (isCurrent(current)) _notices.value = problems.filter { (camera, notice) ->
            cameras[camera]?.clock?.problem == notice.problem
        }
    }

    private suspend fun attemptRecovery(current: Long, camera: ComponentIndexType, output: Output?,
                                        state: CameraRecovery, fault: VideoProblem, manual: Boolean, id: String) {
        val action = state.clock.action() ?: return
        val switchPilot = manual && state.allowPilotSwitch
        state.request = null
        val binding = output?.binding
        var charged = false
        val result = try {
            refreshChannels(current)
            if (!isCurrent(current) || !enhanced(camera)) return
            val identifiedPortHasChannel = knownChannels[ComponentIndexType.PORT_1] != null &&
                payloadName()?.contains("BL-CH4", ignoreCase = true) == true
            withContext(Dispatchers.IO) { streams.refreshPreviewSources(current, camera, identifiedPortHasChannel) }
            if (!isCurrent(current) || !enhanced(camera) || (!manual && !diagnostics.policy.value.automatic)) return
            if (output != null && (outputs[output.surface] !== output || !output.surface.isValid || output.binding != binding)) return
            val fresh = sourceProblem(camera)
            val checkedAt = SystemClock.elapsedRealtime()
            if (state.clock.observe(checkedAt, streams.lastPacketMs(camera), fresh) != fault ||
                !state.clock.ready(checkedAt, manual)) return
            if ((fault == VideoProblem.MISSING_SOURCE || fault == VideoProblem.STREAM_DISABLED) && fresh != fault) return
            if (action != PreviewAction.REFRESH && output == null) return
            if (action == PreviewAction.KEY_FRAME && output?.attached == true && !keyFrames.acquire(checkedAt)) {
                if (manual) state.request = fault
                return
            }
            val previouslySubscribed = state.clock.triedPublicSubscription()
            state.clock.acted(checkedAt, manual, action)
            charged = true
            diagnostics.record("$id start=$action manual=$manual attempts=${state.clock.attempts}")

            when {
                action == PreviewAction.REFRESH -> "refresh_sources"
                output == null -> return
                !output.attached -> { attach(output); "attach_surface" }
                action == PreviewAction.ENABLE -> enablePreview(current, output, manual, switchPilot, id)
                action == PreviewAction.KEY_FRAME -> "request_keyframe accepted=${manager.requestKeyFrame(camera)}"
                action == PreviewAction.REBIND -> { rebind(current, output, false); "rebind_surface" }
                else -> {
                    val skipReplay = when {
                        !previouslySubscribed -> "public_first"
                        !diagnostics.policy.value.pilotReplay -> "compatibility_disabled"
                        knownChannels[camera] == null -> "unknown_channel"
                        !streams.canChangePilotSubscription(current, camera) -> "version_or_consumer_guard"
                        else -> null
                    }
                    val restored = if (skipReplay == null) withContext(Dispatchers.IO) {
                        PilotVideoSubscription.restore(setOf(camera), exclusive = true,
                            checkConsumers = { streams.canChangePilotSubscription(current, camera) }) {
                            isCurrent(current) && output.attached && output.binding == binding &&
                                enhanced(camera) && (manual || diagnostics.policy.value.automatic) &&
                                diagnostics.policy.value.pilotReplay && !streams.isLiving.value
                        }
                    } else emptySet()
                    if (isCurrent(current) && enhanced(camera) && (manual || diagnostics.policy.value.automatic) &&
                        outputs[output.surface] === output && output.binding == binding &&
                        !state.clock.recentFrame(SystemClock.elapsedRealtime())) {
                        rebind(current, output, true, surface = camera !in restored)
                    }
                    "resubscribe route=${skipReplay ?: "exclusive_channel"} pilotReplayed=${camera in restored}"
                }
            }
        } catch (error: RuntimeException) {
            if (error is kotlinx.coroutines.CancellationException) throw error
            if (!charged && isCurrent(current)) state.clock.acted(SystemClock.elapsedRealtime(), manual, action)
            "failed=${error.javaClass.simpleName}"
        }
        diagnostics.record("$id action=$result manual=$manual attempts=${state.clock.attempts}")
    }

    private fun enablePreview(current: Long, output: Output, manual: Boolean, switchPilot: Boolean, id: String): String {
        val camera = output.index
        if ((!manual && primary() != camera) ||
            streams.isLiving.value || MediaDataCenter.getInstance().liveStreamManager.isStreaming)
            return "waiting_for_enabled_source"
        manager.enableStream(camera, true)
        if (switchPilot && camera == ComponentIndexType.PORT_1 && primary() == camera) requestPilotView(current, output, id)
        return "enable_stream"
    }

    private fun requestPilotView(current: Long, output: Output, id: String) {
        if (!isCurrent(current) || primary() != output.index || outputs[output.surface] !== output) return
        val binding = output.binding
        fun report(result: String) {
            if (isCurrent(current) && output.attached && output.binding == binding)
                diagnostics.record("$id pilot_view=$result")
        }
        RemoteControlManager.getInstance().switchToPrimaryCameraView(output.index, object : CompletionCallback {
            override fun onSuccess() { report("accepted") }
            override fun onFailure(error: IDJIError) { report(error.errorCode().toString()) }
        })
    }

    private suspend fun rebind(current: Long, output: Output, probe: Boolean, surface: Boolean = true) {
        if (!isCurrent(current) || outputs[output.surface] !== output) return
        val target = setOf(output.index)
        try {
            if (surface) detach(output)
            if (probe) streams.pausePreviewProbes(current, target)
            delay(400)
        } finally {
            try {
                if (probe) streams.resumePreviewProbes(current, target)
            } finally {
                if (surface && isCurrent(current) && outputs[output.surface] === output) attach(output)
            }
        }
    }

    private suspend fun checkOutputs(current: Long) {
        checkRecovery(current)
        if (!isCurrent(current)) return
        val now = SystemClock.elapsedRealtime()
        val problems = mutableMapOf<ComponentIndexType, PreviewFault>()
        val retry = mutableListOf<Output>()
        for (output in outputs.values) {
            // Assist video has no packet probe and retains its existing aircraft-specific handling.
            if (output.index == ComponentIndexType.VISION_ASSIST || enhanced(output.index)) continue
            if (!output.attached || !output.surface.isValid || streams.streamEnabled.value[output.index] != true) continue
            val packet = streams.lastPacketMs(output.index)
            if (now >= output.nextSample) {
                AppLog.i("PreviewOutputs", "sample session=$current camera=${output.index} frames=${output.frames} packetAgeMs=${if (packet > 0) now - packet else -1}")
                output.nextSample = now + 5000L
            }
            val fault = output.health.fault(now, packet) ?: continue
            problems[output.index] = if (fault == PreviewFault.NO_PACKETS &&
                output.pilotSubscriptionReplayed && output.health.attempts >= 2) PreviewFault.CHECK_PILOT else fault
            val manual = manualRetries.remove(output.index)
            if ((BuildConfig.PREVIEW_AUTO_RECOVERY || manual) && output.health.attempts < 2) {
                retry.add(output)
            }
        }
        _faults.value = problems
        if (retry.isEmpty()) return
        val noPackets = retry.filter { problems[it.index] == PreviewFault.NO_PACKETS }.map { it.index }.toSet()
        val replayed = if (noPackets.isEmpty()) emptySet() else withContext(Dispatchers.IO) {
            if (diagnostics.policy.value.pilotReplay && streams.canReplayPilotVideo(current))
                PilotVideoSubscription.restore(noPackets) else emptySet()
        }
        if (!isCurrent(current)) return
        val rebind = mutableListOf<Output>()
        retry.filter { outputs[it.surface] === it && it.attached }.forEach {
            AppLog.i("PreviewOutputs", "retry session=$current camera=${it.index} fault=${problems[it.index]} attempt=${it.health.attempts + 1}")
            it.health.retry(now)
            if (it.index in replayed) it.pilotSubscriptionReplayed = true
            if (it.index !in replayed || it.health.attempts > 1) {
                detach(it)
                rebind.add(it)
            }
        }
        // Listeners registered during Pilot startup can miss packets even after the surface starts
        // rendering. Re-register our packet probes once the remote subscription has been restored.
        val probes = noPackets.intersect(replayed + rebind.map { it.index })
        if (rebind.isEmpty() && probes.isEmpty()) return
        streams.pausePreviewProbes(current, probes)
        try {
            // The SDK asynchronously removes its last output. An immediate add can coalesce with the remove.
            delay(400)
        } finally {
            streams.resumePreviewProbes(current, probes)
        }
        rebind.filter { outputs[it.surface] === it }.forEach(::attach)
    }
}
