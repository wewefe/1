package com.kingfisheruav.uavbase.models

import android.content.Context
import android.os.Looper
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kingfisheruav.uavbase.MainActivity
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.components.drawAlarmTile
import com.kingfisheruav.uavbase.components.drawHistoryToMap
import com.kingfisheruav.uavbase.db.entity.LocalMetharenDO
import com.kingfisheruav.uavbase.db.entity.LocalMetharenHistoryDO
import com.kingfisheruav.uavbase.db.entity.ProjectUpdateDO
import com.kingfisheruav.uavbase.db.entity.UserLoginDO
import com.kingfisheruav.uavbase.models.dto.Ch4PayloadJsonDTO
import com.kingfisheruav.uavbase.models.dto.GeoLngLatDTO
import com.kingfisheruav.uavbase.models.dto.HeatMapColorConfigPairDTO
import com.kingfisheruav.uavbase.models.dto.MapTileDTO
import com.kingfisheruav.uavbase.models.dto.PayloadDTO
import com.kingfisheruav.uavbase.models.dto.UavInfoDTO
import com.kingfisheruav.uavbase.models.enums.MapTypeEnum
import com.kingfisheruav.uavbase.models.response.ApiCommonResponse
import com.kingfisheruav.uavbase.modules.GsonSingleton
import com.kingfisheruav.uavbase.repository.FlightRepository
import com.kingfisheruav.uavbase.repository.DeviceInfoRepository
import com.kingfisheruav.uavbase.repository.MediaRepository
import com.kingfisheruav.uavbase.repository.DeviceInfoRepository.RemoteControllerBasicInfo
import com.kingfisheruav.uavbase.repository.PayloadRepository
import com.kingfisheruav.uavbase.repository.PipelineRepository
import com.kingfisheruav.uavbase.services.AppService
import com.kingfisheruav.uavbase.services.AuthService
import com.kingfisheruav.uavbase.services.DeviceBindingCoordinator
import com.kingfisheruav.uavbase.services.DeviceAccessTokenCoordinator
import com.kingfisheruav.uavbase.services.PendingDeviceBindRequest
import com.kingfisheruav.uavbase.services.MsdkRepository
import com.kingfisheruav.uavbase.services.MqttManager
import com.kingfisheruav.uavbase.services.ZkTelemetryScheduler
import com.kingfisheruav.uavbase.services.PayloadService
import com.kingfisheruav.uavbase.services.ProjectService
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.ConfigConstant
import com.kingfisheruav.uavbase.utils.ConstantUtil
import com.kingfisheruav.uavbase.utils.GeoUtils
import com.kingfisheruav.uavbase.utils.MapUtils
import com.kingfisheruav.uavbase.utils.RequestFactory
import com.kingfisheruav.uavbase.utils.RetrofitClient
import com.tencent.bugly.crashreport.CrashReport
import dagger.hilt.android.lifecycle.HiltViewModel
import dji.sdk.keyvalue.key.FlightControllerKey
import dji.sdk.keyvalue.key.GimbalKey
import dji.sdk.keyvalue.key.KeyTools
import dji.sdk.keyvalue.key.PayloadKey
import dji.sdk.keyvalue.key.RemoteControllerKey
import dji.sdk.keyvalue.value.camera.CameraType
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.sdk.keyvalue.value.common.EmptyMsg
import dji.sdk.keyvalue.value.common.MultiControlChannel
import dji.sdk.keyvalue.value.gimbal.GimbalMode
import dji.sdk.keyvalue.value.gimbal.GimbalResetType
import dji.sdk.keyvalue.value.mop.PipelineState
import dji.sdk.keyvalue.value.mop.TransmissionControlType
import dji.sdk.keyvalue.value.product.ProductType
import dji.sdk.keyvalue.value.remotecontroller.RemoteControllerType
import dji.v5.common.callback.CommonCallbacks
import dji.v5.common.callback.CommonCallbacks.CompletionCallback
import dji.v5.common.callback.CommonCallbacks.CompletionCallbackWithParam
import dji.v5.common.error.IDJIError
import dji.v5.manager.KeyManager
import dji.v5.manager.datacenter.media.MediaManager
import dji.v5.manager.mop.DataResult
import dji.v5.manager.mop.Pipeline
import dji.v5.ux.map.MapWidget.MapCenterLock
import dji.v5.ux.util.SharedPreferencesManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import javax.inject.Inject

