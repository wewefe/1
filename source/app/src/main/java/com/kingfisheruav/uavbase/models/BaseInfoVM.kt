package com.kingfisheruav.uavbase.models

import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kingfisheruav.uavbase.db.entity.WaypointRecordDO
import com.kingfisheruav.uavbase.models.dto.PayloadDTO
import com.kingfisheruav.uavbase.repository.FlightRepository
import com.kingfisheruav.uavbase.repository.PayloadRepository
import com.kingfisheruav.uavbase.services.MqttManager
import com.kingfisheruav.uavbase.services.MsdkRepository
import com.kingfisheruav.uavbase.services.WaypointRecordService
import com.kingfisheruav.uavbase.utils.AppLog
import dagger.hilt.android.lifecycle.HiltViewModel
import dji.sdk.keyvalue.key.KeyTools
import dji.sdk.keyvalue.key.RemoteControllerKey
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.sdk.keyvalue.value.product.ProductType
import dji.sdk.keyvalue.value.remotecontroller.RemoteControllerType
import dji.v5.common.callback.CommonCallbacks.CompletionCallback
import dji.v5.common.error.IDJIError
import dji.v5.manager.KeyManager
import dji.v5.manager.datacenter.livestream.LiveStreamStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import javax.inject.Inject

//class BaseInfoVmFactory(
//    private val application: ZkApplication,
//    private val mqttManager: MqttManager,
//    private val waypointRecordService: WaypointRecordService,
//): ViewModelProvider.Factory{
//    override fun <T : ViewModel> create(modelClass: Class<T>): T {
//        if (modelClass.isAssignableFrom(BaseInfoVM::class.java)) {
//            return BaseInfoVM(application, mqttManager,waypointRecordService) as T
//        }
//        throw IllegalArgumentException("Unknown ViewModel class")
//    }
//}

/**
 * Application级别的ViewModel
 */
