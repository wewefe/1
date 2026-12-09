package dji.sampleV5.modulecommon.models

import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kingfisheruav.uavbase.ZkApplication
import com.kingfisheruav.uavbase.db.entity.LiveConfigDO
import com.kingfisheruav.uavbase.models.dto.StreamingStateDTO
import com.kingfisheruav.uavbase.repository.PayloadRepository
import com.kingfisheruav.uavbase.repository.StreamRepository
import com.kingfisheruav.uavbase.services.LiveConfigService
import com.kingfisheruav.uavbase.services.MqttManager
import com.kingfisheruav.uavbase.services.ZkLiveStreamCoordinator
import com.kingfisheruav.uavbase.utils.ConfigConstant
import com.kingfisheruav.uavbase.utils.ConstantUtil
import com.kingfisheruav.uavbase.utils.RequestFactory
import dagger.hilt.android.lifecycle.HiltViewModel
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.v5.common.callback.CommonCallbacks
import dji.v5.common.error.IDJIError
import dji.v5.manager.datacenter.livestream.LiveStreamManager
import dji.v5.manager.datacenter.livestream.LiveStreamSettings
import dji.v5.manager.datacenter.livestream.LiveStreamStatus
import dji.v5.manager.datacenter.livestream.LiveStreamType
import dji.v5.manager.datacenter.livestream.LiveVideoBitrateMode
import dji.v5.manager.datacenter.livestream.StreamQuality
import dji.v5.manager.datacenter.livestream.settings.AgoraSettings
import dji.v5.manager.datacenter.livestream.settings.GB28181Settings
import dji.v5.manager.datacenter.livestream.settings.RtmpSettings
import dji.v5.manager.datacenter.livestream.settings.RtspSettings
import dji.v5.utils.common.ContextUtil
import dji.v5.utils.common.DjiSharedPreferencesManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ClassName : LiveStreamVM
 * Description : 直播VM
 * Author : daniel.chen
 * CreateDate : 2022/3/23 11:04 上午
 * Copyright : ©2022 DJI All Rights Reserved.
 */