@HiltViewModel
class MainVm @Inject constructor(
    private val authService: AuthService,
    private val deviceBindingCoordinator: DeviceBindingCoordinator,
    private val deviceAccessTokenCoordinator: DeviceAccessTokenCoordinator,
    private val mqttManager: MqttManager,
    private val zkTelemetryScheduler: ZkTelemetryScheduler,
    private val appService: AppService,
    private val projectService: ProjectService,
    private val payloadService: PayloadService,
    private val pipelineRepository: PipelineRepository,
    private val flightRepository: FlightRepository,
    private val payloadRepository: PayloadRepository,
    private val msdkRepository: MsdkRepository,
    private val deviceInfoRepository: DeviceInfoRepository,
    private val mediaRepository: MediaRepository,
) : ViewModel() {

    lateinit var mainActivity: MainActivity;
//    private val _registerStatus = MutableLiveData<Boolean>(false)


    private val _produceStatus = MutableLiveData<Boolean>(false)
    private val _showFPV = MutableLiveData<Boolean>(false)

    // 飞行数据对象
    lateinit var flyMediaVm: FlyMediaVm

    lateinit var baseInfoVM: BaseInfoVM

    lateinit var payloadInfoVm: PayloadInfoVm

    // 通道连接
    val payloadPipeline = MutableLiveData<Pipeline>();

    // 登录状态
    val loginState = MutableLiveData<Boolean>(false);
    val mqttConnectState: StateFlow<Boolean> = mqttManager.mqttConnectState
    val aircraftSn: StateFlow<String> = flightRepository.aircraftSn
    val mediaSyncInProgress: StateFlow<Boolean> = mediaRepository.mediaSyncInProgress
    val mediaSyncPaused: StateFlow<Boolean> = mediaRepository.mediaSyncPaused

    fun pauseMediaSync(durationMillis: Long) {
        mediaRepository.pauseMediaSync(durationMillis)
    }

    suspend fun pauseMediaSyncForUpgrade() {
        mediaRepository.pauseMediaSyncForUpgrade()
    }

    fun resumeMediaSyncAfterUpgrade() {
        mediaRepository.resumeMediaSyncAfterUpgrade()
    }

    fun resumeMediaSync(): Boolean {
        return mediaRepository.resumeMediaSync()
    }

    // 当前语言环境
    val systemLanguage = MutableLiveData<Locale?>();
    fun updateSystemLanguage(locale:Locale?) {
        viewModelScope.launch {
            systemLanguage.value = locale
//            ConfigConstant.systemLanguage = locale
        }
    }

    // 未登录强制进飞行界面
    val forceInFly = MutableLiveData<Boolean>(false);

    // 设备是否有更新
    val appNeedUpdate = MutableLiveData<Boolean>(false)

    // 更新的包地址
    val appUpdateUrl = MutableLiveData<String?>(null)

    // 是否强制更新
    val appForceUpdate = MutableLiveData<Boolean>(false)

    // 新版本号
    val appUpdateVersion = MutableLiveData<String?>(null)

    // appversion 更新日志
    val appUpdateVersionReleaseNote = MutableLiveData<String?>(null)

    // 设备唯一id
    val deviceId = MutableLiveData<String>("");

    val remoteControllerBasicInfo = MutableLiveData<RemoteControllerBasicInfo>();
    // 遥控器对频频道标识
    val remoteChannelTag = MutableLiveData<MultiControlChannel>();

    // These fields must be initialized before the init block starts collecting StateFlow.
    // StateFlow emits its current value immediately on collection.
    private var pendingDeviceBindRequest: PendingDeviceBindRequest? = null
    val deviceBindConfirmRequest = MutableLiveData<PendingDeviceBindRequest?>(null)
    val deviceBindMessage = MutableLiveData<String?>(null)

    init {
        viewModelScope.launch {
            msdkRepository.rcSn.collect {
                syncRemoteControllerBasicInfo()
            }
        }
        viewModelScope.launch {
            msdkRepository.rcType.collect {
                syncRemoteControllerBasicInfo()
            }
        }
        viewModelScope.launch {
            flightRepository.remoteChannelTag.collect {
                remoteChannelTag.setValueSafely(it)
            }
        }
        viewModelScope.launch {
            flightRepository.aircraftSn.collect {
                scheduleAircraftTopoRefresh("aircraft_sn_changed")
            }
        }
        viewModelScope.launch {
            flightRepository.productType.collect {
                scheduleAircraftTopoRefresh("aircraft_type_changed")
            }
        }
        viewModelScope.launch {
            payloadRepository.payloadMap.collect {
                handlePayloadTopoChanged()
            }
        }
        viewModelScope.launch {
            deviceBindingCoordinator.confirmRequest.collect { deviceBindConfirmRequest.postValue(it) }
        }
        viewModelScope.launch {
            deviceBindingCoordinator.message.collect { deviceBindMessage.postValue(it) }
        }
        viewModelScope.launch {
            deviceBindingCoordinator.bindingUserChanged.collect { user ->
                withContext(Dispatchers.Main) {
                    loginState.value = user != null
                    setUserInfo(user, isNewLogin = false, keepMqttConnection = user == null)
                    user?.let { scheduleDelayedDeviceTopoSync(it.rcSn ?: it.dataId.orEmpty(), "binding_coordinator") }
                }
            }
        }
    }

    private data class AircraftTopoSnapshot(
        val topoSn: String,
        val rawSn: String,
        val type: Int,
        val payloadSns: List<String>
    )

    private var initialDeviceTopoSyncPending = false
    private var lastSentDeviceTopoSignature: String? = null
    private var lastSentPayloadTopoSignature: String? = null
    private var pendingPayloadTopoSignature: String? = null
    @Volatile
    private var cachedTopoAircraftSn: String? = null
    @Volatile
    private var cachedTopoPayloadSns: List<String> = emptyList()
    @Volatile
    private var cachedAircraftTopoSnapshot: AircraftTopoSnapshot? = null

    // 是否下载中
    val appIsDownloading = MutableLiveData<Boolean>(false);

    // 下载进度条标识（0-1）
    val downloadProgress = MutableLiveData<Float>(0f);

    // 负载是否有更新
    val payloadNeedUpdate = MutableLiveData<Boolean>(false)

    // 负载更新的包地址
    val payloadUpdateUrl = MutableLiveData<String?>(null)

    // 负载是否强制更新
    val payloadForceUpdate = MutableLiveData<Boolean>(false)

    // 新版本号
    val payloadUpdateVersion = MutableLiveData<String?>(null)

    // payloadVersion 更新日志
    val payloadUpdateVersionReleaseNote = MutableLiveData<String?>(null)

    // 是否下载中
    val payloadIsDownloading = MutableLiveData<Boolean>(false);

    // 下载进度条标识（0-1）
    val payloadDownloadProgress = MutableLiveData<Float>(0f);

    // 版本文件是否已下载（查询本地数据库获取）
    val payloadVersionDownloaded = MutableLiveData<Boolean>(false);

    // 版本文件同步负载状态: null没有同步， init：初始化开始上传，uploading:上传中， uploadFailure:上传失败，
    // uploaded:上传完成 upgradeFailure:升级失败， upgraded:升级完成
    val payloadSyncStatus = MutableLiveData<String?>(null)

    // 负载升级进度说明
    val payloadSyncProgress = MutableLiveData<Float>(0f);

    // 是否显示负载相机的聚焦框的调整按钮
    val enableCameraFocusAdjust = MutableLiveData<Boolean>(false)

    // 延迟加载的触发条件，item 单位毫秒
    var lazyLoadTimeKeys = mutableStateListOf<Int>()

    fun addLazyLoadTimeKey(timeKey:Int) {
        if (!lazyLoadTimeKeys.contains(timeKey)) {
            viewModelScope.launch {
                lazyLoadTimeKeys.add(timeKey)
            }
        }
    }



    val heatMapColorConfig = mutableStateListOf(
        HeatMapColorConfigPairDTO(0, "ffa0d6a4", "0"),
        HeatMapColorConfigPairDTO(1250, "fff7f536", "1250"),
        HeatMapColorConfigPairDTO(10000, "ffff7f0e", "10000"),
        HeatMapColorConfigPairDTO(25000, "ffd62728", "25000")
    )

    val heatMapChangeState = MutableLiveData(false)


    fun saveHeatMapColorConfig(colorConfig:MutableList<HeatMapColorConfigPairDTO>) {
        viewModelScope.launch {
            heatMapColorConfig.clear()
            heatMapColorConfig.addAll(colorConfig)
            // 保存到本地存储中
            try {
                SharedPreferencesManager.setStringData(ConstantUtil.HEATMAP_COLOR_CONFIG, GsonSingleton.gson.toJson(heatMapColorConfig))
            } catch (e:Exception) {
                CrashReport.postCatchedException(e)
            }
            MapUtils.heatmapColorConfig = heatMapColorConfig.toList()

            heatMapChangeState.value = !heatMapChangeState.value!!
        }
    }

    // 地图显示信息配置map
    val mapConfMap = mutableStateMapOf<String, Boolean>(
        ConstantUtil.MAP_CONF_SHOW_DATA_BLOCK to false,
        ConstantUtil.MAP_CONF_SHOW_FLIGHT_LINE to true,
        ConstantUtil.MAP_CONF_SHOW_HEATMAP to true)

    // 当前页面导航
    val navDestination = MutableLiveData<String>("");
    private val _userInfo = MutableLiveData<UserLoginDO?>();
    val userInfo: LiveData<UserLoginDO?>
        get() = _userInfo


    fun setUserInfo(
        userLoginDO: UserLoginDO?,
        isNewLogin: Boolean = false,
        keepMqttConnection: Boolean = false
    ) {
        // 判断是否开始定于topic 还是取消订阅topic
        if (_userInfo.value != null
            && (userLoginDO == null || userLoginDO.dataId != _userInfo.value?.dataId)
        ) {
            // 取消原来的订阅
            mqttManager.unSubscribeTopic()
        }
        _userInfo.value = userLoginDO
        if (userLoginDO != null) {
            if (isNewLogin) {
                mqttManager.disconnect()
            }
            RequestFactory.userLoginDO = userLoginDO
            // 设置基础请求链接
            ConfigConstant.setBaseConfig(userLoginDO)
            mainActivity.liveStreamVm.setLiveAddr(ConfigConstant.liveUrl)
            mainActivity.liveStreamVm.setLiveType(if(ConfigConstant.liveUrl.startsWith("artc")) "ARTC" else "RTMP")
//            mqttManager.resetMqttClient()
            mqttManager.resetMqttClient()
            mqttManager.subscribeTopic()
            payloadRepository.ch4ComponentIndex.value?.let{
                payloadRepository.payloadMap.value[it]?.let{ ch4Payload ->
                    payloadRepository.handleCh4PayloadInitSync(ch4Payload, ch4Payload.gimbalSerialNumber?:"")
                }
            }
//            baseInfoVM.ch4Payload.value?.let{
//                baseInfoVM.handleCh4PayloadInitSync(it)
//            }
        } else {
            zkTelemetryScheduler.cancelTopology()
            initialDeviceTopoSyncPending = false
            lastSentDeviceTopoSignature = null
            lastSentPayloadTopoSignature = null
            pendingPayloadTopoSignature = null
            // 清空基础请求链接
            RequestFactory.userLoginDO = null
            ConfigConstant.liveUrl = ""
            mainActivity.liveStreamVm.setLiveAddr("")
            mainActivity.liveStreamVm.setLiveType("RTMP")
            if (keepMqttConnection) {
                mqttManager.subscribeTopic()
            } else {
                mqttManager.disconnect()
                mqttManager.resetMqttClient()
            }
        }
    }

    // 应用版本号：
    val appVersion = MutableLiveData<String>("");

    // 应用名称
    val appName = MutableLiveData<String>("");

    // 测试mqtt消息
    val mqttTestMsg = MutableLiveData<String>("");

//    val registerStatus: LiveData<Boolean>
//        get() = _registerStatus

//    val produceStatus: LiveData<Boolean>
//        get() = _produceStatus

//    val showFPV: LiveData<Boolean>
//        get() = _showFPV

//    fun setRegisterStatus(state: Boolean) {
//        _registerStatus.value = state;
//    }

//    fun setProduceStatus(state: Boolean) {
//        _produceStatus.value = state;
//    }
//
//    fun setShowFPV(state: Boolean) {
//        viewModelScope.launch {
//            _showFPV.value = state;
//            if (!state) {
//                // 飞机离线执行后续操作
//                uavOfflineHandler()
//            }
//        }
//
//    }

//    // 无人机离线执行的操作
//    fun uavOfflineHandler() {
//        // 负载对象设置为空
//        viewModelScope.launch{
//            setPayloadWithCh4(null)
//        }
//    }

    fun getAuthService(): AuthService {
        return authService
    }

    fun refreshMqttClient() {
        mqttManager.disconnect()
        mqttManager.resetMqttClient()
    }

    suspend fun unbindDeviceKeepMqtt() {
        SharedPreferencesManager.setBooleanData(
            ConstantUtil.SPM_DEVICE_BIND_STATUS_QUERY_ENABLED_KEY,
            false
        )
        withContext(Dispatchers.IO) {
            authService.userLogout()
        }
        withContext(Dispatchers.Main) {
            cancelPendingDeviceBind()
            deviceBindMessage.value = null
            zkTelemetryScheduler.cancelTopology()
            initialDeviceTopoSyncPending = false
            lastSentDeviceTopoSignature = null
            lastSentPayloadTopoSignature = null
            pendingPayloadTopoSignature = null
            loginState.value = false
            setUserInfo(null, keepMqttConnection = true)
            refreshRemoteControllerBasicInfo(forceRefresh = true)
            mqttManager.resubscribeDeviceReplyTopic()
        }
    }

    suspend fun loadLocalDeviceBinding(deviceId: String): ApiCommonResponse<UserLoginDO> {
        val checkRes = withContext(Dispatchers.IO) {
            authService.checkDeviceBindingState()
        }
        withContext(Dispatchers.Main) {
            if (checkRes.isSuccess && checkRes.data != null) {
                val currentUser = _userInfo.value
                loginState.value = true
                if (currentUser?.dataId != checkRes.data.dataId || currentUser?.rcSn != checkRes.data.rcSn) {
                    setUserInfo(checkRes.data, isNewLogin = false, keepMqttConnection = true)
                }
            } else if (loginState.value == true || _userInfo.value != null) {
                loginState.value = false
                setUserInfo(null, keepMqttConnection = true)
            }
        }
        withContext(Dispatchers.IO) {
            if (deviceId.isNotBlank() && SharedPreferencesManager.getBooleanData(
                    ConstantUtil.SPM_DEVICE_BIND_STATUS_QUERY_ENABLED_KEY,
                    false
                )
            ) {
                mqttManager.subscribeTopic()
                val publishResult = mqttManager.requestDeviceBindingInfo(deviceId)
                AppLog.i(
                    "MainVm",
                    "request app_bind_status for server verification on page open sn=$deviceId result=$publishResult"
                )
            } else if (deviceId.isNotBlank()) {
                AppLog.i("MainVm", "skip app_bind_status because local binding status is disabled")
            }
        }
        return checkRes
    }

    suspend fun requestDeviceBindOrganizationInfo(
        organizationId: String,
        deviceBindCode: String,
        deviceName: String,
        gatewaySn: String
    ): ApiCommonResponse<Boolean> {
        if (organizationId.isBlank()) {
            return ApiCommonResponse(false, false, "请输入组织ID")
        }
        if (deviceBindCode.isBlank()) {
            return ApiCommonResponse(false, false, "请输入设备绑定码")
        }
        if (gatewaySn.isBlank()) {
            return ApiCommonResponse(false, false, "遥控器SN为空，无法绑定设备")
        }
        if (ConfigConstant.mqttBaseUrl.isBlank()) {
            return ApiCommonResponse(false, false, "MQTT配置为空，请先检查服务区域配置")
        }
        cancelPendingDeviceBind()
        deviceBindMessage.value = null
        val remoteControllerInfo = refreshRemoteControllerBasicInfo()
        mqttManager.resubscribeDeviceReplyTopic()
        val remoteControllerTypeName = remoteControllerInfo.type?.toString().orEmpty()
        val isDeviceNameFromFallback = deviceName.isBlank()
        val actualDeviceName = deviceName.ifBlank { remoteControllerTypeName }.ifBlank { gatewaySn }
        val remoteControllerType = remoteControllerTopoType(remoteControllerInfo)
        val deviceModelKey = topoModelKey(TOPO_DOMAIN_REMOTE_CONTROLLER, remoteControllerType, 0)
        pendingDeviceBindRequest = PendingDeviceBindRequest(
            organizationId = organizationId,
            deviceBindCode = deviceBindCode,
            deviceName = actualDeviceName,
            isDeviceNameFromFallback = isDeviceNameFromFallback,
            gatewaySn = gatewaySn,
            deviceModelKey = deviceModelKey,
            deviceTypeName = remoteControllerTypeName.ifBlank { actualDeviceName }
        )
        deviceBindingCoordinator.begin(pendingDeviceBindRequest!!)
        val publishResult = withContext(Dispatchers.IO) {
            deviceBindingCoordinator.requestOrganizationInfo()
        }
        return if (publishResult) {
            ApiCommonResponse(true, true)
        } else {
            pendingDeviceBindRequest = null
            ApiCommonResponse(false, false, "查询组织信息请求发送失败，请确认网络或MQTT连接状态")
        }
    }

    suspend fun confirmDeviceBindToOrganization(): ApiCommonResponse<Boolean> {
        deviceBindConfirmRequest.value ?: pendingDeviceBindRequest
            ?: return ApiCommonResponse(false, false, "绑定信息已失效，请重新点击绑定")
        val publishResult = withContext(Dispatchers.IO) {
            deviceBindingCoordinator.confirm()
        }
        return if (publishResult) {
            deviceBindConfirmRequest.value = null
            ApiCommonResponse(true, true)
        } else {
            ApiCommonResponse(false, false, "绑定请求发送失败，请确认网络或MQTT连接状态")
        }
    }

    fun cancelPendingDeviceBind() {
        pendingDeviceBindRequest = null
        deviceBindConfirmRequest.value = null
        deviceBindingCoordinator.cancel()
    }

    fun clearDeviceBindMessage() {
        deviceBindMessage.value = null
        deviceBindingCoordinator.clearMessage()
    }

    fun refreshRemoteControllerBasicInfo(forceRefresh: Boolean = false): RemoteControllerBasicInfo {
        val info = deviceInfoRepository.currentRemoteControllerBasicInfo(forceRefresh)
        syncRemoteControllerBasicInfo(info)
        return info
    }

    fun resolveGatewaySn(forceRefresh: Boolean = false): String {
        val refreshedSn = if (forceRefresh) {
            refreshRemoteControllerBasicInfo(true).sn
        } else {
            remoteControllerBasicInfo.value?.sn
                ?: deviceInfoRepository.currentRemoteControllerSn()
        }
        return refreshedSn
            .takeIf { !it.isNullOrBlank() && it != "sn0001" }
            ?: deviceId.value?.takeIf { it.isNotBlank() && it != "sn0001" }
            ?: ""
    }

    private fun syncRemoteControllerBasicInfo(
        info: RemoteControllerBasicInfo = deviceInfoRepository.currentRemoteControllerBasicInfo(true)
    ) {
        remoteControllerBasicInfo.setValueSafely(info)
        info.sn?.takeIf { it.isNotBlank() }?.let {
            deviceId.setValueSafely(it)
            RequestFactory.deviceId = it
        }
    }

    private fun <T> MutableLiveData<T>.setValueSafely(value: T) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            this.value = value
        } else {
            postValue(value)
        }
    }

    suspend fun requestDeviceBindingInfo(gatewaySn: String): ApiCommonResponse<Boolean> {
        if (gatewaySn.isBlank()) {
            return ApiCommonResponse(false, false, "遥控器SN为空，无法查询绑定信息")
        }
        if (ConfigConstant.mqttBaseUrl.isBlank()) {
            return ApiCommonResponse(false, false, "MQTT配置为空，请先检查服务区域配置")
        }
        val publishResult = withContext(Dispatchers.IO) {
            mqttManager.requestDeviceBindingInfo(gatewaySn)
        }
        return if (publishResult) {
            ApiCommonResponse(true, true)
        } else {
            ApiCommonResponse(false, false, "查询绑定信息请求发送失败，请确认网络或MQTT连接状态")
        }
    }

    private fun scheduleDelayedDeviceTopoSync(gatewaySn: String, reason: String) {
        if (gatewaySn.isBlank()) {
            AppLog.w("MainVm", "skip update_topo because gateway sn is blank")
            return
        }
        initialDeviceTopoSyncPending = true
        zkTelemetryScheduler.scheduleTopology(DELAYED_DEVICE_TOPO_SYNC_DELAY_MS) {
            try {
                syncDeviceTopoIfChanged(gatewaySn, force = true, reason = reason)
            } finally {
                initialDeviceTopoSyncPending = false
            }
        }
    }

    private fun handlePayloadTopoChanged() {
        AppLog.i(
            "MainVm",
            "payloadMap changed for topo ${payloadMapSummaryForLog()}"
        )
        if (loginState.value != true || initialDeviceTopoSyncPending) {
            return
        }
        val gatewaySn = currentGatewaySn()
        if (gatewaySn.isBlank()) {
            AppLog.w("MainVm", "skip payload update_topo because gateway sn is blank")
            return
        }
        val payloadTopoSignature = buildPayloadTopoChangeSignature()
        if (lastSentDeviceTopoSignature == null && payloadTopoSignature == EMPTY_TOPO_LIST_SIGNATURE) {
            return
        }
        if (payloadTopoSignature == lastSentPayloadTopoSignature) {
            AppLog.i("MainVm", "skip payload update_topo unchanged payloadSignature=$payloadTopoSignature")
            return
        }
        if (payloadTopoSignature == pendingPayloadTopoSignature) {
            AppLog.i("MainVm", "skip payload update_topo already pending payloadSignature=$payloadTopoSignature")
            return
        }
        pendingPayloadTopoSignature = payloadTopoSignature
        zkTelemetryScheduler.scheduleTopology(PAYLOAD_DEVICE_TOPO_SYNC_DELAY_MS) {
            try {
                syncDeviceTopoIfChanged(gatewaySn, force = false, reason = "payload_changed")
            } finally {
                if (pendingPayloadTopoSignature == payloadTopoSignature) {
                    pendingPayloadTopoSignature = null
                }
            }
        }
    }

    private fun currentGatewaySn(): String = resolveGatewaySn()

    private fun scheduleAircraftTopoRefresh(reason: String) {
        if (loginState.value != true) return
        val gatewaySn = currentGatewaySn()
        if (gatewaySn.isBlank()) return
        scheduleDelayedDeviceTopoSync(gatewaySn, reason)
    }

    private fun currentTopoAircraftSn(): String? {
        return cachedTopoAircraftSn
            ?.takeIf { it.isNotBlank() }
            ?: flightRepository.aircraftSn.value
                .takeIf { it.isNotBlank() }
                ?.let { topoAircraftSn(it) }
    }

    fun sendThingProductState(sn: String, data: Any): Boolean {
        return mqttManager.syncThingProductState(sn, data)
    }

    fun sendRemoteControllerState(data: Any): Boolean {
        val rcSn = currentGatewaySn()
        return mqttManager.syncThingProductState(rcSn, data)
    }

    fun sendAircraftState(data: Any): Boolean {
        val aircraftSn = currentTopoAircraftSn() ?: return false
        return mqttManager.syncThingProductState(aircraftSn, data)
    }

    private suspend fun syncDeviceTopoIfChanged(
        gatewaySn: String,
        force: Boolean,
        reason: String
    ): Boolean {
        val topoData = buildDeviceTopoData(gatewaySn)
        val topoSignature = GsonSingleton.gson.toJson(topoData)
        if (!force && topoSignature == lastSentDeviceTopoSignature) {
            AppLog.i("MainVm", "skip update_topo unchanged reason=$reason gatewaySn=$gatewaySn")
            return false
        }
        val result = withContext(Dispatchers.IO) {
            mqttManager.syncUpdateTopo(gatewaySn, topoData)
        }
        if (result) {
            lastSentDeviceTopoSignature = topoSignature
            lastSentPayloadTopoSignature = buildPayloadTopoChangeSignature()
            AppLog.i("MainVm", "update_topo sent reason=$reason gatewaySn=$gatewaySn data=$topoSignature")
        } else {
            AppLog.w("MainVm", "update_topo send failed reason=$reason gatewaySn=$gatewaySn data=$topoSignature")
        }
        return result
    }

    private suspend fun buildDeviceTopoData(gatewaySn: String): Map<String, Any> {
        val remoteControllerInfo = refreshRemoteControllerBasicInfo(forceRefresh = true)
        val aircraftSn = waitForAircraftSn()
        val aircraftSubDevices = if (aircraftSn.isNotBlank()) {
            val topoAircraftSn = topoAircraftSn(aircraftSn)
            val payloadSubDevices = buildPsdkPayloadTopoSubDevices(topoAircraftSn)
            val aircraftType = aircraftTopoType()
            val payloadSns = payloadSubDevices.mapNotNull { it["sn"]?.toString()?.takeIf { sn -> sn.isNotBlank() } }
            cachedAircraftTopoSnapshot = AircraftTopoSnapshot(
                topoSn = topoAircraftSn,
                rawSn = aircraftSn,
                type = aircraftType,
                payloadSns = payloadSns
            )
            cachedTopoAircraftSn = topoAircraftSn
            cachedTopoPayloadSns = payloadSns
            val aircraftTypeName = flightRepository.aircraftTypeDisplayName()
            listOf(
                mutableMapOf<String, Any>(
                    "sn" to topoAircraftSn,
                    "domain" to TOPO_DOMAIN_AIRCRAFT,
                    "type" to aircraftType,
                    "sub_type" to 0,
                    "index" to "A",
                    "device_secret" to "",
                    "nonce" to "",
                    "thing_version" to DEVICE_TOPO_THING_VERSION,
                    "device_model_key" to topoModelKey(TOPO_DOMAIN_AIRCRAFT, aircraftType, 0),
                    "device_type_name" to aircraftTypeName,
                    "product_type" to aircraftTypeName
                ).apply {
                    val productFirmwareVersion = flightRepository.productFirmwareVersion.value
                    val flightControllerFirmwareVersion = flightRepository.flightControllerFirmwareVersion.value
                    val firmwareVersion = productFirmwareVersion.ifBlank { flightControllerFirmwareVersion }
                    putIfNotBlank("firmware_version", firmwareVersion)
                    putIfNotBlank("product_firmware_version", productFirmwareVersion)
                    putIfNotBlank("flight_controller_firmware_version", flightControllerFirmwareVersion)
                    if (payloadSubDevices.isNotEmpty()) {
                        put("sub_devices", payloadSubDevices)
                    }
                }
            )
        } else {
            AppLog.w("MainVm", "build update_topo without aircraft because aircraft sn is blank")
            cachedAircraftTopoSnapshot = null
            cachedTopoAircraftSn = null
            cachedTopoPayloadSns = emptyList()
            emptyList()
        }

        val remoteControllerType = remoteControllerTopoType(remoteControllerInfo)
        val remoteControllerTypeName = remoteControllerInfo.type?.toString().orEmpty()
        return mutableMapOf<String, Any>(
            "sn" to gatewaySn,
            "domain" to TOPO_DOMAIN_REMOTE_CONTROLLER,
            "type" to remoteControllerType,
            "sub_type" to 0,
            "device_secret" to "",
            "nonce" to "",
            "thing_version" to DEVICE_TOPO_THING_VERSION,
            "device_model_key" to topoModelKey(TOPO_DOMAIN_REMOTE_CONTROLLER, remoteControllerType, 0),
            "device_type_name" to remoteControllerTypeName,
            "sub_devices" to aircraftSubDevices
        ).apply {
            putIfNotBlank("firmware_version", remoteControllerInfo.firmwareVersion.orEmpty())
            putIfNotBlank("control_mode", currentRemoteChannelTag().toTopoControlMode())
            putIfNotBlank("remote_controller_type", remoteControllerTypeName)
        }
    }

    private fun currentRemoteChannelTag(): MultiControlChannel {
        val keyChannel = try {
            KeyManager.getInstance().getValue(
                KeyTools.createKey(RemoteControllerKey.KeyMultiControlChannel)
            )
        } catch (e: Exception) {
            AppLog.w("MainVm", "get remote channel tag error ${e.message}")
            null
        }
        val channel = keyChannel
            ?: remoteChannelTag.value
            ?: flightRepository.remoteChannelTag.value
        remoteChannelTag.setValueSafely(channel)
        return channel
    }

    private fun MultiControlChannel.toTopoControlMode(): String {
        return when (this) {
            MultiControlChannel.CHANNEL_B -> "B"
            else -> "A"
        }
    }

    private suspend fun waitForAircraftSn(timeoutMillis: Long = 3000L): String {
        flightRepository.refreshAircraftBasicInfo()
        val start = System.currentTimeMillis()
        var sn = flightRepository.aircraftSn.value
        while (sn.isBlank() && System.currentTimeMillis() - start < timeoutMillis) {
            delay(100L)
            sn = flightRepository.aircraftSn.value
        }
        return sn
    }

    private fun remoteControllerTopoType(info: RemoteControllerBasicInfo): Int {
        return info.type
            ?.takeIf { it != RemoteControllerType.NONE && it != RemoteControllerType.UNKNOWN }
            ?.value()
            ?: UNKNOWN_TOPO_TYPE
    }

    private fun aircraftTopoType(): Int {
        return flightRepository.productType.value
            .takeIf { it != ProductType.UNKNOWN && it != ProductType.UNRECOGNIZED }
            ?.value()
            ?: UNKNOWN_TOPO_TYPE
    }

    private fun buildPsdkPayloadTopoSubDevices(): List<Map<String, Any>> {
        return buildPsdkPayloadTopoSubDevices(parentAircraftSn = null)
    }

    private fun buildPayloadTopoChangeSignature(): String {
        val payloadTopoFields = payloadRepository.payloadMap.value.values
            .filter { it.isConnected && it.isReady }
            .mapNotNull { payload ->
                val payloadIndex = payload.componentIndexType?.toTopoPayloadIndex() ?: return@mapNotNull null
                val payloadTopoType = payload.topoDeviceType()
                mapOf(
                    "sn" to payload.resolveTopoPayloadSn().orEmpty(),
                    "type" to payloadTopoType,
                    "sub_type" to 0,
                    "index" to payloadIndex.toString(),
                    "device_model_key" to topoModelKey(TOPO_DOMAIN_PAYLOAD, payloadTopoType, 0),
                    "firmware_version" to payload.payloadVersion.orEmpty().ifBlank {
                        payload.payloadBasicInfo?.firmwareVersion.orEmpty()
                    },
                    "device_name" to payload.productName,
                    "device_type_name" to payload.productName,
                    "payload_index_name" to payload.payloadIndexName,
                    "payload_type" to if (payload.isCamera) "camera" else "payload"
                )
            }
            .sortedWith(
                compareBy<Map<String, Any>> { it["index"].toString() }
                    .thenBy { it["sn"].toString() }
            )
        return GsonSingleton.gson.toJson(payloadTopoFields)
    }

    private fun buildPsdkPayloadTopoSubDevices(parentAircraftSn: String?): List<Map<String, Any>> {
        AppLog.i(
            "MainVm",
            "build update_topo payloadMap parentAircraftSn=${parentAircraftSn ?: "<none>"} ${payloadMapSummaryForLog()}"
        )
        return payloadRepository.payloadMap.value.values
            .filter { it.isConnected && it.isReady }
            .mapNotNull { payload ->
                val payloadSn = payload.resolveTopoPayloadSn()
                val payloadIndex = payload.componentIndexType?.toTopoPayloadIndex()
                val payloadTopoType = payload.topoDeviceType()
                if (payloadSn == null || payloadIndex == null) {
                    AppLog.w(
                        "MainVm",
                        "skip psdk payload topo sn=$payloadSn index=${payload.componentIndexType} " +
                            "isCamera=${payload.isCamera} basicSn=${payload.payloadBasicInfo?.serialNumber} payload=$payload"
                    )
                    return@mapNotNull null
                }
                val topoPayloadSn = if (parentAircraftSn.isNullOrBlank()) {
                    payloadSn
                } else {
                    topoCompositeSn(parentAircraftSn, payloadSn)
                }
                mutableMapOf<String, Any>(
                    "sn" to topoPayloadSn,
                    "domain" to TOPO_DOMAIN_PAYLOAD,
                    "type" to payloadTopoType,
                    "sub_type" to 0,
                    "index" to payloadIndex.toString(),
                    "device_secret" to "",
                    "nonce" to "",
                    "thing_version" to DEVICE_TOPO_THING_VERSION,
                    "device_model_key" to topoModelKey(TOPO_DOMAIN_PAYLOAD, payloadTopoType, 0)
                ).apply {
                    putIfNotBlank(
                        "firmware_version",
                        payload.payloadVersion.orEmpty().ifBlank {
                            payload.payloadBasicInfo?.firmwareVersion.orEmpty()
                        }
                    )
                    putIfNotBlank("device_name", payload.productName)
                    putIfNotBlank("device_type_name", payload.productName)
                    putIfNotBlank("payload_index_name", payload.payloadIndexName)
                    putIfNotBlank("payload_type", if (payload.isCamera) "camera" else "payload")
                }
            }
            .sortedWith(
                compareBy<Map<String, Any>> { it["index"].toString() }
                    .thenBy { it["sn"].toString() }
            )
    }

    private fun payloadMapSummaryForLog(): String {
        val payloadMap = payloadRepository.payloadMap.value
        if (payloadMap.isEmpty()) {
            return "size=0 []"
        }
        val payloadItems = payloadMap.entries
            .sortedBy { it.key.value() }
            .joinToString(prefix = "[", postfix = "]") { (index, payload) ->
                val payloadKeySn = payload.componentIndexType?.let { readPayloadSerialNumber(it) }.orEmpty()
                val resolvedSn = payload.resolveTopoPayloadSn().orEmpty()
                "index=$index, " +
                    "component=${payload.componentIndexType}, " +
                    "payloadIndex=${payload.payloadIndexType}, " +
                    "name=${payload.productName}, " +
                    "isConnected=${payload.isConnected}, " +
                    "isReady=${payload.isReady}, " +
                    "isCamera=${payload.isCamera}, " +
                    "isGimbalConnected=${payload.isGimbalConnected}, " +
                    "cameraType=${payload.cameraType}, " +
                    "gimbalSn=${cleanTopoSn(payload.gimbalSerialNumber)}, " +
                    "basicSn=${cleanTopoSn(payload.payloadBasicInfo?.serialNumber)}, " +
                    "payloadKeySn=$payloadKeySn, " +
                    "resolvedTopoSn=$resolvedSn, " +
                    "payloadVersion=${payload.payloadVersion.orEmpty()}, " +
                    "basicFirmware=${payload.payloadBasicInfo?.firmwareVersion.orEmpty()}"
            }
        return "size=${payloadMap.size} $payloadItems"
    }

    private fun PayloadDTO.resolveTopoPayloadSn(): String? {
        val componentIndex = componentIndexType
        val payloadKeySn = componentIndex?.let { readPayloadSerialNumber(it) }
        return cleanTopoSnOrNull(gimbalSerialNumber)
            ?: cleanTopoSnOrNull(payloadBasicInfo?.serialNumber)
            ?: cleanTopoSnOrNull(payloadKeySn)
            ?: componentIndex?.value()?.toString()?.takeIf { it.isNotBlank() }
    }

    /**
     * DJI 未识别相机是机身自带相机，不应伪装为 PSDK(type=999)。
     * 它仍处于负载域(domain=1)，但型号使用飞机自身的 type。
     */
    private fun PayloadDTO.topoDeviceType(): Int {
        return if (isCamera && cameraType == CameraType.NOT_SUPPORTED) {
            aircraftTopoType()
        } else {
            PSDK_TOPO_TYPE
        }
    }

    private fun readPayloadSerialNumber(componentIndex: ComponentIndexType): String? {
        return try {
            val payloadSn = KeyManager.getInstance()
                .getValue(KeyTools.createKey(PayloadKey.KeyPayloadSerialNumber, componentIndex))
            cleanTopoSnOrNull(payloadSn)
        } catch (e: Exception) {
            AppLog.w("MainVm", "get payload serial number error index=$componentIndex ${e.message}")
            null
        }
    }

    private fun ComponentIndexType.toTopoPayloadIndex(): Int? {
        return when (this) {
            ComponentIndexType.LEFT_OR_MAIN,
            ComponentIndexType.PORT_1 -> 0
            ComponentIndexType.RIGHT,
            ComponentIndexType.PORT_2 -> 1
            ComponentIndexType.UP,
            ComponentIndexType.PORT_3 -> 2
            ComponentIndexType.FPV -> 7
            else -> null
        }
    }

    private fun topoModelKey(domain: String, type: Int, subType: Int): String {
        return "$domain-$type-$subType"
    }

    private fun topoAircraftSn(aircraftSn: String): String {
        return "RC_${cleanTopoSn(aircraftSn)}"
    }

    private fun topoCompositeSn(parentSn: String, childSn: String): String {
        return "${cleanTopoSn(parentSn)}_${cleanTopoSn(childSn)}"
    }

    private fun cleanTopoSn(value: String?): String {
        return value
            ?.replace("\u0000", "")
            ?.trim()
            .orEmpty()
    }

    private fun cleanTopoSnOrNull(value: String?): String? {
        return cleanTopoSn(value).takeIf { it.isNotBlank() }
    }

    private fun MutableMap<String, Any>.putIfNotBlank(key: String, value: String) {
        if (value.isNotBlank()) {
            put(key, value)
        }
    }

    companion object {
        private const val DEVICE_TOPO_THING_VERSION = "2.0.0"
        private const val DELAYED_DEVICE_TOPO_SYNC_DELAY_MS = 5_000L
        private const val PAYLOAD_DEVICE_TOPO_SYNC_DELAY_MS = 500L
        private const val EMPTY_TOPO_LIST_SIGNATURE = "[]"
        private const val TOPO_DOMAIN_AIRCRAFT = "0"
        private const val TOPO_DOMAIN_PAYLOAD = "1"
        private const val TOPO_DOMAIN_REMOTE_CONTROLLER = "2"
        private const val UNKNOWN_TOPO_TYPE = 0
        private const val PSDK_TOPO_TYPE = 999
    }

    // 遥控器类型：延迟定义: 默认DJI_RC_PLUS
