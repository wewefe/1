package com.kingfisheruav.uavbase.services

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.kingfisheruav.uavbase.repository.FlightRepository
import com.kingfisheruav.uavbase.repository.LiveDjiFrameRepository
import com.kingfisheruav.uavbase.repository.StreamRepository
import com.kingfisheruav.uavbase.utils.AppLog
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.v5.common.callback.CommonCallbacks
import dji.v5.common.error.IDJIError
import dji.v5.manager.datacenter.livestream.LiveStreamManager
import dji.v5.manager.datacenter.livestream.LiveStreamSettings
import dji.v5.manager.datacenter.livestream.LiveStreamType
import dji.v5.manager.datacenter.livestream.StreamQuality
import dji.v5.manager.datacenter.livestream.settings.RtmpSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.eclipse.paho.client.mqttv3.MqttMessage
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Coordinates the zk live-stream handshake independently of Activity/UI lifetime. */
@Singleton
class ZkLiveStreamCoordinator @Inject constructor(
    private val mqttManager: MqttManager,
    private val liveDjiFrameRepository: LiveDjiFrameRepository,
    private val flightRepository: FlightRepository,
    private val streamRepository: StreamRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val pendingStarts = ConcurrentHashMap<String, StartRequest>()
    private val pendingTimeoutJobs = ConcurrentHashMap<String, Job>()
    private val operationMutex = Mutex()
    private val remoteStartLock = Any()
    private var activeRemoteStart: RemoteStartBatch? = null
    private var lastRemoteStartResult: RemoteStartResult? = null
    @Volatile
    private var currentLiveUrl: String = ""
    @Volatile
    private var currentProvider: String = PROVIDER_RTMP
    @Volatile
    private var currentCameraIndex: ComponentIndexType? = null
    @Volatile
    private var currentQuality: Int = 0
    private val _liveStreamQuality = MutableStateFlow(LiveStreamManager.getInstance().liveStreamQuality)
    /** Shared source of truth for cloud commands and the RC live-stream component. */
    val liveStreamQuality: StateFlow<StreamQuality> = _liveStreamQuality.asStateFlow()
    @Volatile
    private var isLiveStreaming = false
    @Volatile
    private var shuttingDown = false

    private companion object {
        private const val TAG = "ZkLiveStreamCoordinator"
        private const val START_REQUEST_TIMEOUT_MS = 30_000L
        private const val LIVE_STREAM_OPERATION_TIMEOUT_MS = 30_000L
        private const val REMOTE_START_DEDUP_WINDOW_MS = 2_000L
        private const val PROVIDER_RTMP = "rtmp"
        private const val PROVIDER_ALIYUN = "aliyun"
    }

    fun requestStart(payloadIndex: String = currentCameraIndex().name,
                     quality: Int = qualityValue(LiveStreamManager.getInstance().liveStreamQuality),
                     requestTid: String? = null): String? {
        return requestStartInternal(payloadIndex, quality, requestTid, null)
    }

    /**
     * UI-facing start operation. It does not report success until the server
     * has returned a live URL and the local stream state has been switched on.
     */
    suspend fun requestStartAndAwait(
        payloadIndex: String = currentCameraIndex().name,
        quality: Int = qualityValue(LiveStreamManager.getInstance().liveStreamQuality)
    ): Boolean {
        val completion = CompletableDeferred<Boolean>()
        val tid = requestStartInternal(payloadIndex, quality, null, completion) ?: return false
        return try {
            withTimeout(START_REQUEST_TIMEOUT_MS + 5_000L) { completion.await() }
        } catch (_: kotlinx.coroutines.TimeoutCancellationException) {
            pendingStarts.remove(tid)?.completion?.complete(false)
            pendingTimeoutJobs.remove(tid)?.cancel()
            false
        }
    }

    fun currentLiveUrl(): String = currentLiveUrl

    fun currentLiveType(): String = currentProvider.uppercase()

    /** Applies an RC quality selection and immediately reflects it in OSD while streaming. */
    fun setLocalLiveStreamQuality(requestedQuality: StreamQuality) {
        val manager = LiveStreamManager.getInstance()
        manager.liveStreamQuality = requestedQuality
        val appliedQuality = manager.liveStreamQuality
        currentQuality = qualityValue(appliedQuality)
        _liveStreamQuality.value = appliedQuality
        AppLog.i(TAG, "set local live quality requested=$requestedQuality applied=$appliedQuality")
        if (isLiveStreaming) {
            flightRepository.updateZkLiveStreaming(
                true,
                currentCameraIndex?.name ?: manager.cameraIndex?.name,
                currentQuality,
                providerToOsdType(currentProvider)
            )
        }
    }

    private fun requestStartInternal(
        payloadIndex: String,
        quality: Int,
        requestTid: String?,
        completion: CompletableDeferred<Boolean>?
    ): String? {
        if (shuttingDown) return null
        val gatewaySn = mqttManager.currentGatewaySn() ?: return null
        val tid = requestTid ?: UUID.randomUUID().toString()
        val request = StartRequest(payloadIndex, quality, completion)
        if (pendingStarts.putIfAbsent(tid, request) != null) {
            AppLog.w(TAG, "ignore duplicate live start tid=$tid")
            return tid
        }
        pendingTimeoutJobs[tid] = scope.launch {
            delay(START_REQUEST_TIMEOUT_MS)
            if (pendingStarts.remove(tid, request) != null) {
                pendingTimeoutJobs.remove(tid)
                request.completion?.complete(false)
                reply(MqttManager.METHOD_LIVE_STREAM_START_REPLY, tid, false, "live url timeout")
            }
        }
        scope.launch {
            AppLog.i(TAG, "request live url tid=$tid payloadIndex=$payloadIndex quality=$quality")
            val sent = mqttManager.requestLiveStreamUrl(gatewaySn, tid, mapOf(
                "payload_index" to payloadIndex,
                "quality" to quality
            ))
            if (!sent && pendingStarts.remove(tid, request) != null) {
                pendingTimeoutJobs.remove(tid)?.cancel()
                request.completion?.complete(false)
                reply(MqttManager.METHOD_LIVE_STREAM_START_REPLY, tid, false, "request live url failed")
            }
        }
        return tid
    }

    fun onMqttMessage(topic: String, message: MqttMessage) {
        if (!topic.startsWith("zk/thing/product/")) return
        val root = parseMqttObject(message.payload.toString(Charsets.UTF_8)) ?: return
        when (root.get("method")?.asString) {
            MqttManager.METHOD_LIVE_STREAM_URL_GET -> handleUrlReply(root)
            MqttManager.METHOD_LIVE_STREAM_START -> handleStartCommand(root)
            MqttManager.METHOD_LIVE_STREAM_STOP -> stop(root.get("tid")?.asString)
        }
    }

    /**
     * Some MQTT producers serialize the complete command once more, so the
     * payload arrives as a JSON string containing a JSON object. Accept both
     * forms; the foreground dispatcher already uses the same compatibility
     * behavior to discover the method.
     */
    private fun parseMqttObject(payload: String): JsonObject? {
        return runCatching {
            var element = JsonParser.parseString(payload)
            if (element.isJsonPrimitive && element.asJsonPrimitive.isString) {
                element = JsonParser.parseString(element.asString)
            }
            element.takeIf { it.isJsonObject }?.asJsonObject
        }.onFailure {
            AppLog.w(TAG, "ignore malformed live MQTT payload: ${it.message}")
        }.getOrNull()
    }

    /**
     * Handles the server-pushed start command.  The ZK protocol sends the
     * complete publish URL in this message; it must not trigger another
     * live_stream_url_get request.  camera_index is the DJI camera component
     * name (for example LEFT_OR_MAIN or VISION_ASSIST).
     */
    private fun handleStartCommand(root: JsonObject) {
        val tid = root.get("tid")?.asString
        val data = root.getAsJsonObject("data")
        if (data == null) {
            return reply(MqttManager.METHOD_LIVE_STREAM_START_REPLY, tid, false, "missing live start data")
        }

        val url = firstText(data, "url", "live_url", "live_addr", "address")
        if (url.isNullOrBlank()) {
            return reply(MqttManager.METHOD_LIVE_STREAM_START_REPLY, tid, false, "empty live url")
        }
        val provider = resolveProvider(data, url)

        val cameraIndexText = firstText(data, "camera_index", "cameraIndex", "payload_index")
            ?: currentCameraIndex().name
        val selectedQuality = data.get("quality")?.takeIf { it.isJsonPrimitive }?.asInt
            ?: qualityValue(LiveStreamManager.getInstance().liveStreamQuality)
        AppLog.i(TAG, "received live start command tid=$tid provider=$provider cameraIndex=$cameraIndexText quality=$selectedQuality hasUrl=true")

        val batch = claimRemoteStart(
            signature = listOf(provider, url, cameraIndexText, selectedQuality).joinToString("|"),
            tid = tid
        ) ?: return

        scope.launch {
            var success = false
            var failureMessage: String? = null
            operationMutex.withLock {
                if (shuttingDown) {
                    failureMessage = "app is shutting down"
                } else {
                    val index = parseComponentIndex(cameraIndexText)
                    if (index == null) {
                        failureMessage = "invalid camera index: $cameraIndexText"
                    } else {
                        runCatching {
                            val appliedCameraIndex = startOrReconfigureLive(provider, index, selectedQuality, url)
                            flightRepository.updateZkLiveStreaming(true, appliedCameraIndex.name, currentQuality, providerToOsdType(provider))
                            streamRepository.setLivingIndex(appliedCameraIndex)
                            success = true
                        }.onFailure {
                            stopLiveInternal()
                            failureMessage = it.message ?: "start live failed"
                        }
                    }
                }
            }
            completeRemoteStart(batch, success, failureMessage)
        }
    }

    private fun handleUrlReply(root: com.google.gson.JsonObject) {
        val tid = root.get("tid")?.asString ?: return
        val request = pendingStarts.remove(tid) ?: return
        pendingTimeoutJobs.remove(tid)?.cancel()
        val data = root.getAsJsonObject("data") ?: run {
            request.completion?.complete(false)
            return reply(MqttManager.METHOD_LIVE_STREAM_START_REPLY, tid, false, "missing live url")
        }
        val url = sequenceOf("url", "live_url", "live_addr", "address")
            .mapNotNull { key -> data.get(key)?.asString?.takeIf { it.isNotBlank() } }
            .firstOrNull()
            .orEmpty()
        val responseCameraIndex = firstText(data, "camera_index", "cameraIndex", "payload_index")
        if (url.isBlank()) {
            request.completion?.complete(false)
            return reply(MqttManager.METHOD_LIVE_STREAM_START_REPLY, tid, false, "empty live url")
        }
        val provider = resolveProvider(data, url)
        AppLog.i(TAG, "received live url tid=$tid provider=$provider cameraIndex=$responseCameraIndex hasUrl=true")
        scope.launch {
            operationMutex.withLock {
                if (shuttingDown) {
                    request.completion?.complete(false)
                    return@withLock
                }
                val index = parseComponentIndex(responseCameraIndex ?: request.payloadIndex)
                    ?: run {
                        request.completion?.complete(false)
                        return@withLock reply(MqttManager.METHOD_LIVE_STREAM_START_REPLY, tid, false, "invalid payload index")
                    }
                val selectedQuality = data.get("quality")?.asInt ?: request.quality
                runCatching {
                    val appliedCameraIndex = startOrReconfigureLive(provider, index, selectedQuality, url)
                    flightRepository.updateZkLiveStreaming(true, appliedCameraIndex.name, currentQuality, providerToOsdType(provider))
                    streamRepository.setLivingIndex(appliedCameraIndex)
                    request.completion?.complete(true)
                    reply(MqttManager.METHOD_LIVE_STREAM_START_REPLY, tid, true, null)
                }.onFailure {
                    stopLiveInternal()
                    request.completion?.complete(false)
                    reply(MqttManager.METHOD_LIVE_STREAM_START_REPLY, tid, false, it.message ?: "start live failed")
                }
            }
        }
    }

    private fun stop(tid: String?) {
        requestStop(tid, replyRequired = true)
    }

    fun requestStop(): Boolean {
        if (shuttingDown) return false
        scope.launch { requestStopAndAwait() }
        return true
    }

    /** 本地遥控器操作时等待停止动作完成，再更新 UI 提示。 */
    suspend fun requestStopAndAwait(): Boolean {
        if (shuttingDown) return false
        return operationMutex.withLock { stopLiveInternal() }
    }

    private fun requestStop(tid: String?, replyRequired: Boolean) {
        scope.launch {
            val success = requestStopAndAwait()
            if (replyRequired) {
                reply(MqttManager.METHOD_LIVE_STREAM_STOP_REPLY, tid, success, if (success) null else "stop live failed")
            }
        }
    }

    private suspend fun stopLiveInternal(): Boolean = runCatching {
        stopActiveProvider()
        currentLiveUrl = ""
        currentCameraIndex = null
        currentQuality = 0
        isLiveStreaming = false
        flightRepository.updateZkLiveStreaming(false)
        streamRepository.setLivingIndex(ComponentIndexType.UNKNOWN)
        true
    }.getOrElse {
        AppLog.e(TAG, "stop live failed", it)
        false
    }

    fun shutdownForAppExit() {
        if (shuttingDown) return
        shuttingDown = true
        pendingTimeoutJobs.values.forEach { it.cancel() }
        pendingTimeoutJobs.clear()
        pendingStarts.clear()
        scope.launch {
            operationMutex.withLock {
                runCatching {
                    stopActiveProvider()
                    liveDjiFrameRepository.shutdownForAppExit()
                    currentLiveUrl = ""
                    currentCameraIndex = null
                    currentQuality = 0
                    isLiveStreaming = false
                    flightRepository.updateZkLiveStreaming(false)
                    streamRepository.setLivingIndex(ComponentIndexType.UNKNOWN)
                }
                    .onFailure { AppLog.e(TAG, "shutdown live stream failed", it) }
            }
        }
    }

    /** Stops the active push when Android recreates the service, while keeping
     * the singleton reusable for the next service instance in the same process. */
    fun stopForServiceDestroy() {
        if (shuttingDown) return
        scope.launch {
            operationMutex.withLock {
                stopActiveProvider()
                currentLiveUrl = ""
                currentCameraIndex = null
                currentQuality = 0
                isLiveStreaming = false
                flightRepository.updateZkLiveStreaming(false)
                streamRepository.setLivingIndex(ComponentIndexType.UNKNOWN)
            }
        }
    }

    private fun reply(method: String, tid: String?, success: Boolean, message: String?) {
        mqttManager.currentGatewaySn()?.let { mqttManager.reportLiveStreamResult(it, method, tid, mapOf("success" to success, "message" to message)) }
    }

    /**
     * QoS 1/cloud retries can carry different tids for the same start command.
     * Execute that command only once, but return the final result for every tid.
     */
    private fun claimRemoteStart(signature: String, tid: String?): RemoteStartBatch? {
        synchronized(remoteStartLock) {
            activeRemoteStart?.takeIf { it.signature == signature }?.let { batch ->
                batch.tids.add(tid)
                AppLog.i(TAG, "coalesce duplicate live start tid=$tid activeTid=${batch.tids.firstOrNull()}")
                return null
            }
            lastRemoteStartResult
                ?.takeIf { it.signature == signature && System.currentTimeMillis() - it.completedAtMs <= REMOTE_START_DEDUP_WINDOW_MS }
                ?.let { result ->
                    AppLog.i(TAG, "reply cached duplicate live start tid=$tid success=${result.success}")
                    scope.launch { reply(MqttManager.METHOD_LIVE_STREAM_START_REPLY, tid, result.success, result.message) }
                    return null
                }
            return RemoteStartBatch(signature, mutableListOf(tid)).also { activeRemoteStart = it }
        }
    }

    private fun completeRemoteStart(batch: RemoteStartBatch, success: Boolean, message: String?) {
        val tids = synchronized(remoteStartLock) {
            if (activeRemoteStart === batch) activeRemoteStart = null
            lastRemoteStartResult = RemoteStartResult(batch.signature, success, message, System.currentTimeMillis())
            batch.tids.toList()
        }
        AppLog.i(TAG, "complete live start tids=${tids.joinToString()} success=$success message=${message ?: "<none>"}")
        tids.forEach { reply(MqttManager.METHOD_LIVE_STREAM_START_REPLY, it, success, message) }
    }

    /** SDK 在设备尚未完成初始化时可能返回 null，直播必须有可用的安全默认相机。 */
    private fun currentCameraIndex(): ComponentIndexType {
        return LiveStreamManager.getInstance().cameraIndex ?: ComponentIndexType.LEFT_OR_MAIN
    }

    private fun firstText(data: JsonObject, vararg keys: String): String? {
        return keys.asSequence()
            .mapNotNull { key ->
                data.get(key)
                    ?.takeIf { it.isJsonPrimitive && !it.isJsonNull }
                    ?.asString
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
            }
            .firstOrNull()
    }

    /**
     * Mirrors the local live-settings behavior: DJI RTMP quality can change on
     * the active stream. A provider, URL or camera change still needs a restart.
     */
    private suspend fun startOrReconfigureLive(
        provider: String,
        index: ComponentIndexType,
        requestedQuality: Int,
        url: String
    ): ComponentIndexType {
        val targetQuality = qualityValue(quality(requestedQuality))
        if (isLiveStreaming &&
            currentProvider == provider &&
            currentLiveUrl == url &&
            currentCameraIndex == index &&
            (provider == PROVIDER_RTMP || currentQuality == targetQuality)
        ) {
            if (currentQuality != targetQuality) {
                LiveStreamManager.getInstance().liveStreamQuality = quality(requestedQuality)
                val appliedQuality = LiveStreamManager.getInstance().liveStreamQuality
                currentQuality = qualityValue(appliedQuality)
                _liveStreamQuality.value = appliedQuality
                AppLog.i(TAG, "update active live quality provider=$provider camera=$index quality=$currentQuality")
            } else {
                AppLog.i(TAG, "ignore unchanged live start provider=$provider camera=$index quality=$targetQuality")
            }
            return index
        }

        // URL, provider or source changed: rebuild the active stream with the new settings.
        stopActiveProvider()
        val manager = LiveStreamManager.getInstance()
        manager.cameraIndex = index
        manager.liveStreamQuality = quality(requestedQuality)
        // LiveStreamManager.cameraIndex can still expose the previous source
        // immediately after assignment. Do not feed that stale value back into
        // startStream, otherwise a cloud FPV command is restarted as the old
        // LEFT_OR_MAIN source.
        val appliedCameraIndex = index
        val reportedCameraIndex = manager.cameraIndex
        val appliedQuality = qualityValue(manager.liveStreamQuality)
        _liveStreamQuality.value = manager.liveStreamQuality
        AppLog.i(
            TAG,
            "configure live provider=$provider requestedCamera=$appliedCameraIndex " +
                "reportedCamera=$reportedCameraIndex " +
                "requestedQuality=$targetQuality appliedQuality=$appliedQuality"
        )
        if (provider == PROVIDER_ALIYUN) {
            liveDjiFrameRepository.startLive(appliedCameraIndex, url)
        } else {
            startDjiRtmp(appliedCameraIndex, url)
        }
        currentProvider = provider
        currentLiveUrl = url
        currentCameraIndex = appliedCameraIndex
        currentQuality = appliedQuality
        isLiveStreaming = true
        return appliedCameraIndex
    }

    private suspend fun stopActiveProvider() {
        if (currentProvider == PROVIDER_ALIYUN) {
            liveDjiFrameRepository.stopLive()
        } else {
            stopDjiRtmp()
        }
        currentProvider = PROVIDER_RTMP
    }

    private suspend fun startDjiRtmp(index: ComponentIndexType, url: String) {
        val manager = LiveStreamManager.getInstance()
        manager.cameraIndex = index
        manager.liveStreamSettings = LiveStreamSettings.Builder()
            .setLiveStreamType(LiveStreamType.RTMP)
            .setRtmpSettings(RtmpSettings.Builder().setUrl(url).build())
            .build()
        try {
            withTimeout(LIVE_STREAM_OPERATION_TIMEOUT_MS) {
                suspendCancellableCoroutine<Unit> { continuation ->
                    manager.startStream(object : CommonCallbacks.CompletionCallback {
                        override fun onSuccess() {
                            AppLog.i(
                                TAG,
                                "DJI RTMP start succeeded requestedCamera=$index " +
                                    "reportedCamera=${manager.cameraIndex}"
                            )
                            if (continuation.isActive) continuation.resume(Unit)
                        }

                        override fun onFailure(error: IDJIError) {
                            AppLog.e(TAG, "DJI RTMP start failed camera=$index error=${error.description()}")
                            if (continuation.isActive) {
                                continuation.resumeWithException(IllegalStateException(error.description()))
                            }
                        }
                    })
                }
            }
        } catch (error: kotlinx.coroutines.TimeoutCancellationException) {
            throw IllegalStateException("RTMP start timeout after ${LIVE_STREAM_OPERATION_TIMEOUT_MS}ms", error)
        }
    }

    private suspend fun stopDjiRtmp() {
        val manager = LiveStreamManager.getInstance()
        if (!manager.isStreaming) return
        try {
            withTimeout(LIVE_STREAM_OPERATION_TIMEOUT_MS) {
                suspendCancellableCoroutine<Unit> { continuation ->
                    manager.stopStream(object : CommonCallbacks.CompletionCallback {
                        override fun onSuccess() {
                            AppLog.i(TAG, "DJI RTMP stop succeeded")
                            if (continuation.isActive) continuation.resume(Unit)
                        }

                        override fun onFailure(error: IDJIError) {
                            AppLog.e(TAG, "DJI RTMP stop failed error=${error.description()}")
                            if (continuation.isActive) {
                                continuation.resumeWithException(IllegalStateException(error.description()))
                            }
                        }
                    })
                }
            }
        } catch (error: kotlinx.coroutines.TimeoutCancellationException) {
            throw IllegalStateException("RTMP stop timeout after ${LIVE_STREAM_OPERATION_TIMEOUT_MS}ms", error)
        }
    }

    private fun resolveProvider(data: JsonObject, url: String): String {
        return firstText(data, "type")?.lowercase()?.takeIf {
            it == PROVIDER_RTMP || it == PROVIDER_ALIYUN
        } ?: if (url.startsWith("artc://", ignoreCase = true)) PROVIDER_ALIYUN else PROVIDER_RTMP
    }

    private fun providerToOsdType(provider: String) = if (provider == PROVIDER_ALIYUN) "ARTC" else "RTMP"

    private data class StartRequest(
        val payloadIndex: String,
        val quality: Int,
        val completion: CompletableDeferred<Boolean>? = null
    )
    private data class RemoteStartBatch(val signature: String, val tids: MutableList<String?>)
    private data class RemoteStartResult(
        val signature: String,
        val success: Boolean,
        val message: String?,
        val completedAtMs: Long
    )
    private fun parseComponentIndex(value: String): ComponentIndexType? {
        val normalized = value.trim()
        return runCatching { ComponentIndexType.valueOf(normalized.uppercase()) }.getOrNull()
            ?: normalized.toIntOrNull()?.let { numeric ->
                enumValues<ComponentIndexType>().firstOrNull { it.value() == numeric }
            }
    }

    private fun quality(value: Int) = when (value) { 3 -> StreamQuality.FULL_HD; 2 -> StreamQuality.HD; else -> StreamQuality.SD }
    private fun qualityValue(value: StreamQuality) = when (value) { StreamQuality.FULL_HD -> 3; StreamQuality.HD -> 2; StreamQuality.SD -> 1; else -> 0 }
}
