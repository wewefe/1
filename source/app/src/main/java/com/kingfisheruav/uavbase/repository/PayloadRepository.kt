package com.kingfisheruav.uavbase.repository

import android.content.Context
import android.os.SystemClock
import com.kingfisheruav.uavbase.BuildConfig
import dji.open.pilot.client.manager.ServerState
import dji.v5.manager.aircraft.payload.data.PayloadBasicInfo
import com.kingfisheruav.uavbase.components.gimbal.PositionManager
import com.kingfisheruav.uavbase.db.entity.LocalMetharenDO
import com.kingfisheruav.uavbase.db.entity.MessageRetryDO
import com.kingfisheruav.uavbase.models.dto.Ch4PayloadInitDTO
import com.kingfisheruav.uavbase.models.dto.Ch4PayloadJsonDTO
import com.kingfisheruav.uavbase.models.dto.FlightPayloadDTO
import com.kingfisheruav.uavbase.models.dto.FlightTmpStateDTO
import com.kingfisheruav.uavbase.models.dto.HistoryWithAttitudeDTO
import com.kingfisheruav.uavbase.models.dto.MethaneAdjustRuleDTO
import com.kingfisheruav.uavbase.models.dto.PayloadDTO
import com.kingfisheruav.uavbase.models.dto.mqtt.SupplementedFrameMsgDTO
import com.kingfisheruav.uavbase.models.dto.mqtt.SupplementedMsgDTO
import com.kingfisheruav.uavbase.models.request.DeviceInitRequest
import com.kingfisheruav.uavbase.modules.GsonSingleton
import com.kingfisheruav.uavbase.page.flightSpeedCheck
import com.kingfisheruav.uavbase.services.MessageRetryService
import com.kingfisheruav.uavbase.services.MqttManager
import com.kingfisheruav.uavbase.services.MqttManager.Companion.PUB_SDATA_TOPIC_PREFIX
import com.kingfisheruav.uavbase.services.MsdkRepository
import com.kingfisheruav.uavbase.services.PayloadService
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.LogUtil
import com.kingfisheruav.uavbase.utils.ConfigConstant
import com.kingfisheruav.uavbase.utils.ConstantUtil
import com.kingfisheruav.uavbase.utils.ConstantUtil.PAYLOAD_MSG_PREFIX_NEW_MDEIA
import com.kingfisheruav.uavbase.utils.ConstantUtil.PAYLOAD_MSG_PREFIX_PAYLOAD_VERSION
import com.kingfisheruav.uavbase.utils.RetrofitClient
import com.kingfisheruav.uavbase.utils.RestartableRuntimeState
import com.kingfisheruav.uavbase.utils.MethaneCaptureMode
import com.kingfisheruav.uavbase.utils.MethaneHistoryCapture
import com.kingfisheruav.uavbase.utils.resolveAircraftShortName
import dagger.hilt.android.qualifiers.ApplicationContext
import dji.sdk.keyvalue.key.CameraKey
import dji.sdk.keyvalue.key.FlightControllerKey
import dji.sdk.keyvalue.key.GimbalKey
import dji.sdk.keyvalue.key.KeyTools
import dji.sdk.keyvalue.key.PayloadKey
import dji.sdk.keyvalue.key.RemoteControllerKey
import dji.sdk.keyvalue.value.camera.CameraType
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.sdk.keyvalue.value.common.EmptyMsg
import dji.sdk.keyvalue.value.flightcontroller.MultiGimbalSyncControlInfo
import dji.sdk.keyvalue.value.gimbal.GimbalAngleRotation
import dji.sdk.keyvalue.value.gimbal.GimbalAngleRotationMode
import dji.sdk.keyvalue.value.gimbal.GimbalCalibrationState
import dji.sdk.keyvalue.value.gimbal.GimbalSpeedRotation
import dji.sdk.keyvalue.value.product.ProductType
import dji.sdk.keyvalue.value.remotecontroller.RemoteControllerType
import dji.v5.common.callback.CommonCallbacks
import dji.v5.common.callback.CommonCallbacks.CompletionCallback
import dji.v5.common.callback.CommonCallbacks.CompletionCallbackWithParam
import dji.v5.common.error.IDJIError
import dji.v5.manager.KeyManager
import dji.v5.manager.aircraft.payload.PayloadCenter
import dji.v5.manager.aircraft.payload.PayloadIndexType
import dji.v5.manager.aircraft.payload.listener.PayloadDataListener
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import dji.v5.ux.mapkit.core.models.DJILatLng
import dji.v5.ux.util.SharedPreferencesManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import java.nio.charset.Charset
import java.text.SimpleDateFormat
import java.util.concurrent.ConcurrentHashMap
import java.util.Calendar
import java.util.UUID
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import com.kingfisheruav.uavbase.db.entity.PhotoGenerationReceipt
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

/**
 * 负载处理库：
 *      监听负载在线状态，定义负载列表；
 *      定义甲烷负载
 */