//    var rcType:RemoteControllerType = RemoteControllerType.DJI_RC_PLUS
//    val rcType = MutableLiveData<RemoteControllerType>(RemoteControllerType.DJI_RC_PLUS);

//    // 是否限制云台角度（多云台时限制角度60度)
//    val limitGimbalYaw = MutableLiveData<Double?>(null)
//
//    // 双云台是否同步
//    private val _multiGimbalSync = MutableLiveData(false);
//    val multiGimbalSync: LiveData<Boolean>
//        get() = _multiGimbalSync
//
//    fun setMultiGimbalSync(state: Boolean, connectedPayloads:List<PayloadDTO>? = null) {
//        _multiGimbalSync.value = state;
//        if (state) {
//            var syncPayloads = mutableListOf<ComponentIndexType>()
//            if (!connectedPayloads.isNullOrEmpty()) {
//                syncPayloads.addAll(connectedPayloads.map{ it.componentIndexType!!})
//            } else {
//                // 当前负载列表查询
//                payloadList.value?.let{
//                    it.forEach {
//                        if (it.isConnected) {
//                            syncPayloads.add(it.componentIndexType!!)
//                        }
//                    }
//                }
//            }
//            KeyManager.getInstance().performAction(KeyTools.createKey(FlightControllerKey.KeyStartMultiGimbalSyncControl), MultiGimbalSyncControlInfo(
//                syncPayloads
//            ),
//                object:CompletionCallbackWithParam<EmptyMsg>{
//                    override fun onSuccess(p0: EmptyMsg?) {
//                        AppLog.i("mainactivity", "multigimbal sync success")
//                    }
//
//                    override fun onFailure(p0: IDJIError) {
//                        AppLog.i("mainactivity", "multigimbal sync control failure $p0")
//
//                    }
//                })
//        } else {
//            KeyManager.getInstance().performAction(KeyTools.createKey(FlightControllerKey.KeyStopMultiGimbalSyncControl),
//                object:CompletionCallbackWithParam<EmptyMsg>{
//                    override fun onSuccess(p0: EmptyMsg?) {
//                        AppLog.i("mainactivity", "multigimbal stop sync success")
//
//                    }
//
//                    override fun onFailure(p0: IDJIError) {
//                        AppLog.i("mainactivity", "multigimbal stop sync control failure $p0")
//
//                    }
//                })
//        }
//    }


