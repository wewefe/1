package com.kingfisheruav.uavbase.models

import android.content.Context
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kingfisheruav.uavbase.db.entity.MessageRetryDO
import com.kingfisheruav.uavbase.db.entity.MessageRetryOverviewDO
import com.kingfisheruav.uavbase.models.dto.MessageRetryDTO
import com.kingfisheruav.uavbase.models.dto.MessageSyncShowDTO
import com.kingfisheruav.uavbase.models.dto.PayloadChannelMsgDTO
import com.kingfisheruav.uavbase.models.dto.PayloadMediaMsgContentDTO
import com.kingfisheruav.uavbase.repository.MediaRepository
import com.kingfisheruav.uavbase.repository.MsgSyncRepository
import com.kingfisheruav.uavbase.repository.PayloadRepository
import com.kingfisheruav.uavbase.services.MessageRetryService
import com.kingfisheruav.uavbase.services.MqttManager
import com.kingfisheruav.uavbase.services.PayloadService
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.ConfigConstant
import com.kingfisheruav.uavbase.utils.ConstantUtil
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.v5.manager.datacenter.media.MediaFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.concurrent.LinkedBlockingQueue
import javax.inject.Inject

data class MediaSyncCount(
    val waitPull: Int = 0,
    val cachedWaitUpload: Int = 0,
    val uploadedSuccess: Int = 0
)

data class MqttRetryCount(
    val waitSend: Int = 0,
    val sentSuccess: Int = 0
)

data class MediaRangeCount(
    val generated: Int = 0,
    val completed: Int = 0
)

data class CurrentSyncOverview(
    val photo: MediaSyncCount = MediaSyncCount(),
    val video: MediaSyncCount = MediaSyncCount(),
    val mqtt: MqttRetryCount = MqttRetryCount()
)

data class RangeSyncOverview(
    val photo: MediaRangeCount = MediaRangeCount(),
    val video: MediaRangeCount = MediaRangeCount(),
    val mqtt: MqttRetryCount = MqttRetryCount()
)

data class DataSyncOverview(
    val rangeDays: Int = 1,
    val current: CurrentSyncOverview = CurrentSyncOverview(),
    val range: RangeSyncOverview = RangeSyncOverview()
)

//class FlyMediaVmFactory(private val application: ZkApplication,
//                        private val messageRetryService: MessageRetryService,
//                        private val mqttManager: MqttManager,
//                        private val payloadService: PayloadService):ViewModelProvider.Factory{
//    override fun <T : ViewModel> create(modelClass: Class<T>): T {
//        if (modelClass.isAssignableFrom(FlyMediaVm::class.java)) {
//            return FlyMediaVm(application, messageRetryService, mqttManager, payloadService) as T
//        }
//        throw IllegalArgumentException("Unknown ViewModel class")
//    }
//}

/**
 * 飞行数据-相机数据对象
 */