@HiltViewModel
class LiveStreamVM  @Inject constructor(
    private val mqttManager: MqttManager,
    private val liveConfigService: LiveConfigService,
    private val payloadRepository: PayloadRepository,
    private val streamRepository: StreamRepository,
    private val zkLiveStreamCoordinator: ZkLiveStreamCoordinator
) : ViewModel() {
//    private val liveStreamStatusListener: LiveStreamStatusListener
    lateinit var  zkApplication:ZkApplication
    private val RTMP_KEY = "livestream-rtmp"
    private val RTSP_KEY = "livestream-rtsp"
    private val GB28181_KEY = "livestream-gb28181"
    private val AGORA_KEY = "livestream-agora"
    val curLiveStreanmStatus = MutableLiveData<LiveStreamStatus>()
    val curLiveStreamError = MutableLiveData<IDJIError>()

    // 当前直播源位置
    val currentCameraIndex = MutableLiveData<ComponentIndexType>()

    // 是否正在直播
    val isLiving = MutableLiveData<Boolean>(false)
    // 防止页面在等待直播地址期间重复发起开始/停止请求
    val isLiveOperationPending = MutableLiveData<Boolean>(false)

    // 直播类型
    val liveType = MutableLiveData<String>("RTMP")
    // 直播地址(直播类型)
    val liveAddr = MutableLiveData<String>("")
    val liveStreamQuality: StateFlow<StreamQuality> = zkLiveStreamCoordinator.liveStreamQuality

    private fun currentLiveDataId(): String? {
        return mqttManager.currentGatewaySn()
    }

    fun setLiveType(liveType: String) {
        this.liveType.value = liveType
    }
    fun setLiveAddr(liveAddr: String) {
        this.liveAddr.value = liveAddr
    }

//    val streamManager: ILiveStreamManager = LiveStreamManager.getInstance()

    // 定义一个属性，用于判断直播开始消息是否发送出去了；如果没有，则不发送停止直播的消息
    var isWaitingSendStartRecordSort:Int? = null


    fun setIsLiving(data:Boolean) {
        viewModelScope.launch {
            isLiving.value = data
            if ( data) {
                syncStreamingStart()
            }
        }
    }
    init {
        viewModelScope.launch(Dispatchers.IO) {
            streamRepository.isLiving.collect {
                setIsLiving(it)
            }
        }
    }

    init {
//        liveStreamStatusListener = object : LiveStreamStatusListener {
//            override fun onLiveStreamStatusUpdate(status: LiveStreamStatus?) {
//                status?.let {
//                    curLiveStreanmStatus.postValue(it)
//                }
//            }
//
//            override fun onError(error: IDJIError?) {
//                error?.let {
//                    curLiveStreamError.postValue(it)
//                }
//            }
//        }
//        addListener()
    }

    override fun onCleared() {
        super.onCleared()
//        removeListener()
    }

    fun syncStreamingStop() {
        val payloadRecord = payloadRepository.ch4PayloadRecord.value
        val dataId = currentLiveDataId()
        mqttManager.syncStreamingState(
            StreamingStateDTO(
                false,
                dataId,
                payloadRecord?.getVersion(),
                payloadRecord?.getOrderId(),
                payloadRecord?.getLat(),
                payloadRecord?.getLon(),
                System.currentTimeMillis(),
            ),
            ConstantUtil.MQTT_METHOD_SYNC_STREAMING_STATE,System.currentTimeMillis().toString())
        isWaitingSendStartRecordSort = (isWaitingSendStartRecordSort ?: 0) + 1
    }

    fun syncStreamingStart() {
        val payloadRecord = payloadRepository.ch4PayloadRecord.value

        if (isWaitingSendStartRecordSort == null) {
            isWaitingSendStartRecordSort = 1
        } else {
            isWaitingSendStartRecordSort = isWaitingSendStartRecordSort!! + 1
        }
        viewModelScope.launch(Dispatchers.IO) {
            val currentSort = isWaitingSendStartRecordSort!!+0
            // 延迟十秒再发送开始录制视频
            delay(5000)
            if (currentSort != isWaitingSendStartRecordSort) {
                return@launch
            }
            mqttManager.syncStreamingState(
                StreamingStateDTO(
                    true,
                    currentLiveDataId(),
                    payloadRecord?.getVersion(),
                    payloadRecord?.getOrderId(),
                    payloadRecord?.getLat(),
                    payloadRecord?.getLon(),
                    System.currentTimeMillis(),
                ),
                ConstantUtil.MQTT_METHOD_SYNC_STREAMING_STATE,System.currentTimeMillis().toString())
        }
    }

    fun startCameraStream(callback: CommonCallbacks.CompletionCallback){
        LiveStreamManager.getInstance().startStream(callback)
    }

    fun stopCameraStream(callback: CommonCallbacks.CompletionCallback){
        LiveStreamManager.getInstance().stopStream(callback)
    }

    fun setCameraIndex(cameraIndex: ComponentIndexType) {
//        if (streamManager.isStreaming) {
//            stopStream(object :
//                CommonCallbacks.CompletionCallback {
//                override fun onSuccess() {
//                }
//
//                override fun onFailure(error: IDJIError) {
//                }
//            })
//            streamManager.cameraIndex = cameraIndex
//            startStream(object :
//                CommonCallbacks.CompletionCallback {
//                override fun onSuccess() {
//                }
//
//                override fun onFailure(error: IDJIError) {
//                }
//            })
//        } else {
        val cameraChanged = currentCameraIndex.value != cameraIndex
        LiveStreamManager.getInstance().cameraIndex = cameraIndex

        currentCameraIndex.value = cameraIndex

        // 如果直播中，则切换镜头
        if (isLiving.value == true && cameraChanged) {
            viewModelScope.launch{
                startPushStream(cameraIndex)
//                changeLivingCameraIndex(cameraIndex)
            }
        }
//        }
    }

//    fun getCameraIndex():ComponentIndexType {
//        return streamManager.cameraIndex
//    }
//
//    fun isStreaming():Boolean{
//        return streamManager.isStreaming;
//    }

    fun setLiveStreamConfig(liveStreamSettings: LiveStreamSettings) {
        LiveStreamManager.getInstance().liveStreamSettings = liveStreamSettings;


    }

    fun getLiveStreamConfig(): LiveStreamSettings? {
        return LiveStreamManager.getInstance().liveStreamSettings
    }

//    fun setVideoChannel(videoChannel:VideoChannelType){
//        streamManager.videoChannelType = videoChannel
//    }
//
//    fun getVideoChannel():VideoChannelType{
//        return streamManager.videoChannelType
//    }

    fun setLiveStreamQuality(liveStreamQuality:StreamQuality){
        zkLiveStreamCoordinator.setLocalLiveStreamQuality(liveStreamQuality)
    }

//    fun getLiveStreamQuality():StreamQuality{
//        return streamManager.liveStreamQuality
//    }

    fun setLiveVideoBitRateMode(bitRateMode: LiveVideoBitrateMode){
        LiveStreamManager.getInstance().liveVideoBitrateMode = bitRateMode
    }

//    fun getLiveVideoBitRateMode():LiveVideoBitrateMode{
//        return streamManager.liveVideoBitrateMode
//    }
//
//    fun setLiveVideoBitRate(bitrate: Int) {
//        streamManager.liveVideoBitrate = bitrate
//    }
//
//    fun getLiveVideoBitRate():Int{
//        return streamManager.liveVideoBitrate
//    }
//
//    fun setLiveAudioEnabled(enabled: Boolean) {
//        streamManager.isLiveAudioEnabled = enabled
//    }
//
//    fun getLiveAudioEnabled(): Boolean {
//        return streamManager.isLiveAudioEnabled
//    }
//
//    fun getLiveStreamTypes(): Array<LiveStreamType> {
//        return listOf(
//            LiveStreamType.RTMP,
//            LiveStreamType.RTSP,
//            LiveStreamType.GB28181,
//            LiveStreamType.AGORA
//        ).toTypedArray()
//    }
//
//    fun getLiveStreamBitRateModes(): Array<LiveVideoBitrateMode> {
//        return listOf(LiveVideoBitrateMode.AUTO, LiveVideoBitrateMode.MANUAL).toTypedArray()
//    }
//
//    fun getLiveStreamQualities(): Array<StreamQuality> {
//        return listOf(
//            StreamQuality.FULL_HD,
//            StreamQuality.HD,
//            StreamQuality.SD
//        ).toTypedArray()
//    }
//
//    fun getLiveStreamQualitiesList(): List<StreamQuality> {
//        return listOf(
//                StreamQuality.FULL_HD,
//                StreamQuality.HD,
//                StreamQuality.SD
//        )
//    }

//    fun getLiveStreamChannelTypes(): Array<VideoChannelType> {
//        return listOf(
//            VideoChannelType.PRIMARY_STREAM_CHANNEL,
//            VideoChannelType.SECONDARY_STREAM_CHANNEL
//        ).toTypedArray()
//    }

    fun setRTMPConfigWithDB(rtmpUrl: String) {
        try {
            val liveStreamConfig = LiveStreamSettings.Builder()
                .setLiveStreamType(LiveStreamType.RTMP)
                .setRtmpSettings(
                    RtmpSettings.Builder()
                        .setUrl(rtmpUrl)
                        .build()
                )
                .build()
            DjiSharedPreferencesManager.putString(ContextUtil.getContext(), RTMP_KEY, rtmpUrl)

            ConfigConstant.liveUrl = rtmpUrl
            setLiveStreamConfig(liveStreamConfig)
        } catch (ignore:Exception){
        }

        // 保存到数据库
        viewModelScope.launch {
            val dataId = currentLiveDataId()
            if (RequestFactory.userLoginDO?.dataId?.isNotBlank() == true && !dataId.isNullOrBlank()) {
                var liveConfigDO = LiveConfigDO(null, dataId, "RTMP", rtmpUrl,
                    null, null, null, null, null, null,
                    null, null, null, null, null, null, null);
                liveConfigService.saveConfig(liveConfigDO);
            }
        }
    }

    fun setRTMPConfig(rtmpUrl: String) {
        val liveStreamConfig = LiveStreamSettings.Builder()
            .setLiveStreamType(LiveStreamType.RTMP)
            .setRtmpSettings(
                RtmpSettings.Builder()
                    .setUrl(rtmpUrl)
                    .build()
            )
            .build()
        DjiSharedPreferencesManager.putString(ContextUtil.getContext(), RTMP_KEY, rtmpUrl)
        setLiveStreamConfig(liveStreamConfig)
    }

//    fun getRtmpUrl(): String {
//        return DjiSharedPreferencesManager.getString(ContextUtil.getContext(), RTMP_KEY, "")
//    }

    fun setRTSPConfigWithDB(userName: String, password: String, port: Int) {
        val rtspConfig = RtspSettings.Builder()
            .setUserName(userName)
            .setPassWord(password)
            .setPort(port)
            .build()
        val liveStreamConfig = LiveStreamSettings.Builder()
            .setLiveStreamType(LiveStreamType.RTSP)
            .setRtspSettings(rtspConfig)
            .build()
        val rtspSettings = userName + "^_^" + password + "^_^" + port.toString()
        DjiSharedPreferencesManager.putString(ContextUtil.getContext(), RTSP_KEY, rtspSettings)
        setLiveStreamConfig(liveStreamConfig)
        // 保存到数据库
        viewModelScope.launch {
            val dataId = currentLiveDataId()
            if (RequestFactory.userLoginDO?.dataId?.isNotBlank() == true && !dataId.isNullOrBlank()) {
                var liveConfigDO = LiveConfigDO(null, dataId, "RTSP", null,
                    null, null, null, null, null, null,
                    null, userName, password, port, null, null, null);
                liveConfigService.saveConfig(liveConfigDO);
            }
        }
    }

    fun setRTSPConfig(userName: String, password: String, port: Int) {
        val rtspConfig = RtspSettings.Builder()
            .setUserName(userName)
            .setPassWord(password)
            .setPort(port)
            .build()
        val liveStreamConfig = LiveStreamSettings.Builder()
            .setLiveStreamType(LiveStreamType.RTSP)
            .setRtspSettings(rtspConfig)
            .build()
        val rtspSettings = userName + "^_^" + password + "^_^" + port.toString()
        DjiSharedPreferencesManager.putString(ContextUtil.getContext(), RTSP_KEY, rtspSettings)
        setLiveStreamConfig(liveStreamConfig)

    }

//    fun getRtspSettings():String{
//        return DjiSharedPreferencesManager.getString(ContextUtil.getContext(), RTSP_KEY, "")
//    }

    fun setGB28181WithDB(
        serverIP: String,
        serverPort: Int,
        serverID: String,
        agentID: String,
        channel: String,
        localPort: Int,
        password: String
    ) {
        val gb28181Config = GB28181Settings.Builder()
            .setServerIP(serverIP)
            .setServerPort(serverPort)
            .setServerID(serverID)
            .setAgentID(agentID)
            .setChannel(channel)
            .setLocalPort(localPort)
            .setPassword(password)
            .build()
        val liveStreamConfig = LiveStreamSettings.Builder()
            .setLiveStreamType(LiveStreamType.GB28181)
            .setGB28181Settings(gb28181Config)
            .build()
        val gb28181Settings =
            serverIP + "^_^" + serverPort.toString() + "^_^" + serverID + "^_^" + agentID + "^_^" + channel + "^_^" + localPort.toString() + "^_^" + password
        DjiSharedPreferencesManager.putString(
            ContextUtil.getContext(),
            GB28181_KEY,
            gb28181Settings
        )
        setLiveStreamConfig(liveStreamConfig)
        // 保存到数据库
        viewModelScope.launch {
            val dataId = currentLiveDataId()
            if (RequestFactory.userLoginDO?.dataId?.isNotBlank() == true && !dataId.isNullOrBlank()) {
                var liveConfigDO = LiveConfigDO(null, dataId, "GB28181", null,
                    serverIP, serverPort, serverID, agentID, channel, localPort,
                    null, null, null, null, null, null, null);
                liveConfigService.saveConfig(liveConfigDO);
            }
        }
    }

    fun setGB28181(
        serverIP: String,
        serverPort: Int,
        serverID: String,
        agentID: String,
        channel: String,
        localPort: Int,
        password: String
    ) {
        val gb28181Config = GB28181Settings.Builder()
            .setServerIP(serverIP)
            .setServerPort(serverPort)
            .setServerID(serverID)
            .setAgentID(agentID)
            .setChannel(channel)
            .setLocalPort(localPort)
            .setPassword(password)
            .build()
        val liveStreamConfig = LiveStreamSettings.Builder()
            .setLiveStreamType(LiveStreamType.GB28181)
            .setGB28181Settings(gb28181Config)
            .build()
        val gb28181Settings =
            serverIP + "^_^" + serverPort.toString() + "^_^" + serverID + "^_^" + agentID + "^_^" + channel + "^_^" + localPort.toString() + "^_^" + password
        DjiSharedPreferencesManager.putString(
            ContextUtil.getContext(),
            GB28181_KEY,
            gb28181Settings
        )
        setLiveStreamConfig(liveStreamConfig)
    }

//    fun getGb28181Settings():String{
//        return DjiSharedPreferencesManager.getString(ContextUtil.getContext(), GB28181_KEY, "")
//    }

    fun setAgoraConfigWithDB(channelId: String, token: String, uid: String) {
        val agoraConfig = AgoraSettings.Builder()
            .setChannelId(channelId)
            .setToken(token)
            .setUid(uid)
            .setEnableSafety(false)
            .build()
        val liveStreamConfig = LiveStreamSettings.Builder()
            .setLiveStreamType(LiveStreamType.AGORA)
            .setAgoraSettings(agoraConfig)
            .build()
        val agoraSettings = channelId+"^_^"+token+"^_^"+uid
        DjiSharedPreferencesManager.putString(
            ContextUtil.getContext(),
            AGORA_KEY,
            agoraSettings
        )
        setLiveStreamConfig(liveStreamConfig)
        // 保存到数据库
        viewModelScope.launch {
            val dataId = currentLiveDataId()
            if (RequestFactory.userLoginDO?.dataId?.isNotBlank() == true && !dataId.isNullOrBlank()) {
                var liveConfigDO = LiveConfigDO(null, dataId, "AGORA", null,
                    null, null, null, null, null, null,
                    null, null, null, null, channelId, token, uid);
                liveConfigService.saveConfig(liveConfigDO);
            }
        }
    }

    fun setAgoraConfig(channelId: String, token: String, uid: String) {
        val agoraConfig = AgoraSettings.Builder()
            .setChannelId(channelId)
            .setToken(token)
            .setUid(uid)
            .setEnableSafety(false)
            .build()
        val liveStreamConfig = LiveStreamSettings.Builder()
            .setLiveStreamType(LiveStreamType.AGORA)
            .setAgoraSettings(agoraConfig)
            .build()
        val agoraSettings = channelId+"^_^"+token+"^_^"+uid
        DjiSharedPreferencesManager.putString(
            ContextUtil.getContext(),
            AGORA_KEY,
            agoraSettings
        )
        setLiveStreamConfig(liveStreamConfig)

    }

//    fun getAgoraSettings():String{
//        return DjiSharedPreferencesManager.getString(ContextUtil.getContext(), AGORA_KEY, "")
//    }

//    fun addListener() {
//        streamManager.addLiveStreamStatusListener(liveStreamStatusListener)
//    }
//
//    fun removeListener() {
//        streamManager.removeLiveStreamStatusListener(liveStreamStatusListener)
//    }


//    fun refreshLiveStreamStatus() {
//        curLiveStreanmStatus.postValue(curLiveStreanmStatus.value)
//    }
//
//    fun refreshLiveStreamError() {
//        curLiveStreamError.postValue(curLiveStreamError.value)
//    }

//    fun getChannelStatus(channel: VideoChannelType): VideoChannelState {
//        return VideoStreamManager.getInstance().getAvailableVideoChannel(channel)
//            ?.let { it.videoChannelStatus } ?: let { VideoChannelState.CLOSE }
//    }

    suspend fun getAndSetConfig() {
        val dataId = currentLiveDataId()
        if (dataId == null) {
            return
        }
        val result = liveConfigService.getConfig(dataId)
        if (!result.isSuccess) {
            // 定义默认rtmp
            setRTMPConfigWithDB(ConfigConstant.liveUrl);
            return
        }
        val configData = result.data!!
        if (configData.liveType == "RTMP") {
            if (!configData.rtmpAddr.isNullOrBlank()) {
                setRTMPConfig(configData.rtmpAddr)
            } else {
                setRTMPConfig(ConfigConstant.liveUrl)
            }
        }
        if (configData.liveType == "GB28181") {
            setGB28181(configData.gbServerIp!!, configData.gbServerPort!!, configData.gbServerId!!,
                configData.gbAgentId!!, configData.gbChannel!!, configData.gbLocalPort!!, configData.gbPassword!!)
        }
        if (configData.liveType == "RTSP") {
            setRTSPConfig(configData.rtspUsername!!, configData.rtspPassword!!, configData.rtspPort!!)
        }
        if (configData.liveType == "AGORA") {
            setAgoraConfig(configData.agoraChannelID!!, configData.agoraToken!!, configData.agoraUid!!)
        }
    }

    /**
     * 开始推流
     */
    suspend fun startPushStream(componentIndexType: ComponentIndexType):Boolean {
        if (isLiveOperationPending.value == true) return false
        isLiveOperationPending.postValue(true)
        return try {
            val started = zkLiveStreamCoordinator.requestStartAndAwait(componentIndexType.name)
            if (started) {
                zkLiveStreamCoordinator.currentLiveUrl().takeIf { it.isNotBlank() }?.let { url ->
                    liveType.postValue(zkLiveStreamCoordinator.currentLiveType())
                    liveAddr.postValue(url)
                }
            }
            started
        } finally {
            isLiveOperationPending.postValue(false)
        }
    }
//        // 判断是否artc地址，如果是，使用阿里云推流； 如果不是使用dji rtmp推流
//        val liveAddr = ConfigConstant.liveUrl
//        if (liveAddr.startsWith("rtmp://")) {
////            return suspendCancellableCoroutine { cont ->
////                startCameraStream(object: CommonCallbacks.CompletionCallback{
////                    override fun onSuccess() {
////                        cont.resume(true)
////                    }
////
////                    override fun onFailure(p0: IDJIError) {
////                        cont.resume(false)
////                    }
////                })
////            }
//            liveRepository.startPushStream(componentIndexType, liveAddr)
//            return true
//        } else if (liveAddr.startsWith("artc://")) {
//            // 监听视频流
//            liveRepository.startPushStream(componentIndexType, liveAddr)
////            liveRepository.startPushStream(ContextUtil.getContext(),componentIndexType, liveAddr)
//            return true
//        } else {
//            return false
//        }
//    }
    suspend fun stopPushStream(componentIndexType: ComponentIndexType):Boolean {
        if (isLiveOperationPending.value == true) return false
        isLiveOperationPending.postValue(true)
        try {
            return zkLiveStreamCoordinator.requestStopAndAwait()
        } finally {
            isLiveOperationPending.postValue(false)
        }
//        liveStreamRepository.stopPushStream(componentIndexType)
        // 监听视频流
//        liveRepository.stopPushStream(componentIndexType)

//        stopCameraStream(object: CommonCallbacks.CompletionCallback{
//            override fun onSuccess() {
//            }
//
//            override fun onFailure(p0: IDJIError) {
//            }
//        })

    }

//    /**
//     * 变更直播镜头（此处只处理artc直播逻辑）
//     */
//    suspend fun changeLivingCameraIndex(componentIndexType: ComponentIndexType) {
//        val liveAddr = ConfigConstant.liveUrl
//        if (!liveAddr.startsWith("artc://")) {
//            return
//        }
//        // 获得当前负载
//        liveRepository.currentLiveIndex()?.let{
//            stopPushStream(it)
//        }
//        startPushStream(componentIndexType)
//    }

}