//    // 云台是否已连接
//    private val _gimbalConnected = MutableLiveData(false);
//    val gimbalConnected: LiveData<Boolean>
//        get() = _gimbalConnected
//
//    fun setGimbalConnected(state: Boolean) {
//        _gimbalConnected.value = state;
//    }
//
//    // 云台模式
//    private val _gimbalMode = MutableLiveData<GimbalMode?>(null);
//    val gimbalMode: LiveData<GimbalMode?>
//        get() = _gimbalMode
//
//    fun setGimbalMode(v: GimbalMode?) {
//        _gimbalMode.value = v;
//    }
//
//    // 云台校准状态
//    private val _gimbalCalibrationStatus = MutableLiveData(false);
//    val gimbalCalibrationStatus: LiveData<Boolean>
//        get() = _gimbalCalibrationStatus
//
//    fun setGimbalCalibrationStatus(v: Boolean) {
//        _gimbalCalibrationStatus.value = v;
//    }

//    // 是否包含h20相机
//    private val _payloadWithH20Type = MutableLiveData<PayloadDTO>(null);
//    val payloadWithH20Type: LiveData<PayloadDTO>
//        get() = _payloadWithH20Type
//
//    fun setPayloadWithH20Type(cameraType: PayloadDTO) {
//        _payloadWithH20Type.value = cameraType;
//    }

    // 是否打开媒体库
    private val _openMediaLib = MutableLiveData(false);
    val openMediaLib: LiveData<Boolean>
        get() = _openMediaLib

    fun setOpenMediaLib(state: Boolean) {
        _openMediaLib.value = state;
    }

//    // 判断是否包含甲烷传感器
//    private val _payloadWithCh4 = MutableLiveData<PayloadDTO?>(null);
//    val payloadWithCh4: LiveData<PayloadDTO?>
//        get() = _payloadWithCh4
//
//    fun setPayloadWithCh4(payloadDTO: PayloadDTO?) {
//
//        _payloadWithCh4.value = payloadDTO;
//        // 同步数据到甲烷检测仪
//        syncTimeToPayload(payloadDTO)
//
//    }





    // 当前地图样式
    private val _currentMapType = MutableLiveData<MapTypeEnum>(MapTypeEnum.AMAP);
    val currentMapType: LiveData<MapTypeEnum>
        get() = _currentMapType

    fun setCurrentMapType(data: MapTypeEnum) {
        SharedPreferencesManager.setStringData(ConstantUtil.SPM_MAP_TYPE, data.name)
        _currentMapType.value = data;
    }

//    /**
//     * 同步时间到甲烷检测仪
//     */
//    fun syncTimeToPayload(payloadDTO: PayloadDTO?) {
//        payloadDTO?.let{
//            viewModelScope.launch(Dispatchers.IO) {
//                try {
//                    val ch4PayloadManager =
//                        PayloadCenter.getInstance().payloadManager.get(payloadDTO.payloadIndexType)
//                    var sendMsg =
//                        "syncDateTime:" + SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(Date())
//                    ch4PayloadManager!!.sendDataToPayload(
//                        sendMsg.toByteArray(Charset.defaultCharset()),
//                        object : CompletionCallback {
//                            override fun onSuccess() {
//                                AppLog.i("mainVm", "syncTimeToPayload $sendMsg success")
//                            }
//
//                            override fun onFailure(p0: IDJIError) {
//                                AppLog.i("mainVm", "syncTimeToPayload $sendMsg failure")
//                            }
//
//                        })
//                } catch (e: Exception) {
//                    AppLog.e("syncTimeToPayload", "syncTimeToPayload error", e)
//                }
//
//            }
//        }
//
//    }

    // 地图显示甲烷数据相关数据（非响应）    start
    // 地图显示数据状态（1.实时数据， 2.显示历史数据中）, 默认是1  修改为响应
    val mapDataStatus = MutableLiveData<Int>(1)
//    var mapDataStatus:Int = 1;
    // 当前显示的地图数据的对象（版本号）,默认为null
    var mapDataObj:LocalMetharenHistoryDO? = null
    // 当前显示的地图数据的数据点
//    var mapDataList:MutableList<LocalMetharenDO> = mutableListOf()
    var mapDataList = mutableStateListOf<LocalMetharenDO>()
    // 地图显示甲烷数据相关响应数据    start
    // 主接口负载类型
    val mainPayloadType = MutableLiveData<String>("");


    fun sortMapDataList() {
        viewModelScope.launch {

            // 1. 切换到 Default 线程执行耗时排序
            val sortedList = withContext(Dispatchers.Default) {
                // 创建新列表并排序（避免在 Default 线程持有 StateList 引用）
                mapDataList.toList().sortedBy { it.orderId }
            }
            mapDataList.clear()
            mapDataList.addAll(sortedList)
        }
    }

    fun addMapData(mapDatas:List<LocalMetharenDO>) {
        viewModelScope.launch {
            mapDataList.addAll(mapDatas)
        }
    }

    fun addMapData(mapData:LocalMetharenDO) {
        viewModelScope.launch {
            mapDataList.add(mapData)
        }
    }

    fun clearMapData() {
        viewModelScope.launch {
            mapDataList.clear()
        }
    }

    // 地图锁定对象(使用statefLow)
    private val _mapCenterLockModeState = MutableStateFlow(MapCenterLock.AIRCRAFT)
    val mapCenterLockModeState:StateFlow<MapCenterLock>
        get() = _mapCenterLockModeState
    fun mapCenterLock(mapCenterLock: MapCenterLock) {
        _mapCenterLockModeState.value = mapCenterLock
    }

//    private var initialPayloadList = listOf(
//        PayloadDTO(payloadIndexType = PayloadIndexType.LEFT_OR_MAIN, payloadIndexName = "负载Ⅰ"),
//        PayloadDTO(payloadIndexType = PayloadIndexType.RIGHT, payloadIndexName = "负载Ⅱ"),
//        PayloadDTO(payloadIndexType = PayloadIndexType.UP, payloadIndexName = "负载Ⅲ"),
//        PayloadDTO(payloadIndexType = PayloadIndexType.EXTERNAL, payloadIndexName = "负载Ⅳ")
//    )
//
//    // 使用备份变量保存初始值
//    val backupPayloadList = initialPayloadList.toList()
//
//    // 负载列表数据
//    val payloadList = MutableLiveData<List<PayloadDTO>>();
//
//
//    fun resetPayloadList() {
//        payloadList.value = backupPayloadList;
//    }



//    fun setPayLoadList(key: Int, payloadDTO: PayloadDTO) {
//
//        var newa = this.payloadList.value?.toMutableList() ?: mutableListOf();
//        newa[key] = payloadDTO
//
////        // 判断并定义是否有云台相机
////        if (payloadDTO.cameraType != null) {
////            setPayloadWithCamera(payloadDTO)
////        }
//        if (payloadDTO.cameraType == CameraType.ZENMUSE_H20 ||
//            payloadDTO.cameraType == CameraType.ZENMUSE_H20T ||
//            payloadDTO.cameraType == CameraType.ZENMUSE_H20N
//        ) {
//            setPayloadWithH20Type(payloadDTO)
//        }
//        // 判断是否有甲烷传感器
//        if (payloadDTO.productName == "甲烷检测仪" || payloadDTO.productName == "RV1106" || payloadDTO.productName=="BL-CH4" || payloadDTO.productName.contains(
//                "甲烷"
//            ) || payloadDTO.productName.contains(
//                    "CH4"
//                    )
//        ) {
//            setPayloadWithCh4(payloadDTO)
//        }
//
//        // 判断当前连接的设备数量和是否有甲烷设备
//        checkAndSetMultiGimbalSync(newa)
//        this.payloadList.postValue(
//            listOf(
//                PayloadDTO(
//                    newa[0].payloadIndexType,
//                    newa[0].payloadIndexName,
//                    newa[0].isConnected,
//                    newa[0].productName,
//                    newa[0].isCamera,
//                    newa[0].payloadBasicInfo,
//                    newa[0].cameraType,
//                    ComponentIndexType.LEFT_OR_MAIN
//                ),
//                PayloadDTO(
//                    newa[1].payloadIndexType,
//                    newa[1].payloadIndexName,
//                    newa[1].isConnected,
//                    newa[1].productName,
//                    newa[1].isCamera,
//                    newa[1].payloadBasicInfo,
//                    newa[1].cameraType,
//                    ComponentIndexType.RIGHT
//                ),
//                PayloadDTO(
//                    newa[2].payloadIndexType,
//                    newa[2].payloadIndexName,
//                    newa[2].isConnected,
//                    newa[2].productName,
//                    newa[2].isCamera,
//                    newa[2].payloadBasicInfo,
//                    newa[2].cameraType,
//                    ComponentIndexType.UP
//                ),
//                PayloadDTO(
//                    newa[3].payloadIndexType,
//                    newa[3].payloadIndexName,
//                    newa[3].isConnected,
//                    newa[3].productName,
//                    newa[3].isCamera,
//                    newa[3].payloadBasicInfo,
//                    newa[3].cameraType,
//                    ComponentIndexType.UP_TYPE_C
//                ),
//            )
//        )
//    }

    // 屏幕全尺寸宽度，单位dp
    val fullScreenWidthPx = MutableLiveData<Int>();
    val fullScreenHeightPx = MutableLiveData<Int>();
    val fullScreenWidth = MutableLiveData<Dp>();
    val fullScreenHeight = MutableLiveData<Dp>();