@HiltViewModel
class FlyMediaVm  @Inject constructor(
    @param:ApplicationContext private val appContext: Context,
    private val messageRetryService: MessageRetryService,
                 private val mqttManager: MqttManager,
                 private val payloadService: PayloadService,
                 private val mediaRepository: MediaRepository,
                private val msgSyncRepository: MsgSyncRepository,
                private val payloadRepository: PayloadRepository,
    ): ViewModel(){
//    private val app by lazy { getApplication<ZkApplication>() }

    // 主vm对象
    lateinit var mainVm: MainVm
    // 当前拍照的相机负载（用于判断不同的相机负载，执行不同的拍照逻辑)(录像有可能也需要判断)
    // 临时数据：录像开始时记录临时值，录像结束时更新临时值并处理保存
    var tmpRecordingData: MessageRetryDO? = null
    // 临时数据：录像结束时间值（当录像结束时，取得的recordingTime的最大值）
    var tmpRecordingTime:Int = 0

    // 临时数据：媒体拍照、录像完成后；入库时如果是空索引，则保存到这个临时对象中； 负载发消息过来后解析媒体文件名称；
    var tmpWaitUpdateMediaData:MessageRetryDO? = null
    // 优化拍照逻辑方案,使用队列保存2024-09-19
    val photoHandleQueue = LinkedBlockingQueue<MessageRetryDTO>(10000)

    /**
     * 是否有待同步数据
     */
    private val _haveWaitSyncData = MutableLiveData<Boolean>(false)
    val haveWaitSyncData: LiveData<Boolean>
        get() = _haveWaitSyncData
    fun setHaveWaitSyncData(data:Boolean) {
        mediaRepository.setHaveWaitSyncData(data)
//        viewModelScope.launch {
//            _haveWaitSyncData.value = data
//        }
    }
    // 文件处理状态
    var handleFileSyncStatus:Boolean = false

    /**
     * 显示待同步框
     */
    private val _showWaitUploadData = MutableLiveData<Boolean>(false)
    val showWaitUploadData: LiveData<Boolean>
        get() = _showWaitUploadData
    fun setShowWaitUploadData(data:Boolean) {
        viewModelScope.launch {
            _showWaitUploadData.value = data
        }

    }

    /**
     * 当前处理的文件名称(mqtt则显示：mqtt)
     */
    private val _currentHandleProgress = MutableLiveData<MessageSyncShowDTO?>(null)
    val currentHandleProgress: LiveData<MessageSyncShowDTO?>
        get() = _currentHandleProgress
    fun setCurrentHandleProgress(data:MessageSyncShowDTO?) {
        viewModelScope.launch {
            _currentHandleProgress.value = data
        }

    }


    /**
     * 是否开始上传
     */
    private val _enableSyncData = MutableLiveData<Boolean>(false)
    val enableSyncData: LiveData<Boolean>
        get() = _enableSyncData
    fun setEnableSyncData(data:Boolean) {
        viewModelScope.launch {
            _enableSyncData.value = data
            if (!data) {
                _showWaitUploadData.value = false
            }
        }

    }

    // 当前是否在直播
    // 当前记录纬度
//    private val _isStreaming = MutableLiveData<Boolean>(false)
//    val isStreaming: LiveData<Boolean>
//        get() = _isStreaming
//    fun setIsStreaming(data:Boolean) {
//        _isStreaming.value = data
//    }

    /**
     * 统计数字
     */
    private val _videoNum = MutableLiveData<Int>(0)
    val videoNum: LiveData<Int> = _videoNum

    private val _photoNum = MutableLiveData<Int>(0)
    val photoNum: LiveData<Int> = _photoNum

    private val _retryNum = MutableLiveData<Int>(0)
    val retryNum: LiveData<Int> = _retryNum

    /**
     * add 20240724
     */
    private val _videoSuccessNum = MutableLiveData<Int>(0)
    val videoSuccessNum: LiveData<Int> = _videoSuccessNum

    private val _photoSuccessNum = MutableLiveData<Int>(0)
    val photoSuccessNum: LiveData<Int> = _photoSuccessNum

    private val _retrySuccessNum = MutableLiveData<Int>(0)
    val retrySuccessNum: LiveData<Int> = _retrySuccessNum

    private val _videoFailedNum = MutableLiveData<Int>(0)
    val videoFailedNum: LiveData<Int> = _videoFailedNum

    private val _photoFailedNum = MutableLiveData<Int>(0)
    val photoFailedNum: LiveData<Int> = _photoFailedNum

    private val _retryFailedNum = MutableLiveData<Int>(0)
    val retryFailedNum: LiveData<Int> = _retryFailedNum

    private val _allWaitHandleNum = MutableLiveData<Int>(0)
    val allWaitHandleNum: LiveData<Int> = _allWaitHandleNum

    private val _haseHandleNum = MutableLiveData<Int>(0)
    val haseHandleNum: LiveData<Int> = _haseHandleNum

    private val _errorHandleNum = MutableLiveData<Int>(0)
    val errorHandleNum: LiveData<Int> = _errorHandleNum

    private val _uploadProgress = MutableLiveData<Int>(0)
    val uploadProgress: LiveData<Int> = _uploadProgress

    private val _dataSyncOverview = MutableLiveData(DataSyncOverview())
    val dataSyncOverview: LiveData<DataSyncOverview> = _dataSyncOverview



    init {
        viewModelScope.launch(Dispatchers.IO) {
            mediaRepository.haveWaitSyncData.collect{
                viewModelScope.launch{
                    _haveWaitSyncData.value = it
                }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            msgSyncRepository.remainToProcessNum.collect{
                viewModelScope.launch {
                    _retryNum.value = it
                    _retryFailedNum.value = 0
                    _retrySuccessNum.value = 0
                }
            }
        }
    }

    suspend fun refreshDataSyncOverview(rangeDays: Int) {
        val currentData = withContext(Dispatchers.IO) {
            messageRetryService.syncOverviewData(0L)
        }
        val rangeData = withContext(Dispatchers.IO) {
            messageRetryService.syncOverviewData(syncOverviewStartTime(rangeDays))
        }
        val overview = DataSyncOverview(
            rangeDays = rangeDays,
            current = buildCurrentSyncOverview(currentData),
            range = buildRangeSyncOverview(rangeData)
        )
        val hasPendingMedia = overview.current.photo.waitPull > 0 ||
                overview.current.photo.cachedWaitUpload > 0 ||
                overview.current.video.waitPull > 0 ||
                overview.current.video.cachedWaitUpload > 0
        if (hasPendingMedia) {
            mediaRepository.setHaveWaitSyncData(true)
        }
        withContext(Dispatchers.Main) {
            _dataSyncOverview.value = overview
        }
    }

    private fun syncOverviewStartTime(rangeDays: Int): Long {
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.DAY_OF_YEAR, -(rangeDays - 1).coerceAtLeast(0))
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }

    private fun buildCurrentSyncOverview(data: List<MessageRetryOverviewDO>): CurrentSyncOverview {
        var photoWaitPull = 0
        var photoCached = 0
        var photoUploaded = 0
        var videoWaitPull = 0
        var videoCached = 0
        var videoUploaded = 0
        var mqttWaitSend = 0
        var mqttSentSuccess = 0

        data.forEach { item ->
            when (item.messageType) {
                "photo", "video" -> {
                    val count = mediaMessageFileCount(item)
                    val uploaded = item.mediaUploadState == MessageRetryDO.MEDIA_UPLOAD_REPORTED || item.handleState == 1
                    val cached = item.mediaPullState == MessageRetryDO.MEDIA_PULL_PULLED &&
                            !item.localFilePath.isNullOrBlank()
                    if (item.messageType == "photo") {
                        when {
                            uploaded -> photoUploaded += count
                            cached -> photoCached += count
                            else -> photoWaitPull += count
                        }
                    } else {
                        when {
                            uploaded -> videoUploaded += count
                            cached -> videoCached += count
                            else -> videoWaitPull += count
                        }
                    }
                }

                "mqtt" -> {
                    if (item.handleState == 0 || item.handleState == 2) {
                        mqttWaitSend += 1
                    } else if (item.handleState == 1) {
                        mqttSentSuccess += 1
                    }
                }
            }
        }

        return CurrentSyncOverview(
            photo = MediaSyncCount(photoWaitPull, photoCached, photoUploaded),
            video = MediaSyncCount(videoWaitPull, videoCached, videoUploaded),
            mqtt = MqttRetryCount(mqttWaitSend, mqttSentSuccess)
        )
    }

    private fun buildRangeSyncOverview(data: List<MessageRetryOverviewDO>): RangeSyncOverview {
        var photoGenerated = 0
        var photoCompleted = 0
        var videoGenerated = 0
        var videoCompleted = 0
        var mqttWaitSend = 0
        var mqttSentSuccess = 0

        data.forEach { item ->
            when (item.messageType) {
                "photo" -> {
                    val count = mediaMessageFileCount(item)
                    photoGenerated += count
                    if (item.mediaUploadState == MessageRetryDO.MEDIA_UPLOAD_REPORTED || item.handleState == 1) {
                        photoCompleted += count
                    }
                }

                "video" -> {
                    val count = mediaMessageFileCount(item)
                    videoGenerated += count
                    if (item.mediaUploadState == MessageRetryDO.MEDIA_UPLOAD_REPORTED || item.handleState == 1) {
                        videoCompleted += count
                    }
                }

                "mqtt" -> {
                    if (item.handleState == 0 || item.handleState == 2) {
                        mqttWaitSend += 1
                    } else if (item.handleState == 1) {
                        mqttSentSuccess += 1
                    }
                }
            }
        }

        return RangeSyncOverview(
            photo = MediaRangeCount(photoGenerated, photoCompleted),
            video = MediaRangeCount(videoGenerated, videoCompleted),
            mqtt = MqttRetryCount(mqttWaitSend, mqttSentSuccess)
        )
    }

    private fun mediaMessageFileCount(messageRetryDO: MessageRetryOverviewDO): Int {
        val source = messageRetryDO.fileNameList?.takeIf { it.isNotBlank() }
            ?: messageRetryDO.fileIndexList?.takeIf { it.isNotBlank() }
        val count = source
            ?.split(",")
            ?.map { it.trim() }
            ?.count { it.isNotBlank() }
            ?: 0
        return count.coerceAtLeast(1)
    }
//    // 当前飞行数据用户数据标识
//    val flyDataId = MutableLiveData<String?>(null);
    // 当前飞行记录版本标识
//    private val _flyDataVersion = MutableLiveData<String?>(null)
//    // 当前飞行记录序号标识
//    private val _flyDataOrderId = MutableLiveData<String?>(null)
//    // 当前记录经度
//    private val _flyDataLat = MutableLiveData<String?>(null)
//    // 当前记录纬度
//    private val _flyDataLon = MutableLiveData<String?>(null)
//
//    val flyDataVersion: LiveData<String?>
//        get() = _flyDataVersion
//
//    val flyDataOrderId: LiveData<String?>
//        get() = _flyDataOrderId
//
//    val flyDataLat: LiveData<String?>
//        get() = _flyDataLat
//
//    val flyDataLon: LiveData<String?>
//        get() = _flyDataLon

//    fun handleDataVersionChange(previous:String?, current:String?) {
//        // 只有在录像中时向下处理
//        if (_isRecording.value != true) {
//            return
//        }
//        // 没有监测数据也不向下执行
//        val payloadRecord = app.payloadInfoVm.payloadRecord.value
//        if (payloadRecord == null || payloadRecord.getVersion() == null || payloadRecord.getOrderId() == null
//            || ConfigConstant.dataId == null) {
//            return
//        }
//        // 获得当前设置的默认负载
//        val defaultComponentIndexType = app.baseInfoVM.getDefaultComponentIndex()
//        tmpRecordingData = MessageRetryDO(null,ConfigConstant.dataId!!, payloadRecord.getVersion(), "video", payloadRecord.getOrderId(),
//            payloadRecord.getLat(),payloadRecord.getLon(),
//            recordingStartTime = componentIndexRecordingTime.getOrDefault(defaultComponentIndexType,0), recordStartTime = System.currentTimeMillis(),handleState = 3)
//    }

//    fun setVersionOrderId(version:String?, orderId:String?, lat:String?, lon:String?) {
//        // 获得当前设置的默认负载
//        val defaultComponentIndexType = mainActivity.mainVm.defaultSelectComponentIndex.value
//
//        viewModelScope.launch {
//            if (version != _flyDataVersion.value && version != null && orderId != null && ConfigConstant.dataId != null) {
//                // 版本切换，去匹配录像文件、录像时间
//                if (_isRecording.value == true) {
//                    tmpRecordingData = MessageRetryDO(null,ConfigConstant.dataId!!, version, "video", orderId,
//                        lat,lon,
//                        recordingStartTime = componentIndexRecordingTime.getOrDefault(defaultComponentIndexType,0), recordStartTime = System.currentTimeMillis(),handleState = 3)
//                }
//            }
//
//            _flyDataVersion.value = version
//            _flyDataOrderId.value = orderId
//            _flyDataLat.value = lat
//            _flyDataLon.value = lon
//        }
//
//    }


//    // 是否录像中：null 未知状态，true 是 false否
//    private val _isRecording = MutableLiveData<Boolean>(false)
//    val isRecording: LiveData<Boolean>
//        get() = _isRecording
//    @RequiresApi(Build.VERSION_CODES.O)
//    fun setIsRecording(data: Boolean, componentIndexType: ComponentIndexType) {
//        // 获得当前负载监测数据对象
//        val payloadRecord = app.payloadInfoVm.payloadRecord.value
//        _isRecording.value = data
//        if (!data && tmpRecordingData != null) {
//            // 结束录像
//            tmpRecordingData?.recordEndTime = System.currentTimeMillis()
//            tmpRecordingData?.fileIndexList = componentIndexRecordingIndexList.get(app.baseInfoVM.getPayload(componentIndexType))?.joinToString(",")
//            tmpRecordingData?.endOrderId = payloadRecord?.getOrderId()
//            tmpRecordingData?.recordingEndTime = componentIndexRecordingTime.getOrDefault(componentIndexType,0)
//            tmpRecordingData?.endLat = payloadRecord?.getLat()
//            tmpRecordingData?.endLon = payloadRecord?.getLon()
//            tmpRecordingData?.handleState = 0
//            // 处理保存录像关系数据
//
//            viewModelScope.launch(Dispatchers.IO) {
//
//
//                if (tmpRecordingData?.fileIndexList.isNullOrBlank()) {
//                    tmpWaitUpdateMediaData = tmpRecordingData
//                } else {
//                    if (tmpRecordingData!!.dataId.isNotBlank() == true) {
//                        val primaryKey = messageRetryService.saveMessageRetry(tmpRecordingData!!)
//                        tmpRecordingData?.id = primaryKey
//                        AppLog.i("FlyMediaVm","waitUpdateFileNameList record $primaryKey")
//                        setHaveWaitSyncData(true)
//                    }
//                }
//                tmpRecordingData = null
//
//            }
//            AppLog.i("tmpRecordingData", "recordingVideoData $tmpRecordingData")
//        } else if(data) {
//            // 开始录像
//            // 清除数据
//            AppLog.i("FlyMediaVm","startRecording video")
//            app.baseInfoVM.getPayload(componentIndexType)
//                ?.let { componentIndexRecordingIndexList.put(it, mutableListOf()) }
////            _recordingIndexList.value = mutableListOf()
//            tmpRecordingTime = 0
//            tmpRecordingData = null
//            var dataId = ConfigConstant.dataId ?: ""
//            if (payloadRecord?.getVersion() != null && payloadRecord?.getOrderId() != null) {
//                tmpRecordingData = MessageRetryDO(null,dataId, payloadRecord.getVersion(),"video", payloadRecord.getOrderId(),
//                     recordingStartTime = componentIndexRecordingTime.getOrDefault(componentIndexType,0), recordStartTime = System.currentTimeMillis(), handleState = 3, payloadIndex = componentIndexType.name)
//            }
//
//        }
//    }
    // 录像时间:s
    val componentIndexRecordingTime = mutableMapOf<ComponentIndexType, Int>()
    private val _recordingTime = MutableLiveData<Int>(0)
    val recordingTime: LiveData<Int>
        get() = _recordingTime
    fun setRecordingTime(data: Int, componentIndexType: ComponentIndexType) {
        val sourceTime = componentIndexRecordingTime.getOrDefault(componentIndexType,0)

        if (data > sourceTime) {
            componentIndexRecordingTime.put(componentIndexType,data)
        }
//        _recordingTime.value = data

    }

//    // 录像文件
//    val componentIndexRecordingIndexList = mutableMapOf<PayloadDTO,MutableList<Int>>()
//    private val _recordingIndexList = MutableLiveData<List<Int>>()
//    val recordingIndexList: LiveData<List<Int>>
//        get() = _recordingIndexList
//    fun setRecordingIndexList(data: List<Int>) {
//        _recordingIndexList.value = data
//    }
//    fun addRecordingIndexList(data:Int, componentIndexType: ComponentIndexType) {
//
//        val payload = app.baseInfoVM.getPayload(componentIndexType)
//        if (payload == null) {
//            return
//        }
//        val recordList = componentIndexRecordingIndexList.getOrDefault(payload, mutableListOf())
//        recordList.add(data)
//        componentIndexRecordingIndexList.put(payload, recordList)
////        val newList = _recordingIndexList.value?.toMutableList() ?: mutableListOf()
////        newList.add(data)
////        _recordingIndexList.value = newList
//    }

//    // 完整开始拍照、结束拍照数据对象处理
//    val shootingStatus = MutableLiveData<Boolean>(false)
//
//    // 临时拍照token，用于判断是否是上一次开始拍照
//    private var takePhotoToken:String? = null
//    private var takePhotoHandleJob:Job?= null
//    fun startShootingStatus() {
//        viewModelScope.launch{
//            shootingStatus.value = true
//        }
//        val currentToken = UUID.randomUUID().toString()
//        takePhotoToken = currentToken
//        takePhotoHandleJob?.cancel()
//        // 定义一个临时字符串，判断5秒后回复可以拍照的逻辑(5秒后字符串相同、且状态还是true；则将状态定义为false)
//        takePhotoHandleJob = viewModelScope.launch(Dispatchers.IO) {
//            delay(3000)
//            if (currentToken == takePhotoToken) {
//               AppLog.d("checkAlarmTriggerPhoto", "11 flyMedia delay 10000 to endshootingstatus ")
//                endShootingStatus()
//            }
//        }
//    }
//
//    fun endShootingStatus() {
//        viewModelScope.launch{
//            shootingStatus.value = false
//        }
//    }

//    // 是否拍照中：null未知 true是，false否
//    private val _isShooting = MutableLiveData<Boolean>(false)
//    val isShooting: LiveData<Boolean>
//        get() = _isShooting
//    @RequiresApi(Build.VERSION_CODES.O)
//    fun setIsShooting(data: Boolean, componentIndexType: ComponentIndexType) {
//        _isShooting.value = data
//
//        val payloadRecord = app.payloadInfoVm.payloadRecord.value
//        /** 处理拍照状态：保存同步文件的逻辑修改：
//         *  时间：20240919
//         *  修改内容：
//         *  1. P1相机逻辑不变：还是在获得文件后关联开始拍照的数据点；
//         *
//         *  2.其他相机如h20, h20t在，触发开始拍照时：判断是否有前一个数据点未处理，如果有则触发保存到媒体数据库。
//         **/
//        if (data) {
//            startShootingStatus()
//            checkHandlePhotoSave()
//           AppLog.d("checkAlarmTriggerPhoto", "5 flyMedia start shooting do $data ${componentIndexType}")
//
//            // 开始拍照
//            var dataId = ConfigConstant.dataId ?: ""
//            if (payloadRecord?.getVersion() != null && payloadRecord?.getOrderId() != null) {
//                val messageRetryDO = MessageRetryDO(null,dataId, payloadRecord?.getVersion(),"photo",
//                    payloadRecord?.getOrderId(), payloadRecord?.getLat(), payloadRecord?.getLon(),
//                    recordingStartTime = componentIndexRecordingTime.getOrDefault(componentIndexType,0), recordStartTime = System.currentTimeMillis(), handleState = 3, payloadIndex = componentIndexType.name)
//                val messageRetryDTO = MessageRetryDTO(messageRetryDO,app.baseInfoVM.getPayload(componentIndexType))
//                photoHandleQueue.offer(messageRetryDTO)
//               AppLog.d("checkAlarmTriggerPhoto", "5 flyMedia start shooting do offer tu queue $messageRetryDTO ${componentIndexType}")
//
//
//                viewModelScope.launch(Dispatchers.IO) {
//                    // 启动一个协程，延迟2秒执行。判断当前的消息是否被消费，如果没有则消费。
//                    delay(2000)
//                    checkHandlePhotoSave(messageRetryDTO.hashCode())
//                }
//            }
////            setShootingIndexList(mutableListOf())
////            if (tmpShootingData == null) {
////
////            }
//            AppLog.i("FlyMediaVm","startShooting photo")
//
//        }
////        else {
////            // 结束拍照
////            if (tmpShootingData != null) {
////                tmpShootingData?.fileIndexList = _shootingIndexList.value?.joinToString(",")
////                tmpShootingData?.handleState = 0
////                // 保存数据到数据库
////
////                viewModelScope.launch(Dispatchers.IO) {
////                    if (tmpShootingData!!.dataId.isNotEmpty()) {
////                        val primaryKey = messageRetryService.saveMessageRetry(tmpShootingData!!)
////                        tmpShootingData?.id = primaryKey
////                        AppLog.i("FlyMediaVm","waitUpdateFileNameList photo $primaryKey $tmpShootingData")
////                        setHaveWaitSyncData(true)
////                        if (tmpShootingData?.fileIndexList?.isNotBlank() == true || tmpShootingData?.fileNameList?.isNotBlank() == true) {
////
////                            // 触发上传
////                            triggerMediaUpload(tmpShootingData!!)
////                        }
////                    }
////
////
////                    if (tmpShootingData?.fileIndexList.isNullOrBlank() && tmpShootingData?.fileNameList.isNullOrBlank()) {
////                        tmpWaitUpdateMediaData = tmpShootingData
////                    } else {
////                        // 定义拍照状态结束
////                        endShootingStatus()
////                        payloadService.handlePictureSync(tmpShootingData!!.dataId, tmpShootingData!!.version,
////                            tmpShootingData!!.startOrderId, tmpShootingData!!.fileIndexList, tmpShootingData!!.fileNameList, mainActivity)
////
////                    }
////                    tmpShootingData = null
////                }
////                AppLog.i("tmpRecordingData", "recordingPhotoData $tmpShootingData")
////
////            }
////        }
//    }
    // 照片文件
    private val _shootingIndexList = MutableLiveData<List<Int>>()
    val shootingIndexList: LiveData<List<Int>>
        get() = _shootingIndexList
    fun setShootingIndexList(data: List<Int>) {
        _shootingIndexList.value = data
    }
    fun addShootingIndexList(data:Int) {
        val newList = _shootingIndexList.value?.toMutableList() ?: mutableListOf()
        newList.add(data)
        _shootingIndexList.value = newList
    }

//    fun checkHandlePhotoSave(messageHashCode:Int?=null) {
//        val peekMessageRetryDTO = photoHandleQueue.peek()
//       AppLog.d("checkAlarmTriggerPhoto", "6 flyMedia peek queue and check $messageHashCode ${peekMessageRetryDTO?.hashCode()} ${peekMessageRetryDTO?.payloadDTO?.cameraType}")
//
//        if (peekMessageRetryDTO != null && peekMessageRetryDTO?.payloadDTO?.cameraType != CameraType.ZENMUSE_P1) {
//            if (messageHashCode == null || messageHashCode == peekMessageRetryDTO.hashCode()) {
//               AppLog.d("checkAlarmTriggerPhoto", "7 flyMedia peek queue trigger photo save $messageHashCode ${peekMessageRetryDTO?.hashCode()} ${peekMessageRetryDTO?.payloadDTO?.cameraType}")
//                handlePhotoSave()
//            }
//        }
//    }

//    fun handlePhotoSave() {
//        val messageRetryDTO = photoHandleQueue.poll() ?: return
//
//        val messageRetryDO = messageRetryDTO.messageRetryDO
//        messageRetryDO.fileIndexList = messageRetryDTO.fileIndexListAr?.joinToString(",") ?: ""
//        messageRetryDO.fileNameList = messageRetryDTO.fileNameList
//        messageRetryDO.handleState = 0
//       AppLog.d("checkAlarmTriggerPhoto", "8 flyMedia poll queue and photo save $messageRetryDTO ")
//
//        // 保存数据到数据库
//        viewModelScope.launch(Dispatchers.IO) {
//            val retryDOId = messageRetryService.saveMessageRetry(messageRetryDO)
//            messageRetryDO.id = retryDOId
//           AppLog.d("checkAlarmTriggerPhoto", "9 flyMedia poll queue and photo save to db $messageRetryDO ")
//
//            setHaveWaitSyncData(true)
////            if (messageRetryDO?.fileIndexList?.isNotBlank() == true || messageRetryDO?.fileNameList?.isNotBlank() == true) {
////                // 触发上传
////                app.payloadInfoVm.productChannelMsg(PayloadChannelMsgDTO(PayloadChannelMsgDTO.PAYLOAD_MSG_TYPE_MEDIA_UPLOAD, messageRetryDO, retryNum = 0))
//////                triggerMediaUpload(messageRetryDO!!)
////
//////                payloadService.handlePictureSync(messageRetryDO!!.dataId, messageRetryDO!!.version,
//////                    messageRetryDO!!.startOrderId, messageRetryDO!!.fileIndexList, messageRetryDO!!.fileNameList, ComponentIndexType.valueOf(messageRetryDO!!.payloadIndex ?: ComponentIndexType.LEFT_OR_MAIN.name))
////            }
//        }
//       AppLog.d("checkAlarmTriggerPhoto", "11 flyMedia photo save end to endshootingstatus ")
//
//        endShootingStatus()
//        AppLog.i("MediaGenerateTest", "Save to DB $messageRetryDO")
//    }

//    /**
//     * 处理照片生成后的处理逻辑
//     */
//    fun handlePhotoGenerate(mediaFile: GeneratedMediaFileInfo, componentIndexType: ComponentIndexType) {
//
//        val peekMessageRetryDTO = photoHandleQueue.peek()
//        AppLog.i("MediaGenerateTest", "relative photo $peekMessageRetryDTO $mediaFile")
//
//        // 更新数据文件字段，追加文件
//        peekMessageRetryDTO?.fileIndexListAr?.add(mediaFile.index.toString())
//        if (componentIndexType == peekMessageRetryDTO?.payloadDTO?.componentIndexType) {
//            if (peekMessageRetryDTO?.payloadDTO?.cameraType == CameraType.ZENMUSE_P1) {
//                // 如果是p1则直接，poll数据。然后执行保存
//                handlePhotoSave()
//            } else {
//               AppLog.d("checkAlarmTriggerPhoto", "11 flyMedia photo generate with not p1 to endshootingstatus ")
//
//                endShootingStatus()
//            }
//        }
//
//    }

//    fun handlePhotoGenerate(mediaFile: String) {
//
//        val peekMessageRetryDTO = photoHandleQueue.peek()
//        AppLog.i("MediaGenerateTest", "relative photo name $peekMessageRetryDTO $mediaFile")
//
//        // 更新数据文件字段，追加文件
//        peekMessageRetryDTO?.fileNameList = mediaFile
//        // filename逻辑处理，直接保存
//        handlePhotoSave()
//    }

//    /**
//     * 触发拍照
//     *
//     */
//    fun triggerShootingPhoto(componentIndexType: ComponentIndexType) {
//       AppLog.d("checkAlarmTriggerPhoto", "2 triggerShootingPhoto ${componentIndexType}")
//
//        // 判断当前相机模式，如果是拍照模式  or  录像中  ，直接拍照， 如果是录像模式但是未执行录像，则切换拍照模式然后拍照
//        val cameraMode = KeyManager.getInstance().getValue(KeyTools.createKey(CameraKey.KeyCameraMode,componentIndexType))
//        val isRecording = KeyManager.getInstance().getValue(KeyTools.createKey(CameraKey.KeyIsRecording,componentIndexType))
//        if (cameraMode?.isPhotoMode == true || (isRecording == true && cameraMode?.isVideoMode == true)) {
//            // 拍照
//            KeyManager.getInstance()
//                .performAction(KeyTools.createKey(CameraKey.KeyStartShootPhoto,componentIndexType),
//                    object : CommonCallbacks.CompletionCallbackWithParam<EmptyMsg> {
//                        override fun onSuccess(p0: EmptyMsg?) {
//                            // 触发开始拍照，定义拍照状态true
//                            startShootingStatus()
//                            AppLog.i("ch4Alarm", "ch4alarm take photo success $p0")
//                           AppLog.d("checkAlarmTriggerPhoto", "3 start shoot photo success $componentIndexType")
//                        }
//
//                        override fun onFailure(p0: IDJIError) {
//                            endShootingStatus()
//                            AppLog.i("ch4Alarm", "ch4alarm take photo failure $p0")
//                           AppLog.d("checkAlarmTriggerPhoto", "3 start shoot photo failure $componentIndexType $p0")
//                        }
//                    })
//        } else {
//            // 切换拍照模式然后拍照
//            KeyManager.getInstance()
//                .setValue(KeyTools.createKey(CameraKey.KeyCameraMode,componentIndexType),
//                    CameraMode.PHOTO_NORMAL,
//                    object : CompletionCallback {
//                        override fun onSuccess() {
//                           AppLog.d("checkAlarmTriggerPhoto", "3 change camera mode success $componentIndexType")
//                            // 开启拍照
//                            KeyManager.getInstance().performAction(KeyTools.createKey(CameraKey.KeyStartShootPhoto,componentIndexType),
//                                object:CompletionCallbackWithParam<EmptyMsg>{
//                                    override fun onSuccess(p0: EmptyMsg?) {
//                                        startShootingStatus()
//                                       AppLog.d("checkAlarmTriggerPhoto", "3 start shoot photo success $componentIndexType")
//                                    }
//
//                                    override fun onFailure(p0: IDJIError) {
//                                        endShootingStatus()
//                                       AppLog.d("checkAlarmTriggerPhoto", "3 start shoot photo failure $componentIndexType $p0")
//                                    }
//                                })
//                        }
//                        override fun onFailure(p0: IDJIError) {
//                            endShootingStatus()
//                           AppLog.d("checkAlarmTriggerPhoto", "3 change camera mode failure $componentIndexType $p0")
//                        }
//                    })
//        }
//
//    }

    /**
     * 查询待上传数据
     */
    suspend fun waitSyncData():List<MessageRetryDO> {
        return messageRetryService.waitSyncAllData()
    }

    fun haseHandleNumAdd() {
        viewModelScope.launch {
            var handleNum = _haseHandleNum.value?.plus(1) ?: 1
            _haseHandleNum.value = handleNum


            _allWaitHandleNum.value?.let{ allNum ->
                setUploadProgress((handleNum.toDouble() / allNum * 100).toInt())
            }

        }
    }

    fun errorHandleNumAdd() {
        viewModelScope.launch {
            _errorHandleNum.value = _errorHandleNum.value?.plus(1) ?: 1
        }
    }

    fun setUploadProgress(progress:Int) {
        viewModelScope.launch {
            _uploadProgress.value = progress
        }
        if (progress == 100) {
            setEnableSyncData(false)
            // 重新计算数据
            viewModelScope.launch(Dispatchers.IO) {
                checkAndGetWaitSyncData()
            }
        }
    }

    /**
     * 获取并重新计算
     */
    suspend fun checkAndGetWaitSyncData():List<MessageRetryDO> {
        // 初始化数据
        viewModelScope.launch {
            _videoNum.value = 0
            _photoNum.value = 0
            _retryNum.value = 0
            _videoSuccessNum.value = 0
            _photoSuccessNum.value = 0
            _retrySuccessNum.value = 0
            _videoFailedNum.value = 0
            _photoFailedNum.value = 0
            _retryFailedNum.value = 0
            _allWaitHandleNum.value = 0
            _errorHandleNum.value = 0
            _haseHandleNum.value = 0
            _uploadProgress.value = 0
        }
        var waitSyncData =  messageRetryService.waitSyncAllData()
        // 定义判断需要显示上传按钮
        if (waitSyncData.isEmpty()) {
            mediaRepository.setHaveWaitSyncData(false)
        }


        waitSyncData.forEach{
            viewModelScope.launch {
                if (it.messageType == "video") {
                    _videoNum.value = _videoNum.value?.plus(1) ?: 1
                } else if (it.messageType == "photo") {
                    var finishFileIndexList = it.finishFileIndexList?.split(",") ?: mutableListOf()

                    var fileSize = 0;
                    if (it.fileIndexList.isNullOrEmpty()) {
                        fileSize = it.fileNameList?.split(",")?.size ?: 0
                    } else {
                        fileSize = it.fileIndexList?.split(",")?.size ?: 0
                    }
                    fileSize -= finishFileIndexList.size
                    if (fileSize < 0) {
                        fileSize = 0
                    }
//                    it.fileIndexList?.split(",")?.forEach {
//                        if (it.isNotBlank() && !finishFileIndexList.contains(it)) {
//                            fileIndexSize++
//                        }
//                    }
                    _photoNum.value = _photoNum.value?.plus(fileSize) ?: 1
                } else {
                    _retryNum.value = _retryNum.value?.plus(1) ?: 1
                }
                // 不再增加待处理数据
                _allWaitHandleNum.value =  (_videoNum.value?:0) + (_photoNum.value?:0)
            }
        }

        return waitSyncData
    }

//    /**
//     * 触发查询待上传数据
//     */
//    fun triggerDataSyncRemind() {
//        viewModelScope.launch {
//            val waitUploadData = withContext(Dispatchers.IO) {
//                waitSyncData()
//            }
//            if(waitUploadData.size > 0 ) {
//                // 表示有待上传的数据，定义显示上传按钮
//                setHaveWaitSyncData(true)
//                // 判断当前网络是否wifi，如果是wifi则自动上传，如果是4G弹出确认窗口，让用户点击确认还是取消
//                val networkType = app.getNetworkType();
//                if (networkType == "Wifi") {
//                    setEnableSyncData(true)
//                    // 直接开始上传
//                    setShowWaitUploadData(true)
//                } else {
//                    // 弹窗提示是否开始上传
//                }
//                AppLog.i("networkType", "networktype $networkType")
//            }
//        }
//    }


    /**
     * 为mqtt消息添加重试标识
     */
    private fun addRetryTag(message:String):String {
        return message.substring(0, message.length-1)+",\"rt\":1}"
    }

    /**
     * 补充发送mqtt消息
     */
    fun handleMqttMessageRetry(messageRetryDO: MessageRetryDO):Boolean {
        AppLog.i("handleMqttMessageRetry", "start:message $messageRetryDO")
       if(messageRetryDO.mqttMessage == null || messageRetryDO.mqttType == null) {
            // 删除这条记录
            runBlocking {
                messageRetryService.delete(messageRetryDO)
            }
            AppLog.i("handleMqttMessageRetry", "delete:with empty message ${messageRetryDO.id}")
            addMediaFailedNum("mqtt")
            return false
        }
        if (messageRetryDO.mqttType == "data") {
            val pubState = mqttManager.syncPubDataMsg(addRetryTag(messageRetryDO.mqttMessage!!), messageRetryDO.dataId)
            if (!pubState) {
                // 更新重试次数
                runBlocking {
                    messageRetryService.incrementRetryNum(messageRetryDO)
                }
                AppLog.i("handleMqttMessageRetry", "incrementRetryNum:with error $pubState ${messageRetryDO.id}")
                addMediaFailedNum("mqtt")
            } else {
                runBlocking {
                    messageRetryService.delete(messageRetryDO)
                }
                addMediaSuccessNum("mqtt")
                AppLog.i("handleMqttMessageRetry", "delete:with success ${messageRetryDO.id}")
            }
            return pubState
        } else {
            AppLog.i("handleMqttMessageRetry", "delete:with errormqtttype ${messageRetryDO.mqttType} ${messageRetryDO.id}")
            runBlocking {
                messageRetryService.delete(messageRetryDO)
            }
            addMediaFailedNum("mqtt")
            return false
        }
    }

    fun addMediaSuccessNum(mediaType: String) {
        viewModelScope.launch{
            if (mediaType == "video") {
                _videoSuccessNum.postValue(_videoSuccessNum.value?.plus(1) ?: 1)
            } else if (mediaType == "photo") {
                _photoSuccessNum.postValue(_photoSuccessNum.value?.plus(1) ?: 1)
            } else if (mediaType == "mqtt") {
                _retrySuccessNum.postValue(_retrySuccessNum.value?.plus(1) ?: 1)
            }
        }
    }

    fun addMediaFailedNum(mediaType :String) {
        viewModelScope.launch {
            if (mediaType == "video") {
                _videoFailedNum.postValue(_videoFailedNum.value?.plus(1) ?: 1)
            } else if (mediaType == "photo") {
                _photoFailedNum.postValue(_photoFailedNum.value?.plus(1) ?: 1)
            } else if (mediaType == "mqtt") {
                _retryFailedNum.postValue(_retryFailedNum.value?.plus(1) ?: 1)
            }
        }
    }

    /**
     * 处理媒体文件上传，不再请求所有文件列表；提前请求传入
     */
    fun handleMediaUploadV2(messageRetryDO: MessageRetryDO,allMediaFiles:Map<ComponentIndexType,List<MediaFile>>?):Boolean {

        if (messageRetryDO.dataId.isBlank()) {
            // 媒体任务缺少网关SN，不处理文件上传；直接定义false
            addMediaFailedNum(messageRetryDO.messageType)
            return false;
        }

        // 增加处理逻辑20251017,如果媒体文件列表为空，判断是否有mop通道，如果有则去mop通道拉取文件
        if (allMediaFiles.isNullOrEmpty() && mainVm.isUnreliablePipeline()) {
            if (mainVm.isUnreliablePipeline()) {
                return mopPullFile(messageRetryDO)
            }
            return false;
        }


        // 开始处理文件数据
        // 获得消息对应的负载
        val payloadComponentIndex = messageRetryDO.payloadIndex?.let { ComponentIndexType.valueOf(it) }
            ?:  payloadRepository.ch4Payload() ?: ComponentIndexType.LEFT_OR_MAIN

        val payloadAllMediaFiles = allMediaFiles?.get(payloadComponentIndex)
        if (payloadAllMediaFiles == null) {
            runBlocking {
                messageRetryService.incrementRetryNum(messageRetryDO)
            }
            addMediaFailedNum(messageRetryDO.messageType)
            return false;
        }
        handleFileSyncStatus = true
        try {

            // 拉取文件,组合待上传文件列表
            val waitSyncFiles = mutableListOf<MediaFile>()
            // 已经上传完的媒体文件索引列表
            var finishFileIndexList = messageRetryDO.finishFileIndexList?.split(",") ?: mutableListOf()
            // 全部需要上传的媒体文件索引
            val fileIndexList = if (messageRetryDO.fileIndexList == null || messageRetryDO.fileIndexList?.length == 0) listOf() else messageRetryDO.fileIndexList?.split(',')?.map{it.toInt()}
            // 如果空，去找媒体文件名列表
            if (fileIndexList.isNullOrEmpty()) {
                val fileNameList = messageRetryDO.fileNameList
                // 如果文件名也是空，则当前记录直接清除
                if (fileNameList.isNullOrBlank()) {
                    // 直接删除当前记录
                    runBlocking {
                        messageRetryService.delete(messageRetryDO)
                    }
                    AppLog.i("handleMediaSync", "delete:empty filelist $messageRetryDO")
                    addMediaFailedNum(messageRetryDO.messageType)
                    return false
                }
                val fileNameListAr = messageRetryDO.fileNameList!!.split(",")
                payloadAllMediaFiles.forEach {
                    if (fileNameListAr.contains(it.fileName) && !finishFileIndexList.contains(it.fileIndex.toString())) {
                        // 表示需要待上传的媒体名称
                        waitSyncFiles.add(it)
                    }
                }
            } else {
                payloadAllMediaFiles.forEach {
                    if (fileIndexList.contains(it.fileIndex) && !finishFileIndexList.contains(it.fileIndex.toString())) {
                        // 表示需要待上传的媒体名称
                        waitSyncFiles.add(it)
                    }
                }
            }
            // 如果没有待上传文件，则表示已全部上传；清除当前记录  返回成功
            if (waitSyncFiles.isEmpty()) {
                val requestedFileSize = if (fileIndexList.isNullOrEmpty()) {
                    messageRetryDO.fileNameList?.split(",")?.filter { it.isNotBlank() }?.size ?: 0
                } else {
                    fileIndexList.size
                }
                val finishedFileSize = finishFileIndexList.filter { it.isNotBlank() }.size
                if (requestedFileSize > 0 && finishedFileSize >= requestedFileSize) {
                    // 直接删除当前记录
                    runBlocking {
                        messageRetryService.delete(messageRetryDO)
                    }
                    AppLog.i("handleMediaSync", "delete:$messageRetryDO")
                    addMediaSuccessNum(messageRetryDO.messageType)
                    return true
                }
                runBlocking {
                    messageRetryService.incrementRetryNum(messageRetryDO)
                }
                AppLog.i("handleMediaSync", "media file not found, keep retry $messageRetryDO")
                addMediaFailedNum(messageRetryDO.messageType)
                return false
            }
            var syncNum = 0
            // 循环上传文件
            waitSyncFiles.forEach {
                runBlocking {
                    // 分块上传
                    withContext(Dispatchers.IO) {
                        val syncResult = messageRetryService.syncMediaFile(messageRetryDO,it, appContext) { fName, fSize,
                                                                                                  cSize, progressType ->
                            setCurrentHandleProgress(
                                MessageSyncShowDTO(
                                    messageRetryDO.messageType,
                                    fName,
                                    fSize,
                                    cSize,
                                    progressType
                                )
                            )
                        }
                        if (syncResult) {
                            syncNum++
                            // 成功数据增加
                            addMediaSuccessNum(messageRetryDO.messageType)
                        } else {
                            // 错误数据增加
                            addMediaFailedNum(messageRetryDO.messageType)
                        }
                    }

                }
            }

            var syncState = false

            if (messageRetryDO.messageType == "video") {
                syncState =  syncNum == 1
            } else if (messageRetryDO.messageType == "photo") {
                syncState =  syncNum == (waitSyncFiles.size ?: 1)
            }

            runBlocking {
                if (syncState) {
                    // 更新状态为成功
                    messageRetryService.delete(messageRetryDO)
                    AppLog.i("handleMediaSync", "delete with success $syncNum ${messageRetryDO.id}")
                } else {
                    withContext(Dispatchers.IO) {
                        messageRetryService.incrementRetryNum(messageRetryDO)
                    }
                    AppLog.i("handleMediaSync", "incrementRetryNum with syncError $syncNum ${messageRetryDO.id}")
                }
            }
            return syncState
        } finally{
            handleFileSyncStatus = false
        }
    }

    /**
     * 处理mop方式的文件拉取上传
     */
    fun mopPullFile(messageRetryDO: MessageRetryDO):Boolean{
        val fileNameList = messageRetryDO.fileNameList
        // 如果文件名也是空，则当前记录直接清除
        if (fileNameList.isNullOrBlank()) {
            // 直接删除当前记录
            runBlocking {
                messageRetryService.delete(messageRetryDO)
            }
            AppLog.i("handleMediaSync", "delete:empty filelist $messageRetryDO")
            addMediaFailedNum(messageRetryDO.messageType)
            return false
        }
        val fileNameListAr = messageRetryDO.fileNameList!!.split(",")

        handleFileSyncStatus = true
        try {
            var syncNum = 0
            // 循环上传文件（正常应该就一个文件）
            runBlocking {
                // 分块上传
                withContext(Dispatchers.IO) {
                    fileNameListAr.forEach { oneFileName ->
                        val syncResult = messageRetryService.syncMediaFileWithMop(messageRetryDO,oneFileName,appContext) {
                            fName, fSize, cSize, progressType ->
                            setCurrentHandleProgress(
                                MessageSyncShowDTO(
                                    messageRetryDO.messageType,
                                    fName,
                                    fSize,
                                    cSize,
                                    progressType
                                )
                            )
                        }
                        if (syncResult) {
                            syncNum++
                            // 成功数据增加
                            addMediaSuccessNum(messageRetryDO.messageType)
                        } else {
                            // 错误数据增加
                            addMediaFailedNum(messageRetryDO.messageType)
                        }
                    }
                }
            }

            var syncState = false

            if (messageRetryDO.messageType == "video") {
                syncState =  syncNum == 1
            } else if (messageRetryDO.messageType == "photo") {
                syncState =  syncNum == (fileNameListAr.size ?: 1)
            }


            runBlocking {
                if (syncState) {
                    // 更新状态为成功
                    messageRetryService.delete(messageRetryDO)
                    AppLog.i("handleMediaSync", "delete with success $syncNum ${messageRetryDO.id}")
                } else {
                    withContext(Dispatchers.IO) {
                        messageRetryService.incrementRetryNum(messageRetryDO)
                    }
                    AppLog.i("handleMediaSync", "incrementRetryNum with syncError $syncNum ${messageRetryDO.id}")
                }
            }
            return syncState
        } catch (e: Exception) {
            return false
        } finally {
            handleFileSyncStatus = false
        }


    }

//    /**
//     * 处理媒体文件上传
//     */
//    fun handleMediaUpload(messageRetryDO: MessageRetryDO):Boolean {
//        // 开始处理文件数据
//        // 获得消息对应的负载
//        val payloadComponentIndex = messageRetryDO.payloadIndex?.let { ComponentIndexType.valueOf(it) }
//            ?:  app.baseInfoVM.ch4Payload.value?.componentIndexType ?: ComponentIndexType.LEFT_OR_MAIN
//
//        handleFileSyncStatus = true
//        try {
//            MediaManager.getInstance().setMediaFileDataSource(MediaFileListDataSource.Builder().setIndexType(payloadComponentIndex).build())
//
//            if (ConfigConstant.dataId == null) {
//                // 用户没有登录，不处理文件上传；直接定义false
//                return false;
//            }
//            var finishFileIndexList = messageRetryDO.finishFileIndexList?.split(",") ?: mutableListOf()
//
//            // 拉取文件,组合待上传文件列表
//            val waitSyncFiles = mutableListOf<MediaFile>()
//            val fileIndexList = if (messageRetryDO.fileIndexList == null || messageRetryDO.fileIndexList?.length == 0) null else messageRetryDO.fileIndexList?.split(',')?.map{it.toInt()}
//            if (fileIndexList.isNullOrEmpty()) {
//                val fileNameList = messageRetryDO.fileNameList
//                if (fileNameList.isNullOrBlank()) {
//                    // 直接删除当前记录
//                    runBlocking {
//                        messageRetryService.delete(messageRetryDO)
//                    }
//                    AppLog.i("handleMediaSync", "delete:empty filelist $messageRetryDO")
//                    return false
//                }
//                val fileNameListAr = messageRetryDO.fileNameList!!.split(",")
//                var pullState = false
//                runBlocking {
//                    val deferred = CompletableDeferred<Boolean>()
//                    // 增加逻辑，拉取所有文件。匹配filename
//                    app.baseInfoVM.ch4Payload.value?.componentIndexType?.let{ componentIndexType ->
//                        MediaManager.getInstance().setMediaFileDataSource(MediaFileListDataSource.Builder().setIndexType(componentIndexType).build())
//                    }
//                    MediaManager.getInstance()
//                        .pullMediaFileListFromCamera(
//                            PullMediaFileListParam.Builder().filter(MediaFileFilter.ALL).build()!!,
//                            object : CompletionCallback {
//                                override fun onSuccess() {
//                                    deferred.complete(true)
//                                }
//
//                                override fun onFailure(p0: IDJIError) {
//                                    deferred.complete(false)
//                                }
//                            })
//                    pullState = deferred.await()
//                }
//                if (pullState) {
//                    MediaManager.getInstance().mediaFileListData.data.forEach { oneFile ->
//                        if (fileNameListAr.contains(oneFile.fileName) && !finishFileIndexList.contains(oneFile.fileIndex.toString())) {
//                            waitSyncFiles.add(oneFile)
//                        }
//                    }
//                }
//            }
//
//            if (waitSyncFiles.isEmpty()) {
//                if (fileIndexList.isNullOrEmpty()) {
//                    // 直接删除当前记录
//                    runBlocking {
//                        messageRetryService.delete(messageRetryDO)
//                    }
//                    AppLog.i("handleMediaSync", "delete:empty filelist $messageRetryDO")
//                    return false
//                }
//
//                AppLog.i("handleMediaSync", "start:mediaData $messageRetryDO")
//                // 拉取数据
//                val pullParam = PullMediaFileListParam.Builder().mediaFileIndex(fileIndexList!!.max())
//                    .count(fileIndexList!!.size)
//                if (messageRetryDO.messageType == "video") {
//                    pullParam.filter(MediaFileFilter.VIDEO)
//                } else {
//                    pullParam.filter(MediaFileFilter.PHOTO)
//                }
//                // 通过索引拉取媒体文件
//                var pullState: Boolean? = null
//
//                runBlocking {
//                    pullState = withContext(Dispatchers.IO) {
//                        val deferred = CompletableDeferred<Boolean>()
//                        MediaManager.getInstance().setMediaFileDataSource(MediaFileListDataSource.Builder().setIndexType(payloadComponentIndex).build())
//                        MediaManager.getInstance().pullMediaFileListFromCamera(
//                            pullParam.build(),
//                            object : CompletionCallback {
//                                override fun onSuccess() {
//                                    // 拉取媒体文件成功
//                                    deferred.complete(true)
//                                }
//
//                                override fun onFailure(p0: IDJIError) {
//                                    // 拉取媒体文件失败
//                                    deferred.complete(false)
//                                }
//                            })
//                        return@withContext deferred.await()
//                    }
//                }
//
////        AppLog.i("handleMedia", "pullState ${fileIndexList} ${fileIndexList!!.min()} $pullState ${MediaManager.getInstance().mediaFileListData.data}")
//                if (pullState != true) {
//                    runBlocking {
//                        messageRetryService.delete(messageRetryDO)
//                    }
//                    AppLog.i(
//                        "handleMediaSync", "delete:pull file error pullState ${fileIndexList} " +
//                                "${fileIndexList!!.min()} $pullState ${MediaManager.getInstance().mediaFileListData.data} ${messageRetryDO.id}"
//                    )
//                    return false
//                }
//
//
//                MediaManager.getInstance().mediaFileListData.data.forEach {
//                    AppLog.i(
//                        "handleMedia",
//                        "pullMediaData ${it.fileName} ${it.fileIndex} ${it.fileType} ${it.fileSize} "
//                    )
//                    // 如果是视频则只上传_S结尾的视频，也是索引值最大的一个视频
//                    if (messageRetryDO.messageType == "video" && it.fileName.contains("_S")) {
//                        waitSyncFiles.add(it)
//                    } else if (messageRetryDO.messageType == "photo") {
//                        if (!finishFileIndexList.contains(it.fileIndex.toString())) {
//                                waitSyncFiles.add(it)
//                        }
//
//                    }
//                }
//            }
//            var syncNum = 0
//            // 循环上传文件
//            waitSyncFiles.forEach {
//                runBlocking {
//                    // 分块上传
//                    withContext(Dispatchers.IO) {
//                        val syncResult = messageRetryService.syncMediaFile(messageRetryDO,it,app) { fName, fSize, cSize, progressType ->
//                            setCurrentHandleProgress(
//                                MessageSyncShowDTO(
//                                    messageRetryDO.messageType,
//                                    fName,
//                                    fSize,
//                                    cSize,
//                                    progressType
//                                )
//                            )
//                        }
//                        if (syncResult) {
//                            syncNum++
//                            // 成功数据增加
//                            addMediaSuccessNum(messageRetryDO.messageType)
//                        } else {
//                            // 错误数据增加
//                            addMediaFailedNum(messageRetryDO.messageType)
//                        }
//                    }
//
//                }
//            }
//
//            var syncState = false
//
//            if (messageRetryDO.messageType == "video") {
//                syncState =  syncNum == 1
//            } else if (messageRetryDO.messageType == "photo") {
//                syncState =  syncNum == (waitSyncFiles.size ?: 1)
//            }
//
//            runBlocking {
//                if (syncState) {
//                    // 更新状态为成功
//                    messageRetryService.delete(messageRetryDO)
//                    AppLog.i("handleMediaSync", "delete with success $syncNum ${messageRetryDO.id}")
//                } else {
//                    withContext(Dispatchers.IO) {
//                        messageRetryService.incrementRetryNum(messageRetryDO)
//                    }
//                    AppLog.i("handleMediaSync", "incrementRetryNum with syncError $syncNum ${messageRetryDO.id}")
//                }
//            }
//            return syncState
//        } finally{
//            handleFileSyncStatus = false
//        }
//
//    }

    /**
     * 清除待同步数据
     */
    fun clearMessageRetry() {
        viewModelScope.launch(Dispatchers.IO) {
            val pendingSyncData = messageRetryService.pendingSyncDataForClear()
            messageRetryService.markPendingSyncDataClearRequested()
            mediaRepository.clearPendingSyncCache(pendingSyncData)
            messageRetryService.clearPendingSyncData()
            mediaRepository.setHaveWaitSyncData(false)
            withContext(Dispatchers.Main) {
                _videoNum.value = 0
                _photoNum.value = 0
                _retryNum.value = 0
                _videoSuccessNum.value = 0
                _photoSuccessNum.value = 0
                _retrySuccessNum.value = 0
                _videoFailedNum.value = 0
                _photoFailedNum.value = 0
                _retryFailedNum.value = 0
                _allWaitHandleNum.value = 0
                _errorHandleNum.value = 0
                _haseHandleNum.value = 0
                _uploadProgress.value = 0
                _currentHandleProgress.value = null
                _enableSyncData.value = false
                _showWaitUploadData.value = false
                _dataSyncOverview.value = DataSyncOverview()
            }
        }
    }

    fun clearLocalCache(onFinish: (Boolean) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            val success = try {
                mediaRepository.clearLocalCache()
                true
            } catch (e: Exception) {
                AppLog.e("FlyMediaVm", "clear local cache error", e)
                false
            }
            withContext(Dispatchers.Main) {
                onFinish(success)
            }
        }
    }

