package com.kingfisheruav.uavbase.repository

import android.content.Context
import android.os.SystemClock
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
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

data class LocalFrameData(
    val data: ByteArray,
    val width: Int,
    val height: Int,
    val length: Int,
    val timestamp: Long = SystemClock.elapsedRealtime()
)

/**
 * decl
 */
@Deprecated("使用LiveDjiFrameRepository")
@Singleton
class LiveRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
)  {

//    // 用 Map 保存不同相机索引对应的监听器（支持多相机）
//    private val streamListeners = mutableMapOf<ComponentIndexType, ICameraStreamManager.ReceiveStreamListener>()

    // 用 Map 保存不同相机索引对应的监听器（支持多相机）
    private val frameListeners = mutableMapOf<ComponentIndexType, ICameraStreamManager.CameraFrameListener>()

    private var mAlivcLivePushConfig: AlivcLivePushConfig;

    private var pusher: AlivcLivePusher? = null

    private val frameChannel = Channel<LocalFrameData>(
        capacity = 5,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    // 当前直播相机位置
    private var currentLiveIndex: ComponentIndexType? = null

    private var basePts = 0L
    private var frameCount = 0
    private val targetFps = 30 // 你的目标帧率
    private val frameIntervalMs = 1000L / targetFps

    private val pushScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)


    init {
        AlivcLiveBase.setListener(object: AlivcLiveBaseListener() {
            override fun onLicenceCheck(
                result: AlivcLivePushConstants.AlivcLiveLicenseCheckResultCode?,
                reason: String?
            ) {
                AppLog.i("LiveRepository", "result $result reason $reason")
            }
        })
        AlivcLiveBase.registerSDK()

        mAlivcLivePushConfig = AlivcLivePushConfig()
    }

    fun currentLiveIndex(): ComponentIndexType? {
        return currentLiveIndex
    }

    /**
     * 开始视频推流
     */
    fun startPushStream(componentIndexType: ComponentIndexType, liveAddr:String) {

        if (pusher == null) {
            pusher = AlivcLivePusher()
            mAlivcLivePushConfig.setPreviewOrientation(AlivcPreviewOrientationEnum.ORIENTATION_LANDSCAPE_HOME_LEFT)
            mAlivcLivePushConfig.setFps(AlivcFpsEnum.FPS_30 )
            mAlivcLivePushConfig.resolution = AlivcResolutionEnum.RESOLUTION_540P
            mAlivcLivePushConfig.setExternMainStream(true,
                AlivcImageFormat.IMAGE_FORMAT_YUVNV21  , AlivcSoundFormat.SOUND_FORMAT_UNKNOWN);
            pusher?.init(context, mAlivcLivePushConfig)

//            pusher?.setLivePushInfoListener(object : AlivcLivePushInfoListener() {
//                override fun onPreviewStarted(pusher: AlivcLivePusher?) {
//                    AppLog.i("LiveRepository", "onPreviewStarted")
//                }
//
//                override fun onPreviewStopped(pusher: AlivcLivePusher?) {
//                    AppLog.i("LiveRepository", "onPreviewStopped")
//                }
//
//                override fun onPushStarted(pusher: AlivcLivePusher?) {
//                    AppLog.i("LiveRepository", "onPushStarted")
//                }
//
//                override fun onPushPaused(pusher: AlivcLivePusher?) {
//                    AppLog.i("LiveRepository", "onPushPaused")
//                }
//
//                override fun onPushResumed(pusher: AlivcLivePusher?) {
//                    AppLog.i("LiveRepository", "onPushResumed")
//                }
//
//                override fun onPushStopped(pusher: AlivcLivePusher?) {
//                    AppLog.i("LiveRepository", "onPushStopped")
//                }
//
//                override fun onPushRestarted(pusher: AlivcLivePusher?) {
//                    AppLog.i("LiveRepository", "onPushRestarted")
//                }
//
//                override fun onFirstFramePreviewed(pusher: AlivcLivePusher?) {
//                    AppLog.i("LiveRepository", "onFirstFramePreviewed")
//                }
//
//                override fun onFirstFramePushed(pusher: AlivcLivePusher?) {
//                    AppLog.i("LiveRepository", "onFirstFramePushed")
//                }
//
//                override fun onDropFrame(
//                    pusher: AlivcLivePusher?,
//                    beforeCount: Int,
//                    afterCount: Int
//                ) {
//                    AppLog.i("LiveRepository", "onDropFrame")
//                }
//
//                override fun onAdjustBitrate(
//                    pusher: AlivcLivePusher?,
//                    currentBitrate: Int,
//                    targetBitrate: Int
//                ) {
//                    AppLog.i("LiveRepository", "onAdjustBitrate")
//                }
//
//                override fun onAdjustFps(
//                    pusher: AlivcLivePusher?,
//                    currentFps: Int,
//                    targetFps: Int
//                ) {
//                    AppLog.i("LiveRepository", "onAdjustFps")
//                }
//
//                override fun onPushStatistics(
//                    pusher: AlivcLivePusher?,
//                    statistics: AlivcLivePushStatsInfo?
//                ) {
//                    AppLog.i("LiveRepository", "onPushStatistics")
//                }
//
//            })
        }





        var startPush = false

//        val listenerStream = ICameraStreamManager.ReceiveStreamListener { data, offset, length, info ->
//            AppLog.i("LiveRepository", "offset $offset length $length info $info data $data")
//            if (!startPush && info.isKeyFrame) {
//                // 执行推流
//                mAlivcLivePusher.inputStreamVideoData(data, info.width, info.height, info.width, length, info.presentationTimeMs, 0)
//
//                mAlivcLivePusher.startPush("artc://videopush.lyshuo.com/blv/device03?auth_key=1762834323-0-0-7f30414127c8bde63dce772e5b1dab92")
//                startPush = true
//            } else if (startPush) {
//                mAlivcLivePusher.inputStreamVideoData(data, info.width, info.height, info.width, length, info.presentationTimeMs, 0)
//
//            }
//        }
//        streamListeners.put(componentIndexType, listenerStream)
//        // 开始监听当前相机视频流
//        CameraStreamManager.getInstance().addReceiveStreamListener(componentIndexType,
//            listenerStream
//        )

        basePts = SystemClock.elapsedRealtime()

        pusher?.startPush(liveAddr)
        pushScope.launch {
            frameCount = 0
            while (true) {
                val frame = frameChannel.receiveCatching().getOrNull()
                if (frame != null) {
                    val pts = (basePts + frameCount * frameIntervalMs)*1000L
                    frameCount++
                    try {
                        pusher?.inputStreamVideoData(
                            frame.data,
                            frame.width,
                            frame.height,
                            frame.width,
                            frame.length,
                            pts,
                            0
                        )
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
                delay(frameIntervalMs)
            }
        }

        val listenerFrame = ICameraStreamManager.CameraFrameListener{data,offset, length, width, height, format ->
            pushScope.launch {
                frameChannel.send(LocalFrameData(flipNV21Horizontal(data,width, height), width, height, length, 0))
            }
        }
        frameListeners.put(componentIndexType, listenerFrame)
        currentLiveIndex = componentIndexType
        CameraStreamManager.getInstance().addFrameListener(componentIndexType, ICameraStreamManager.FrameFormat.NV21, listenerFrame)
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

    fun stopPushStream(componentIndexType: ComponentIndexType) {
        frameListeners.get(componentIndexType)?.let{
            CameraStreamManager.getInstance().removeFrameListener(

                it
            )
        }
//
//        streamListeners.get(componentIndexType)?.let{
//            CameraStreamManager.getInstance().removeReceiveStreamListener(
//
//                it
//            )
//        }
        pushScope.coroutineContext.cancelChildren()


    }
}