//    /**
//     * 验证连接负载数量，如果超过两个设置负载同步/且如果包含甲烷设备：设置旋转限位
//     */
//    fun checkAndSetMultiGimbalSync(payloads: List<PayloadDTO>) {
//        var connectedPayloads:MutableList<PayloadDTO> = mutableListOf()
//        var payloadWithCh4:PayloadDTO? = null
//        for (payload in payloads) {
//            if (payload.isConnected) {
//                connectedPayloads.add(payload)
//                if (payload.productName == "甲烷检测仪" || payload.productName == "RV1106" || payload.productName.contains(
//                        "甲烷"
//                    )
//                ) {
//                    payloadWithCh4 = payload
//                }
//            }
//        }
//        if (payloadWithCh4 != null) {
//            // 设置云台控制权
//            KeyManager.getInstance().setValue(KeyTools.createKey(RemoteControllerKey.KeyControllingGimbal), payloadWithCh4.componentIndexType,
//                object:CompletionCallback{
//                    override fun onSuccess() {
//                    }
//
//                    override fun onFailure(p0: IDJIError) {
//                    }
//                })
//        }
//        if (connectedPayloads.size >= 2) {
//            setMultiGimbalSync(true, connectedPayloads)
//
//            if (payloadWithCh4 != null) {
//                // 设置云台限位角度
//                limitGimbalYaw.value = 60.0
//            }
//        } else {
//            limitGimbalYaw.value = null
//            setMultiGimbalSync(false)
//
//        }
//    }

    /**
     * 设置云台重置，按对应模式重置
     */
    fun resetGimbal(gimbalResetType: GimbalResetType) {
        KeyManager.getInstance()
            .performAction(KeyTools.createKey(GimbalKey.KeyGimbalReset), gimbalResetType, object :
                CompletionCallbackWithParam<EmptyMsg> {
                override fun onSuccess(p0: EmptyMsg?) {
//                    AppLog.i("MainVm", "gimbalReset $gimbalResetType $p0")
                }

                override fun onFailure(p0: IDJIError) {
//                    AppLog.i("MainVm", "gimbalReset $gimbalResetType failure $p0")
                }
            })
    }

    /**
     * 设置云台模式
     */
    fun toSetGimbalMode(gimbalMode: GimbalMode) {
        KeyManager.getInstance()
            .setValue(KeyTools.createKey(GimbalKey.KeyGimbalMode), gimbalMode, object :
                CompletionCallback {
                override fun onSuccess() {
//                    AppLog.i("MainVm", "gimbalReset $gimbalMode success")
                }

                override fun onFailure(p0: IDJIError) {
//                    AppLog.i("MainVm", "gimbalReset $gimbalMode failure $p0")
                }
            })
    }

    /**
     * 检查app版本升级
     */
    suspend fun checkAppUpdate(context: Context) {
        // 请求服务端获checkAppUpdate得升级信息
        val result = appService.checkUpdate()
        AppLog.i("MainVm", "checkAppUpdate $result")
        if (result.isSuccess && result.data?.needUpgrade == true) {
            // 定义需要更新
            with(Dispatchers.Main) {
                appNeedUpdate.value = true
                appForceUpdate.value = result.data.forceUpgrade
                appUpdateUrl.value = result.data.packageUrl
                if (appUpdateVersion.value != result.data.versionNu) {
                    appUpdateVersion.value = result.data.versionNu
                    // 删除缓存的app升级包
                    val isEn = ConfigConstant.systemLanguage?.language != Locale.SIMPLIFIED_CHINESE.language
                    if (isEn) {
                        appUpdateVersionReleaseNote.postValue(result.data.releaseNotesEn)
                    } else {
                        appUpdateVersionReleaseNote.postValue(result.data.releaseNotesCn)
                    }
                    viewModelScope.launch(Dispatchers.IO) {
                        cleanAppUpdatePackage(context)
                    }
                }
            }
        } else {
            appNeedUpdate.value = false
            appForceUpdate.value = false
            appUpdateUrl.value = null
            appUpdateVersion.value = null
            appUpdateVersionReleaseNote.value = null
            // 删除缓存的app升级包
            viewModelScope.launch(Dispatchers.IO) {
                cleanAppUpdatePackage(context)
            }
        }
    }

    suspend fun stopAppUpdate(context: Context) {
        cleanAppUpdatePackage(context)

        mainActivity.appGetSuspend()
        resumeMediaSyncAfterUpgrade()
    }

    suspend fun cleanAppUpdatePackage(context: Context){
        val externalFilesDir = context.getExternalFilesDir(null)
        val fileName = appName.value!! + ".apk"
        viewModelScope.launch(Dispatchers.Main) {
            downloadProgress.value = 0f
        }
        val file = File(externalFilesDir, fileName)
        if (file.exists()) {
            file.delete()
        }
    }

    fun resetPayloadUpdateField(context:Context) {
//        if (payloadUpdateVersion.value?.isNotBlank() == true) {
//            viewModelScope.launch(Dispatchers.IO) {
//                projectService.removeAllVersion(
//                    ConstantUtil.PROJECT_KEY_CH4_V2
//                )
//            }
//        }
        viewModelScope.launch(Dispatchers.IO) {
            cleanPayloadUpdatePackage(context)
        }
        payloadNeedUpdate.value = false
        payloadForceUpdate.value = false
        payloadUpdateUrl.value = null
        payloadUpdateVersion.value = null
        payloadUpdateVersionReleaseNote.value = null
        payloadSyncProgress.value = 0f
        payloadSyncStatus.value = null
    }

    /**
     * 检查payload版本升级
     */
    suspend fun checkPayloadUpdate(
        projectKey: String,
        projectVersion: String,
        payloadSerialNum: String,
        context: Context
    ) {
        // 请求服务端获得升级信息
        payloadNeedUpdate.value = false
        payloadForceUpdate.value = false
        payloadUpdateUrl.value = null
//        payloadUpdateVersion.value = null
        val result = projectService.checkUpdate(projectKey, projectVersion, payloadSerialNum)
        AppLog.i("MainVm", "checkPayloadUpdate $result")
        if (result.isSuccess && result.data?.needUpgrade == true) {
            // 定义需要更新
            with(Dispatchers.Main) {
                payloadNeedUpdate.value = true
                payloadForceUpdate.value = result.data.forceUpgrade
                payloadUpdateUrl.value = result.data.packageUrl
                if (payloadUpdateVersion.value != result.data.versionNu) {
                    payloadUpdateVersion.value = result.data.versionNu
                    // 删除缓存的app升级包
                    val isEn = ConfigConstant.systemLanguage?.language != Locale.SIMPLIFIED_CHINESE.language
                    if (isEn) {
                        payloadUpdateVersionReleaseNote.postValue(result.data.releaseNotesEn)
                    } else {
                        payloadUpdateVersionReleaseNote.postValue(result.data.releaseNotesCn)
                    }
                    // 删除缓存的payload升级包
                    viewModelScope.launch(Dispatchers.IO) {
                        cleanPayloadUpdatePackage(context)
                    }
                }

            }
        } else {
            payloadNeedUpdate.value = false
            payloadForceUpdate.value = false
            payloadUpdateUrl.value = null
            payloadUpdateVersion.value = null
            payloadUpdateVersionReleaseNote.value = null
            // 删除缓存的app升级包
            viewModelScope.launch(Dispatchers.IO) {
                cleanPayloadUpdatePackage(context)
            }

        }
    }

    suspend fun cleanPayloadUpdatePackage(context: Context){
        val externalFilesDir = context.getExternalFilesDir(null)
        // 临时目录
        val projectPackageDir = File(externalFilesDir, ConstantUtil.PROJECT_PACKAGE_DIR)

        viewModelScope.launch(Dispatchers.Main) {
            payloadVersionDownloaded.value = false
            payloadDownloadProgress.value = 0f
        }
        viewModelScope.launch(Dispatchers.IO) {
            projectService.removeAllVersion(
                ConstantUtil.PROJECT_KEY_CH4_V2
            )
        }
        if (projectPackageDir.exists()) {
            projectPackageDir.deleteRecursively()
        }
    }

    /**
     * 发送数据到payload,并接收payload响应消息
     */
    suspend fun sendReceiveToPayload(
        data: ByteArray,
        validPipeline: Pipeline,
        dataLimit: Int
    ): Boolean {
        // 单次超时时间10秒，超时返回错误；
        val delayValue = 1000L / (ConstantUtil.PIPELINE_PAYLOAD_TRANS_SIZE_LIMIT / dataLimit)
//        val delayValue = 100L
//        // 控制头：1字节
//        val controlTag = data.get(0)
//        // 编号：2字节
//        val serialNum = ByteBuffer.wrap(byteArrayOf(data.get(1), data.get(2))).getShort()

        // 比较head
        val targetHead = data.copyOfRange(0, 4)
        // 比较时间
        var resultData:DataResult = validPipeline.writeData(data)
       AppLog.d("piplineSendFile", "send ${data.size} result $resultData")
        if (resultData.length == -1) {
            return false
        }

        val targetTime = System.currentTimeMillis()

        val readDataBuffer = ByteArray(1034000)//1MB
        while (true) {
            delay(delayValue)
            // 获得响应消息变量值，判断是否相等
//           AppLog.d("piplineSendFile", "pipeline start read result")
            val result = validPipeline.readData(readDataBuffer)
           AppLog.d("piplineSendFile", "pipeline result $result")

            if (result.length > 4) {
                val resultMsg = readDataBuffer.copyOfRange(0, result.length)
               AppLog.d("piplineSendFile", "pipeline result msg ${resultMsg.joinToString(" ") { "%02x".format(it.toInt() and 0xFF) }}")

                val compareHead = readDataBuffer.copyOfRange(0, 4)
                if (targetHead.contentEquals(compareHead)) {
                    return readDataBuffer.get(4) == ConstantUtil.PAYLOAD_MSG_ACK
                }
            }

            if (System.currentTimeMillis() - targetTime > 3000) {
                return false
            }
        }
    }

    /**
     * 发送数据到payload,并接收payload响应消息
     */
    suspend fun sendReceiveToPayloadV2(
        data: ByteArray,
        dataLimit: Int
    ): Boolean {
        // 单次超时时间10秒，超时返回错误；
//        val delayValue = 1000L / (ConstantUtil.PIPELINE_PAYLOAD_TRANS_SIZE_LIMIT / dataLimit)
        // 比较head
        val targetHead = data.copyOfRange(0, 4)
        // 比较时间
        var resultData = pipelineWrite(data)
       AppLog.d("piplineSendFile", "send ${data.size} ${targetHead.joinToString(" ") { "%02x".format(it.toInt() and 0xFF) }} result $resultData")
        if (resultData == null || resultData.length == -1) {
            return false
        }

//        repeat(2) {
            // Payload upgrade responses are fixed-size ACK packets (5 bytes). A small receive
            // buffer avoids the M400 MOP timeout seen with the previous 1 MB default buffer.
            val result = pipelineRepository.readData(1024)
//            val result = validPipeline.readData(readDataBuffer)
           AppLog.d("piplineSendFile", "pipeline result $result")
            if (result != null && result.size > 4) {
                val resultMsg = result.copyOfRange(0, result.size)
               AppLog.d("piplineSendFile", "pipeline result msg ${resultMsg.joinToString(" ") { "%02x".format(it.toInt() and 0xFF) }}")

                val compareHead = result.copyOfRange(0, 4)
                if (targetHead.contentEquals(compareHead)) {
                    return result.get(4) == ConstantUtil.PAYLOAD_MSG_ACK
                }
            }
//            delay(100L)
//        }
        return false
    }

    /**
     * 定义负载版本升级的状态和进度
     */
    fun definePayloadSyncStatus(stateStr: String?, progress: Float) {
        viewModelScope.launch(Dispatchers.Main) {
            payloadSyncStatus.postValue(stateStr)
            payloadSyncProgress.postValue(progress)
        }
    }

    fun computeProgress(syncSize: Long, fullSize: Long): Float {
        var progress = 0f
        if (fullSize == 0L) {
            return 0f
        }
        progress = String.format(Locale.US,"%.2f", syncSize.toDouble() / fullSize).toFloat()
        return progress
    }

    /**
     * 负载版本升级
     */
    suspend fun payloadUpgrade(
        context: Context, projectKey: String,
        projectVersion: String, payloadDTO: PayloadDTO
    ): ApiCommonResponse<String> {
        var hasLock = false
        try {
            hasLock = pipelineRepository.lockMop()
            if (!hasLock) {
                return ApiCommonResponse(
                    false,
                    null,
                    context.getString(R.string.appUpdatePayloadUpgradeError)
                )
            }
            // 开启媒体库
            // 关闭媒体库
            MediaManager.getInstance().enable(object: CommonCallbacks.CompletionCallback {
                override fun onSuccess() {
                }

                override fun onFailure(p0: IDJIError) {
                }
            })

            // 升级标识（新逻辑 还是旧逻辑）
            val isNewUpgrade = payloadRepository.ch4Payload.value?.payloadVersion?.startsWith("03.09") == false

            // 开始升级
            definePayloadSyncStatus("init", 0f)
            // 查询数据库是否存在此版本，且更新完成
            val projectUpdateDO = withContext(Dispatchers.IO) {
                projectService.getVersion(ConstantUtil.PROJECT_KEY_CH4_V2, projectVersion)
            }
            if (projectUpdateDO == null || projectUpdateDO?.handleState != 2
                || projectUpdateDO.packagePath.isNullOrBlank()
            ) {
                // 表示版本包没有下载成功
                withContext(Dispatchers.IO) {
                    projectService.removeVersion(projectKey, projectVersion)
                }
                // 定义没有在升级,需要重新下载
                definePayloadSyncStatus(null, 0f)
                return ApiCommonResponse(
                    false,
                    null,
                    context.getString(R.string.appUpdateProjectNotDownload)
                )
            }
            val projectFile = File(projectUpdateDO.packagePath!!);
            // 查询版本包文件路径是否存在
            if (!projectFile.exists()) {
                withContext(Dispatchers.IO) {
                    projectService.removeVersion(projectKey, projectVersion)
                }
                // 定义没有在升级
                definePayloadSyncStatus(null, 0f)
                return ApiCommonResponse(
                    false,
                    null,
                    context.getString(R.string.appUpdateProjectNotDownload)
                )
            }
            val uploadProgress = projectUpdateDO.uploadProgress ?: mutableMapOf()

            // 发送数据大小
//        var dataLimit = ConstantUtil.PAYLOAD_TRANS_SIZE_PER
//        if (mainActivity.msdkInfoVm.productType.value != ProductType.M300_RTK) {
//            dataLimit = ConstantUtil.PAYLOAD_TRANS_SIZE_PER_OTHER
//        }
            var dataLimit = ConstantUtil.PIPELINE_PAYLOAD_TRANS_SIZE_PER

//        // 获得payloadManager
//        val currentPayloadManager =
//            PayloadCenter.getInstance().payloadManager.get(payloadDTO.payloadIndexType)
//                ?: return ApiCommonResponse(
//                    false,
//                    null,
//                    context.getString(R.string.appUpdatePayloadInvalid)
//                )

            // 判断是否解压缩传递
            var allSyncFileSize = 0L

            // zip编码
            var zipCharset = Charset.defaultCharset()
            val fileMaps = mutableMapOf<String, Any>()
            if (projectUpdateDO.packageHandleType == 2) {
                // 解压缩，按压缩包路径作key， 对应的文件做value
                // 此处对gbk的压缩包做兼容处理，先使用默认utf8读取，如果失败则使用gbk读取
                val parseResult: ApiCommonResponse<String>? = withContext(Dispatchers.IO) {
                    try {
                        ZipFile(projectFile, zipCharset).use { zip ->
                            zip.entries().asSequence().forEach { entry ->
                                if (entry.isDirectory) {
                                    return@forEach
                                }
                                allSyncFileSize += entry.size
                                fileMaps.put(entry.name, entry)
                            }

                        }
                        null
                    } catch (e: Exception) {
                        AppLog.e("MainVm", "payloadUpgrade parse zip UTF8 error", e)
                        allSyncFileSize = 0
                        fileMaps.clear()
                        try {
                            zipCharset = Charset.forName("GBK")
                            ZipFile(projectFile, zipCharset).use { zip ->
                                zip.entries().asSequence().forEach { entry ->
                                    if (entry.isDirectory) {
                                        return@forEach
                                    }
                                    allSyncFileSize += entry.size
                                    fileMaps.put(entry.name, entry)
                                }
                            }
                            null
                        } catch (ex: Exception) {
                            AppLog.e("MainVm", "payloadUpgrade parse zip GBK error", e)
                            ApiCommonResponse(
                                false,
                                null,
                                context.getString(R.string.appUpdateZipFileError)
                            )
                        }

                    }
                }
                if (parseResult != null) {
                    return parseResult
                }
            } else {
                // 不用解压缩，直接使用当前文件
                allSyncFileSize += projectFile.length()
                fileMaps.put(projectFile.name, projectFile)
            }

            // 开始上传、同步
            // 开始上传
            definePayloadSyncStatus("uploading", 0f)

            // 飞行状态不允许升级
            if (baseInfoVM.isFlying.value == true) {
                return ApiCommonResponse(
                    false,
                    null,
                    context.getString(R.string.appUpdatePayloadInvalidFlyStatus)
                )
            }
            // 验证通道是否开启，如果没有开启则等待；超过等待时间返回错误(如果发送消息时错误，也表示通道关闭需要重新连接。连接失败则返回错误)
            val validPipeline = withContext(Dispatchers.IO) {
                pipelineRepository.getValidPipeline()
            }
            if (validPipeline == null) {
                return ApiCommonResponse(
                    false,
                    null,
                    context.getString(R.string.appUpdatePayloadInvalidPipeline)
                )
            }
            // 已同步文件大小
            var syncFileSize = 0L
            // 文件编号
            var fileSerailNum = 0
            for (fileMap in fileMaps) {
                val name = fileMap.key
                val targetFile = fileMap.value
                // 文件大小
                var fileSize = 0L
                if (targetFile is File) {
                    fileSize = targetFile.length()
                } else if (targetFile is ZipEntry) {
                    fileSize = targetFile.size
                }


                // 从数据对象中获取数据传输的offset
//            val readOffset = uploadProgress.getOrDefault(name, 0)
                val readOffset = 0L
                AppLog.d("mainVm", "project has sync ${name} filesize ${fileSize} progress ${readOffset}")
                syncFileSize += readOffset
                if (readOffset == fileSize) {
                    // 表示已经发送完成了
                    definePayloadSyncStatus("uploading", computeProgress(syncFileSize, allSyncFileSize))
                    continue
                }

                // 首先发送消息：开始传递”文件名”，文件偏移量消息
                // 接收负载回应的消息，确认偏移量正确。
                val startSendContentByte =
                    "${name},${readOffset}".toByteArray(Charset.defaultCharset())
                val result = withContext(Dispatchers.IO) {
                    sendReceiveToPayloadV2(
                        ByteBuffer.allocate(4 + startSendContentByte.size)
                            .put(ConstantUtil.PAYLOAD_MSG_CONTROL_HEAD)
                            .putShort(fileSerailNum.toShort())
                            .put(ConstantUtil.PAYLOAD_MSG_CONTROL_TYPE_PAYLOAD_UPDATE)
                            .put(startSendContentByte).array(), dataLimit
                    )
                }
                // 如果偏移量不正确，发送消息：开始传递“文件名”，偏移量0
                if (!result) {
                    if (readOffset == 0L) {
                        // 表示文件发送失败直接返回failure
                        definePayloadSyncStatus(
                            "uploadFailure",
                            computeProgress(syncFileSize, allSyncFileSize)
                        )

                        return ApiCommonResponse(
                            false,
                            null,
                            context.getString(R.string.appUpdateSyncFileError)
                        )
                    }
                    val resetStartSendContentByte =
                        "${name},0".toByteArray(Charset.defaultCharset())
                    val result2 = withContext(Dispatchers.IO) {
                        sendReceiveToPayloadV2(
                            ByteBuffer.allocate(4 + resetStartSendContentByte.size)
                                .put(ConstantUtil.PAYLOAD_MSG_CONTROL_HEAD)
                                .putShort(fileSerailNum.toShort())
                                .put(ConstantUtil.PAYLOAD_MSG_CONTROL_TYPE_PAYLOAD_UPDATE)
                                .put(resetStartSendContentByte).array(),
                            dataLimit
                        )
                    }
                    // 接收负载回应消息
                    if (!result2) {
                        // 报错返回错误
                        definePayloadSyncStatus(
                            "uploadFailure",
                            computeProgress(syncFileSize, allSyncFileSize)
                        )
                        return ApiCommonResponse(
                            false,
                            null,
                            context.getString(R.string.appUpdateSyncFileError)
                        )
                    }
                }
                // 文件流
                val inputStream1: InputStream = withContext(Dispatchers.IO) {
                    when (targetFile) {
                        is ZipEntry -> {
                            ZipFile(projectFile, zipCharset).getInputStream(targetFile)
                        }

                        else -> {
                            (targetFile as File).inputStream()
                        }
                    }
                }
                // 获得inputstream的md5
                val fileMd5Str = checkInputStreamMd5(inputStream1)
                AppLog.d("PayloadDebug", "checkInputStreamMd5 $fileMd5Str")
                val inputStream: InputStream = withContext(Dispatchers.IO) {
                    when (targetFile) {
                        is ZipEntry -> {
                            ZipFile(projectFile, zipCharset).getInputStream(targetFile)
                        }

                        else -> {
                            (targetFile as File).inputStream()
                        }
                    }
                }
                inputStream.use {
                    // 开始上传文件：判断文件读取位置，跳过多少个字节
                    var skipped = inputStream.skip(readOffset)
                    var bytesRead: Int
                    val buffer = ByteArray(dataLimit)
                    var partSerialNum = 1
                    var countBufferOffset = readOffset
                    while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                        // 发送文件分片数据接收响应数据
                        val partResult = withContext(Dispatchers.IO) {
                            var success = false
                            repeat(3) { attempt ->
                                // 此处需要做兼容处理， 如果03.09开始的负载，则header4个字节， 高于03.09的是6个字节
                                if (isNewUpgrade) {
                                    success = sendReceiveToPayloadV2(
                                        ByteBuffer.allocate(6 + bytesRead)
                                            .put(ConstantUtil.PAYLOAD_MSG_FILE_CONTENT_HEAD)
                                            .putShort(partSerialNum.toShort())
                                            .put(ConstantUtil.PAYLOAD_MSG_CONTROL_TYPE_PAYLOAD_UPDATE)
                                            .putShort(bytesRead.toShort())
                                            .put(buffer, 0, bytesRead).array(), dataLimit
                                    )
                                } else {
                                    success = sendReceiveToPayloadV2(
                                        ByteBuffer.allocate(4 + bytesRead)
                                            .put(ConstantUtil.PAYLOAD_MSG_FILE_CONTENT_HEAD)
                                            .putShort(partSerialNum.toShort())
                                            .put(ConstantUtil.PAYLOAD_MSG_CONTROL_TYPE_PAYLOAD_UPDATE)
                                            .put(buffer, 0, bytesRead).array(), dataLimit
                                    )
                                }

                                if (success) {
                                    if (attempt > 0) {
                                        AppLog.i("mainVm", "$partSerialNum repeat ${attempt + 1} num success")
                                    }
                                    return@withContext true
                                } else {
                                    AppLog.i("mainVm", "$partSerialNum repeat ${attempt + 1} num failure, to repeat")
                                    delay(100)
                                }
                            }
                            false
                        }
                        if (partResult) {
                            syncFileSize += bytesRead
                            definePayloadSyncStatus(
                                "uploading",
                                computeProgress(syncFileSize, allSyncFileSize)
                            )
                            countBufferOffset += bytesRead
                            uploadProgress.put(name, countBufferOffset)
                            // 更新数据库
                            projectUpdateDO.uploadProgress = uploadProgress
                            withContext(Dispatchers.IO) {
                                AppLog.i("PayloadDebug", "project sync progress ${name} ${uploadProgress.get(name)}")
                                projectService.updateProgress(projectUpdateDO)
                            }
                        } else {
                            definePayloadSyncStatus(
                                "uploadFailure",
                                computeProgress(syncFileSize, allSyncFileSize)
                            )
                            // 返回错误
                            return ApiCommonResponse(
                                false,
                                null,
                                context.getString(R.string.appUpdateSyncFileError)
                            )
                        }
                        partSerialNum++
                    }
                }

                // 当前位置表示文件上传完成，则请求负载判断文件完整性；如果完整，则发送开始升级的消息
                val fileCheckMsg = "${name},${fileSize},${fileMd5Str}".toByteArray(Charset.defaultCharset())
                val checkResult = withContext(Dispatchers.IO) {
                    sendReceiveToPayloadV2(
                        ByteBuffer.allocate(4 + fileCheckMsg.size)
                            .put(ConstantUtil.PAYLOAD_MSG_FILE_CONTENT_END_HEAD)
                            .putShort(fileSerailNum.toShort())
                            .put(ConstantUtil.PAYLOAD_MSG_CONTROL_TYPE_PAYLOAD_UPDATE)
                            .put(fileCheckMsg).array(), dataLimit
                    )
                }
                // 如果验证文件不成功，则表示需要重新完整上传文件
                if (!checkResult) {
                    syncFileSize -= uploadProgress.getOrDefault(name, 0)
                    definePayloadSyncStatus(
                        "uploadFailure",
                        computeProgress(syncFileSize, allSyncFileSize)
                    )
                    uploadProgress.put(name, 0)
                    projectUpdateDO.uploadProgress = uploadProgress
                    withContext(Dispatchers.IO) {
                        AppLog.i(
                            "mainVm",
                            "project sync check crc failure progress reset ${name} ${
                                uploadProgress.get(name)
                            }"
                        )
                        projectService.updateProgress(projectUpdateDO)
                    }
                    return ApiCommonResponse(
                        false,
                        null,
                        context.getString(R.string.appUpdateSyncFileError)
                    )
                }
                AppLog.i("manVm", "projectFile entry ${name}")
                fileSerailNum++
            }
            // 文件同步完成
            definePayloadSyncStatus("uploaded", 1f)
            // 发送全量升级命令
            val fileCheckMsg = projectVersion.toByteArray(Charset.defaultCharset())

            val upgradeResult = withContext(Dispatchers.IO) {
                sendReceiveToPayloadV2(
                    ByteBuffer.allocate(4 + fileCheckMsg.size)
                        .put(ConstantUtil.PAYLOAD_MSG_CONTROL_UPGRADE_HEAD)
                        .putShort(0.toShort())
                        .put(ConstantUtil.PAYLOAD_MSG_CONTROL_TYPE_PAYLOAD_UPDATE)
                        .put(fileCheckMsg).array(), dataLimit
                )
            }
            if (upgradeResult) {
                definePayloadSyncStatus("upgraded", 1f)
                // 升级成功
                // 升级成功触发飞机重启
                KeyManager.getInstance().performAction(KeyTools.createKey(FlightControllerKey.KeyRebootDevice),
                    object : CompletionCallbackWithParam<EmptyMsg> {
                        override fun onSuccess(p0: EmptyMsg?) {
                            AppLog.d("MainVm", "flight reboot success")
                        }

                        override fun onFailure(p0: IDJIError) {
                            AppLog.d("MainVm", "flight reboot failure $p0")
                        }

                    })
                return ApiCommonResponse(true)
            } else {
                definePayloadSyncStatus("upgradeFailure", 1f)
                // 升级失败，所有上传内容清除。进行重新下载流程
                projectService.removeVersion(projectKey, projectVersion)
                return ApiCommonResponse(
                    false,
                    null,
                    context.getString(R.string.appUpdatePayloadUpgradeError)
                )
            }
        } catch(e:Exception) {
            return ApiCommonResponse(
                false,
                null,
                context.getString(R.string.appUpdatePayloadUpgradeError)
            )
        } finally {
            // 解锁mop
            if(hasLock) {
                pipelineRepository.unlockMop()
            }
            // 关闭媒体库
            MediaManager.getInstance().disable(object: CommonCallbacks.CompletionCallback {
                override fun onSuccess() {
                }

                override fun onFailure(p0: IDJIError) {
                }
            })
        }
    }

    /**
     * 对文件流进行md5加密
     */
    suspend fun checkInputStreamMd5(inputStream: InputStream):String {
        return withContext(Dispatchers.IO) {
            try {
                inputStream.use{
                    val md = MessageDigest.getInstance("MD5")
                    val buffer = ByteArray(8192)
                    var bytesRead: Int
                    while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                        md.update(buffer, 0, bytesRead)
                    }
                    val digest = md.digest()
                    digest.joinToString("") { "%02x".format(it) }
                }
            } catch (e:Exception) {
                AppLog.e("mainVm", "checkInputStreamMd5 error", e)
                ""
            }

        }
    }

    /**
     * 验证工程版本，是否已下载
     */
    fun checkPayloadUpdateLocal(projectVersion: String) {
        viewModelScope.launch {
            val projectUpdateDO = withContext(Dispatchers.IO) {
                projectService.getVersion(ConstantUtil.PROJECT_KEY_CH4_V2, projectVersion)
            }
            if (projectUpdateDO?.handleState != null && projectUpdateDO.handleState != 0 && projectUpdateDO?.packageSize!! > 0) {
                // 已下载
                payloadVersionDownloaded.postValue(true)
            } else {
                // 未下载
                payloadVersionDownloaded.postValue(false)
            }
        }
    }

    suspend fun downloadProjectPackage(context: Context, projectKey: String, projectVersion: String) {
        val externalFilesDir = context.getExternalFilesDir(null)
        // 临时目录
        val projectPackageDir = File(externalFilesDir, ConstantUtil.PROJECT_PACKAGE_DIR)
        if (!projectPackageDir.exists()) {
            projectPackageDir.mkdirs()
        }
        val projectFile = File(projectPackageDir, projectKey + "_" + projectVersion)

        // 进度同步
        RetrofitClient.progressData = {
            viewModelScope.launch {
                payloadDownloadProgress.postValue(
                    BigDecimal(it).divide(
                        BigDecimal(100),
                        2,
                        RoundingMode.HALF_DOWN
                    ).toFloat()
                )
            }
        }
        // 开始下载
        viewModelScope.launch {
            payloadIsDownloading.postValue(true)
        }
        if (!deviceAccessTokenCoordinator.ensureValidToken()) {
            AppLog.w("projectDownload", "project package download skipped: device access token unavailable")
            payloadIsDownloading.postValue(false)
            payloadDownloadProgress.postValue(0f)
            return
        }
        val packageUrl = payloadUpdateUrl.value
        if (packageUrl.isNullOrBlank()) {
            AppLog.w("projectDownload", "project package download skipped: package URL unavailable")
            payloadIsDownloading.postValue(false)
            payloadDownloadProgress.postValue(0f)
            return
        }
        val call = RetrofitClient.getProjectDownloadApi().appGet(packageUrl)
        call.enqueue(object : Callback<ResponseBody> {
            override fun onResponse(call: Call<ResponseBody>, response: Response<ResponseBody>) {
                if (response.isSuccessful) {
                    // 使用协程来异步保存文件，避免阻塞UI线程
                    val contentLength = response.headers().get("Content-Length")
                    AppLog.i(
                        "projectDownload",
                        "responseAppGet  header responseLength ${contentLength} "
                    )

                    CoroutineScope(Dispatchers.IO).launch {
                        response.body()?.let { responseBody ->

                            try {
                                // 指定文件输出位置和名称
                                var inputStream: InputStream? = null
                                var outputStream: OutputStream? = null
                                try {
                                    // 获取响应体的输入流
                                    inputStream = responseBody.byteStream()
                                    // 创建文件输出流
                                    outputStream = FileOutputStream(projectFile)
                                    // 缓冲区
                                    val buffer = ByteArray(4096)
                                    var read: Int
                                    // 读取输入流并写入文件
                                    while (inputStream.read(buffer).also { read = it } != -1) {
                                        outputStream.write(buffer, 0, read)
                                    }
                                    outputStream.flush()
                                    // 文件下载完成
                                } catch (e: IOException) {
                                    e.printStackTrace()
                                } finally {
                                    inputStream?.close()
                                    outputStream?.close()
                                }
                                AppLog.i(
                                    "projectDownload",
                                    "responseAppGet  fileLength ${projectFile.length()} " +
                                            "responseLength ${responseBody.contentLength()} "
                                )
                                viewModelScope.launch {
                                    payloadIsDownloading.postValue(false)
                                }
                                if (responseBody.contentLength() > 0) {
                                    payloadVersionDownloaded.postValue(true)
                                    // 检查当前文件是否是压缩包zip格式，如果是则解压缩后再上传；不是则直接上传服务端
                                    var isZipFile = try {
                                        ZipInputStream(FileInputStream(projectFile)).use { zis ->
                                            zis.nextEntry != null
                                        }
                                    }catch (e:Exception) {
                                        false
                                    }
                                    // 写入数据库保存工程下载信息
                                    viewModelScope.launch(Dispatchers.IO) {
                                        projectService.saveInitProject(
                                            ProjectUpdateDO(
                                                null,
                                                projectKey,
                                                projectVersion,
                                                projectFile.absolutePath,
                                                projectFile.length(),
                                                if(isZipFile) 2 else 1,
                                                2,
                                                mutableMapOf()
                                            )
                                        )
                                    }
                                }

                            } catch (e: IOException) {
                                e.printStackTrace()
                            }
                        }
                    }
                } else {
                    AppLog.w("projectDownload", "project package download failed httpCode=${response.code()}")
                    payloadIsDownloading.postValue(false)
                    payloadDownloadProgress.postValue(0f)
                }
            }

            override fun onFailure(call: Call<ResponseBody>, t: Throwable) {
                AppLog.w("projectDownload", "project package download request failed: ${t.message}")
                payloadIsDownloading.postValue(false)
                payloadDownloadProgress.postValue(0f)
            }
        })
    }

    /**
     * 计算文件测CRC32校验值，用于验证文件完整性；
     * c语言实现逻辑
     *
     * 1.生成CRC32查找表
     * #include <stdint.h>
     *
     * #define POLYNOMIAL 0xEDB88320
     * #define TABLE_SIZE 256
     *
     * uint32_t crc32_table[TABLE_SIZE];
     *
     * void generate_crc32_table() {
     *     for (uint32_t i = 0; i < TABLE_SIZE; ++i) {
     *         uint32_t crc = i;
     *         for (uint32_t j = 0; j < 8; ++j) {
     *             if (crc & 1)
     *                 crc = (crc >> 1) ^ POLYNOMIAL;
     *             else
     *                 crc >>= 1;
     *         }
     *         crc32_table[i] = crc;
     *     }
     * }
     *
     * 2.计算CRC32校验和
     * #include <stdio.h>
     * #include <stdint.h>
     * #include <stddef.h>
     *
     * uint32_t calculate_crc32(const void *data, size_t length) {
     *     const uint8_t *byte_data = (const uint8_t *)data;
     *     uint32_t crc = 0xFFFFFFFF;
     *
     *     for (size_t i = 0; i < length; ++i) {
     *         uint8_t byte = byte_data[i];
     *         crc = (crc >> 8) ^ crc32_table[(crc ^ byte) & 0xFF];
     *     }
     *
     *     return crc ^ 0xFFFFFFFF;
     * }
     * 3.读取文件并计算CRC32
     * #include <stdio.h>
     * #include <stdint.h>
     * #include <stdlib.h>
     *
     * uint32_t calculate_file_crc32(const char *file_path) {
     *     FILE *file = fopen(file_path, "rb");
     *     if (!file) {
     *         perror("Failed to open file");
     *         return 0;
     *     }
     *
     *     uint8_t buffer[1024];
     *     size_t bytesRead;
     *     uint32_t crc = 0xFFFFFFFF;
     *
     *     while ((bytesRead = fread(buffer, 1, sizeof(buffer), file)) > 0) {
     *         for (size_t i = 0; i < bytesRead; ++i) {
     *             crc = (crc >> 8) ^ crc32_table[(crc ^ buffer[i]) & 0xFF];
     *         }
     *     }
     *
     *     crc ^= 0xFFFFFFFF;
     *     fclose(file);
     *
     *     return crc;
     * }
     *
     * int main() {
     *     generate_crc32_table();
     *
     *     const char *file_path = "path/to/your/file.txt";
     *     uint32_t crc = calculate_file_crc32(file_path);
     *     printf("CRC32: %08X\n", crc);
     *
     *     return 0;
     * }
     */
    fun calculateFileCRC32(file: File, bufferSize: Int): Long {
        val crc32 = CRC32()
        FileInputStream(file).use { fis ->
            val buffer = ByteArray(bufferSize)
            var bytesRead: Int
            while (fis.read(buffer).also { bytesRead = it } != -1) {
                crc32.update(buffer, 0, bytesRead)
            }
        }
        return crc32.value
    }


    fun getAppAndInstall(context: Context) {
        val externalFilesDir = context.getExternalFilesDir(null)
        val fileName = appName.value!! + ".apk"

        val file = File(externalFilesDir, fileName)

        mainActivity.appGet(appUpdateUrl.value!!, file.absolutePath, context)
    }

    //    fun changeLanguage(context:Context) {