//    /**
//     * 处理负载传递的消息，提取媒体文件；
//     * 原始消息格式： newMediaFile,图片名称,图片索引,记录orderId
//     */
//    fun handlePayloadDataNewMediaFile(payloadMsg:String) {
//       AppLog.d("PayloadMediaFile", "receive payloadMedisMsg: $payloadMsg")
//        val fileName = payloadMsg.replace(ConstantUtil.PAYLOAD_MSG_PREFIX_NEW_MDEIA, "")
//        val fileNameAr = fileName.split(",")
//
//        val fileNameList = fileNameAr.getOrNull(0)
//
//        // 甲烷记录的记录索引值index orderId
//        val orderId = fileNameAr.getOrNull(2)
//
//        // 当前负载消息对象
//        val payloadRecord = payloadRepository.ch4PayloadRecord.value
//        // 验证是否拍照
//        val appIsTakePhoto = mediaRepository.checkIsAppTakePhoto()
////        val fileIndexList = fileNameAr.getOrNull(1)
////        if (fileIndexList != null) {
////            setShootingIndexList(mutableListOf(fileIndexList.toInt()))
////        }
////        AppLog.i("flyMediaVm", "file   $fileNameList $fileIndexList")
//        if (fileNameList?.endsWith(".jpg") == true) {
////            if (fileIndexList != null) {
////                tmpShootingData!!.fileIndexList = fileIndexList
////            }
////            tmpShootingData!!.fileNameList = fileNameList
//            // 处理文件生成逻辑
//            if (appIsTakePhoto || orderId == null) {
//                handlePhotoGenerate(fileNameList)
//            } else {
//                // 如果回传的orderId不为空，则执行数据关联；并触发文件上传
//                payloadRecord?.getVersion()?.let{
//                    app.payloadInfoVm.productChannelMsg(PayloadChannelMsgDTO(PayloadChannelMsgDTO.PAYLOAD_MSG_TYPE_MEDIA,
//                        PayloadMediaMsgContentDTO(fileNameList, orderId, it, System.currentTimeMillis(),ConfigConstant.dataId?:"")))
//                }
//            }
//
//        } else if (fileNameList?.endsWith(".mp4") == true && tmpRecordingData != null) {
////            if (fileIndexList != null) {
////                tmpShootingData!!.fileIndexList = fileIndexList
////            }
//            tmpRecordingData!!.fileNameList = fileNameList
//            // 解析数据(只有录像才进行处理)
//            if (tmpWaitUpdateMediaData != null && fileNameList != null) {
//                viewModelScope.launch(Dispatchers.IO) {
//                    if (tmpWaitUpdateMediaData?.dataId?.isNotBlank() == true) {
//                        tmpWaitUpdateMediaData?.fileNameList = fileNameList
//                        val primaryKey = messageRetryService.saveMessageRetry(tmpWaitUpdateMediaData!!)
//                        tmpWaitUpdateMediaData?.id = primaryKey
//                        AppLog.i("FlyMediaVm","waitUpdateFileNameList record $primaryKey")
////                        app.payloadInfoVm.productChannelMsg(PayloadChannelMsgDTO(PayloadChannelMsgDTO.PAYLOAD_MSG_TYPE_MEDIA_UPLOAD, tmpWaitUpdateMediaData!!, 0))
//                    }
////                    if (tmpWaitUpdateMediaData!!.id != null) {
////                        messageRetryService.updateFileNameList(tmpWaitUpdateMediaData!!.id!!, fileNameList)
////                        tmpWaitUpdateMediaData!!.fileNameList = fileNameList
////                        mainActivity.payloadInfoVm.productChannelMsg(PayloadChannelMsgDTO(PayloadChannelMsgDTO.PAYLOAD_MSG_TYPE_MEDIA_UPLOAD, tmpWaitUpdateMediaData!!, 0))
//////                    triggerMediaUpload(tmpWaitUpdateMediaData!!)
////                    }
//
//                    payloadService.handlePictureSync(tmpWaitUpdateMediaData!!.dataId, tmpWaitUpdateMediaData!!.version,
//                        tmpWaitUpdateMediaData!!.startOrderId, null, fileNameList, app.baseInfoVM.ch4Payload.value?.componentIndexType ?: ComponentIndexType.LEFT_OR_MAIN)
//                    // 文件处理完毕定义为结束拍照
//                   AppLog.d("checkAlarmTriggerPhoto", "11 flyMedia handlePayloadDataNewMediaFile ch4payload to endshootingstatus ")
//
//                    endShootingStatus()
//                    tmpWaitUpdateMediaData = null
//                }
//            }
//        }
//
//
//    }

