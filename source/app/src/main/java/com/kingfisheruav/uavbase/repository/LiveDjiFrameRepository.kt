package com.kingfisheruav.uavbase.repository

import android.content.Context
import com.alivc.live.pusher.AlivcFpsEnum
import com.alivc.live.pusher.AlivcImageFormat
import com.alivc.live.pusher.AlivcLiveBase
import com.alivc.live.pusher.AlivcLiveBaseListener
import com.alivc.live.pusher.AlivcLivePushConfig
import com.alivc.live.pusher.AlivcLivePushConstants
import com.alivc.live.pusher.AlivcLivePusher
import com.alivc.live.pusher.AlivcPreviewOrientationEnum
import com.alivc.live.pusher.AlivcResolutionEnum
import com.alivc.live.pusher.AlivcSoundFormat
import com.kingfisheruav.uavbase.utils.AppLog
import dagger.hilt.android.qualifiers.ApplicationContext
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.v5.manager.datacenter.camera.CameraStreamManager
import dji.v5.manager.interfaces.ICameraStreamManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 直播管理类（基于大疆的原始视频帧）, 阿里云直播
 */
@Singleton
class LiveDjiFrameRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val streamRepository: StreamRepository,
)  {
    companion object {
        private const val TAG = "LiveDjiFrameRepository"

    }

    // 监听器holder
    private val baseHolder = Any()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val pushScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val stateMutex = Mutex()

    private var mAliLivePushConfig: AlivcLivePushConfig? = null;
    private var pusher: AlivcLivePusher? = null

    // 直播地址
    private var liveAddr:String?=null

    // 直播设备索引
    private var liveIndex: ComponentIndexType? = null
    @Volatile
    private var shuttingDown = false
    private var frameConsumerJob: Job? = null

    private val frameChannel = Channel<LocalFrameData>(
        capacity = 2,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    // 用 Map 保存不同相机索引对应的监听器（支持多相机）
    private val frameListeners = mutableMapOf<ComponentIndexType, ICameraStreamManager.CameraFrameListener>()

    init {
        // 初始化阿里云直播sdk
        initAliyunSdk()
        // 监听直播设备
        scope.launch{
            streamRepository.livingIndex.debounce(1000L).collect { componentIndexType ->
                if (componentIndexType == ComponentIndexType.UNKNOWN) {
                    // 停止直播
                    stopLiving()
                } else {
                    // 开始直播
                    startLiving(componentIndexType, liveIndex)
                }
            }
        }

    }

    // 外部调用开始直播
    fun startLive(index: ComponentIndexType, liveAddr:String) {
        if (shuttingDown || liveAddr.isBlank()) return
        // Set the address before changing the StateFlow. The collector is
        // debounced, but ordering must not depend on the debounce interval.
        this.liveAddr = liveAddr
        streamRepository.setLivingIndex(index)
    }

    // 外部调用停止直播
    fun stopLive() {
        this.liveAddr = null
        streamRepository.setLivingIndex(ComponentIndexType.UNKNOWN)
        // livingIndex 的收集端为启动切流做了防抖。停止不能等待该窗口，
        // 否则 UI 已切换为停止而 RTMP 推流与帧监听仍会持续一段时间。
        scope.launch { stopLiving() }
    }

    fun shutdownForAppExit() {
        if (shuttingDown) return
        shuttingDown = true
        this.liveAddr = null
        streamRepository.setLivingIndex(ComponentIndexType.UNKNOWN)
        removeAllFrameListeners()
        frameConsumerJob?.cancel()
        frameConsumerJob = null
        frameChannel.close()
        runCatching { pusher?.stopPush() }
            .onFailure { AppLog.e(TAG, "stop pusher on app exit failed", it) }
        pusher = null
        mAliLivePushConfig = null
        scope.cancel()
        pushScope.cancel()
    }

    fun initAliyunSdk() {
        AlivcLiveBase.setListener(object: AlivcLiveBaseListener() {
            override fun onLicenceCheck(
                result: AlivcLivePushConstants.AlivcLiveLicenseCheckResultCode?,
                reason: String?
            ) {
                AppLog.i("LiveRepository", "result $result reason $reason")
            }
        })
        AlivcLiveBase.registerSDK()

        mAliLivePushConfig = AlivcLivePushConfig()
    }

    private suspend fun startLiving(index: ComponentIndexType, lastIndex: ComponentIndexType?) {
        stateMutex.withLock {
            if (shuttingDown) return
            removeAllFrameListeners()
            while (frameChannel.tryReceive().isSuccess) { /* discard frames from previous stream */ }
            withContext(Dispatchers.Main) {
                if (pusher == null) {
                    pusher = AlivcLivePusher()
                    mAliLivePushConfig?.setPreviewOrientation(AlivcPreviewOrientationEnum.ORIENTATION_LANDSCAPE_HOME_LEFT)
                    mAliLivePushConfig?.setFps(AlivcFpsEnum.FPS_30)
                    mAliLivePushConfig?.resolution = AlivcResolutionEnum.RESOLUTION_540P
                    mAliLivePushConfig?.setExternMainStream(
                        true,
                        AlivcImageFormat.IMAGE_FORMAT_YUVNV21, AlivcSoundFormat.SOUND_FORMAT_UNKNOWN
                    )
                    pusher?.init(context, mAliLivePushConfig)
                }
                pusher?.stopPush()
                pusher?.startPush(liveAddr)
            }

            if (frameConsumerJob?.isActive != true) {
                frameConsumerJob = pushScope.launch {
                    for (frame in frameChannel) {
                        val ptsUs = System.nanoTime() / 1000L
                        runCatching {
                            pusher?.inputStreamVideoData(
                                frame.data,
                                frame.width,
                                frame.height,
                                frame.width,
                                frame.length,
                                ptsUs,
                                0
                            )
                        }.onFailure { AppLog.e(TAG, "input live frame failed", it) }
                    }
                }
            }

            val listenerFrame = ICameraStreamManager.CameraFrameListener { data, _, length, width, height, _ ->
                if (!shuttingDown) {
                    pushScope.launch {
                        frameChannel.trySend(
                            LocalFrameData(flipNV21Horizontal(data, width, height), width, height, length, 0)
                        )
                    }
                }
            }
            frameListeners[index] = listenerFrame
            liveIndex = index
            CameraStreamManager.getInstance().addFrameListener(index, ICameraStreamManager.FrameFormat.NV21, listenerFrame)
        }
    }

    private suspend fun stopLiving() {
        stateMutex.withLock {
            removeAllFrameListeners()
            frameConsumerJob?.cancel()
            frameConsumerJob = null
            while (frameChannel.tryReceive().isSuccess) { /* drain stale frames */ }
            withContext(Dispatchers.Main) {
                runCatching { pusher?.stopPush() }
                    .onFailure { AppLog.e(TAG, "stop pusher failed", it) }
            }
            liveIndex = null
        }
    }

    private fun removeAllFrameListeners() {
        frameListeners.values.forEach { listener ->
            runCatching { CameraStreamManager.getInstance().removeFrameListener(listener) }
                .onFailure { AppLog.w(TAG, "remove camera frame listener failed: ${it.message}") }
        }
        frameListeners.clear()
    }

    fun flipNV21Horizontal(nv21: ByteArray, width: Int, height: Int): ByteArray {
        val flipped = ByteArray(nv21.size)
        val ySize = width * height

        // Flip Y plane
        for (y in 0 until height) {
            for (x in 0 until width) {
                flipped[y * width + x] = nv21[y * width + (width - 1 - x)]
            }
        }

        // Flip UV plane (NV21: V, U, V, U...)
        for (y in 0 until height / 2) {
            for (x in 0 until width / 2) {
                val srcIdx = ySize + y * width + x * 2
                val dstIdx = ySize + y * width + (width - 2 - x * 2)

                // Ensure indices are within bounds
                if (dstIdx + 1 < nv21.size && srcIdx + 1 < nv21.size) {
                    flipped[dstIdx] = nv21[srcIdx]     // V
                    flipped[dstIdx + 1] = nv21[srcIdx + 1] // U
                }
            }
        }
        return flipped
    }
}
