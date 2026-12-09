package com.kingfisheruav.uavbase.repository

import android.os.SystemClock
import com.kingfisheruav.uavbase.BuildConfig
import com.kingfisheruav.uavbase.services.MsdkRepository
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.CloudCameraIndex
import com.kingfisheruav.uavbase.utils.primaryStreamBlocked
import dji.sdk.keyvalue.key.CameraKey
import dji.sdk.keyvalue.key.KeyTools
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.sdk.keyvalue.value.product.ProductType
import dji.v5.manager.KeyManager
import dji.v5.manager.datacenter.MediaDataCenter
import dji.v5.manager.interfaces.ICameraStreamManager.AvailableCameraUpdatedListener
import dji.v5.manager.interfaces.ICameraStreamManager.ReceiveStreamListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 视频流基础仓库：监听基础的有效视频流
 */
@Singleton
class StreamRepository @Inject constructor(
    private val flightRepository: FlightRepository,
    private val msdkRepository: MsdkRepository
)  {
    companion object {
        private const val TAG = "StreamRepository"
        private const val DELAYED_CAMERA_PROBE_MS = 1_500L
    }

    // 监听器holder(监听飞控上线状态)
    private val baseHolder = Any()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var availableCameraUpdateListener: AvailableCameraUpdatedListener? = null

    private var delayedCameraProbeJob: Job? = null

    private var latestCallbackCameras: List<ComponentIndexType> = emptyList()

    private val _streamEnabled = MutableStateFlow<Map<ComponentIndexType, Boolean>>(emptyMap())
    val streamEnabled = _streamEnabled.asStateFlow()

    private class Probe {
        @Volatile var lastPacketMs = 0L
        @Volatile var packets = 0L
        lateinit var listener: ReceiveStreamListener
    }
    private val probes = mutableMapOf<ComponentIndexType, Probe>()
    private val suspendedProbes = mutableSetOf<ComponentIndexType>()
    private var generation = 0L
    private val _videoSession = MutableStateFlow(0L)
    val videoSession = _videoSession.asStateFlow()
    internal val productType get() = flightRepository.productType
    internal val aircraftFirmware get() = flightRepository.flightControllerFirmwareVersion.value
    internal val aircraftIdentity get() = flightRepository.aircraftSn.value

    @Synchronized
    internal fun refreshPreviewSources(session: Long, camera: ComponentIndexType, identifiedPortHasChannel: Boolean) {
        if (session == 0L || session != _videoSession.value || availableCameraUpdateListener == null) return
        val listed = camera in cameraSnapshot(includeConnectedSnapshot = true) ||
            (camera == ComponentIndexType.PORT_1 && identifiedPortHasChannel)
        val previous = _previewCameras.value
        if (listed != (camera in previous))
            _previewCameras.value = if (listed) (previous + camera).sortedBy { it.value() } else previous - camera
    }

    internal fun canChangePilotSubscription(session: Long, camera: ComponentIndexType): Boolean = try {
        canReplayPilotVideo(session) && !isLiving.value &&
            !MediaDataCenter.getInstance().liveStreamManager.isStreaming &&
            (camera == ComponentIndexType.FPV ||
                KeyManager.getInstance().getValue(KeyTools.createKey(CameraKey.KeyIsRecording, camera)) == false)
    } catch (error: RuntimeException) {
        false
    }

    internal fun canReplayPilotVideo(session: Long): Boolean =
        session != 0L && _videoSession.value == session &&
            flightRepository.productType.value == ProductType.DJI_MATRICE_400 &&
            supportsPilotVideoReplay(BuildConfig.PREVIEW_SDK_ARTIFACT, msdkRepository.pilotSession.value) &&
            msdkRepository.hasAffectedPilotVideoService()


    // 有效相机索引
    private val _availableCameras = MutableStateFlow<List<ComponentIndexType>>(emptyList())
    val availableCameras: StateFlow<List<ComponentIndexType>> = _availableCameras.asStateFlow()
    private val _previewCameras = MutableStateFlow<List<ComponentIndexType>>(emptyList())
    internal val previewCameras = _previewCameras.asStateFlow()

    internal fun primaryStreamConflicts(index: ComponentIndexType) =
        combine(streamEnabled, availableCameras, flightRepository.productType) { enabled, cameras, product ->
            val hasM400Payload = product == ProductType.DJI_MATRICE_400 &&
                index == ComponentIndexType.PORT_1 && index in cameras
            primaryStreamBlocked(enabled[index], enabled[ComponentIndexType.VISION_ASSIST],
                enabled[ComponentIndexType.FPV], hasM400Payload)
        }

    // 是否正在直播
    private val _isLiving = MutableStateFlow(false)
    val isLiving: StateFlow<Boolean> = _isLiving.asStateFlow()

    // 正在直播的相机位置索引
    private val _livingIndex = MutableStateFlow(ComponentIndexType.UNKNOWN)
    val livingIndex: StateFlow<ComponentIndexType> = _livingIndex.asStateFlow()

    init {
        scope.launch(Dispatchers.IO) {
            // 相机能力属于飞行器状态，不应依赖 Activity 是否在前台。
            // 前台服务在 App 进入后台后仍需持续维护该监听，供飞机 OSD 使用。
            combine(msdkRepository.pilotSession, msdkRepository.registerState,
                flightRepository.flightControllerConnection) { pilot, registered, connected ->
                if (registered && connected) pilot else 0L
            }.distinctUntilChanged().collect { pilot ->
                destroyListener()
                if (pilot != 0L) registerListener()
            }
        }
        scope.launch(Dispatchers.IO) {
            // M4D 的辅助影像只有起飞后才会产出码流。地面阶段如果提前绑定
            // VISION_ASSIST，会占用远端视频通道并导致主负载画面无数据。
            flightRepository.isFlying.collect {
                refreshAvailableCameras("flight_state", includeConnectedSnapshot = true)
            }
        }
    }

    fun setLivingIndex(componentIndexType: ComponentIndexType) {
        _livingIndex.value = componentIndexType
        if (componentIndexType != ComponentIndexType.UNKNOWN) {
            _isLiving.value = true
        } else {
            _isLiving.value = false
        }
    }

    @Synchronized
    fun defineAvailableCamera(availableCameraList:List<ComponentIndexType>) {
        latestCallbackCameras = availableCameraList.toList()
        refreshAvailableCameras("callback", includeConnectedSnapshot = true)
    }

    @Synchronized
    private fun refreshAvailableCameras(source: String, includeConnectedSnapshot: Boolean) {
        val normalized = cameraSnapshot(includeConnectedSnapshot)
        AppLog.d(TAG, "defineAvailableCamera source=$source $normalized ${flightRepository.productType.value}")
        _availableCameras.value = normalized
        _previewCameras.value = normalized
    }

    private fun cameraSnapshot(includeConnectedSnapshot: Boolean): List<ComponentIndexType> =
        if (includeConnectedSnapshot && availableCameraUpdateListener != null) {
            // REMOTE_PILOT 下 CameraKey.KeyConnection(FPV) 可能返回 false，而 Pilot
            // 通过 onCameraStreamEnableUpdate 明确报告 FPV=true。已启用流应以 Pilot
            // 的回调为准，不能再被仅适用于本地链路的 CameraKey 状态过滤。
            (CloudCameraIndex.mergeAvailableCameras(latestCallbackCameras, ::readCameraConnectionState) +
                _streamEnabled.value.filterValues { it }.keys)
                .distinct()
                .filterNot {
                    it == ComponentIndexType.VISION_ASSIST && !flightRepository.isFlying.value
                }
                .sortedBy { it.value() }
        } else {
            emptyList()
        }

    @Synchronized
    private fun registerListener() {
        if (availableCameraUpdateListener == null) {
            val session = ++generation
            _videoSession.value = session
            AppLog.i(TAG, "preview_session opened=$session")
            availableCameraUpdateListener = object: AvailableCameraUpdatedListener {
                override fun onAvailableCameraUpdated(availableCameraList: MutableList<ComponentIndexType>) {
                    synchronized(this@StreamRepository) {
                        if (availableCameraUpdateListener === this) defineAvailableCamera(availableCameraList)
                    }
                }

                override fun onCameraStreamEnableUpdate(cameraStreamEnableMap: MutableMap<ComponentIndexType, Boolean>) {
                    synchronized(this@StreamRepository) {
                        if (availableCameraUpdateListener !== this) return
                        AppLog.d(TAG, "cameraStreamEnableMap=$cameraStreamEnableMap")
                        val states = cameraStreamEnableMap.filterKeys { it != ComponentIndexType.UNKNOWN }
                        _streamEnabled.value = states
                        refreshAvailableCameras("stream_enable", includeConnectedSnapshot = true)
                        // 诊断监听本身也会订阅码流。辅助影像只在用户界面实际显示时取流。
                        updateStreamProbes(states.filterValues { it }.keys - ComponentIndexType.VISION_ASSIST)
                    }
                }
            }
            MediaDataCenter.getInstance().cameraStreamManager.addAvailableCameraUpdatedListener(availableCameraUpdateListener!!)
            registerCameraConnectionListeners()
            refreshAvailableCameras("snapshot_now", includeConnectedSnapshot = true)
            scheduleDelayedCameraProbe()
        }
    }

    @Synchronized
    private fun destroyListener() {
        if (availableCameraUpdateListener == null) return
        _videoSession.value = 0L
        AppLog.i(TAG, "preview_session closed=$generation")
        delayedCameraProbeJob?.cancel()
        delayedCameraProbeJob = null
        availableCameraUpdateListener?.let{
            MediaDataCenter.getInstance().cameraStreamManager.removeAvailableCameraUpdatedListener(it)
        }
        availableCameraUpdateListener = null
        latestCallbackCameras = emptyList()
        _streamEnabled.value = emptyMap()
        probes.values.forEach {
            MediaDataCenter.getInstance().cameraStreamManager.removeReceiveStreamListener(it.listener)
        }
        probes.clear()
        suspendedProbes.clear()
        KeyManager.getInstance().cancelListen(baseHolder)

        refreshAvailableCameras("destroy", includeConnectedSnapshot = false)
    }

    private fun registerCameraConnectionListeners() {
        val session = generation
        CloudCameraIndex.probeIndexes.forEach { index ->
            KeyManager.getInstance()
                .listen(KeyTools.createKey(CameraKey.KeyConnection, index), baseHolder) { _, value ->
                    synchronized(this@StreamRepository) {
                        if (_videoSession.value == session) {
                            AppLog.d(TAG, "camera connection changed index=$index value=$value")
                            refreshAvailableCameras("connection", includeConnectedSnapshot = true)
                        }
                    }
                }
        }
    }

    private fun scheduleDelayedCameraProbe() {
        delayedCameraProbeJob?.cancel()
        val session = generation
        delayedCameraProbeJob = scope.launch(Dispatchers.IO) {
            delay(DELAYED_CAMERA_PROBE_MS)
            synchronized(this@StreamRepository) {
                if (_videoSession.value == session)
                    refreshAvailableCameras("snapshot_delayed", includeConnectedSnapshot = true)
            }
        }
    }

    private fun readCameraConnectionState(index: ComponentIndexType): Boolean? {
        return try {
            KeyManager.getInstance()
                .getValue(KeyTools.createKey(CameraKey.KeyConnection, index))
        } catch (e: Exception) {
            AppLog.w(TAG, "read camera connection failed index=$index ${e.message}")
            null
        }
    }

    @Synchronized
    fun lastPacketMs(index: ComponentIndexType): Long = probes[index]?.lastPacketMs ?: 0L

    @Synchronized
    internal fun previewPacketCount(index: ComponentIndexType): Long = probes[index]?.packets ?: 0L

    @Synchronized
    fun pausePreviewProbes(session: Long, cameras: Set<ComponentIndexType>) {
        if (_videoSession.value != session || session == 0L) return
        suspendedProbes.addAll(cameras)
        updateStreamProbes(_streamEnabled.value.filterValues { it }.keys)
    }

    @Synchronized
    fun resumePreviewProbes(session: Long, cameras: Set<ComponentIndexType>) {
        if (_videoSession.value != session || session == 0L) return
        suspendedProbes.removeAll(cameras)
        updateStreamProbes(_streamEnabled.value.filterValues { it }.keys)
    }

    private fun updateStreamProbes(enabledCameras: Set<ComponentIndexType>) {
        val wanted = enabledCameras - suspendedProbes - ComponentIndexType.VISION_ASSIST
        val manager = MediaDataCenter.getInstance().cameraStreamManager
        probes.keys.filterNot(wanted::contains).toList().forEach { index ->
            probes.remove(index)?.let { manager.removeReceiveStreamListener(it.listener) }
        }
        wanted.forEach { index ->
            if (probes.containsKey(index)) return@forEach
            val probe = Probe()
            val session = generation
            var packetCount = 0L
            var byteCount = 0L
            probe.listener = ReceiveStreamListener { _, _, length, info ->
                if (length <= 0 || _videoSession.value != session) return@ReceiveStreamListener
                probe.lastPacketMs = SystemClock.elapsedRealtime()
                packetCount++
                probe.packets = packetCount
                byteCount += length
                if (packetCount == 1L || packetCount % 300L == 0L) {
                    AppLog.i(TAG, "streamProbe index=$index packets=$packetCount bytes=$byteCount mime=${info.mimeType} session=$session")
                }
            }
            probes[index] = probe
            manager.addReceiveStreamListener(index, probe.listener)
            AppLog.d(TAG, "streamProbe registered index=$index")
        }
    }

}