//    /**
//     * 如果回传内容包含orderId，则执行媒体文件关联、文件上传逻辑；
//     * 先查询是否有orderId对应的数据
//     */
//    fun handleMediaCallBackWithOrderId(payloadMediaName:String,orderId:String) {
//        // 如果没有甲烷负载直接返回
//        val payloadDTO = mainActivity.mainVm.payloadWithCh4.value
//        if (payloadDTO == null || _flyDataVersion.value.isNullOrBlank()) {
//            return
//        }
//        // 查询数据库是否有对应数据
//        viewModelScope.launch(Dispatchers.IO) {
//            val localData = payloadService.getHistoryData(flyDataId.value ?: "", _flyDataVersion.value!!,orderId)
//            // 数据为空，则不向下执行
//            if (localData == null) {
//                return@launch
//            }
//            // 更新数据库
//            payloadService.handlePictureSync(localData.dataId, localData.versionKey,
//                localData.orderId.toString(), null, payloadMediaName, payloadDTO.componentIndexType!!)
//
//
//
//            val messageRetryDO = MessageRetryDO(null, flyDataId.value ?: "", _flyDataVersion.value!!,"photo",
//                orderId, localData.lat?.toString(), localData.lon?.toString(),
//                recordingStartTime = componentIndexRecordingTime.getOrDefault(payloadDTO.componentIndexType,0),
//                recordStartTime = System.currentTimeMillis(), handleState = 0, payloadIndex = payloadDTO.componentIndexType?.name)
//            messageRetryDO.fileNameList = payloadMediaName
//            messageRetryDO.fileIndexList = ""
//            val retryDOId = messageRetryService.saveMessageRetry(messageRetryDO)
//            messageRetryDO.id = retryDOId
//            // 触发上传
//            triggerMediaUpload(messageRetryDO)
//        }
//    }

//    /**
//     * 触发上传
//     */
//    fun triggerMediaUpload(messageRetryDO:MessageRetryDO) {
//        viewModelScope.launch(Dispatchers.IO){
//            // 判断用户是否登录，如果没有登录则不触发上传
//            if (ConfigConstant.dataId == null) {
//                return@launch
//            }
//            while(true) {
//                if (!handleFileSyncStatus) {
//                   AppLog.d("checkAlarmTriggerPhoto", "10 flyMedia triggerMediaUpload $messageRetryDO ")
//                    val result = handleMediaUpload(messageRetryDO)
//                    if (result) {
//                        var waitSyncData =  messageRetryService.waitSyncData(ConfigConstant.dataId)
//                        // 定义判断需要显示上传按钮
//                        if (waitSyncData.isEmpty()) {
//                            setHaveWaitSyncData(false)
//                        }
//                    }
//                    break;
//                }
//                delay(5000)
//            }
//        }
//
//    }
}
