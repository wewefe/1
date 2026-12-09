package com.kingfisheruav.uavbase.repository

import android.content.Context
import com.kingfisheruav.uavbase.BuildConfig
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.kingfisheruav.uavbase.db.entity.LocalMetharenDO
import com.kingfisheruav.uavbase.db.entity.MessageRetryDO
import com.kingfisheruav.uavbase.models.dto.MessageRetryDTO
import com.kingfisheruav.uavbase.models.dto.PayloadChannelMsgDTO
import com.kingfisheruav.uavbase.models.dto.PayloadDTO
import com.kingfisheruav.uavbase.models.dto.PayloadMediaMsgContentDTO
import com.kingfisheruav.uavbase.models.dto.mqtt.AlarmImageMsgDTO
import com.kingfisheruav.uavbase.modules.GsonSingleton
import com.kingfisheruav.uavbase.services.MessageRetryService
import com.kingfisheruav.uavbase.services.MqttManager
import com.kingfisheruav.uavbase.services.MqttManager.Companion.PUB_DATA_TOPIC_PREFIX
import com.kingfisheruav.uavbase.services.MqttManager.Companion.PUB_IMDATA_TOPIC_PREFIX
import com.kingfisheruav.uavbase.services.PayloadService
import com.kingfisheruav.uavbase.services.PhotoReceiptStore
import com.kingfisheruav.uavbase.db.entity.PhotoGenerationReceipt
import kotlinx.coroutines.CancellationException
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.ConfigConstant
import com.kingfisheruav.uavbase.utils.ConstantUtil
import dagger.hilt.android.qualifiers.ApplicationContext
import dji.sdk.keyvalue.key.CameraKey
import dji.sdk.keyvalue.key.KeyTools
import dji.sdk.keyvalue.value.camera.CameraMode
import dji.sdk.keyvalue.value.camera.CameraType
import dji.sdk.keyvalue.value.camera.GeneratedMediaFileInfo
import dji.sdk.keyvalue.value.camera.MediaFileType
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.sdk.keyvalue.value.common.EmptyMsg
import dji.sdk.keyvalue.value.product.ProductType
import dji.v5.common.callback.CommonCallbacks
import dji.v5.common.callback.CommonCallbacks.CompletionCallback
import dji.v5.common.callback.CommonCallbacks.CompletionCallbackWithParam
import dji.v5.common.error.IDJIError
import dji.v5.manager.KeyManager
import dji.v5.manager.datacenter.media.MediaFile
import dji.v5.manager.datacenter.media.MediaFileFilter
import dji.v5.manager.datacenter.media.MediaFileListDataSource
import dji.v5.manager.datacenter.media.MediaManager
import dji.v5.manager.datacenter.media.PullMediaFileListParam
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import io.minio.MinioClient
import io.minio.PutObjectArgs
import io.minio.credentials.StaticProvider
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.io.FileOutputStream
import java.io.FileInputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.LinkedBlockingQueue
import javax.inject.Inject
import javax.inject.Singleton

private data class MediaUploadCredential(
    val uploadUrl: String?,
    val bucket: String?,
    val objectKey: String?,
    val objectKeyIsPrefix: Boolean,
    val provider: String?,
    val expire: Long?,
    val endpoint: String?,
    val region: String?,
    val accessKey: String?,
    val secretKey: String?,
    val sessionToken: String?,
    val expireAt: Long?
)