//        var context:Context? = null
//        if (mainActivity.resources.configuration.locales[0] == Locale.ENGLISH) {
//            Locale.setDefault(Locale.SIMPLIFIED_CHINESE)
//            // 切换中文
//            SharedPreferencesManager.setStringData("user_language", "zh")
//            mainActivity.resources.configuration.setLocale(Locale.SIMPLIFIED_CHINESE)
////            mainActivity.resources.configuration.setLocale(Locale.SIMPLIFIED_CHINESE)
//            context = mainActivity.createConfigurationContext(mainActivity.resources.configuration)
////            mainActivity.createConfigurationContext(mainActivity.resources.configuration)
////            val config = mainActivity.resources.configuration
////            config.setLocale(Locale.SIMPLIFIED_CHINESE)
////            context = mainActivity.createConfigurationContext(config)
////            mainActivity.resources.configuration.setLocale(Locale.SIMPLIFIED_CHINESE)
////            context.resources.configuration.setLocale(Locale.SIMPLIFIED_CHINESE)
//        } else {
//            // 切换英文
//            Locale.setDefault(Locale.ENGLISH)
//            SharedPreferencesManager.setStringData("user_language", "en")
//            mainActivity.resources.configuration.setLocale(Locale.ENGLISH)
////            mainActivity.resources.configuration.setLocale(Locale.SIMPLIFIED_CHINESE)
//            context = mainActivity.createConfigurationContext(mainActivity.resources.configuration)
////            Locale.setDefault(Locale.ENGLISH)
////            val config = mainActivity.resources.configuration
////            config.setLocale(Locale.ENGLISH)
////            context = mainActivity.createConfigurationContext(config)
//        }
//        (context as Activity).recreate()
////        mainActivity.recreate()
////        mainActivity.recreate()
////        (context as Activity).recreate()
////        mainActivity.recreate()
////        if (mainActivity.resources.configuration.locales[0] == Locale.ENGLISH) {
////            // 切换中文
////            SharedPreferencesManager.setStringData("user_language", "zh")
////            Locale.setDefault(Locale.SIMPLIFIED_CHINESE)
////            mainActivity.resources.configuration.setLocale(Locale.SIMPLIFIED_CHINESE)
////            context.resources.configuration.setLocale(Locale.SIMPLIFIED_CHINESE)
////        } else {
////            // 切换英文
////            SharedPreferencesManager.setStringData("user_language", "en")
////            Locale.setDefault(Locale.ENGLISH)
////            mainActivity.resources.configuration.setLocale(Locale.ENGLISH)
////            context.resources.configuration.setLocale(Locale.ENGLISH)
////        }
////        (context as Activity).recreate()
////        mainActivity.recreate()
//    }
    fun checkPayloadResponseMsg(resData: ByteArray): Boolean {
        // 控制头：1字节
        val controlTag = resData.get(0)

        val checkRange = byteArrayOf(
            ConstantUtil.PAYLOAD_MSG_CONTROL_HEAD,
            ConstantUtil.PAYLOAD_MSG_FILE_CONTENT_HEAD,
            ConstantUtil.PAYLOAD_MSG_FILE_CONTENT_END_HEAD,
            ConstantUtil.PAYLOAD_MSG_CONTROL_UPGRADE_HEAD
        )
        return checkRange.contains(controlTag)
    }