@OptIn(FlowPreview::class)
@Singleton
class PayloadRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val flightRepository: FlightRepository,
    private val msdkRepository: MsdkRepository,
    private val mqttManager: MqttManager,
    private val messageRetryService: MessageRetryService,
    private val payloadService: PayloadService,
) {
    companion object {
        private const val TAG = "PayloadRepository"
    }

    /**
     * 开机期间保存的负载名称(有效名称)
     *
     */
    val tmpPayloadNameMap = ConcurrentHashMap<ComponentIndexType, String>()

    /**
     * 负载角度调整中
     */
    private val _gimbalAdjusting = MutableStateFlow(false)
    val gimbalAdjusting: StateFlow<Boolean> = _gimbalAdjusting.asStateFlow()

    /**
     * 是否限制云台角度
     */
    private val _isLimitGimbal = MutableStateFlow(false)
    val isLimitGimbal: StateFlow<Boolean> = _isLimitGimbal.asStateFlow()

    /**
     * 限制云台角度
     */
    private val _limitGimbalYaw = MutableStateFlow(0.0)
    val limitGimbalYaw: StateFlow<Double> = _limitGimbalYaw.asStateFlow()

    /**
     * 甲烷图块范围，默认10米
     */
    private val _methaneScanRange = MutableStateFlow(10)
    val methaneScanRange: StateFlow<Int> = _methaneScanRange.asStateFlow()


    /**
     * 甲烷数据是否使用实际位置发送
     */
    private val _methaneUseRealPosition = MutableStateFlow(false)
    val methaneUseRealPosition: StateFlow<Boolean> = _methaneUseRealPosition.asStateFlow()


    // 监听器holder
    private val baseHolder = Any()

    private val runtimeState = RestartableRuntimeState()
    private var scope = createRuntimeScope()
    private val payloadOfflineConfirmJobs = mutableMapOf<ComponentIndexType, Job>()
    private val payloadOfflineConfirmDelayMs = 10_000L
    private val cameraConnectedIndexes = ConcurrentHashMap.newKeySet<ComponentIndexType>()
    private val payloadBasicInfoConnectedIndexes = ConcurrentHashMap.newKeySet<ComponentIndexType>()

    /**
     * 负载甲烷数据最新记录
     */
    private val _payloadMap = MutableStateFlow<Map<ComponentIndexType,PayloadDTO>>(emptyMap())
    val payloadMap: StateFlow<Map<ComponentIndexType,PayloadDTO>> = _payloadMap.asStateFlow()

    /**
     * 甲烷负载位置:null表示没有甲烷负载
     */
    private val _ch4ComponentIndex = MutableStateFlow<ComponentIndexType?>(null)
    val ch4ComponentIndex: StateFlow<ComponentIndexType?> = _ch4ComponentIndex.asStateFlow()
    internal val alarmSnapshotInitialization = AlarmSnapshotInitialization<PayloadIndexType>()
    internal data class AlarmPhotoEvent(val candidate: AlarmPhotoPolicy.Candidate, val record: Ch4PayloadJsonDTO)
    private val _alarmPhotoEvents = MutableSharedFlow<AlarmPhotoEvent>()
    internal val alarmPhotoEvents = _alarmPhotoEvents.asSharedFlow()

    @Synchronized
    internal fun refreshAlarmPhotoThreshold(): Int? {
        val configured = SharedPreferencesManager.getStringData(ConstantUtil.SHR_FILTER_RULE_CH4_VALUE_KEY)
        val value = AlarmPhotoPolicy.effectiveThreshold(configured?.toIntOrNull(), ConstantUtil.sensitivityDetails().validRangeLeft)
        alarmSnapshotInitialization.photos.setThreshold(value)
        return value
    }

    /**
     * 冗余甲烷负载对象，null表示没有甲烷负载
     */
    private val _ch4Payload = MutableStateFlow<PayloadDTO?>(null)
    val ch4Payload: StateFlow<PayloadDTO?> = _ch4Payload.asStateFlow()

    /**
     * 负载版本号map
     */
    private val _payloadVersionMap = MutableStateFlow<Map<ComponentIndexType, String>>(emptyMap())

    /**
     * 甲烷负载消息对象
     */
    private val _ch4PayloadRecord = MutableStateFlow<Ch4PayloadJsonDTO?>(null)
    val ch4PayloadRecord: StateFlow<Ch4PayloadJsonDTO?> = _ch4PayloadRecord.asStateFlow()

    /**
     * 甲烷负载消息（数据过滤后的数据）
     */
    private val _ch4PayloadCleanRecord = MutableStateFlow<Ch4PayloadJsonDTO?>(null)
    val ch4PayloadCleanRecord: StateFlow<Ch4PayloadJsonDTO?> = _ch4PayloadCleanRecord.asStateFlow()

    /**
     * 甲烷负载消息（过滤后的数据库对象）
     */
    private val _ch4PayloadDbRecord = MutableStateFlow<LocalMetharenDO?>(null)
    val ch4PayloadDbRecord: StateFlow<LocalMetharenDO?> = _ch4PayloadDbRecord.asStateFlow()

    /**
     * 负载监听消息：mediaFile回调消息
     */
    private val _mediaFileMsg = MutableStateFlow<String?>(null)
    val mediaFileMsg: StateFlow<String?> = _mediaFileMsg.asStateFlow()

    private val photoProcessId = UUID.randomUUID().toString()
    @Volatile private var photoHardwareBinding: Pair<String, String>? = null
    private val photoNotices = Channel<PayloadPhotoNotice>(128)
    internal val payloadPhotos = photoNotices.receiveAsFlow()

    private fun photoBinding(): String? = alarmSnapshotInitialization.connection.value?.let {
        "binding:$photoProcessId:${it.generation}"
    }

    internal fun samePhotoSource(receipt: PhotoGenerationReceipt): Boolean {
        val payload = ch4Payload() ?: return false
        if (payload.componentIndexType?.name != receipt.port) return false
        val binding = photoBinding() ?: return false
        val serial = payload.gimbalSerialNumber?.takeIf { it.isNotBlank() }
            ?: photoHardwareBinding?.takeIf { it.first == binding }?.second
        return receipt.origin == binding || (serial != null && receipt.origin == "hardware:$serial")
    }

    internal fun missingPhotoVersion(receipt: PhotoGenerationReceipt): String? {
        if (!samePhotoSource(receipt)) return null
        return ch4PayloadRecord.value?.takeIf { it.getOrderId() == receipt.order }?.getVersion()
    }

    private suspend fun capturePhotoNotice(index: ComponentIndexType, frame: String): Boolean {
        if (_ch4Payload.value?.isCamera == false) return false
        val file = PayloadPhotoFile.parse(frame) ?: return false
        val generation = messageRetryService.photoClearGeneration
        val binding = photoBinding() ?: return false
        val hardware = _payloadMap.value[index]?.gimbalSerialNumber?.takeIf { it.isNotBlank() }
            ?.also { photoHardwareBinding = binding to it }
            ?: photoHardwareBinding?.takeIf { it.first == binding }?.second
        val origin = hardware?.let { "hardware:$it" } ?: binding
        val packet = ch4PayloadRecord.value
        val version = packet?.getVersion()
        val now = System.currentTimeMillis()
        val receipt = PhotoGenerationReceipt(
            PhotoGenerationReceipt.key(origin, index.name, file.name, file.index, file.order),
            origin, index.name, file.name, file.index, file.order, mqttManager.currentGatewaySn(),
            version, packet?.sourceVersion, staticMediaOrigin(version, file.order), now, now + 3_000,
            flyingAtReceipt = flightRepository.isFlying.value
        )
        photoNotices.send(PayloadPhotoNotice(receipt, binding, generation))
        return true
    }


    /**
     * 多云台同步
     */
    private val _multiGimbalSync = MutableStateFlow(false)
    val multiGimbalSync: StateFlow<Boolean> = _multiGimbalSync.asStateFlow()

    /**
     * 选择的默认用来拍照的负载
     */
    private val _ch4AlarmTakePhotoPayload = MutableStateFlow<ComponentIndexType?>(null)
    val ch4AlarmTakePhotoPayload: StateFlow<ComponentIndexType?> = _ch4AlarmTakePhotoPayload.asStateFlow()

    /**
     * 甲烷过滤规则
     */
    private val _methaneAdjustRule = MutableStateFlow<MethaneAdjustRuleDTO?>(null)
    val methaneAdjustRule: StateFlow<MethaneAdjustRuleDTO?> = _methaneAdjustRule.asStateFlow()


    // 甲烷记录的老版本号
    var recordSourceVersion: String? = null

    // 并发安全
    private val mutex = Mutex()

    /**
     * 同步mqtt消息失败次数
     */
    private val _mqttSyncFailedCount = MutableStateFlow(0)
    val mqttSyncFailedCount: StateFlow<Int> = _mqttSyncFailedCount.asStateFlow()

    /**
     * 同步ch4负载信息job
     */
    private val debounceJobs = mutableMapOf<ComponentIndexType, Job>()
    private val receiveDispatcher = Dispatchers.IO.limitedParallelism(1)
    private var subscriptions: MethaneSubscriptions<PayloadIndexType>? = null
    private var displayGeneration = 0L
    private var displayPort: PayloadIndexType? = null
    private var displayManager: dji.v5.manager.interfaces.IPayloadManager? = null
    private val _liveFrame = MutableStateFlow(MethaneLiveFrame(0, null))
    internal val liveFrame = _liveFrame.asStateFlow()
    private val _methaneHealth = MutableStateFlow(MethaneHealth(MethanePhase.WAITING_PAYLOAD))
    internal val methaneHealth = _methaneHealth.asStateFlow()

    init {
        startRuntime("init")
    }

    private fun createRuntimeScope(): CoroutineScope {
        return CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

    @Synchronized
    internal fun startRuntime(source: String) {
        if (!runtimeState.markRuntimeStarted()) {
            AppLog.d(TAG, "payload runtime already started source=$source")
            return
        }
        if (scope.coroutineContext[Job]?.isActive != true) {
            scope = createRuntimeScope()
        }
        AppLog.i(TAG, "payload runtime start source=$source")
        scope.launch {
            // 监听飞机连接状态
            flightRepository.flightControllerConnection.debounce(1000).collect {
                if (it) {
                    // 启动负载相关的监听
                    startPayloadListener()
                } else {
                    // 停止监听负载在线状态
                    stopPayloadListener()
                }
            }
        }

        scope.launch {
            _payloadMap.debounce(1000).collect { payloadMap ->
                // 验证负载数量，定义云台参数
                checkAndSetMultiGimbalSync(payloadMap)

                defineFlightDataPayload(payloadMap)
            }
        }

        scope.launch {
            flightRepository.productType.collect { productType ->
                if (productType != ProductType.DJI_MATRICE_400) return@collect
                val index = _ch4ComponentIndex.value ?: return@collect
                val payload = _payloadMap.value[index] ?: return@collect
                if (payload.productName != "BL-CH4 400") {
                    AppLog.i(TAG, "correct methane payload name for M400 index=$index old=${payload.productName}")
                    tmpPayloadNameMap[index] = "BL-CH4 400"
                    updatePayload(index) { it.copy(productName = "BL-CH4 400") }
                }
            }
        }

        scope.launch {
            //15秒内没有数据更新才执行
            subMultiGimbalSync()
        }

        val runtime = scope
        runtime.launch(receiveDispatcher) {
            combine(msdkRepository.pilotSession, msdkRepository.registerState,
                flightRepository.flightControllerConnection, msdkRepository.pilotServerState
            ) { session, registered, flight, pilot ->
                (if (registered && flight) session else 0L) to (pilot == ServerState.INCOMPATIBLE)
            }.distinctUntilChanged().collectLatest { (session, _) ->
                if (session == 0L) {
                    resetLiveDisplay(0L, waitingHealth())
                } else {
                    runMethaneSession(session, runtime)
                }
            }
        }
    }

//        scope.launch{
//            _ch4ComponentIndex.collect{
//                val ch4Payload = _payloadMap.value[it]
//                AppLog.d(TAG, "ch4ComponentIndex $it ${_payloadMap.value} $ch4Payload")
//
//                if (ch4Payload != null) {
//                    // 触发甲烷设备后续逻辑
//                    ch4PayloadInit(ch4Payload)
//                } else {
//                    _ch4Payload.value = null
//                }
//            }
//        }

    fun restartRuntimeIfNeeded(source: String = "manual") {
        startRuntime(source)
        if (flightRepository.flightControllerConnection.value) {
            startPayloadListener()
        }
    }

    private fun cancelPayloadOfflineConfirm(index: ComponentIndexType) {
        synchronized(payloadOfflineConfirmJobs) { payloadOfflineConfirmJobs.remove(index)?.cancel() }
    }

    private fun schedulePayloadOfflineConfirm(index: ComponentIndexType, source: String) {
        val session = msdkRepository.pilotSession.value
        synchronized(payloadOfflineConfirmJobs) {
            payloadOfflineConfirmJobs.remove(index)?.cancel()
            payloadOfflineConfirmJobs[index] = scope.launch(receiveDispatcher) {
                delay(payloadOfflineConfirmDelayMs)
                synchronized(payloadOfflineConfirmJobs) {
                    if (payloadOfflineConfirmJobs[index] !== coroutineContext[Job]) return@launch
                    payloadOfflineConfirmJobs.remove(index)
                    if (source == "payload_basic_info" && session != msdkRepository.pilotSession.value) return@launch
                    AppLog.d(TAG, "confirm payload offline $index from $source")
                    LogUtil.recordLog("payload_offline_confirmed index=$index source=$source")
                    removePayload(index)
                }
            }
        }
    }

    // 甲烷测距前面的数值
    var methaneDcList = mutableListOf<Double>()


    fun setMethaneUseRealPosition(data: Boolean) {
        _methaneUseRealPosition.value = data
    }

        /**
     * 数据版本号响应对象
     *
     */
    private val _dataVersion = MutableStateFlow<String?>(null)
    val dataVersion : StateFlow<String?> = _dataVersion.asStateFlow()

    fun setMethaneAdjustRule(data: MethaneAdjustRuleDTO?) {
        _methaneAdjustRule.value = data
        refreshAlarmPhotoThreshold()
    }
    fun updateDataVersion(version: String?) {
        _dataVersion.value = version
    }

    fun updatePayloadVersion(index: ComponentIndexType, version: String) {
        if (_payloadVersionMap.value[index] == version) {
            // 不进行更新
            return
        }
        _payloadVersionMap.update{ oldMap ->
            oldMap + (index to version)
        }
        AppLog.d(TAG, "updatePayloadVersion $index $version")
        updatePayload(index){ payloadDTO ->
            payloadDTO.copy(
                payloadVersion = version
            )
        }
    }

    fun addMethaneDcList(newDcValue: Double) {
        if (methaneDcList.size > 10) {
            methaneDcList.removeAt(0)
        }
        methaneDcList.add(newDcValue)
    }

    fun ch4Payload(): PayloadDTO? {
        return _payloadMap.value[_ch4ComponentIndex.value]
    }

    fun isCh4PayloadIndex(index: ComponentIndexType): Boolean {
        return _ch4ComponentIndex.value == index || _ch4Payload.value?.componentIndexType == index
    }

    fun setCh4AlarmTakePhotoPayload(index: ComponentIndexType) {
        _ch4AlarmTakePhotoPayload.value = index
    }

    /**
     * 获得用来告警拍照的负载
     */
    fun getCh4AlarmTakePhotoPayload(): ComponentIndexType {
        if (_ch4AlarmTakePhotoPayload.value != null) {
            return _ch4AlarmTakePhotoPayload.value!!
        }
        val ch4Payload = _payloadMap.value[_ch4ComponentIndex.value]
        if (ch4Payload?.componentIndexType != null && ch4Payload.isCamera) {
            return ch4Payload.componentIndexType!!
        }
        return ComponentIndexType.LEFT_OR_MAIN
    }

    /**
     * 甲烷负载连接后的初始化操作
     * 同步时间
     * 同步过滤规则
     * 订阅甲烷云台的序列号
     */
    fun ch4PayloadInit(ch4Payload: PayloadDTO) {
        scope.launch {
            AppLog.d(TAG, "ch4PayloadInit $ch4Payload")
            // 定义版本号
            if (ch4Payload.payloadVersion.isNullOrBlank()) {
                ch4Payload.componentIndexType?.let{
                    val payloadVersion = _payloadVersionMap.value[it]
                    if (payloadVersion != null) {
                        updatePayloadVersion(it, payloadVersion)
                    }
                    ch4Payload.payloadVersion = payloadVersion
                }
            }
            _ch4Payload.value = ch4Payload


            ch4Payload.componentIndexType?.let{
                debounceJobs[it]?.cancel()
                debounceJobs[it] = scope.launch {
                    delay(1000L)
                    var delayTime = 3000L
                    repeat(5) { index ->
                        syncTimeToPayload(ch4Payload)

                        syncCh4FilterToPayload(ch4Payload)

                        // 获得云台序列号，进行同步
                        syncGimbalSerialNumber(ch4Payload)
                        delay(delayTime*(index+1))
                    }
                }
            }
        }
    }

    fun syncGimbalSerialNumber(ch4Payload: PayloadDTO) {
        if (ch4Payload.isGimbalConnected && ch4Payload.gimbalSerialNumber.isNullOrBlank()) {
            KeyManager.getInstance().getValue(KeyTools.createKey(GimbalKey.KeySerialNumber,
            ch4Payload
                .componentIndexType!!))?.let{
                    val source = _payloadMap.value[ch4Payload.componentIndexType!!]
                    if (source?.gimbalSerialNumber != it) {
                        AppLog.d(TAG, "syncGimbalSerialNumber $ch4Payload")

                        updatePayload(ch4Payload.componentIndexType!!){ payloadDTO ->
                            payloadDTO.copy(gimbalSerialNumber = it)
                        }
                    }
                handleCh4PayloadInitSync(ch4Payload, it)
            }
        }
    }

    /**
     * 触发同步云台数据到云平台（国外/国内都发送）
     */
    fun handleCh4PayloadInitSync(ch4Payload:PayloadDTO, gimbalSerialNumber:String) {
        try {
            val ch4PayloadInitDTO = Ch4PayloadInitDTO(createAt = System.currentTimeMillis());
            // 获得当前登录用户
            val userInfo = ConfigConstant.userInfo;
            if (userInfo != null && userInfo?.dataId != null) {
                ch4PayloadInitDTO.dataId = userInfo.dataId
            }
            // 获得当前云台编号对应的初次时间，如果有则使用；没有则初始化时间
//            val gimbalSerialNumber = ch4Payload.gimbalSerialNumber
            if (gimbalSerialNumber.isNotBlank()) {
                ch4PayloadInitDTO.gimbalSerialNum = gimbalSerialNumber
                // 获得保存的时间（如果有的话，如果没有初始化）
                val gimbalSerialNumberTimeKey  = "initTime_$gimbalSerialNumber"
                var initTimeStr = SharedPreferencesManager.getStringData(gimbalSerialNumberTimeKey)
                if (initTimeStr != null) {
                    ch4PayloadInitDTO.createAt = initTimeStr.toLong()
                } else {
                    SharedPreferencesManager.setStringData(gimbalSerialNumberTimeKey, "${ch4PayloadInitDTO.createAt}")
                }
            }
            // 发送当前配置的服务地址http接口
            scope.launch(Dispatchers.IO) {
                try {
                    RetrofitClient.getDeviceInitApi()
                        .deviceInit(DeviceInitRequest.createInstance(ch4PayloadInitDTO))
                }catch (e:Exception){
                    AppLog.e("BaseInfoVM", "deviceInitApi error", e)
                }
            }
            // 发送当前初始化的mqtt服务消息
            mqttManager.syncProductEvent(ch4PayloadInitDTO, ConstantUtil.MQTT_METHOD_SYNC_DEVICE_INIT)
        } catch (e:Exception) {
            AppLog.e("BaseInfoVM", "handleCh4PayloadInitSync error", e)
        }

    }

    /**
     * 同步甲烷过滤规则到负载（同步负载的规则： 灵敏度对应的甲烷过滤规则  + 本地过滤规则合并后的规则数据）
     */
    fun syncCh4FilterToPayload(payloadDTO: PayloadDTO) {
        try {
            // 获得当前过滤规则
//                    val filterCdValueStr = SharedPreferencesManager.getStringData(ConstantUtil.SHR_FILTER_RULE_CD_VALUE_KEY) ?: ""
//                    val filterCh4NumStr = SharedPreferencesManager.getStringData(ConstantUtil.SHR_FILTER_RULE_CH4_SAMPLE_NUM_KEY) ?: ""
            // 强制定义：样本数量/光强值 = null，之后过滤规则只使用甲烷浓度过滤20251119
            var filterCdValue:Int? = null
            var filterCh4Num:Int? = null
            val filterCh4Left = refreshAlarmPhotoThreshold()
            val connection = alarmSnapshotInitialization.connection.value?.takeIf { it.port == payloadDTO.payloadIndexType }
            val photoFilter = connection?.let { alarmSnapshotInitialization.photos.filterFor(it.generation) }
                ?.takeIf { it.value == filterCh4Left }
            // 获得当前灵敏度过滤规则
            val sensitivityDetail = ConstantUtil.sensitivityDetails()
            // 强制规则： 样本数量大于3, 并且甲烷高于200ppm.m
            if (sensitivityDetail.limitHz != null && (filterCh4Num == null || filterCh4Num < sensitivityDetail.limitHz)) {
                filterCh4Num = sensitivityDetail.limitHz
            }

            // 消息格式：syncCh4Filter:{甲烷浓度左边界阈值},{甲烷浓度右边界阈值},{光强过滤值最低阈值},{光强强制生效阈值},{甲烷样本数量阈值}
            var sendMsg = "syncCh4Filter:"+(filterCh4Left ?: "")+",,"+(filterCdValue?:"")+",,"+(filterCh4Num?:"")+",";
            val ch4PayloadManager =
                PayloadCenter.getInstance().payloadManager.get(payloadDTO.payloadIndexType)
            ch4PayloadManager?.sendDataToPayload(
                sendMsg.toByteArray(Charset.defaultCharset()),
                object : CompletionCallback {
                    override fun onSuccess() {
                        photoFilter?.let(alarmSnapshotInitialization.photos::filterSent)
                        AppLog.i("BaseInfoVm", "syncCh4Filter $sendMsg success")
                    }

                    override fun onFailure(p0: IDJIError) {
                        AppLog.i("BaseInfoVm", "syncCh4Filter $sendMsg failure")
                    }

                })
        } catch (e: Exception) {
            AppLog.e("syncTimeToPayload", "syncTimeToPayload error", e)
        }
    }

    /**
     * 同步时间到甲烷检测仪
     */
    fun syncTimeToPayload(payloadDTO: PayloadDTO) {
            try {
                val ch4PayloadManager =
                    PayloadCenter.getInstance().payloadManager.get(payloadDTO.payloadIndexType)
                var sendMsg =
                    "syncDateTime:" + SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(Date())
                ch4PayloadManager?.sendDataToPayload(
                    sendMsg.toByteArray(Charset.defaultCharset()),
                    object : CompletionCallback {
                        override fun onSuccess() {
                            AppLog.i(TAG, "syncTimeToPayload $sendMsg success")
                        }

                        override fun onFailure(p0: IDJIError) {
                            AppLog.i(TAG, "syncTimeToPayload $sendMsg failure")
                        }
                    })
            } catch (e: Exception) {
                AppLog.e(TAG, "syncTimeToPayload error", e)
            }
    }

    fun defineFlightDataPayload(payloadsMap: Map<ComponentIndexType, PayloadDTO>) {
        val payloadList = mutableMapOf<String, FlightPayloadDTO>()
//        ConstantUtil.latestFlightState.flightStateDTO.payloadList.clear()
        payloadsMap.values.forEach { payloadDTO ->
            // 获得相机的镜头范围
            val payloadPositionInt = when(payloadDTO.componentIndexType) {
                ComponentIndexType.LEFT_OR_MAIN -> 0
                ComponentIndexType.RIGHT -> 1
                ComponentIndexType.UP -> 2
                ComponentIndexType.UP_TYPE_C -> 3
                else -> 9
            }
            val flightPayload = FlightPayloadDTO("89-0-${payloadPositionInt}", if(payloadDTO.isCamera == true) "camera" else "payload")
            if (payloadDTO.isCamera == true) {
                val lensRange:MutableList<String> = mutableListOf()
                val lensResult = KeyManager.getInstance().getValue(KeyTools.createKey(CameraKey.KeyCameraVideoStreamSourceRange, ComponentIndexType.LEFT_OR_MAIN))
                lensResult?.let {
                    lensRange.add(it.toString())
                }
                flightPayload.videoLens = lensRange
                payloadList[flightPayload.index] = flightPayload
//                ConstantUtil.latestFlightState.flightStateDTO.payloadList[flightPayload.index] = flightPayload
            }
        }
        flightRepository.updateUavInfo {
            copy(
                payloadList = payloadList
            )
        }
    }

    fun setMultiGimbalSync(syncState: Boolean) {
        _multiGimbalSync.value = syncState
    }

    suspend fun subMultiGimbalSync() {
        _multiGimbalSync.debounce(15000).collect { syncState ->
            // 验证负载数量，定义云台参数
            if (syncState) {
                val payloadMaps = _payloadMap.value.values.toList()
                // 云台负载数量
                val gimbalPayloads: MutableList<ComponentIndexType> = mutableListOf()
                payloadMaps.forEach { payload ->
                    if (payload.isGimbalConnected) {
                        gimbalPayloads.add(payload.componentIndexType!!)
                    }
                }
                if (gimbalPayloads.size > 1) {
                    KeyManager.getInstance().performAction(KeyTools.createKey(FlightControllerKey.KeyStartMultiGimbalSyncControl), MultiGimbalSyncControlInfo(
                        gimbalPayloads
                    ),
                        object: CompletionCallbackWithParam<EmptyMsg> {
                            override fun onSuccess(p0: EmptyMsg?) {
                                AppLog.i("mainactivity", "multigimbal sync success")
                            }

                            override fun onFailure(p0: IDJIError) {
                                AppLog.i("mainactivity", "multigimbal sync control failure $p0")
                            }
                        })
                }
            } else {
                KeyManager.getInstance().performAction(KeyTools.createKey(FlightControllerKey.KeyStopMultiGimbalSyncControl),
                    object: CompletionCallbackWithParam<EmptyMsg> {
                        override fun onSuccess(p0: EmptyMsg?) {
                            AppLog.i("mainactivity", "multigimbal stop sync success")
                        }

                        override fun onFailure(p0: IDJIError) {
                            AppLog.i("mainactivity", "multigimbal stop sync control failure $p0")
                        }
                    })
            }
        }
    }

    /**
     * 验证连接负载数量，如果超过两个设置负载同步/且如果包含甲烷设备：设置旋转限位
     */
    fun checkAndSetMultiGimbalSync(payloadMaps: Map<ComponentIndexType, PayloadDTO>) {
        // 云台负载数量
        val gimbalPayloads: MutableList<PayloadDTO> = mutableListOf()

        val ch4Payload = payloadMaps[_ch4ComponentIndex.value]
        payloadMaps.values.forEach { payload ->
            if (payload.isGimbalConnected) {
                gimbalPayloads.add(payload)
            }
        }

        if (ch4Payload != null && ch4Payload.isGimbalConnected) {
            if (!ch4Payload.ch4PayloadGimbalIsMain) {
                KeyManager.getInstance().setValue(KeyTools.createKey(RemoteControllerKey.KeyControllingGimbal),
                    ch4Payload.componentIndexType!!,
                    object: CompletionCallback {
                        override fun onSuccess() {
                            // 判断是否有变化，进行定义
                            AppLog.d(TAG, "set KeyControllingGimbal ch4Payload")
                            if (_payloadMap.value[ch4Payload.componentIndexType!!]?.ch4PayloadGimbalIsMain != true) {
                                updatePayload(ch4Payload.componentIndexType!!){ oldPayload ->
                                    oldPayload.copy(
                                        ch4PayloadGimbalIsMain = true
                                    )
                                }
                            }

                            AppLog.d("BaseInfoVM", "set KeyControllingGimbal success")
                        }

                        override fun onFailure(p0: IDJIError) {
                            AppLog.e("BaseInfoVM", "set KeyControllingGimbal error $p0")

                        }
                    })
            }
            // 如果甲烷负载+多云台则设置云台同步
            if (gimbalPayloads.size > 1) {
                _multiGimbalSync.value = true
                _limitGimbalYaw.value = 60.0
            } else {
                _limitGimbalYaw.value = 0.0
                _multiGimbalSync.value = false
            }
        }


//
//        var connectedPayloads:MutableList<PayloadDTO> = mutableListOf()
//        var payloadWithCh4:PayloadDTO? = null
//
//
//        for (payload in payloads) {
//            if (payload.isConnected && payload.isReady) {
//                connectedPayloads.add(payload)
//                if (ch4Payload.value?.componentIndexType == payload.componentIndexType) {
//                    // 表示是ch4甲烷负载
//                    payloadWithCh4 = payload
//                }
////                if (payload.productName == "甲烷检测仪" || payload.productName == "RV1106" || payload.productName.contains(
////                        "甲烷"
////                    ) || payload.productName.contains("CH4")
////                ) {
////                    payloadWithCh4 = payload
////                }
//            }
//        }
//        if (payloadWithCh4 != null && !gimbalControllSetState) {
//            // 设置云台控制权
//            var ch4PayloadIndex = payloadWithCh4.componentIndexType
////            ch4PayloadIndex = ComponentIndexType.LEFT_OR_MAIN
//            KeyManager.getInstance().setValue(KeyTools.createKey(RemoteControllerKey.KeyControllingGimbal), ch4PayloadIndex,
//                object: CompletionCallback {
//                    override fun onSuccess() {
//                        gimbalControllSetState = true
//                        AppLog.d("BaseInfoVM", "set KeyControllingGimbal success")
//                    }
//
//                    override fun onFailure(p0: IDJIError) {
//                        AppLog.e("BaseInfoVM", "set KeyControllingGimbal error $p0")
//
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
    }

    fun startPayloadListener() {
        if (!runtimeState.markListenerStarted()) {
            AppLog.d(TAG, "startPayloadListener skipped: already started")
            return
        }
        AppLog.i(TAG, "startPayloadListener")
        tmpPayloadNameMap.clear()
        // 云台相对机头偏航角必须与 FlightRepository 的云台姿态使用同一索引。
        val gimbalIndex = if (flightRepository.productType.value == ProductType.DJI_MATRICE_400) {
            ComponentIndexType.PORT_1
        } else {
            ComponentIndexType.LEFT_OR_MAIN
        }
        KeyManager.getInstance().listen(
            KeyTools.createKey(GimbalKey.KeyYawRelativeToAircraftHeading, gimbalIndex),
            baseHolder) { ov, nv ->
            AppLog.d(TAG, "KeyYawRelativeToAircraftHeading index=$gimbalIndex value=$nv")
            nv?.let {
                val newUavInfo = flightRepository.updateUavInfo {
                    copy(
                        gimbalHeadingYaw = nv
                    )
                }
//                val headingYaw = nv
//                ConstantUtil.latestFlightState.flightStateDTO.gimbalAttr.headingYaw = nv

                // 判断增加限位
                if (_isLimitGimbal.value && !_gimbalAdjusting.value) {
                    if (nv > _limitGimbalYaw.value) {
                        _gimbalAdjusting.value = true
                        val gimbalAngleRotation = GimbalAngleRotation()
                        gimbalAngleRotation.mode = GimbalAngleRotationMode.ABSOLUTE_ANGLE
                        gimbalAngleRotation.duration = 1.0
                        gimbalAngleRotation.yaw = limitGimbalYaw.value
                        gimbalAngleRotation.pitch = newUavInfo.gimbalPitch
                        gimbalAngleRotation.roll = newUavInfo.gimbalRoll

                        val speedRotaion = GimbalSpeedRotation()
                        speedRotaion.yaw = -20.0
                        KeyManager.getInstance().performAction(KeyTools.createKey(GimbalKey.KeyRotateBySpeed), speedRotaion,
                            object:CompletionCallbackWithParam<EmptyMsg> {
                                override fun onSuccess(p0: EmptyMsg?) {
                                    KeyManager.getInstance()
                                        .performAction(KeyTools.createKey(GimbalKey.KeyRotateByAngle), gimbalAngleRotation, object :
                                            CommonCallbacks.CompletionCallbackWithParam<EmptyMsg> {
                                            override fun onSuccess(p0: EmptyMsg?) {
                                                _gimbalAdjusting.value = false
                                            }
                                            override fun onFailure(p0: IDJIError) {
                                                _gimbalAdjusting.value = false
                                            }
                                        })
                                }

                                override fun onFailure(p0: IDJIError) {
//                                    AppLog.i("MainActivity", "gimbalAttr $nv")

                                }

                            })

                    } else if (nv < -_limitGimbalYaw.value) {
                        _gimbalAdjusting.value = true
                        val gimbalAngleRotation = GimbalAngleRotation()
                        gimbalAngleRotation.mode = GimbalAngleRotationMode.ABSOLUTE_ANGLE
                        gimbalAngleRotation.duration = 1.0
                        gimbalAngleRotation.yaw = -_limitGimbalYaw.value
                        gimbalAngleRotation.pitch = newUavInfo.gimbalPitch
                        gimbalAngleRotation.roll = newUavInfo.gimbalRoll
                        val speedRotaion = GimbalSpeedRotation()
                        speedRotaion.yaw = 20.0
                        KeyManager.getInstance().performAction(KeyTools.createKey(GimbalKey.KeyRotateBySpeed), speedRotaion,
                            object:CompletionCallbackWithParam<EmptyMsg> {
                                override fun onSuccess(p0: EmptyMsg?) {
                                    KeyManager.getInstance()
                                        .performAction(KeyTools.createKey(GimbalKey.KeyRotateByAngle), gimbalAngleRotation, object :
                                            CommonCallbacks.CompletionCallbackWithParam<EmptyMsg> {
                                            override fun onSuccess(p0: EmptyMsg?) {
                                                _gimbalAdjusting.value = false
                                            }
                                            override fun onFailure(p0: IDJIError) {
                                                _gimbalAdjusting.value = false
                                            }
                                        })
                                }

                                override fun onFailure(p0: IDJIError) {
                                }

                            })
                    }
                }
            }
        }

        // 监听所有位置相机连接状态，云台连接状态
        ComponentIndexType.entries.forEach { index ->
            // 相机连接状态
            KeyManager.getInstance()
                .listen(KeyTools.createKey(CameraKey.KeyConnection, index), baseHolder) { ov1, v1 ->
                    AppLog.i(TAG, "CameraKey ${index} KeyConnection $ov1 $v1")
                    // 如果连接则定义到payloadMap中，获得相机类型，获得云台状态
                    if (v1 == true) {
                        cameraConnectedIndexes.add(index)
                        cancelPayloadOfflineConfirm(index)
                        // 获得相机类型
                        val cameraType = KeyManager.getInstance().getValue(KeyTools.createKey(CameraKey.KeyCameraType,
                        index))
                        // 获得云台连接状态
                        val gimbalConnection = KeyManager.getInstance().getValue(KeyTools.createKey(GimbalKey.KeyConnection,
                        index))

                        var productName = defineProductNameForCameraType(cameraType)

                        // 判断如果飞机连接过程中的产品名称已经有了，则在此直接定义
                        tmpPayloadNameMap[index]?.let{
                            productName = it
                        }
                        // 判断是否甲烷设备，定义甲烷的负载位置
                        checkCh4Payload(index, productName)
                        if (_payloadMap.value.containsKey(index)) {
                            // 更新
                            updatePayload(index) { payloadDTO ->
                                payloadDTO.copy(
                                    isConnected = true,
                                    isCamera = true,
                                    isGimbalConnected = gimbalConnection ?: false,
                                    isReady = cameraType != null,
                                    cameraType = cameraType,
                                    componentIndexType = index,
                                    payloadIndexType = PayloadIndexType.find(index.value()),
                                    productName = if(payloadDTO.productName.isBlank() || productName != CameraType.PAYLOAD.name)
                                        productName else payloadDTO.productName,
                                    payloadIndexName = componentTransName(index)
                                )
                            }
                        } else {
                            // 添加
                            putPayload(PayloadDTO(
                                isConnected = true,
                                isGimbalConnected = gimbalConnection ?: false,
                                isReady = cameraType != null,
                                isCamera = true,
                                cameraType = cameraType,
                                componentIndexType = index,
                                payloadIndexType = PayloadIndexType.find(index.value()),
                                productName = productName,
                                payloadIndexName = componentTransName(index)
                            ))
                        }
                        // 添加psdk版本号监听
                        addPayloadVersionListener(index)
                        // 如果云台连接，则定义云台相关监听
                        if (gimbalConnection == true) {
                            addGimbalListener(index)
                        }
                    } else {
                        if (cameraConnectedIndexes.contains(index)) {
                            schedulePayloadOfflineConfirm(index, "camera_connection")
                        }
                    }
                }
        }

        refreshPayloadSnapshot()
    }

    private fun onPayloadBasicInfo(payloadIndex: PayloadIndexType, basicInfo: PayloadBasicInfo, replay: Boolean) {
        AppLog.d(TAG, "payloadManager1 basicInfo Payloadresult $payloadIndex $basicInfo")
        try {
            val componentIndex = ComponentIndexType.find(payloadIndex.value())

            val sourcePayloadProductName = basicInfo.payloadProductName
            // 此处增加冗余处理，即时设备离线。如果productName不是null 且不是paylaod默认名称，则定义到payloadRepository.tmpPayloadNameMap
            if (!sourcePayloadProductName.isNullOrBlank() && sourcePayloadProductName != CameraType
                .PAYLOAD.name) {
                defineTmpPayloadName(componentIndex, sourcePayloadProductName)
            }

            // 如果负载连接，则添加后续逻辑
            if (basicInfo.isConnected) {
                payloadBasicInfoConnectedIndexes.add(componentIndex)
                cancelPayloadOfflineConfirm(componentIndex)
                // 定义产品名称
//                        var productName = CameraType.PAYLOAD.name
//                        if (!sourcePayloadProductName.isNullOrBlank()) {
//                            productName = sourcePayloadProductName
//                        }
//                        // 判断如果飞机连接过程中的产品名称已经有了，则在此直接定义
//                        tmpPayloadNameMap[componentIndex]?.let{
//                            productName = it
//                        }
                var productName = tmpPayloadNameMap[componentIndex]
                    ?: if (!sourcePayloadProductName.isNullOrBlank()) {
                        sourcePayloadProductName
                    } else {
                        CameraType.PAYLOAD.name
                    }                        // 判断是否甲烷设备，定义甲烷的负载位置
                checkCh4Payload(componentIndex, productName)

                val sourcePayload = _payloadMap.value[componentIndex]
                if (sourcePayload != null) {
                    val newComponentName = componentTransName(componentIndex)
                    // 增加判断是否有更新，如果没有更新，则不进行变更
                    if (sourcePayload.componentIndexType == componentIndex &&
                        sourcePayload.payloadIndexType == payloadIndex
                        && sourcePayload.productName == productName
                        && sourcePayload.payloadIndexName == newComponentName
                        && sourcePayload.payloadBasicInfo == basicInfo) {
                        return
                    }
                    // 更新
                    val sameDeviceReplay = replay && sourcePayload.isConnected && sourcePayload.productName == productName &&
                        sourcePayload.payloadBasicInfo?.serialNumber == basicInfo.serialNumber
                    updatePayload(componentIndex, initialize = !sameDeviceReplay) { payloadDTO ->
                        payloadDTO.copy(
                            isConnected = true,
                            isReady = true,
                            componentIndexType = componentIndex,
                            payloadIndexType = payloadIndex,
                            productName = productName,
                            payloadIndexName = newComponentName,
                            payloadBasicInfo = basicInfo
                        )
                    }
                } else {
                    // 添加
                    putPayload(PayloadDTO(
                        isConnected = true,
                        isReady = true,
                        componentIndexType = ComponentIndexType.find(payloadIndex.value()),
                        payloadIndexType = payloadIndex,
                        productName = productName,
                        payloadIndexName = componentTransName(componentIndex),
                        payloadBasicInfo = basicInfo
                    ))
                }


            } else {
                if (payloadBasicInfoConnectedIndexes.contains(componentIndex)) {
                    schedulePayloadOfflineConfirm(componentIndex, "payload_basic_info")
                }
            }
            AppLog.d(TAG, "payloadManageraaaa basicInfo end $payloadIndex $basicInfo")

        } catch (e: Exception) {
            AppLog.e(TAG, "payloadManager basicInfo error $e")
        }

    }

    private fun eligibleSession(): Long =
        if (msdkRepository.registerState.value && flightRepository.flightControllerConnection.value)
            msdkRepository.pilotSession.value else 0L

    private fun waitingHealth() = MethaneHealth(
        if (msdkRepository.pilotServerState.value == ServerState.INCOMPATIBLE) MethanePhase.INCOMPATIBLE
        else MethanePhase.WAITING_PAYLOAD
    )

    private suspend fun runMethaneSession(session: Long, runtime: CoroutineScope) {
        val enabled = context.getSharedPreferences("methane_reception", Context.MODE_PRIVATE)
            .getBoolean("local_recovery", BuildConfig.METHANE_LOCAL_RECOVERY)
        val owned = MethaneSubscriptions(runtime, receiveDispatcher, session,
            { eligibleSession() == session }, ::onPayloadBasicInfo, ::onPortData,
            { PayloadCenter.getInstance().payloadManager })
        subscriptions = owned
        resetLiveDisplay(session, waitingHealth())
        val start = SystemClock.elapsedRealtime()
        var nextDiscovery = start
        var lastReport = start
        var reportedTimeout = false
        var reportedSnapshot = false
        val pilotVersion = runCatching {
            context.packageManager.getPackageInfo("com.dji.industry.pilot", 0).versionName
        }.getOrNull()
        LogUtil.recordLog("methane_session_start session=$session recovery=$enabled sdk=${msdkRepository.msdkVersion.value} pilot=$pilotVersion")
        try {
            while (eligibleSession() == session) {
                val now = SystemClock.elapsedRealtime()
                try {
                    if (now >= nextDiscovery) {
                        val first = nextDiscovery == start
                        nextDiscovery = now + if (first) 3_000 else 10_000
                        owned.discover()
                        if (!first && candidateIndex() == null) {
                            // Only inspect a newly available camera. Re-applying every known camera
                            // would repeat its gimbal/version listeners and payload initialization.
                            ComponentIndexType.entries.filter { it !in _payloadMap.value }.forEach { index ->
                                if (KeyManager.getInstance().getValue(KeyTools.createKey(CameraKey.KeyConnection, index)) == true)
                                    applyCameraOnlineSnapshot(index)
                            }
                        }
                    }
                    val index = candidateIndex()
                    val port = owned[index]
                    if (enabled && now - start >= 3_000L && port?.hasDataThisBinding != true) {
                        owned.observeSilentPorts(index, { binding, listener ->
                            listenToPayloadKeys(owned, binding, listener, runtime)
                        }, { binding -> KeyManager.getInstance().cancelListen(binding) })
                    }
                    selectDisplayPort(session, index)
                    val health = when {
                        index == null -> waitingHealth()
                        port != null -> port.reception.health(now)
                        now - start >= 30_000 -> MethaneHealth(MethanePhase.CHECK_LINK)
                        else -> MethaneHealth(MethanePhase.WAITING_DATA)
                    }
                    updateHealth(session, health)
                    val age = now - start
                    val timeout = !reportedTimeout && index != null && age >= 10_000 && port?.reception?.receivedBoth != true
                    val snapshot = !reportedSnapshot && index != null && age >= 30_000 && health.phase != MethanePhase.LIVE
                    if (timeout || snapshot || now - lastReport >= 60_000) {
                        val reception = port?.reception
                        LogUtil.recordLog("methane_status session=$session port=$index elapsed=$age phase=${health.phase}" +
                            " raw=${reception?.rawCount} bytes=${reception?.rawBytes} frames=${reception?.validFrames}" +
                            " complete=${reception?.completeFrames} control=${reception?.controlFrames} empty=${reception?.emptySamples} invalidIdentity=${reception?.invalidIdentity}" +
                            " parseErrors=${reception?.parseErrors} attempts=${reception?.recoveryAttempts} generation=$displayGeneration")
                        if (timeout) reportedTimeout = true
                        if (snapshot) reportedSnapshot = true
                        lastReport = now
                    }
                    if (port != null && port.reception.takeRecoveryAttempt(now, enabled)) {
                        LogUtil.recordLog("methane_rebind session=$session port=$index attempt=${port.reception.recoveryAttempts}")
                        owned.rebind(port, legacy = !enabled)
                    }
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    AppLog.w(TAG, "methane discovery session=$session: ${e.message}")
                }
                delay(500)
            }
        } finally {
            owned.close()
            if (subscriptions === owned) {
                subscriptions = null
                displayPort = null
                displayManager = null
                resetLiveDisplay(session, waitingHealth())
            }
        }
    }

    private fun listenToPayloadKeys(
        owned: MethaneSubscriptions<PayloadIndexType>, binding: MethaneSubscriptions.Port<PayloadIndexType>,
        listener: PayloadDataListener, runtime: CoroutineScope
    ) {
        val index = ComponentIndexType.find(binding.index.value())
        if (index == ComponentIndexType.UNKNOWN) return
        val keys = KeyManager.getInstance()
        // A data key subscription must only deliver new bytes. The model key can replay its current value.
        keys.listen(KeyTools.createKey(PayloadKey.KeyDataFromPayload, index), binding) { _, bytes ->
            if (bytes != null) listener.onDataFromPayloadUpdate(bytes)
        }
        try {
            keys.listen(KeyTools.createKey(PayloadKey.KeyPayloadProductName, index), binding, true) { _, name ->
                if (name.isNullOrBlank() || name.equals(CameraType.PAYLOAD.name, ignoreCase = true)) return@listen
                runtime.launch(receiveDispatcher) {
                    if (eligibleSession() != owned.session || subscriptions !== owned ||
                        owned[binding.index] !== binding || binding.reportedName == name) return@launch
                    binding.reportedName = name
                    if (_ch4ComponentIndex.value == index && _payloadMap.value[index]?.productName != name) {
                        defineTmpPayloadName(index, name)
                        updatePayload(index, initialize = false) { it.copy(productName = name) }
                    }
                    LogUtil.recordLog("payload_key_model session=${owned.session} port=${binding.index} model=$name")
                }
            }
        } catch (e: Exception) {
            // The raw data subscription is still usable on devices without the name key.
            AppLog.w(TAG, "payload name key unavailable port=${binding.index}: ${e.message}")
        }
    }

    private fun candidateIndex(): PayloadIndexType? {
        _ch4ComponentIndex.value?.let { return PayloadIndexType.find(it.value()) }
        // A generic payload camera is a discovery hint, not a verified methane device.
        return _payloadMap.value.values.singleOrNull { it.cameraType == CameraType.PAYLOAD }?.payloadIndexType
    }

    private fun selectDisplayPort(session: Long, index: PayloadIndexType?) {
        val next = subscriptions?.get(index)
        if (displayPort == index && displayManager === next?.manager) return
        subscriptions?.get(displayPort)?.fragments?.reset()
        next?.fragments?.reset()
        displayPort = index
        displayManager = next?.manager
        resetLiveDisplay(session, waitingHealth())
    }

    private fun resetLiveDisplay(session: Long, health: MethaneHealth) {
        _liveFrame.value = MethaneLiveFrame(++displayGeneration, null)
        _methaneHealth.value = health
        msdkRepository.setMethaneFloatingHealth(session, health, reset = true)
    }

    private fun updateHealth(session: Long, health: MethaneHealth) {
        val previous = _methaneHealth.value
        if (previous == health) return
        if (health.phase == MethanePhase.STALE && previous.phase != MethanePhase.STALE) {
            resetLiveDisplay(session, health)
        } else {
            _methaneHealth.value = health
            msdkRepository.setMethaneFloatingHealth(session, health, reset = false)
        }
    }

    private fun publishLive(record: Ch4PayloadJsonDTO) {
        val session = subscriptions?.session ?: return
        if (eligibleSession() != session) return
        if (record.ch4.isEmpty() && record.cd.isEmpty()) return
        _liveFrame.value = _liveFrame.value.next(record, _methaneHealth.value.phase)
        msdkRepository.updatePilotFloatingTelemetry(session, record)
    }

    private suspend fun onPortData(port: MethaneSubscriptions.Port<PayloadIndexType>, bytes: ByteArray) {
        val index = ComponentIndexType.find(port.index.value())
        val text = bytes.toString(Charsets.UTF_8)
        if (index == _ch4ComponentIndex.value) {
            selectDisplayPort(subscriptions?.session ?: return, port.index)
            if (text.startsWith(PAYLOAD_MSG_PREFIX_NEW_MDEIA)) {
                port.reception.controlFrames++
                if (!BuildConfig.PHOTO_GENERATION_RECEIPTS || !capturePhotoNotice(index, text)) _mediaFileMsg.value = text
                return
            }
            if (text.startsWith(PAYLOAD_MSG_PREFIX_PAYLOAD_VERSION)) {
                port.reception.controlFrames++
                updatePayloadVersion(index, text.removePrefix("$PAYLOAD_MSG_PREFIX_PAYLOAD_VERSION,").trim())
                return
            }
        }
        port.fragments.append(text) { json ->
            port.reception.completeFrames++
            val known = index == _ch4ComponentIndex.value
            if (!known && _ch4ComponentIndex.value != null) return@append
            if (!known && (!json.contains("\"base\"") || (!json.contains("\"ch4\"") && !json.contains("\"cd\"")))) return@append
            val record = Ch4PayloadJsonDTO.parseFromJson(json, allowSingleChannel = true)
            if (record == null) {
                port.reception.parseErrors++
                return@append
            }
            if (record.ch4.isEmpty() && record.cd.isEmpty()) {
                port.reception.emptySamples++
                return@append
            }
            if (!known) {
                if (record.getOrderId()?.toIntOrNull() == null || record.getVersion().isNullOrBlank()) {
                    port.reception.invalidIdentity++
                    return@append
                }
                val inferredName = redefineCh4PayloadName(CameraType.PAYLOAD.name)
                checkCh4Payload(index, inferredName)
                val name = port.reportedName ?: inferredName
                defineTmpPayloadName(index, name)
                if (index !in _payloadMap.value) {
                    putPayload(PayloadDTO(isConnected = true, isReady = true, componentIndexType = index,
                        payloadIndexType = port.index, productName = name, payloadIndexName = componentTransName(index)))
                } else {
                    updatePayload(index) { it.copy(productName = name) }
                }
            }
            val session = subscriptions?.session ?: return@append
            selectDisplayPort(session, port.index)
            val now = SystemClock.elapsedRealtime()
            if (port.reception.health(now).phase == MethanePhase.STALE) updateHealth(session, port.reception.health(now))
            if (!port.reception.acceptFrame(record.getVersion(), record.getOrderId(), json, now)) return@append
            val hadBoth = port.reception.receivedBoth
            if (record.ch4.isNotEmpty() && port.reception.firstMethane == null) {
                LogUtil.recordLog("methane_first_concentration session=$session port=${port.index} elapsed=${now - port.reception.startedAt}")
            }
            if (record.cd.isNotEmpty() && port.reception.firstLight == null) {
                LogUtil.recordLog("methane_first_light session=$session port=${port.index} elapsed=${now - port.reception.startedAt}")
            }
            port.reception.sample(now, record.ch4.isNotEmpty(), record.cd.isNotEmpty())
            updateHealth(session, port.reception.health(now))
            if (!hadBoth && port.reception.receivedBoth) {
                LogUtil.recordLog("methane_first_dual_sample session=$session port=${port.index} elapsed=${now-port.reception.startedAt}")
            }
            if (record.ch4.size == record.cd.size) {
                acceptPairedRecord(record)
            } else {
                // History, uploads and alarms retain their paired-sample contract.
                record.cleanCh4 = record.ch4.toMutableList()
                record.cleanCd = record.cd.toMutableList()
                publishLive(record)
            }
        }
    }

    private fun refreshPayloadSnapshot() {
        ComponentIndexType.entries.forEach { index ->
            val cameraConnection = runCatching {
                KeyManager.getInstance().getValue(KeyTools.createKey(CameraKey.KeyConnection, index))
            }.onFailure {
                AppLog.w(TAG, "refresh payload snapshot camera connection failed index=$index ${it.message}")
            }.getOrNull()
            if (cameraConnection == true) {
                applyCameraOnlineSnapshot(index)
            }
        }
    }

    private fun applyCameraOnlineSnapshot(index: ComponentIndexType) {
        val cameraType = runCatching {
            KeyManager.getInstance().getValue(KeyTools.createKey(CameraKey.KeyCameraType, index))
        }.onFailure {
            AppLog.w(TAG, "refresh payload snapshot camera type failed index=$index ${it.message}")
        }.getOrNull()
        val gimbalConnection = runCatching {
            KeyManager.getInstance().getValue(KeyTools.createKey(GimbalKey.KeyConnection, index))
        }.onFailure {
            AppLog.w(TAG, "refresh payload snapshot gimbal connection failed index=$index ${it.message}")
        }.getOrNull()

        cameraConnectedIndexes.add(index)
        cancelPayloadOfflineConfirm(index)

        var productName = defineProductNameForCameraType(cameraType)
        tmpPayloadNameMap[index]?.let {
            productName = it
        }
        checkCh4Payload(index, productName)
        if (_payloadMap.value.containsKey(index)) {
            updatePayload(index) { payloadDTO ->
                payloadDTO.copy(
                    isConnected = true,
                    isCamera = true,
                    isGimbalConnected = gimbalConnection ?: false,
                    isReady = cameraType != null,
                    cameraType = cameraType,
                    componentIndexType = index,
                    payloadIndexType = PayloadIndexType.find(index.value()),
                    productName = if (payloadDTO.productName.isBlank() || productName != CameraType.PAYLOAD.name)
                        productName else payloadDTO.productName,
                    payloadIndexName = componentTransName(index)
                )
            }
        } else {
            putPayload(
                PayloadDTO(
                    isConnected = true,
                    isGimbalConnected = gimbalConnection ?: false,
                    isReady = cameraType != null,
                    isCamera = true,
                    cameraType = cameraType,
                    componentIndexType = index,
                    payloadIndexType = PayloadIndexType.find(index.value()),
                    productName = productName,
                    payloadIndexName = componentTransName(index)
                )
            )
        }
        addPayloadVersionListener(index)
        if (gimbalConnection == true) {
            addGimbalListener(index)
        }
        AppLog.d(TAG, "refresh payload snapshot applied index=$index cameraType=$cameraType gimbal=$gimbalConnection")
    }

    /**
     * 判断产品名称，定义甲烷负载位置
     * 并判断重新定义甲烷负载名称
     */
    fun checkCh4Payload(index:ComponentIndexType, productName:String):String {
        var isCh4Payload = false
        if (productName == "RV1106" || productName == "BL-CH4" || productName.contains("甲烷")
            || productName.contains("CH4")
            || productName.contains("ch4") || productName.contains("GasVision", true)

            ){
            isCh4Payload = true
        }
//        AppLog.d(TAG, "checkCh4Payload $index $productName $isCh4Payload")
        if (isCh4Payload) {
            val advertisedName = _payloadMap.value[index]?.payloadBasicInfo?.payloadProductName
                ?.takeIf { it.isNotBlank() && it.contains("CH4", ignoreCase = true) }
            val redefineProduceName = advertisedName ?: redefineCh4PayloadName(productName)
            if (redefineProduceName != productName) {
                // 添加负载名称
                _payloadMap.value[index]?.let {
                    updatePayload(index) { payloadDTO ->
                        payloadDTO.copy(
                            productName = redefineProduceName
                        )
                    }
                }
                defineTmpPayloadName(index, redefineProduceName)
            }
            _ch4ComponentIndex.value = index
            PayloadIndexType.find(index.value()).takeUnless { it == PayloadIndexType.UNKNOWN }
                ?.let(alarmSnapshotInitialization::bind)
            // 如果可以拿到对应的负载，则定义到甲烷对象
            _ch4Payload.value = _payloadMap.value[index]
            return redefineProduceName
        } else {
            return productName
        }
    }
    fun redefineCh4PayloadName(productName: String):String {
        // 增加冗余判断，如果BL开头则，不向下执行
        if (productName.startsWith("BL")) {
            if (productName.endsWith("PRO")) {
                return productName.replace("PRO","Pro")
            } else {
                return productName
            }
        }
        // 获得无人机型号
        val currentProductType = flightRepository.productType.value
        // 获得遥控器型号
        val rcType = msdkRepository.rcType.value

        if (rcType == RemoteControllerType.DJI_RC_PLUS_2) {
            if (currentProductType == ProductType.DJI_MATRICE_400) {
                // 400飞机
                return "BL-CH4 400"
            } else {
                // 机场3飞机
                return "BL-CH4 MINI 3 Pro"
            }
        } else {
            if (currentProductType == ProductType.DJI_MAVIC_3_ENTERPRISE_SERIES || rcType == RemoteControllerType.DJI_RC_PRO) {
                // 机场2飞机
                return "BL-CH4 MINI"
            } else {
                // 300 350飞机
                return "BL-CH4"
            }
        }
    }

    fun updateMqttSyncFailedCount() {
        _mqttSyncFailedCount.update { it +1}
    }

    fun staticMediaOrigin(packetVersion: String?, order: String): String? {
        val serial = order.toIntOrNull() ?: return null
        return packetVersion?.let { flightRepository.historyRecordPolicy.staticMediaOrigin(it, serial) }
    }

    /**
     * 定义甲烷负载json消息
     */
    fun setPayloadRecord(record: String) {
        scope.launch(receiveDispatcher) {
            val parsed = Ch4PayloadJsonDTO.parseFromJson(record) ?: return@launch
            acceptPairedRecord(parsed)
        }
    }

    private fun acceptPairedRecord(record: Ch4PayloadJsonDTO) {
        // Rendering uses the same filter, but does not wait for attitude lookup, history or MQTT.
        val display = record.copy()
        ch4DataClean(display)
        processPayloadRecord(record)
        publishLive(display)
    }

    private fun processPayloadRecord(payloadCh4Record: Ch4PayloadJsonDTO) {
        val candidate = if (ch4Payload()?.isCamera == false) {
            refreshAlarmPhotoThreshold()
            alarmSnapshotInitialization.photos.candidate(payloadCh4Record)
        } else null
        val sourceVersion = payloadCh4Record.getVersion().orEmpty()
        val capture = flightRepository.historyRecordPolicy.capture(sourceVersion)
        val ruleAtReceipt = _methaneAdjustRule.value
        val packetVersion = try {
            handleRecordVersionReDefine(sourceVersion)
        } catch (e: Exception) {
            AppLog.e(TAG, "Unable to resolve methane packet version", e)
            return
        }
        payloadCh4Record.getOrderId()?.toIntOrNull()?.let { order ->
            flightRepository.historyRecordPolicy.rememberMediaOrigin(packetVersion, order, capture)
        }
        scope.launch {
            try {
                val currentRecordTime = System.currentTimeMillis() // 当前记录的时间，单位毫秒
                // 获得当前记录时间，前一秒内的所有飞行姿态数据
                val rangeAttitudeList = getRangeAttitudeList(currentRecordTime)
//                val startTime = LocalDateTime.now()
//           AppLog.d(TAG, "receive data $record ")
                // new 拼接飞机、云台数据到记录中
                attachAttitudeToPayloadRecord(payloadCh4Record, rangeAttitudeList, packetVersion)
                val keepLocalHistory = capture?.acceptsPacketForHistory(payloadCh4Record, ruleAtReceipt) ?: true
//           AppLog.d("payloadRecord", "${startTime} start attach attitude finish ${LocalDateTime.now()} $payloadCh4Record")
                // 增加逻辑，如果甲烷数值有不为空的数据。则重新定义当前记录的位置经纬度
                _ch4PayloadRecord.value = payloadCh4Record
                updateDataVersion(payloadCh4Record.baseList.getOrNull(0))

//                viewModelScope.launch(Dispatchers.Main) {
//                    // 定义最新记录数据
//                    _payloadRecord.value = payloadCh4Record;
//                    // 定义版本号 orderId对应的坐标数据，取飞机坐标数据
//                    updateDataVersion(payloadCh4Record.baseList.getOrNull(0))
////                flyMediaVm.setVersionOrderId(payloadCh4Record.baseList.getOrNull(0), payloadCh4Record.baseList.getOrNull(1),payloadCh4Record.baseList.getOrNull(3),payloadCh4Record.baseList.getOrNull(2))
////               AppLog.d("payloadRecord", "${startTime} set PayloadRecord finish ${LocalDateTime.now()}")
//                }

                launch(Dispatchers.IO) {
                    // 发送数据到mqtt  如果发送失败写入重试数据库
//               AppLog.d("payloadRecord", "${startTime} start send mqtt ${LocalDateTime.now()}")
                    val methanePayload = payloadCh4Record.formatToJson()
                    if (methanePayload.isNotBlank()) {
                        val pubState = mqttManager.syncPubDataMsg(methanePayload, null)
//               AppLog.d("payloadRecord", "${startTime} send mqtt finish ${LocalDateTime.now()} ${pubState}")
                        if (!pubState) {
                            val gatewaySn = mqttManager.currentGatewaySn().orEmpty()
                        // 保存失败消息，等待重试
//                       AppLog.d("payloadRecord", "${startTime} start save to db messageRetry ${LocalDateTime.now()}")
                            messageRetryService.saveMessageRetry(
                                MessageRetryDO(
                                    dataId = gatewaySn,
                                    mqttMessage = methanePayload,
                                    messageType = "mqtt",
                                    mqttType = "data",
                                    handleState = 2,
                                    mqttTopic = mqttManager.currentThingProductEventsTopic(),
                                    createTime = payloadCh4Record.recordTimestamp!!
                                ))
                            // mqtt消息不再触发同步消息的状态
//                            updateMqttSyncFailedCount()
//                            app.flyMediaVm.setHaveWaitSyncData(true)
//                       AppLog.d("payloadRecord", "${startTime} finish save to db messageRetry ${LocalDateTime.now()}")
                        }
                    }
                }

                launch(Dispatchers.IO) {
                    // 对比获取一秒内的所有飞机姿态数据 和 当前的甲烷记录关联，发送数据到服务端。
                    val localVersion = if (keepLocalHistory) capture?.staticVersion ?: packetVersion else null
                    getAndSyncAttitudeData(currentRecordTime, payloadCh4Record, rangeAttitudeList, localVersion)
                }

                launch(Dispatchers.IO) {
                    // 处理并保存图表展示数据
//               AppLog.d("payloadRecord", "${startTime} start payloadFollowProcess${LocalDateTime.now()}")

                    payloadFollowProcess(
                        payloadCh4Record, capture.takeIf { keepLocalHistory },
                        samplesAlreadyFiltered = capture?.mode == MethaneCaptureMode.STATIC
                    )
                    candidate?.let { _alarmPhotoEvents.emit(AlarmPhotoEvent(it, payloadCh4Record)) }
//               AppLog.d("payloadRecord", "${startTime} finish payloadFollowProcess${LocalDateTime.now()}")

                }
            } catch (e: Exception) {
                AppLog.e(dji.v5.ux.remotecontroller.TAG, "setPayloadRecord error", e)
            }
        }
    }

    /**
     * 获取到的数据可能会超出当前时间段1s
     */
    private fun getRangeAttitudeList(realRecordTime:Long):List<FlightTmpStateDTO> {
        val sourceList = flightRepository.uavInfoCache.toList()
        // 取得数据库清除原来的list
        flightRepository.cleanUavInfoCache()
        val result = mutableListOf<FlightTmpStateDTO>()
        var lastState: FlightTmpStateDTO? = null
        // 记录小于60条则取全部
        val sourceListSize = sourceList.size
        sourceList.forEach { oneState ->
            if ((sourceListSize < 60 || (oneState.recordTime >= realRecordTime-1000 && oneState.recordTime <= realRecordTime))
                && oneState.lat != 0.0 && oneState.lon != 0.0) {
                if (flightRepository.uavInfoHasChange(lastState, oneState)) {
                    result.add(oneState)
                    lastState = oneState
                }
            }
        }
//        val result = sourceList.filter {
//                it.recordTime >= realRecordTime-1000 && it.recordTime <= realRecordTime && it.lat != 0.0 && it.lon != 0.0
//            }

        if (!result.isEmpty()) {
            return result
        } else if (!sourceList.isEmpty()) {
            val last = sourceList.last()
            if (last.lat == 0.0 || last.lon == 0.0) {
                return emptyList()
            } else {
                return listOf(last)
            }
        } else {
            return emptyList()
        }
    }

    /**
     * 获得甲烷记录前一秒的飞机姿态/云台姿态/等数据，同步到云平台
     */
    private suspend fun getAndSyncAttitudeData(realRecordTime:Long, payloadCh4Record: Ch4PayloadJsonDTO,
                                       rangeAttitudeList: List<FlightTmpStateDTO>, localVersion: String?) {
        if (rangeAttitudeList.isEmpty()) {
            return
        }
        // 组合发送数据
        val version = payloadCh4Record.baseList.getOrNull(0)
        val orderId = payloadCh4Record.baseList.getOrNull(1)?.toIntOrNull()
        if (orderId == null || version == null) {
            return
        }
        // 计算时间间隔修改（因为时间不一定是1s内的，所以按照总时间去计算）
        val startTimeTag = rangeAttitudeList.first().recordTime
        val realTimeIntervalTag = rangeAttitudeList.last().recordTime-startTimeTag
        val attitudeList = rangeAttitudeList.map {
            val msInterval = (((it.recordTime-startTimeTag).toDouble()/realTimeIntervalTag)*1000.0).toInt()
            SupplementedFrameMsgDTO(
                it.gimbalPitch,
                it.gimbalYaw,
                it.gimbalRoll,
                payloadCh4Record.dc?.toDouble()?.let { it / 10 } ?: 0.0,
                it.lat,
                it.lon,
                it.alt,
                if (msInterval < 0) 0 else msInterval
            )
        }

        val supplementedMsgDTO = SupplementedMsgDTO(version, orderId, attitudeList,payloadCh4Record.sourceVersion, realRecordTime)
        // 发送mqtt消息，如果不成功。放入自动重试队列
        val syncDataId = mqttManager.currentGatewaySn()
        if (syncDataId != null) {
            val syncMsg = GsonSingleton.gson.toJson(supplementedMsgDTO)
            val pubState = mqttManager.syncSDataMsg(syncMsg, syncDataId)
//               AppLog.d("payloadRecord", "${startTime} send mqtt finish ${LocalDateTime.now()} ${pubState}")
            if (!pubState) {
                // 保存失败消息，等待重试
//                       AppLog.d("payloadRecord", "${startTime} start save to db messageRetry ${LocalDateTime.now()}")
                messageRetryService.saveMessageRetry(
                    MessageRetryDO(
                        dataId = syncDataId,
                        mqttMessage = syncMsg,
                        messageType = "mqtt",
                        mqttType = "sdata",
                        handleState = 2,
                        mqttTopic = PUB_SDATA_TOPIC_PREFIX + syncDataId,
                    ))
            }
        }

        // 保存到数据库层面
        if (localVersion != null) {
            payloadService.saveHistoryDataAttitude(supplementedMsgDTO, payloadCh4Record, syncDataId, localVersion)
        }
    }

    /**
     * 甲烷负载消息后续处理逻辑
     * 1. 告警逻辑判断
     * 2. 图标展示数据
     * ...
     */
    private fun payloadFollowProcess(
        payloadCh4Record: Ch4PayloadJsonDTO,
        capture: MethaneHistoryCapture?,
        samplesAlreadyFiltered: Boolean
    ) {
        if (capture != null) {
            val sample = payloadService.parseToLocalMethaneV2(payloadCh4Record, capture.staticVersion)
            scope.launch(Dispatchers.IO) {
                // Every admitted static packet already has a positive, above-threshold filtered sample.
                sample.isAlarm = capture.mode == MethaneCaptureMode.STATIC || onlyCheckIsAlarm(sample)
                payloadService.savePayloadDataToDB(sample, capture.mode)
                if (capture.mode == MethaneCaptureMode.FLIGHT) {
                    _ch4PayloadDbRecord.value = rePositionData(adjustDbData(sample))
                }
            }
        }
        // ===后续处理逻辑：
        // ====数据清洗
        if (!samplesAlreadyFiltered) ch4DataClean(payloadCh4Record)
        _ch4PayloadCleanRecord.value = payloadCh4Record
//        // ====数据告警验证
//        alarmCheck(payloadCh4Record)
//        // ====数据曲线数据拼装
//        handleCh4DataLineShow(payloadCh4Record)
    }

//    // 甲烷数据曲线拼装
//    fun handleCh4DataLineShow(payloadCh4Record: Ch4PayloadJsonDTO) {
//        // 清洗后的数据
//        val ch4List = payloadCh4Record.cleanCh4
//        val cdList = payloadCh4Record.cleanCd
//
//        val recordTimestamp = payloadCh4Record.recordTimestamp!!
//        var dataSize = ch4List.size
//        if (dataSize <= 1) {
//            dataSize = 10
//        }
//        val timeInterval = 1000 / dataSize
//        val ch4Data = mutableListOf<Entry>()
//        val cdData = mutableListOf<Entry>()
//
//        ch4List.forEachIndexed { index, element ->
//            ch4Data.add(
//                Entry(
//                    1f,
//                    element.toFloat(), (recordTimestamp - 1000 + (index + 1) * timeInterval)
//                )
//            )
//        }
//        cdList.forEachIndexed { index, element ->
//            cdData.add(
//                Entry(
//                    1f,
//                    element.toFloat(), (recordTimestamp - 1000 + (index + 1) * timeInterval)
//                )
//            )
//        }
//        // 如果只有一个数据点则填充数据到10个点
//        if (ch4Data.size == 1 && cdData.size == 1) {
//            for (i in 1..9) {
//                ch4Data.add(
//                    Entry(
//                        1f,
//                        ch4Data[0].y,
//                        (recordTimestamp - 1000 + (i + 1) * timeInterval)
//                    )
//                )
//                cdData.add(
//                    Entry(
//                        1f,
//                        cdData[0].y,
//                        (recordTimestamp - 1000 + (i + 1) * timeInterval)
//                    )
//                )
//            }
//        }
//        pushLineChartDataCh4(ch4Data)
//        pushLineChartDataCd(cdData)
//
//        val psdkWidgetConfigStr = psdkWidgetConfigList.joinToString(" ，") { oneWidget ->
//            oneWidget.entries.first().let { (key, value) ->
//                "$key=$value"
//            }
//        }
//
//        // 甲烷消息窗数据拼装
//        setFloatingWindowWidgetMsgNew(
//            "${app.getString(R.string.psdkNameCh4)}=${ch4Data.maxByOrNull { it.y }?.y}ppm.m  ${
//                app.getString(
//                    R.string.psdkLightIntensity
//                )
//            }=${cdData.maxByOrNull { it.y }?.y}\n" +
//                    "${app.getString(R.string.psdkDistance)}=${(payloadCh4Record.dc?.toFloat() ?: 0f) / 10}m  ${
//                        app.getString(
//                            R.string.psdkTemp
//                        )
//                    }=${payloadCh4Record.temp ?: ""}℃\n" +
//                    (if (payloadCh4Record.err != null && payloadCh4Record.err != 0) "err=${payloadCh4Record.err ?: ""}\n" else "") +
//                    "${app.getString(R.string.psdkScanSetting)}: $psdkWidgetConfigStr" + " ， ${
//                app.getString(
//                    R.string.psdkSwing
//                )
//            }=${if (payloadCh4Record?.sw == 1) "Y" else "N"}"
////                "${app.getString(R.string.psdkScanFrequency)}=${payloadLapTime} ，${app.getString(R.string.psdkScanAngle)}=${payloadRotationAngle}"
//        )
//    }


//    //告警数据验证
//    fun alarmCheck(payloadCh4Record: Ch4PayloadJsonDTO) {
//
//        var isAlarm = checkMethaneIsAlarmV2(payloadCh4Record)
//
//        if (isAlarm) {
//            // 触发告警振动、提示音(增加时间间隔)
//            msdkRepository.vibratePhone()
//            msdkRepository.alarmSound()
//
//            _ch4PayloadAlarmRecord.value = payloadCh4Record
//
////            parseBaseInfo(payloadDataCh4)
//            // 触发绘制告警图块
//            updateTriggerDrawMap(payloadCh4Record)
////            viewModelScope.launch {
////                triggerMapDrawV2(payloadCh4Record)
////            }
//
//
////            triggerDrawTile(payloadDataCh4)
//            // 不增加距离限制（增加拍照状态判断，处于拍照状态则不能拍照）
//            // 验证拍照点是否与前一个拍照点在30米外，如果再30米外则拍下一张并重置前一个拍照点经纬度
////            val checkHasPhoto = checkCanPhoto(payloadDataCh4,prevPhotoPosition)
////            if (!checkHasPhoto) {
////                // 不拍照
////                return
////            }
//            // 20250213增加判断，如果版本号是某几个，则不进行拍照；由负载拍照回传
//
//            AppLog.d(
//                "checkAlarmTriggerPhoto",
//                "1 ${payloadCh4Record.baseList.getOrNull(0)} ${payloadCh4Record.baseList.getOrNull(1)} ${app.flyMediaVm.shootingStatus.value}"
//            )
//            if (checkIsAppTakePhoto() && payloadCh4Record.baseList.getOrNull(0) != null && payloadCh4Record.baseList.getOrNull(
//                    1
//                ) != null && app.flyMediaVm.shootingStatus.value != true
//            ) {
//                // 触发拍照，并关联数据
//                // 此处数据需要写入队列
////                flyMediaVm.tmpShootingData = MessageRetryDO(null,flyMediaVm.flyDataId.value?: "",
////                    payloadDataCh4.version!!,"photo",
////                    payloadDataCh4.orderId!!, payloadDataCh4.lat, payloadDataCh4.lon,
////                    recordingStartTime = flyMediaVm.recordingTime.value, recordStartTime = System.currentTimeMillis(), handleState = 3)
//                // 触发拍照(判断是否是照相模式 或者是 录像中模式) (开始拍照时会触发生成数据，并写入队列)
//                app.flyMediaVm.triggerShootingPhoto(app.baseInfoVM.getDefaultComponentIndex())
//            }
//        } else {
//            // 绘制默认图标
//            updateTriggerDrawMap(payloadCh4Record);
//        }
//    }

    /**
     * 按甲烷数据重新计算数据的位置(处理所有数据，航线位置也会变化)
     */
    fun rePositionData(methaneDO: LocalMetharenDO): LocalMetharenDO {
        // 判断是否进行位置重新计算,false 不向下进行
        if (_methaneUseRealPosition.value != true) {
            return methaneDO
        }
        // 获得记录的距离、 云台偏航角(北东坐标系)、俯仰角
        // 距离,单位米(原单位分米)
        val distance =  methaneDO.dc?.let{ it.toDouble()/10.0}
        // 俯仰角 NED
        val pitch = methaneDO.gimbalPitch?.toDouble() ?: 0.0
        // 偏航角 NED
        val yaw = methaneDO.gimbalYaw2?.toDouble() ?: 0.0
        // 翻滚角 NED
        val roll = methaneDO.gimbalRoll?.toDouble() ?: 0.0
        // 飞机位置
        val lat = methaneDO.lat
        val lon = methaneDO.lon
        // 飞机相对高度
        val uavAlt = methaneDO.alt ?: 0.0

        if (lat == null || lon == null) {
            methaneDO.realLat = null
            methaneDO.realLon = null
            return methaneDO
        }
        // 计算实际位置
        val realPosition  = PositionManager.toRealPositionForNED(lat, lon, uavAlt, yaw, pitch, roll, distance)
        methaneDO.realLat = realPosition.latitude
        methaneDO.realLon = realPosition.longitude

        return methaneDO

//        // 这几个计算元素有一个为空则返回原值
//        if (pitch == null || yaw == null || lat == null || lon == null || (lat == 0.0 && lon == 0.0)) {
//            methaneDO.realLat = lat
//            methaneDO.realLon = lon
//            return methaneDO
//        }
//
//        // 如果没有测距，则使用三角函数+无人机相对高度计算
//        if (distance == null || distance <= 0) {
//            // 计算的相对高度 = uavAlt
//            // 角度转换为弧度
//            val yawRad = toRadians(yaw.toDouble())
//            val pitchRad = toRadians(pitch.toDouble())
//
//            val tanValue = tan(abs(pitchRad));
//            val horizontalDistance: Double =
//                if (tanValue == 0.0) {
//                    0.0
//                } else {
//                    uavAlt.divide(BigDecimal(tan(abs(pitchRad))), 10, RoundingMode.HALF_UP)
//                        .toDouble()
//                }
//
//
//            // 计算x y 偏移 x：东方向 y北方向
//            val xOffset = horizontalDistance * sin(yawRad)
//            val yOffset = horizontalDistance * cos(yawRad)
//
//            val newPosition: GeoLngLatDTO =
//                GeoUtils.offsetGeo(GeoLngLatDTO(lon, lat), xOffset, yOffset)
//            methaneDO.realLat = newPosition.lat
//            methaneDO.realLon = newPosition.lng
//            return methaneDO
//        }
//
//        // 距离米，单位米
//        val distanceMeter = distance.toDouble() / 10
//        // 距离+俯仰角计算：水平偏航距离;单位米
//        val horizontalDistance = distanceMeter * cos(toRadians(pitch.toDouble()))
//        // 南北偏移，单位米
//        val nsOffset = horizontalDistance * cos(toRadians(yaw.toDouble()))
//        // 东西偏移，单位米
//        val ewOffset = horizontalDistance * sin(toRadians(yaw.toDouble()))
//        val newPosition = GeoUtils.offsetGeo(GeoLngLatDTO(lon, lat), ewOffset, nsOffset)
//        methaneDO.realLat = newPosition.lat
//        methaneDO.realLon = newPosition.lng
////        AppLog.i("PayloadInfoVm", "rePositionData dc ${distance} pitch $pitch yaw $yaw " +
////                "($lat, $lon), horizontalDc $horizontalDistance nsOffset $nsOffset ewOffset $ewOffset" +
////                " (${newPosition.lat}, ${newPosition.lng})")
//        return methaneDO
    }

    fun rePositionDataV2(payloadDataCh4: Ch4PayloadJsonDTO): Ch4PayloadJsonDTO {
        // 判断是否进行位置重新计算,false 不向下进行
        if (_methaneUseRealPosition.value != true) {
            return payloadDataCh4
        }
        // 获得记录的距离、 云台偏航角(北东坐标系)、俯仰角
        // 距离,单位米（原单位分米）
        val distance = payloadDataCh4.dc?.let { it.toDouble() / 10.0 }
        // 俯仰角
        val pitch = payloadDataCh4.attitudeList.getOrNull(4) ?: 0.0
        // 偏航角
        val yaw = payloadDataCh4.attitudeList.getOrNull(3) ?: 0.0
        // 翻滚角 NED
        val roll = payloadDataCh4.attitudeList.getOrNull(5) ?: 0.0
        // 飞机位置
        val lat = payloadDataCh4.baseList.getOrNull(3)?.toDoubleOrNull()
        val lon = payloadDataCh4.baseList.getOrNull(2)?.toDoubleOrNull()
        // 飞机相对高度
        val uavAlt = payloadDataCh4.baseList.getOrNull(4)?.toDouble() ?: 0.0

        if (lat == null || lon == null) {
            payloadDataCh4.realLat = null
            payloadDataCh4.realLon = null
            return payloadDataCh4
        }
        // 计算实际位置
        val realPosition = PositionManager.toRealPositionForNED(lat, lon, uavAlt, yaw, pitch, roll, distance)
        payloadDataCh4.realLat = realPosition.latitude
        payloadDataCh4.realLon = realPosition.longitude
        val useRealPosition = methaneUseRealPosition.value == true
        if (useRealPosition) {
            payloadDataCh4.mapLat = payloadDataCh4.realLat
            payloadDataCh4.mapLon = payloadDataCh4.realLon
        }
        return payloadDataCh4
    }

    /**
     * 计算实际扫描点
     */
    fun pointPosition(historyData: HistoryWithAttitudeDTO): DJILatLng{
        // 获得记录的距离、 云台偏航角(北东坐标系)、俯仰角
        // 距离,单位米（原单位分米）
        val distance = historyData.attitude.d
        // 俯仰角
        val pitch = historyData.attitude.p
        // 偏航角
        val yaw = historyData.attitude.y
        // 翻滚角 NED
        val roll = historyData.attitude.r
        // 飞机位置
        val lat = historyData.attitude.lat
        val lon = historyData.attitude.lon
        // 飞机相对高度
        val uavAlt = historyData.attitude.alt
        if (pitch > -20) {
            return DJILatLng(lat, lon)
        }
        // 计算实际位置
        val realPosition = PositionManager.toRealPositionForNED(lat, lon, uavAlt, yaw, pitch, roll)
        return realPosition
    }

    fun adjustDbData(methaneDOs: List<LocalMetharenDO>): List<LocalMetharenDO> {
        val result = mutableListOf<LocalMetharenDO>()
        methaneDOs.forEach {
            // define Ch4DTO: 部分数据用于校准
//            val ch4DTO = defineCh4DTOFromDb(it)
//            adjustCh4Record(ch4DTO)
//            checkMethaneIsAlarm(ch4DTO)
//            payloadService.loadCh4FromDTO(it, ch4DTO)
//            it.isAlarm = ch4DTO.isAlarm
            result.add(rePositionData(adjustDbData(it)))
        }
        return result
    }

    /**
     * 按照过滤规则重新计算甲烷数据
     */
    fun adjustDbData(metharenDO: LocalMetharenDO): LocalMetharenDO {
        try {
            val ch4DTO = payloadService.transToDTO(metharenDO)
            //        val ch4DTO = defineCh4DTOFromDb(metharenDO)
            ch4DataClean(ch4DTO)
            //        adjustCh4Record(ch4DTO)
            checkMethaneIsAlarmV2(ch4DTO)

            payloadService.loadCh4FromDTOV2WithClean(metharenDO, ch4DTO)
            metharenDO.isAlarm = ch4DTO.isAlarm

        } catch (e: Exception) {
            AppLog.e(dji.v5.ux.remotecontroller.TAG, "adjustDbData error",e);
        }
        return metharenDO
    }

    fun checkMethaneIsAlarmV2(payloadDataCh4: Ch4PayloadJsonDTO): Boolean {
        var isAlarm = false
        payloadDataCh4.cleanCh4?.let {
            it.forEach {
                if (it > 0) {
                    isAlarm = true
                }
            }
        }
        payloadDataCh4.isAlarm = isAlarm
        return isAlarm
    }

    fun onlyCheckIsAlarm(metharenDO: LocalMetharenDO): Boolean {
//        val ch4DTO = defineCh4DTOFromDb(metharenDO)
        val ch4DTO = payloadService.transToDTO(metharenDO)
        ch4DataClean(ch4DTO)
//        adjustCh4Record(ch4DTO)
        return checkMethaneIsAlarmV2(ch4DTO)
    }

    // 数据清洗（对每一秒的数据，进行清洗-修正；如果接收数据频率不是1秒了则此处需要修改逻辑）
    /**
     * 数据清洗（对每一秒的数据，进行清洗-修正；如果接收数据频率不是1秒了则此处需要修改逻辑）
     * 不再使用灵敏度的过滤规则，来过滤显示数据。
     *
     * 灵敏度过滤规则除了同步到负载，其他地方都只是使用过滤规则来处理数据
     *
     * 20251208 默认过滤规则：   样本数量超过3,  +  甲烷浓度过滤规则。  没有其他逻辑。
     */
    fun ch4DataClean(payloadCh4Record: Ch4PayloadJsonDTO) {
        (_methaneAdjustRule.value ?: MethaneAdjustRuleDTO()).cleanSamples(payloadCh4Record)
    }


    /**
     * 新负载数据处理：飞机、负载姿态数据逻辑
     * @Param rangeAttitudeList 一秒前内，所有的姿态数据
     */
    private suspend fun attachAttitudeToPayloadRecord(payloadCh4Record: Ch4PayloadJsonDTO, rangeAttitudeList: List<FlightTmpStateDTO>, packetVersion: String) {
        // 附加灵敏度数据 20251117
        payloadCh4Record.sl = ConstantUtil.sensitivity()

        // baseList填充数据 "0"，满足16个元素
        while (payloadCh4Record.baseList.size < 16) {
            payloadCh4Record.baseList.add("0")
        }
        // 版本号替换
        val sourceVersion = payloadCh4Record.baseList.get(0)
        payloadCh4Record.baseList[0] = packetVersion

        // 经纬度替换
        handleRecordLatLngReDefine(payloadCh4Record.baseList)

        // 处理dcerror
        payloadCh4Record.dc?.let {
            if (it > 10000) {
                var newDcValue = 0.0
                if (methaneDcList.size > 0) {
                    newDcValue = methaneDcList.last()
                }
                payloadCh4Record.dc = newDcValue.toInt()
            } else {
                addMethaneDcList(it.toDouble())
            }
        }
        // 定义源版本号
        payloadCh4Record.sourceVersion = sourceVersion

        // 定义姿态数据
        flightRepository.uavInfo.value.let {
            payloadCh4Record.windSpeed = it.windSpeed
            payloadCh4Record.windDirection = it.windDirection
            if (payloadCh4Record.attitude?.isNotBlank() != true) {
                payloadCh4Record.attitudeList = mutableListOf(
                    it.yaw, it.pitch, it.roll,
                    it.gimbalYaw,
                    it.gimbalPitch,
                    it.gimbalRoll,
                )
            }

        }

        // 增加逻辑，判断当前数据是否包含异常甲烷值（没有清洗过的数据);如果包含，则重新计算去获取新的经纬度、姿态数据
        checkCh4AlarmAndResetFlightData(payloadCh4Record,rangeAttitudeList)
    }

    /**
     * 判断甲烷消息原始数据，如果有甲烷告警。则查询飞行数据临时数组找到更匹配的飞行数据/坐标数据，写入baselist attributeList
     * 前提条件： 暂定每秒中获取的甲烷数据数量是10个
     * @param rangeAttitudeList
     */
    suspend fun checkCh4AlarmAndResetFlightData(payloadCh4Record: Ch4PayloadJsonDTO,rangeAttitudeList:List<FlightTmpStateDTO>) {
        // 甲烷数据数组的size 和 甲烷数据第一个非0索引位置；
        val ch4ListSize = payloadCh4Record.ch4.size
        var ch4FirstAlarmDataIndex: Int? = null
        payloadCh4Record.ch4.forEachIndexed { index, d ->
            if (d > 0) {
                ch4FirstAlarmDataIndex = index
            }
        }
        // 没有非0甲烷值，直接返回数据
        if (ch4FirstAlarmDataIndex == null) {
            return
        }
//        var compareFlighStateList: List<FlightTmpStateDTO>? = null
//        try {
//            compareFlighStateList = mutex.withLock {
//                ConstantUtil.latestFlightState.flightTmpStateList.toList()
//                    .filter {
//                        it.recordTime >= payloadCh4Record.recordTimestamp!! - 1000 && it.recordTime <= payloadCh4Record.recordTimestamp!!
//                    }
//            }
//        } catch (e: Exception) {
//            compareFlighStateList = null
//        }

//        // 获得当前时间，前1秒内的坐标飞行数据
//        val compareFlighStateList = app.baseInfoVM.flightStateFlowModel.flightTmpStateList.toList().filter{
////                AppLog.i(this::class.simpleName, "checkCh4AlarmAndResetFlightData flightTmpStateList ${payloadCh4Record.recordTimestamp} ${it.recordTime} $it")
//            it.recordTime >= payloadCh4Record.recordTimestamp!!-1000 && it.recordTime <= payloadCh4Record.recordTimestamp!!
//        }.toList()
        //如果空，保留原来的飞行数据
        if (rangeAttitudeList.isEmpty()) {
            return
        }
        // 计算甲烷位置对应的飞行数据位置
        val attitudeIndex = (rangeAttitudeList.size * ch4FirstAlarmDataIndex.toDouble() / ch4ListSize).toInt()

        var compareData = rangeAttitudeList.getOrElse(attitudeIndex) {
            rangeAttitudeList.last()
        }
//        // 计算甲烷值所处的位置，使用这个位置去匹配时间点（）
//        val indexSubPercent =
//            if (ch4FirstAlarmDataIndex!! > 10) 0.0 else (10 - ch4FirstAlarmDataIndex!!).toDouble() / 10
//        val compareTimestamp = payloadCh4Record.recordTimestamp!! - (1000 * indexSubPercent).toInt()
//
//        var compareData: FlightTmpStateDTO? = null
//        rangeAttitudeList.forEach {
//            if (it.recordTime >= compareTimestamp) {
//                compareData = it
//                return@forEach
//            }
//        }
//        if (compareData == null) {
//            compareData = rangeAttitudeList.last()
//        }
        // 使用坐标重新定义数据
        compareData?.let {
            payloadCh4Record.baseList.set(2, String.format(Locale.US, "%.6f", it.lon))
            payloadCh4Record.baseList.set(3, String.format(Locale.US, "%.6f", it.lat))
            payloadCh4Record.baseList.set(4, String.format(Locale.US, "%.2f", it.alt))

            payloadCh4Record.baseList.set(5, String.format(Locale.US, "%.2f", it.yaw))
            payloadCh4Record.baseList.set(6, String.format(Locale.US, "%.2f", it.gimbalYaw))
            payloadCh4Record.baseList.set(11, String.format(Locale.US, "%.2f", it.gimbalPitch))
            payloadCh4Record.baseList.set(12, String.format(Locale.US, "%.2f", it.gimbalRoll))
            payloadCh4Record.baseList.set(13, String.format(Locale.US, "%.2f", it.velocityX))
            payloadCh4Record.baseList.set(14, String.format(Locale.US, "%.2f", it.velocityY))
            payloadCh4Record.baseList.set(15, String.format(Locale.US, "%.2f", it.velocityZ))
        }
    }

    /**
     * 使用遥控器订阅的飞行数据填充甲烷记录的baseInfo
     */
    fun handleRecordLatLngReDefine(baseInfoList: MutableList<String>) {
//        ConstantUtil.latestFlightState.flightStateDTO.let {
        flightRepository.uavInfo.value.let {
            // 定义经纬度

            if (it.gpsState == true) {
                baseInfoList[2] = String.format(Locale.US, "%.6f", it.lon)
                baseInfoList[3] = String.format(Locale.US, "%.6f", it.lat)
                baseInfoList[4] = String.format(Locale.US, "%.2f", it.alt)

                baseInfoList[9] = it.rtkCount.toString()
                baseInfoList[10] = it.gpsCount.toString()
            } else {
                baseInfoList[2] = "0.0"
                baseInfoList[3] = "0.0"
                baseInfoList[4] = "0.0"
                baseInfoList[9] = "0"
                baseInfoList[10] = "0"
            }
            baseInfoList[7] =
                String.format(Locale.US, "%.2f", (it.takeOffAlt + baseInfoList[4].toDouble()))
            baseInfoList[8] =
                String.format(Locale.US, "%.2f", (it.takeOffAlt + baseInfoList[4].toDouble()))
            baseInfoList[5] = String.format(Locale.US, "%.2f", it.yaw)
            baseInfoList[6] = String.format(Locale.US, "%.2f", it.gimbalYaw)
            baseInfoList[11] = String.format(Locale.US, "%.2f", it.gimbalPitch)
            baseInfoList[12] = String.format(Locale.US, "%.2f", it.gimbalRoll)
            baseInfoList[13] = String.format(Locale.US, "%.2f", it.velocityX)
            baseInfoList[14] = String.format(Locale.US, "%.2f", it.velocityY)
            baseInfoList[15] = String.format(Locale.US, "%.2f", it.velocityZ)
        }
    }

    /**
     * 处理记录版本号：返回遥控器自定义版本号
     */
    fun handleRecordVersionReDefine(sourceRecordVersion: String): String {
        var cachedSourceRecordVersion = loadRecordSourceVersion()
        var cachedCurrentRecordVersion = loadRecordCurrentVersion()
        if (sourceRecordVersion != cachedSourceRecordVersion) {
            cacheRecordSourceVersion(sourceRecordVersion)
            return generateRecordCurrentVersion()!!
        } else {
            if (cachedCurrentRecordVersion != null) {
                return cachedCurrentRecordVersion
            } else {
                return generateRecordCurrentVersion()!!
            }
        }
    }

    // 加载recordSourceVersion
    fun loadRecordSourceVersion(): String? {
        if (recordSourceVersion != null) {
            return recordSourceVersion
        }
        // 从存储获取
        recordSourceVersion =
            SharedPreferencesManager.getStringData(ConstantUtil.SHARED_KEY_RECORD_SOURCE_VERSION)
        return recordSourceVersion
    }

    fun cacheRecordSourceVersion(recordVersion: String) {
        recordSourceVersion = recordVersion
        SharedPreferencesManager.setStringData(
            ConstantUtil.SHARED_KEY_RECORD_SOURCE_VERSION,
            recordVersion
        )
    }

    // 加载新版本号
    fun loadRecordCurrentVersion(): String? {
        return flightRepository.initVersion()
//        ConstantUtil.latestFlightState.initVersion()
//        return ConstantUtil.latestFlightState.flightStateDTO.version
    }

    // 生成新版本号
    fun generateRecordCurrentVersion(): String? {
        flightRepository.clearVersion()
        return flightRepository.initVersion()
//        ConstantUtil.latestFlightState.clearVersion()
//        ConstantUtil.latestFlightState.initVersion()
//        return ConstantUtil.latestFlightState.flightStateDTO.version
    }

    /**
     * 相机productName定义
     */
    fun defineProductNameForCameraType(cameraType: CameraType?):String {
        var productName = cameraType?.name ?: "CAM"
        val nameAr = productName.split("_")
        if (nameAr.size > 1) {
            productName = nameAr[1];
        }
        if (cameraType == CameraType.NOT_SUPPORTED) {
            productName = resolveAircraftShortName(
                productType = flightRepository.productType.value,
                rcType = msdkRepository.rcType.value,
            ).ifBlank { productName }
        }
        return productName
    }

    // 添加psdk版本号监听
    fun addPayloadVersionListener(index: ComponentIndexType) {

        KeyManager.getInstance().cancelListen( KeyTools.createKey(
            PayloadKey.KeyPayloadFirmwareVersion,
            index
        ),baseHolder)

        // 监听psdk版本号
        KeyManager.getInstance().listen(
            KeyTools.createKey(
                PayloadKey.KeyPayloadFirmwareVersion,
                index
            ), baseHolder
        ) { _, v1 ->
            AppLog.i(TAG, "KeyPayloadFirmwareVersion $v1")
            val payloadVersion = if (v1 != null) {
                v1.trim('\u0000')
            } else {
                ""
            }
            // 增加判断，如果版本号是01,00,02开头，则不向下执行
            if (payloadVersion.startsWith("00.") || payloadVersion.startsWith("01.")
                || payloadVersion.startsWith("02.")) {
                return@listen
            }
            updatePayloadVersion(index, payloadVersion)
        }
    }

    // 云台监听
    fun addGimbalListener(index: ComponentIndexType) {
        // 云台模式状态监听
        KeyManager.getInstance()
            .listen(KeyTools.createKey(GimbalKey.KeyGimbalMode, index),
                baseHolder) { _, v1 ->
                if (_payloadMap.value[index]?.gimbalMode != v1) {
                    updatePayload(index) { payloadDTO ->
                        payloadDTO.copy(
                            gimbalMode = v1
                        )
                    }
                }

            }
        // 云台校准状态监听
        KeyManager.getInstance()
            .listen(KeyTools.createKey(GimbalKey.KeyGimbalCalibrationStatus,index),
                baseHolder) { _, v1 ->
                val listencStatus = v1?.status == GimbalCalibrationState.IN_PROGRESS
                if (_payloadMap.value[index]?.gimbalCalibrationStatus != listencStatus) {
                    updatePayload(index) { payloadDTO ->
                        payloadDTO.copy(
                            gimbalCalibrationStatus = listencStatus
                        )
                    }
                }

            }
    }

    /**
     * 负载位置名称转换
     * todo 优化名称转换
     */
    fun componentTransName(index: ComponentIndexType):String {
        return when(index) {
            ComponentIndexType.FPV -> "FPV"
            ComponentIndexType.LEFT_OR_MAIN -> if(ConfigConstant.isChineseLanguage()) "左" else "Left"
            ComponentIndexType.RIGHT -> if(ConfigConstant.isChineseLanguage()) "右" else "Right"
            ComponentIndexType.UP -> if(ConfigConstant.isChineseLanguage()) "上" else "UP"
            ComponentIndexType.INDEX_3 -> if(ConfigConstant.isChineseLanguage()) "位置3" else index.name
            ComponentIndexType.UP_TYPE_C -> if(ConfigConstant.isChineseLanguage()) "上(C)" else "UP(C)"
            ComponentIndexType.UP_TYPE_C_EXT_ONE -> if(ConfigConstant.isChineseLanguage()) "上(C扩展)" else "UP(C EXT)"
            ComponentIndexType.INDEX_6 -> if(ConfigConstant.isChineseLanguage()) "位置6" else index.name
            ComponentIndexType.INDEX_8 -> if(ConfigConstant.isChineseLanguage()) "位置8" else index.name
            ComponentIndexType.INDEX_9 -> if(ConfigConstant.isChineseLanguage()) "位置9" else index.name
            ComponentIndexType.INDEX_10 -> if(ConfigConstant.isChineseLanguage()) "位置10" else index.name
            ComponentIndexType.INDEX_11 -> if(ConfigConstant.isChineseLanguage()) "位置11" else index.name
            ComponentIndexType.INDEX_12 -> if(ConfigConstant.isChineseLanguage()) "位置12" else index.name
            ComponentIndexType.AGGREGATION -> if(ConfigConstant.isChineseLanguage()) "聚合" else index.name
            ComponentIndexType.VISION_ASSIST -> if(ConfigConstant.isChineseLanguage()) "视觉辅助" else index.name
            ComponentIndexType.PORT_1 -> if(ConfigConstant.isChineseLanguage()) "端口1" else index.name.replace("_","")
            ComponentIndexType.PORT_2 -> if(ConfigConstant.isChineseLanguage()) "端口2" else index.name.replace("_","")
            ComponentIndexType.PORT_3 -> if(ConfigConstant.isChineseLanguage()) "端口3" else index.name.replace("_","")
            ComponentIndexType.PORT_4 -> if(ConfigConstant.isChineseLanguage()) "端口4" else index.name.replace("_","")
            ComponentIndexType.PORT_5 -> if(ConfigConstant.isChineseLanguage()) "端口5" else index.name.replace("_","")
            ComponentIndexType.PORT_6 -> if(ConfigConstant.isChineseLanguage()) "端口6" else index.name.replace("_","")
            ComponentIndexType.PORT_7 -> if(ConfigConstant.isChineseLanguage()) "端口7" else index.name.replace("_","")
            ComponentIndexType.PORT_8 -> if(ConfigConstant.isChineseLanguage()) "端口8" else index.name.replace("_","")
            ComponentIndexType.UNKNOWN -> if(ConfigConstant.isChineseLanguage()) "未知" else index.name

            else -> index.name
        }
    }

    // 增加负载对象
    fun putPayload(payloadDTO: PayloadDTO) {
        AppLog.d(TAG, "putPayload $payloadDTO ${_payloadMap.value}")
        _payloadMap.update { oldMap ->
            checkAndInitCh4Payload(payloadDTO)

            oldMap + (payloadDTO.componentIndexType!! to payloadDTO)
        }
        AppLog.i(TAG, "payloadMap after put ${payloadMapSummaryForLog()}")
    }

    /**
     * 更新负载对象
     */
    fun updatePayload(index: ComponentIndexType, initialize: Boolean = true, transform:(PayloadDTO) -> PayloadDTO) {
        AppLog.d(TAG, "updatePayload $index ${_payloadMap.value}")
        _payloadMap.update { oldMap ->
            val oldValue = oldMap[index] ?: return
            val newValue = transform(oldValue)
            if (newValue.payloadVersion.isNullOrBlank()) {
                newValue.payloadVersion = _payloadVersionMap.value[index]
            }
            // 判断更新甲烷对象
            if (initialize) checkAndInitCh4Payload(newValue)
            else if (_ch4ComponentIndex.value == index) _ch4Payload.value = newValue
            oldMap + (index to newValue)
        }
        AppLog.i(TAG, "payloadMap after update ${payloadMapSummaryForLog()}")
    }

    fun defineTmpPayloadName(index: ComponentIndexType,productName: String) {
        if (productName.isNotBlank() && productName != CameraType.PAYLOAD.name) {
            tmpPayloadNameMap[index] = productName
        }
    }

    fun checkAndInitCh4Payload(payloadDTO: PayloadDTO) {
        if (_ch4ComponentIndex.value == payloadDTO.componentIndexType) {
            // 增加判断，如果名称/版本号/连接状态
            ch4PayloadInit(payloadDTO)
        }
    }

    fun removePayload(index: ComponentIndexType) {
        val portIndex = PayloadIndexType.find(index.value())
        tmpPayloadNameMap.remove(index)
        alarmSnapshotInitialization.disconnect(portIndex)
        cancelPayloadOfflineConfirm(index)
        cameraConnectedIndexes.remove(index)
        payloadBasicInfoConnectedIndexes.remove(index)
        AppLog.d(TAG, "removePayload $index ${_payloadMap.value}")
        _payloadMap.update { oldMap ->
            oldMap - index
        }
        val activeSession = msdkRepository.pilotSession.value
        scope.launch(receiveDispatcher) {
            if (subscriptions?.session == activeSession && !_payloadMap.value.containsKey(index)) {
                subscriptions?.forget(portIndex)
                if (displayPort == portIndex) selectDisplayPort(activeSession, null)
            }
        }
        AppLog.i(TAG, "payloadMap after remove ${payloadMapSummaryForLog()}")
        if (_ch4ComponentIndex.value == index) {
            flightRepository.historyRecordPolicy.endStaticSession()
            _ch4ComponentIndex.value = null
            _ch4Payload.value = null
        }
    }


    private fun payloadMapSummaryForLog(): String {
        val payloadMap = _payloadMap.value
        if (payloadMap.isEmpty()) {
            return "size=0 []"
        }
        val payloadItems = payloadMap.entries
            .sortedBy { it.key.value() }
            .joinToString(prefix = "[", postfix = "]") { (index, payload) ->
                "index=$index, " +
                    "component=${payload.componentIndexType}, " +
                    "payloadIndex=${payload.payloadIndexType}, " +
                    "name=${payload.productName}, " +
                    "isConnected=${payload.isConnected}, " +
                    "isReady=${payload.isReady}, " +
                    "isCamera=${payload.isCamera}, " +
                    "isGimbalConnected=${payload.isGimbalConnected}, " +
                    "cameraType=${payload.cameraType}, " +
                    "gimbalSn=${payload.gimbalSerialNumber.orEmpty()}, " +
                    "basicSn=${payload.payloadBasicInfo?.serialNumber.orEmpty()}, " +
                    "payloadVersion=${payload.payloadVersion.orEmpty()}, " +
                    "basicFirmware=${payload.payloadBasicInfo?.firmwareVersion.orEmpty()}"
            }
        return "size=${payloadMap.size} $payloadItems"
    }


    fun stopPayloadListener() {
        alarmSnapshotInitialization.clear()
        AppLog.d(TAG, "stopPayloadListener")
        synchronized(payloadOfflineConfirmJobs) {
            payloadOfflineConfirmJobs.values.forEach { it.cancel() }
            payloadOfflineConfirmJobs.clear()
        }
        // 停止监听负载在线状态
        KeyManager.getInstance().cancelListen(baseHolder)
        // 负载列表清空
        _payloadMap.value = emptyMap()
        flightRepository.historyRecordPolicy.endStaticSession()
        _ch4ComponentIndex.value = null
        _ch4Payload.value = null
        _payloadVersionMap.value = emptyMap()

        tmpPayloadNameMap.clear()
        cameraConnectedIndexes.clear()
        payloadBasicInfoConnectedIndexes.clear()
        runtimeState.markListenerStopped()
    }

    /**
     * 进程退出前停止 PSDK 回调和本仓库创建的所有协程。
     * 后台运行时不能调用，后台上传依赖该 Scope 持续接收负载数据。
     */
    fun shutdownForAppExit() {
        stopPayloadListener()
        scope.cancel()
        runtimeState.markRuntimeStopped()
        AppLog.i(TAG, "payload repository shutdown for app exit")
    }

    fun getPayloadName(componentIndexType: ComponentIndexType?): String {
        var payloadName = ""
        if (componentIndexType == ComponentIndexType.FPV) {
            payloadName = "FPV"
        } else {
            val payload = getPayload(componentIndexType)

            if (payload?.isCamera == true && payload.cameraType != CameraType.PAYLOAD) {
                payloadName = payload.cameraType?.name ?: "";
            } else {
                payloadName = payload?.productName ?: "Other"
            }
        }
        payloadName = payloadName.replace("ZENMUSE_", "")
        return payloadName
    }

    fun getPayload(componentIndexType: ComponentIndexType?): PayloadDTO? {
        if (componentIndexType == null) {
            return null
        }
        if (_payloadMap.value.contains(componentIndexType)) {
            return _payloadMap.value.get(componentIndexType)
        } else {
            if (ComponentIndexType.LEFT_OR_MAIN.equals(componentIndexType) && _payloadMap.value.contains(
                    ComponentIndexType.PORT_1)) {
                return _payloadMap.value.get(ComponentIndexType.PORT_1)
            } else if (ComponentIndexType.RIGHT.equals(componentIndexType) && _payloadMap.value.contains(
                    ComponentIndexType.PORT_2)) {
                return _payloadMap.value.get(ComponentIndexType.PORT_2)
            }
        }
        return null
    }



}