@OptIn(FlowPreview::class)
@Singleton
class MediaRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val flightRepository: FlightRepository,
    private val payloadRepository: PayloadRepository,
    private val deviceInfoRepository: DeviceInfoRepository,
    private val mqttManager: MqttManager,
    private val messageRetryService: MessageRetryService,
    private val payloadService: PayloadService,
    private val photoReceiptStore: PhotoReceiptStore
) {
    companion object {
        private const val TAG = "MediaRepository"
        private const val PSDK_WIDGET_ARCHIVE_PREFIX = "rc_widget"
        private const val MEDIA_UPLOAD_CREDENTIAL_REFRESH_BEFORE_EXPIRE_MS = 5 * 60 * 1000L
        private const val MEDIA_UPLOAD_CREDENTIAL_DEFAULT_TTL_MS = 30 * 60 * 1000L
    }

    // 监听器holder
    private val baseHolder = Any()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // 添加了相机监听器的位置
    private var _cameraListeners = mutableListOf<ComponentIndexType>()

    /**
     * 是否拍照中
     */
    private val _isShooting = MutableStateFlow(false)
    val isShooting: StateFlow<Boolean> = _isShooting.asStateFlow()

    /**
     * 是否录像中
     */
    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()
    // 最后一次记录的录像状态
    var isRecordingLastState:Boolean?=null
    /**
     * 录像时间
     */
    private val _recordTimeMap = MutableStateFlow<Map<ComponentIndexType,Int>>(emptyMap())
    val recordTimeMap: StateFlow<Map<ComponentIndexType,Int>> = _recordTimeMap.asStateFlow()

    // 是否有待上传文件
    private val _haveWaitSyncData = MutableStateFlow(false)
    val haveWaitSyncData: StateFlow<Boolean> = _haveWaitSyncData.asStateFlow()

    // 完整开始拍照、结束拍照数据对象处理
    private val _shootingStatus = MutableStateFlow(false)
    val shootingStatus: StateFlow<Boolean> = _isRecording.asStateFlow()
    private val alarmPhotoOrigins = ConcurrentHashMap<ComponentIndexType, PayloadRepository.AlarmPhotoEvent>()

    private fun takeAlarmPhotoOrigin(index: ComponentIndexType) = alarmPhotoOrigins.remove(index)
        ?.takeIf { it.candidate.generation == payloadRepository.alarmSnapshotInitialization.connection.value?.generation }
        ?.record

    private val _componentIndexRecordingIndexList = MutableStateFlow<Map<PayloadDTO,MutableList<Int>>>(emptyMap())


    // 临时拍照token，用于判断是否是上一次开始拍照
    private var takePhotoToken:String? = null
    private var takePhotoHandleJob:Job?= null

    // 临时数据：录像开始时记录临时值，录像结束时更新临时值并处理保存
    var tmpRecordingData: MessageRetryDO? = null
    // 临时数据：录像结束时间值（当录像结束时，取得的recordingTime的最大值）
    var tmpRecordingTime:Int = 0

    // 临时数据：媒体拍照、录像完成后；入库时如果是空索引，则保存到这个临时对象中； 负载发消息过来后解析媒体文件名称；
    var tmpWaitUpdateMediaData:MessageRetryDO? = null

    // 优化拍照逻辑方案,使用队列保存2024-09-19
    val photoHandleQueue = LinkedBlockingQueue<MessageRetryDTO>(10000)

    // 创建队列Channel 用来存放媒体文件同步任务（从负载同步过来的媒体文件创建任务）:目前只处理照片
    val payloadChannel = Channel<PayloadChannelMsgDTO>(10000)

    // 创建队列Channel 用来存放媒体文件同步任务:目前只处理照片(补充处理数据，相对payloadChannel 延迟3秒执行)
    val afterPayloadChannel = Channel<PayloadChannelMsgDTO>(10000)

    private var isHandlingMediaSync = false
    private var activeMediaSyncJob: Job? = null
    @Volatile
    private var activePullMediaFile: MediaFile? = null
    private var manualPauseJob: Job? = null
    private var upgradePauseActive = false
    private val _mediaSyncPaused = MutableStateFlow(false)
    val mediaSyncPaused: StateFlow<Boolean> = _mediaSyncPaused.asStateFlow()
    private val _mediaSyncInProgress = MutableStateFlow(false)
    val mediaSyncInProgress: StateFlow<Boolean> = _mediaSyncInProgress.asStateFlow()
    @Volatile
    private var mediaSyncClearVersion = 0L
    private var mediaSyncRetryJob: Job? = null
    private val httpClient = OkHttpClient()
    private val pendingMediaCredentialRequests = ConcurrentHashMap<String, CompletableDeferred<MediaUploadCredential?>>()
    private val mediaUploadCredentialCache = ConcurrentHashMap<String, MediaUploadCredential>()

    private val photoAssociation = PayloadPhotoAssociation(
        photoReceiptStore, payloadService, payloadRepository::samePhotoSource, payloadRepository::staticMediaOrigin,
        { payloadRepository.adjustDbData(it).ch4 ?: 0f }, { setHaveWaitSyncData(true) }, ::syncCh4RecordWithImage,
        missingVersion = payloadRepository::missingPhotoVersion
    )

    private fun processPhoto(receipt: PhotoGenerationReceipt) = scope.launch {
        repeat(3) { attempt ->
            try {
                val current = photoReceiptStore.receipts.get(receipt.key) ?: return@launch
                if (current.status != "pending") return@launch
                photoAssociation.process(current)
                return@launch
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLog.e(TAG, "photo association error port=${receipt.port} order=${receipt.order} attempt=${attempt + 1}", e)
                if (attempt < 2) delay(100)
            }
        }
        runCatching { photoReceiptStore.receipts.finishLocal(receipt.key) }
            .onFailure { AppLog.e(TAG, "photo remains pending for recovery order=${receipt.order}", it) }
    }

    private suspend fun acceptPhoto(notice: PayloadPhotoNotice) {
        val receipt = notice.receipt
        repeat(3) { attempt ->
            try {
                val first = photoReceiptStore.register(receipt, notice.binding, notice.clearGeneration)
                AppLog.d(TAG, "photo receipt port=${receipt.port} order=${receipt.order} received=${receipt.receivedAt} new=$first")
                if (first) processPhoto(receipt)
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLog.e(TAG, "photo receipt write failed port=${receipt.port} order=${receipt.order} attempt=${attempt + 1}", e)
                if (attempt < 2) delay(100)
            }
        }
        // Preserve the existing media association path if local receipt storage is unavailable.
        if (notice.clearGeneration != photoReceiptStore.generation || !payloadRepository.samePhotoSource(receipt)) return
        productChannelMsg(PayloadChannelMsgDTO(PayloadChannelMsgDTO.PAYLOAD_MSG_TYPE_MEDIA,
            PayloadMediaMsgContentDTO(receipt.fileName, receipt.order, receipt.version, receipt.receivedAt,
                receipt.gateway.orEmpty(), receipt.sourceVersion, receipt.staticVersion)))
    }

    init {
        startChannelConsumer()
        startAfterChannelConsumer()
        scope.launch {
            if (!BuildConfig.PHOTO_GENERATION_RECEIPTS) return@launch
            // Finish recovery before accepting live events, so an in-flight row has one owner.
            try {
                photoReceiptStore.receipts.pending().forEach { receipt ->
                    if (receipt.deadline < System.currentTimeMillis()) photoReceiptStore.receipts.finishLocal(receipt.key)
                    else processPhoto(receipt)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLog.e(TAG, "photo receipt recovery failed", e)
            }
            payloadRepository.payloadPhotos.collect(::acceptPhoto)
        }
        _cameraListeners.clear()
        scope.launch {
            combine(
                payloadRepository.payloadMap,
                payloadRepository.ch4ComponentIndex
            ) { payloadMap, _ ->
                payloadMap
            }.debounce(1000).collect { payloadMap ->
                val currentIndexList = mutableListOf<ComponentIndexType>()
                // 判断是否移除监听
                _cameraListeners.forEach { sourceIndex ->
                    val sourcePayload = payloadMap[sourceIndex]
                    if (!shouldListenDjiCamera(sourceIndex, sourcePayload)) {
                        // 移除监听器
                        stopCameraListener(sourceIndex)
                    }
                }
                // 判断添加监听器
                payloadMap.forEach { (index, payloadDTO) ->
                    if (shouldListenDjiCamera(index, payloadDTO)) {
                        currentIndexList.add(index)
                        if (!_cameraListeners.contains(index)) {
                            // 添加监听器
                            startCameraListener(index)
                        }
                    }
                }
                _cameraListeners = currentIndexList
            }
        }

        scope.launch{
            payloadRepository.mediaFileMsg.collect{ mediaFileMsg ->
                mediaFileMsg?.let{
                    handlePayloadDataNewMediaFile(mediaFileMsg)
                }
            }
        }

        scope.launch{
            _isRecording.debounce(300).collect{ recordState ->
                payloadRepository.ch4PayloadRecord.value?.let{ ch4Record ->
                    if (isRecordingLastState == false && recordState) {
                        // 开启录像
                        mqttManager.pubVideoRecordStateMsg(ch4Record, true)
                    } else if (isRecordingLastState == true && !recordState) {
                        // 结束录像
                        mqttManager.pubVideoRecordStateMsg(ch4Record, false)
                    }
                }
                isRecordingLastState = recordState

            }
        }

        scope.launch{
            payloadRepository.mqttSyncFailedCount.collect{
                setHaveWaitSyncData(true)
            }
        }

        scope.launch {
            combine(
                _haveWaitSyncData,
                mqttManager.mqttConnectState,
                flightRepository.isFlying,
                _mediaSyncPaused,
                flightRepository.productType
            ) { haveWaitSyncData, _, isFlying, paused, productType ->
                haveWaitSyncData && !isFlying && !paused &&
                    productType != ProductType.UNKNOWN &&
                    productType != ProductType.DJI_MATRICE_4D_SERIES
            }.debounce(1000).collect { canPrepareMedia ->
                if (canPrepareMedia) {
                    startMediaSyncIfAllowed()
                }
            }
        }
    }

    fun setHaveWaitSyncData(state: Boolean){
        _haveWaitSyncData.value = state
    }

    /**
     * 暂停媒体同步一段时间。暂停状态只保存在内存中，应用重启后默认恢复同步。
     */
    fun pauseMediaSync(durationMillis: Long) {
        if (durationMillis <= 0L) return
        manualPauseJob?.cancel()
        _mediaSyncPaused.value = true
        stopActiveMediaSync()
        manualPauseJob = scope.launch {
            delay(durationMillis)
            if (!upgradePauseActive) {
                _mediaSyncPaused.value = false
                startMediaSyncIfAllowed()
            }
        }
    }

    /** 升级期间暂停媒体同步；调用方应在升级结束或取消时调用 [resumeMediaSyncAfterUpgrade]。 */
    suspend fun pauseMediaSyncForUpgrade() {
        upgradePauseActive = true
        _mediaSyncPaused.value = true
        stopActiveMediaSync()
        activeMediaSyncJob?.join()
    }

    fun resumeMediaSyncAfterUpgrade() {
        upgradePauseActive = false
        if (manualPauseJob?.isActive != true) {
            _mediaSyncPaused.value = false
            startMediaSyncIfAllowed()
        }
    }

    /** 用户手动恢复同步；升级暂停仍生效时不允许提前恢复。 */
    fun resumeMediaSync(): Boolean {
        if (upgradePauseActive) {
            return false
        }
        manualPauseJob?.cancel()
        manualPauseJob = null
        _mediaSyncPaused.value = false
        startMediaSyncIfAllowed()
        return true
    }

    private fun stopActiveMediaSync() {
        mediaSyncRetryJob?.cancel()
        mediaSyncRetryJob = null
        activePullMediaFile?.let { stopPullMediaFile(it) }
        activeMediaSyncJob?.cancel()
    }

    private fun startMediaSyncIfAllowed() {
        val productType = flightRepository.productType.value
        if (_mediaSyncPaused.value || flightRepository.isFlying.value || activeMediaSyncJob?.isActive == true ||
            productType == ProductType.UNKNOWN || productType == ProductType.DJI_MATRICE_4D_SERIES) {
            if (productType == ProductType.DJI_MATRICE_4D_SERIES) {
                AppLog.w(TAG, "skip automatic media list pull for $productType because Pilot remote response can crash the Binder decoder")
            }
            return
        }
        activeMediaSyncJob = scope.launch {
            try {
                handleWaitMediaSync()
            } finally {
                activeMediaSyncJob = null
            }
        }
    }

    private suspend fun handleWaitMediaSync() {
        if (_mediaSyncPaused.value || isHandlingMediaSync) {
            AppLog.i(TAG, "skip auto media sync because previous sync is running")
            return
        }
        if (flightRepository.isFlying.value) {
            AppLog.i(
                TAG,
                "skip auto media sync mqtt=${mqttManager.mqttConnectState.value} isFlying=${flightRepository.isFlying.value}"
            )
            return
        }
        isHandlingMediaSync = true
        _mediaSyncInProgress.value = true
        val syncClearVersion = mediaSyncClearVersion
        try {
            val waitSyncData = withContext(Dispatchers.IO) {
                messageRetryService.waitSyncMediaData()
            }
            AppLog.i(TAG, "auto media sync start waitCount=${waitSyncData.size}")
            if (waitSyncData.isEmpty()) {
                setHaveWaitSyncData(false)
                return
            }
            if (syncClearVersion != mediaSyncClearVersion) {
                setHaveWaitSyncData(false)
                return
            }
            val allMediaFiles = pullAllMediaWithComponentIndex()
            if (syncClearVersion != mediaSyncClearVersion) {
                setHaveWaitSyncData(false)
                return
            }
            AppLog.i(TAG, "auto media sync pulled media components=${allMediaFiles.keys.joinToString(",")}")
            for (messageRetryDO in waitSyncData) {
                if (_mediaSyncPaused.value || syncClearVersion != mediaSyncClearVersion) {
                    AppLog.i(TAG, "stop auto media sync because pending sync data was cleared")
                    break
                }
                if (flightRepository.isFlying.value) {
                    continue
                }
                handleMediaUploadAuto(messageRetryDO, allMediaFiles)
            }
            if (syncClearVersion != mediaSyncClearVersion) {
                setHaveWaitSyncData(false)
                return
            }
            val remainMediaData = withContext(Dispatchers.IO) {
                messageRetryService.waitSyncMediaData()
            }
            setHaveWaitSyncData(remainMediaData.isNotEmpty())
            if (remainMediaData.isNotEmpty()) {
                scheduleMediaSyncRetry()
            } else {
                mediaSyncRetryJob?.cancel()
                mediaSyncRetryJob = null
            }
        } finally {
            isHandlingMediaSync = false
            _mediaSyncInProgress.value = false
        }
    }

    private fun scheduleMediaSyncRetry(delayMillis: Long = 10000L) {
        if (mediaSyncRetryJob?.isActive == true) {
            return
        }
        mediaSyncRetryJob = scope.launch(Dispatchers.IO) {
            delay(delayMillis)
            mediaSyncRetryJob = null
            if (!flightRepository.isFlying.value) {
                AppLog.i(TAG, "auto media sync retry trigger")
                startMediaSyncIfAllowed()
            } else {
                AppLog.i(
                    TAG,
                    "auto media sync retry skipped mqtt=${mqttManager.mqttConnectState.value} isFlying=${flightRepository.isFlying.value}"
                )
            }
        }
    }

    private suspend fun pullAllMediaWithComponentIndex(): Map<ComponentIndexType, List<MediaFile>> {
        val result: MutableMap<ComponentIndexType, List<MediaFile>> = mutableMapOf()
        if (flightRepository.productType.value == ProductType.DJI_MATRICE_4D_SERIES) {
            AppLog.w(TAG, "blocked unsafe media list pull for DJI_MATRICE_4D_SERIES")
            return result
        }
        if (messageRetryService.pipelinIsUnreliable()) {
            return result
        }
        payloadRepository.payloadMap.value
            .filter { it.value.isCamera == true }
            .forEach { (componentIndex, _) ->
                val allMediaFiles = mutableListOf<MediaFile>()
                var pullSuccess = false
                try {
                    MediaManager.getInstance().setMediaFileDataSource(
                        MediaFileListDataSource.Builder().setIndexType(componentIndex).build()
                    )
                    val doneSignal = CompletableDeferred<Unit>()
                    MediaManager.getInstance().pullMediaFileListFromCamera(
                        PullMediaFileListParam.Builder().filter(MediaFileFilter.ALL).build(),
                        object : CompletionCallback {
                            override fun onSuccess() {
                                AppLog.d(TAG, "pull media list from camera success $componentIndex")
                                allMediaFiles.addAll(MediaManager.getInstance().mediaFileListData.data)
                                pullSuccess = true
                                doneSignal.complete(Unit)
                            }

                            override fun onFailure(p0: IDJIError) {
                                AppLog.d(TAG, "pull media list from camera failure $componentIndex $p0")
                                pullSuccess = false
                                doneSignal.complete(Unit)
                            }
                        }
                    )
                    doneSignal.await()
                } catch (e: Exception) {
                    AppLog.e(TAG, "pull media list from camera error $componentIndex", e)
                }
                if (pullSuccess) {
                    result[componentIndex] = allMediaFiles
                }
            }
        return result
    }

    private suspend fun handleMediaUploadAuto(
        messageRetryDO: MessageRetryDO,
        allMediaFiles: Map<ComponentIndexType, List<MediaFile>>
    ): Boolean {
        if (_mediaSyncPaused.value || flightRepository.isFlying.value) {
            return false
        }
        if (allMediaFiles.isEmpty() && messageRetryService.pipelinIsUnreliable()) {
            return mopPullFileAuto(messageRetryDO)
        }
        val payloadComponentIndex = messageRetryDO.payloadIndex
            ?.let { runCatching { ComponentIndexType.valueOf(it) }.getOrNull() }
            ?: ComponentIndexType.LEFT_OR_MAIN
        val payloadAllMediaFiles = allMediaFiles[payloadComponentIndex]
        if (payloadAllMediaFiles == null) {
            messageRetryService.incrementRetryNum(messageRetryDO)
            AppLog.i(TAG, "auto media sync retry because media list missing $payloadComponentIndex ${messageRetryDO.id}")
            return false
        }

        val finishFileIndexList = messageRetryDO.finishFileIndexList?.split(",") ?: emptyList()
        val waitSyncFiles = mutableListOf<MediaFile>()
        val fileIndexList = messageRetryDO.fileIndexList
            ?.takeIf { it.isNotBlank() }
            ?.split(",")
            ?.mapNotNull { it.toIntOrNull() }
            ?: emptyList()
        if (fileIndexList.isEmpty()) {
            val fileNameList = messageRetryDO.fileNameList
                ?.takeIf { it.isNotBlank() }
                ?.split(",")
                ?: emptyList()
            if (fileNameList.isEmpty()) {
                messageRetryService.incrementRetryNum(messageRetryDO)
                AppLog.i(TAG, "auto media sync retry because file list is empty ${messageRetryDO.id}")
                return false
            }
            payloadAllMediaFiles.forEach {
                if (fileNameList.contains(it.fileName) && !finishFileIndexList.contains(it.fileIndex.toString())) {
                    waitSyncFiles.add(it)
                }
            }
        } else {
            payloadAllMediaFiles.forEach {
                if (fileIndexList.contains(it.fileIndex) && !finishFileIndexList.contains(it.fileIndex.toString())) {
                    waitSyncFiles.add(it)
                }
            }
        }

        if (waitSyncFiles.isEmpty()) {
            val requestedFileSize = if (fileIndexList.isEmpty()) {
                messageRetryDO.fileNameList?.split(",")?.filter { it.isNotBlank() }?.size ?: 0
            } else {
                fileIndexList.size
            }
            val finishedFileSize = finishFileIndexList.filter { it.isNotBlank() }.size
            if (requestedFileSize > 0 && finishedFileSize >= requestedFileSize) {
                messageRetryService.delete(messageRetryDO)
                AppLog.i(TAG, "auto media sync delete finished task ${messageRetryDO.id}")
                return true
            }
            messageRetryService.incrementRetryNum(messageRetryDO)
            AppLog.i(TAG, "auto media sync retry because target media file not found ${messageRetryDO.id}")
            return false
        }

        var syncNum = 0
        waitSyncFiles.forEach { mediaFile ->
            if (_mediaSyncPaused.value || flightRepository.isFlying.value) {
                return@forEach
            }
            val syncResult = if (mqttManager.mqttConnectState.value) {
                syncMediaFileWithCloudApi(messageRetryDO, mediaFile)
                    ?: messageRetryService.syncMediaFile(
                        messageRetryDO,
                        mediaFile,
                        context
                    ) { mediaName, mediaSize, currentSize, progressType ->
                        AppLog.d(
                            TAG,
                            "auto media sync progress name=$mediaName size=$mediaSize current=$currentSize type=$progressType"
                        )
                    }
            } else {
                ensureMediaFileCached(messageRetryDO, mediaFile) != null
            }
            if (syncResult) {
                syncNum++
            }
        }

        if (!mqttManager.mqttConnectState.value) {
            AppLog.i(TAG, "auto media sync cached without mqtt task=${messageRetryDO.id} cached=$syncNum total=${waitSyncFiles.size}")
            return syncNum > 0
        }

        val syncState = if (messageRetryDO.messageType == "video") {
            syncNum == 1
        } else {
            syncNum == waitSyncFiles.size
        }
        if (syncState) {
            messageRetryService.updateHandleState(messageRetryDO, 1)
            AppLog.i(TAG, "auto media sync finish task ${messageRetryDO.id}")
        } else {
            messageRetryService.incrementRetryNum(messageRetryDO)
            AppLog.i(TAG, "auto media sync retry sync error task ${messageRetryDO.id}")
        }
        return syncState
    }

    private suspend fun mopPullFileAuto(messageRetryDO: MessageRetryDO): Boolean {
        val fileNameList = messageRetryDO.fileNameList
            ?.takeIf { it.isNotBlank() }
            ?.split(",")
            ?: run {
                messageRetryService.incrementRetryNum(messageRetryDO)
                AppLog.i(TAG, "auto mop media sync retry because fileNameList empty ${messageRetryDO.id}")
                return false
            }
        var syncNum = 0
        fileNameList.forEach { oneFileName ->
            if (_mediaSyncPaused.value || flightRepository.isFlying.value) {
                return@forEach
            }
            val syncResult = if (mqttManager.mqttConnectState.value) {
                syncMopMediaFileWithCloudApi(messageRetryDO, oneFileName)
                    ?: messageRetryService.syncMediaFileWithMop(
                        messageRetryDO,
                        oneFileName,
                        context
                    ) { mediaName, mediaSize, currentSize, progressType ->
                        AppLog.d(
                            TAG,
                            "auto mop media sync progress name=$mediaName size=$mediaSize current=$currentSize type=$progressType"
                        )
                    }
            } else {
                ensureMopMediaFileCached(messageRetryDO, oneFileName) != null
            }
            if (syncResult) {
                syncNum++
            }
        }
        if (!mqttManager.mqttConnectState.value) {
            AppLog.i(TAG, "auto mop media sync cached without mqtt task=${messageRetryDO.id} cached=$syncNum total=${fileNameList.size}")
            return syncNum > 0
        }
        val syncState = if (messageRetryDO.messageType == "video") {
            syncNum == 1
        } else {
            syncNum == fileNameList.size
        }
        if (syncState) {
            messageRetryService.updateHandleState(messageRetryDO, 1)
            AppLog.i(TAG, "auto mop media sync finish task ${messageRetryDO.id}")
        } else {
            messageRetryService.incrementRetryNum(messageRetryDO)
            AppLog.i(TAG, "auto mop media sync retry sync error task ${messageRetryDO.id}")
        }
        return syncState
    }

    private suspend fun syncMediaFileWithCloudApi(messageRetryDO: MessageRetryDO, mediaFile: MediaFile): Boolean? {
        messageRetryDO.cloudObjectKey
            ?.takeIf { it.isNotBlank() && messageRetryDO.mediaUploadState == MessageRetryDO.MEDIA_UPLOAD_REPORTED }
            ?.let {
                deleteCachedMediaFile(messageRetryDO)
                return true
            }
        messageRetryDO.cloudObjectKey
            ?.takeIf { it.isNotBlank() && messageRetryDO.mediaUploadState == MessageRetryDO.MEDIA_UPLOAD_UPLOADED }
            ?.let { objectKey ->
                return finishUploadedMediaReport(
                    messageRetryDO = messageRetryDO,
                    fileName = mediaFile.fileName,
                    fileSize = mediaFile.fileSize,
                    objectKey = objectKey,
                    credential = null,
                    fileIndex = mediaFile.fileIndex
                )
            }
        val cacheFile = ensureMediaFileCached(messageRetryDO, mediaFile) ?: return false
        val credential = requestUploadCredential(messageRetryDO, mediaFile.fileName, cacheFile.length())
        if (credential == null || !credential.canUploadWithCloudApi()) {
            messageRetryService.updateMediaUploadState(messageRetryDO, MessageRetryDO.MEDIA_UPLOAD_FAILED, null)
            return false
        }
        return try {
            val objectKey = credentialObjectKey(messageRetryDO, mediaFile.fileName, credential)
            messageRetryService.updateMediaUploadState(messageRetryDO, MessageRetryDO.MEDIA_UPLOAD_UPLOADING, objectKey)
            val uploadSuccess = uploadCacheFile(credential, objectKey, cacheFile)
            if (uploadSuccess) {
                messageRetryService.updateMediaUploadState(messageRetryDO, MessageRetryDO.MEDIA_UPLOAD_UPLOADED, objectKey)
                return finishUploadedMediaReport(
                    messageRetryDO = messageRetryDO,
                    fileName = mediaFile.fileName,
                    fileSize = cacheFile.length(),
                    objectKey = objectKey,
                    credential = credential,
                    fileIndex = mediaFile.fileIndex
                )
            } else {
                messageRetryService.updateMediaUploadState(messageRetryDO, MessageRetryDO.MEDIA_UPLOAD_FAILED, objectKey)
                reportMediaUploadResult(messageRetryDO, mediaFile.fileName, cacheFile.length(), objectKey, credential, false, saveRetryOnFailure = false)
                clearCachedCredential(messageRetryDO.dataId)
            }
            uploadSuccess
        } finally {
        }
    }

    private suspend fun syncMopMediaFileWithCloudApi(messageRetryDO: MessageRetryDO, fileName: String): Boolean? {
        messageRetryDO.cloudObjectKey
            ?.takeIf { it.isNotBlank() && messageRetryDO.mediaUploadState == MessageRetryDO.MEDIA_UPLOAD_REPORTED }
            ?.let {
                deleteCachedMediaFile(messageRetryDO)
                return true
            }
        messageRetryDO.cloudObjectKey
            ?.takeIf { it.isNotBlank() && messageRetryDO.mediaUploadState == MessageRetryDO.MEDIA_UPLOAD_UPLOADED }
            ?.let { objectKey ->
                val cachedFile = cachedMediaFile(messageRetryDO)
                return finishUploadedMediaReport(
                    messageRetryDO = messageRetryDO,
                    fileName = fileName,
                    fileSize = cachedFile?.length() ?: 0L,
                    objectKey = objectKey,
                    credential = null,
                    fileIndex = null
                )
            }
        val cacheFile = ensureMopMediaFileCached(messageRetryDO, fileName) ?: return false
        val credential = requestUploadCredential(messageRetryDO, fileName, cacheFile.length())
        if (credential == null || !credential.canUploadWithCloudApi()) {
            messageRetryService.updateMediaUploadState(messageRetryDO, MessageRetryDO.MEDIA_UPLOAD_FAILED, null)
            return false
        }
        val objectKey = credentialObjectKey(messageRetryDO, fileName, credential)
        messageRetryService.updateMediaUploadState(messageRetryDO, MessageRetryDO.MEDIA_UPLOAD_UPLOADING, objectKey)
        val uploadSuccess = uploadCacheFile(credential, objectKey, cacheFile)
        if (uploadSuccess) {
            messageRetryService.updateMediaUploadState(messageRetryDO, MessageRetryDO.MEDIA_UPLOAD_UPLOADED, objectKey)
            return finishUploadedMediaReport(
                messageRetryDO = messageRetryDO,
                fileName = fileName,
                fileSize = cacheFile.length(),
                objectKey = objectKey,
                credential = credential,
                fileIndex = null
            )
        } else {
            messageRetryService.updateMediaUploadState(messageRetryDO, MessageRetryDO.MEDIA_UPLOAD_FAILED, objectKey)
            reportMediaUploadResult(messageRetryDO, fileName, cacheFile.length(), objectKey, credential, false, saveRetryOnFailure = false)
            clearCachedCredential(messageRetryDO.dataId)
        }
        return uploadSuccess
    }

    private suspend fun ensureMediaFileCached(messageRetryDO: MessageRetryDO, mediaFile: MediaFile): File? {
        cachedMediaFile(messageRetryDO)?.let { return it }
        messageRetryService.updateMediaPullState(messageRetryDO, MessageRetryDO.MEDIA_PULL_PULLING, null)
        val cacheFile = pullMediaFileToCache(mediaFile)
        return if (cacheFile?.exists() == true && cacheFile.length() > 0) {
            messageRetryService.updateMediaPullState(messageRetryDO, MessageRetryDO.MEDIA_PULL_PULLED, cacheFile.absolutePath)
            cacheFile
        } else {
            messageRetryService.updateMediaPullState(messageRetryDO, MessageRetryDO.MEDIA_PULL_FAILED, null)
            null
        }
    }

    private suspend fun ensureMopMediaFileCached(messageRetryDO: MessageRetryDO, fileName: String): File? {
        cachedMediaFile(messageRetryDO)?.let { return it }
        messageRetryService.updateMediaPullState(messageRetryDO, MessageRetryDO.MEDIA_PULL_PULLING, null)
        val fileData = messageRetryService.pullFileFromMop(fileName) {
            flightRepository.isFlying.value
        }
        if (fileData == null || fileData.isEmpty()) {
            messageRetryService.updateMediaPullState(messageRetryDO, MessageRetryDO.MEDIA_PULL_FAILED, null)
            return null
        }
        val cacheFile = mediaCacheFile(fileName)
        val tempFile = mediaTempCacheFile(fileName)
        withContext(Dispatchers.IO) {
            if (tempFile.exists()) {
                tempFile.delete()
            }
            FileOutputStream(tempFile).use { it.write(fileData) }
        }
        return if (moveCompleteMediaCacheFile(tempFile, cacheFile)) {
            messageRetryService.updateMediaPullState(messageRetryDO, MessageRetryDO.MEDIA_PULL_PULLED, cacheFile.absolutePath)
            cacheFile
        } else {
            if (tempFile.exists()) {
                tempFile.delete()
            }
            messageRetryService.updateMediaPullState(messageRetryDO, MessageRetryDO.MEDIA_PULL_FAILED, null)
            null
        }
    }

    private fun cachedMediaFile(messageRetryDO: MessageRetryDO): File? {
        return messageRetryDO.localFilePath
            ?.takeIf { messageRetryDO.mediaPullState == MessageRetryDO.MEDIA_PULL_PULLED }
            ?.let { localPath ->
                val localFile = File(localPath)
                if (localFile.exists() && localFile.length() > 0) {
                    localFile
                } else {
                    null
                }
            }
    }

    private suspend fun finishUploadedMediaReport(
        messageRetryDO: MessageRetryDO,
        fileName: String,
        fileSize: Long,
        objectKey: String,
        credential: MediaUploadCredential?,
        fileIndex: Int?
    ): Boolean {
        val reportSuccess = reportMediaUploadResult(
            messageRetryDO,
            fileName,
            fileSize,
            objectKey,
            credential,
            true,
            saveRetryOnFailure = false
        )
        if (!reportSuccess) {
            return false
        }
        messageRetryService.updateMediaUploadState(messageRetryDO, MessageRetryDO.MEDIA_UPLOAD_REPORTED, objectKey)
        fileIndex?.let { messageRetryService.updateMessageRetryFinishIndex(messageRetryDO, it) }
        deleteCachedMediaFile(messageRetryDO)
        return true
    }

    private suspend fun deleteCachedMediaFile(messageRetryDO: MessageRetryDO) {
        val cacheFile = cachedMediaFile(messageRetryDO)
        if (cacheFile?.exists() == true) {
            cacheFile.delete()
        }
        if (!messageRetryDO.localFilePath.isNullOrBlank()) {
            messageRetryService.updateMediaPullState(messageRetryDO, MessageRetryDO.MEDIA_PULL_PULLED, null)
        }
    }

    private suspend fun requestUploadCredential(
        messageRetryDO: MessageRetryDO,
        fileName: String,
        fileSize: Long?
    ): MediaUploadCredential? {
        return requestUploadCredential(messageRetryDO.dataId)
    }

    /** Upload a generated PSDK widget archive using the established cloud storage flow. */
    suspend fun uploadPsdkWidgetArchive(gatewaySn: String, archiveFile: File): String? {
        if (gatewaySn.isBlank() || !archiveFile.isFile || archiveFile.length() <= 0L) return null
        val credential = requestUploadCredential(gatewaySn) ?: return null
        if (!credential.canUploadWithCloudApi()) return null
        val objectKey = credentialWidgetArchiveObjectKey(archiveFile.name, credential)
        if (!uploadCacheFile(credential, objectKey, archiveFile)) {
            clearCachedCredential(gatewaySn)
            return null
        }
        return objectKey
    }

    private suspend fun requestUploadCredential(
        gatewaySn: String,
        requestData: Map<String, Any> = mapOf("module" to 0),
        useCache: Boolean = true
    ): MediaUploadCredential? {
        if (gatewaySn.isBlank()) return null
        if (useCache) {
            cachedUploadCredential(gatewaySn)?.let {
                AppLog.i(TAG, "reuse media upload credential gatewaySn=$gatewaySn expireAt=${it.expireAt}")
                return it
            }
        }
        val tid = UUID.randomUUID().toString()
        val deferred = CompletableDeferred<MediaUploadCredential?>()
        pendingMediaCredentialRequests[tid] = deferred
        val published = mqttManager.requestMediaUploadCredential(gatewaySn, tid, requestData)
        if (!published) {
            pendingMediaCredentialRequests.remove(tid)
            return null
        }
        return withTimeoutOrNull(10000L) {
            deferred.await()
        }.also {
            pendingMediaCredentialRequests.remove(tid)
            if (it != null && it.canUploadWithCloudApi()) {
                mediaUploadCredentialCache[gatewaySn] = it.withResolvedExpireAt()
                AppLog.i(TAG, "cache media upload credential gatewaySn=$gatewaySn expireAt=${mediaUploadCredentialCache[gatewaySn]?.expireAt}")
            }
        }
    }

    private fun cachedUploadCredential(gatewaySn: String): MediaUploadCredential? {
        val credential = mediaUploadCredentialCache[gatewaySn] ?: return null
        val expireAt = credential.expireAt ?: return credential
        if (System.currentTimeMillis() >= expireAt - MEDIA_UPLOAD_CREDENTIAL_REFRESH_BEFORE_EXPIRE_MS) {
            mediaUploadCredentialCache.remove(gatewaySn)
            AppLog.i(TAG, "media upload credential expired or near expire gatewaySn=$gatewaySn expireAt=$expireAt")
            return null
        }
        return credential
    }

    fun handleMediaUploadCredentialReply(topic: String, payload: String) {
        try {
            val root = JsonParser.parseString(payload).let {
                if (it.isJsonPrimitive && it.asJsonPrimitive.isString) {
                    JsonParser.parseString(it.asString)
                } else {
                    it
                }
            }
            if (!root.isJsonObject) {
                return
            }
            val rootObj = root.asJsonObject
            val tid = rootObj.stringValue("tid") ?: return
            val data = rootObj.objectValue("data") ?: rootObj
            val output = data.objectValue("output")
                ?: data.objectValue("data")
                ?: data
            val credentials = output.objectValue("credentials")
                ?: output.objectValue("credential")
                ?: output.objectValue("sts")
                ?: output
            val exactObjectKey = output.stringValue("object_key")
                ?: output.stringValue("key")
                ?: output.stringValue("path")
            val objectKeyPrefix = output.stringValue("object_key_prefix")
                ?: output.stringValue("key_prefix")
                ?: output.stringValue("path_prefix")
            val credential = MediaUploadCredential(
                uploadUrl = output.stringValue("upload_url")
                    ?: output.stringValue("url")
                    ?: output.stringValue("put_url")
                    ?: output.stringValue("presigned_url"),
                bucket = output.stringValue("bucket")
                    ?: output.stringValue("bucket_name"),
                objectKey = exactObjectKey ?: objectKeyPrefix,
                objectKeyIsPrefix = exactObjectKey.isNullOrBlank() && !objectKeyPrefix.isNullOrBlank(),
                provider = output.stringValue("provider")
                    ?: output.stringValue("storage_provider"),
                expire = credentials.longValue("expire")
                    ?: credentials.longValue("expires")
                    ?: credentials.longValue("expire_time")
                    ?: output.longValue("expire")
                    ?: output.longValue("expires")
                    ?: output.longValue("expire_time"),
                endpoint = output.stringValue("endpoint")
                    ?: output.stringValue("host")
                    ?: output.stringValue("storage_endpoint"),
                region = output.stringValue("region"),
                accessKey = credentials.stringValue("access_key_id")
                    ?: credentials.stringValue("access_key")
                    ?: credentials.stringValue("accessKey")
                    ?: credentials.stringValue("accessKeyId")
                    ?: credentials.stringValue("ak")
                    ?: output.stringValue("access_key_id")
                    ?: output.stringValue("access_key")
                    ?: output.stringValue("accessKey")
                    ?: output.stringValue("accessKeyId")
                    ?: output.stringValue("ak"),
                secretKey = credentials.stringValue("access_key_secret")
                    ?: credentials.stringValue("secret_access_key")
                    ?: credentials.stringValue("secret_key")
                    ?: credentials.stringValue("secretKey")
                    ?: credentials.stringValue("secretAccessKey")
                    ?: credentials.stringValue("sk")
                    ?: output.stringValue("access_key_secret")
                    ?: output.stringValue("secret_access_key")
                    ?: output.stringValue("secret_key")
                    ?: output.stringValue("secretKey")
                    ?: output.stringValue("secretAccessKey")
                    ?: output.stringValue("sk"),
                sessionToken = credentials.stringValue("session_token")
                    ?: credentials.stringValue("security_token")
                    ?: credentials.stringValue("token")
                    ?: output.stringValue("session_token")
                    ?: output.stringValue("security_token")
                    ?: output.stringValue("token"),
                expireAt = parseCredentialExpireAt(output, credentials)
            ).withResolvedExpireAt()
            pendingMediaCredentialRequests[tid]?.complete(credential)
            AppLog.i(TAG, "handle media upload credential reply topic=$topic tid=$tid credential=$credential")
        } catch (e: Exception) {
            AppLog.e(TAG, "handle media upload credential reply error topic=$topic payload=$payload", e)
        }
    }

    private suspend fun pullMediaFileToCache(mediaFile: MediaFile): File? {
        if (_mediaSyncPaused.value || flightRepository.isFlying.value) {
            AppLog.i(TAG, "skip pull media file because aircraft is flying ${mediaFile.fileName}")
            return null
        }
        val cacheFile = mediaCacheFile(mediaFile.fileName)
        val tempFile = mediaTempCacheFile(mediaFile.fileName)
        var expectedSize = mediaFile.fileSize
        activePullMediaFile = mediaFile
        return try {
            withContext(Dispatchers.IO) {
                if (tempFile.exists()) {
                    tempFile.delete()
                }
                FileOutputStream(tempFile).use { output ->
                    val doneSignal = CompletableDeferred<Boolean>()
                    val flyingMonitorJob = launch {
                        while (!doneSignal.isCompleted) {
                            if (_mediaSyncPaused.value || flightRepository.isFlying.value) {
                                AppLog.i(TAG, "stop pull media file because aircraft is flying ${mediaFile.fileName}")
                                stopPullMediaFile(mediaFile)
                                if (!doneSignal.isCompleted) {
                                    doneSignal.complete(false)
                                }
                                break
                            }
                            delay(200L)
                        }
                    }
                    mediaFile.pullOriginalMediaFileFromCamera(
                        0,
                        object : dji.v5.manager.datacenter.media.MediaFileDownloadListener {
                            override fun onStart() {}

                            override fun onProgress(total: Long, current: Long) {
                                if (total > 0) {
                                    expectedSize = total
                                }
                            }

                            override fun onRealtimeDataUpdate(data: ByteArray?, position: Long) {
                                if (flightRepository.isFlying.value || doneSignal.isCompleted) {
                                    return
                                }
                                if (data?.isNotEmpty() == true) {
                                    try {
                                        output.write(data)
                                    } catch (e: Exception) {
                                        AppLog.e(TAG, "write media cache data error ${mediaFile.fileName}", e)
                                        if (!doneSignal.isCompleted) {
                                            doneSignal.complete(false)
                                        }
                                    }
                                }
                            }

                            override fun onFinish() {
                                if (!doneSignal.isCompleted) {
                                    doneSignal.complete(true)
                                }
                            }

                            override fun onFailure(error: IDJIError?) {
                                AppLog.w(TAG, "pull media file to cache failure ${mediaFile.fileName} $error")
                                if (!doneSignal.isCompleted) {
                                    doneSignal.complete(false)
                                }
                            }
                        }
                    )
                    val success = doneSignal.await()
                    flyingMonitorJob.cancel()
                    if (success && moveCompleteMediaCacheFile(tempFile, cacheFile, expectedSize)) {
                        cacheFile
                    } else {
                        if (tempFile.exists()) {
                            tempFile.delete()
                        }
                        null
                    }
                }
            }
        } catch (e: Exception) {
            AppLog.e(TAG, "pull media file to cache error ${mediaFile.fileName}", e)
            if (tempFile.exists()) {
                tempFile.delete()
            }
            null
        } finally {
            if (activePullMediaFile === mediaFile) {
                activePullMediaFile = null
            }
        }
    }

    private fun stopPullMediaFile(mediaFile: MediaFile) {
        try {
            mediaFile.stopPullOriginalMediaFileFromCamera(
                object : CompletionCallback {
                    override fun onSuccess() {
                        AppLog.i(TAG, "stop pull media file success ${mediaFile.fileName}")
                    }

                    override fun onFailure(error: IDJIError) {
                        AppLog.w(TAG, "stop pull media file failure ${mediaFile.fileName} $error")
                    }
                }
            )
        } catch (e: Exception) {
            AppLog.e(TAG, "stop pull media file error ${mediaFile.fileName}", e)
        }
    }

    private fun mediaCacheFile(fileName: String): File {
        val mediaCacheDir = mediaCacheDir()
        if (!mediaCacheDir.exists()) {
            mediaCacheDir.mkdirs()
        }
        return File(mediaCacheDir, fileName)
    }

    private fun mediaCacheDir(): File {
        return File(context.getExternalFilesDir(null), "mediaCloudTmp")
    }

    private fun mediaTempCacheFile(fileName: String): File {
        return File(mediaCacheFile(fileName).parentFile, "$fileName.pulling")
    }

    suspend fun clearPendingSyncCache(messageRetryList: List<MessageRetryDO>) {
        withContext(Dispatchers.IO) {
            mediaSyncClearVersion++
            mediaSyncRetryJob?.cancel()
            mediaSyncRetryJob = null
            messageRetryList.forEach { messageRetryDO ->
                messageRetryDO.localFilePath
                    ?.takeIf { it.isNotBlank() }
                    ?.let { localPath ->
                        val localFile = File(localPath)
                        deleteFileIfExists(localFile)
                        deleteFileIfExists(File(localFile.parentFile, "${localFile.name}.pulling"))
                    }
                messageRetryDO.fileNameList
                    ?.split(",")
                    ?.map { it.trim() }
                    ?.filter { it.isNotBlank() }
                    ?.forEach { fileName ->
                        deleteFileIfExists(mediaCacheFile(fileName))
                        deleteFileIfExists(mediaTempCacheFile(fileName))
                    }
            }
            mediaCacheDir().listFiles()
                ?.filter { it.name.endsWith(".pulling") }
                ?.forEach { deleteFileIfExists(it) }
            mediaUploadCredentialCache.clear()
        }
    }

    suspend fun clearLocalCache() {
        withContext(Dispatchers.IO) {
            deleteChildren(mediaCacheDir())
            deleteChildren(context.cacheDir)
            deleteChildren(context.externalCacheDir)
            mediaUploadCredentialCache.clear()
        }
    }

    private fun deleteChildren(dir: File?) {
        if (dir == null || !dir.exists() || !dir.isDirectory) {
            return
        }
        dir.listFiles()?.forEach { child ->
            deleteRecursivelyIfExists(child)
        }
    }

    private fun deleteRecursivelyIfExists(file: File?) {
        if (file == null || !file.exists()) {
            return
        }
        try {
            file.deleteRecursively()
        } catch (e: Exception) {
            AppLog.e(TAG, "delete cache file error ${file.absolutePath}", e)
        }
    }

    private fun deleteFileIfExists(file: File?) {
        if (file == null || !file.exists()) {
            return
        }
        try {
            if (file.isDirectory) {
                file.deleteRecursively()
            } else if (!file.delete()) {
                AppLog.w(TAG, "delete file failure ${file.absolutePath}")
            }
        } catch (e: Exception) {
            AppLog.e(TAG, "delete file error ${file.absolutePath}", e)
        }
    }

    private fun moveCompleteMediaCacheFile(tempFile: File, cacheFile: File, expectedSize: Long = 0L): Boolean {
        if (!tempFile.exists() || tempFile.length() <= 0) {
            return false
        }
        if (expectedSize > 0 && tempFile.length() != expectedSize) {
            AppLog.w(TAG, "media cache file size mismatch temp=${tempFile.absolutePath} actual=${tempFile.length()} expected=$expectedSize")
            return false
        }
        if (cacheFile.exists() && !cacheFile.delete()) {
            AppLog.w(TAG, "delete old media cache file failure ${cacheFile.absolutePath}")
            return false
        }
        val moved = tempFile.renameTo(cacheFile)
        if (!moved) {
            AppLog.w(TAG, "move media cache file failure temp=${tempFile.absolutePath} target=${cacheFile.absolutePath}")
        }
        return moved && cacheFile.exists() && cacheFile.length() > 0
    }

    private suspend fun uploadCacheFile(
        credential: MediaUploadCredential,
        objectKey: String,
        cacheFile: File
    ): Boolean {
        if (!cacheFile.exists() || cacheFile.length() <= 0) {
            AppLog.w(TAG, "skip upload invalid cache file ${cacheFile.absolutePath}")
            return false
        }
        credential.uploadUrl?.takeIf { it.isNotBlank() }?.let { uploadUrl ->
            return uploadCacheFileWithUrl(uploadUrl, cacheFile)
        }
        return uploadCacheFileWithMinio(credential, objectKey, cacheFile)
    }

    private suspend fun uploadCacheFileWithUrl(uploadUrl: String, cacheFile: File): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url(uploadUrl)
                    .put(cacheFile.asRequestBody("application/octet-stream".toMediaType()))
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    val success = response.isSuccessful
                    AppLog.i(TAG, "upload cache file result success=$success code=${response.code} file=${cacheFile.name}")
                    success
                }
            } catch (e: Exception) {
                AppLog.e(TAG, "upload cache file error ${cacheFile.name}", e)
                false
            }
        }
    }

    private suspend fun uploadCacheFileWithMinio(
        credential: MediaUploadCredential,
        objectKey: String,
        cacheFile: File
    ): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val endpoint = credential.normalizedEndpoint() ?: return@withContext false
                val bucket = credential.bucket?.takeIf { it.isNotBlank() } ?: return@withContext false
                val accessKey = credential.accessKey?.takeIf { it.isNotBlank() } ?: return@withContext false
                val secretKey = credential.secretKey?.takeIf { it.isNotBlank() } ?: return@withContext false
                ensureStaxProvider()
                val minioClient = MinioClient.builder()
                    .endpoint(endpoint)
                    .credentialsProvider(
                        StaticProvider(
                            accessKey,
                            secretKey,
                            credential.sessionToken?.takeIf { it.isNotBlank() }
                        )
                    )
                    .apply {
                        credential.region?.takeIf { it.isNotBlank() }?.let { region(it) }
                    }
                    .build()

                FileInputStream(cacheFile).use { input ->
                    val response = minioClient.putObject(
                        PutObjectArgs.builder()
                            .bucket(bucket)
                            .`object`(objectKey)
                            .stream(input, cacheFile.length(), -1)
                            .contentType("application/octet-stream")
                            .build()
                    )
                    val etag = response.etag()
                    val success = !etag.isNullOrBlank()
                    AppLog.i(TAG, "upload cache file with minio result success=$success bucket=$bucket objectKey=$objectKey etag=$etag file=${cacheFile.name}")
                    return@withContext success
                }
            } catch (e: Exception) {
                AppLog.e(TAG, "upload cache file with minio error ${cacheFile.name}", e)
                false
            }
        }
    }

    private fun ensureStaxProvider() {
        System.setProperty("javax.xml.stream.XMLInputFactory", "com.fasterxml.aalto.stax.InputFactoryImpl")
        System.setProperty("javax.xml.stream.XMLOutputFactory", "com.fasterxml.aalto.stax.OutputFactoryImpl")
        System.setProperty("javax.xml.stream.XMLEventFactory", "com.fasterxml.aalto.stax.EventFactoryImpl")
    }

    private fun reportMediaUploadResult(
        messageRetryDO: MessageRetryDO,
        fileName: String,
        fileSize: Long,
        objectKey: String,
        credential: MediaUploadCredential?,
        success: Boolean,
        saveRetryOnFailure: Boolean = true
    ): Boolean {
        val gatewaySn = messageRetryDO.dataId.takeIf { it.isNotBlank() } ?: return false
        val data = mapOf(
            "result" to if (success) 0 else 1,
            "file_name" to fileName,
            "file_size" to fileSize,
            "file_type" to messageRetryDO.messageType,
            "object_key" to objectKey,
            "bucket" to credential?.bucket,
            "fingerprint" to "${messageRetryDO.id ?: 0}_${fileName}",
            "version" to messageRetryDO.version,
            "startOrderId" to messageRetryDO.startOrderId,
            "endOrderId" to messageRetryDO.endOrderId,
            "payload_index" to messageRetryDO.payloadIndex,
            "record_time" to messageRetryDO.recordStartTime,
            "timestamp" to System.currentTimeMillis()
        ).filterValues { it != null }
        val published = mqttManager.reportMediaUploadResult(gatewaySn, data)
        if (!published && saveRetryOnFailure) {
            scope.launch(Dispatchers.IO) {
                val retryPayload = GsonSingleton.gson.toJson(
                    mapOf(
                        "bid" to UUID.randomUUID().toString(),
                        "data" to data,
                        "method" to MqttManager.METHOD_FILE_UPLOAD_CALLBACK,
                        "tid" to UUID.randomUUID().toString(),
                        "timestamp" to System.currentTimeMillis()
                    )
                )
                messageRetryService.saveMessageRetry(
                    MessageRetryDO(
                        dataId = messageRetryDO.dataId,
                        mqttMessage = retryPayload,
                        messageType = "mqtt",
                        mqttType = "data",
                        handleState = 2,
                        mqttTopic = MqttManager.THING_PRODUCT_EVENTS_TOPIC.replace("{sn}", gatewaySn)
                    )
                )
            }
        }
        return published
    }

    private fun credentialObjectKey(
        messageRetryDO: MessageRetryDO,
        fileName: String,
        credential: MediaUploadCredential? = null
    ): String {
        val defaultObjectKey = defaultMediaObjectKey(messageRetryDO, fileName)
        credential?.objectKey?.takeIf { it.isNotBlank() }?.let { objectKey ->
            val normalizedObjectKey = normalizeObjectKey(objectKey)
            return if (credential.objectKeyIsPrefix || objectKey.endsWith("/") || objectKey.endsWith("\\")) {
                joinObjectKey(normalizedObjectKey, defaultObjectKey)
            } else {
                normalizedObjectKey.ifBlank { defaultObjectKey }
            }
        }
        return defaultObjectKey
    }

    private fun defaultMediaObjectKey(messageRetryDO: MessageRetryDO, fileName: String): String {
        val dataId = messageRetryDO.dataId.ifBlank { "unknown" }
        val version = messageRetryDO.version ?: "unknown"
        val orderId = messageRetryDO.startOrderId ?: "0"
        return "media/$dataId/$version/$orderId/$fileName"
    }

    private fun credentialWidgetArchiveObjectKey(fileName: String, credential: MediaUploadCredential): String {
        val widgetObjectKey = joinObjectKey(PSDK_WIDGET_ARCHIVE_PREFIX, fileName)
        credential.objectKey?.takeIf { it.isNotBlank() }?.let { objectKey ->
            val normalizedObjectKey = normalizeObjectKey(objectKey)
            return if (credential.objectKeyIsPrefix || objectKey.endsWith("/") || objectKey.endsWith("\\")) {
                joinObjectKey(normalizedObjectKey, widgetObjectKey)
            } else {
                if (!credential.uploadUrl.isNullOrBlank()) {
                    // A pre-signed URL fixes the destination object. Its key must be issued by
                    // the server with rc_widget/ already included.
                    return normalizedObjectKey
                }
                normalizedObjectKey.takeIf { it.startsWith("$PSDK_WIDGET_ARCHIVE_PREFIX/") }
                    ?: widgetObjectKey
            }
        }
        return widgetObjectKey
    }

    private fun normalizeObjectKey(objectKey: String): String {
        return objectKey
            .trim()
            .replace("\\", "/")
            .trimStart('/')
    }

    private fun joinObjectKey(prefix: String, objectKey: String): String {
        val normalizedPrefix = normalizeObjectKey(prefix).trimEnd('/')
        val normalizedObjectKey = normalizeObjectKey(objectKey)
        return if (normalizedPrefix.isBlank()) {
            normalizedObjectKey
        } else {
            "$normalizedPrefix/$normalizedObjectKey"
        }
    }

    private fun JsonObject.stringValue(name: String): String? {
        return takeIf { it.has(name) && !it.get(name).isJsonNull }?.get(name)?.asString
    }

    private fun JsonObject.longValue(name: String): Long? {
        return takeIf { it.has(name) && !it.get(name).isJsonNull }?.get(name)?.asLong
    }

    private fun JsonObject.objectValue(name: String): JsonObject? {
        return takeIf { it.has(name) && it.get(name).isJsonObject }?.getAsJsonObject(name)
    }

    private fun MediaUploadCredential.canUploadWithCloudApi(): Boolean {
        if (!uploadUrl.isNullOrBlank()) {
            return true
        }
        return !endpoint.isNullOrBlank()
                && !bucket.isNullOrBlank()
                && !accessKey.isNullOrBlank()
                && !secretKey.isNullOrBlank()
    }

    private fun MediaUploadCredential.normalizedEndpoint(): String? {
        val sourceEndpoint = endpoint?.takeIf { it.isNotBlank() } ?: return null
        return if (sourceEndpoint.startsWith("http://") || sourceEndpoint.startsWith("https://")) {
            sourceEndpoint
        } else {
            "https://$sourceEndpoint"
        }
    }

    private fun clearCachedCredential(gatewaySn: String) {
        if (gatewaySn.isNotBlank()) {
            mediaUploadCredentialCache.remove(gatewaySn)
            AppLog.i(TAG, "clear cached media upload credential gatewaySn=$gatewaySn")
        }
    }

    private fun MediaUploadCredential.withResolvedExpireAt(): MediaUploadCredential {
        val now = System.currentTimeMillis()
        val sourceExpire = expireAt ?: expire
            ?: return copy(expireAt = now + MEDIA_UPLOAD_CREDENTIAL_DEFAULT_TTL_MS)
        val resolvedExpireAt = resolveCredentialExpireAt(sourceExpire, now)
        return copy(expireAt = resolvedExpireAt)
    }

    private fun resolveCredentialExpireAt(sourceExpire: Long, now: Long): Long {
        if (sourceExpire <= 0) {
            return now + MEDIA_UPLOAD_CREDENTIAL_DEFAULT_TTL_MS
        }
        return when {
            sourceExpire < 1_000_000_000L -> now + sourceExpire * 1000
            sourceExpire < 10_000_000_000L -> sourceExpire * 1000
            else -> sourceExpire
        }
    }

    private fun parseCredentialExpireAt(output: JsonObject, credentials: JsonObject): Long? {
        return credentials.longValue("expire_at")
            ?: credentials.longValue("expires_at")
            ?: credentials.longValue("expired_at")
            ?: credentials.longValue("expire_time")
            ?: credentials.longValue("expires")
            ?: credentials.longValue("expire")
            ?: output.longValue("expire_at")
            ?: output.longValue("expires_at")
            ?: output.longValue("expired_at")
            ?: output.longValue("expire_time")
            ?: output.longValue("expires")
            ?: output.longValue("expire")
    }

    private fun shouldListenDjiCamera(index: ComponentIndexType, payloadDTO: PayloadDTO?): Boolean {
        if (payloadDTO == null || !payloadDTO.isCamera || !payloadDTO.isConnected) {
            return false
        }
        if (payloadRepository.isCh4PayloadIndex(index)) {
            return false
        }
        return true
    }

    fun startShootingStatus() {
        _shootingStatus.value = true
        val currentToken = UUID.randomUUID().toString()
        takePhotoToken = currentToken
        takePhotoHandleJob?.cancel()
        // 定义一个临时字符串，判断5秒后回复可以拍照的逻辑(5秒后字符串相同、且状态还是true；则将状态定义为false)
        takePhotoHandleJob = scope.launch(Dispatchers.IO) {
            delay(3000)
            if (currentToken == takePhotoToken) {
                AppLog.d(TAG, "11 flyMedia delay 10000 to endshootingstatus ")
                endShootingStatus()
            }
        }
    }

    fun endShootingStatus() {
        _shootingStatus.value = false
    }

    /**
     * 处理媒体文件生成回调（ch4负载）
     */
    fun handlePayloadDataNewMediaFile(payloadMsg:String) {
        AppLog.d(TAG, "receive payloadMedisMsg: $payloadMsg")
        val fileName = payloadMsg.replace(ConstantUtil.PAYLOAD_MSG_PREFIX_NEW_MDEIA, "")
        val fileNameAr = fileName.split(",")

        val fileNameList = fileNameAr.getOrNull(0)

        // 甲烷记录的记录索引值index orderId
        val orderId = fileNameAr.getOrNull(2)

        // 当前负载消息对象
        val payloadRecord = payloadRepository.ch4PayloadRecord.value
        // 验证是否拍照
        val appIsTakePhoto = checkIsAppTakePhoto()
//        val fileIndexList = fileNameAr.getOrNull(1)
//        if (fileIndexList != null) {
//            setShootingIndexList(mutableListOf(fileIndexList.toInt()))
//        }
//        AppLog.i("flyMediaVm", "file   $fileNameList $fileIndexList")
        if (fileNameList?.endsWith(".jpg") == true) {
//            if (fileIndexList != null) {
//                tmpShootingData!!.fileIndexList = fileIndexList
//            }
//            tmpShootingData!!.fileNameList = fileNameList
            // 处理文件生成逻辑
            if (appIsTakePhoto || orderId == null) {
                handlePhotoGenerate(fileNameList)
            } else {
                // 如果回传的orderId不为空，则执行数据关联；并触发文件上传
//                payloadRecord?.getVersion()?.let{
                    val packetVersion = payloadRecord?.getVersion()
                    productChannelMsg(PayloadChannelMsgDTO(PayloadChannelMsgDTO.PAYLOAD_MSG_TYPE_MEDIA,
                        PayloadMediaMsgContentDTO(fileNameList, orderId, packetVersion, System.currentTimeMillis(),
                            currentMediaGatewaySn(), sourceVersion = payloadRecord?.sourceVersion,
                            historyVersion = payloadRepository.staticMediaOrigin(packetVersion, orderId))))
//                }
            }

        } else if (fileNameList?.endsWith(".mp4") == true && tmpRecordingData != null) {
//            if (fileIndexList != null) {
//                tmpShootingData!!.fileIndexList = fileIndexList
//            }
            tmpRecordingData!!.fileNameList = fileNameList
            // 解析数据(只有录像才进行处理)
            if (tmpWaitUpdateMediaData != null && fileNameList != null) {
                scope.launch(Dispatchers.IO) {
                    if (tmpWaitUpdateMediaData?.dataId?.isNotBlank() == true) {
                        tmpWaitUpdateMediaData?.fileNameList = fileNameList
                        val primaryKey = messageRetryService.saveMessageRetry(tmpWaitUpdateMediaData!!)
                        tmpWaitUpdateMediaData?.id = primaryKey
                        AppLog.i(TAG,"waitUpdateFileNameList record $primaryKey")
//                        app.payloadInfoVm.productChannelMsg(PayloadChannelMsgDTO(PayloadChannelMsgDTO.PAYLOAD_MSG_TYPE_MEDIA_UPLOAD, tmpWaitUpdateMediaData!!, 0))
                    }
//                    if (tmpWaitUpdateMediaData!!.id != null) {
//                        messageRetryService.updateFileNameList(tmpWaitUpdateMediaData!!.id!!, fileNameList)
//                        tmpWaitUpdateMediaData!!.fileNameList = fileNameList
//                        mainActivity.payloadInfoVm.productChannelMsg(PayloadChannelMsgDTO(PayloadChannelMsgDTO.PAYLOAD_MSG_TYPE_MEDIA_UPLOAD, tmpWaitUpdateMediaData!!, 0))
////                    triggerMediaUpload(tmpWaitUpdateMediaData!!)
//                    }

                    payloadService.handlePictureSync(tmpWaitUpdateMediaData!!.dataId, tmpWaitUpdateMediaData!!.version,
                        tmpWaitUpdateMediaData!!.startOrderId, null, fileNameList, payloadRepository.ch4Payload()?.componentIndexType
                                ?:
                        ComponentIndexType.LEFT_OR_MAIN)
                    // 文件处理完毕定义为结束拍照
                    AppLog.d(TAG, "11 flyMedia handlePayloadDataNewMediaFile ch4payload to endshootingstatus ")

                    endShootingStatus()
                    tmpWaitUpdateMediaData = null
                }
            }
        }

    }

    /**
     * 判断是否app触发拍照: true app拍照，false， app不拍照
     * 0729修改判断逻辑：不按照版本号判断是否拍照！！ 如果识别到是大甲烷（）则不拍照，如果识别到是小甲烷则拍照
     * 大甲烷：有相机功能，
     * 小甲烷没有相机功能；所以判断负载是否是camera
     *
     * 0729最终和vivi沟通：完全关闭app自动拍照功能
     *
     * 20260713 开启这个功能
     */
    fun checkIsAppTakePhoto(): Boolean {
        return payloadRepository.ch4Payload.value?.isCamera == false
    }

    fun startCameraListener(index: ComponentIndexType) {
        // 监听拍照状态
        KeyManager.getInstance()
            .listen(KeyTools.createKey(CameraKey.KeyIsShootingPhoto, index),
                baseHolder) { p0, p1 ->
                if (p1 != null) {
                    AppLog.d(TAG, "4 listen Shooting photo status $p1 $index")

                    // 判断如果负载版本号符合，不触发拍照
                    if (checkIsAppTakePhoto()) {
                        setIsShooting(p1, index)
                    }

                }
            }
        // 监听媒体文件数据
        KeyManager.getInstance()
            .listen(KeyTools.createKey(CameraKey.KeyNewlyGeneratedMediaFile, index),
                baseHolder) { p0, p1 ->
                p1?.let {
                    AppLog.d(TAG, "4 listen mediaFile $p1 ${index}")

                    if (it.type == MediaFileType.DNG || it.type == MediaFileType.JPEG) {
                        // 照片(加入到队列首项对象列表中)
                        handlePhotoGenerate(it, index)
                    } else {
                        // 视频
                        addRecordingIndexList(it.index,index)
                    }
                }
            }

        KeyManager.getInstance()
            .listen(KeyTools.createKey(CameraKey.KeyRecordingTime, index),
                baseHolder) { p0, p1 ->
                p1?.let {
                    AppLog.d(TAG, "4 listen recording time $p1 ${index}")
                    setRecordTime(it, index)
                }
            }

        KeyManager.getInstance()
            .listen(KeyTools.createKey(CameraKey.KeyIsRecording, index), baseHolder) { p0, p1 ->
                if (p1 != null) {
                    AppLog.d(TAG, "4 listen recording state $p1 ${index}")
                    setIsRecording(p1, index)
                }
            }
    }

    fun stopCameraListener(index: ComponentIndexType) {
        KeyManager.getInstance().cancelListen(KeyTools.createKey(CameraKey.KeyIsShootingPhoto, index), baseHolder)
        KeyManager.getInstance().cancelListen(KeyTools.createKey(CameraKey.KeyNewlyGeneratedMediaFile, index), baseHolder)
        KeyManager.getInstance().cancelListen(KeyTools.createKey(CameraKey.KeyRecordingTime, index), baseHolder)
        KeyManager.getInstance().cancelListen(KeyTools.createKey(CameraKey.KeyIsRecording, index), baseHolder)
    }

    /**
     * 定义是否拍照中
     * todo 完善其他逻辑
     */
    fun setIsShooting(state:Boolean, index: ComponentIndexType) {
        _isShooting.value = state

        val payloadRecord = (if (state) takeAlarmPhotoOrigin(index) else null) ?: payloadRepository.ch4PayloadRecord.value

        val payload = payloadRepository.payloadMap.value[index]
        /** 处理拍照状态：保存同步文件的逻辑修改：
         *  时间：20240919
         *  修改内容：
         *  1. P1相机逻辑不变：还是在获得文件后关联开始拍照的数据点；
         *
         *  2.其他相机如h20, h20t在，触发开始拍照时：判断是否有前一个数据点未处理，如果有则触发保存到媒体数据库。
         **/
        if (state) {
            startShootingStatus()
            checkHandlePhotoSave()
            AppLog.d(TAG, "5 flyMedia start shooting do $state ${index}")

            // 开始拍照
            val dataId = currentMediaGatewaySn()
            photoHandleQueue
                .filter {
                    it.payloadDTO?.componentIndexType == index
                            && it.fileIndexListAr?.isEmpty() != false
                            && it.fileNameList.isNullOrBlank()
                }
                .forEach { photoHandleQueue.remove(it) }
            val messageRetryDO = MessageRetryDO(null,dataId, payloadRecord?.getVersion(),"photo",
                payloadRecord?.getOrderId(), payloadRecord?.getLat(), payloadRecord?.getLon(),
                recordingStartTime = _recordTimeMap.value.getOrDefault(index,0), recordStartTime =
                    System
                    .currentTimeMillis(), handleState = 3, payloadIndex = index.name)
            val messageRetryDTO = MessageRetryDTO(messageRetryDO,payload)
            photoHandleQueue.offer(messageRetryDTO)
            AppLog.d(TAG, "5 flyMedia start shooting do offer tu queue $messageRetryDTO " +
                    "${index}")


            scope.launch(Dispatchers.IO) {
                // 启动一个协程，延迟30秒执行。媒体文件生成回调长时间不返回时，保留handleState=3等待后续人工/重试处理。
                delay(30000)
                if (photoHandleQueue.remove(messageRetryDTO)) {
                    AppLog.w(TAG, "photo media file generate timeout, drop wait media task $messageRetryDO")
                }
            }
//            setShootingIndexList(mutableListOf())
//            if (tmpShootingData == null) {
//
//            }
            AppLog.i(TAG,"startShooting photo")

        }
    }

    fun checkHandlePhotoSave(messageHashCode:Int?=null) {
        val peekMessageRetryDTO = photoHandleQueue.peek()
        AppLog.d(TAG, "6 flyMedia peek queue and check $messageHashCode ${peekMessageRetryDTO?.hashCode()} ${peekMessageRetryDTO?.payloadDTO?.cameraType}")

        val hasGeneratedMedia = peekMessageRetryDTO?.fileIndexListAr?.isNotEmpty() == true
                || !peekMessageRetryDTO?.fileNameList.isNullOrBlank()
        if (peekMessageRetryDTO != null && hasGeneratedMedia) {
            if (messageHashCode == null || messageHashCode == peekMessageRetryDTO.hashCode()) {
                AppLog.d(TAG, "7 flyMedia peek queue trigger photo save $messageHashCode ${peekMessageRetryDTO?.hashCode()} ${peekMessageRetryDTO?.payloadDTO?.cameraType}")
                handlePhotoSave()
            }
        }
    }
    fun handlePhotoSave() {
        val messageRetryDTO = photoHandleQueue.poll() ?: return
        savePhotoMessage(messageRetryDTO)
    }

    private fun savePhotoMessage(messageRetryDTO: MessageRetryDTO) {
        val messageRetryDO = messageRetryDTO.messageRetryDO
        messageRetryDO.fileIndexList = messageRetryDTO.fileIndexListAr?.joinToString(",") ?: ""
        messageRetryDO.fileNameList = messageRetryDTO.fileNameList
        messageRetryDO.handleState = 0
        initMediaStates(messageRetryDO)
        AppLog.d(TAG, "8 flyMedia poll queue and photo save $messageRetryDTO ")

        // 保存数据到数据库
        scope.launch(Dispatchers.IO) {
            if (messageRetryDO.id == null) {
                val retryDOId = messageRetryService.saveMessageRetry(messageRetryDO)
                messageRetryDO.id = retryDOId
            } else {
                messageRetryService.updateGeneratedMedia(messageRetryDO)
            }
            AppLog.d(TAG, "9 flyMedia poll queue and photo save to db $messageRetryDO ")

            setHaveWaitSyncData(true)
//            if (messageRetryDO?.fileIndexList?.isNotBlank() == true || messageRetryDO?.fileNameList?.isNotBlank() == true) {
//                // 触发上传
//                app.payloadInfoVm.productChannelMsg(PayloadChannelMsgDTO(PayloadChannelMsgDTO.PAYLOAD_MSG_TYPE_MEDIA_UPLOAD, messageRetryDO, retryNum = 0))
////                triggerMediaUpload(messageRetryDO!!)
//
////                payloadService.handlePictureSync(messageRetryDO!!.dataId, messageRetryDO!!.version,
////                    messageRetryDO!!.startOrderId, messageRetryDO!!.fileIndexList, messageRetryDO!!.fileNameList, ComponentIndexType.valueOf(messageRetryDO!!.payloadIndex ?: ComponentIndexType.LEFT_OR_MAIN.name))
//            }
        }
        AppLog.d(TAG, "11 flyMedia photo save end to endshootingstatus ")

        endShootingStatus()
        AppLog.i(TAG, "Save to DB $messageRetryDO")
    }


    /**
     * 定义是否录像
     */
    fun setIsRecording(state:Boolean, index: ComponentIndexType) {
        _isRecording.value = state

        val payloadRecord = payloadRepository.ch4PayloadRecord.value ?: return

        val payload = payloadRepository.payloadMap.value[index] ?: return
        if (!state && tmpRecordingData != null) {
            // 结束录像
            tmpRecordingData?.recordEndTime = System.currentTimeMillis()
            tmpRecordingData?.fileIndexList = _componentIndexRecordingIndexList.value.get(payload)?.joinToString(",")
            tmpRecordingData?.endOrderId = payloadRecord?.getOrderId()
            tmpRecordingData?.recordingEndTime = _recordTimeMap.value.getOrDefault(index,0)
            tmpRecordingData?.endLat = payloadRecord?.getLat()
            tmpRecordingData?.endLon = payloadRecord?.getLon()
            tmpRecordingData?.handleState = 0
            // 处理保存录像关系数据

            scope.launch(Dispatchers.IO) {


                if (tmpRecordingData?.fileIndexList.isNullOrBlank()) {
                    tmpWaitUpdateMediaData = tmpRecordingData
                } else {
                    if (tmpRecordingData!!.dataId.isNotBlank() == true) {
                        val primaryKey = messageRetryService.saveMessageRetry(tmpRecordingData!!)
                        tmpRecordingData?.id = primaryKey
                        AppLog.i(TAG,"waitUpdateFileNameList record $primaryKey")
                        setHaveWaitSyncData(true)
                    }
                }
                tmpRecordingData = null

            }
            AppLog.i(TAG, "recordingVideoData $tmpRecordingData")
        } else if(state) {
            // 开始录像
            // 清除数据
            AppLog.i(TAG,"startRecording video")
            _componentIndexRecordingIndexList.update { oldMap ->
                oldMap + (payload to mutableListOf())
            }
//            app.baseInfoVM.getPayload(componentIndexType)
//                ?.let { componentIndexRecordingIndexList.put(it, mutableListOf()) }
//            _recordingIndexList.value = mutableListOf()
            tmpRecordingTime = 0
            tmpRecordingData = null
            val dataId = currentMediaGatewaySn()
            if (payloadRecord?.getVersion() != null && payloadRecord?.getOrderId() != null) {
                tmpRecordingData = MessageRetryDO(null,dataId, payloadRecord.getVersion(),"video", payloadRecord.getOrderId(),
                    recordingStartTime = _recordTimeMap.value.getOrDefault(index,0), recordStartTime = System
                        .currentTimeMillis(), handleState = 3, payloadIndex = index.name)
            }

        }
    }

    /**
     * 定义录像时间
     */
    fun setRecordTime(time:Int,index: ComponentIndexType) {
        _recordTimeMap.update { oldMap ->
            val oldData = oldMap[index] ?: return
            if (oldData >= time) {
                return
            }
            oldMap + (index to time)
        }
    }

    /**
     * 处理照片生成后的逻辑
     */
    fun handlePhotoGenerate(mediaFile: GeneratedMediaFileInfo, componentIndexType: ComponentIndexType) {

        val peekMessageRetryDTO = photoHandleQueue
            .firstOrNull { it.payloadDTO?.componentIndexType == componentIndexType }
        AppLog.i(TAG, "relative photo $peekMessageRetryDTO $mediaFile")

        // 更新数据文件字段，追加文件
        peekMessageRetryDTO?.fileIndexListAr?.add(mediaFile.index.toString())
        if (peekMessageRetryDTO != null) {
            photoHandleQueue.remove(peekMessageRetryDTO)
            savePhotoMessage(peekMessageRetryDTO)
        } else {
            saveGeneratedPhotoFallback(
                componentIndexType,
                mediaFile.index.toString(),
                null,
                System.currentTimeMillis()
            )
        }
    }

    fun handlePhotoGenerate(mediaFile: String) {

        val peekMessageRetryDTO = photoHandleQueue.peek()
        AppLog.i(TAG, "relative photo name $peekMessageRetryDTO $mediaFile")

        // 更新数据文件字段，追加文件
        peekMessageRetryDTO?.fileNameList = mediaFile
        // filename逻辑处理，直接保存
        if (peekMessageRetryDTO != null) {
            handlePhotoSave()
        } else {
            val payloadIndex = payloadRepository.ch4Payload()?.componentIndexType ?: ComponentIndexType.LEFT_OR_MAIN
            saveGeneratedPhotoFallback(payloadIndex, null, mediaFile, System.currentTimeMillis())
        }
    }

    private fun saveGeneratedPhotoFallback(
        componentIndexType: ComponentIndexType,
        fileIndex: String?,
        fileName: String?,
        recordTime: Long
    ) {
        val payloadRecord = takeAlarmPhotoOrigin(componentIndexType) ?: payloadRepository.ch4PayloadRecord.value
        val messageRetryDO = MessageRetryDO(
            null,
            currentMediaGatewaySn(),
            payloadRecord?.getVersion(),
            "photo",
            payloadRecord?.getOrderId(),
            payloadRecord?.getLat(),
            payloadRecord?.getLon(),
            recordingStartTime = _recordTimeMap.value.getOrDefault(componentIndexType, 0),
            recordStartTime = recordTime,
            handleState = 0,
            payloadIndex = componentIndexType.name
        )
        messageRetryDO.fileIndexList = fileIndex ?: ""
        messageRetryDO.fileNameList = fileName
        initMediaStates(messageRetryDO)
        scope.launch(Dispatchers.IO) {
            val retryDOId = messageRetryService.saveMessageRetry(messageRetryDO)
            messageRetryDO.id = retryDOId
            setHaveWaitSyncData(true)
            AppLog.i(TAG, "Save fallback generated photo to DB $messageRetryDO")
        }
        endShootingStatus()
    }

    /**
     * 处理录像文件索引生成后续
     */
    fun addRecordingIndexList(data:Int, componentIndexType: ComponentIndexType) {
        val payload = payloadRepository.payloadMap.value[componentIndexType] ?: return
//        val recordList = _componentIndexRecordingIndexList..getOrDefault(payload, mutableListOf())
//        recordList.add(data)

        _componentIndexRecordingIndexList.update{oldMap ->
            val oldList = oldMap[payload] ?: mutableListOf()
            oldList.add(data)
            oldMap + (payload to oldList)
        }
//        componentIndexRecordingIndexList.put(payload, recordList)
    }

    /**
     * 触发拍照
     *
     */
    internal fun triggerAlarmPhoto(componentIndexType: ComponentIndexType, event: PayloadRepository.AlarmPhotoEvent) {
        val candidate = event.candidate
        val policy = payloadRepository.alarmSnapshotInitialization.photos
        payloadRepository.refreshAlarmPhotoThreshold()
        fun cameraAvailable() = checkIsAppTakePhoto() && !shootingStatus.value && !_shootingStatus.value &&
                componentIndexType == payloadRepository.getCh4AlarmTakePhotoPayload()
        if (!cameraAvailable() || !policy.reserve(candidate)) return

        // A lost SDK completion must not block later packets or authorize a late mode-change callback.
        val timeout = scope.launch {
            delay(10_000)
            alarmPhotoOrigins.remove(componentIndexType, event)
            if (policy.finish(candidate)) AppLog.w(TAG, "Alarm camera request timed out for ${candidate.order}")
        }
        fun fail(error: IDJIError) {
            timeout.cancel()
            alarmPhotoOrigins.remove(componentIndexType, event)
            if (policy.finish(candidate)) AppLog.w(TAG, "Alarm photo failed: ${error.errorCode()}")
        }
        val keys = KeyManager.getInstance()
        val shutterCallback = object : CommonCallbacks.CompletionCallbackWithParam<EmptyMsg> {
            override fun onSuccess(result: EmptyMsg?) {
                policy.finish(candidate) { startShootingStatus() }
                AppLog.i(TAG, "ch4alarm take photo success $result")
            }
            override fun onFailure(error: IDJIError) = fail(error)
        }
        fun shoot() {
            payloadRepository.refreshAlarmPhotoThreshold()
            val submitted = cameraAvailable() && policy.submit(candidate) {
                alarmPhotoOrigins[componentIndexType] = event
                keys.performAction(KeyTools.createKey(CameraKey.KeyStartShootPhoto, componentIndexType), shutterCallback)
            }
            if (!submitted) {
                timeout.cancel()
                policy.finish(candidate)
            }
        }

        val mode = keys.getValue(KeyTools.createKey(CameraKey.KeyCameraMode, componentIndexType))
        val recording = keys.getValue(KeyTools.createKey(CameraKey.KeyIsRecording, componentIndexType))
        if (mode?.isPhotoMode == true || (recording == true && mode?.isVideoMode == true)) {
            shoot()
        } else {
            keys.setValue(KeyTools.createKey(CameraKey.KeyCameraMode, componentIndexType), CameraMode.PHOTO_NORMAL,
                object : CompletionCallback {
                    override fun onSuccess() = shoot()
                    override fun onFailure(error: IDJIError) = fail(error)
                })
        }
    }

    fun handleDataVersionChange(previous:String?, current:String?) {
        // 只有在录像中时向下处理
        if (_isRecording.value != true) {
            return
        }
        // 没有监测数据也不向下执行
        val payloadRecord = payloadRepository.ch4PayloadRecord.value
        val gatewaySn = currentMediaGatewaySn()
        if (payloadRecord == null || payloadRecord.getVersion() == null || payloadRecord.getOrderId() == null
            || gatewaySn.isBlank()) {
            return
        }
        // 获得当前设置的默认负载
        val defaultComponentIndexType = payloadRepository.ch4AlarmTakePhotoPayload.value
        tmpRecordingData = MessageRetryDO(null, gatewaySn, payloadRecord.getVersion(), "video", payloadRecord.getOrderId(),
            payloadRecord.getLat(),payloadRecord.getLon(),
            recordingStartTime = _recordTimeMap.value.getOrDefault(defaultComponentIndexType,0), recordStartTime =
                System
                .currentTimeMillis(),handleState = 3)
    }

    private fun currentMediaGatewaySn(): String {
        return deviceInfoRepository.currentRemoteControllerSn()?.takeIf { it.isNotBlank() } ?: ""
    }

    /**
     * 生产消息
     */
    fun productChannelMsg(payloadMediaMsg: PayloadChannelMsgDTO) {
        scope.launch {
            payloadChannel.send(payloadMediaMsg)
        }
    }

    /**
     * 生产后处理消息
     */
    fun productAfterChannelMsg(payloadMediaMsg: PayloadChannelMsgDTO) {
        scope.launch {
            afterPayloadChannel.send(payloadMediaMsg)
        }
    }

    // 启动协程消费  后处理队列
    fun startAfterChannelConsumer() {
        scope.launch(Dispatchers.IO) {
            // 启动消费者
            val consumerCount = 3
            repeat(consumerCount) {
                launch {
                    for (task in afterPayloadChannel) {
                        // 处理照片消息的后续逻辑
                        handleAfterChannelTask(task)
                    }
                }
            }

        }
    }


    // 启动协程消费
    fun startChannelConsumer() {
        scope.launch(Dispatchers.IO) {
            // 启动消费者
            val consumerCount = 3
            repeat(consumerCount) {
                launch {
                    for (task in payloadChannel) {
                        // 处理照片消息的后续逻辑
                        handleChannelTask(task)
                    }
                }
            }

        }
    }

    /**
     * 负载Channel消费者处理方法
     */
    private suspend fun handleChannelTask(payloadMsg: PayloadChannelMsgDTO) {
        AppLog.d(TAG, "handle message $payloadMsg")
        when (payloadMsg.msgType) {
            PayloadChannelMsgDTO.PAYLOAD_MSG_TYPE_MEDIA -> {
                handlePayloadMediaMsg(
                    payloadMsg.msgContent as PayloadMediaMsgContentDTO,
                    payloadMsg
                )
            }
//            PayloadChannelMsgDTO.PAYLOAD_MSG_TYPE_MEDIA_UPLOAD -> {
//                handlePayloadMediaUploadMsg(payloadMsg.msgContent as MessageRetryDO, payloadMsg)
//            }
            else -> {}
        }
        // 处理后续逻辑（原：FlyMediaVm handlePayloadDataNewMediaFile)
    }

    /**
     * 延迟3秒处理（告警照片和传递的记录后一条记录的数据）
     */
    private suspend fun handleAfterChannelTask(payloadMsg: PayloadChannelMsgDTO) {
        AppLog.d(TAG, "handle message $payloadMsg")
        when (payloadMsg.msgType) {
            PayloadChannelMsgDTO.PAYLOAD_MSG_TYPE_MEDIA -> {
                val payloadData = payloadMsg.msgContent as PayloadMediaMsgContentDTO
                // 查询当前orderId数据，然后进行数据过滤；如果是甲烷数据则。重新放入原来的队列处理
                val localData = payloadService.getHistoryData(
                    payloadData.dataId, payloadData.historyVersion ?: return, payloadData.orderId
                )
                AppLog.d(TAG, "handle historydata localData  $localData")

                if (localData == null) {
                    return
                }
                // 如果已经关联照片了，也不向下处理
                if (!localData.sourceFile.isNullOrEmpty()) {
                    return
                }
                // 非告警数据也不向下处理
                payloadRepository.adjustDbData(localData);
                val ch4 = localData.ch4 ?: 0.0f
                if (ch4 <= 0) {
                    return
                }
                AppLog.d(TAG, "rehandle payloadMsg $payloadMsg")
                handlePayloadMediaMsg(payloadData, payloadMsg)
            }
//            PayloadChannelMsgDTO.PAYLOAD_MSG_TYPE_MEDIA_UPLOAD -> {
//                handlePayloadMediaUploadMsg(payloadMsg.msgContent as MessageRetryDO, payloadMsg)
//            }
            else -> {}
        }
    }

    /**
     * 处理负载回传的媒体文件数据
     */
    private suspend fun handlePayloadMediaMsg(
        payloadMsg: PayloadMediaMsgContentDTO,
        payloadChannelMsg: PayloadChannelMsgDTO
    ) {
        // 如果没有甲烷负载直接返回(目前接收到的数据会早于甲烷负载识别，所以不应该直接返回，应该放入循环处理)
        val ch4Payload = payloadRepository.ch4Payload()
//        val payloadDTO = app.baseInfoVM.ch4Payload.value
//        if (ch4Payload == null) {
//            return
//        }
        val historyVersion = payloadMsg.historyVersion ?: payloadRepository.staticMediaOrigin(payloadMsg.version, payloadMsg.orderId)
        val localData = if (historyVersion != null) {
            payloadService.getHistoryData(payloadMsg.dataId, historyVersion, payloadMsg.orderId)
        } else {
            payloadService.getMediaHistoryData(payloadMsg.version, payloadMsg.orderId, payloadMsg.sourceVersion)
        }

        if (localData == null || ch4Payload == null) {
            // 如果查询不到数据，则等待1秒后，再次放入队列
            if (payloadChannelMsg.retryNum < 3) {
                // 此处可能payloadMsg的versionKey为空，则重新获取版本号
                if (payloadMsg.version == null) {
                    payloadMsg.version = payloadRepository.ch4PayloadRecord.value?.getVersion()
                }
                delay(1000)
                payloadChannelMsg.retryNum++
                payloadChannelMsg.msgContent = payloadMsg
                AppLog.d(TAG, "retryHandlePayload $payloadChannelMsg")
                productChannelMsg(payloadChannelMsg)
            }
            return
        }
        AppLog.d(TAG, "handlePayloadMediaMsg $localData , $payloadMsg")
        // 如果查询到数据则判断甲烷数据是否为0（过滤后的数据）， 如果为0,则触发生成逻辑，不向下进行
        payloadRepository.adjustDbData(localData);
        val ch4 = localData.ch4 ?: 0.0f
        if (ch4 <= 0) {
            if (localData.packetVersionKey != null) return // Never move a static photo to the next sample.
            // 增加处理逻辑，如果当前媒体关联的记录过滤后不是告警数据；则查询下一个序号数据；判断是否是告警数据；如果已则关联到这个上面（延迟3秒执行，防止数据错乱）
            delay(3000)
            val newPayloadMsg =
                payloadMsg.copy(orderId = (payloadMsg.orderId.toInt() + 1).toString(), historyVersion = localData.versionKey)
            productAfterChannelMsg(payloadChannelMsg.copy(msgContent = newPayloadMsg, retryNum = 0))

            handlePhotoGenerate(payloadMsg.fileName)
            return;
        }

        // 更新数据库
        payloadService.handlePictureSync(
            localData.dataId, localData.versionKey,
            localData.orderId.toString(), null, payloadMsg.fileName, ch4Payload.componentIndexType!!
        )

        // Static history is local; flight media retain their existing upload and MQTT flow.
        if (localData.packetVersionKey != null) return

        // 生成重试消息（重试消息包含文件上传重试）
        val messageRetryDO = MessageRetryDO(
            null,
            payloadMsg.dataId,
            payloadMsg.version,
            "photo",
            payloadMsg.orderId,
            localData.lat?.toString(),
            localData.lon?.toString(),
            recordingStartTime = 0,
            recordStartTime = payloadMsg.recordTime,
            handleState = 0,
            payloadIndex = ch4Payload.componentIndexType?.name
        )
        messageRetryDO.fileNameList = payloadMsg.fileName
        messageRetryDO.fileIndexList = ""
        initMediaStates(messageRetryDO)
        val retryDOId = messageRetryService.saveMessageRetry(messageRetryDO)
        messageRetryDO.id = retryDOId
        setHaveWaitSyncData(true)

        // 发送告警记录和媒体文件名的关联关系mqtt消息
        scope.launch{
            syncCh4RecordWithImage(localData, payloadMsg)
        }
//        // 发送触发上传的消息到消息队列
//        productChannelMsg(PayloadChannelMsgDTO(PayloadChannelMsgDTO.PAYLOAD_MSG_TYPE_MEDIA_UPLOAD, messageRetryDO, retryNum = 0))
    }

    private fun initMediaStates(messageRetryDO: MessageRetryDO) {
        if (messageRetryDO.mediaPullState.isNullOrBlank()) {
            messageRetryDO.mediaPullState = MessageRetryDO.MEDIA_PULL_WAIT
        }
        if (messageRetryDO.mediaUploadState.isNullOrBlank()) {
            messageRetryDO.mediaUploadState = MessageRetryDO.MEDIA_UPLOAD_WAIT
        }
    }

    /**
     * 同步甲烷记录和图片的关联关系
     */
    suspend fun syncCh4RecordWithImage(methaneData: LocalMetharenDO, payloadMsg: PayloadMediaMsgContentDTO) {
        // 定义发送mqtt数据对象
        val imgMqttMsg = AlarmImageMsgDTO(methaneData.versionKey, methaneData.orderId, payloadMsg.fileName,
            "photo", methaneData.sourceVersion, System.currentTimeMillis() )

        val syncDataId = if (payloadMsg.receiptKey == null) mqttManager.currentGatewaySn()
            else payloadMsg.dataId.takeIf { it.isNotBlank() }
        if (syncDataId != null) {
            val syncMsg = GsonSingleton.gson.toJson(imgMqttMsg)
            val pubState = mqttManager.syncImDataMsg(syncMsg, syncDataId)
//               AppLog.d("payloadRecord", "${startTime} send mqtt finish ${LocalDateTime.now()} ${pubState}")
            if (!pubState) {
                // 保存失败消息，等待重试
//                       AppLog.d("payloadRecord", "${startTime} start save to db messageRetry ${LocalDateTime.now()}")
                messageRetryService.saveMessageRetry(
                    MessageRetryDO(
                        dataId = syncDataId,
                        mqttMessage = syncMsg,
                        messageType = "mqtt",
                        mqttType = "imdata",
                        handleState = 2,
                        mqttTopic = PUB_IMDATA_TOPIC_PREFIX + syncDataId,
                    ))
            }
        }
    }
}
