package com.kingfisheruav.uavbase.repository

import android.content.Context
import android.util.Log
import com.dji.wpmzsdk.common.utils.kml.GpsUtils
import com.kingfisheruav.uavbase.db.entity.WaypointRecordDO
import com.kingfisheruav.uavbase.models.dto.FlightStatusDTO
import com.kingfisheruav.uavbase.models.dto.FlightTmpStateDTO
import com.kingfisheruav.uavbase.models.dto.GeoLngLatDTO
import com.kingfisheruav.uavbase.models.dto.MissionStateDTO
import com.kingfisheruav.uavbase.models.dto.UavInfoDTO
import com.kingfisheruav.uavbase.services.MsdkRepository
import com.kingfisheruav.uavbase.services.UavProductHandleService
import com.kingfisheruav.uavbase.services.WaypointRecordService
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.ConstantUtil
import com.kingfisheruav.uavbase.utils.GeoUtils
import com.kingfisheruav.uavbase.utils.LogUtil
import com.tencent.bugly.crashreport.CrashReport
import dagger.hilt.android.qualifiers.ApplicationContext
import dji.sdk.keyvalue.key.AirLinkKey
import dji.sdk.keyvalue.key.BatteryKey
import dji.sdk.keyvalue.key.FlightControllerKey
import dji.sdk.keyvalue.key.GimbalKey
import dji.sdk.keyvalue.key.KeyTools
import dji.sdk.keyvalue.key.ProductKey
import dji.sdk.keyvalue.key.RemoteControllerKey
import dji.sdk.keyvalue.key.RtkMobileStationKey
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.sdk.keyvalue.value.common.MultiControlChannel
import dji.sdk.keyvalue.value.flightcontroller.FlightControlAuthorityChangeReason
import dji.sdk.keyvalue.value.flightcontroller.GPSSignalLevel
import dji.sdk.keyvalue.value.flightcontroller.GoHomeState
import dji.sdk.keyvalue.value.flightcontroller.WindDirection
import dji.sdk.keyvalue.value.product.ProductType
import dji.sdk.keyvalue.value.remotecontroller.RemoteControllerType
import dji.sdk.keyvalue.value.rtkmobilestation.GNSSType
import dji.v5.common.callback.CommonCallbacks
import dji.v5.common.error.IDJIError
import dji.v5.manager.KeyManager
import dji.v5.manager.aircraft.rtk.RTKCenter
import dji.v5.manager.aircraft.virtualstick.VirtualStickManager
import dji.v5.manager.aircraft.virtualstick.VirtualStickState
import dji.v5.manager.aircraft.virtualstick.VirtualStickStateListener
import dji.v5.manager.datacenter.livestream.LiveStreamManager
import dji.v5.manager.datacenter.livestream.LiveStreamStatus
import dji.v5.manager.datacenter.livestream.LiveStreamStatusListener
import dji.v5.manager.datacenter.livestream.StreamQuality
import dji.v5.ux.util.SharedPreferencesManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.ConcurrentLinkedDeque
import com.kingfisheruav.uavbase.utils.PayloadHistoryRecordPolicy
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * 飞行器功能仓库
 *  飞行器状态监听
 */
