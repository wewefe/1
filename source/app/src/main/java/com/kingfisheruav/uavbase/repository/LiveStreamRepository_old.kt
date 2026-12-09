//package com.kingfisheruav.uavbase.repository
//
//import android.media.MediaCodec
//import android.media.MediaFormat
//import android.os.HandlerThread
//import android.view.Surface
//import com.kingfisheruav.uavbase.services.MsdkRepository
//import com.kingfisheruav.uavbase.utils.AppLog
//import dji.sdk.keyvalue.value.common.ComponentIndexType
//import dji.v5.manager.datacenter.MediaDataCenter
//import dji.v5.manager.datacenter.camera.CameraStreamManager
//import dji.v5.manager.datacenter.camera.StreamInfo
//import dji.v5.manager.interfaces.ICameraStreamManager
//import dji.v5.manager.interfaces.ICameraStreamManager.AvailableCameraUpdatedListener
//import kotlinx.coroutines.CoroutineScope
//import kotlinx.coroutines.DelicateCoroutinesApi
//import kotlinx.coroutines.Dispatchers
//import kotlinx.coroutines.SupervisorJob
//import kotlinx.coroutines.channels.Channel
//import kotlinx.coroutines.delay
//import kotlinx.coroutines.flow.MutableStateFlow
//import kotlinx.coroutines.flow.StateFlow
//import kotlinx.coroutines.flow.asStateFlow
//import kotlinx.coroutines.launch
//import java.io.Closeable
//import java.lang.ref.WeakReference
//import java.nio.ByteBuffer
//import java.util.concurrent.LinkedBlockingDeque
//import java.util.concurrent.atomic.AtomicBoolean
//import javax.inject.Inject
//import javax.inject.Singleton
//
///**
// * 视频流管理
// */
//
//interface CameraStreamCallback {
//    fun onStreamData(data: ByteArray, offset:Int, length:Int, info: StreamInfo)
//    fun onError(error: Throwable)
//}
//
//// 视频流对象
//class StreamChannel(
//    var cameraIndex: ComponentIndexType,
//
////    val buffer: ByteArrayOutputStream,
//    var surfaceRef: WeakReference<Surface>,
//    val scope: CoroutineScope,
//    @Volatile var gotSps: Boolean = false,
//    @Volatile var gotPps: Boolean = false,
////    val nalQueue: LinkedBlockingDeque<ByteArray> = LinkedBlockingDeque(200),
//    val lock:Any = Any(),
//    val callBack:CameraStreamCallback,
////    val worker: ExecutorService = Executors.newSingleThreadExecutor(),
//    // 最后更新时间
////    @Volatile var lastDataTime: Long = System.currentTimeMillis(),
//    val nalChannel: Channel<ByteArray> = Channel(Channel.UNLIMITED),
//    var videoWidth:Int = 1920,
//    var videoHeight:Int = 1080,
////    // 缓存 SPS/PPS 用于 codec 配置
////    @GuardedBy("this") var spsPpsBuffer: ByteBuffer? = null,
////    var hasCsd:Boolean = false,
////    var sps: ByteArray? = null,
////    var pps: ByteArray? = null,
//): Closeable{
//    // 1. 解码专用单线程（每路流独占）
//    private val decoderThread = HandlerThread("Decoder-${cameraIndex.name}").apply {
//        start()
//    }
//    val decoderHandler = android.os.Handler(decoderThread.looper)
//    // 2. MediaCodec 必须在 decoderThread 里创建！
//    //    推荐延迟创建，等收到 SPS/PPS 后再创建（更稳）
//    @Volatile var codec: MediaCodec? = null
//
////    // 3. 背景喂数据线程（可选，解析太重时用）
////    //    如果你解析不重，可以直接在 Default 协程里解析后 post 到 decoderHandler
////    val worker: ExecutorService = Executors.newSingleThreadExecutor { r ->
////        Thread(r, "Worker-${cameraIndex.name}").apply { isDaemon = true }
////    }
//// 4. 关键参数
//    @Volatile var lastDataTime: Long = System.currentTimeMillis()
//
////    // ========== 核心方法：从当前 Surface 断开（别人要用这个 Surface 时必须调用）==========
////    fun detachFromSurface() {
////        decoderHandler.post {
////            releaseCodecInternal()
////            surfaceRef.clear()
////            AppLog.d("StreamChannel", "$cameraIndex detached from surface")
////        }
////    }
////    // ========== 私有：释放 codec ==========
////    private fun releaseCodecInternal() {
////        try { codec?.stop() } catch (_: Throwable) {}
////        try { codec?.release() } catch (_: Throwable) {}
////        codec = null
////    }
//    override fun close() {
//        // 关闭通道
//        nalChannel.close()
//        // 释放 MediaCodec 和线程
//        decoderHandler.post {
//            codec?.stop()
//            codec?.release()
//            codec = null
//        }
//        // 清理 handler 消息
//        decoderHandler.removeCallbacksAndMessages(null)
//
//        // 安全退出线程
//        decoderThread.quitSafely()
//
//        AppLog.d("LiveStreamRepository", "${cameraIndex} StreamChannel closed")
//    }
//}
//@Singleton
//class LiveStreamRepository @Inject constructor(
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
//    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
//
//    // 飞控连接状态记录（用于判断是否执行后续逻辑）
//    private var flightConnectionState:Boolean = false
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
//    private val streamChannels = mutableMapOf<ComponentIndexType, StreamChannel>()
//
//    private var monitorInitState = false
//    private val monitorLaunched = AtomicBoolean(false)
//
//    init {
//        scope.launch(Dispatchers.IO) {
//            //监听飞控连接状态
//            flightRepository.flightControllerConnection.collect{ state ->
//                flightConnectionState = state
//                if (state) {
//                    // 注册相机监听器
//                    registerCameraUpdateListener()
//                } else {
//                    // 移除相机监听器
//                    destroyCameraUpdateListener()
//                }
//            }
//        }
//    }
//
////    // 定时检查活跃
////    fun startMonitorInactiveStreams() {
////        if (monitorInitState) {
////            return;
////        }
////        monitorInitState = true
////        scope.launch(Dispatchers.IO) {
////            while (true) {
////                if (streamListeners.isEmpty() || streamChannels.isEmpty()) {
////                    monitorInitState = false
////                    break;
////                }
////                val now = System.currentTimeMillis()
////                val channels = streamChannels.toMap()
////                channels.forEach { (idx, sc) ->
////                    if (now - sc.lastDataTime > 3000) { // 3 秒没数据
////                        AppLog.w("LiveStreamRepository", "Stream $idx inactive, restarting...")
////                        stopPlay(idx)
////                        sc.surface?.let{ surface ->
////                            startPlay(idx, surface)
////                        }
////                    }
////                }
////                delay(3000)
////            }
////        }
////    }
//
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
//    // 空 codec 用于占位，真实 configure 在收到 SPS 后做
//    private fun createEmptyCodec(): MediaCodec {
//        return MediaCodec.createDecoderByType("video/avc")
//    }
//
//    private fun initCodecWithResolution(sc: StreamChannel, width: Int, height: Int) {
//        sc.codec = MediaCodec.createDecoderByType("video/avc")
//
//        val format = MediaFormat.createVideoFormat("video/avc", width, height)
//        AppLog.d(TAG, "stream size $width $height")
//        sc.codec?.configure(format, sc.surfaceRef.get(), null, 0)
//        sc.codec?.start()
//    }
//
//    // 解析sps
//    private fun parseSps(sps:ByteArray):Pair<Int, Int>  {
//        // 你可以用真正的 H264 SPS parser
//        // 这是最简化（不完全）的示例：
////        return Pair(1280, 720)
//        val bits = BitReader(sps, 4)   // 跳过 00 00 00 01
//
//        bits.readBits(8)  // NAL header (for SPS = 0x67)
//
//        val profileIdc = bits.readBits(8)
//        bits.readBits(8)  // constraints flags + reserved
//        val levelIdc = bits.readBits(8)
//
//        // seq_parameter_set_id
//        bits.readUE()
//
//        var chromaFormatIdc = 1
//        if (profileIdc == 100 || profileIdc == 110 ||
//            profileIdc == 122 || profileIdc == 244 ||
//            profileIdc == 44  || profileIdc == 83  ||
//            profileIdc == 86  || profileIdc == 118 ||
//            profileIdc == 128 || profileIdc == 138 ||
//            profileIdc == 144) {
//
//            chromaFormatIdc = bits.readUE()
//            if (chromaFormatIdc == 3) {
//                bits.readBits(1) // separate_colour_plane_flag
//            }
//            bits.readUE() // bit_depth_luma_minus8
//            bits.readUE() // bit_depth_chroma_minus8
//            bits.readBits(1) // qpprime_y_zero_transform_bypass_flag
//            val scalingMatrixPresent = bits.readBits(1)
//            if (scalingMatrixPresent == 1) {
//                val count = if (chromaFormatIdc != 3) 8 else 12
//                repeat(count) {
//                    val present = bits.readBits(1)
//                    if (present == 1) {
//                        skipScalingList(bits, if (it < 6) 16 else 64)
//                    }
//                }
//            }
//        }
//
//        bits.readUE() // log2_max_frame_num_minus4
//        val picOrderCntType = bits.readUE()
//
//        if (picOrderCntType == 0) {
//            bits.readUE() // log2_max_pic_order_cnt_lsb_minus4
//        } else if (picOrderCntType == 1) {
//            bits.readBits(1) // delta_pic_order_always_zero_flag
//            bits.readSE()    // offset_for_non_ref_pic
//            bits.readSE()    // offset_for_top_to_bottom_field
//            val count = bits.readUE()
//            repeat(count) { bits.readSE() }
//        }
//
//        bits.readUE() // max_num_ref_frames
//        bits.readBits(1) // gaps_in_frame_num_value_allowed_flag
//
//        val picWidthInMbsMinus1 = bits.readUE()
//        val picHeightInMapUnitsMinus1 = bits.readUE()
//
//        val frameMbsOnlyFlag = bits.readBits(1)
//        if (frameMbsOnlyFlag == 0) {
//            bits.readBits(1) // mb_adaptive_frame_field_flag
//        }
//        bits.readBits(1) // direct_8x8_inference_flag
//
//        // frame_cropping_flag
//        val cropping = bits.readBits(1)
//        var cropLeft = 0
//        var cropRight = 0
//        var cropTop = 0
//        var cropBottom = 0
//        if (cropping == 1) {
//            cropLeft = bits.readUE()
//            cropRight = bits.readUE()
//            cropTop = bits.readUE()
//            cropBottom = bits.readUE()
//        }
//
//        val width = ((picWidthInMbsMinus1 + 1) * 16) - (cropLeft * 2) - (cropRight * 2)
//        val height = ((picHeightInMapUnitsMinus1 + 1) * 16 * (if (frameMbsOnlyFlag == 1) 1 else 2)) -
//                (cropTop * 2) - (cropBottom * 2)
//
//        return Pair(width, height)
//    }
//
//    // 解码器处理
//    private fun feedToDecoder(sc: StreamChannel, nal: ByteArray, isConfig: Boolean) {
//        val codec = sc.codec ?: return
//
//        val index = codec.dequeueInputBuffer(10_000)
//        if (index < 0) return
//
//        val buf = codec.getInputBuffer(index) ?: return
//        buf.clear()
//        buf.put(nal)
//
//        val pts = System.nanoTime() / 1000
//        val flags = if (isConfig) MediaCodec.BUFFER_FLAG_CODEC_CONFIG else 0
//
//        codec.queueInputBuffer(index, 0, nal.size, pts, flags)
//
//        val info = MediaCodec.BufferInfo()
//        var outIndex = codec.dequeueOutputBuffer(info, 0)
//
//        while (outIndex >= 0) {
//            codec.releaseOutputBuffer(outIndex, true)
//            outIndex = codec.dequeueOutputBuffer(info, 0)
//        }
//        sc.lastDataTime = System.currentTimeMillis()
//    }
//
//
//
//    // 处理nal
//    private fun processNal(sc: StreamChannel, nal: ByteArray) {
//        if (nal.size < 5) return
//
//        val nalType = nal[4].toInt() and 0x1F
//        when (nalType) {
//
//            7 -> { // SPS
//                val (width, height) = parseSps(nal)
//                if (!sc.gotSps) {
//                    initCodecWithResolution(sc, width, height)
//                    feedToDecoder(sc, nal, isConfig = true)
//                    sc.gotSps = true
//                }
//            }
//
//            8 -> { // PPS
//                if (sc.gotSps && !sc.gotPps) {
//                    feedToDecoder(sc, nal, isConfig = true)
//                    sc.gotPps = true
//                }
//            }
//
//            else -> {
//                if (sc.gotSps && sc.gotPps) {
//                    feedToDecoder(sc, nal, isConfig = false)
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
//    // 开始推流
//    @OptIn(DelicateCoroutinesApi::class)
//    fun startPlay(cameraComponentIndexType: ComponentIndexType,
//                  surface: Surface) {
//        AppLog.d(TAG, "startPlay $cameraComponentIndexType")
//        // 如果订阅的视频，不再validStream中。表示视频流还没有准备好，则不进行订阅
//        if (!flightConnectionState || !_availableCameras.value.contains(cameraComponentIndexType)) {
//            AppLog.d("LiveStreamRepository", "startPlay invalid stream $cameraComponentIndexType ${_availableCameras.value}")
//            return
//        }
//        val existSc = streamChannels[cameraComponentIndexType]
//        if (existSc != null && existSc.surfaceRef.get() == surface) {
//            return
//        }
////        val currentCameras = _availableCameras.value
////        AppLog.d("LiveStreamRepository", "validStream $currentCameras")
//
//
//            // 启动
//        val streamCallBack = object: CameraStreamCallback{
//            override fun onStreamData(data: ByteArray, offset:Int, length:Int, info: StreamInfo) {
//                val sc = streamChannels[cameraComponentIndexType] ?: return
////                AppLog.d("StreamRepositoryReceive", "receive $cameraComponentIndexType $length")
//                sc.lastDataTime = System.currentTimeMillis()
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
////                synchronized(sc.lock) {
////                    sc.buffer.write(data)
////                    val bytes = sc.buffer.toByteArray()
////                    var readPos = 0
////                    // 找所有NAL start code
////                    while(true) {
////                        val nextNal = findNextNalStartCode(bytes, readPos+4)
////                        if (nextNal == -1) break
////                        val nal = bytes.copyOfRange(readPos, nextNal)
////                        offerWithDropOldest(sc.nalQueue, nal)
////                        readPos = nextNal
////                    }
////                    // 清理buffer多余部分
////                    sc.buffer.reset()
////                    sc.buffer.write(bytes, readPos, bytes.size-readPos)
////                }
//            }
//
//            override fun onError(error: Throwable) {
//                AppLog.e("LiveStreamRepository", "streamhandle error", error)
//            }
//        }
//        val channelScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
//
//        // 初始化streamChannel
//        val streamChannel = StreamChannel(
//            cameraIndex = cameraComponentIndexType,
//                                surfaceRef = WeakReference(surface),
//                                scope = channelScope,
//                                callBack = streamCallBack
//        );
//
//        streamChannels[cameraComponentIndexType] = streamChannel
//
//        // 启动 NAL 消费协程
//        launchNalConsumer(cameraComponentIndexType, streamChannel)
////        // 启动单线程消费 loop（阻塞取）
////        streamChannel.worker.submit {
////            // 消费线程主循环
////            while (!Thread.currentThread().isInterrupted) {
////                try {
////                    // 阻塞等待下一个 nal（超时可调整）
////                    val nal = streamChannel.nalQueue.poll(100, TimeUnit.MILLISECONDS) ?: continue
////                    // 处理（确保所有 codec 操作都在这个线程）
////                    try {
////                        processNal(streamChannel, nal)
////                    } catch (ce: Exception) {
////                        // 处理 codec 异常：释放并重建（以最新 sps/pps）
////                        ce.printStackTrace()
////                        try {
////                            streamChannel.codec?.let {
////                                it.stop()
////                                it.reset()
////                                it.release()
////                            }
////                        } catch (t: Throwable) { /* ignore */ }
////                        streamChannel.codec = null
////                        streamChannel.gotSps = false
////                        streamChannel.gotPps = false
////                        // 继续循环，等待新的 sps/pps 来重建 codec
////                    } catch (e: Throwable) {
////                        e.printStackTrace()
////                    }
////                } catch (ie: InterruptedException) {
////                    Thread.currentThread().interrupt()
////                }
////            }
////        }
//
//        // 判断注册视频流监听器（如果有监听器，则不用执行）
//        if(!streamListeners.containsKey(cameraComponentIndexType)) {
//            AppLog.d("LiveStreamRepository", "listenStream $cameraComponentIndexType")
//
//            val listenerStream = ICameraStreamManager.ReceiveStreamListener { data, offset, length, info ->
////                AppLog.i("LiveStreamRepository", "$cameraComponentIndexType offset $offset length $length info $info " +
////                        "data $data")
//                streamChannels[cameraComponentIndexType]?.callBack?.onStreamData(data, offset, length, info)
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
//                    }
//                }
////                // 写入临时缓冲区
////                if (bufferPos + packet.size > MAX_BUFFER_SIZE) {
////                    AppLog.w(TAG, "NAL buffer overflow, resetting")
////                    buffer.clear()
////                    bufferPos = 0
////                }
////                buffer.put(packet, 0, packet.size)
////                bufferPos += packet.size
//
////                // 尝试提取 NAL 单元（支持 3/4-byte start code）
////                val nalUnits = extractNalUnits(buffer.array(), bufferPos)
////                for (nal in nalUnits) {
////                    processNalUnit(sc, nal)
////                }
//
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
////        synchronized(sc.lock) {
//////                    sc.buffer.write(data)
//////                    val bytes = sc.buffer.toByteArray()
//////                    var readPos = 0
//////                    // 找所有NAL start code
//////                    while(true) {
//////                        val nextNal = findNextNalStartCode(bytes, readPos+4)
//////                        if (nextNal == -1) break
//////                        val nal = bytes.copyOfRange(readPos, nextNal)
//////                        offerWithDropOldest(sc.nalQueue, nal)
//////                        readPos = nextNal
//////                    }
//////                    // 清理buffer多余部分
//////                    sc.buffer.reset()
//////                    sc.buffer.write(bytes, readPos, bytes.size-readPos)
//////                }
////
////        var i = 0
////        while (i < limit) {
////            // 查找 start code (0x000001 or 0x00000001)
////            var start = -1
////            if (i <= limit - 3 && data[i] == 0.toByte() && data[i + 1] == 0.toByte() && data[i + 2] == 1.toByte()) {
////                start = i + 3
////                i += 3
////            } else if (i <= limit - 4 && data[i] == 0.toByte() && data[i + 1] == 0.toByte() && data[i + 2] == 0.toByte() && data[i + 3] == 1.toByte()) {
////                start = i + 4
////                i += 4
////            } else {
////                i++
////                continue
////            }
////
////            // 找下一个 start code
////            var next = limit
////            var j = i
////            while (j <= limit - 3) {
////                if ((data[j] == 0.toByte() && data[j + 1] == 0.toByte() && data[j + 2] == 1.toByte()) ||
////                    (j <= limit - 4 && data[j] == 0.toByte() && data[j + 1] == 0.toByte() && data[j + 2] == 0.toByte() && data[j + 3] == 1.toByte())) {
////                    next = j
////                    break
////                }
////                j++
////            }
////
////            val nal = data.copyOfRange(start - (if (data[start - 4] == 0.toByte()) 4 else 3), next)
////            nals.add(nal)
////            i = next
////        }
////        return nals
//    }
//
//    // ==================== NAL 处理 ====================
//    private fun extractNalUnits(data: ByteArray, limit: Int): List<ByteArray> {
//        val nals = mutableListOf<ByteArray>()
//        var i = 0
//        while (i < limit) {
//            // 查找 start code (0x000001 or 0x00000001)
//            var start = -1
//            if (i <= limit - 3 && data[i] == 0.toByte() && data[i + 1] == 0.toByte() && data[i + 2] == 1.toByte()) {
//                start = i + 3
//                i += 3
//            } else if (i <= limit - 4 && data[i] == 0.toByte() && data[i + 1] == 0.toByte() && data[i + 2] == 0.toByte() && data[i + 3] == 1.toByte()) {
//                start = i + 4
//                i += 4
//            } else {
//                i++
//                continue
//            }
//
//            // 找下一个 start code
//            var next = limit
//            var j = i
//            while (j <= limit - 3) {
//                if ((data[j] == 0.toByte() && data[j + 1] == 0.toByte() && data[j + 2] == 1.toByte()) ||
//                    (j <= limit - 4 && data[j] == 0.toByte() && data[j + 1] == 0.toByte() && data[j + 2] == 0.toByte() && data[j + 3] == 1.toByte())) {
//                    next = j
//                    break
//                }
//                j++
//            }
//
//            val nal = data.copyOfRange(start - (if (data[start - 4] == 0.toByte()) 4 else 3), next)
//            nals.add(nal)
//            i = next
//        }
//        return nals
//    }
//
////    // 替换 processNalUnit 函数
////    private fun processNalUnit(sc: StreamChannel, fullNalWithStartCode: ByteArray) {
////        if (fullNalWithStartCode.size < 5) return
////
////        // 剥离 start code (0x00000001 或 0x000001)
////        val payloadStart = when {
////            fullNalWithStartCode.size >= 4 && fullNalWithStartCode[0] == 0.toByte() &&
////                    fullNalWithStartCode[1] == 0.toByte() &&
////                    fullNalWithStartCode[2] == 0.toByte() &&
////                    fullNalWithStartCode[3] == 1.toByte() -> 4
////            fullNalWithStartCode.size >= 3 && fullNalWithStartCode[0] == 0.toByte() &&
////                    fullNalWithStartCode[1] == 0.toByte() &&
////                    fullNalWithStartCode[2] == 1.toByte() -> 3
////            else -> {
////                AppLog.w(TAG, "Invalid NAL start code")
////                return
////            }
////        }
////
////        val nalPayload = fullNalWithStartCode.copyOfRange(payloadStart, fullNalWithStartCode.size)
////        if (nalPayload.isEmpty()) return
////
////        val nalType = nalPayload[0].toInt() and 0x1F
////
////        when (nalType) {
////            7 -> { // SPS
////                if (sc.sps == null) {
////                    sc.sps = nalPayload
////                    AppLog.d(TAG, "SPS extracted, len=${nalPayload.size}")
////                    tryBuildCsd(sc)
////                }
////            }
////            8 -> { // PPS
////                if (sc.pps == null) {
////                    sc.pps = nalPayload
////                    AppLog.d(TAG, "PPS extracted, len=${nalPayload.size}")
////                    tryBuildCsd(sc)
////                }
////            }
////            in 1..5 -> { // VCL NAL (IDR/non-IDR)
////                if (!sc.hasCsd) {
////                    // 等待 SPS/PPS 到齐，否则丢弃
////                    AppLog.w(TAG, "Dropping VCL NAL before SPS/PPS ready")
////                    return
////                }
////                feedToDecoder(sc, fullNalWithStartCode) // 注意：送入解码器仍需带 start code！
////            }
////            else -> {
////                // 可选：忽略 SEI/AUD 等
////                // AppLog.d(TAG, "Ignoring NAL type $nalType")
////            }
////        }
////    }
////
////    private fun tryBuildCsd(sc: StreamChannel) {
////        if (sc.sps != null && sc.pps != null && !sc.hasCsd) {
////            // 构建 csd-0: SPS + PPS (原始 payload，无 start code)
////            val csdBuffer = ByteBuffer.allocate(sc.sps!!.size + sc.pps!!.size)
////            csdBuffer.put(sc.sps!!)
////            csdBuffer.put(sc.pps!!)
////            csdBuffer.flip()
////
////            synchronized(sc) {
////                sc.spsPpsBuffer = csdBuffer
////            }
////            sc.hasCsd = true
////            AppLog.i(TAG, "csd-0 built successfully")
////
////            // 初始化解码器
////            initializeCodecIfNeeded(sc)
////        }
////    }
//
////    private fun initializeCodecIfNeeded(sc: StreamChannel) {
////        if (sc.codec != null) return
////
////        val surface = sc.surfaceRef.get() ?: return
////        sc.codec = try {
////            val format = MediaFormat.createVideoFormat("video/avc", sc.videoWidth, sc.videoHeight)
////            synchronized(sc) {
////                sc.spsPpsBuffer?.let { csd ->
////                    format.setByteBuffer("csd-0", csd)
////                }
////            }
////            val codec = MediaCodec.createDecoderByType("video/avc")
////            codec.configure(format, surface, null, 0)
////            codec.start()
////            codec
////        } catch (e: Exception) {
////            AppLog.e(TAG, "Failed to init codec", e)
////            null
////        }
////    }
//
////    private fun feedToDecoder(sc: StreamChannel, nal: ByteArray) {
////        val codec = sc.codec ?: return
////        try {
////            val inputBufferId = codec.dequeueInputBuffer(10_000)
////            if (inputBufferId >= 0) {
////                val inputBuffer = codec.getInputBuffer(inputBufferId)
////                inputBuffer?.clear()
////                inputBuffer?.put(nal)
////                codec.queueInputBuffer(inputBufferId, 0, nal.size, System.nanoTime() / 1000, 0)
////            }
////
////            // Drain output (render to surface)
////            val info = MediaCodec.BufferInfo()
////            var outputBufferId: Int
////            do {
////                outputBufferId = codec.dequeueOutputBuffer(info, 0)
////                if (outputBufferId >= 0) {
////                    codec.releaseOutputBuffer(outputBufferId, true)
////                }
////            } while (outputBufferId >= 0)
////
////        } catch (e: Exception) {
////            AppLog.e(TAG, "Decoder error", e)
////            resetCodec(sc)
////        }
////    }
//
////    private fun resetCodec(sc: StreamChannel) {
////        try {
////            sc.codec?.stop()
////            sc.codec?.release()
////        } catch (e: Exception) {
////            AppLog.e(TAG, "Error releasing codec", e)
////        } finally {
////            sc.codec = null
////            synchronized(sc) {
////                sc.spsPpsBuffer = null
////            }
////        }
////    }
//
//    // ==================== 监控 ====================
//    private fun startMonitorInactiveStreams() {
//        if (!monitorLaunched.compareAndSet(false, true)) return
//
//        scope.launch {
//            try {
//                while (streamChannels.isNotEmpty()) {
//                    delay(INACTIVE_TIMEOUT_MS)
//                    val now = System.currentTimeMillis()
//                    streamChannels.entries.toList().forEach { (idx, sc) ->
//                        if (now - sc.lastDataTime > INACTIVE_TIMEOUT_MS) {
//                            AppLog.w(TAG, "Stream $idx inactive, restarting...")
//                            stopPlay(idx)
//                            sc.surfaceRef.get()?.let { surface ->
//                                startPlay(idx, surface)
//                            }
//                        }
//                    }
//                }
//            } finally {
//                monitorLaunched.set(false)
//            }
//        }
//    }
//
//
//
//    // 停止推流
//    fun stopPlay(componentIndexType: ComponentIndexType) {
//        AppLog.d("LiveStreamRepository", "stopPlay $componentIndexType")
//
//        val sc = streamChannels[componentIndexType]
//        if (sc != null) {
//            sc.close()
////            // 停止消费线程
////            sc.worker.shutdown()
////            try {
////                sc.worker.awaitTermination(500, TimeUnit.MILLISECONDS)
////            } catch (e: Exception) {}
////            // 清空队列
////            sc.nalQueue.clear()
////            // 停止并释放codec
////            try {
////                sc.codec?.stop()
////            } catch (_: Throwable) {}
////            try {
////                sc.codec?.release()
////            } catch (_: Throwable) {}
////            sc.codec = null
//            // 移除streamChannel
//            streamChannels.remove(componentIndexType)
//        }
//
//        if (streamChannels[componentIndexType] == null) {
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
//    // 切换推流
//    fun switchSurface(componentIndexType: ComponentIndexType, surface: Surface) {
//        AppLog.d("LiveStreamRepository", "switchSurface $componentIndexType")
//
//        val sc = streamChannels[componentIndexType] ?: return
//
//        sc.decoderHandler.post{
//            sc.codec?.stop()
//            sc.codec?.release()
//            sc.codec = null
//            sc.gotSps = false
//            sc.gotPps = false
//            sc.surfaceRef = WeakReference(surface)
//        }
////        sc.gotSps = false
////        sc.gotPps = false
//        // 1. 清空队列和缓存
////        sc.nalChan
//        // 1. 停止当前 codec，但不移除回调，不停 worker
////        try {
////            sc.codec?.stop()
////        } catch (_: Throwable) {}
////        try {
////            sc.codec?.release()
////        } catch (_: Throwable) {}
////
////        sc.codec = null
////        sc.codec?.setOutputSurface(surface)
////        sc.gotSps = false
////        sc.gotPps = false
////        sc.surfaceRef = WeakReference(surface)
//    }
//}
//
//class BitReader(private val data: ByteArray, startOffset: Int = 0) {
//    private var byteOffset = startOffset
//    private var bitOffset = 0
//
//    fun readBits(n: Int): Int {
//        var value = 0
//        repeat(n) {
//            value = value shl 1
//            value = value or readBit()
//        }
//        return value
//    }
//
//    private fun readBit(): Int {
//        val bit = (data[byteOffset].toInt() shr (7 - bitOffset)) and 1
//        bitOffset++
//        if (bitOffset == 8) {
//            bitOffset = 0
//            byteOffset++
//        }
//        return bit
//    }
//
//    // 读取无符号 Exp-Golomb
//    fun readUE(): Int {
//        var zeros = 0
//        while (readBit() == 0) zeros++
//
//        var value = 1
//        repeat(zeros) {
//            value = (value shl 1) or readBit()
//        }
//        return value - 1
//    }
//
//    // 读取有符号 Exp-Golomb
//    fun readSE(): Int {
//        val ueVal = readUE()
//        val sign = if (ueVal % 2 == 0) -1 else 1
//        return sign * ((ueVal + 1) / 2)
//    }
//}
//
//// scaling list 跳过
//fun skipScalingList(bits: BitReader, size: Int) {
//    var last = 8
//    var next = 8
//    repeat(size) {
//        if (next != 0) {
//            val delta = bits.readSE()
//            next = (last + delta + 256) % 256
//        }
//        last = if (next == 0) last else next
//    }
//}
