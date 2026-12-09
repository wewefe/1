//package com.kingfisheruav.uavbase.repository
//
//import android.content.Context
//import android.graphics.ImageFormat
//import android.graphics.SurfaceTexture
//import android.media.Image
//import android.media.ImageReader
//import android.media.MediaCodec
//import android.media.MediaCodecInfo
//import android.media.MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible
//import android.media.MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar
//import android.media.MediaFormat
//import android.opengl.GLES11Ext
//import android.opengl.GLES20
//import android.os.Handler
//import android.os.HandlerThread
//import android.os.SystemClock
//import android.view.Surface
//import com.alivc.live.pusher.AlivcFpsEnum
//import com.alivc.live.pusher.AlivcImageFormat
//import com.alivc.live.pusher.AlivcLiveBase
//import com.alivc.live.pusher.AlivcLiveBaseListener
//import com.alivc.live.pusher.AlivcLivePushConfig
//import com.alivc.live.pusher.AlivcLivePushConstants
//import com.alivc.live.pusher.AlivcLivePushError
//import com.alivc.live.pusher.AlivcLivePushErrorListener
//import com.alivc.live.pusher.AlivcLivePushInfoListener
//import com.alivc.live.pusher.AlivcLivePushStatsInfo
//import com.alivc.live.pusher.AlivcLivePusher
//import com.alivc.live.pusher.AlivcPreviewOrientationEnum
//import com.alivc.live.pusher.AlivcResolutionEnum
//import com.alivc.live.pusher.AlivcSoundFormat
//import com.kingfisheruav.uavbase.page.liveSiteingLabel
//import com.kingfisheruav.uavbase.page.liveSitingWidget
//import com.kingfisheruav.uavbase.services.MsdkRepository
//import com.kingfisheruav.uavbase.utils.AppLog
//import dagger.hilt.android.qualifiers.ApplicationContext
//import dji.sdk.keyvalue.value.common.ComponentIndexType
//import dji.v5.manager.datacenter.MediaDataCenter
//import dji.v5.manager.datacenter.camera.CameraStreamManager
//import dji.v5.manager.interfaces.ICameraStreamManager
//import dji.v5.manager.interfaces.ICameraStreamManager.AvailableCameraUpdatedListener
//import kotlinx.coroutines.CoroutineScope
//import kotlinx.coroutines.DelicateCoroutinesApi
//import kotlinx.coroutines.Dispatchers
//import kotlinx.coroutines.Job
//import kotlinx.coroutines.SupervisorJob
//import kotlinx.coroutines.asCoroutineDispatcher
//import kotlinx.coroutines.channels.BufferOverflow
//import kotlinx.coroutines.channels.Channel
//import kotlinx.coroutines.delay
//import kotlinx.coroutines.flow.MutableStateFlow
//import kotlinx.coroutines.flow.StateFlow
//import kotlinx.coroutines.flow.asStateFlow
//import kotlinx.coroutines.flow.update
//import kotlinx.coroutines.launch
//import kotlinx.coroutines.yield
//import java.io.Closeable
//import java.nio.ByteBuffer
//import java.nio.ByteOrder
//import java.util.concurrent.Executors
//import java.util.concurrent.LinkedBlockingDeque
//import java.util.concurrent.atomic.AtomicBoolean
//import javax.inject.Inject
//import javax.inject.Singleton
//
//data class VideoSize(
//    val width: Int,
//    val height:Int,
//    val componentIndexType: ComponentIndexType,
//    val time: Long = System.currentTimeMillis()
//)
//@Deprecated("使用LiveDjiFrameRepository")
//
//@Singleton
//class LiveStreamRepository @Inject constructor(
//    @param:ApplicationContext private val context: Context,
//    private val msdkRepository: MsdkRepository,
//    private val flightRepository: FlightRepository
//){
//    companion object {
//        private const val TAG = "LiveStreamRepository"
//        private const val MAX_BUFFER_SIZE = 4 * 1024 * 1024 // 4MB
//        private const val INACTIVE_TIMEOUT_MS = 3000L
//    }
//
//
//    private lateinit var mAlivcLivePushConfig: AlivcLivePushConfig;
//    private var pusher: AlivcLivePusher? = null
//
//    /**
//     * 直播解码器对象
//     */
//    private var liveStreamChannel: StreamChannel? = null
//
//
//    // 新增：专门用于推流的异步通道（无限缓冲，永不阻塞）
//    val framePushScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
//
//    val framePushChannel = Channel<ByteArray>(
//        capacity = 5,
//        onBufferOverflow = BufferOverflow.DROP_OLDEST
//    )
//    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
//
//    // 可用相机监听器
//    private var availableCameraUpdateListener: AvailableCameraUpdatedListener? = null
//
//    // 有效相机索引
//    private val _availableCameras = MutableStateFlow<List<ComponentIndexType>>(emptyList())
//    val availableCameras: StateFlow<List<ComponentIndexType>> = _availableCameras.asStateFlow()
//
//
//    // 用 Map 保存不同相机索引对应的监听器（支持多相机）
//    private val streamListeners = mutableMapOf<ComponentIndexType, ICameraStreamManager.ReceiveStreamListener>()
//
//    // 负载位置视频流处理逻辑注册回调
////    private val streamChannels = mutableMapOf<ComponentIndexType, StreamChannel>()
//    // 负载位置视频流处理逻辑注册回调
//    private val _streamChannels: MutableMap<ComponentIndexType, StreamChannel> = mutableMapOf()
//
//    private val _streamSizeIndexMap = MutableStateFlow<Map<ComponentIndexType, VideoSize>>(emptyMap())
//    val streamSizeIndexMap: StateFlow<Map<ComponentIndexType, VideoSize>> = _streamSizeIndexMap.asStateFlow()
//
//    private val monitorLaunched = AtomicBoolean(false)
//
//    // 是否直播
//    private val _isLiving = MutableStateFlow(false)
//    val isLiving: StateFlow<Boolean> = _isLiving.asStateFlow()
//    // 直播的负载位置索引
//    private val _livingIndex = MutableStateFlow(ComponentIndexType.UNKNOWN)
//    val livingIndex: StateFlow<ComponentIndexType> = _livingIndex.asStateFlow()
//    private var mLivingIndex: ComponentIndexType? = null
//
//
//
//    init {
//        scope.launch(Dispatchers.IO) {
//            //监听飞控连接状态
//            flightRepository.flightControllerConnection.collect{ state ->
//                if (state) {
//                    // 注册相机监听器
//                    registerCameraUpdateListener()
//                } else {
//                    // 移除相机监听器
//                    destroyCameraUpdateListener()
//                    destroyCameraStreamListener()
//                }
//            }
//        }
//        scope.launch{
//            // 监听app UI打开状态，如果没有打开也移除相机的监听器
//            msdkRepository.appOpenState.collect { openState ->
//                if (!openState) {
//                    destroyCameraStreamListener()
//                }
//            }
//        }
//
//        // 初始化/注册ali直播sdk
//        AlivcLiveBase.setListener(object: AlivcLiveBaseListener() {
//            override fun onLicenceCheck(
//                result: AlivcLivePushConstants.AlivcLiveLicenseCheckResultCode?,
//                reason: String?
//            ) {
//                AppLog.i("LiveRepository", "result $result reason $reason")
//            }
//        })
//        AlivcLiveBase.registerSDK()
//
//        mAlivcLivePushConfig = AlivcLivePushConfig()
//
//        launchStreamPushConsumer()
//    }
//
//    fun destroyCameraStreamListener() {
//        _streamChannels.forEach { (key, value) ->
//            value.close()
//        }
//        streamListeners.forEach { (_, listener) ->
//            MediaDataCenter.getInstance().cameraStreamManager.removeReceiveStreamListener(listener)
//        }
//        _streamChannels.clear()
//        streamListeners.clear()
//    }
//    fun registerCameraUpdateListener() {
//
//        defineAvailableCamera(emptyList())
//
//        availableCameraUpdateListener?.let{
//            MediaDataCenter.getInstance().cameraStreamManager.removeAvailableCameraUpdatedListener(it)
//        }
//        availableCameraUpdateListener = object: AvailableCameraUpdatedListener {
//            override fun onAvailableCameraUpdated(availableCameraList: MutableList<ComponentIndexType>) {
//                defineAvailableCamera(availableCameraList)
//            }
//
//            override fun onCameraStreamEnableUpdate(cameraStreamEnableMap: MutableMap<ComponentIndexType, Boolean>) {
//
//            }
//        }
//        MediaDataCenter.getInstance().cameraStreamManager.addAvailableCameraUpdatedListener(availableCameraUpdateListener!!)
//
//    }
//
//    fun defineAvailableCamera(availableCameraList:List<ComponentIndexType>) {
//        _availableCameras.value = availableCameraList
//    }
//
//    fun destroyCameraUpdateListener() {
//        availableCameraUpdateListener?.let{
//            MediaDataCenter.getInstance().cameraStreamManager.removeAvailableCameraUpdatedListener(it)
//        }
//        defineAvailableCamera(emptyList())
//    }
//    // helper: 查找下一个 start code (0x00000001)
//    private fun findNextNalStartCode(data: ByteArray, from: Int): Int {
//        var i = from
//        while (i <= data.size - 4) {
//            if (data[i] == 0.toByte() && data[i + 1] == 0.toByte() && data[i + 2] == 0.toByte() && data[i + 3] == 1.toByte()) {
//                return i
//            }
//            i++
//        }
//        return -1
//    }
//
//    private fun removeStartCode(data: ByteArray): ByteArray {
//        return if (data.size >= 4 && data[0] == 0.toByte() && data[1] == 0.toByte() && data[2] == 0.toByte() && data[3] == 1.toByte()) {
//            data.copyOfRange(4, data.size)
//        } else if (data.size >= 3 && data[0] == 0.toByte() && data[1] == 0.toByte() && data[2] == 1.toByte()) {
//            data.copyOfRange(3, data.size)
//        } else {
//            data
//        }
//    }
//    // 处理nal
//    private fun processNal(sc: StreamChannel, nal: ByteArray) {
//        if (nal.size < 5) return
//
//        // 先移除 start code
////        val payload = removeStartCode(nal)
////        if (payload.isEmpty()) return
//
//        val nalType = nal[4].toInt() and 0x1F
//        when (nalType) {
//
//            7 -> { // SPS
//                sc.cachedSps = nal
//                sc.tryRecreateDecoder()
//                sc.feedToDecoder(nal, isKeyFrame = false, 7)  // 必须喂！
//            }
//
//            8 -> { // PPS
//                sc.cachedPps = nal
////                AppLog.i("NAL", "${sc.cameraIndex} PPS received")
//                sc.tryRecreateDecoder()  // 尝试创建（如果 SPS 已经到了，就成功）
//                sc.feedToDecoder(nal, isKeyFrame = false, 8)  // 必须喂！
//            }
//            5 -> { // IDR 帧（关键帧）
//                if (!sc.isDecoderConfigured) {
////                    AppLog.w("NAL", "${sc.cameraIndex} IDR before decoder ready, force recreate")
//                    sc.tryRecreateDecoder()  // 关键帧来了还不活？再试一次！
//                }
//                sc.feedToDecoder(nal, isKeyFrame = true)
//            }
//
//            else -> {
//                if (sc.isDecoderConfigured) {
//                    sc.feedToDecoder(nal, isKeyFrame = false)
//                }
//            }
//        }
//    }
//
//
//    // 丢帧策略：满时先丢最旧（pollFirst），再offer
//    private fun offerWithDropOldest(queue: LinkedBlockingDeque<ByteArray>, nal: ByteArray) {
//        if (queue.offerLast(nal)) return
//        // 队列满：丢弃最旧，然后尝试再插入
//        queue.pollFirst()
//        queue.offerLast(nal)
//    }
//
//    private fun createOESTexture(): Int {
//        val textures = IntArray(1)
//        GLES20.glGenTextures(1, textures, 0)
//        val textureId = textures[0]
//        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)
//        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
//        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
//        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
//        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
//        return textureId
//    }
//
//    // 开始推流
//    @OptIn(DelicateCoroutinesApi::class)
//    fun startStream(cameraComponentIndexType: ComponentIndexType, surfaceTexture: SurfaceTexture) {
//        AppLog.d(TAG, "startStream $cameraComponentIndexType $surfaceTexture ${surfaceTexture.isReleased}")
//        // 如果订阅的视频，不再validStream中。表示视频流还没有准备好，则不进行订阅
//        if (!flightRepository.flightControllerConnection.value
//            || !_availableCameras.value.contains(cameraComponentIndexType)) {
//            AppLog.d("LiveStreamRepository", "startStream invalid stream $cameraComponentIndexType ${_availableCameras.value}")
//            return
//        }
//        val existSc = _streamChannels[cameraComponentIndexType]
//        existSc?.close()
////        if (existSc != null && existSc.decoderSurfaceTexture == surfaceTexture) {
////            return
////        }
////        if (existSc != null && existSc.decoderSurfaceTexture != surfaceTexture) {
////            // 释放之前的解析器
////            releaseCodec(existSc)
////        }
//
//        val channelScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
//
//
//        var offscreenSurface:Surface? = null
//
//        val surface = Surface(surfaceTexture)
//        // 初始化streamChannel
//        val streamChannel = StreamChannel(
//            cameraIndex = cameraComponentIndexType,
//                                scope = channelScope,
//            decoderSurfaceTexture = surfaceTexture,
//            decoderSurface = surface,
//            surfaceSizeChangeCallback  = { width, height ->
//                _streamSizeIndexMap.update { oldMap ->
//                    oldMap + (cameraComponentIndexType to VideoSize(width,height, cameraComponentIndexType))
//                }
//                offscreenSurface?.let{
//                    MediaDataCenter.getInstance().cameraStreamManager.removeCameraStreamSurface(
//                        offscreenSurface
//                    )
//                    offscreenSurface.release()
//                }
//
//            }
//        );
//        AppLog.d(TAG, "startStream register streamChannel $streamChannel")
//        _streamChannels[cameraComponentIndexType] = streamChannel
//
//        // 启动 NAL 消费协程
//        launchNalConsumer(cameraComponentIndexType, streamChannel)
//
//        // 判断注册视频流监听器（如果有监听器，则不用执行）
//        if(!streamListeners.containsKey(cameraComponentIndexType)) {
//            AppLog.d("LiveStreamRepository", "listenStream $cameraComponentIndexType")
//
//            val listenerStream = ICameraStreamManager.ReceiveStreamListener { data, offset, length, info ->
////                if (cameraComponentIndexType != ComponentIndexType.FPV) {
////
////                    AppLog.i(
////                        "LiveStreamRepository", "$cameraComponentIndexType offset $offset length $length info $info " +
////                                "data $data"
////                    )
////                }
////                _streamChannels.value[cameraComponentIndexType]?.callBack?.onStreamData(data, offset, length, info)
//
//                val sc = _streamChannels[cameraComponentIndexType] ?: return@ReceiveStreamListener
////                AppLog.d("StreamRepositoryReceive", "receive $cameraComponentIndexType $length")
////                sc.lastDataTime = System.currentTimeMillis()
//                // 直接送入 channel，由消费协程处理
//                if (sc.nalChannel.isClosedForSend.not()) {
//                    try {
//                        // 简化：整包送入，由消费端分割 NAL（更安全）
//                        val copy = data.copyOfRange(offset, offset + length)
//                        sc.nalChannel.trySend(copy).isSuccess
//                    } catch (e: Exception) {
//                        AppLog.e(TAG, "Failed to send to channel", e)
//                    }
//                }
//            }
//            streamListeners[cameraComponentIndexType] = listenerStream
//            // 开始监听当前相机视频流
//            CameraStreamManager.getInstance().addReceiveStreamListener(cameraComponentIndexType,
//                listenerStream
//            )
//
//            startMonitorInactiveStreams()
//        }
//    }
//
//    fun launchNalConsumer(cameraIndex: ComponentIndexType, sc: StreamChannel) {
//        sc.scope.launch {
//            val buffer = ByteBuffer.allocate(MAX_BUFFER_SIZE)
//            var bufferPos = 0
//
//            for (packet in sc.nalChannel) {
//                // 如果缓冲区position + 当前包，大于最大值，则清空缓冲区
//                if (bufferPos + packet.size > MAX_BUFFER_SIZE) {
//                    AppLog.w(TAG, "NAL buffer overflow, resetting")
//                    buffer.clear()
//                    bufferPos = 0
//                }
//                // 如入缓冲区
//                buffer.put(packet)
//                bufferPos += packet.size
//
//                // 尝试提取 NAL 单元（支持 3/4-byte start code）
//                val nalUnits = extractNalUnitsV2(buffer.array(), bufferPos)
//                sc.decoderHandler.post {
//                    for (nal in nalUnits) {
//                        processNal(sc, nal)
//                        if (mLivingIndex == sc.cameraIndex) {
//                            liveStreamChannel?.let{
//                                processLiveNal(liveStreamChannel!!, nal,framePushChannel)
//                            }
////                            framePushChannel.trySend(nal)
//                        }
//                    }
//                }
//                // 移动未处理数据到开头
//                val remaining = bufferPos - nalUnits.sumOf { it.size }
//                if (remaining > 0) {
//                    val tmp = ByteArray(remaining)
//                    System.arraycopy(buffer.array(), bufferPos - remaining, tmp, 0, remaining)
//                    buffer.clear()
//                    buffer.put(tmp)
//                    bufferPos = remaining
//                } else {
//                    buffer.clear()
//                    bufferPos = 0
//                }
//            }
//        }
//    }
//
//    // ==================== NAL 处理 ====================
//    private fun extractNalUnitsV2(bytes: ByteArray, limit: Int): List<ByteArray> {
//        val nals = mutableListOf<ByteArray>()
//
//        var readPos = 0
//        // 找所有NAL start code
//        while(true) {
//            if (limit < readPos+4) {
//                return nals
//            }
//            val nextNal = findNextNalStartCode(bytes, readPos+4)
//            if (nextNal == -1) break
//            val nal = bytes.copyOfRange(readPos, nextNal)
//            nals.add(nal)
//            readPos = nextNal
//        }
//        return nals
//    }
//
//    fun releaseCodec(streamChannel: StreamChannel) {
//        streamChannel.codec?.stop()
//        streamChannel.codec?.release()
//        streamChannel.isDecoderConfigured = false
//    }
//
//    fun switchPlay(firstComponentIndexType: ComponentIndexType, firstSurface: SurfaceTexture,
//                   secondComponentIndexType: ComponentIndexType, secondSurface: SurfaceTexture) {
//        val firstSc = _streamChannels[firstComponentIndexType]
//        val secondSc = _streamChannels[secondComponentIndexType]
//
////        firstSc?.let{ first ->
////            secondSc?.let{ second ->
////                first.codec?.setOutputSurface(second.decoderSurface!!)
////
////                second.codec?.setOutputSurface(first.decoderSurface!!)
////            }
////
////
////        }
//
//        firstSc?.let{
//            releaseCodec(it)
//        }
//        secondSc?.let{
//            releaseCodec(it)
//        }
//        firstSc?.decoderSurfaceTexture = secondSurface
//        firstSc?.decoderSurface = Surface(secondSurface)
//
//        secondSc?.decoderSurfaceTexture = firstSurface
//        secondSc?.decoderSurface = Surface(firstSurface)
//    }
//
//    // 停止推流
//    fun stopPlay(componentIndexType: ComponentIndexType) {
//        AppLog.d("LiveStreamRepository", "stopPlay $componentIndexType")
//
//       _streamChannels[componentIndexType]?.let{
//            it.close()
//       }
//
//        _streamChannels.remove(componentIndexType)
//
//        // 判断是否还有播放，如果没有则注销监听
//        if (_streamChannels[componentIndexType] == null) {
//            val sl = streamListeners[componentIndexType]
//            if (sl != null) {
//                CameraStreamManager.getInstance().removeReceiveStreamListener(sl)
//                streamListeners.remove(componentIndexType)
//            }
//        }
//    }
//
//    // 停止所有推流
//    fun stopAllPlay() {
//
//    }
//
////    private var basePts = 0L
////    private var frameCount = 0
////    private val targetFps = 30 // 你的目标帧率
////    private val frameIntervalMs = 1000L / targetFps
//
//    /**
//     * 开始视频推流
//     */
//    fun startPushStream(componentIndexType: ComponentIndexType, liveAddr:String) {
//        if (pusher == null) {
//            pusher = AlivcLivePusher()
//            mAlivcLivePushConfig.setPreviewOrientation(AlivcPreviewOrientationEnum.ORIENTATION_LANDSCAPE_HOME_LEFT)
//            mAlivcLivePushConfig.setFps(AlivcFpsEnum.FPS_30)
//            mAlivcLivePushConfig.resolution = AlivcResolutionEnum.RESOLUTION_540P
//            mAlivcLivePushConfig.setExternMainStream(
//                true,
//                AlivcImageFormat.IMAGE_FORMAT_YUVNV12, AlivcSoundFormat.SOUND_FORMAT_UNKNOWN
//            );
//            pusher?.init(context, mAlivcLivePushConfig)
//        }
//
////        basePts = SystemClock.elapsedRealtime()
//        pusher?.startPush(liveAddr)
//
////        pusher?.setLivePushErrorListener(object: AlivcLivePushErrorListener() {
////            override fun onSystemError(
////                livePusher: AlivcLivePusher?,
////                error: AlivcLivePushError?
////            ) {
////                AppLog.d(TAG, "onSystemError $livePusher $error")
////
////            }
////
////            override fun onSDKError(
////                livePusher: AlivcLivePusher?,
////                error: AlivcLivePushError?
////            ) {
////                AppLog.d(TAG, "onSDKError $livePusher $error")
////            }
////
////        })
////
////        pusher?.setLivePushInfoListener(object: AlivcLivePushInfoListener() {
////            override fun onPreviewStarted(pusher: AlivcLivePusher?) {
////                AppLog.d(TAG, "onPreviewStarted $pusher")
////            }
////
////            override fun onPreviewStopped(pusher: AlivcLivePusher?) {
////                AppLog.d(TAG, "onPreviewStopped $pusher")
////            }
////
////            override fun onPushStarted(pusher: AlivcLivePusher?) {
////                AppLog.d(TAG, "onPushStarted $pusher")
////            }
////
////            override fun onPushPaused(pusher: AlivcLivePusher?) {
////                AppLog.d(TAG, "onPushPaused $pusher")
////            }
////
////            override fun onPushResumed(pusher: AlivcLivePusher?) {
////                AppLog.d(TAG, "onPushResumed $pusher")
////            }
////
////            override fun onPushStopped(pusher: AlivcLivePusher?) {
////                AppLog.d(TAG, "onPushStopped $pusher")
////            }
////
////            override fun onPushRestarted(pusher: AlivcLivePusher?) {
////                AppLog.d(TAG, "onPushRestarted $pusher")
////            }
////
////            override fun onFirstFramePreviewed(pusher: AlivcLivePusher?) {
////                AppLog.d(TAG, "onFirstFramePreviewed $pusher")
////            }
////
////            override fun onFirstFramePushed(pusher: AlivcLivePusher?) {
////                AppLog.d(TAG, "onFirstFramePushed $pusher")
////            }
////
////            override fun onDropFrame(
////                pusher: AlivcLivePusher?,
////                beforeCount: Int,
////                afterCount: Int
////            ) {
////                AppLog.d(TAG, "onDropFrame $pusher $beforeCount $afterCount")
////
////            }
////
////            override fun onAdjustBitrate(
////                pusher: AlivcLivePusher?,
////                currentBitrate: Int,
////                targetBitrate: Int
////            ) {
////                AppLog.d(TAG, "onAdjustBitrate $pusher $currentBitrate $targetBitrate")
////            }
////
////            override fun onAdjustFps(
////                pusher: AlivcLivePusher?,
////                currentFps: Int,
////                targetFps: Int
////            ) {
////                AppLog.d(TAG, "onAdjustBitrate $pusher $currentFps $targetFps")
////            }
////
////            override fun onPushStatistics(
////                pusher: AlivcLivePusher?,
////                statistics: AlivcLivePushStatsInfo?
////            ) {
////                AppLog.d(TAG, "onAdjustBitrate $pusher $statistics")
////            }
////
////        })
//        resetLivingIndex()
//        setLivingIndex(componentIndexType)
//    }
//
//    fun processLiveNal(sc: StreamChannel, nal: ByteArray,frameChannel: Channel<ByteArray>) {
//        if (nal.size < 5) return
//
//        val nalType = nal[4].toInt() and 0x1F
//        when (nalType) {
//
//            7 -> { // SPS
//                sc.cachedSps = nal
//                sc.tryRecreateDecoderV2()
//                sc.feedToDecoderV2(nal, isKeyFrame = false, 7, frameChannel)  // 必须喂！
//            }
//
//            8 -> { // PPS
//                sc.cachedPps = nal
////                AppLog.i("NAL", "${sc.cameraIndex} PPS received")
//                sc.tryRecreateDecoderV2()  // 尝试创建（如果 SPS 已经到了，就成功）
//                sc.feedToDecoderV2(nal, isKeyFrame = false, 8, frameChannel)  // 必须喂！
//            }
//            5 -> { // IDR 帧（关键帧）
//                if (!sc.isDecoderConfigured) {
////                    AppLog.w("NAL", "${sc.cameraIndex} IDR before decoder ready, force recreate")
//                    sc.tryRecreateDecoderV2()  // 关键帧来了还不活？再试一次！
//                }
//                sc.feedToDecoderV2(nal, isKeyFrame = true, null,frameChannel)
//            }
//
//            else -> {
//                if (sc.isDecoderConfigured) {
//                    sc.feedToDecoderV2(nal, isKeyFrame = false,null, frameChannel)
//                }
//            }
//        }
//    }
//
//    fun launchStreamPushConsumer() {
//        framePushScope.launch {
//            var basePts = SystemClock.elapsedRealtime()
//            var frameCount = 0
//            val targetFps = 30 // 你的目标帧率
//            val frameIntervalMs = 1000L / targetFps
//            while(true) {
//                if (!_isLiving.value || liveStreamChannel == null) {
//                    delay(5)
//                    continue
//                }
//                val frame = framePushChannel.receiveCatching().getOrNull() ?: continue
//                val ptsUs = System.nanoTime() /1000L
//
//                try {
////                        AppLog.d(TAG, "pts $pts")
//                    pusher?.inputStreamVideoData(
//                        frame,
//                        liveStreamChannel!!.frameWidth,
//                        liveStreamChannel!!.frameHeight,
//                        liveStreamChannel!!.frameStride,
//                        frame.size,
//                        ptsUs,
//                        0
//                    )
//                } catch (e: Exception) {
//                    e.printStackTrace()
//                }
////                val pts = (basePts + frameCount * frameIntervalMs)*1000L
////                frameCount++
////                val frame = framePushChannel.receiveCatching().getOrNull()
////                if (frame != null) {
////                    try {
//////                        AppLog.d(TAG, "pts $pts")
////                        pusher?.inputStreamVideoData(
////                            frame,
////                            liveStreamChannel!!.videoWidth,
////                            liveStreamChannel!!.videoHeight,
////                            liveStreamChannel!!.videoWidth,
////                            frame.size,
////                            pts,
////                            0
////                        )
////                    } catch (e: Exception) {
////                        e.printStackTrace()
////                    }
////                }
////                delay(frameIntervalMs)
//            }
//        }
//    }
//
//    fun setLivingIndex(componentIndexType: ComponentIndexType) {
//        _isLiving.value = true
//        _livingIndex.value = componentIndexType
//        mLivingIndex = componentIndexType
//        liveStreamChannel = StreamChannel(
//            componentIndexType,
//            framePushScope,
//            isLiveStreamChannel = true
//        )
//        liveStreamChannel?.frameChannel = framePushChannel
//        liveStreamChannel?.livePusher = pusher
//    }
//
//    fun resetLivingIndex() {
//        _livingIndex.value = ComponentIndexType.UNKNOWN
//        _isLiving.value = false
//        mLivingIndex = null
//        liveStreamChannel?.frameChannel = null
//        liveStreamChannel?.close()
//        liveStreamChannel = null
//    }
//
//    fun stopPushStream(componentIndexType: ComponentIndexType) {
//        resetLivingIndex()
//    }
//
//    // 定时检查活跃
//    fun startMonitorInactiveStreams() {
//        if (monitorLaunched.get()) {
//            return;
//        }
//        monitorLaunched.set(true)
//        scope.launch(Dispatchers.IO) {
//            var repeatCount = 0
//            var isRestarting = false
//            while (true) {
//
//                if (repeatCount > 10) {
//                    repeatCount = 0
//                }
//                if (streamListeners.isEmpty() || _streamChannels.isEmpty()) {
//                    monitorLaunched.set(false)
//                    repeatCount = 0
//                    break;
//                }
//                val now = System.currentTimeMillis()
//                val channels = _streamChannels.toMap()
//                if (!isRestarting) {
//                    channels.forEach { (idx, sc) ->
//                        if (now - sc.lastDataTime > 3000) { // 3 秒没数据
//                            AppLog.w("LiveStreamRepository", "Stream $idx inactive, restarting...")
//                            sc.decoderSurfaceTexture?.let{ surface ->
//                                isRestarting = true
//                                stopPlay(idx)
//
//                                MediaDataCenter.getInstance().cameraStreamManager.enableStream(idx, true)
//                                // 触发大疆putstream
//                                // 1. 创建一个离屏 SurfaceTexture
//                                val textureId = createOESTexture()
//                                val offscreenTexture = SurfaceTexture(textureId).apply {
//                                    // 设置默认缓冲区大小，可以根据实际视频分辨率
//                                    setDefaultBufferSize(960, 540)
//                                }
//                                // 2. 用 SurfaceTexture 创建 Surface
//                                val offscreenSurface = Surface(offscreenTexture)
//                                // 先触发执行大疆的putstreamsurface,3秒后关闭
//                                MediaDataCenter.getInstance().cameraStreamManager.putCameraStreamSurface(
//                                    idx,
//                                    offscreenSurface, 960,
//                                    540, ICameraStreamManager.ScaleType.CENTER_CROP
//                                )
//                                delay(3000L)
//                                MediaDataCenter.getInstance().cameraStreamManager.removeCameraStreamSurface(offscreenSurface)
//                                offscreenSurface.release()
//
//                                startStream(idx, surface)
//                                isRestarting = false
//                            }
//                        }
//                    }
//                }
//
//                repeatCount++
//                delay(repeatCount*3000L)
//            }
//        }
//    }
//}
//
//
//
//
//
//class BitReader @JvmOverloads constructor(
//    private val data: ByteArray,
//    private val startOffset: Int = 0,
//    private val endOffset: Int = data.size
//) {
//    private var byteOffset = startOffset
//    private var bitOffset = 0  // 0~7，0 表示最高位
//
//    // 剩余位数
//    val remainingBits: Int
//        get() = (endOffset - byteOffset) * 8 - bitOffset
//
//    // 是否已经读完
//    val isExhausted: Boolean
//        get() = remainingBits <= 0
//
//    // 读取单个 bit
//    fun readBit(): Int {
//        if (isExhausted) return 0  // 安全返回 0，防止崩溃
//        val bit = (data[byteOffset].toInt() shr (7 - bitOffset)) and 1
//        advance(1)
//        return bit
//    }
//
//    // 读取 n 位
//    fun readBits(n: Int): Int {
//        if (n == 0) return 0
//        if (n > 32) throw IllegalArgumentException("Cannot read more than 32 bits")
//        var value = 0
//        repeat(n) {
//            value = (value shl 1) or readBit()
//        }
//        return value
//    }
//
//    // 跳过 n 位
//    fun skipBits(n: Int) {
//        if (n <= 0) return
//        val totalBits = bitOffset + n
//        byteOffset += totalBits / 8
//        bitOffset = totalBits % 8
//        // 防止越界
//        if (byteOffset >= endOffset) {
//            byteOffset = endOffset
//            bitOffset = 0
//        }
//    }
//
//    // 标准 UE(v) 解码（最稳实现）
//    fun readUE(): Int {
//        var leadingZeros = 0
//        while (!isExhausted && readBit() == 0) {
//            leadingZeros++
//            if (leadingZeros > 32) return 0  // 防止死循环
//        }
//        if (isExhausted) return 0
//
//        val remaining = readBits(leadingZeros)
//        return (1 shl leadingZeros) - 1 + remaining
//    }
//
//    // 标准 SE(v) 解码
//    fun readSE(): Int {
//        val value = readUE()
//        return if (value and 1 == 1) (value + 1) shr 1 else -(value shr 1)
//    }
//
//    // 内部前进
//    private fun advance(bits: Int) {
//        val total = bitOffset + bits
//        byteOffset += total / 8
//        bitOffset = total % 8
//        if (byteOffset >= endOffset) {
//            byteOffset = endOffset
//            bitOffset = 0
//        }
//    }
//}
//fun skipScalingList(bits: BitReader, size: Int) {
//    var lastScale = 8
//    var nextScale = 8
//    repeat(size) {
//        if (nextScale != 0) {
//            val delta = bits.readSE()
//            nextScale = (lastScale + delta + 256) % 256
//        }
//        lastScale = if (nextScale == 0) lastScale else nextScale
//    }
//}
//
//
//
//
//
//
//
////视频流对象（没路视频流管理自己的SurfaceTexture 和Surface）
//class StreamChannel(
//    // 位置索引
//    val cameraIndex: ComponentIndexType,
//    val scope: CoroutineScope,
//    // 视频流处理回调
//    // 解码用的 SurfaceTexture
//    var decoderSurfaceTexture: SurfaceTexture? = null,
//    // 解码用的 Surface
//    var decoderSurface: Surface? = null,
//    // size变更回调
//    var surfaceSizeChangeCallback: ((Int, Int) -> Unit)? = null,
//
//    val isLiveStreamChannel:Boolean = false
//):Closeable {
//    // 是否处于初始化中
//    private var isIniting = true
//
//    // 解码用的 MediaCodec
//    @Volatile var codec: MediaCodec? = null
//    var lastDataTime:Long = System.currentTimeMillis()
//
//    // 关键：每一路流一个独立的 HandlerThread + Handler
//    private val decoderThread = HandlerThread(if(isLiveStreamChannel) "LIVE-Decoder-${cameraIndex.name}" else
//        "Decoder-${cameraIndex.name}").apply {
//        start()
//        }
//    val decoderHandler = Handler(decoderThread.looper)
//
//
//    private val decodeExecutor = Executors.newSingleThreadExecutor()
//
//    // SPS/PPS 缓存（防止先到 I 帧后到 SPS）
//    var cachedSps: ByteArray? = null
//    var cachedPps: ByteArray? = null
//    var videoWidth = 1920
//    var videoHeight = 1080
//    var isDecoderConfigured = false
//    val nalChannel: Channel<ByteArray> = Channel<ByteArray>(
//        capacity = 1,
//        onBufferOverflow = BufferOverflow.DROP_OLDEST
//    )
//    var livePusher: AlivcLivePusher? = null
//
//    var frameWidth:Int = 1920
//    var frameHeight:Int = 1080
//    var frameStride:Int = 1920
//    var frameSliceHeight:Int = 1080
//    var frameColorFormat:Int = MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar
//
//    private var imageReader: ImageReader? = null
//
//    var frameChannel: Channel<ByteArray>? = null
//    // 解析sps
//    private fun parseSps(sps:ByteArray):Pair<Int, Int>  {
//        if (sps.size < 4 || sps[0] != 0.toByte() || sps[1] != 0.toByte() || sps[2] != 0.toByte() || sps[3] != 1.toByte()) {
//            // 不是标准的 00 00 00 01 开头，跳过解析
//            return 1920 to 1080
//        }
//        val rbsp = ByteArray(sps.size)
//        var rbspSize = 0
//        // 去除 emulation_prevention_three_byte (0x03)
//        var i = 4
//        while (i < sps.size) {
//            if (i + 2 < sps.size && sps[i] == 0.toByte() && sps[i + 1] == 0.toByte() && sps[i + 2] == 3.toByte()) {
//                rbsp[rbspSize++] = sps[i++]
//                rbsp[rbspSize++] = sps[i++]
//                i++ // 跳过 0x03
//            } else {
//                rbsp[rbspSize++] = sps[i++]
//            }
//        }
//        val bits = BitReader(rbsp, 0, rbspSize)   // 跳过 00 00 00 01
//
//        bits.skipBits(8)  // 跳过 NAL Header（0x67 或 0x27）
//        val profileIdc = bits.readBits(8)           // profile_idc
//        bits.skipBits(8) // constraint_set0_flag ~ constraint_set3_flag (4 bits) + reserved_zero_4bits (4 bits)
//        bits.readBits(8) // level_idc (u8)  ← 这才是你漏读的 8 位！
//        bits.readUE()    // seq_parameter_set_id
//        // 正确判断高 profile
//        if (profileIdc in listOf(100, 110, 122, 244, 44, 83, 86, 118, 128, 138, 139, 144)) {
//            val chromaFormat = bits.readUE()
//            if (chromaFormat == 3) bits.skipBits(1)
//            bits.readUE() // bit_depth_luma_minus8
//            bits.readUE() // bit_depth_chroma_minus8
//            bits.skipBits(1) // qpprime_y_zero_transform_bypass_flag
//
//            if (bits.readBit() == 1) {
//                val count = if (chromaFormat != 3) 8 else 12
//                repeat(count) {
//                    if (bits.readBit() == 1) {
//                        val size = if (it < 6) 16 else 64
//                        skipScalingList(bits, size)
//                    }
//                }
//            }
//        }
//
//        bits.readUE() // log2_max_frame_num_minus4
//        val picOrderCntType = bits.readUE()
//
//        if (picOrderCntType == 0) {
//            bits.readUE()
//        } else if (picOrderCntType == 1) {
//            bits.skipBits(1)
//            bits.readSE()
//            bits.readSE()
//            repeat(bits.readUE()) { bits.readSE() }
//        }
//
//        bits.readUE() // max_num_ref_frames
//        bits.skipBits(1) // gaps_in_frame_num_value_allowed_flag
//
//        val picWidthInMbsMinus1 = bits.readUE()
//        val picHeightInMapUnitsMinus1 = bits.readUE()
//        val frameMbsOnlyFlag = bits.readBit() == 1
//
//        if (!frameMbsOnlyFlag) bits.skipBits(1)
//        bits.skipBits(1) // direct_8x8_inference_flag
//
//        var cropLeft = 0; var cropRight = 0; var cropTop = 0; var cropBottom = 0
//        if (bits.readBit() == 1) {
//            cropLeft = bits.readUE()
//            cropRight = bits.readUE()
//            cropTop = bits.readUE()
//            cropBottom = bits.readUE()
//        }
//
//        val width = (picWidthInMbsMinus1 + 1) * 16 - (cropLeft + cropRight) * 2
//        val height = (picHeightInMapUnitsMinus1 + 1) * 16 * (if (frameMbsOnlyFlag) 1 else 2) -
//                (cropTop + cropBottom) * 2
//
//        return width to height
//    }
//
//    // 关键函数：只有当 SPS 和 PPS 都到齐了，才允许创建解码器
//    fun tryRecreateDecoder():Boolean {
//        if (cachedSps == null || cachedPps == null) {
//            AppLog.w("StreamChannel", "$cameraIndex waiting for SPS/PPS: sps=${cachedSps != null}, pps=${cachedPps != null}")
//            return false // 有一方没到，就等！绝不强建！
//        }
//        val (currentWidth, currentHeight) = parseSps(cachedSps!!)
//
//        if (isDecoderConfigured && videoWidth == currentWidth && videoHeight == currentHeight) {
//            return false // 分辨率没变，不重建
//        }
//
//        videoWidth = currentWidth
//        videoHeight = currentHeight
//
//        decoderHandler.post {
//            try {
//                try { codec?.stop(); codec?.release(); codec = null} catch (_: Throwable) {}
//
//                isIniting = true
//                val format = MediaFormat.createVideoFormat("video/avc", videoWidth, videoHeight).apply {
//                    setByteBuffer("csd-0", ByteBuffer.wrap(cachedSps))
//                    setByteBuffer("csd-1", ByteBuffer.wrap(cachedPps))
//                    // 👇 关键设置：低延迟
//                    setInteger(MediaFormat.KEY_LOW_LATENCY, 1) // Android 10+
//// 或者（兼容旧版本）
//                    setFeatureEnabled(MediaCodecInfo.CodecCapabilities.FEATURE_LowLatency, true)
//                }
//
//                codec = MediaCodec.createDecoderByType("video/avc").apply {
//                    configure(format, decoderSurface, null, 0)
//                    start()
//                }
//
//                isDecoderConfigured = true
//                // 推给 Compose 显示
//                AppLog.d("LiveStream", "crate surfaceTexture $cameraIndex $decoderSurfaceTexture " +
//                        "${decoderSurfaceTexture?.isReleased}")
//                AppLog.i("StreamChannel", "$cameraIndex decoder created: ${videoWidth}x$videoHeight")
//
//            } catch (e: Exception) {
//                AppLog.e("StreamChannel", "$cameraIndex create decoder failed", e)
//                releaseDecoder()
//            }
//        }
//        return true
//    }
//    private var hasPrintedDebug:Boolean = false
//
//    private val onImageAvailableListener = ImageReader.OnImageAvailableListener { reader ->
//        val image = try { reader.acquireNextImage() } catch (e: Exception) {
//            AppLog.e("StreamChannel", "acquireNextImage error", e)
//            return@OnImageAvailableListener
//        } ?: return@OnImageAvailableListener
//
//        try {
//            val y = image.planes[0]
//            val u = image.planes[1]
//            val v = image.planes[2]
//
//            AppLog.i("YUV", "Y PS=${y.pixelStride} RS=${y.rowStride} ; " +
//                    "U PS=${u.pixelStride} RS=${u.rowStride} ; " +
//                    "V PS=${v.pixelStride} RS=${v.rowStride}")
//
//            val width = image.width
//            val height = image.height
//            val nv12 = ByteArrayPool.get(width * height * 3 / 2)
//
//            // 快速拷贝（在回调线程快速完成），随后立即 close(image)
//            ImageUtils.yuv420888ToNV12(image, nv12, /*flipHorizontal=*/ true)
//
//            // 现在 image 已经不再需要，可以立刻释放
//            image.close()
//
//            // 把 nv12 丢给后台去送上层/后续处理（处理 nv12 的操作不会阻塞 ImageReader）
//            decodeExecutor.execute {
//                try {
//                    frameChannel?.trySend(nv12)
//                } catch (e: Exception) {
//                    AppLog.e("StreamChannel", "worker decode failed", e)
//                }
//            }
//        } catch (e: Exception) {
//            AppLog.e("StreamChannel", "$cameraIndex onImageAvailable error", e)
//            try { image.close() } catch (_: Throwable) {}
//        }
//    }
//
//    // 关键函数：只有当 SPS 和 PPS 都到齐了，才允许创建解码器
//    fun tryRecreateDecoderV2():Boolean {
//        if (cachedSps == null || cachedPps == null) {
//            AppLog.w("StreamChannel", "$cameraIndex waiting for SPS/PPS: sps=${cachedSps != null}, pps=${cachedPps != null}")
//            return false // 有一方没到，就等！绝不强建！
//        }
//        val (currentWidth, currentHeight) = parseSps(cachedSps!!)
//
//        if (isDecoderConfigured && videoWidth == currentWidth && videoHeight == currentHeight) {
//            return false // 分辨率没变，不重建
//        }
//
//        videoWidth = currentWidth
//        videoHeight = currentHeight
//
//        decoderHandler.post {
//            try {
//                try { codec?.stop(); codec?.release(); codec = null
//                    imageReader?.close()
////                    decoderSurface?.release()
//                } catch (_: Throwable) {}
//
//                imageReader = ImageReader.newInstance(videoWidth, videoHeight,
//                    ImageFormat.YUV_420_888, 2).apply{
//                        setOnImageAvailableListener(onImageAvailableListener, decoderHandler)
//                }
//
//                // 3. 创建 Surface 并 configure
//                decoderSurface = imageReader!!.surface
//                isIniting = true
//                val format = MediaFormat.createVideoFormat("video/avc", videoWidth, videoHeight).apply {
//                    setByteBuffer("csd-0", ByteBuffer.wrap(cachedSps))
//                    setByteBuffer("csd-1", ByteBuffer.wrap(cachedPps))
//                    // 这两行是救命稻草！必须加！！
//                    setInteger(
//                        MediaFormat.KEY_COLOR_FORMAT,
//                        MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible   // 0x7F420888
//                    )
//                }
//
//                codec = MediaCodec.createDecoderByType("video/avc").apply {
//                    configure(format, decoderSurface, null, 0)
//                    start()
//                }
//
//                isDecoderConfigured = true
//                // 推给 Compose 显示
//                AppLog.d("LiveStream", "crate surfaceTexture $cameraIndex $decoderSurfaceTexture " +
//                        "${decoderSurfaceTexture?.isReleased}")
//                AppLog.i("StreamChannel", "$cameraIndex decoder created: ${videoWidth}x$videoHeight")
//            } catch (e: Exception) {
//                AppLog.e("StreamChannel", "$cameraIndex create decoder failed", e)
//                releaseDecoder()
//            }
//        }
//        return true
//    }
//    fun feedToDecoderV2(nal: ByteArray, isKeyFrame: Boolean, nalType: Int?=null,frameChannel: Channel<ByteArray>) {
////        AppLog.i("StreamChannel", "tag ${SystemClock.elapsedRealtime()}")
//        decoderHandler.post {
//            if (codec == null || !isDecoderConfigured) return@post
//            try {
//                val index = codec!!.dequeueInputBuffer(100_000) // 超时10ms
//                if (index < 0) return@post
//                val buf = codec!!.getInputBuffer(index)!!
//                buf.clear()
//                buf.put(nal)
//                val flags = when {
//                    isKeyFrame -> MediaCodec.BUFFER_FLAG_KEY_FRAME
//                    nalType == 7 || nalType == 8 -> MediaCodec.BUFFER_FLAG_CODEC_CONFIG
//                    else -> 0
//                }
//                if (flags == 0 && isIniting) {
//                    isIniting = false
//                    surfaceSizeChangeCallback?.invoke(videoWidth, videoHeight)
//                }
////                val pts = System.nanoTime() / 1000
//                codec!!.queueInputBuffer(
//                    index,
//                    0,
//                    nal.size,
//                    0, // pts，可选
//                    flags
//                )
//
//                val info = MediaCodec.BufferInfo()
//                var outIndex = codec!!.dequeueOutputBuffer(info, 10_000)
//                while (outIndex >= 0) {
//                    codec!!.releaseOutputBuffer(outIndex, true)
//                    outIndex = codec!!.dequeueOutputBuffer(info, 0)
//                }
//            } catch (e: Exception) {
//                AppLog.e("FeedNAL", "feed failed", e)
//                // 可选：重建解码器
//                isDecoderConfigured = false
//            }
//        }
//    }
//
//    fun yuv420FlexibleToNV12(
//        src: ByteArray, dst: ByteArray,
//        width: Int, height: Int, stride: Int, sliceHeight: Int, colorFormat: Int
//    ) {
//        // 如果是 NV12，直接裁掉 padding
//        var srcPos = 0
//        var dstPos = 0
//
//        // Copy Y
//        for (i in 0 until height) {
//            System.arraycopy(src, srcPos, dst, dstPos, width)
//            srcPos += stride
//            dstPos += width
//        }
//
//        // Copy UV (NV12 是 VU 交错)
//        for (i in 0 until height / 2) {
//            System.arraycopy(src, srcPos, dst, dstPos, width)  // width*1，因为 VU 成对
//            srcPos += stride
//            dstPos += width
//        }
//    }
//
//    fun feedToDecoder(nal: ByteArray, isKeyFrame: Boolean, nalType: Int?=null) {
//        decoderHandler.post {
//            if (codec == null || !isDecoderConfigured) return@post
//            try {
//                val index = codec!!.dequeueInputBuffer(10_000) // 超时10ms
//                if (index < 0) return@post
//                val buf = codec!!.getInputBuffer(index)!!
//                buf.clear()
//                buf.put(nal)
//                val flags = when {
//                    isKeyFrame -> MediaCodec.BUFFER_FLAG_KEY_FRAME
//                    nalType == 7 || nalType == 8 -> MediaCodec.BUFFER_FLAG_CODEC_CONFIG
//                    else -> 0
//                }
//                if (flags == 0 && isIniting) {
//                    isIniting = false
//                    surfaceSizeChangeCallback?.invoke(videoWidth, videoHeight)
//                }
//                val pts = System.nanoTime() / 1000
//
//                codec!!.queueInputBuffer(
//                    index,
//                    0,
//                    nal.size,
//                    pts, // pts，可选
//                    flags
//                )
//
//                val info = MediaCodec.BufferInfo()
//                var outIndex = codec!!.dequeueOutputBuffer(info, 0)
//
//                while (outIndex >= 0) {
//                    codec!!.releaseOutputBuffer(outIndex, true)
//                    outIndex = codec!!.dequeueOutputBuffer(info, 0)
//                }
//                lastDataTime = System.currentTimeMillis()
//
//            } catch (e: Exception) {
//                AppLog.e("FeedNAL", "feed failed", e)
//                // 可选：重建解码器
//                isDecoderConfigured = false
//            }
//        }
//    }
//
//    private fun releaseDecoder() {
//        AppLog.d("LiveStream", "decoderSurface $decoderSurfaceTexture ${decoderSurfaceTexture?.isReleased}")
//        // 第1步：【关键！】保存旧的引用（真正要释放的那个）
//        val oldCodec = codec
////        try { oldCodec?.stop(); oldCodec?.release(); } catch (_: Throwable) {}
////        isDecoderConfigured = false
////        // 第2步：【关键！】立刻清空成员变量 + 告诉 Compose 我没了！
//        codec = null
//        decoderHandler.post {
//            AppLog.d("LiveStream", "decoderSurface $decoderSurfaceTexture ${decoderSurfaceTexture?.isReleased} $codec" +
//                    " $decoderSurface")
//            try { oldCodec?.stop(); oldCodec?.release(); } catch (_: Throwable) {}
//            isDecoderConfigured = false
//        }
//    }
//    override fun close() {
//        // 关闭通道
//        nalChannel.close()
//        releaseDecoder()
//        livePusher = null
//        imageReader?.close()
//        imageReader = null
////        decoderSurfaceTexture?.release()
//        decoderSurfaceTexture = null
////        decoderSurface?.release()
//        decoderSurface = null
//        decoderHandler.post {
//            decoderThread.quitSafely()
//        }
//        // 等待线程真正退出（可选）
//        try {
//            decoderThread.join(2000)
//        } catch (_: InterruptedException) {}
//    }
//}
//object ByteArrayPool {
//
//    private val pool = ArrayDeque<ByteArray>()
//    private val lock = Object()
//
//    fun get(size: Int): ByteArray {
//        synchronized(lock) {
//            val it = pool.iterator()
//            while (it.hasNext()) {
//                val arr = it.next()
//                if (arr.size == size) {
//                    it.remove()
//                    return arr
//                }
//            }
//        }
//        return ByteArray(size)  // 如果没有合适的，才创建
//    }
//
//    fun recycle(buffer: ByteArray) {
//        synchronized(lock) {
//            // 最多保留 5 个，避免爆内存
//            if (pool.size < 5) pool.add(buffer)
//        }
//    }
//}
//
//object ImageUtils {
//
//    @JvmStatic
//    fun yuv420888ToNV12(image: Image, nv12: ByteArray, flipHorizontal: Boolean = false) {
//        val planes = image.planes
//        val yPlane = planes[0]
//        val uPlane = planes[1]
//        val vPlane = planes[2]
//
//        val yBuffer = yPlane.buffer
//        val uBuffer = uPlane.buffer
//        val vBuffer = vPlane.buffer
//
//        val width = image.width
//        val height = image.height
//
//        val yRowStride = yPlane.rowStride
//        val yPixelStride = yPlane.pixelStride
//
//        val uvRowStride = uPlane.rowStride
//        val uvPixelStride = uPlane.pixelStride
//
//        var pos = 0
//
//        // --- Y plane (fast path when pixelStride==1 and rowStride==width) ---
////        if (!flipHorizontal) {
////            if (yPixelStride == 1 && yRowStride == width) {
////                // fast bulk copy all Y
////                yBuffer.position(0)
////                yBuffer.get(nv12, 0, width * height)
////                pos = width * height
////            } else {
////                // row by row
////                val row = ByteArray(width)
////                for (y in 0 until height) {
////                    val rowStart = y * yRowStride
////                    if (yPixelStride == 1) {
////                        yBuffer.position(rowStart)
////                        yBuffer.get(nv12, pos, width)
////                        pos += width
////                    } else {
////                        // pixelStride != 1 (rare for Y) -> fallback per-pixel read into temp row
////                        yBuffer.position(rowStart)
////                        yBuffer.get(row, 0, width * yPixelStride) // read a block (may contain padding)
////                        // pick every pixelStride-th
////                        var ri = 0
////                        var bi = 0
////                        while (ri < width * yPixelStride) {
////                            nv12[pos++] = row[ri]
////                            ri += yPixelStride
////                            bi++
////                        }
////                    }
////                }
////            }
////        } else {
//            // horizontal flip: we must reverse each Y row
//            val row = ByteArrayPool.get(width)
//            if (yPixelStride == 1) {
//                for (y in 0 until height) {
//                    yBuffer.position(y * yRowStride)
//                    yBuffer.get(row, 0, width)
//                    // copy reversed
//                    var i = 0
//                    while (i < width) {
//                        nv12[pos + (width - 1 - i)] = row[i]
//                        i++
//                    }
//                    pos += width
//                }
//            } else {
//                // rare case: pixelStride != 1
//                for (y in 0 until height) {
//                    yBuffer.position(y * yRowStride)
//                    yBuffer.get(row, 0, width * yPixelStride)
//                    var i = 0
//                    while (i < width) {
//                        nv12[pos + (width - 1 - (i / yPixelStride))] = row[i]
//                        i += yPixelStride
//                    }
//                    pos += width
//                }
//            }
//            pos = width * height // ensure pos correct
////        }
//
//        // --- UV plane (NV12: U then V) ---
//        // nv12 pos must be at w*h
//        pos = width * height
//        val halfWidth = width / 2
//        val halfHeight = height / 2
//
//        // temp buffers for fast path
//        val tempU = if (uvPixelStride == 1 && uvRowStride == halfWidth) ByteArray(halfWidth) else null
//        val tempV = if (uvPixelStride == 1 && vPlane.rowStride == uvRowStride && uvPixelStride == 1) ByteArray(halfWidth) else null
//
//        for (row in 0 until halfHeight) {
//            val uRowStart = row * uvRowStride
//            val vRowStart = row * vPlane.rowStride
//
////            if (!flipHorizontal) {
////                if (uvPixelStride == 1 && vPlane.pixelStride == 1 && uvRowStride >= halfWidth) {
////                    // fast path: both U and V are packed with pixelStride==1
////                    uBuffer.position(uRowStart)
////                    uBuffer.get(tempU, 0, halfWidth)
////                    vBuffer.position(vRowStart)
////                    vBuffer.get(tempV, 0, halfWidth)
////
////                    // interleave U then V (NV12)
////                    var i = 0
////                    while (i < halfWidth) {
////                        nv12[pos++] = tempU!!.get(i)
////                        nv12[pos++] = tempV!!.get(i)
////                        i++
////                    }
////                } else {
////                    // general case: use absolute indexing to avoid repeated position() changes
////                    val uBase = uRowStart
////                    val vBase = vRowStart
////                    var i = 0
////                    while (i < halfWidth) {
////                        val uIndex = uBase + i * uvPixelStride
////                        val vIndex = vBase + i * vPlane.pixelStride
////                        nv12[pos++] = uBuffer.get(uIndex)
////                        nv12[pos++] = vBuffer.get(vIndex)
////                        i++
////                    }
////                }
////            } else {
//                // --- Horizontal flip: UV also must flip ---
//                // Read entire UV row to temp first
//                val rowBytes = ByteArrayPool.get(width) // U V U V ... per row
//
//                // Fill rowBytes in forward order
//                var idx = 0
//                for (i in 0 until halfWidth) {
//                    val u = uBuffer.get(uRowStart + i * uvPixelStride)
//                    val v = vBuffer.get(vRowStart + i * vPlane.pixelStride)
//                    rowBytes[idx++] = u
//                    rowBytes[idx++] = v
//                }
//
//                // Now reverse rowBytes (flip horizontally)
//                var l = 0
//                var r = width - 2
//                while (l < r) {
//                    val uL = rowBytes[l]
//                    val vL = rowBytes[l + 1]
//                    val uR = rowBytes[r]
//                    val vR = rowBytes[r + 1]
//
//                    rowBytes[l] = uR
//                    rowBytes[l + 1] = vR
//                    rowBytes[r] = uL
//                    rowBytes[r + 1] = vL
//
//                    l += 2
//                    r -= 2
//                }
//
//                // write back to nv12
//                System.arraycopy(rowBytes, 0, nv12, pos, width)
//                pos += width
//            }
////        }
//    }
//}