@OptIn(FlowPreview::class)
@Singleton
class FlightRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val msdkRepository: MsdkRepository,
//    private val uavProductHandleService: UavProductHandleService,
    private val waypointRecordService: WaypointRecordService
) {

    // 监听器holder(监听飞控上线状态)
    private val baseHolder = Any()

    // 监听器holder（飞控上线后的其他飞机数据监听）
    private val flightStateHolder = Any()
    private var historyFlightStateHolder: Any? = null
    val historyRecordPolicy = PayloadHistoryRecordPolicy()
    private var gimbalAttitudeIndex: ComponentIndexType? = null

    companion object {
        private const val TAG = "FlightRepository"
        private const val AIRCRAFT_OSD_ATTITUDE_SAMPLE_INTERVAL_MS = 100L
        private const val AIRCRAFT_OSD_ATTITUDE_CACHE_LIMIT = 60
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * 飞机连接状态
     */
    private val _flightControllerConnection = MutableStateFlow(false)
    val flightControllerConnection: StateFlow<Boolean> = _flightControllerConnection.asStateFlow()

    /**
     * 飞机起飞状态
     */
    private val _isFlying = MutableStateFlow(false)
    val isFlying: StateFlow<Boolean> = _isFlying.asStateFlow()

    /**
     * 飞行数据map（UI地图订阅使用）
     */
    private val _flightInfoMap = MutableStateFlow<Map<String, String>>(emptyMap())
    val flightInfoMap: StateFlow<Map<String, String>> = _flightInfoMap.asStateFlow()

    // 视频直播状态监听器
    var liveStreamListener: LiveStreamStatusListener? = null
    @Volatile
    private var zkLiveStreamingOverride = false

    /**
     * Custom frame pushing is not reported by DJI's LiveStreamManager. Keep its
     * state in the same flight snapshot and prevent the DJI callback from
     * immediately overwriting it with false.
     */
    fun updateZkLiveStreaming(
        streaming: Boolean,
        index: String? = null,
        quality: Int? = null,
        type: String? = null
    ) {
        zkLiveStreamingOverride = streaming
        // ZK 使用自定义帧推流，DJI 的直播状态回调会被 override 屏蔽；
        // OSD 必须在此处直接读取 ILiveStreamManager 的实际相机与清晰度。
        val manager = LiveStreamManager.getInstance()
        val actualIndex = if (streaming) manager.cameraIndex?.name ?: index else index
        val actualQuality = if (streaming) {
            when (manager.liveStreamQuality) {
                StreamQuality.SD -> 1
                StreamQuality.HD -> 2
                StreamQuality.FULL_HD -> 3
                else -> quality
            }
        } else {
            quality
        }
        AppLog.i("FlightRepository", "update ZK live OSD streaming=$streaming camera=$actualIndex quality=$actualQuality")
        updateUavInfo {
            copy(
                cIsLiveStreaming = streaming,
                cVideoIndex = actualIndex ?: cVideoIndex,
                cVideoQuality = actualQuality ?: cVideoQuality,
                cVideoType = type ?: cVideoType
            )
        }
    }

    /**
     *遥控器双控通道
     */
    private val _remoteChannelTag = MutableStateFlow<MultiControlChannel>(MultiControlChannel.CHANNEL_A)
    val remoteChannelTag: StateFlow<MultiControlChannel> = _remoteChannelTag.asStateFlow()

    /**
     *遥控器双控通道
     */
    private val _productType = MutableStateFlow<ProductType>(ProductType.UNKNOWN)
    val productType: StateFlow<ProductType> = _productType.asStateFlow()

    /**
     * 飞机产品固件版本
     */
    private val _productFirmwareVersion = MutableStateFlow("")
    val productFirmwareVersion: StateFlow<String> = _productFirmwareVersion.asStateFlow()

    /**
     * 飞控固件版本
     */
    private val _flightControllerFirmwareVersion = MutableStateFlow("")
    val flightControllerFirmwareVersion: StateFlow<String> = _flightControllerFirmwareVersion.asStateFlow()

    /**
     * 飞机SN
     */
    private val _aircraftSn = MutableStateFlow("")
    val aircraftSn: StateFlow<String> = _aircraftSn.asStateFlow()


    /**
     *无人机飞行数据/姿态数据对象
     */
    private val _uavInfo = MutableStateFlow(UavInfoDTO(""))
    val uavInfo: StateFlow<UavInfoDTO> = _uavInfo.asStateFlow()

    /**
     *航线信息数据对象
     */
    private val _missionState = MutableStateFlow(MissionStateDTO(""))
    val missionState: StateFlow<MissionStateDTO> = _missionState.asStateFlow()

    /**
     * 存储过去几秒的临时飞行数据记录队列 LinkList, 最多100条；超出每次移除第一条。
     */
    val uavInfoCache = ConcurrentLinkedDeque<FlightTmpStateDTO>()
    private val aircraftOsdAttitudeCache = ConcurrentLinkedDeque<FlightTmpStateDTO>()
    private val lastAircraftOsdAttitudeSampleTime = AtomicLong(0L)
    /**
     * 飞行数据列表最大数据量（最大100条）
     */
    val FLIGHT_STATE_LIST_LIMIT = 200

    init {
        scope.launch{
            // 1秒内的变更不频繁触发
            msdkRepository.registerState.debounce(1000).collect{ isRegister ->
                if (isRegister) {
                    startBaseRegister()
                } else {
                    stopRegister(baseHolder)
                    updateFlightControllerConnection(false)
                }
            }
        }

        scope.launch{
            // 监听飞机上线状态，执行监听/注销; 1秒防抖
            _flightControllerConnection.debounce(1000).collect{ isConnected ->
                if (isConnected) {
                    startFlightStateRegister()
                } else {
                    stopFlightStateRegister(flightStateHolder)
                }
            }
        }

    }


    fun updateUavInfo(update: UavInfoDTO.() -> UavInfoDTO): UavInfoDTO {
        val old = _uavInfo.value
        val newState = old.update()
        _uavInfo.value = newState
        return newState
    }

    fun updateMissionState(update: MissionStateDTO.() -> MissionStateDTO):MissionStateDTO {
        val old = _missionState.value
        val newState = old.update()
        Log.d(TAG, "updateMissionState newState $newState")
        _missionState.value = newState
        return newState
    }

    /**
     * 添加飞机姿态数据缓存列表（不超过限制的队列容量）
     */
    fun addUavInfoCache(flightState:FlightTmpStateDTO) {
        uavInfoCache.addLast(flightState)
        while(uavInfoCache.size > FLIGHT_STATE_LIST_LIMIT) {
            uavInfoCache.removeFirst()
        }
    }

    fun cleanUavInfoCache() {
        uavInfoCache.clear()
    }

    fun consumeAircraftOsdAttitudeSamples(fromExclusive: Long, toInclusive: Long): List<FlightTmpStateDTO> {
        val result = aircraftOsdAttitudeCache
            .filter { it.recordTime > fromExclusive && it.recordTime <= toInclusive }

        while (true) {
            val first = aircraftOsdAttitudeCache.peekFirst() ?: break
            if (first.recordTime <= toInclusive) {
                aircraftOsdAttitudeCache.pollFirst()
            } else {
                break
            }
        }

        return result
    }

    fun cleanAircraftOsdAttitudeCache() {
        aircraftOsdAttitudeCache.clear()
        lastAircraftOsdAttitudeSampleTime.set(0L)
    }

    /**
     * 判断飞机姿态数据是否有变化
     */
    fun uavInfoHasChange(sourceState:FlightTmpStateDTO?, flightState:FlightTmpStateDTO):Boolean {
        var hasChange = false
        if (sourceState == null) {
            hasChange = true
        } else {
            // 时间间隔小于50ms
            if (flightState.recordTime - sourceState.recordTime < 50 ) {
                hasChange = false
            } else if ( sourceState.lon != flightState.lon || sourceState.lat != flightState.lat
                || abs(sourceState.gimbalRoll - flightState.gimbalRoll) > 0.1
                || abs(sourceState.gimbalPitch - flightState.gimbalPitch) > 0.1
                || abs(sourceState.gimbalYaw - flightState.gimbalYaw) > 0.1
                || abs(sourceState.gimbalHeadingYaw - flightState.gimbalHeadingYaw) > 0.1
                || abs(sourceState.alt - flightState.alt) > 0.001
            ) {
                hasChange = true
            }
        }
        return hasChange
    }

    fun startBaseRegister() {
        // 监听飞控连接状态
        KeyManager.getInstance()
            .listen(KeyTools.createKey(FlightControllerKey.KeyConnection), baseHolder) { _, v1 ->
                AppLog.i(TAG, "FlightControllerKey KeyConnection $v1")
                updateFlightControllerConnection(v1 ?: false)
//                baseInfoVM.updateFlightConnection(v1 ?: false)
                CrashReport.putUserData(context, "KeyConnection",v1?.toString())
            }
        refreshFlightControllerConnectionSnapshot()
    }

    fun refreshFlightControllerConnectionSnapshot() {
        runCatching {
            KeyManager.getInstance().getValue(KeyTools.createKey(FlightControllerKey.KeyConnection))
        }.onSuccess { connected ->
            AppLog.i(TAG, "FlightControllerKey KeyConnection snapshot $connected")
            updateFlightControllerConnection(connected ?: false)
            CrashReport.putUserData(context, "KeyConnection", connected?.toString())
        }.onFailure {
            AppLog.w(TAG, "FlightControllerKey KeyConnection snapshot failed ${it.message}")
        }
    }

    @Synchronized
    private fun updateFlightControllerConnection(connected: Boolean) {
        if (connected != _flightControllerConnection.value) {
            val previous = historyFlightStateHolder
            val holder = if (connected) Any() else null
            synchronized(historyRecordPolicy) {
                historyFlightStateHolder = holder
                historyRecordPolicy.updateFlightState(null)
            }
            runCatching {
                previous?.let { KeyManager.getInstance().cancelListen(it) }
                if (holder != null) {
                    // An already grounded aircraft may not change state after the listener is attached.
                    KeyManager.getInstance().listen(KeyTools.createKey(FlightControllerKey.KeyIsFlying), holder, true) { _, flying ->
                        synchronized(historyRecordPolicy) {
                            if (historyFlightStateHolder === holder) historyRecordPolicy.updateFlightState(flying)
                        }
                    }
                }
            }.onFailure { AppLog.w(TAG, "History flight state listener: ${it.message}") }
        }
        _flightControllerConnection.value = connected
        updateUavInfo {
            copy(
                uavConnection = connected
            )
        }
    }


    /**
     * 注销当前类持有的所有监听
     */
    fun stopRegister(holder: Any) {
        KeyManager.getInstance().cancelListen(holder)
    }

    fun stopFlightStateRegister(holder:Any) {
        KeyManager.getInstance().cancelListen(holder)
        _aircraftSn.value = ""
        _productFirmwareVersion.value = ""
        _flightControllerFirmwareVersion.value = ""
        // 清除其他监听
        RTKCenter.getInstance().clearAllRTKLocationInfoListener()
        RTKCenter.getInstance().clearAllRTKSystemStateListener()
        liveStreamListener?.let{
            LiveStreamManager.getInstance().removeLiveStreamStatusListener(it)
        }
        VirtualStickManager.getInstance().clearAllVirtualStickStateListener()
        resetBatteryConnectionState()
        cleanAircraftOsdAttitudeCache()

    }

    fun triggerFlightTmpStateAdd(currentUavInfo: UavInfoDTO) {
        val recordTime = System.currentTimeMillis()
        sampleAircraftOsdAttitude(recordTime, currentUavInfo)
        scope.launch{
            addUavInfoCache(buildFlightTmpState(recordTime, currentUavInfo))
//            ConstantUtil.latestFlightState.addFlightTmpStateList(
//                FlightTmpStateDTO(System.currentTimeMillis(),
//                    ConstantUtil.latestFlightState.flightStateDTO.lon,
//                    ConstantUtil.latestFlightState.flightStateDTO.lat,
//                    ConstantUtil.latestFlightState.flightStateDTO.alt,
//                    yaw = ConstantUtil.latestFlightState.flightStateDTO.uavAttr.yaw,
//                    roll = ConstantUtil.latestFlightState.flightStateDTO.uavAttr.roll,
//                    pitch = ConstantUtil.latestFlightState.flightStateDTO.uavAttr.pitch,
//                    velocityX = ConstantUtil.latestFlightState.flightStateDTO.uavAttr.velocityX,
//                    velocityY = ConstantUtil.latestFlightState.flightStateDTO.uavAttr.velocityY,
//                    velocityZ = ConstantUtil.latestFlightState.flightStateDTO.uavAttr.velocityZ,
//                    gimbalRoll = ConstantUtil.latestFlightState.flightStateDTO.gimbalAttr.roll,
//                    gimbalYaw = ConstantUtil.latestFlightState.flightStateDTO.gimbalAttr.yaw,
//                    gimbalHeadingYaw = ConstantUtil.latestFlightState.flightStateDTO.gimbalAttr.headingYaw,
//                    gimbalPitch = ConstantUtil.latestFlightState.flightStateDTO.gimbalAttr.pitch
//                )
//            )
        }
    }

    fun normalizeLatLon(positionData: Double, precision:Int = 6): Double {
        if (abs(positionData) <= 1e-7) {
            return 0.0
        } else {
            return String.format(Locale.US,"%.${precision}f", positionData).toDouble()
        }
    }

    private fun switchGimbalAttitudeListener(productType: ProductType) {
        val newIndex = if (productType == ProductType.DJI_MATRICE_400) {
            ComponentIndexType.PORT_1
        } else {
            ComponentIndexType.LEFT_OR_MAIN
        }
        if (gimbalAttitudeIndex == newIndex) return

        gimbalAttitudeIndex?.let { oldIndex ->
            KeyManager.getInstance().cancelListen(
                KeyTools.createKey(GimbalKey.KeyGimbalAttitude, oldIndex),
                flightStateHolder
            )
        }
        gimbalAttitudeIndex = newIndex
        KeyManager.getInstance().listen(
            KeyTools.createKey(GimbalKey.KeyGimbalAttitude, newIndex),
            flightStateHolder
        ) { _, attitude ->
            AppLog.d(TAG, "ListenKeyGimbalAttitude index=$newIndex attitude=$attitude")
            attitude ?: return@listen

            val newUavInfo = updateUavInfo {
                copy(
                    gimbalYaw = normalizeLatLon(attitude.yaw, 2),
                    gimbalPitch = normalizeLatLon(attitude.pitch, 2),
                    gimbalRoll = normalizeLatLon(attitude.roll, 2),
                )
            }
            triggerFlightTmpStateAdd(newUavInfo)
        }
    }

    /**
     * 飞机上线后的监听器
     */
    fun startFlightStateRegister() {
        // 初始化飞行数据版本
        initVersion()
//        ConstantUtil.latestFlightState.initVersion()
        // 重置数据
        resetData()
//        ConstantUtil.latestFlightState.resetData()
        refreshAircraftSn()
        KeyManager.getInstance()
            .listen(KeyTools.createKey(FlightControllerKey.KeySerialNumber), flightStateHolder) { _, v1 ->
                _aircraftSn.value = normalizeSn(v1)
                AppLog.i(TAG, "aircraft sn ${_aircraftSn.value.ifBlank { "<empty>" }}")
            }
        KeyManager.getInstance()
            .listen(KeyTools.createKey(FlightControllerKey.KeyFirmwareVersion), flightStateHolder) { _, v1 ->
                _flightControllerFirmwareVersion.value = normalizeSn(v1)
                AppLog.i(TAG, "flight controller firmware ${_flightControllerFirmwareVersion.value.ifBlank { "<empty>" }}")
            }
        // 监听飞机类型
        KeyManager.getInstance()
            .listen(KeyTools.createKey(ProductKey.KeyProductType), flightStateHolder) { _, v1 ->
                AppLog.i("ApplicationForegroundService", "KeyProductType $v1")
                _productType.value = v1 ?: ProductType.UNKNOWN
                switchGimbalAttitudeListener(_productType.value)
                CrashReport.putUserData(context, "KeyProductType",v1?.toString())
            }
        KeyManager.getInstance()
            .listen(KeyTools.createKey(ProductKey.KeyFirmwareVersion), flightStateHolder) { _, v1 ->
                _productFirmwareVersion.value = normalizeSn(v1)
                AppLog.i(TAG, "product firmware ${_productFirmwareVersion.value.ifBlank { "<empty>" }}")
            }

        // 图传状态：遥控器 OSD 使用监听缓存，避免每次周期上报时主动读取 Key。
        KeyManager.getInstance().listen(KeyTools.createKey(AirLinkKey.KeyConnection), flightStateHolder) { _, value ->
            updateUavInfo { copy(airLinkConnection = value ?: false) }
        }
        KeyManager.getInstance().listen(KeyTools.createKey(AirLinkKey.KeyAirLinkType), flightStateHolder) { _, value ->
            updateUavInfo { copy(airLinkType = value?.toString().orEmpty()) }
        }
        KeyManager.getInstance().listen(KeyTools.createKey(AirLinkKey.KeySignalQuality), flightStateHolder) { _, value ->
            updateUavInfo { copy(airLinkSignalQuality = value ?: 0) }
        }
        KeyManager.getInstance().listen(KeyTools.createKey(AirLinkKey.KeyDynamicDataRate), flightStateHolder) { _, value ->
            updateUavInfo { copy(airLinkDynamicDataRate = value ?: 0.0) }
        }
        KeyManager.getInstance().listen(KeyTools.createKey(AirLinkKey.KeyFrequencyBand), flightStateHolder) { _, value ->
            updateUavInfo { copy(airLinkFrequencyBand = value?.toString().orEmpty()) }
        }
        KeyManager.getInstance().listen(KeyTools.createKey(AirLinkKey.KeyChannelSelectionMode), flightStateHolder) { _, value ->
            updateUavInfo { copy(airLinkChannelSelectionMode = value?.toString().orEmpty()) }
        }
        KeyManager.getInstance().listen(KeyTools.createKey(AirLinkKey.KeyBandwidth), flightStateHolder) { _, value ->
            updateUavInfo { copy(airLinkBandwidth = value?.toString().orEmpty()) }
        }
        KeyManager.getInstance().listen(KeyTools.createKey(AirLinkKey.KeyFrequencyPoint), flightStateHolder) { _, value ->
            updateUavInfo { copy(airLinkFrequencyPoint = value ?: 0) }
        }
        KeyManager.getInstance().listen(KeyTools.createKey(AirLinkKey.KeyWlmLinkQualityLevel), flightStateHolder) { _, value ->
            updateUavInfo { copy(airLinkWlmLinkQualityLevel = value?.toString().orEmpty()) }
        }

        // 监听起飞状态
        KeyManager.getInstance().listen(KeyTools.createKey(FlightControllerKey.KeyIsFlying),
            flightStateHolder) { ov, nv ->
            _isFlying.value = nv ?: false
            AppLog.i("BaseinfoVM", "is flying $ov $nv")
            LogUtil.recordLog("KeyIsFlying: $ov $nv")
            if (nv == false) {
                cleanAircraftOsdAttitudeCache()
//                ConstantUtil.latestFlightState.flightStateDTO.uavState = "notFly"
                updateUavInfo {
                    copy(
                        uavState = "notFly"
                    )
                }
            } else {
                val sourceUavState = _uavInfo.value.uavState
                if (sourceUavState == "goHome"
                    || sourceUavState == "landing") {
                    return@listen
                }
//                ConstantUtil.latestFlightState.flightStateDTO.uavState = "flying"
                updateUavInfo {
                    copy(
                        uavState = "flying"
                    )
                }
            }
        }
        // 返航状态
        KeyManager.getInstance().listen(KeyTools.createKey(FlightControllerKey.KeyGoHomeStatus),
            flightStateHolder) { ov, nv ->
            LogUtil.recordLog("KeyGoHomeStatus: $ov $nv")
            var newUavState: String
            if (GoHomeState.RETURNING_TO_HOME == nv) {
//                ConstantUtil.latestFlightState.flightStateDTO.uavState = "goHome"
                newUavState = "goHome"
            } else if (GoHomeState.LANDING == nv) {
//                ConstantUtil.latestFlightState.flightStateDTO.uavState = "landing"
                newUavState = "landing"
            } else {
//                ConstantUtil.latestFlightState.flightStateDTO.uavState = if(_isFlying.value) "flying" else "notFly"
                newUavState = if(_isFlying.value) "flying" else "notFly"
            }
            updateUavInfo {
                copy(
                    uavState = newUavState
                )
            }
        }
        // 电量告警
        KeyManager.getInstance().listen(KeyTools.createKey(FlightControllerKey.KeyIsLowBatteryWarning),
            flightStateHolder) {ov,nv ->
            LogUtil.recordLog("KeyIsLowBatteryWarning: $ov $nv")
            var uavWarningState: String
            if (nv == true) {
//                ConstantUtil.latestFlightState.flightStateDTO.uavWarningState = "lowBattery"
                uavWarningState = "lowBattery"
            } else {
//                ConstantUtil.latestFlightState.flightStateDTO.uavWarningState = "none"
                uavWarningState = "none"
            }
            updateUavInfo {
                copy(
                    uavWarningState = uavWarningState
                )
            }
        }

        KeyManager.getInstance().listen(KeyTools.createKey(FlightControllerKey.KeyIsSeriousLowBatteryWarning),
            flightStateHolder) {ov, nv ->
            LogUtil.recordLog("KeyIsSeriousLowBatteryWarning: $ov $nv")
//            if (nv == true) {
//                ConstantUtil.latestFlightState.flightStateDTO.uavWarningState = "seriousLowBattery"
//            } else {
//                ConstantUtil.latestFlightState.flightStateDTO.uavWarningState = "none"
//            }
            updateUavInfo {
                copy(
                    uavWarningState = if (nv == true) "seriousLowBattery" else "none"
                )
            }
        }

        // 位置监听器
        KeyManager.getInstance().listen(KeyTools.createKey(FlightControllerKey.KeyAircraftLocation3D),
            flightStateHolder) { ov, nv ->
            nv?.let {
                val sourceUavInfo = _uavInfo.value
                val sourceRtkState = sourceUavInfo.rtkState
                if (sourceRtkState == "working") {
                    updateUavInfo {
                        copy(
                            havePositionInfo = true
                        )
                    }
                    return@let
                }

                val egm = GpsUtils.egm96Altitude(sourceUavInfo.rtkTakeOffAlt, it.latitude, it.longitude)
//                ConstantUtil.latestFlightState.flightStateDTO.rtkTakeOffAltEGM96 = egm
//                ConstantUtil.latestFlightState.flightStateDTO.takeOffAlt = egm
                val newUavInfo = updateUavInfo {
                    copy(
                        lon = normalizeLatLon(it.longitude),
                        lat = normalizeLatLon(it.latitude),
                        alt = normalizeLatLon(it.altitude),
                        rtkTakeOffAltEGM96 = egm,
                        takeOffAlt = egm
                    )
                }

                val flightInfoTmpMap = mutableMapOf<String, String>()
                flightInfoTmpMap["Pos"] = "${"%.6f".format(it.longitude, Locale.US)},${"%.6f".format(it.latitude, Locale.US)}"
                flightInfoTmpMap["RelAlt"] = "%.1f".format(it.altitude, Locale.US)
                flightInfoTmpMap["Alt"] = "%.1f".format((egm + it.altitude), Locale.US)
                // 计算返航距离
                if (newUavInfo.takeOffLat != 0.0 && newUavInfo.takeOffLon != 0.0) {
                    flightInfoTmpMap["GHDist"] = GeoUtils.distanceMeter(
                        GeoLngLatDTO(it.longitude, it.latitude),
                        GeoLngLatDTO(newUavInfo.takeOffLon,newUavInfo.takeOffLat)).toString()
                }
                _flightInfoMap.update{ oldMap ->
                    oldMap + flightInfoTmpMap
                }
                triggerFlightTmpStateAdd(newUavInfo)

//                ConstantUtil.latestFlightState.flightStateDTO.havePositionInfo = true
//                if (ConstantUtil.latestFlightState.flightStateDTO.rtkState.state == "working") {
//                    return@let
//                }
//                ConstantUtil.latestFlightState.flightStateDTO.lon = normalizeLatLon(it.longitude)
//                ConstantUtil.latestFlightState.flightStateDTO.lat = normalizeLatLon(it.latitude)
//                ConstantUtil.latestFlightState.flightStateDTO.alt = normalizeLatLon(it.altitude)

//                AppLog.i("locationTest", "location ${it.latitude} ${it.longitude} ${it.altitude}")

//                triggerFlightTmpStateAdd()
//                scope.launch(Dispatchers.IO){
//                    ConstantUtil.latestFlightState.addFlightTmpStateList(FlightTmpStateDTO(System.currentTimeMillis(),
//                        it.longitude, it.latitude, it.altitude, yaw = ConstantUtil.latestFlightState.flightStateDTO.uavAttr.yaw,
//                        roll = ConstantUtil.latestFlightState.flightStateDTO.uavAttr.roll, pitch = ConstantUtil.latestFlightState.flightStateDTO.uavAttr.pitch,
//                        velocityX = ConstantUtil.latestFlightState.flightStateDTO.uavAttr.velocityX,
//                        velocityY = ConstantUtil.latestFlightState.flightStateDTO.uavAttr.velocityY,
//                        velocityZ = ConstantUtil.latestFlightState.flightStateDTO.uavAttr.velocityZ,
//                        gimbalRoll = ConstantUtil.latestFlightState.flightStateDTO.gimbalAttr.roll,
//                        gimbalYaw = ConstantUtil.latestFlightState.flightStateDTO.gimbalAttr.yaw,
//                        gimbalHeadingYaw = ConstantUtil.latestFlightState.flightStateDTO.gimbalAttr.headingYaw,
//                        gimbalPitch = ConstantUtil.latestFlightState.flightStateDTO.gimbalAttr.pitch
//                    ))
//                }
//                val egm = GpsUtils.egm96Altitude(ConstantUtil.latestFlightState.flightStateDTO.rtkTakeOffAlt, it.latitude, it.longitude)
//                ConstantUtil.latestFlightState.flightStateDTO.rtkTakeOffAltEGM96 = egm
//                ConstantUtil.latestFlightState.flightStateDTO.takeOffAlt = egm
//
//                val flightInfoTmpMap = mutableMapOf<String, String>()
//                flightInfoTmpMap["Pos"] = "${"%.6f".format(it.longitude, Locale.US)},${"%.6f".format(it.latitude, Locale.US)}"
//                flightInfoTmpMap["RelAlt"] = "%.1f".format(it.altitude, Locale.US)
//                flightInfoTmpMap["Alt"] = "%.1f".format((egm + it.altitude), Locale.US)
//                // 计算返航距离
//                if (ConstantUtil.latestFlightState.flightStateDTO.takeOffLat != 0.0 && ConstantUtil.latestFlightState.flightStateDTO.takeOffLon != 0.0) {
//                    flightInfoTmpMap["GHDist"] = GeoUtils.distanceMeter(
//                        GeoLngLatDTO(it.longitude, it.latitude),
//                        GeoLngLatDTO(ConstantUtil.latestFlightState.flightStateDTO.takeOffLon,ConstantUtil.latestFlightState.flightStateDTO.takeOffLat)).toString()
//                }
//                _flightInfoMap.update{ oldMap ->
//                    oldMap + flightInfoTmpMap
//                }
            }
        }

        //rtk位置(开启rtk只使用rtk坐标，关闭rtk使用KeyAircraftLocation3D的坐标)
        RTKCenter.getInstance().addRTKLocationInfoListener(){
            it?.real3DLocation?.let{realLocation ->
                val currentUavInfo = _uavInfo.value
                if (currentUavInfo.rtkState != "working") {
                    return@let
                }
                val egm = GpsUtils.egm96Altitude(currentUavInfo.rtkTakeOffAlt, realLocation.latitude, realLocation.longitude)
                val newUavInfo = updateUavInfo {
                    copy(
                        lon = normalizeLatLon(realLocation.longitude),
                        lat = normalizeLatLon(realLocation.latitude),
                        alt = normalizeLatLon(realLocation.altitude),
                        rtkTakeOffAltEGM96 = egm,
                        takeOffAlt = egm
                    )
                }
                val flightInfoTmpMap = mutableMapOf<String, String>()
                flightInfoTmpMap["Pos"] = "${"%.6f".format(realLocation.longitude, Locale.US)},${"%.6f".format(realLocation.latitude, Locale.US)}"
                flightInfoTmpMap["RelAlt"] = "%.1f".format(realLocation.altitude, Locale.US)
                flightInfoTmpMap["Alt"] = "%.1f".format((egm + realLocation.altitude), Locale.US)
                // 计算返航距离
                if (newUavInfo.takeOffLat != 0.0 && newUavInfo.takeOffLon != 0.0) {
                    flightInfoTmpMap["GHDist"] = GeoUtils.distanceMeter(
                        GeoLngLatDTO(realLocation.longitude, realLocation.latitude),
                        GeoLngLatDTO(newUavInfo.takeOffLon,newUavInfo.takeOffLat)).toString()
                }

                _flightInfoMap.update{ oldMap ->
                    oldMap + flightInfoTmpMap
                }
                triggerFlightTmpStateAdd(newUavInfo)

//                if (currentUavInfo.rtkState == "working") {
////                    val realLocation = it.real3DLocation
//                    ConstantUtil.latestFlightState.flightStateDTO.lon = normalizeLatLon(realLocation.longitude)
//                    ConstantUtil.latestFlightState.flightStateDTO.lat = normalizeLatLon(realLocation.latitude)
//                    ConstantUtil.latestFlightState.flightStateDTO.alt = normalizeLatLon(realLocation.altitude)
//
//                    //rtk的坐标更新临时数据（判断逻辑)
//                    triggerFlightTmpStateAdd()
////                    scope.launch{
////                        ConstantUtil.latestFlightState.addFlightTmpStateList(
////                            FlightTmpStateDTO(System.currentTimeMillis(),
////                                realLocation.longitude, realLocation.latitude, realLocation.altitude,
////                                yaw = ConstantUtil.latestFlightState.flightStateDTO.uavAttr.yaw,
////                                roll = ConstantUtil.latestFlightState.flightStateDTO.uavAttr.roll,
////                                pitch = ConstantUtil.latestFlightState.flightStateDTO.uavAttr.pitch,
////                                velocityX = ConstantUtil.latestFlightState.flightStateDTO.uavAttr.velocityX,
////                                velocityY = ConstantUtil.latestFlightState.flightStateDTO.uavAttr.velocityY,
////                                velocityZ = ConstantUtil.latestFlightState.flightStateDTO.uavAttr.velocityZ,
////                                gimbalRoll = ConstantUtil.latestFlightState.flightStateDTO.gimbalAttr.roll,
////                                gimbalYaw = ConstantUtil.latestFlightState.flightStateDTO.gimbalAttr.yaw,
////                                gimbalHeadingYaw = ConstantUtil.latestFlightState.flightStateDTO.gimbalAttr.headingYaw,
////                                gimbalPitch = ConstantUtil.latestFlightState.flightStateDTO.gimbalAttr.pitch
////                            )
////                        )
////                    }
////                    AppLog.i("locationTest", "rtk location ${realLocation.latitude} ${realLocation.longitude} ${realLocation.altitude} ")
//                    val egm = GpsUtils.egm96Altitude(ConstantUtil.latestFlightState.flightStateDTO.rtkTakeOffAlt, realLocation.latitude, realLocation.longitude)
//                    ConstantUtil.latestFlightState.flightStateDTO.rtkTakeOffAltEGM96 = egm
//                    ConstantUtil.latestFlightState.flightStateDTO.takeOffAlt = egm
//
//                    val flightInfoTmpMap = mutableMapOf<String, String>()
//                    flightInfoTmpMap["Pos"] = "${"%.6f".format(realLocation.longitude, Locale.US)},${"%.6f".format(realLocation.latitude, Locale.US)}"
//                    flightInfoTmpMap["RelAlt"] = "%.1f".format(realLocation.altitude, Locale.US)
//                    flightInfoTmpMap["Alt"] = "%.1f".format((egm + realLocation.altitude), Locale.US)
//                    // 计算返航距离
//                    if (ConstantUtil.latestFlightState.flightStateDTO.takeOffLat != 0.0 && ConstantUtil.latestFlightState.flightStateDTO.takeOffLon != 0.0) {
//                        flightInfoTmpMap["GHDist"] = GeoUtils.distanceMeter(
//                            GeoLngLatDTO(realLocation.longitude, realLocation.latitude),
//                            GeoLngLatDTO(ConstantUtil.latestFlightState.flightStateDTO.takeOffLon,ConstantUtil.latestFlightState.flightStateDTO.takeOffLat)).toString()
//                    }
//
//                    _flightInfoMap.update{ oldMap ->
//                        oldMap + flightInfoTmpMap
//                    }
//                }
            }
        }

        //返航点
        KeyManager.getInstance().listen(KeyTools.createKey(FlightControllerKey.KeyHomeLocation),
            flightStateHolder) {ov,nv ->
            nv?.let{
                updateUavInfo {
                    copy(
                        takeOffLat = it.latitude,
                        takeOffLon = it.longitude
                    )
                }
//                ConstantUtil.latestFlightState.flightStateDTO.takeOffLat = it.latitude
//                ConstantUtil.latestFlightState.flightStateDTO.takeOffLon = it.longitude
            }
        }
        //起飞点
        KeyManager.getInstance().listen(KeyTools.createKey(RtkMobileStationKey.KeyRTKTakeoffAltitudeInfo),
            flightStateHolder) { ov, nv ->
            nv?.let {
                val oldUavInfo = _uavInfo.value
                var lat = oldUavInfo.lat
                var lon = oldUavInfo.lon
                if (oldUavInfo.havePositionInfo != true) {
                    lat = Double.NaN
                    lon = Double.NaN
                }
                val egm =  GpsUtils.egm96Altitude(it.altitude, lat, lon)
                updateUavInfo {
                    copy (
                        rtkTakeOffAlt = it.altitude,
                        rtkTakeOffAltEGM96 = egm,
                        takeOffAlt = egm
                    )
                }
//                ConstantUtil.latestFlightState.flightStateDTO.rtkTakeOffAlt = it.altitude
//                var lat = ConstantUtil.latestFlightState.flightStateDTO.lat
//                var lon = ConstantUtil.latestFlightState.flightStateDTO.lon
//                if(ConstantUtil.latestFlightState.flightStateDTO.havePositionInfo != true) {
//                    lat = Double.NaN
//                    lon = Double.NaN
//                }
//                var egm =  GpsUtils.egm96Altitude(it.altitude, lat, lon)
//                ConstantUtil.latestFlightState.flightStateDTO.rtkTakeOffAltEGM96 = egm
//                ConstantUtil.latestFlightState.flightStateDTO.takeOffAlt = egm
            }
        }

        // 查看RTK模块开启状态
        RTKCenter.getInstance().getAircraftRTKModuleEnabled(object:
            CommonCallbacks.CompletionCallbackWithParam<Boolean> {
            override fun onSuccess(p0: Boolean?) {
                LogUtil.recordLog("getAircraftRTKModuleEnabled: $p0")
                updateUavInfo {
                    copy(
                        rtkState = UavInfoDTO.convertRtkState(if(p0 == true) "enable" else "disabled")
                    )
                }
//                if (p0 == true) {
//                    ConstantUtil.latestFlightState.flightStateDTO.rtkState.checkSetState("enable")
//                } else {
//                    ConstantUtil.latestFlightState.flightStateDTO.rtkState.checkSetState("disabled")
//                }
            }

            override fun onFailure(p0: IDJIError) {
                updateUavInfo {
                    copy(
                        rtkState = UavInfoDTO.convertRtkState( "error")
                    )
                }
//                ConstantUtil.latestFlightState.flightStateDTO.rtkState.checkSetState("error")
            }
        })
        RTKCenter.getInstance().getRTKMaintainAccuracyEnabled(object:
            CommonCallbacks.CompletionCallbackWithParam<Boolean> {
            override fun onSuccess(p0: Boolean?) {
                LogUtil.recordLog("getRTKMaintainAccuracyEnabled: $p0")
                updateUavInfo {
                    copy(
                        rtkPositionStatus = p0 == true
                    )
                }
//                if (p0 == true) {
//                    ConstantUtil.latestFlightState.flightStateDTO.rtkState.positionStatus = true
//                } else {
//                    ConstantUtil.latestFlightState.flightStateDTO.rtkState.positionStatus = false
//                }
            }

            override fun onFailure(p0: IDJIError) {
                updateUavInfo {
                    copy(
                        rtkPositionStatus = false
                    )
                }
//                ConstantUtil.latestFlightState.flightStateDTO.rtkState.positionStatus = false
            }
        })

        // 添加RTK监听器
        RTKCenter.getInstance().addRTKSystemStateListener(){
            it?.let{
                var isEnabled = false
                var rtkState = if (!it.isRTKEnabled) {
                    UavInfoDTO.convertRtkState("disabled")
                } else if (!it.rtkConnected) {
                    UavInfoDTO.convertRtkState("disConnected")
                } else if (!it.rtkHealthy) {
                    UavInfoDTO.convertRtkState("error")
                } else {
                    isEnabled = true
                    UavInfoDTO.convertRtkState("enable")
                }
                var count = 0
                if (isEnabled) {
                    var gpsCount = 0
                    var glonass = 0
                    var galileo = 0
                    var beidou = 0

                    it.satelliteInfo?.let{rtkSatelliteInfo ->
                        rtkSatelliteInfo.mobileStationReceiver1Info.forEach { one ->
                            when(one.type) {
                                GNSSType.GPS -> gpsCount+=one.count
                                GNSSType.GLONASS -> glonass+=one.count
                                GNSSType.GALILEO -> galileo+=one.count
                                GNSSType.BEIDOU -> beidou+=one.count
                                else -> {}
                            }
                        }
                        rtkSatelliteInfo.mobileStationReceiver2Info.forEach { one ->
                            when(one.type) {
                                GNSSType.GPS -> gpsCount+=one.count
                                GNSSType.GLONASS -> glonass+=one.count
                                GNSSType.GALILEO -> galileo+=one.count
                                GNSSType.BEIDOU -> beidou+=one.count
                                else -> {}
                            }
                        }
                        rtkSatelliteInfo.baseStationReceiverInfo.forEach { one ->
                            when(one.type) {
                                GNSSType.GPS -> gpsCount+=one.count
                                GNSSType.GLONASS -> glonass+=one.count
                                GNSSType.GALILEO -> galileo+=one.count
                                GNSSType.BEIDOU -> beidou+=one.count
                                else -> {}
                            }
                        }
                    }
                    count = maxOf(gpsCount, glonass,galileo,beidou)
                }
                updateUavInfo {
                    copy(
                        rtkState = rtkState,
                        rtkCount = count
                    )
                }

//                if (!it.isRTKEnabled) {
//                    ConstantUtil.latestFlightState.flightStateDTO.rtkState.checkSetState("disabled")
//                } else if (!it.rtkConnected) {
//                    ConstantUtil.latestFlightState.flightStateDTO.rtkState.checkSetState("disConnected")
//                } else if (!it.rtkHealthy){
//                    ConstantUtil.latestFlightState.flightStateDTO.rtkState.checkSetState("error")
//                } else {
//                    ConstantUtil.latestFlightState.flightStateDTO.rtkState.checkSetState("enable")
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
//                    ConstantUtil.latestFlightState.flightStateDTO.rtkState.count = maxOf(gpsCount, glonass,galileo,beidou)
//                }
            }
        }

        // 飞行器姿态监听
        KeyManager.getInstance().listen(KeyTools.createKey(FlightControllerKey.KeyAircraftAttitude),
            flightStateHolder) { ov, nv ->
            nv?.let {
                val newUavInfo = updateUavInfo {
                    copy (
                        yaw = normalizeLatLon(nv.yaw, 2),
                        roll = normalizeLatLon(nv.roll,2),
                        pitch = normalizeLatLon(nv.pitch,2)
                    )
                }
                sampleAircraftOsdAttitude(System.currentTimeMillis(), newUavInfo)
//                ConstantUtil.latestFlightState.flightStateDTO.uavAttr.yaw = normalizeLatLon(nv.yaw, 2)
//                ConstantUtil.latestFlightState.flightStateDTO.uavAttr.roll = normalizeLatLon(nv.roll,2)
//                ConstantUtil.latestFlightState.flightStateDTO.uavAttr.pitch = normalizeLatLon(nv.pitch,2)

            }
        }
        //飞行器速度监听
        KeyManager.getInstance().listen(KeyTools.createKey(FlightControllerKey.KeyAircraftVelocity),
            flightStateHolder) { ov, nv ->
            nv?.let {
                updateUavInfo {
                    copy(
                        velocityX = normalizeLatLon(nv.x,2),
                        velocityY = normalizeLatLon(nv.y,2),
                        velocityZ = normalizeLatLon(nv.z,2)
                    )
                }

//                ConstantUtil.latestFlightState.flightStateDTO.uavAttr.velocityX = normalizeLatLon(nv.x,2)
//                ConstantUtil.latestFlightState.flightStateDTO.uavAttr.velocityY = normalizeLatLon(nv.y,2)
//                ConstantUtil.latestFlightState.flightStateDTO.uavAttr.velocityZ = normalizeLatLon(nv.z,2)

                val flightInfoTmpMap = mutableMapOf<String, String>()
                flightInfoTmpMap["Spd"] = "%.2f".format(sqrt(nv.x * nv.x + nv.y * nv.y), Locale.US)
                flightInfoTmpMap["VSpd"] = "%.2f".format(abs(nv.z), Locale.US)
                _flightInfoMap.update{ oldMap ->
                    oldMap + flightInfoTmpMap
                }
            }
        }
        // 风速监听
        KeyManager.getInstance().listen(KeyTools.createKey(FlightControllerKey.KeyWindSpeed),
            flightStateHolder) { ov, nv ->
            updateUavInfo {
                copy(
                    windSpeed = nv?.let{ nv/10.0 } ?: 0.0
                )
            }
//            ConstantUtil.latestFlightState.flightStateDTO.windSpeed = 0.0
//            nv?.let {
//                ConstantUtil.latestFlightState.flightStateDTO.windSpeed = nv/10.0
//            }
        }
        // 风向监听
        KeyManager.getInstance().listen(KeyTools.createKey(FlightControllerKey.KeyWindDirection),
            flightStateHolder) { ov, nv ->
            updateUavInfo {
                copy(
                    windDirection = nv?.let{ nv.value() } ?: WindDirection.WINDLESS.value()
                )
            }
//            ConstantUtil.latestFlightState.flightStateDTO.windDirection = WindDirection.WINDLESS.value()
//            nv?.let {
//                ConstantUtil.latestFlightState.flightStateDTO.windDirection = nv.value()
//            }
        }

        // gps状态监听
        KeyManager.getInstance().listen(KeyTools.createKey(FlightControllerKey.KeyGPSSatelliteCount),
            flightStateHolder) { ov, nv ->
            updateUavInfo {
                copy(
                    gpsCount = nv ?: 0
                )
            }
//            ConstantUtil.latestFlightState.flightStateDTO.gpsState.count = 0
//            nv?.let {
//                ConstantUtil.latestFlightState.flightStateDTO.gpsState.count = nv
//            }
        }
        KeyManager.getInstance().listen(KeyTools.createKey(FlightControllerKey.KeyGPSSignalLevel),
            flightStateHolder) { ov, nv ->
            updateUavInfo {
                copy(
                    gpsState = nv != null && nv != GPSSignalLevel.LEVEL_0
                            && nv != GPSSignalLevel.LEVEL_1 && nv != GPSSignalLevel.LEVEL_NONE
                )
            }
//            ConstantUtil.latestFlightState.flightStateDTO.gpsState.state = nv != null && nv != GPSSignalLevel.LEVEL_0
//                    && nv != GPSSignalLevel.LEVEL_1 && nv != GPSSignalLevel.LEVEL_NONE
        }

        // 遥控器电池监听
        KeyManager.getInstance().listen(KeyTools.createKey(RemoteControllerKey.KeyBatteryInfo),
            flightStateHolder) { ov, nv ->
            updateUavInfo {
                copy(
                    rcBatteryPercent = nv?.batteryPercent ?: 0,
                )
            }
//            ConstantUtil.latestFlightState.flightStateDTO.rcBatteryState.batteryPercent = nv?.batteryPercent ?: 0
        }
        KeyManager.getInstance().listen(KeyTools.createKey(RemoteControllerKey.KeySecondBatteryInfo),
            flightStateHolder) { ov, nv ->
            updateUavInfo {
                copy(
                    rcSecondBatteryPercent = nv?.batteryPercent ?: 0,
                )
            }
        //            ConstantUtil.latestFlightState.flightStateDTO.rcBatteryState.secondBatteryPercent = nv?.batteryPercent ?: 0
        }
        // 无人机电池监听
        KeyManager.getInstance().listen(KeyTools.createKey(BatteryKey.KeyChargeRemainingInPercent, 0),
            flightStateHolder) { ov, nv ->
            nv?.let {
                updateUavInfo {
                    copy(
                        batteryLeftConnection = true,
                        batteryLeftPercent = it,
                    )
                }
            }
//            ConstantUtil.latestFlightState.flightStateDTO.uavBatteryState.get(0).batteryPercent = nv ?: 0
        }
        KeyManager.getInstance().listen(KeyTools.createKey(BatteryKey.KeyCellVoltages, 0),
            flightStateHolder) { ov, nv ->
            nv?.let {
                updateUavInfo {
                    copy(
                        batteryLeftConnection = true,
                        batteryLeftVoltage = calculateAverageVoltage(it)
                    )
                }
            }
//            ConstantUtil.latestFlightState.flightStateDTO.uavBatteryState.get(0).voltage = calculateAverageVoltage(nv)
        }
        KeyManager.getInstance().listen(KeyTools.createKey(BatteryKey.KeyChargeRemainingInPercent, 1),
            flightStateHolder) { ov, nv ->
            nv?.let {
                updateUavInfo {
                    copy(
                        batteryRightConnection = true,
                        batteryRightPercent = it
                    )
                }
            }
//            ConstantUtil.latestFlightState.flightStateDTO.uavBatteryState.get(1).batteryPercent = nv ?: 0
        }
        KeyManager.getInstance().listen(KeyTools.createKey(BatteryKey.KeyCellVoltages, 1),
            flightStateHolder) { ov, nv ->
            nv?.let {
                updateUavInfo {
                    copy(
                        batteryRightConnection = true,
                        batteryRightVoltage = calculateAverageVoltage(it)
                    )
                }
            }
//            ConstantUtil.latestFlightState.flightStateDTO.uavBatteryState.get(1).voltage = calculateAverageVoltage(nv)
        }
        // 直播状态监听
        liveStreamListener = object: LiveStreamStatusListener {
            override fun onLiveStreamStatusUpdate(status: LiveStreamStatus?) {
                if (zkLiveStreamingOverride) return
                // 判断是否状态变化
                val currentIsLiveStreaming = status?.isStreaming == true
//                ConstantUtil.latestFlightState.flightStateDTO.cameraState.isLiveStreaming = currentIsLiveStreaming
                // 计算视频质量
                var qualityType = 0
                when(LiveStreamManager.getInstance().liveStreamQuality) {
                    StreamQuality.SD -> qualityType = 1
                    StreamQuality.HD -> qualityType = 2
                    StreamQuality.FULL_HD -> qualityType = 3
                    StreamQuality.UNKNOWN -> 0
                    else -> 0
                }
//                ConstantUtil.latestFlightState.flightStateDTO.cameraState.videoQuality = qualityType
                updateUavInfo {
                    copy(
                        cIsLiveStreaming = currentIsLiveStreaming,
                        cVideoIndex = LiveStreamManager.getInstance().cameraIndex?.name ?: "LEFT_OR_MAIN",
                        cVideoQuality = qualityType,
                        cVideoType = LiveStreamManager.getInstance()
                            .liveStreamSettings
                            ?.liveStreamType
                            ?.name
                            ?: "default"
                    )
                }
//                status?.let {
//                    viewModelScope.launch {
//                        curLiveStreanmStatus.postValue(it)
//                    }
//
//                }
            }

            override fun onError(error: IDJIError?) {
                if (zkLiveStreamingOverride) return
                updateUavInfo {
                    copy(
                        cIsLiveStreaming = false,
                    )
                }
//                ConstantUtil.latestFlightState.flightStateDTO.cameraState.isLiveStreaming = false
//                error?.let{
//                    viewModelScope.launch {
//                        curLiveStreamError.postValue(it)
//                    }
//                }
            }

        }
        LiveStreamManager.getInstance().addLiveStreamStatusListener(liveStreamListener)

        // 虚拟摇杆控制权监听
        VirtualStickManager.getInstance().setVirtualStickStateListener(object: VirtualStickStateListener {
            override fun onVirtualStickStateUpdate(stickState: VirtualStickState) {
                updateUavInfo {
                    copy(
                        controlState = stickState.isVirtualStickEnable
                                && stickState.isVirtualStickAdvancedModeEnabled
                    )
                }
//                ConstantUtil.latestFlightState.flightStateDTO.controlState = stickState.isVirtualStickEnable
//                        && stickState.isVirtualStickAdvancedModeEnabled
            }

            override fun onChangeReasonUpdate(reason: FlightControlAuthorityChangeReason) {
                // 控制权发生变化
                updateUavInfo {
                    copy(
                        controlStateChangeReason = reason.toString()
                    )
                }
//                ConstantUtil.latestFlightState.flightStateDTO.controlStateChangeReason = reason.toString()
            }
        })

        // 监听是否需要强制降落
        KeyManager.getInstance().listen(KeyTools.createKey(FlightControllerKey.KeyIsLandingConfirmationNeeded),
            flightStateHolder) {ov,nv ->
            LogUtil.recordLog("KeyIsLandingConfirmationNeeded: $ov $nv")

            if (nv == true) {
                // 需要强制降落
//                uavProductHandleService.syncDataState(FlightStatusDTO("waitConfirmLanding"), methodStr = uavProductHandleService.METHOD_FLIGHT_STATUS)
            }
        }

        // 监听遥控器双控
        KeyManager.getInstance().listen(KeyTools.createKey(RemoteControllerKey.KeyMultiControlChannel),
            flightStateHolder) { ov,nv ->
            _remoteChannelTag.value = nv?:MultiControlChannel.CHANNEL_A
//            mainVm?.remoteChannelTag?.value = nv;
            AppLog.d("KeyMultiControlChannel", "KeyMultiControlChannel $ov $nv")

        }

        // 监听遥控器与飞机的控制权
        KeyManager.getInstance().listen(KeyTools.createKey(RemoteControllerKey.KeyMultiControlStatus),
            flightStateHolder) { ov, nv ->
            AppLog.d("KeyMultiControlStatus", "KeyMultiControlStatus $ov $nv")
        }
    }

    fun refreshAircraftSn() {
        try {
            _aircraftSn.value = normalizeSn(
                KeyManager.getInstance().getValue(
                    KeyTools.createKey(FlightControllerKey.KeySerialNumber)
                )
            )
            AppLog.i(TAG, "refresh aircraft sn ${_aircraftSn.value.ifBlank { "<empty>" }}")
        } catch (e: Exception) {
            AppLog.e(TAG, "refresh aircraft sn error", e)
        }
    }

    fun refreshAircraftBasicInfo() {
        refreshAircraftSn()
        try {
            KeyManager.getInstance().getValue(KeyTools.createKey(ProductKey.KeyProductType))?.let {
                _productType.value = it
                AppLog.i(TAG, "refresh product type $it")
            }
            _productFirmwareVersion.value = normalizeSn(
                KeyManager.getInstance().getValue(
                    KeyTools.createKey(ProductKey.KeyFirmwareVersion)
                )
            )
            _flightControllerFirmwareVersion.value = normalizeSn(
                KeyManager.getInstance().getValue(
                    KeyTools.createKey(FlightControllerKey.KeyFirmwareVersion)
                )
            )
            AppLog.i(
                TAG,
                "refresh aircraft basic info productFirmware=${_productFirmwareVersion.value.ifBlank { "<empty>" }} " +
                    "fcFirmware=${_flightControllerFirmwareVersion.value.ifBlank { "<empty>" }}"
            )
        } catch (e: Exception) {
            AppLog.e(TAG, "refresh aircraft basic info error", e)
        }
    }

    private fun normalizeSn(value: String?): String {
        return value?.trim('\u0000')?.takeIf { it.isNotBlank() }.orEmpty()
    }


    fun increaseFlightInfoCount(key: String) {
        _flightInfoMap.update { oldMap ->
            val current = oldMap[key]?.toIntOrNull() ?: 0
            oldMap + (key to (current + 1).toString())
        }
    }

    fun setFlightInfo(key:String, value:String) {
        _flightInfoMap.update{oldMap ->
            oldMap + (key to value)
        }
    }

    fun removeFlightInfo(key:String) {
        _flightInfoMap.update{oldMap ->
            oldMap - key
        }
    }

    /**
     * 计算电池剩余平均电压
     */
    private fun calculateAverageVoltage(cellVoltages: List<Int>?): Int {
        return if (cellVoltages != null && cellVoltages.isNotEmpty()) {
            cellVoltages.average().roundToInt()
        } else 0
    }

    suspend fun waypointRecordList(versionKeyList: List<String>) : List<WaypointRecordDO>{
        return waypointRecordService.waypointRecordListWithVersion(versionKeyList);
    }

    /**
     * 迁移flightStateFlowmodel  版本号管理方法
     */
    fun initVersion():String {
        var currentVersion = SharedPreferencesManager.getStringData(ConstantUtil.SHARE_FLIGHT_STATE_CURRENT_KEY)
        var currentOrder = SharedPreferencesManager.getIntData(ConstantUtil.SHARE_FLIGHT_STATE_CURRENT_ORDER,1)
        if (!currentVersion.isNullOrBlank()) {
            updateUavInfo {
                copy(
                    version = currentVersion,
                    orderId = currentOrder
                )
            }
            return currentVersion
        }
        // 从共享数据中心查询版本号数据，如果查询到则+1；没有则初始化为1
        val sharedVersion = SharedPreferencesManager.getIntData(ConstantUtil.SHARED_FLIGHT_STATE_KEY, 1)

        SharedPreferencesManager.setIntData(ConstantUtil.SHARED_FLIGHT_STATE_KEY, sharedVersion+1)
        return initVersion(sharedVersion+1)
    }

    /**
     * 版本号
     */
    fun initVersion(versionIndex:Int):String {
        // 组合版本号  当前时间日期+四位以内versionIndex值
        val calendar = Calendar.getInstance()
        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH) + 1
        val day = calendar.get(Calendar.DAY_OF_MONTH)
        val random = Random.nextInt(1000, 10000)
        val newVersion = "$year$month$day$random${String.format(Locale.US,"%04d",versionIndex)}"
        SharedPreferencesManager.setStringData(ConstantUtil.SHARE_FLIGHT_STATE_CURRENT_KEY, newVersion)
        updateUavInfo {
            copy(
                version = newVersion,
                orderId = 0
            )
        }
        return newVersion
    }

    fun clearVersion() {
        updateUavInfo {
            copy(
                version = "",
            )
        }
        SharedPreferencesManager.removeKey(ConstantUtil.SHARE_FLIGHT_STATE_CURRENT_KEY)
        SharedPreferencesManager.removeKey(ConstantUtil.SHARE_FLIGHT_STATE_CURRENT_ORDER)

    }

    private fun orderIdIncrement() {
        val flightStateDTO = _uavInfo.value

        val newOrderId = flightStateDTO.orderId + 1
        updateUavInfo {
            copy(
                orderId = newOrderId
            )
        }
        SharedPreferencesManager.setIntData(ConstantUtil.SHARE_FLIGHT_STATE_CURRENT_ORDER,newOrderId)
    }

    fun resetData() {
        // 重置相关数据
        resetBatteryConnectionState()
        cleanAircraftOsdAttitudeCache()
        updateUavInfo {
            copy(
                lat = 0.0,
                lon = 0.0,
                alt = 0.0,
                havePositionInfo = false,
                takeOffAlt = 0.0
            )
        }
    }

    private fun sampleAircraftOsdAttitude(recordTime: Long, currentUavInfo: UavInfoDTO) {
        if (!_isFlying.value) {
            return
        }
        val lastSampleTime = lastAircraftOsdAttitudeSampleTime.get()
        if (recordTime - lastSampleTime < AIRCRAFT_OSD_ATTITUDE_SAMPLE_INTERVAL_MS) {
            return
        }
        if (!lastAircraftOsdAttitudeSampleTime.compareAndSet(lastSampleTime, recordTime)) {
            return
        }

        aircraftOsdAttitudeCache.addLast(buildFlightTmpState(recordTime, currentUavInfo))
        while (aircraftOsdAttitudeCache.size > AIRCRAFT_OSD_ATTITUDE_CACHE_LIMIT) {
            aircraftOsdAttitudeCache.pollFirst()
        }
    }

    private fun buildFlightTmpState(recordTime: Long, currentUavInfo: UavInfoDTO): FlightTmpStateDTO {
        return FlightTmpStateDTO(
            recordTime,
            currentUavInfo.lon,
            currentUavInfo.lat,
            currentUavInfo.alt,
            yaw = currentUavInfo.yaw,
            roll = currentUavInfo.roll,
            pitch = currentUavInfo.pitch,
            velocityX = currentUavInfo.velocityX,
            velocityY = currentUavInfo.velocityY,
            velocityZ = currentUavInfo.velocityZ,
            gimbalRoll = currentUavInfo.gimbalRoll,
            gimbalYaw = currentUavInfo.gimbalYaw,
            gimbalHeadingYaw = currentUavInfo.gimbalHeadingYaw,
            gimbalPitch = currentUavInfo.gimbalPitch
        )
    }

    private fun resetBatteryConnectionState() {
        updateUavInfo {
            copy(
                batteryLeftConnection = false,
                batteryLeftPercent = 0,
                batteryLeftVoltage = 0,
                batteryRightConnection = false,
                batteryRightPercent = 0,
                batteryRightVoltage = 0,
            )
        }
    }

    fun aircraftTypeDisplayName(): String {
        val rcType = msdkRepository.rcType.value
        return when (_productType.value) {
            ProductType.M300_RTK -> "DJI Matrice 300 RTK"
            ProductType.M350_RTK -> "DJI Matrice 350 RTK"
            ProductType.M30_SERIES -> "DJI Matrice 30 Series"
            ProductType.DJI_MATRICE_400 -> "DJI Matrice 400"
            ProductType.DJI_MATRICE_4D_SERIES -> "DJI Matrice 4D Series"
            ProductType.DJI_MATRICE_4_SERIES -> "DJI Matrice 4 Series"
            ProductType.DJI_MAVIC_3_ENTERPRISE_SERIES -> "DJI Mavic 3 Enterprise Series"
            ProductType.NOT_SUPPORTED_10 -> when (rcType) {
                RemoteControllerType.DJI_RC_PRO -> "M3D"
                RemoteControllerType.DJI_RC_PLUS_2 -> "M4D"
                else -> "NOT_SUPPORTED_10"
            }
            ProductType.UNKNOWN, ProductType.UNRECOGNIZED -> when (rcType) {
                RemoteControllerType.M300_RTK_RC -> "M300_RTK"
                RemoteControllerType.DJI_RC_PRO -> "M3D"
                RemoteControllerType.DJI_RC_PLUS_2 -> "M4D"
                else -> ""
            }
            else -> _productType.value.name.replace("_", " ")
        }
    }
}