@HiltViewModel
class BaseInfoVM @Inject constructor(
    private val mqttManager: MqttManager,
    private val waypointRecordService:WaypointRecordService,
    private val msdkRepository: MsdkRepository,
    private val flightRepository: FlightRepository,
    private val payloadRepository: PayloadRepository,
):ViewModel() {
//class BaseInfoVM(application:Application, private val mqttManager: MqttManager,private val waypointRecordService:WaypointRecordService): AndroidViewModel(application){

//    private val app by lazy { getApplication<ZkApplication>() }
    /**
//     * 飞行数据监听器
//     */
//    val flightStateFlowModel = FlightStateFlowModel()

    // 无人机上线初始化，是否已执行
    var flightConnectionInitDOState:Boolean = false

//    // 负载角度调整中
//    private var gimbalAdjusting = false

//    // 传递的viewmodel对象
//    var waypointMissionVm:WaypointMissionVm? = null

//    var mainVm:MainVm? = null

    // 同步消息到负载的状态：如果设备重连则充值这个状态
    var syncStateToPayload:Boolean = false
    var gimbalControllSetState:Boolean = false

//    /**
//     * 甲烷设备的psdk版本号：通过串口传输过来；如果飞机重连则充值这个版本号 = null
//     */
//    var ch4PayloadVersionFromSerialPort:String? = null

//    // 临时保存的ch4负载版本号
//    val payloadVersionMap = mutableMapOf<ComponentIndexType, String>()



//    // 远程处理服务
//    lateinit var uavProductHandleService:UavProductHandleService

//    /**
//     * 负载监听消息：最后一次消息和时间
//     */
//    var payloadMsgLastReceiveData:ByteArray? = null
//    var payloadMsgLastReceiveTime:Long? =null

    /**
     * 遥控器类型
     */
    val rcType = mutableStateOf<RemoteControllerType?>(null)
//    fun updateRcType(remoteControllerType: RemoteControllerType?) {
//        viewModelScope.launch {
//            rcType.value = remoteControllerType
//        }
//    }

    /**
     * msdk注册状态：true 可以调用msdk， false所有操作都不可行
     */
    val registerStatus = mutableStateOf(false)
//    fun updateRegisterStatus(status: Boolean) {
//        viewModelScope.launch {
//            registerStatus.value = status
//        }
//    }

    // msdk版本
    val msdkVersion = mutableStateOf<String?>(null)
//    fun updateMsdkVersion(data: String?) {
//        viewModelScope.launch {
//            msdkVersion.value = data
//        }
//    }

//    /**
//     * 硬件连接状态：没有确定连接状态使用场景
//     */
//    val productConnection = mutableStateOf(false)
//    fun updateProductConnection(data:Boolean) {
//        viewModelScope.launch {
//            productConnection.value = data
//        }
//    }

    /**
     * 无人机类型:判断无人机连接状态
     */
    val productType = mutableStateOf(ProductType.UNKNOWN)
//    fun updateProductType(data:ProductType) {
//        viewModelScope.launch {
//            productType.value = data
//        }
//    }

    /**
     * 飞控连接状态：判断飞机是否已连接
     */
    val flightConnection = mutableStateOf(false)
//    fun updateFlightConnection(data:Boolean) {
//        viewModelScope.launch {
//            flightConnection.value = data
//            if(!data) {
//                // 飞机离线后的操作
//                flightDisconnectDO()
//            } else {
//                // 飞机连接后的操作
//                flightConnectInitDO()
//            }
//        }
//    }

    /**
     * 无人机负载列表（无人机连接后，监听得到的数据）
     */
    val payloadMap = mutableStateMapOf<ComponentIndexType, PayloadDTO>()
//    // payloadMapChangeState 监听payloadMap的变化，触发后续逻辑
//    val payloadMapChangeState = mutableStateOf(false)
//    fun checkAndSetPayloadMap(key:ComponentIndexType, defaultDTO:PayloadDTO, payloadBasicInfo:PayloadBasicInfo) {
//        viewModelScope.launch {
//            try {
//                val transJson = GsonSingleton.gson.toJson(payloadMap.getOrDefault(key, defaultDTO))
//                val newPayloadDTO = GsonSingleton.gson.fromJson(transJson, PayloadDTO::class.java)
//                // 判断如果信息相同则返回
////                if (newPayloadDTO.productName == payloadBasicInfo.payloadProductName
////                    ) {
////                    // 如果名称 想通
////                    newPayloadDTO.payloadBasicInfo = payloadBasicInfo
////                    newPayloadDTO.isReady = true;
////                    setPayloadMap(key, newPayloadDTO)
////                    return@launch
////                }
//                if (newPayloadDTO.productName != payloadBasicInfo.payloadProductName) {
//                    newPayloadDTO.productName = payloadBasicInfo.payloadProductName ?: ""
//                }
//
//                newPayloadDTO.payloadBasicInfo = payloadBasicInfo
////                newPayloadDTO.isReady = payloadBasicInfo.isConnected
//                // 默认如果接收到负载数据，则直接定义isReady=true
//                newPayloadDTO.isReady = true;
//                setPayloadMap(key, newPayloadDTO)
//            } catch (e:Exception) {
//                CrashReport.postCatchedException(e)
//            }
//
//        }
//    }
//
//    fun payloadVersionSetPayloadMap(key:ComponentIndexType, defaultDTO:PayloadDTO, payloadVersion:String) {
//        viewModelScope.launch {
//            try{
//                val transJson = GsonSingleton.gson.toJson(payloadMap.getOrDefault(key, defaultDTO))
//                val newPayloadDTO = GsonSingleton.gson.fromJson(transJson, PayloadDTO::class.java)
//                newPayloadDTO.payloadVersion=payloadVersion
//                setPayloadMap(key, newPayloadDTO)
//            } catch (e:Exception) {
//                CrashReport.postCatchedException(e)
//            }
//        }
//    }
//
//    private var gimbalModelSetPayloadMapJob: Job? = null
//    fun gimbalModelSetPayloadMap(key:ComponentIndexType, defaultDTO:PayloadDTO, gimbalModel:GimbalMode?) {
//        gimbalModelSetPayloadMapJob?.cancel()
//
//        gimbalModelSetPayloadMapJob = viewModelScope.launch {
//            delay(300)
//            try {
//                val transJson = GsonSingleton.gson.toJson(payloadMap.getOrDefault(key, defaultDTO))
//                val newPayloadDTO = GsonSingleton.gson.fromJson(transJson, PayloadDTO::class.java)
//                newPayloadDTO.gimbalMode=gimbalModel
//                setPayloadMap(key, newPayloadDTO)
//            } catch (e:Exception) {
//                CrashReport.postCatchedException(e)
//            }
//        }
//    }
//
//    fun gimbalStatusSetPayloadMap(key:ComponentIndexType, defaultDTO:PayloadDTO, gimbalStatus:Boolean) {
//        viewModelScope.launch {
//            try {
//                val transJson = GsonSingleton.gson.toJson(payloadMap.getOrDefault(key, defaultDTO))
//                val newPayloadDTO = GsonSingleton.gson.fromJson(transJson, PayloadDTO::class.java)
//                newPayloadDTO.gimbalCalibrationStatus=gimbalStatus
//                setPayloadMap(key, newPayloadDTO)
//            } catch (e:Exception) {
//                CrashReport.postCatchedException(e)
//            }
//        }
//    }
//
//    fun cameraSetPayloadMap(key:ComponentIndexType, defaultDTO:PayloadDTO, cameraType:CameraType?,productName:String?) {
//        viewModelScope.launch {
//            try {
//                val transJson = GsonSingleton.gson.toJson(payloadMap.getOrDefault(key, defaultDTO))
//                val newPayloadDTO = GsonSingleton.gson.fromJson(transJson, PayloadDTO::class.java)
//                newPayloadDTO.cameraType = cameraType
//                cameraType?.let{
//                    newPayloadDTO.cameraType = it
//                    newPayloadDTO.isCamera = true
//                    newPayloadDTO.isReady = true
//                    if (it !== CameraType.PAYLOAD) {
//                        productName?.let{
//                            newPayloadDTO.productName = productName
//                        }
//
//                    }
//                }
//                setPayloadMap(key, newPayloadDTO)
//            } catch (e:Exception) {
//                CrashReport.postCatchedException(e)
//            }
//        }
//    }

//    /**
//     * 通过飞机型号 遥控器型号  判断定义甲烷负载的名称
//     */
//    fun checkAndSetCh4PayloadName(payloadDTO:PayloadDTO) {
//        if (payloadDTO.productName == "甲烷检测仪" || payloadDTO.productName == "RV1106" || payloadDTO.productName=="BL-CH4" || payloadDTO.productName.contains(
//                "甲烷"
//            ) || payloadDTO.productName.contains(
//                "CH4"
//            ) || payloadDTO.productName.contains("ch4")
//        ) {
//            // 增加冗余判断，如果BL开头则，不向下执行
//            if (payloadDTO.productName.startsWith("BL")) {
//                return
//            }
//            // 获得无人机型号
//            val currentProductType = productType.value
//            // 获得遥控器型号
//            val rcType = rcType.value
//
//            if (rcType == RemoteControllerType.DJI_RC_PLUS_2) {
//                if (currentProductType == ProductType.DJI_MATRICE_400) {
//                    // 400飞机
//                    payloadDTO.productName = "BL-CH4 400"
//                } else {
//                    // 机场3飞机
//                    payloadDTO.productName = "BL-CH4 MINI 3 PRO"
//                }
//            } else {
//                if (currentProductType == ProductType.DJI_MAVIC_3_ENTERPRISE_SERIES || rcType == RemoteControllerType.DJI_RC_PRO) {
//                    // 机场2飞机
//                    payloadDTO.productName = "BL-CH4 MINI"
//                } else {
//                    // 300 350飞机
//                    payloadDTO.productName = "BL-CH4"
//                }
//            }
//        }
//    }

//    fun setPayloadMap(key:ComponentIndexType, value:PayloadDTO) {
//        viewModelScope.launch {
//            // 如果负载名称=默认的Payload,则不再写入map中
//            if (value.productName.isNullOrBlank() == true || value.productName == "Payload") {
//                return@launch
//            }
//
//            // 验证是否甲烷负载，并通过遥控器型号、飞机型号来判断定义负载名称
//            checkAndSetCh4PayloadName(value)
//
//            // 特殊处理，如果原来的payloadname不是 Payloaad，则使用原来的名字
//            payloadMap.get(key)?.let{ it ->
//                if (it.isReady == true) {
//                    value.isReady = true
//                }
//                if (value.productName == "Payload" && it.productName != "Payload") {
//                    value.productName = it.productName
//                }
//            }
////            val payloadVersion = payloadVersionMap.get(key)
////            if (value.payloadVersion == null) {
////                value.payloadVersion = payloadVersion
////            }
//            // 如果当前负载为当前甲烷设备的负载位置，则判断当前是否有psdkversion,有则定义
////            if (ch4Payload.value?.componentIndexType == value.componentIndexType
////                && ch4PayloadVersionFromSerialPort?.isNotBlank() == true) {
////                value.payloadVersion = ch4PayloadVersionFromSerialPort
////            }
//
//            AppLog.i("Baseinfo", "setpayloadMap $key $value")
//
//            payloadMap.put(key, value)
//            checkAndResetCh4Payload(value, true)
//            payloadMapChangeState.value = !payloadMapChangeState.value
//            payloadCheck(payloadMap.values.toList())
//        }
//    }
//    fun removePayloadMap(key:ComponentIndexType) {
//        viewModelScope.launch {
//            AppLog.i("Baseinfo", "removePayloadMap $key")
//
//            payloadMap.get(key)?.let{
//                checkAndResetCh4Payload(it, false)
//            }
//            payloadMap.remove(key)
//            payloadMapChangeState.value = !payloadMapChangeState.value
//            payloadCheck(payloadMap.values.toList())
//        }
//    }
//    fun resetPayloadMap() {
//        viewModelScope.launch {
//            payloadMap.clear()
//            ch4Payload.value = null
//            payloadMapChangeState.value = !payloadMapChangeState.value
//            payloadCheck(payloadMap.values.toList())
//        }
//    }

//    /**
//     * 负载数据验证并执行后续逻辑
//     */
//    fun payloadCheck(payloads: List<PayloadDTO>) {
//        AppLog.i("Baseinfo", "payloadcheck $payloads")
//        checkAndSetMultiGimbalSync(payloads)
//        // 判断负载数据，定义数据对象的负载列表
//        flightRepository.flightModelUpdate { copy(flightStateDTO.) }
//        flightStateFlowModel.flightStateDTO.payloadList.clear()
//        payloads.forEachIndexed { index, payloadDTO ->
//            // 获得相机的镜头范围
//            val payloadPositionInt = when(payloadDTO.componentIndexType) {
//                ComponentIndexType.LEFT_OR_MAIN -> 0
//                ComponentIndexType.RIGHT -> 1
//                ComponentIndexType.UP -> 2
//                ComponentIndexType.UP_TYPE_C -> 3
//                else -> 9
//            }
//            val flightPayload = FlightPayloadDTO("89-0-${payloadPositionInt}", if(payloadDTO.isCamera == true) "camera" else "payload")
//            if (payloadDTO.isCamera == true) {
//                val lensRange:MutableList<String> = mutableListOf()
//                val lensResult = KeyManager.getInstance().getValue(KeyTools.createKey(CameraKey.KeyCameraVideoStreamSourceRange, ComponentIndexType.LEFT_OR_MAIN))
//                lensResult?.let {
//                    lensRange.add(it.toString())
//                }
//                flightPayload.videoLens = lensRange
//                flightStateFlowModel.flightStateDTO.payloadList.put(flightPayload.index, flightPayload)
//            }
//        }
//    }

    /**
     * 甲烷负载对象
     */
    val ch4Payload = mutableStateOf<PayloadDTO?>(null)
    fun checkAndResetCh4Payload(payloadDTO: PayloadDTO, retainState:Boolean) {
        payloadRepository.putPayload(payloadDTO)
    }
//    fun checkAndResetCh4Payload(payloadDTO: PayloadDTO, retainState:Boolean) {
//        if (payloadDTO.productName == "甲烷检测仪" || payloadDTO.productName == "RV1106" || payloadDTO.productName=="BL-CH4" || payloadDTO.productName.contains(
//                "甲烷"
//            ) || payloadDTO.productName.contains(
//                "CH4"
//            ) || payloadDTO.productName.contains("ch4")
//            || payloadDTO.productName.contains("BL-CH4")
//        ) {
//            viewModelScope.launch {
//                if (retainState) {
//                    ch4Payload.value = payloadDTO
//                    syncTimeToPayload(payloadDTO)
//                    syncCh4FilterToPayload(payloadDTO)
//                    ch4Payload.value?.let{
//                        // 监听云台序列号
//                        if (it.gimbalSerialNumber == null && it.componentIndexType != null) {
//                            // 添加云台编号监听器
//                            flightStateFlowModel.addKeyListener(KeyTools.createKey(GimbalKey.KeySerialNumber, it.componentIndexType!!),{ov,nv ->
//                                AppLog.i("BaseInfoVM", "gimbalNumber $ov $nv")
//                                // 定义甲烷负载的云台编号
//                                if(nv != null) {
//                                    viewModelScope.launch {
//                                        it?.gimbalSerialNumber = nv;
//                                        handleCh4PayloadInitSync(it);
//                                    }
//                                }
//                            })
//                        }
//                    }
//                } else {
//                    ch4Payload.value?.let{
//                        it.componentIndexType?.let{ componentIndexType ->
//                            flightStateFlowModel.removeKeyListener(KeyTools.createKey(GimbalKey.KeySerialNumber, componentIndexType))
//                        }
//                    }
//                    ch4Payload.value = null
//                }
//            }
//            // 如果负载是
//
//        }
//    }

    // 默认选择的告警拍照的负载
    val defaultSelectComponentIndex = MutableLiveData<ComponentIndexType?>();

    fun defineDefaultSelectComponentIndex(componentIndexType: ComponentIndexType?) {
        componentIndexType?.let{
            payloadRepository.setCh4AlarmTakePhotoPayload(it)
        }
//        payloadRepository.setCh4AlarmTakePhotoPayload(componentIndexType)
//        viewModelScope.launch {
//            defaultSelectComponentIndex.value = componentIndexType
//        }
    }

    fun getDefaultComponentIndex():ComponentIndexType {
        return payloadRepository.getCh4AlarmTakePhotoPayload()
//        if (defaultSelectComponentIndex.value != null) {
//            return defaultSelectComponentIndex.value!!
//        }
//        if (ch4Payload.value?.componentIndexType != null && ch4Payload.value?.isCamera == true ) {
//            return ch4Payload.value!!.componentIndexType!!
//        }
//        return ComponentIndexType.LEFT_OR_MAIN
    }

    fun getPayloadName(componentIndexType: ComponentIndexType?): String {
        return payloadRepository.getPayloadName(componentIndexType)
//        var payloadName = ""
//        if (componentIndexType == ComponentIndexType.FPV) {
//            payloadName = "FPV"
//        } else {
//            val payload = getPayload(componentIndexType)
//
//            if (payload?.isCamera == true && payload.cameraType != CameraType.PAYLOAD) {
//                payloadName = payload.cameraType?.name ?: "";
//            } else {
//                payloadName = payload?.productName ?: "Other"
//            }
//        }
//        payloadName = payloadName.replace("ZENMUSE_", "")
//        return payloadName
    }

    fun getPayload(componentIndexType: ComponentIndexType?): PayloadDTO? {
        if (componentIndexType == null) {
            return null
        }
        return payloadRepository.getPayload(componentIndexType)
//        if (payloadMap.contains(componentIndexType)) {
//            return payloadMap.get(componentIndexType)
//        } else {
//            if (ComponentIndexType.LEFT_OR_MAIN.equals(componentIndexType) && payloadMap.contains(
//                    ComponentIndexType.PORT_1)) {
//                return payloadMap.get(ComponentIndexType.PORT_1)
//            } else if (ComponentIndexType.RIGHT.equals(componentIndexType) && payloadMap.contains(
//                    ComponentIndexType.PORT_2)) {
//                return payloadMap.get(ComponentIndexType.PORT_2)
//            }
//        }
//        return null
    }

    /**
     * 无人机是否处于飞行状态
     */
    val isFlying = mutableStateOf<Boolean?>(null)
    fun updateIsFlying(data:Boolean?) {
        viewModelScope.launch(Dispatchers.Main) {
            isFlying.value = data
        }
    }
//
//    // 飞行信息map
//    val flightInfoMap = mutableStateMapOf<String, String>()
//
//    // 添加数据的方法
//    fun addFlightInfo(key: String, value: String) {
//        flightInfoMap[key] = value
//    }
//
//    // 移除数据的方法
//    fun removeFlightInfo(key: String) {
//        flightInfoMap.remove(key)
//    }

    // 双云台是否同步
    val multiGimbalSync = mutableStateOf(false)
//    private val _multiGimbalSync = MutableLiveData(false);
//    val multiGimbalSync: LiveData<Boolean>
//        get() = _multiGimbalSync

//    // 云台同步Job
//    private var multiGimbalJob: Job? = null
//    private val coroutineScope = CoroutineScope(Dispatchers.Main + Job())

    fun setMultiGimbalSync(state: Boolean, connectedPayloads:List<PayloadDTO>? = null) {
        payloadRepository.setMultiGimbalSync(state)
//        multiGimbalJob?.cancel()
//
//        multiGimbalJob = coroutineScope.launch {
//            delay(15000)
//            multiGimbalSync.value = state;
//            if (state) {
//                var syncPayloads = mutableListOf<ComponentIndexType>()
//                if (!connectedPayloads.isNullOrEmpty()) {
//                    syncPayloads.addAll(connectedPayloads.map{ it.componentIndexType!!})
//                } else {
//                    // 当前负载列表查询
//                    payloadMap.values.toList()?.let{
//                        it.forEach {
//                            if (it.isConnected) {
//                                syncPayloads.add(it.componentIndexType!!)
//                            }
//                        }
//                    }
//                }
//                KeyManager.getInstance().performAction(KeyTools.createKey(FlightControllerKey.KeyStartMultiGimbalSyncControl), MultiGimbalSyncControlInfo(
//                    syncPayloads
//                ),
//                    object: CompletionCallbackWithParam<EmptyMsg> {
//                        override fun onSuccess(p0: EmptyMsg?) {
//                            AppLog.i("mainactivity", "multigimbal sync success")
//                        }
//
//                        override fun onFailure(p0: IDJIError) {
//                            AppLog.i("mainactivity", "multigimbal sync control failure $p0")
//
//                        }
//                    })
//            } else {
//                KeyManager.getInstance().performAction(KeyTools.createKey(FlightControllerKey.KeyStopMultiGimbalSyncControl),
//                    object: CompletionCallbackWithParam<EmptyMsg> {
//                        override fun onSuccess(p0: EmptyMsg?) {
//                            AppLog.i("mainactivity", "multigimbal stop sync success")
//
//                        }
//
//                        override fun onFailure(p0: IDJIError) {
//                            AppLog.i("mainactivity", "multigimbal stop sync control failure $p0")
//
//                        }
//                    })
//            }
//        }

    }

    // 是否限制云台角度（多云台时限制角度60度)
    val limitGimbalYaw = MutableLiveData<Double?>(null)

    /**
     * 验证连接负载数量，如果超过两个设置负载同步/且如果包含甲烷设备：设置旋转限位
     */
    fun checkAndSetMultiGimbalSync(payloads: List<PayloadDTO>) {
        var connectedPayloads:MutableList<PayloadDTO> = mutableListOf()
        var payloadWithCh4:PayloadDTO? = null
        for (payload in payloads) {
            if (payload.isConnected && payload.isReady) {
                connectedPayloads.add(payload)
                if (ch4Payload.value?.componentIndexType == payload.componentIndexType) {
                    // 表示是ch4甲烷负载
                    payloadWithCh4 = payload
                }
//                if (payload.productName == "甲烷检测仪" || payload.productName == "RV1106" || payload.productName.contains(
//                        "甲烷"
//                    ) || payload.productName.contains("CH4")
//                ) {
//                    payloadWithCh4 = payload
//                }
            }
        }
        if (payloadWithCh4 != null && !gimbalControllSetState) {
            // 设置云台控制权
            var ch4PayloadIndex = payloadWithCh4.componentIndexType
//            ch4PayloadIndex = ComponentIndexType.LEFT_OR_MAIN
            KeyManager.getInstance().setValue(KeyTools.createKey(RemoteControllerKey.KeyControllingGimbal), ch4PayloadIndex,
                    object: CompletionCallback {
                    override fun onSuccess() {
                        gimbalControllSetState = true
                       AppLog.d("BaseInfoVM", "set KeyControllingGimbal success")
                    }

                    override fun onFailure(p0: IDJIError) {
                        AppLog.e("BaseInfoVM", "set KeyControllingGimbal error $p0")

                    }
                })
        }
        if (connectedPayloads.size >= 2) {
            setMultiGimbalSync(true, connectedPayloads)

            if (payloadWithCh4 != null) {
                // 设置云台限位角度
                limitGimbalYaw.value = 60.0
            }
        } else {
            limitGimbalYaw.value = null
            setMultiGimbalSync(false)

        }
    }
    // 直播状态
    val curLiveStreanmStatus = MutableLiveData<LiveStreamStatus>()
    // 直播错误
    val curLiveStreamError = MutableLiveData<IDJIError>()

    init {

        viewModelScope.launch(Dispatchers.IO) {
            msdkRepository.registerState.collect {
                viewModelScope.launch {
                    registerStatus.value = it
                }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            msdkRepository.msdkVersion.collect {
                viewModelScope.launch {
                    msdkVersion.value = it
                }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            // 监听飞控连接状态
            flightRepository.flightControllerConnection.collect{ connectState ->
                // 只要连接状态有变化，则重置psdk版本号
//                ch4PayloadVersionFromSerialPort = null
                viewModelScope.launch {
                    flightConnection.value = connectState
                }
//                updateFlightConnection(connectState)
            }
        }

        viewModelScope.launch(Dispatchers.IO) {
            // 监听飞控连接状态
            flightRepository.isFlying.collect{
                viewModelScope.launch {
                    isFlying.value = it
                }
            }
        }

        viewModelScope.launch(Dispatchers.IO) {
            // 监听飞控连接状态
            msdkRepository.rcType.collect{
                viewModelScope.launch {
                    rcType.value = it
                }
            }
        }

        viewModelScope.launch(Dispatchers.IO) {
            // 监听飞控连接状态
            flightRepository.productType.collect{
                viewModelScope.launch {
                    productType.value = it
                }
            }
        }

        viewModelScope.launch(Dispatchers.IO) {
            // 监听飞控连接状态
            payloadRepository.ch4AlarmTakePhotoPayload.collect{
                viewModelScope.launch {
                    defaultSelectComponentIndex.value = it
                }
            }
        }

        viewModelScope.launch(Dispatchers.IO) {
            // 监听飞控连接状态
            payloadRepository.multiGimbalSync.collect{
                viewModelScope.launch {
                    multiGimbalSync.value = it
                }
            }
        }

        viewModelScope.launch(Dispatchers.IO) {
            // 监听飞控连接状态
            payloadRepository.payloadMap.debounce(1000).collect{
                viewModelScope.launch {
                    payloadMap.clear()
                    payloadMap.putAll(it)
                }
            }
        }

        viewModelScope.launch(Dispatchers.IO) {
            // 监听飞控连接状态
            payloadRepository.ch4Payload.debounce(1000).collect{
                viewModelScope.launch {
                    ch4Payload.value = it
                }
            }
        }


    }
    /**
     * 飞机上线后的后续操作
     */
    fun flightConnectInitDO() {
//        if (flightConnectionInitDOState) {
//            return
//        }
//
//        syncStateToPayload = false
//        flightConnectionInitDOState = true
//        // 初始化飞行数据版本号
//        flightStateFlowModel.initVersion()
//        flightStateFlowModel.resetData()
//
//        // 初始化监听器(飞机上线后的监听器) start
//        // 监听飞行器是否飞行中
//        flightStateFlowModel.addKeyListener(KeyTools.createKey(FlightControllerKey.KeyIsFlying)) { ov, nv ->
//            updateIsFlying(nv)
//            AppLog.i("BaseinfoVM", "is flying $ov $nv")
//            LogUtil.recordLog("KeyIsFlying: $ov $nv")
//            if (nv == false) {
//                flightStateFlowModel.flightStateDTO.uavState = "notFly"
//            } else {
//                if (flightStateFlowModel.flightStateDTO.uavState == "goHome" || flightStateFlowModel.flightStateDTO.uavState == "landing") {
//                    return@addKeyListener
//                }
//                flightStateFlowModel.flightStateDTO.uavState = "flying"
//            }
//        }
//        // 返航状态监听
//        flightStateFlowModel.addKeyListener(KeyTools.createKey(FlightControllerKey.KeyGoHomeStatus)) {ov,nv ->
//            LogUtil.recordLog("KeyGoHomeStatus: $ov $nv")
//            if (GoHomeState.RETURNING_TO_HOME == nv) {
//                flightStateFlowModel.flightStateDTO.uavState = "goHome"
//            } else if (GoHomeState.LANDING == nv) {
//                flightStateFlowModel.flightStateDTO.uavState = "landing"
//            } else {
//                flightStateFlowModel.flightStateDTO.uavState = if(isFlying.value == true) "flying" else "notFly"
//            }
//        }
//        // 电量告警
//        flightStateFlowModel.addKeyListener(KeyTools.createKey(FlightControllerKey.KeyIsLowBatteryWarning)) {ov,nv ->
//            LogUtil.recordLog("KeyIsLowBatteryWarning: $ov $nv")
//            if (nv == true) {
//                flightStateFlowModel.flightStateDTO.uavWarningState = "lowBattery"
//            } else {
//                flightStateFlowModel.flightStateDTO.uavWarningState = "none"
//            }
//        }
//        flightStateFlowModel.addKeyListener(KeyTools.createKey(FlightControllerKey.KeyIsSeriousLowBatteryWarning)) {ov,nv ->
//            LogUtil.recordLog("KeyIsSeriousLowBatteryWarning: $ov $nv")
//            if (nv == true) {
//                flightStateFlowModel.flightStateDTO.uavWarningState = "seriousLowBattery"
//            } else {
//                flightStateFlowModel.flightStateDTO.uavWarningState = "none"
//            }
//        }
//        // 位置监听器
//        flightStateFlowModel.addKeyListener(KeyTools.createKey(FlightControllerKey.KeyAircraftLocation3D)) { ov, nv ->
//            nv?.let {
//                flightStateFlowModel.flightStateDTO.havePositionInfo = true
//                if (flightStateFlowModel.flightStateDTO.rtkState.state == "working") {
//                    return@let
//                }
//                flightStateFlowModel.flightStateDTO.lon = it.longitude
//                flightStateFlowModel.flightStateDTO.lat = it.latitude
//                flightStateFlowModel.flightStateDTO.alt = it.altitude
//
////                AppLog.i("locationTest", "location ${it.latitude} ${it.longitude} ${it.altitude}")
//
//                viewModelScope.launch(Dispatchers.IO){
//                    if (flightStateFlowModel.flightTmpStateList.size > FlightStateFlowModel.FLIGHT_STATE_LIST_LIMIT) {
//                        flightStateFlowModel.flightTmpStateList.removeFirst()
//                    }
//                    flightStateFlowModel.flightTmpStateList.add(
//                        FlightTmpStateDTO(System.currentTimeMillis(),
//                        it.longitude, it.latitude, it.altitude, yaw = flightStateFlowModel.flightStateDTO.uavAttr.yaw,
//                        roll = flightStateFlowModel.flightStateDTO.uavAttr.roll, pitch = flightStateFlowModel.flightStateDTO.uavAttr.pitch,
//                        velocityX = flightStateFlowModel.flightStateDTO.uavAttr.velocityX,
//                        velocityY = flightStateFlowModel.flightStateDTO.uavAttr.velocityY,
//                        velocityZ = flightStateFlowModel.flightStateDTO.uavAttr.velocityZ,
//                        gimbalRoll = flightStateFlowModel.flightStateDTO.gimbalAttr.roll,
//                        gimbalYaw = flightStateFlowModel.flightStateDTO.gimbalAttr.yaw,
//                        gimbalHeadingYaw = flightStateFlowModel.flightStateDTO.gimbalAttr.headingYaw,
//                        gimbalPitch = flightStateFlowModel.flightStateDTO.gimbalAttr.pitch
//                    )
//                    )
//
//                }
//
//                val egm = GpsUtils.egm96Altitude(flightStateFlowModel.flightStateDTO.rtkTakeOffAlt, it.latitude, it.longitude)
//                flightStateFlowModel.flightStateDTO.rtkTakeOffAltEGM96 = egm
//                flightStateFlowModel.flightStateDTO.takeOffAlt = egm
//
//                app.payloadInfoVm.addFlightInfo("Pos", "${"%.6f".format(it.longitude, Locale.US)},${"%.6f".format(it.latitude, Locale.US)}")
//                app.payloadInfoVm.addFlightInfo("RelAlt", "%.1f".format(it.altitude, Locale.US))
//                app.payloadInfoVm.addFlightInfo("Alt", "%.1f".format((egm + it.altitude), Locale.US))
//                // 计算返航距离
//                if (flightStateFlowModel.flightStateDTO.takeOffLat != 0.0 && flightStateFlowModel.flightStateDTO.takeOffLon != 0.0) {
//                    app.payloadInfoVm.addFlightInfo("GHDist", GeoUtils.distanceMeter(
//                        GeoLngLatDTO(it.longitude, it.latitude),
//                        GeoLngLatDTO(flightStateFlowModel.flightStateDTO.takeOffLon,flightStateFlowModel.flightStateDTO.takeOffLat)).toString())
//                }
//            }
//        }
//        //rtk位置(开启rtk只使用rtk坐标，关闭rtk使用KeyAircraftLocation3D的坐标)
//        flightStateFlowModel.addRtkLocationListener(){
//            it?.real3DLocation?.let{realLocation ->
//                if (flightStateFlowModel.flightStateDTO.rtkState.state == "working") {
////                    val realLocation = it.real3DLocation
//                    flightStateFlowModel.flightStateDTO.lon = realLocation.longitude
//                    flightStateFlowModel.flightStateDTO.lat = realLocation.latitude
//                    flightStateFlowModel.flightStateDTO.alt = realLocation.altitude
//
//                    //rtk的坐标更新临时数据（判断逻辑)
//                    viewModelScope.launch(Dispatchers.IO){
//
//                        if (flightStateFlowModel.flightTmpStateList.size > FlightStateFlowModel.FLIGHT_STATE_LIST_LIMIT) {
//                            flightStateFlowModel.flightTmpStateList.removeFirst()
//                        }
//                        flightStateFlowModel.flightTmpStateList.add(FlightTmpStateDTO(System.currentTimeMillis(),
//                            realLocation.longitude, realLocation.latitude, realLocation.altitude, yaw = flightStateFlowModel.flightStateDTO.uavAttr.yaw,
//                            roll = flightStateFlowModel.flightStateDTO.uavAttr.roll, pitch = flightStateFlowModel.flightStateDTO.uavAttr.pitch,
//                            velocityX = flightStateFlowModel.flightStateDTO.uavAttr.velocityX,
//                            velocityY = flightStateFlowModel.flightStateDTO.uavAttr.velocityY,
//                            velocityZ = flightStateFlowModel.flightStateDTO.uavAttr.velocityZ,
//                            gimbalRoll = flightStateFlowModel.flightStateDTO.gimbalAttr.roll,
//                            gimbalYaw = flightStateFlowModel.flightStateDTO.gimbalAttr.yaw,
//                            gimbalHeadingYaw = flightStateFlowModel.flightStateDTO.gimbalAttr.headingYaw,
//                            gimbalPitch = flightStateFlowModel.flightStateDTO.gimbalAttr.pitch
//                        ))
//                    }
////                    AppLog.i("locationTest", "rtk location ${realLocation.latitude} ${realLocation.longitude} ${realLocation.altitude} ")
//                    val egm = GpsUtils.egm96Altitude(flightStateFlowModel.flightStateDTO.rtkTakeOffAlt, realLocation.latitude, realLocation.longitude)
//                    flightStateFlowModel.flightStateDTO.rtkTakeOffAltEGM96 = egm
//                    flightStateFlowModel.flightStateDTO.takeOffAlt = egm
//
//                    app.payloadInfoVm.addFlightInfo("Pos", "${"%.6f".format(realLocation.longitude, Locale.US)},${"%.6f".format(realLocation.latitude, Locale.US)}")
//                    app.payloadInfoVm.addFlightInfo("RelAlt", "%.1f".format(realLocation.altitude, Locale.US))
//                    app.payloadInfoVm.addFlightInfo("Alt", "%.1f".format((egm + realLocation.altitude), Locale.US))
//                    // 计算返航距离
//                    if (flightStateFlowModel.flightStateDTO.takeOffLat != 0.0 && flightStateFlowModel.flightStateDTO.takeOffLon != 0.0) {
//                        app.payloadInfoVm.addFlightInfo("GHDist", GeoUtils.distanceMeter(
//                            GeoLngLatDTO(realLocation.longitude, realLocation.latitude),
//                            GeoLngLatDTO(flightStateFlowModel.flightStateDTO.takeOffLon,flightStateFlowModel.flightStateDTO.takeOffLat)).toString())
//                    }
//                }
//            }
//        }
//        //返航点
//        flightStateFlowModel.addKeyListener(KeyTools.createKey(FlightControllerKey.KeyHomeLocation)) {ov,nv ->
//            nv?.let{
//                flightStateFlowModel.flightStateDTO.takeOffLat = it.latitude
//                flightStateFlowModel.flightStateDTO.takeOffLon = it.longitude
//            }
//        }
//        //起飞点
//        flightStateFlowModel.addKeyListener(KeyTools.createKey(RtkMobileStationKey.KeyRTKTakeoffAltitudeInfo)) { ov, nv ->
//            nv?.let {
//                flightStateFlowModel.flightStateDTO.rtkTakeOffAlt = it.altitude
//                var lat = flightStateFlowModel.flightStateDTO.lat
//                var lon = flightStateFlowModel.flightStateDTO.lon
//                if(flightStateFlowModel.flightStateDTO.havePositionInfo != true) {
//                    lat = Double.NaN
//                    lon = Double.NaN
//                }
//                var egm =  GpsUtils.egm96Altitude(it.altitude, lat, lon)
//                flightStateFlowModel.flightStateDTO.rtkTakeOffAltEGM96 = egm
//                flightStateFlowModel.flightStateDTO.takeOffAlt = egm
//            }
//        }
//        // 查看RTK模块开启状态
//        RTKCenter.getInstance().getAircraftRTKModuleEnabled(object:
//            CommonCallbacks.CompletionCallbackWithParam<Boolean> {
//            override fun onSuccess(p0: Boolean?) {
//                LogUtil.recordLog("getAircraftRTKModuleEnabled: $p0")
//                if (p0 == true) {
//                    flightStateFlowModel.flightStateDTO.rtkState.checkSetState("enable")
//                } else {
//                    flightStateFlowModel.flightStateDTO.rtkState.checkSetState("disabled")
//                }
//            }
//
//            override fun onFailure(p0: IDJIError) {
//                flightStateFlowModel.flightStateDTO.rtkState.checkSetState("error")
//            }
//        })
//        RTKCenter.getInstance().getRTKMaintainAccuracyEnabled(object:
//            CommonCallbacks.CompletionCallbackWithParam<Boolean> {
//            override fun onSuccess(p0: Boolean?) {
//                LogUtil.recordLog("getRTKMaintainAccuracyEnabled: $p0")
//                if (p0 == true) {
//                    flightStateFlowModel.flightStateDTO.rtkState.positionStatus = true
//                } else {
//                    flightStateFlowModel.flightStateDTO.rtkState.positionStatus = false
//                }
//            }
//
//            override fun onFailure(p0: IDJIError) {
//                flightStateFlowModel.flightStateDTO.rtkState.positionStatus = false
//            }
//        })
//        // 添加RTK监听器
//        flightStateFlowModel.addRtkSystemStateListener(){
//            it?.let{
//                if (!it.isRTKEnabled) {
//                    flightStateFlowModel.flightStateDTO.rtkState.checkSetState("disabled")
//                } else if (!it.rtkConnected) {
//                    flightStateFlowModel.flightStateDTO.rtkState.checkSetState("disConnected")
//                } else if (!it.rtkHealthy){
//                    flightStateFlowModel.flightStateDTO.rtkState.checkSetState("error")
//                } else {
//                    flightStateFlowModel.flightStateDTO.rtkState.checkSetState("enable")
//                    var gpsCount = 0
//                    var glonass = 0
//                    var galileo = 0
//                    var beidou = 0
//
//                    it.satelliteInfo?.let{rtkSatelliteInfo ->
//                        rtkSatelliteInfo.mobileStationReceiver1Info.forEach { one ->
//                            when(one.type) {
//                                GNSSType.GPS -> gpsCount+=one.count
//                                GNSSType.GLONASS -> glonass+=one.count
//                                GNSSType.GALILEO -> galileo+=one.count
//                                GNSSType.BEIDOU -> beidou+=one.count
//                                else -> {}
//                            }
//                        }
//                        rtkSatelliteInfo.mobileStationReceiver2Info.forEach { one ->
//                            when(one.type) {
//                                GNSSType.GPS -> gpsCount+=one.count
//                                GNSSType.GLONASS -> glonass+=one.count
//                                GNSSType.GALILEO -> galileo+=one.count
//                                GNSSType.BEIDOU -> beidou+=one.count
//                                else -> {}
//                            }
//                        }
//                        rtkSatelliteInfo.baseStationReceiverInfo.forEach { one ->
//                            when(one.type) {
//                                GNSSType.GPS -> gpsCount+=one.count
//                                GNSSType.GLONASS -> glonass+=one.count
//                                GNSSType.GALILEO -> galileo+=one.count
//                                GNSSType.BEIDOU -> beidou+=one.count
//                                else -> {}
//                            }
//                        }
//                    }
//                    flightStateFlowModel.flightStateDTO.rtkState.count = maxOf(gpsCount, glonass,galileo,beidou)
//                }
//            }
//        }
//        // 飞行器姿态监听
//        flightStateFlowModel.addKeyListener(KeyTools.createKey(FlightControllerKey.KeyAircraftAttitude)) { ov, nv ->
//            nv?.let {
//                flightStateFlowModel.flightStateDTO.uavAttr.yaw = nv.yaw
//                flightStateFlowModel.flightStateDTO.uavAttr.roll = nv.roll
//                flightStateFlowModel.flightStateDTO.uavAttr.pitch = nv.pitch
//
//            }
//        }
//        //飞行器速度监听
//        flightStateFlowModel.addKeyListener(KeyTools.createKey(FlightControllerKey.KeyAircraftVelocity)) { ov, nv ->
//            nv?.let {
//                flightStateFlowModel.flightStateDTO.uavAttr.velocityX = nv.x
//                flightStateFlowModel.flightStateDTO.uavAttr.velocityY = nv.y
//                flightStateFlowModel.flightStateDTO.uavAttr.velocityZ = nv.z
//
//                app.payloadInfoVm.addFlightInfo("Spd", "%.2f".format(sqrt(nv.x * nv.x + nv.y * nv.y), Locale.US))
//                app.payloadInfoVm.addFlightInfo("VSpd", "%.2f".format(abs(nv.z), Locale.US))
//            }
//        }
//        // 云台姿态监听
//        flightStateFlowModel.addKeyListener(KeyTools.createKey(GimbalKey.KeyGimbalAttitude)) { ov, nv ->
//            nv?.let {
//                flightStateFlowModel.flightStateDTO.gimbalAttr.yaw = nv.yaw
//                flightStateFlowModel.flightStateDTO.gimbalAttr.pitch = nv.pitch
//                flightStateFlowModel.flightStateDTO.gimbalAttr.roll = nv.roll
//            }
//        }
//        flightStateFlowModel.addKeyListener(KeyTools.createKey(GimbalKey.KeyYawRelativeToAircraftHeading)) { ov, nv ->
//            nv?.let {
//                flightStateFlowModel.flightStateDTO.gimbalAttr.headingYaw = nv
//
//                // 判断增加限位
//                if (limitGimbalYaw.value != null && !gimbalAdjusting) {
//                    if (nv > limitGimbalYaw.value!!) {
//                        gimbalAdjusting = true
//                        val gimbalAngleRotation = GimbalAngleRotation()
//                        gimbalAngleRotation.mode = GimbalAngleRotationMode.ABSOLUTE_ANGLE
//                        gimbalAngleRotation.duration = 1.0
//                        gimbalAngleRotation.yaw = limitGimbalYaw.value
//                        gimbalAngleRotation.pitch = flightStateFlowModel.flightStateDTO.gimbalAttr.pitch
//                        gimbalAngleRotation.roll = flightStateFlowModel.flightStateDTO.gimbalAttr.roll
//
//                        val speedRotaion = GimbalSpeedRotation()
//                        speedRotaion.yaw = -20.0
//                        KeyManager.getInstance().performAction(KeyTools.createKey(GimbalKey.KeyRotateBySpeed), speedRotaion,
//                            object:CompletionCallbackWithParam<EmptyMsg> {
//                                override fun onSuccess(p0: EmptyMsg?) {
//                                    KeyManager.getInstance()
//                                        .performAction(KeyTools.createKey(GimbalKey.KeyRotateByAngle), gimbalAngleRotation, object :
//                                            CommonCallbacks.CompletionCallbackWithParam<EmptyMsg> {
//                                            override fun onSuccess(p0: EmptyMsg?) {
//                                                gimbalAdjusting = false
//                                            }
//                                            override fun onFailure(p0: IDJIError) {
//                                                gimbalAdjusting = false
//                                            }
//                                        })
//                                }
//
//                                override fun onFailure(p0: IDJIError) {
////                                    AppLog.i("MainActivity", "gimbalAttr $nv")
//
//                                }
//
//                            })
//
//                    } else if (nv < -limitGimbalYaw.value!!) {
//                        gimbalAdjusting = true
//                        val gimbalAngleRotation = GimbalAngleRotation()
//                        gimbalAngleRotation.mode = GimbalAngleRotationMode.ABSOLUTE_ANGLE
//                        gimbalAngleRotation.duration = 1.0
//                        gimbalAngleRotation.yaw = -limitGimbalYaw.value!!
//                        gimbalAngleRotation.pitch = flightStateFlowModel.flightStateDTO.gimbalAttr.pitch
//                        gimbalAngleRotation.roll = flightStateFlowModel.flightStateDTO.gimbalAttr.roll
//                        val speedRotaion = GimbalSpeedRotation()
//                        speedRotaion.yaw = 20.0
//                        KeyManager.getInstance().performAction(KeyTools.createKey(GimbalKey.KeyRotateBySpeed), speedRotaion,
//                            object:CompletionCallbackWithParam<EmptyMsg> {
//                                override fun onSuccess(p0: EmptyMsg?) {
//                                    KeyManager.getInstance()
//                                        .performAction(KeyTools.createKey(GimbalKey.KeyRotateByAngle), gimbalAngleRotation, object :
//                                            CommonCallbacks.CompletionCallbackWithParam<EmptyMsg> {
//                                            override fun onSuccess(p0: EmptyMsg?) {
//                                                gimbalAdjusting = false
//                                            }
//                                            override fun onFailure(p0: IDJIError) {
//                                                gimbalAdjusting = false
//                                            }
//                                        })
//                                }
//
//                                override fun onFailure(p0: IDJIError) {
//                                }
//
//                            })
//                    }
//                }
//
//            }
//        }
//        // 风速监听
//        flightStateFlowModel.addKeyListener(KeyTools.createKey(FlightControllerKey.KeyWindSpeed)) { ov, nv ->
//            flightStateFlowModel.flightStateDTO.windSpeed = 0.0
//            nv?.let {
//                flightStateFlowModel.flightStateDTO.windSpeed = nv/10.0
//            }
//        }
//        // 风向监听
//        flightStateFlowModel.addKeyListener(KeyTools.createKey(FlightControllerKey.KeyWindDirection)) { ov, nv ->
//            flightStateFlowModel.flightStateDTO.windDirection = WindDirection.WINDLESS.value()
//            nv?.let {
//                flightStateFlowModel.flightStateDTO.windDirection = nv.value()
//            }
//        }
//
//        // gps状态监听
//        flightStateFlowModel.addKeyListener(KeyTools.createKey(FlightControllerKey.KeyGPSSatelliteCount)) { ov, nv ->
//            flightStateFlowModel.flightStateDTO.gpsState.count = 0
//            nv?.let {
//                flightStateFlowModel.flightStateDTO.gpsState.count = nv
//            }
//        }
//        flightStateFlowModel.addKeyListener(KeyTools.createKey(FlightControllerKey.KeyGPSSignalLevel)) { ov, nv ->
//            flightStateFlowModel.flightStateDTO.gpsState.state = nv != null && nv != GPSSignalLevel.LEVEL_0
//                    && nv != GPSSignalLevel.LEVEL_1 && nv != GPSSignalLevel.LEVEL_NONE
//        }
//        // 遥控器电池监听
//        flightStateFlowModel.addKeyListener(KeyTools.createKey(RemoteControllerKey.KeyBatteryInfo)) { ov, nv ->
//            flightStateFlowModel.flightStateDTO.rcBatteryState.batteryPercent = nv?.batteryPercent ?: 0
//        }
//        flightStateFlowModel.addKeyListener(KeyTools.createKey(RemoteControllerKey.KeySecondBatteryInfo)) { ov, nv ->
//            flightStateFlowModel.flightStateDTO.rcBatteryState.secondBatteryPercent = nv?.batteryPercent ?: 0
//        }
//        // 无人机电池监听
//        flightStateFlowModel.addKeyListener(KeyTools.createKey(BatteryKey.KeyChargeRemainingInPercent, 0)) { ov, nv ->
//            flightStateFlowModel.flightStateDTO.uavBatteryState.get(0).batteryPercent = nv ?: 0
//        }
//        flightStateFlowModel.addKeyListener(KeyTools.createKey(BatteryKey.KeyCellVoltages, 0)) { ov, nv ->
//            flightStateFlowModel.flightStateDTO.uavBatteryState.get(0).voltage = calculateAverageVoltage(nv)
//        }
//        flightStateFlowModel.addKeyListener(KeyTools.createKey(BatteryKey.KeyChargeRemainingInPercent, 1)) { ov, nv ->
//            flightStateFlowModel.flightStateDTO.uavBatteryState.get(1).batteryPercent = nv ?: 0
//        }
//        flightStateFlowModel.addKeyListener(KeyTools.createKey(BatteryKey.KeyCellVoltages, 1)) { ov, nv ->
//            flightStateFlowModel.flightStateDTO.uavBatteryState.get(1).voltage = calculateAverageVoltage(nv)
//        }
//        // 直播状态监听
//        flightStateFlowModel.addListener(object: LiveStreamStatusListener {
//            override fun onLiveStreamStatusUpdate(status: LiveStreamStatus?) {
//                // 判断是否状态变化
//                val currentIsLiveStreaming = status?.isStreaming == true
//                flightStateFlowModel.flightStateDTO.cameraState.isLiveStreaming = currentIsLiveStreaming
//                // 计算视频质量
//                var qualityType = 0
//                when(LiveStreamManager.getInstance().liveStreamQuality) {
//                    StreamQuality.SD -> qualityType = 1
//                    StreamQuality.HD -> qualityType = 2
//                    StreamQuality.FULL_HD -> qualityType = 3
//                    StreamQuality.UNKNOWN -> 0
//                    else -> 0
//                }
//                flightStateFlowModel.flightStateDTO.cameraState.videoQuality = qualityType
//                status?.let {
//                    viewModelScope.launch {
//                        curLiveStreanmStatus.postValue(it)
//                    }
//
//                }
//            }
//
//            override fun onError(error: IDJIError?) {
//                flightStateFlowModel.flightStateDTO.cameraState.isLiveStreaming = false
//                error?.let{
//                    viewModelScope.launch {
//                        curLiveStreamError.postValue(it)
//                    }
//                }
//            }
//
//        })
//        // 虚拟摇杆控制权监听
//        flightStateFlowModel.addListener(object: VirtualStickStateListener {
//            override fun onVirtualStickStateUpdate(stickState: VirtualStickState) {
//                flightStateFlowModel.flightStateDTO.controlState = stickState.isVirtualStickEnable
//                        && stickState.isVirtualStickAdvancedModeEnabled
//            }
//
//            override fun onChangeReasonUpdate(reason: FlightControlAuthorityChangeReason) {
//                // 控制权发生变化
//                flightStateFlowModel.flightStateDTO.controlStateChangeReason = reason.toString()
//            }
//
//        })
//        // 航线监听器
//        flightStateFlowModel.addListener(object: WaypointMissionExecuteStateListener {
//            override fun onMissionStateUpdate(missionState: WaypointMissionExecuteState?) {
//                LogUtil.recordLog("WaypointMissionExecuteState: $missionState")
//
//                if (missionState == WaypointMissionExecuteState.ENTER_WAYLINE) {
//                    flightStateFlowModel.missionStateDTO.progress = 0;
//                }
//                // 0728发现逻辑：
//                // 监听航线执行状态
//               AppLog.d("BaseInfoVm", "flightStateFlowModel onMissionStateUpdate ${flightStateFlowModel.missionStateDTO} $missionState")
//                missionState?.let { recordWaypointWithRecord(it, flightStateFlowModel.missionStateDTO) };
//
//                if (flightStateFlowModel.missionStateDTO.waylineId != null) {
//                    // 判断记录航线和飞行记录的关系到数据表，并发送mqtt消息
//                    var stateStr:String? = null
//                    // 航线id存在，开始监听状态
//                    when(missionState) {
//                        WaypointMissionExecuteState.EXECUTING -> stateStr = "in_progress"
//                        WaypointMissionExecuteState.INTERRUPTED -> stateStr = "paused"
//                        WaypointMissionExecuteState.RECOVERING -> stateStr = "in_progress"
//                        WaypointMissionExecuteState.FINISHED -> stateStr = "ok"
//                        else -> stateStr = null
//                    }
//
//                    if (stateStr == "in_progress" && flightStateFlowModel.missionStateDTO.status != "in_progress") {
//                        flightStateFlowModel.missionStateDTO.status = "in_progress"
//                        uavProductHandleService.syncDataState(flightStateFlowModel.missionStateDTO.copy(), uavProductHandleService.METHOD_FLIGHTTASK_PROGRESS)
//                    }
//                    flightStateFlowModel.missionStateDTO.status = stateStr
//                    if (stateStr == "ok") {
////                    if (flightStateFlowModel.missionStateDTO.status != stateStr) {
//                        // 发送航线消息
////                        flightStateFlowModel.missionStateDTO.status = stateStr
//                        // 发送数据
//                        if (flightStateFlowModel.missionStateDTO.progress != 100) {
//
//                            flightStateFlowModel.missionStateDTO.status = "canceled"
////                            flightStateFlowModel.missionStateDTO.progress = 100
//                        }
//                        uavProductHandleService.syncDataState(flightStateFlowModel.missionStateDTO.copy(), uavProductHandleService.METHOD_FLIGHTTASK_PROGRESS)
//                        flightStateFlowModel.missionStateDTO.waylineId = null
//                        // 判断当前的航线名称是否是指点飞行，如果是则清除航线信息
////                            if (waypointMissionVm.loadWaypointDTO?.waylineName == "指点飞行航线") {
//                        waypointMissionVm?.cleanWaypointId()
////                            }
//                    }
//                }
//                // 原航线信息展示逻辑
//                val waypointMissionExecuteState = waypointMissionVm?.waypointMissionExecuteState?.value
//                val waylineExecutingInfo = waypointMissionVm?.waylineExecutingInfo?.value
//
//
//                waypointMissionVm?.setWaypointMissionExecuteState(missionState)
//                if (WaypointMissionExecuteState.EXECUTING == missionState ||
//                    WaypointMissionExecuteState.INTERRUPTED == missionState ||
//                    WaypointMissionExecuteState.RECOVERING == missionState
//                ) {
//                    waypointMissionVm?.setWaypointExecStatus(1)
//                    waypointMissionVm?.setWaypointLibShow(false)
//
////                    // 执行航线暂停
////
////                    // 获得当前执行的航线信息，并展示
////                    if (WaypointMissionExecuteState.INTERRUPTED == missionState
////                        && waylineExecutingInfo == null) {
////                        // 恢复暂停航线
////                        WaypointMissionManager
////                            .getInstance()
////                            .resumeMission(object : CommonCallbacks.CompletionCallback {
////                                override fun onSuccess() {
////                                    WaypointMissionManager
////                                        .getInstance()
////                                        .pauseMission(object : CommonCallbacks.CompletionCallback {
////                                            override fun onSuccess() {
////                                            }
////                                            override fun onFailure(p0: IDJIError) {
////                                            }
////                                        })
////                                }
////                                override fun onFailure(p0: IDJIError) {
////                                }
////                            })
////                    }
//                } else if (WaypointMissionExecuteState.FINISHED == missionState ) {
//                    waypointMissionVm?.setWaypointExecStatus(0)
//                }
//                // 原航线信息展示逻辑
//            }
//        })
//
//        // 航线进度监听器
//        flightStateFlowModel.addListener(object: WaylineExecutingInfoListener {
//            override fun onWaylineExecutingInfoUpdate(excutingWaylineInfo: WaylineExecutingInfo?) {
//                LogUtil.recordLog("WaylineExecutingInfoListener: ${excutingWaylineInfo?.waylineID} ${excutingWaylineInfo?.missionFileName} ${excutingWaylineInfo?.currentWaypointIndex}")
//                // 原航线进度监听逻辑
//                waypointMissionVm?.setWaylineExecutingInfo(excutingWaylineInfo)
//                // 原航线进度监听逻辑end
//                // 航线执行信息
//               AppLog.d("BaseInfoVM", "WaylineExecutingInfoListener ${excutingWaylineInfo?.waylineID} ${excutingWaylineInfo?.missionFileName} ${excutingWaylineInfo?.currentWaypointIndex}")
//                excutingWaylineInfo?.let{
//                    if (it.missionFileName.isNullOrBlank()) {
//                        return@let
//                    }
//                    viewModelScope.launch(Dispatchers.IO){
//                        val currentWaylineId = it?.missionFileName!!
//                        if (flightStateFlowModel.missionStateDTO.waylineId != currentWaylineId && flightStateFlowModel.missionStateDTO.status != "ok") {
//                            flightStateFlowModel.missionStateDTO.waylineId = currentWaylineId
//                            flightStateFlowModel.missionStateDTO.progress = 0
//                            if (waypointMissionVm?.loadWaypointDTO == null || waypointMissionVm?.loadWaypointDTO?.waylineID != currentWaylineId) {
//                                async {
//                                    waypointMissionVm?.cloudSetWaypoint(WaylineDTO(waylineID = currentWaylineId, "云航线执行",))
//                                }.await()
//                            }
//
//                        }
//
//                        var currentRealPointId = it.currentWaypointIndex + flightStateFlowModel.missionStateDTO.skipPointNum
//                        flightStateFlowModel.missionStateDTO.pointId = currentRealPointId
//                        app.payloadInfoVm.addFlightInfo("Points", (currentRealPointId+1).toString())
//                        var progressVal:Int? = null
//                        waypointMissionVm?.loadWaypointDTO?.let { waylineDTO ->
//                            progressVal =
//                                (currentRealPointId+ 1) * 100 / waylineDTO.waylinePointNum
////                            flightStateFlowModel.missionStateDTO.progress = (it.currentWaypointIndex+1)*100 / waylineDTO.waylinePointNum                        }
//                        }
//                        // 发送数据
//
//                        if(progressVal != null && progressVal!! > flightStateFlowModel.missionStateDTO.progress) {
//                            flightStateFlowModel.missionStateDTO.progress = progressVal!!
//                            // 发送数据
//                            if (flightStateFlowModel.missionStateDTO.status == "in_progress" && progressVal != 100 ) {
//
//                                uavProductHandleService.syncDataState(flightStateFlowModel.missionStateDTO.copy(), uavProductHandleService.METHOD_FLIGHTTASK_PROGRESS)
//                            }
//                        }
//                    }
//
//                }
//            }
//
//            override fun onWaylineExecutingInterruptReasonUpdate(error: IDJIError?) {
//                // 航线中断
////                AppLog.i(TAG, "WaylineExecutingInfoListener interrupt reason ${error?.errorCode()} ${error.toString()}")
//
//            }
//        })

//        // 监听是否需要强制降落
//        flightStateFlowModel.addKeyListener(KeyTools.createKey(FlightControllerKey.KeyIsLandingConfirmationNeeded)) {ov,nv ->
//            LogUtil.recordLog("KeyIsLandingConfirmationNeeded: $ov $nv")
//
//            if (nv == true) {
//                // 需要强制降落
//                uavProductHandleService.syncDataState(FlightStatusDTO("waitConfirmLanding"), methodStr = uavProductHandleService.METHOD_FLIGHT_STATUS)
//            }
//        }
//
//        // 监听遥控器双控
//        flightStateFlowModel.addKeyListener(KeyTools.createKey(RemoteControllerKey.KeyMultiControlChannel)) { ov,nv ->
//            mainVm?.remoteChannelTag?.value = nv;
//           AppLog.d("KeyMultiControlChannel", "KeyMultiControlChannel $ov $nv")
//
//        }
//
//        // 监听遥控器与飞机的控制权
//        flightStateFlowModel.addKeyListener(KeyTools.createKey(RemoteControllerKey.KeyMultiControlStatus)) { ov, nv ->
//           AppLog.d("KeyMultiControlStatus", "KeyMultiControlStatus $ov $nv")
//        }
        // 初始化监听器结束 end
    }

//    /**
//     * 飞机离线后续操作
//     */
//    fun flightDisconnectDO(){
//        syncStateToPayload = false
//        resetPayloadMap()
//
//        // 注销飞行数据版本号
//        flightStateFlowModel.resetData()
//        flightStateFlowModel.clearVersion()
//        // 注销监听器
//        flightStateFlowModel.destroyListener()
//
//        flightConnectionInitDOState = false
//    }

//    /**
//     * 计算电池剩余平均电压
//     */
//    private fun calculateAverageVoltage(cellVoltages: List<Int>?): Int {
//        return if (cellVoltages != null && cellVoltages.isNotEmpty()) {
//            cellVoltages.average().roundToInt()
//        } else 0
//    }

//    /**
//     * 同步时间到甲烷检测仪
//     */
//    fun syncTimeToPayload(payloadDTO: PayloadDTO?) {
//        payloadDTO?.let{
//            viewModelScope.launch(Dispatchers.IO) {
//                try {
//                    if (syncStateToPayload) {
//                        return@launch
//                    }
//                    val ch4PayloadManager =
//                        PayloadCenter.getInstance().payloadManager.get(payloadDTO.payloadIndexType)
//                    var sendMsg =
//                        "syncDateTime:" + SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(Date())
//                    ch4PayloadManager?.sendDataToPayload(
//                        sendMsg.toByteArray(Charset.defaultCharset()),
//                        object : CompletionCallback {
//                            override fun onSuccess() {
//                                syncStateToPayload = true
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
//    }

    /**
     * 同步甲烷过滤规则到负载
     */
    fun syncCh4FilterToPayload(payloadDTO: PayloadDTO?) {
        payloadDTO?.let{
            payloadRepository.syncCh4FilterToPayload(it)
//            viewModelScope.launch (Dispatchers.IO){
//                try {
//                    // 获得当前过滤规则
////                    val filterCdValueStr = SharedPreferencesManager.getStringData(ConstantUtil.SHR_FILTER_RULE_CD_VALUE_KEY) ?: ""
////                    val filterCh4NumStr = SharedPreferencesManager.getStringData(ConstantUtil.SHR_FILTER_RULE_CH4_SAMPLE_NUM_KEY) ?: ""
//                    val filterCh4LeftValueStr = SharedPreferencesManager.getStringData(ConstantUtil.SHR_FILTER_RULE_CH4_VALUE_KEY) ?: ""
//                    // 强制定义：样本数量/光强值 = null，之后过滤规则只使用甲烷浓度过滤20251119
//                    var filterCdValue:Int? = null
//                    var filterCh4Num:Int? = null
//                    var filterCh4Left:Int? = filterCh4LeftValueStr.toIntOrNull()
//                    // 获得当前灵敏度过滤规则
//                    val sensitivityDetail = MsdkRepository.sensitivityDetails()
//                    // 强制规则： 样本数量大于3, 并且甲烷高于200ppm.m
//                    if (sensitivityDetail != null) {
//                        if (sensitivityDetail.limitHz != null && (filterCh4Num == null || filterCh4Num < sensitivityDetail.limitHz)) {
//                            filterCh4Num = sensitivityDetail.limitHz
//                        }
//                        if (sensitivityDetail.validRangeLeft != null && (filterCh4Left == null || filterCh4Left < sensitivityDetail.validRangeLeft)) {
//                            filterCh4Left = sensitivityDetail.validRangeLeft
//                        }
//                    }
//
//                    // 消息格式：syncCh4Filter:{甲烷浓度左边界阈值},{甲烷浓度右边界阈值},{光强过滤值最低阈值},{光强强制生效阈值},{甲烷样本数量阈值}
//                    var sendMsg = "syncCh4Filter:"+(filterCh4Left ?: "")+",,"+(filterCdValue?:"")+",,"+(filterCh4Num?:"")+",";
//                    val ch4PayloadManager =
//                        PayloadCenter.getInstance().payloadManager.get(payloadDTO.payloadIndexType)
//                    ch4PayloadManager?.sendDataToPayload(
//                        sendMsg.toByteArray(Charset.defaultCharset()),
//                        object : CompletionCallback {
//                            override fun onSuccess() {
//                                AppLog.i("BaseInfoVm", "syncCh4Filter $sendMsg success")
//                            }
//
//                            override fun onFailure(p0: IDJIError) {
//                                AppLog.i("BaseInfoVm", "syncCh4Filter $sendMsg failure")
//                            }
//
//                        })
//                } catch (e: Exception) {
//                    AppLog.e("syncTimeToPayload", "syncTimeToPayload error", e)
//                }
//            }
        }
    }

//    /**
//     * 触发同步云台数据到云平台（国外/国内都发送）
//     */
//    fun handleCh4PayloadInitSync(ch4Payload:PayloadDTO) {
//        try {
//            val ch4PayloadInitDTO = Ch4PayloadInitDTO(createAt = System.currentTimeMillis());
//            // 获得当前登录用户
//            val userInfo = ConfigConstant.userInfo;
//            if (userInfo != null && userInfo?.dataId != null) {
//                ch4PayloadInitDTO.dataId = userInfo.dataId
//            }
//            // 获得当前云台编号对应的初次时间，如果有则使用；没有则初始化时间
//            val gimbalSerialNumber = ch4Payload.gimbalSerialNumber
//            if (!gimbalSerialNumber.isNullOrBlank()) {
//                ch4PayloadInitDTO.gimbalSerialNum = gimbalSerialNumber
//                // 获得保存的时间（如果有的话，如果没有初始化）
//                val gimbalSerialNumberTimeKey  = "initTime_$gimbalSerialNumber"
//                var initTimeStr = SharedPreferencesManager.getStringData(gimbalSerialNumberTimeKey)
//                if (initTimeStr != null) {
//                    ch4PayloadInitDTO.createAt = initTimeStr.toLong()
//                } else {
//                    SharedPreferencesManager.setStringData(gimbalSerialNumberTimeKey, "${ch4PayloadInitDTO.createAt}")
//                }
//            }
//            // 发送当前配置的服务地址http接口
//            viewModelScope.launch(Dispatchers.IO) {
//                try {
//                    RetrofitClient.getDeviceInitApi()
//                        .deviceInit(DeviceInitRequest.createInstance(ch4PayloadInitDTO))
//                }catch (e:Exception){
//                    AppLog.e("BaseInfoVM", "deviceInitApi error", e)
//                }
//            }
//            // 发送当前初始化的mqtt服务消息
//            mqttManager.syncProductEvent(ch4PayloadInitDTO, ConstantUtil.MQTT_METHOD_SYNC_DEVICE_INIT)
//        } catch (e:Exception) {
//            AppLog.e("BaseInfoVM", "handleCh4PayloadInitSync error", e)
//        }
//
//    }

//    /**
//     * 航线状态变化，记录飞行数据和航线的关联关系数据
//     * @param missionState 航线状态
//     * @param missionStateDTO 航线进度对象
//     */
//    fun recordWaypointWithRecord(missionState:WaypointMissionExecuteState, missionStateDTO: MissionStateDTO?){
//        // 获得版本号
//        val payloadRecord = app.payloadInfoVm.payloadRecord.value;
//        val versionKey = payloadRecord?.getVersion()
//        if (versionKey.isNullOrBlank()) {
//            return
//        }
//        // 获得当前orderId
//        val orderId = payloadRecord.getOrderId()?.toInt()
//        // 获得航线数据
//        val waypointObj = waypointMissionVm?.waypointObj?.value ?: return
//
//        val waypointId = waypointObj.waylineID
//
//        // 航线名称
//        var waypointName:String? = waypointObj.waylineName
//        viewModelScope.launch(Dispatchers.IO) {
//            // 获得航线id 航线名称等
//            try {
//                // 进入航线执行：初始化状态
//                val waypointRecordDO = WaypointRecordDO(versionKey = versionKey, waypointKey = waypointId,
//                    waypointStatus = 0, waypointName = waypointName)
//                when(missionState) {
//                    WaypointMissionExecuteState.ENTER_WAYLINE -> {
//                        waypointRecordDO.startOrderId = orderId
//                        waypointRecordService.init(waypointRecordDO);
//                    }
//                    WaypointMissionExecuteState.FINISHED -> {
//                        waypointRecordDO.waypointStatus = if(missionStateDTO!!.progress >= 100) 1 else 2
//                        waypointRecordDO.endOrderId = orderId
//                        // 航线结束，更新航线状态（中止  /结束）
//                        waypointRecordService.updateStatus(waypointRecordDO)
//                    }
//                    else -> {
//
//                    }
//                }
//            } catch (e:Exception) {
//                CrashReport.postCatchedException(e);
//            }
//        }
//
//    }

    suspend fun waypointRecordList(versionKeyList: List<String>) : List<WaypointRecordDO>{
        return flightRepository.waypointRecordList(versionKeyList)
//        return waypointRecordService.waypointRecordListWithVersion(versionKeyList);
    }

    fun possibleIndex(sourceIndex: ComponentIndexType?): ComponentIndexType? {
        if (sourceIndex == null) {
            return null
        }
        if (payloadMap.contains(sourceIndex)) {
            return sourceIndex
        }
        val possibleIndex = when(sourceIndex) {
            ComponentIndexType.LEFT_OR_MAIN -> ComponentIndexType.PORT_1
            ComponentIndexType.RIGHT -> ComponentIndexType.PORT_2
            ComponentIndexType.UP -> ComponentIndexType.PORT_3
            else -> ComponentIndexType.UNKNOWN
        }
        if(payloadMap.contains(possibleIndex)) {
            return possibleIndex
        }
        return sourceIndex
    }

}