//    fun handlePayloadResponse(resData: ByteArray) {
//        mainActivity.payloadInfoVm.payloadUpdateCallBack = resData
//    }

    /**
     * 通过componentIndexType获得payloadlist序号
     */
//    fun getComponentListKey(componentIndexType: ComponentIndexType):Int? {
//        return  when (componentIndexType) {
//            ComponentIndexType.LEFT_OR_MAIN -> 0
//            ComponentIndexType.RIGHT -> 1
//            ComponentIndexType.UP -> 2
//            ComponentIndexType.UP_TYPE_C -> 3
//            else -> null
//        }
//    }

//    fun getComponentIndex(componentIndexType: ComponentIndexType?):PayloadDTO? {
//        return componentIndexType?.let { getComponentListKey(it)?.let { payloadList.value?.getOrNull(it) } }
//    }

    /**
     * 验证是否h20
     */
    fun checkIsH20(payloadDTO: PayloadDTO?):Boolean {
        return listOf(CameraType.ZENMUSE_H20,CameraType.ZENMUSE_H20T,CameraType.ZENMUSE_H20N ).contains(payloadDTO?.cameraType)
    }


//    private var logFos: FileOutputStream? = null
//    private var logWriter: OutputStreamWriter? = null
//    private var logFlushJob: Job? = null
//    fun recordLog(message:String) {
//        CoroutineScope(Dispatchers.IO).launch {
//            try {
//                // 当前时间
//                val calendar = Calendar.getInstance()
//                val formatterDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
//                val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
//                // 获得当前日志文件对象
//                if (logWriter == null) {
//                    val externalFilesDir = mainActivity.getExternalFilesDir(null)
//                    val projectPackageDir = File(externalFilesDir, ConstantUtil.DEVICE_LOG_DIR)
//                    if (!projectPackageDir.exists()) {
//                        projectPackageDir.mkdirs()
//                    }
//                    val logFile = File(projectPackageDir, formatterDate.format(calendar.time)+".log")
//                    logFos = FileOutputStream(logFile, true)
//                    logWriter = OutputStreamWriter(logFos!!)
//                }
//                logWriter?.write("${formatter.format(calendar.time)} $message\n")
//                logFlushJob?.cancel()
//                logFlushJob = launch{
//                    delay(5000)
//                    logWriter?.flush()
//                }
//            } catch (e:Exception) {
//                AppLog.w("MainVm", "recordLog error", e)
//            }
//        }
//
//    }

//    /**
//     * 验证通道是否开启,如果开启直接返回；如果没有开启则直接进行通道连接，如果通道连接成功返回true,连接失败返回false
//     */
//    suspend fun checkPipelineStatusAndConnect():Pipeline? {
//        if (payloadPipeline.value != null && payloadPipeline.value?.pipelineState == PipelineState.CONNECTED) {
//            // 验证连接是否存在
//            return payloadPipeline.value
//        }
//        // 没有激活管道连接
//        // 获得管道数据，判断是否有对应的管道连接
//        var pipeline = PipelineManager.getInstance().pipelines.get(ConstantUtil.CH4_PAYLOAD_PIPELINE_ID)
//        if (pipeline != null && pipeline.pipelineState == PipelineState.CONNECTED) {
//            viewModelScope.launch(Dispatchers.Main) {
//                payloadPipeline.value = pipeline
//            }
//
//            return payloadPipeline.value
//        }
//
//        val listenerObj= object: PipelineConnectionListener {
//            override fun onPipelineConnectionUpdate(pipelineMap: MutableMap<Int, Pipeline>?) {
//                AppLog.i("pipelineManager", "pipelineMap $pipelineMap")
//                var pipeline = pipelineMap?.get(ConstantUtil.CH4_PAYLOAD_PIPELINE_ID)
//                if (pipeline != null && pipeline.pipelineState == PipelineState.CONNECTED) {
//                    viewModelScope.launch(Dispatchers.Main) {
//                        payloadPipeline.value = pipeline
//                    }
//                }
//            }
//        }
//        PipelineManager.getInstance().addPipelineConnectionListener(listenerObj)
//        // 建立管道连接
//        val resulConnect = PipelineManager.getInstance().connectPipeline(ConstantUtil.CH4_PAYLOAD_PIPELINE_ID,
//            PipelineDeviceType.PAYLOAD, TransmissionControlType.STABLE)
//       AppLog.d("PipelineConnect", "pipeline connect result $resulConnect")
//
//        // 建立管道连接
//        val resulConnect2 = PipelineManager.getInstance().connectPipeline(ConstantUtil.CH4_PAYLOAD_PIPELINE_ID,
//            PipelineDeviceType.PAYLOAD, TransmissionControlType.UNRELIABLE)
//       AppLog.d("PipelineConnect", "pipeline connect2 result $resulConnect2")
//
//        // 循环十秒 每1秒检测连接是否建立；如果建立返回成功，如果没有返回失败
//        var result:Pipeline? = null
//        viewModelScope.launch(Dispatchers.IO) {
//            var elapsedSecond = 0
//            while(result == null && elapsedSecond < 10000) {
//                delay(500)
//                elapsedSecond+=500
//                if (payloadPipeline.value != null && payloadPipeline.value?.pipelineState == PipelineState.CONNECTED) {
//                    result = payloadPipeline.value
//                }
//            }
//        }.join()
//        return result
//    }


    /**
     * 触发地图绘制
     */
    fun triggerMapDrawV2(payloadDataCh4: Ch4PayloadJsonDTO) {
//       AppLog.d("PayloadInfoVmMap", "triggerMapDraw start  mapDataStatus: ${mapDataStatus.value}")
        // 如果是查看历史模式 or 航线编辑模式，则不绘制
        viewModelScope.launch(Dispatchers.IO) {


            if (mapDataStatus.value != 1 || MapUtils.mapUseStatus == 1) {
                return@launch
            }
            // 获得版本号
            val version = payloadDataCh4.baseList.get(0)
            // 获得记录id
            val orderId = payloadDataCh4.baseList.get(1).toInt()
            // 判断版本号是否一致，如果不一致则清空数据
            if (version != mapDataObj?.versionKey) {
                MapUtils.clearDrawTilesMap()
//                MapUtils.drawTilesMap.clear()
                mapDataObj = LocalMetharenHistoryDO(
                    dataId = "device",
                    versionKey = version,
                    lastOrderId = orderId
                )
                var hasHistory = false
                // 查询数据库版本列表数据
                runBlocking {
                    AppLog.d("PayloadInfoVmMap", "start handle history")
                    val dbDatas = mutableListOf<LocalMetharenDO>()
                    dbDatas.addAll(
                        payloadInfoVm.adjustDbData(
                            payloadService.historyInfoList(
                                "device", version ?: "",
                                null, 1, 20000
                            )
                        )
                    )

                    dbDatas.add(payloadInfoVm.rePositionData(payloadService.parseToLocalMethaneV2(payloadDataCh4)))
                    addMapData(dbDatas)
//                mainActivity.mainVm.mapDataList.addAll(dbDatas)

                    if (dbDatas.isNotEmpty()) {
                        // 绘制历史（内部有逻辑判断绘制)
                        drawHistoryToMap(
                            mainActivity.mainVm.mapDataObj,
                            dbDatas,
                            mainActivity,
                            flightRepository,
                            payloadRepository,
                            mainActivity.mainVm.mapDataStatus.value == 1
                        )
                        // 有历史记录不向下执行
                        hasHistory = true
                    }
                    AppLog.d("PayloadInfoVmMap", "end handle history")
                }
                if (hasHistory) {
                    return@launch
                }
            }
            // 经纬度
            val lat = payloadDataCh4.baseList.getOrNull(3)?.toDoubleOrNull()
            val lon = payloadDataCh4.baseList.getOrNull(2)?.toDoubleOrNull()
            // A detection without a location still counts; its null map point skips tile drawing.
            if (payloadDataCh4.alarmPositionSource != Ch4PayloadJsonDTO.UNAVAILABLE_POSITION &&
                (lat == null || lon == null || (lon == 0.0 && lat == 0.0))) {
                return@launch
            }

            payloadInfoVm.rePositionDataV2(payloadDataCh4)

//            AppLog.d("PayloadInfoVmMap", "start handle drawtile")
            // 判断绘制图块数据
            if (mainActivity.mainVm.mapDataStatus.value == 1 || mainActivity.mainVm.mapConfMap.getOrDefault(
                    ConstantUtil.MAP_CONF_SHOW_DATA_BLOCK,
                    false
                )
            ) {
                triggerDrawTileV2(payloadDataCh4)
            }
//            AppLog.i("PayloadInfoVmMap", "end handle drawtile")
            val ch4Max = payloadDataCh4.ch4.max();
//            AppLog.i("PayloadInfoVmMap", "start handle drawheatmap")
//        // 判断绘制热力图
//        drawHeatMapAdd(mainActivity.mainVm.mapDataList, DJILatLng(payloadDataCh4.lat!!.toDouble(), payloadDataCh4.lon!!.toDouble()), ch4Max.toDouble())
//        AppLog.i("PayloadInfoVmMap", "end handle drawheatmap")
        }
    }

    /**
     * 触发绘制地图图块
     * 修改时间：20250624
     * 修改内容： 支持非告警图块的绘制：甲烷浓度=0  isAlarm = false时 表示非告警记录
     */
    private fun triggerDrawTileV2(payloadDataCh4: Ch4PayloadJsonDTO) {
        if (payloadDataCh4.isAlarm) {
            flightRepository.increaseFlightInfoCount("Alarms")
//            flightRepository.setFlightInfo("Alarms", (payloadInfoVm.flightInfoMap.value.getOrDefault("Alarms","0").toInt()+1).toString())
//            payloadInfoVm.addFlightInfo("Alarms", (payloadInfoVm.flightInfoMap.getOrDefault("Alarms","0").toInt()+1).toString())
        }
        // 飞机位置
        val mapLat = payloadDataCh4.mapLat
        val mapLon = payloadDataCh4.mapLon
        if (mapLat == null || mapLon == null) {
            return
        }

        var waitDrawTile:MapTileDTO?=null
        // 判断是否有第一个中心点，如果没有当前点为第一个中心点；图块按中心点坐标唯一
        if (MapUtils.startDrawPosition == null) {
            val oneMax = payloadDataCh4.cleanCh4.max();
            val oneLi = payloadDataCh4.cleanCd.get(payloadDataCh4.cleanCh4.indexOf(oneMax))
            MapUtils.startDrawPosition = MapTileDTO(String.format(Locale.US,"%.6f",mapLat.toDouble()).toDouble(),
                String.format(Locale.US,"%.6f",mapLon.toDouble()).toDouble(),
                oneMax.toFloat(),
                oneLi.toFloat(),
                payloadDataCh4.cleanCh4.map{it.toFloat()}.toMutableList(),
                payloadDataCh4.cleanCd.map{it.toFloat()}.toMutableList()
            )
            waitDrawTile = MapUtils.startDrawPosition!!.copy()
            AppLog.i("PayloadInfoVmMap", "triggerDrawTile start Position ${waitDrawTile}")
        } else {
//            AppLog.i("PayloadInfoVmMap", "clean data $payloadDataCh4")

            val oneMax = payloadDataCh4.cleanCh4.max();
            val oneLi = payloadDataCh4.cleanCd.get(payloadDataCh4.cleanCh4.indexOf(oneMax))
            // 计算中心点距离，判断是否是新的数据点
            val newCenterPosition = GeoUtils.computeCenterGeo(
                GeoLngLatDTO(MapUtils.startDrawPosition!!.lng, MapUtils.startDrawPosition!!.lat),
                GeoLngLatDTO(mapLon!!.toDouble(), mapLat!!.toDouble()),
                MapUtils.getDataBlockWidth()
            )
            waitDrawTile = MapTileDTO(newCenterPosition.lat,
                newCenterPosition.lng,
                oneMax.toFloat(),
                oneLi.toFloat(),
                payloadDataCh4.cleanCh4.map{it.toFloat()}.toMutableList(),
                payloadDataCh4.cleanCd.map{it.toFloat()}.toMutableList()
            )
        }
        // 如果有第一个中心点，则计算他们之间的经度距离、纬度距离，判断是否绘制新的图块。并定义新图快的中心点
        val uniqKey = "${waitDrawTile.lat},${waitDrawTile.lng}"
        var sourceData = MapUtils.drawTilesMap.get(uniqKey)
        if (waitDrawTile.ch4 <= 0) {
            return
        }
        if (sourceData == null) {
            //创建图块
            sourceData = waitDrawTile
            viewModelScope.launch{
                MapUtils.putDrawTilesMap(uniqKey, waitDrawTile)
            }
//            MapUtils.drawTilesMap.put(uniqKey, waitDrawTile)
            if (payloadDataCh4.isAlarm) {
                flightRepository.increaseFlightInfoCount("AlarmArea")
//                flightRepository.setFlightInfo("AlarmArea", (payloadInfoVm.flightInfoMap.value.getOrDefault("AlarmArea","0").toInt()+1).toString())
//                payloadInfoVm.addFlightInfo("AlarmArea", (payloadInfoVm.flightInfoMap.getOrDefault("AlarmArea","0").toInt()+1).toString())
            }
        } else {
            // 更新数据并绘制图块
            sourceData.ch4 = waitDrawTile.ch4
            sourceData.li = waitDrawTile.li
//            if (sourceData.ch4 < waitDrawTile.ch4) {
//                sourceData.ch4 = waitDrawTile.ch4
//                sourceData.li = waitDrawTile.li
//            }
            sourceData.ch4List.addAll(waitDrawTile.ch4List)
            sourceData.liList.addAll(waitDrawTile.liList)
        }
        // 绘制图块
        drawAlarmTile(sourceData, true, payloadInfoVm)
    }

    /**
     * 通道操作
     */
    fun pipelineWrite(data: ByteArray): DataResult? = runBlocking{
        pipelineRepository.writeData(data)
    }

    /**
     * 通道操作
     */
    fun pipelineRead(): ByteArray? = runBlocking {
        pipelineRepository.readData()
    }

    fun isUnreliablePipeline():Boolean = runBlocking {
        pipelineRepository.getValidPipeline()?.let{
            it.pipelineState == PipelineState.CONNECTED && it.transmissionControlType == TransmissionControlType.UNRELIABLE
        } ?: false
    }

    fun getUavInfo(): UavInfoDTO {
        return flightRepository.uavInfo.value
    }

    /**
     * 获得不通负载对应的负载位置名称（中英文切换）
     */
    fun getPayloadIndexName(componentIndexType: ComponentIndexType):Int {
        return when(componentIndexType) {
            ComponentIndexType.FPV -> R.string.payloadIndexNameFpv
            ComponentIndexType.LEFT_OR_MAIN -> R.string.payloadIndexNameLeft
            ComponentIndexType.RIGHT -> R.string.payloadIndexNameRight
            ComponentIndexType.UP -> R.string.payloadIndexNameUp
            ComponentIndexType.INDEX_3 -> R.string.payloadIndexNameIndex3
            ComponentIndexType.UP_TYPE_C -> R.string.payloadIndexNameUpTypeC
            ComponentIndexType.UP_TYPE_C_EXT_ONE -> R.string.payloadIndexNameUpTypeCExtOne
            ComponentIndexType.INDEX_6 -> R.string.payloadIndexNameIndex6
            ComponentIndexType.INDEX_8 -> R.string.payloadIndexNameIndex8
            ComponentIndexType.INDEX_9 -> R.string.payloadIndexNameIndex9
            ComponentIndexType.INDEX_10 -> R.string.payloadIndexNameIndex10
            ComponentIndexType.INDEX_11 -> R.string.payloadIndexNameIndex11
            ComponentIndexType.INDEX_12 -> R.string.payloadIndexNameIndex12
            ComponentIndexType.AGGREGATION -> R.string.payloadIndexNameAggregation
            ComponentIndexType.VISION_ASSIST -> R.string.payloadIndexNameVisionAssist
            ComponentIndexType.PORT_1 -> R.string.payloadIndexNamePort1
            ComponentIndexType.PORT_2 -> R.string.payloadIndexNamePort2
            ComponentIndexType.PORT_3 -> R.string.payloadIndexNamePort3
            ComponentIndexType.PORT_4 -> R.string.payloadIndexNamePort4
            ComponentIndexType.PORT_5 -> R.string.payloadIndexNamePort5
            ComponentIndexType.PORT_6 -> R.string.payloadIndexNamePort6
            ComponentIndexType.PORT_7 -> R.string.payloadIndexNamePort7
            ComponentIndexType.PORT_8 -> R.string.payloadIndexNamePort8
            ComponentIndexType.UNKNOWN -> R.string.payloadIndexNameUnknow
            else -> R.string.payloadIndexNameLeft
        }
    }
}
