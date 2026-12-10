package com.kingfisheruav.uavbase.models

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.view.View
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.formatter.ValueFormatter
import com.kingfisheruav.uavbase.MainActivity
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.components.drawHistoryToMap
import com.kingfisheruav.uavbase.components.gimbal.PositionManager
import com.kingfisheruav.uavbase.db.entity.LocalMetharenDO
import com.kingfisheruav.uavbase.db.entity.LocalMetharenHistoryDO
import com.kingfisheruav.uavbase.db.entity.MethaneHistoryAttitudeDO
import com.kingfisheruav.uavbase.db.entity.UserLoginDO
import com.kingfisheruav.uavbase.db.entity.WaypointRecordDO
import com.kingfisheruav.uavbase.models.dto.Ch4PayloadJsonDTO
import com.kingfisheruav.uavbase.models.dto.ConfigSyncToServerDTO
import com.kingfisheruav.uavbase.models.dto.GeoLngLatDTO
import com.kingfisheruav.uavbase.models.dto.HistoryRecordDTO
import com.kingfisheruav.uavbase.models.dto.HistoryRecordInfoDTO
import com.kingfisheruav.uavbase.models.dto.HistoryWithAttitudeDTO
import com.kingfisheruav.uavbase.models.dto.MethaneAdjustRuleDTO
import com.kingfisheruav.uavbase.models.dto.MethaneAlarmExportDTO
import com.kingfisheruav.uavbase.models.dto.MyPayloadWidget
import com.kingfisheruav.uavbase.models.dto.PayloadChannelMsgDTO
import com.kingfisheruav.uavbase.models.dto.PayloadDTO
import com.kingfisheruav.uavbase.models.dto.ProductTopoDeviceDTO
import com.kingfisheruav.uavbase.models.dto.ProductTopoUpdateDTO
import com.kingfisheruav.uavbase.models.dto.mqtt.SupplementedFrameMsgDTO
import com.kingfisheruav.uavbase.modules.GsonSingleton
import com.kingfisheruav.uavbase.page.ch4HistoryDataListItem
import com.kingfisheruav.uavbase.page.transWidgetItemName
import com.kingfisheruav.uavbase.repository.FlightRepository
import com.kingfisheruav.uavbase.repository.MediaRepository
import com.kingfisheruav.uavbase.repository.PayloadRepository
import com.kingfisheruav.uavbase.repository.PayloadWidgetRepository
import com.kingfisheruav.uavbase.services.HistoryService
import com.kingfisheruav.uavbase.services.MessageRetryService
import com.kingfisheruav.uavbase.services.MqttManager
import com.kingfisheruav.uavbase.services.MsdkRepository
import com.kingfisheruav.uavbase.services.PayloadService
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.ConfigConstant
import com.kingfisheruav.uavbase.utils.ConstantUtil
import com.kingfisheruav.uavbase.utils.GeoUtils
import com.kingfisheruav.uavbase.utils.LogUtil
import com.kingfisheruav.uavbase.utils.MapUtils
import com.tencent.bugly.crashreport.CrashReport
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dji.sdk.keyvalue.key.GimbalKey
import dji.sdk.keyvalue.key.KeyTools
import dji.sdk.keyvalue.key.PayloadKey
import dji.sdk.keyvalue.key.ProductKey
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.sdk.keyvalue.value.common.EmptyMsg
import dji.sdk.keyvalue.value.flightcontroller.WindDirection
import dji.sdk.keyvalue.value.gimbal.GimbalAngleRotation
import dji.sdk.keyvalue.value.gimbal.GimbalAngleRotationMode
import dji.sdk.keyvalue.value.gimbal.GimbalResetType
import dji.sdk.keyvalue.value.gimbal.GimbalSpeedRotation
import dji.sdk.keyvalue.value.payload.WidgetType
import dji.sdk.keyvalue.value.product.ProductType
import dji.sdk.keyvalue.value.remotecontroller.RemoteControllerType
import dji.v5.common.callback.CommonCallbacks
import dji.v5.common.callback.CommonCallbacks.CompletionCallback
import dji.v5.common.error.IDJIError
import dji.v5.manager.KeyManager
import dji.v5.manager.aircraft.payload.PayloadCenter
import dji.v5.manager.aircraft.payload.PayloadIndexType
import dji.v5.manager.aircraft.payload.data.PayloadWidgetInfo
import dji.v5.manager.aircraft.payload.widget.PayloadWidget
import dji.v5.manager.datacenter.media.MediaFile
import dji.v5.manager.datacenter.media.MediaFileDownloadListener
import dji.v5.manager.datacenter.media.MediaFileFilter
import dji.v5.manager.datacenter.media.MediaFileListDataSource
import dji.v5.manager.datacenter.media.MediaManager
import dji.v5.manager.datacenter.media.PullMediaFileListParam
import dji.v5.ux.mapkit.core.callback.MapScreenShotListener
import dji.v5.ux.mapkit.core.models.DJILatLng
import dji.v5.ux.remotecontroller.TAG
import dji.v5.ux.util.SharedPreferencesManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import okio.IOException
import org.apache.poi.ss.usermodel.Row
import org.apache.poi.ss.usermodel.Workbook
import org.apache.poi.util.Units
import org.apache.poi.xssf.usermodel.XSSFClientAnchor
import org.apache.poi.xssf.usermodel.XSSFDrawing
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.apache.poi.xwpf.usermodel.LineSpacingRule
import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.apache.poi.xwpf.usermodel.XWPFParagraph
import org.apache.poi.xwpf.usermodel.XWPFTable
import org.apache.poi.xwpf.usermodel.XWPFTableCell
import org.apache.poi.xwpf.usermodel.XWPFTableRow
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPPr
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTRPr
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTRow
import java.io.BufferedWriter
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

private const val WORD_ALARMS_PER_PAGE = 5

@OptIn(FlowPreview::class)
@HiltViewModel
class PayloadInfoVm @Inject constructor(
    @param:ApplicationContext private val appContext: Context,
    private val mqttManager: MqttManager,
    private val historyService: HistoryService,
    private val messageRetryService: MessageRetryService,
    private val payloadService: PayloadService,
    private val payloadWidgetRepository: PayloadWidgetRepository,
    private val flightRepository: FlightRepository,
    private val payloadRepository: PayloadRepository,
    private val msdkRepository: MsdkRepository,
    private val mediaRepository: MediaRepository,
) : ViewModel() {

    @Volatile
    private var flyPageLoadCompleted = false

    private val soundVibrationEnabled = MutableStateFlow(true)
    val alarmPhotoThreshold = payloadRepository.alarmSnapshotInitialization.photos.threshold
    internal val sentAlarmPhotoFilter = payloadRepository.alarmSnapshotInitialization.photos.sentFilter
    fun refreshAlarmPhotoThreshold() { payloadRepository.refreshAlarmPhotoThreshold() }
    val methaneSoundVibrationEnabled: StateFlow<Boolean> = soundVibrationEnabled

    fun setMethaneSoundVibrationEnabled(enabled: Boolean) {
        soundVibrationEnabled.value = enabled
    }

    private fun currentHistoryDataId(): String? {
        return mqttManager.currentGatewaySn()
    }

    fun setFlyPageLoadCompleted(completed: Boolean) {
        flyPageLoadCompleted = completed
    }

    suspend fun handleCh4Payload() {
        payloadRepository.ch4Payload.debounce(500).collect{
            mqttManager.syncSensitivityMsg(ConfigSyncToServerDTO(ConstantUtil.sensitivity()))
//            val sensitivityState =
//                SharedPreferencesManager.getIntData(MsdkRepository.SENSITIVITY_CACHE_KEY, 1)
            sensitivityStateFollow(ConstantUtil.sensitivity())
        }
    }

    suspend fun handleMqttState() {
        mqttManager.mqttConnectState.collect { state ->
            if (state) {
                payloadRepository.ch4Payload()?.let{
                    // 发送灵敏度消息
                    viewModelScope.launch(Dispatchers.IO) {
                        mqttManager.syncSensitivityMsg(ConfigSyncToServerDTO(ConstantUtil.sensitivity()))
                    }
                }
            }
//            if (app.baseInfoVM.ch4Payload.value != null && state) {
//                // 发送灵敏度消息
//                viewModelScope.launch(Dispatchers.IO) {
//                    mqttManager.syncSensitivityMsg(ConfigSyncToServerDTO(MsdkRepository.sensitivity()))
//                }
//            }

        }
    }

    /**
     * 处理灵敏度变更
     */
    suspend fun handleSensitivityState() {
        payloadWidgetRepository.sensitivityState.collect { state ->
            AppLog.i(TAG, "stateSensitivity $state")

            // 如果没有灵敏度配置，默认为低灵敏度(为Null 不向下执行)
            if (state == null) {
                return@collect
            }
            // 定义灵敏度缓存
            SharedPreferencesManager.setIntData(MsdkRepository.SENSITIVITY_CACHE_KEY, state)
            payloadRepository.refreshAlarmPhotoThreshold()

            // 判断是否有甲烷设备，如果有向后执行
            if (payloadRepository.ch4Payload() == null) {
                return@collect
            }
//            if (app.baseInfoVM.ch4Payload.value == null) {
//                return@collect
//            }

            sensitivityStateFollow(state)


        }
    }

    suspend fun sensitivityStateFollow(state: Int) {
        AppLog.i(TAG, "sensitivityStateFollow $state")
//        // 判断更新当前版本记录的灵敏度  和规则配置
//        val currentPayloadRecord = payloadRecord.value
//        if (currentPayloadRecord != null && currentPayloadRecord.getVersion() != null) {
//            payloadService.updateHistorySensitivity(
//                currentPayloadRecord.getVersion()!!, state,
//                GsonSingleton.gson.toJson(ConstantUtil.sensitivityDetails(state))
//            )
//        }
//        payloadService.versionSensitivityDetailMapClean()
        // 同步甲烷过滤规则
        payloadRepository.ch4Payload()?.let{
            payloadRepository.syncCh4FilterToPayload(it)

        }
//        app.baseInfoVM.syncCh4FilterToPayload(app.baseInfoVM.ch4Payload.value)
        // 发送sensitivity灵敏度到mqtt，同步到服务器
//        mqttManager.syncSensitivityMsg(ConfigSyncToServerDTO(state))
    }

    val payloadManager = PayloadCenter.getInstance().payloadManager

    var payloadRecordTmp: String = ""

    //负载配置项
    // 扫描设置-单圈时间
    var payloadLapTime: String? = null

    // 扫描设置-转动角度
    var payloadRotationAngle: String? = null

    // 负载配置项定义
    var psdkWidgetConfigList: List<Map<String, Any>> = mutableListOf()

    // 甲烷测距前面的数值
    var methaneDcList = mutableListOf<Double>()

    fun addMethaneDcList(newDcValue: Double) {
        if (methaneDcList.size > 10) {
            methaneDcList.removeAt(0)
        }
        methaneDcList.add(newDcValue)
    }

    // 队列保存消息处理
    val handleQueue = LinkedBlockingQueue<Map<String, Any>>(10000)

    /**
     * 定义提醒用户飞行任务完成
     */
    private val _remindTaskVersion = MutableLiveData<String?>(null)
    val remindTaskVersion: LiveData<String?>
        get() = _remindTaskVersion

    fun setRemindTaskVersion(version: String?) {
        viewModelScope.launch {
            _remindTaskVersion.postValue(version)
        }
    }

    /**
     * 甲烷数据是否使用实际位置发送
     */
//    private val _methaneUseRealPosition = MutableLiveData(false)
//    val methaneUseRealPosition: LiveData<Boolean>
//        get() = _methaneUseRealPosition

    val methaneUseRealPosition: StateFlow<Boolean> =
        payloadRepository.methaneUseRealPosition

    fun setMethaneUseRealPosition(data: Boolean) {
        payloadRepository.setMethaneUseRealPosition(data)
    }


    /**
     * 甲烷数据过滤规则参数：原始字符串
     */
    private val _methaneAdjustRule = MutableLiveData<MethaneAdjustRuleDTO?>(null)
    val methaneAdjustRule: LiveData<MethaneAdjustRuleDTO?>
        get() = _methaneAdjustRule

//    fun setMethaneAdjustRule(data: String?) {
//        // 不接收服务端的下发命令
//        return
//        // 解析对象
//        if (data == null) {
//            return
//        }
//        try {
//            _methaneAdjustRule.value =
//                GsonSingleton.gson.fromJson(data, MethaneAdjustRuleDTO::class.java)
//        } catch (e: Exception) {
//            CrashReport.postCatchedException(e)
//        }
//
//    }
//
//    fun setMethaneAdjustRule(data: MethaneAdjustRuleDTO?) {
//        viewModelScope.launch {
//            _methaneAdjustRule.value = data
//        }
//    }

    /**
     * 是否开始模拟甲烷数据
     */
    private val _simulateMethaneData = MutableLiveData(false)
    val simulateMethaneData: LiveData<Boolean>
        get() = _simulateMethaneData

    fun setSimulateMethaneData(data: Boolean) {
        _simulateMethaneData.value = data
    }

    /**
     * 告警数据拍照距离，单位米
     */
    private val _methaneScanRange = MutableLiveData(30)
    val methaneScanRange: LiveData<Int?>
        get() = _methaneScanRange

    fun setMethaneScanRange(data: Int?) {
        data?.let {
            MapUtils.setDataBlockWidth(data)
        }
        viewModelScope.launch {
            _methaneScanRange.value = data
        }

    }

    /**
     * 触发式生成异常数据:  设置为true时，生成模拟数据的循环生成一次异常数据就恢复为false
     */
    private val _simulateAlarmData = MutableLiveData(false)
    val simulateAlarmData: LiveData<Boolean>
        get() = _simulateAlarmData

    fun setSimulateAlarmData(data: Boolean) {
        _simulateAlarmData.value = data
    }


    /**
     * 默认激活的psdk设置的负载位置
     */
    private val _psdkCurrentType = MutableLiveData<PayloadIndexType?>(null)
    val psdkCurrentType: LiveData<PayloadIndexType?>
        get() = _psdkCurrentType

    fun setPsdkCurrentType(data: PayloadIndexType?) {
        _psdkCurrentType.value = data

        payloadWidgetInfoMap.get(data)?.let { payloadWidgetInfo ->
            setPayloadWidgetInfo(payloadWidgetInfo)
            setPayloadConfigWidgetList(
                payloadWidgetInfo?.configInterfaceWidgetList ?: mutableListOf()
            )
            setPayloadMainWidgetList(payloadWidgetInfo?.mainInterfaceWidgetList)
        }

    }


    /**
     * 默认激活的psdk 负载对象
     */
    private val _currentPayload = MutableLiveData<PayloadDTO?>(null)
    val currentPayload: LiveData<PayloadDTO?>
        get() = _currentPayload

    fun setCurrentPayload(data: PayloadDTO?) {
        _currentPayload.value = data
    }

//    /**
//     * 负载基础信息
//     */
//    private val _payloadList = MutableLiveData<List<PayloadDTO>>(mutableListOf())
//    val payloadList: LiveData<List<PayloadDTO>>
//        get() = _payloadList
//    fun setPayloadList(data:List<PayloadDTO>) {
//        _payloadList.value = data
//    }

    /**
     * 当前负载的PayloadWidgetInfo
     */
    private val _payloadWidgetInfo = MutableLiveData<PayloadWidgetInfo?>(null)
    val payloadWidgetInfo: LiveData<PayloadWidgetInfo?>
        get() = _payloadWidgetInfo

    fun setPayloadWidgetInfo(data: PayloadWidgetInfo?) {
        viewModelScope.launch {
            _payloadWidgetInfo.value = data
        }
    }

    // 当前负载的config widget list
    private val _payloadConfigWidgetList = MutableLiveData<List<PayloadWidget>>(mutableListOf())
    val payloadConfigWidgetList: LiveData<List<PayloadWidget>>
        get() = _payloadConfigWidgetList

    fun setPayloadConfigWidgetList(data: List<PayloadWidget>) {
        viewModelScope.launch {
            _payloadConfigWidgetList.value = data
            checkAndSetConfig(data)
        }
    }

    /**
     * 是否正在导出数据
     */
    private val _historyExportStatus = MutableLiveData(false)
    val historyExportStatus: LiveData<Boolean>
        get() = _historyExportStatus

    fun setHistoryExportStatus(data: Boolean) {
        viewModelScope.launch {
            _historyExportStatus.value = data
        }
    }

    /**
     * 导出数据进度
     */
    private val _historyExportProgress = MutableLiveData(0)
    val historyExportProgress: LiveData<Int>
        get() = _historyExportProgress

    fun setHistoryExportProgress(data: Int) {
        viewModelScope.launch(Dispatchers.Main) {
            _historyExportProgress.value = data
        }
    }

    /**
     * 判断负载索引，定义对应的配置数据值
     */
    fun checkAndSetConfig(data: List<PayloadWidget>) {
//        AppLog.i("payload", "checkAndSetConfig ${data}")
        var rotationConfigList: MutableList<Map<String, Any>> = mutableListOf()
        data.forEach {
            if (it.widgetIndex == 3) {
                // 单圈时间
                it.subItemsList.getOrNull(it.widgetValue)?.let { subItem ->
                    payloadLapTime = transWidgetItemName(
                        subItem.subItemsName
                    )
                }
            }
            if (it.widgetIndex == 4) {
                // 转动角度
                it.subItemsList.getOrNull(it.widgetValue)?.let { subItem ->
                    payloadRotationAngle = transWidgetItemName(
                        subItem.subItemsName
                    )
                }
            }
            if (it.widgetName.contains("转动") || it.widgetName.contains("Rotation") || it.widgetName.contains(
                    "旋转"
                )
            ) {
                val widgetValue: String = when (it.widgetType) {
                    WidgetType.LIST -> {
                        it.subItemsList.getOrNull(it.widgetValue)?.let { subItem ->
                            subItem.subItemsName
                        } ?: ""
                    }

                    else -> {
                        it.widgetValue.toString()
                    }
                }
                rotationConfigList.add(
                    mapOf(
                        simplifyPayloadIndexName(it.widgetName) to transWidgetItemName(
                            widgetValue
                        )
                    )
                );
            }
        }
        psdkWidgetConfigList = rotationConfigList.toList()
    }

    private fun simplifyPayloadIndexName(widgetName: String): String {
        var sourceName = transWidgetItemName(widgetName)
        return sourceName.replace("Rotation ", "").replace("转动", "").replace("旋转", "");
    }

    // 实时写入的不同负载位置的负载组件对象数据map
    var payloadWidgetInfoMap = mutableMapOf<PayloadIndexType, PayloadWidgetInfo?>()

    private val _payloadRotationSweeping = MutableLiveData(false)
    val payloadRotationSweeping: LiveData<Boolean>
        get() = _payloadRotationSweeping

    fun setPayloadWidgetInfoMap(
        payloadIndexType: PayloadIndexType,
        payloadWidgetInfo: PayloadWidgetInfo?
    ) {
        payloadWidgetInfoMap.put(payloadIndexType, payloadWidgetInfo)
        updatePayloadRotationSweepingState()

        if (_psdkCurrentType.value == payloadIndexType) {
            setPayloadWidgetInfo(payloadWidgetInfo)
            setPayloadConfigWidgetList(
                payloadWidgetInfo?.configInterfaceWidgetList ?: mutableListOf()
            )
            setPayloadMainWidgetList(payloadWidgetInfo?.mainInterfaceWidgetList)
        }
        if (_floatingWindowPayloadIndex.value == payloadIndexType) {
            setFloatingWindowWidgetMsg(payloadWidgetInfo?.floatingWindowWidget?.hintMessage)
        }
    }

    private fun updatePayloadRotationSweepingState() {
        val isSweeping = payloadWidgetInfoMap.values.any { payloadWidgetInfo ->
            payloadWidgetInfo?.mainInterfaceWidgetList?.any { widget ->
                (widget.widgetIndex == 1 || widget.widgetName == "Rotation Control") &&
                        widget.widgetValue == 1
            } == true
        }
        _payloadRotationSweeping.value = isSweeping
    }

    /**
     * 是否显示floatingWindow
     */
    private val _showFloatingWindow = MutableLiveData(true)
    private val _showMethaneWindowSettings = MutableStateFlow(
        SharedPreferencesManager.getBooleanData(ConstantUtil.SHOW_METHANE_WINDOW_SETTINGS, false)
    )
    val showMethaneWindowSettings: StateFlow<Boolean> = _showMethaneWindowSettings

    private val _showFlowRate = MutableStateFlow(
        SharedPreferencesManager.getBooleanData(ConstantUtil.SHOW_FLOW_RATE, false)
    )
    val showFlowRate: StateFlow<Boolean> = _showFlowRate
    internal fun windowFlowRate(generation: Long) = payloadRepository.windowRateSample
        .map { (source, record) -> record.takeIf { source == generation } }.liveFlowRates()

    private fun initialWindowOption(key: String): Boolean {
        if (!SharedPreferencesManager.contains(key)) {
            SharedPreferencesManager.setBooleanData(key, _showMethaneWindowSettings.value)
        }
        return SharedPreferencesManager.getBooleanData(key, false)
    }
    private val _showWindowScan = MutableStateFlow(initialWindowOption(ConstantUtil.SHOW_METHANE_WINDOW_SCAN))
    val showWindowScan: StateFlow<Boolean> = _showWindowScan
    private val _showWindowSensitivity = MutableStateFlow(initialWindowOption(ConstantUtil.SHOW_METHANE_WINDOW_SENSITIVITY))
    val showWindowSensitivity: StateFlow<Boolean> = _showWindowSensitivity

    fun setShowWindowScan(enabled: Boolean) {
        SharedPreferencesManager.setBooleanData(ConstantUtil.SHOW_METHANE_WINDOW_SCAN, enabled)
        _showWindowScan.value = enabled
    }

    fun setShowWindowSensitivity(enabled: Boolean) {
        SharedPreferencesManager.setBooleanData(ConstantUtil.SHOW_METHANE_WINDOW_SENSITIVITY, enabled)
        _showWindowSensitivity.value = enabled
    }

    internal val windowParameters = payloadWidgetRepository.windowParameters
    internal val windowConnection = payloadRepository.alarmSnapshotInitialization.connection
    internal val windowWidgets = payloadWidgetRepository.payloadWidgetDataMap

    fun setShowFlowRate(enabled: Boolean) {
        SharedPreferencesManager.setBooleanData(ConstantUtil.SHOW_FLOW_RATE, enabled)
        _showFlowRate.value = enabled
    }

    fun setShowMethaneWindowSettings(enabled: Boolean) {
        SharedPreferencesManager.setBooleanData(ConstantUtil.SHOW_METHANE_WINDOW_SETTINGS, enabled)
        _showMethaneWindowSettings.value = enabled
    }

    val showFloatingWindow: LiveData<Boolean>
        get() = _showFloatingWindow

    fun setShowFloatingWindow(data: Boolean) {
        _showFloatingWindow.value = data
    }

    /**
     * floatingWindowWidget
     */
    private val _floatingWindowPayloadIndex = MutableLiveData<PayloadIndexType?>(null)
    val floatingWindowPayloadIndex: LiveData<PayloadIndexType?>
        get() = _floatingWindowPayloadIndex

    fun setFloatingWindowPayloadIndex(data: PayloadIndexType?) {
        _floatingWindowPayloadIndex.value = data

        payloadWidgetInfoMap.get(data)?.let { payloadWidgetInfo ->
            setFloatingWindowWidgetMsg(payloadWidgetInfo?.floatingWindowWidget?.hintMessage)
        }

    }

    /**
     * floatingWindowWidget
     */
    private val _floatingWindowWidgetMsg = MutableLiveData<PayloadWindowText?>(null)
    internal val floatingWindowWidgetMsg: LiveData<PayloadWindowText?>
        get() = _floatingWindowWidgetMsg
    val ch4PayloadCleanRecord = payloadRepository.ch4PayloadCleanRecord
    internal val methaneLiveFrame = payloadRepository.liveFrame
    internal val methaneHealth = payloadRepository.methaneHealth

    fun setFloatingWindowWidgetMsg(data: String?) {
        viewModelScope.launch {
            _floatingWindowWidgetMsg.value = data?.let(PayloadWindowText::fromPayloadHint)
        }
    }

    private val _floatingWindowWidgetTitle = MutableLiveData<String?>(null)
    val floatingWindowWidgetTitle: LiveData<String?>
        get() = _floatingWindowWidgetTitle

    fun setFloatingWindowWidgetTitle(data: String?) {
        viewModelScope.launch {
            _floatingWindowWidgetTitle.value = data
        }
    }

    /**
     * 当前弹窗的类型（gimbal: 云台控制， custom自定义， null 没有弹窗）
     */
    private val _popupType = MutableLiveData<String?>(null)
    val popupType: LiveData<String?>
        get() = _popupType

    fun setPopupType(data: String?) {
        _popupType.value = data
    }

    /**
     * payloadWidget的值缓存
     * key 一般为widgetIndex, value一般为widgetValue
     */
    val widgetValueMap = mutableStateMapOf<String, String>()


    /**
     * 当前弹窗的widget对象
     */
    private val _popupWindowPayloadWidget = MutableLiveData<PayloadWidget?>(null)
    val popupWindowPayloadWidget: LiveData<PayloadWidget?>
        get() = _popupWindowPayloadWidget

    fun setPopupWindowPayloadWidget(data: PayloadWidget?) {
        _popupWindowPayloadWidget.postValue(data)
    }

    /**
     * 云台模式
     */

    /**
     * 云台俯仰缓启停
     */

    /**
     * 云台俯仰轴最大速度
     */

    /**
     * 云台偏航缓启停
     */

    /**
     * 云台偏航轴最大速度
     */


    /**
     * 当前负载的自定义widget对象列表
     */
    private val _payloadMainWidgetList = MutableLiveData<List<PayloadWidget>?>(null)
    val payloadMainWidgetList: LiveData<List<PayloadWidget>?>
        get() = _payloadMainWidgetList

    private var debounceJob: Job? = null

    fun setPayloadMainWidgetList(data: List<PayloadWidget>?) {

        debounceJob?.cancel()

        debounceJob = viewModelScope.launch {
            delay(300)
            _payloadMainWidgetList.value = data

            data?.forEach {
                if (it.widgetIndex == _popupWindowPayloadWidget.value?.widgetIndex) {
                    setPopupWindowPayloadWidget(it)
                }
                // 判断是否是RANGE组件 widgetIndex = 0, 如果是初次读取时设置成80
                resetPsdkSpeed(it)
            }
        }

    }

    // 组件是否初始化过
    val psdkGimbalSpeedInitState = MutableLiveData(false)

    fun resetGimbalSpeedInitState() {
        viewModelScope.launch {
            psdkGimbalSpeedInitState.postValue(false)
        }
    }

    /**
     * 重置组件值
     */
    fun resetPsdkSpeed(payloadWidget: PayloadWidget) {
        if (payloadWidget.widgetType == WidgetType.RANGE && payloadWidget.widgetIndex == 0) {
            // 执行速度初始化80， 固件原来是30
            if (psdkGimbalSpeedInitState.value != true) {
                // 标识设备上线后还未设置数据值
                setPayloadWidgetValue(payloadWidget, 95)
                viewModelScope.launch {
                    psdkGimbalSpeedInitState.postValue(true)
                }
            }
        }
    }

    /**
     * 一条完整的负载回传记录(只记录原有的json数据字符串（后续使用全部转为ch4Record使用PayloadDataCh4DTO对象）)
     */
    private val _payloadRecord = MutableLiveData<Ch4PayloadJsonDTO?>(null)
    val payloadRecord: LiveData<Ch4PayloadJsonDTO?>
        get() = _payloadRecord

    fun setPayloadRecord(record:String) {
        payloadRepository.setPayloadRecord(record)
    }

    // 甲烷图标数据
    private val _lineChartDataCh4 = MutableLiveData<List<Entry>>()
    val lineChartDataCh4: LiveData<List<Entry>>
        get() = _lineChartDataCh4

    // 光强图表数据
    private val _lineChartDataCd = MutableLiveData<List<Entry>>()
    val lineChartDataCd: LiveData<List<Entry>>
        get() = _lineChartDataCd

    private fun appendChartEntries(target: MutableLiveData<List<Entry>>, samples: List<Entry>) {
        val entries = (target.value.orEmpty() + samples).takeLast(100)
        entries.forEachIndexed { index, entry -> entry.x = index.toFloat() }
        target.value = entries
    }

    /**
     * 是否在请求后端api true/false
     */
    private val _apiRequesting = MutableLiveData(false)
    val apiRequesting: LiveData<Boolean>
        get() = _apiRequesting

    fun setApiRequesting(isRequesting: Boolean) {
        _apiRequesting.value = isRequesting
    }

    /**
     * 请求后端api的进度 0-1f
     */
    private val _apiRequestProcess = MutableLiveData(0f)
    val apiRequestProcess: LiveData<Float>
        get() = _apiRequestProcess

    fun setApiRequestProcess(process: Float) {
        _apiRequestProcess.value = process
    }

    fun sensitivityName():String {
        val isChiness = ConfigConstant.isChineseLanguage()
        val sensitivity = payloadWidgetRepository.sensitivityState.value;
        return when(sensitivity) {
            0 -> {
                // 高灵敏度
                if (isChiness) "高" else "High"
            }
            1 -> {
                // 常规
                if (isChiness) "常规" else "Normal"
            }
            else -> {
                // 未知
                if (isChiness) "未知" else "Unknow"
            }
        }
    }

    // 甲烷数据曲线拼装
    fun handleCh4DataLineShow(payloadCh4Record: Ch4PayloadJsonDTO) {
        // 清洗后的数据
        val ch4List = payloadCh4Record.cleanCh4
        val cdList = payloadCh4Record.cleanCd

        val recordTimestamp = payloadCh4Record.recordTimestamp!!
        var dataSize = maxOf(ch4List.size, cdList.size)
        if (dataSize <= 1) {
            dataSize = 10
        }
        val timeInterval = 1000 / dataSize
        val ch4Data = mutableListOf<Entry>()
        val cdData = mutableListOf<Entry>()

        ch4List.forEachIndexed { index, element ->
            ch4Data.add(
                Entry(
                    1f,
                    element.toFloat(), (recordTimestamp - 1000 + (index + 1) * timeInterval)
                )
            )
        }
        cdList.forEachIndexed { index, element ->
            cdData.add(
                Entry(
                    1f,
                    element.toFloat(), (recordTimestamp - 1000 + (index + 1) * timeInterval)
                )
            )
        }
        // 如果只有一个数据点则填充数据到10个点
        if (ch4Data.size == 1 && cdData.size == 1) {
            for (i in 1..9) {
                ch4Data.add(
                    Entry(
                        1f,
                        ch4Data[0].y,
                        (recordTimestamp - 1000 + (i + 1) * timeInterval)
                    )
                )
                cdData.add(
                    Entry(
                        1f,
                        cdData[0].y,
                        (recordTimestamp - 1000 + (i + 1) * timeInterval)
                    )
                )
            }
        }
        appendChartEntries(_lineChartDataCh4, ch4Data)
        appendChartEntries(_lineChartDataCd, cdData)

        // 甲烷消息窗数据拼装
        val message = methaneWindowText(payloadCh4Record, ch4Data.maxOfOrNull { it.y }, cdData.maxOfOrNull { it.y })
        _floatingWindowWidgetMsg.value = message
    }

    internal fun methaneWindowText(
        record: Ch4PayloadJsonDTO?,
        methane: Number? = record?.cleanCh4?.maxOrNull(),
        light: Number? = record?.cleanCd?.maxOrNull()
    ) = PayloadWindowText.fromReadings(methaneReadingText(record, methane, light), formatCh4WindowSettings(record))

    internal fun methaneReadingText(record: Ch4PayloadJsonDTO?, methane: Number?, light: Number?): String {
        val concentration = methane?.let { "$it ppm.m" } ?: "—"
        val distance = record?.dc?.let { "${it / 10.0}m" } ?: "—"
        val temperature = record?.temp?.let { "${it}℃" } ?: "—"
        return buildString {
            appendLine("${appContext.getString(R.string.psdkNameCh4)}=$concentration, ${appContext.getString(R.string.psdkLightIntensity)}=${light ?: "—"}")
            append("${appContext.getString(R.string.psdkDistance)}=$distance, ${appContext.getString(R.string.psdkTemp)}=$temperature")
            record?.err?.takeIf { it != 0 }?.let { append("\nerr=$it") }
        }
    }

    private fun formatCh4WindowSettings(record: Ch4PayloadJsonDTO?): String = buildString {
        append(appContext.getString(R.string.psdkScanSetting)).append(": ")
        for (setting in psdkWidgetConfigList) {
            for ((name, value) in setting) append("$name=$value,")
        }
        val swing = when (record?.sw) {
            1 -> "Y"
            null -> "—"
            else -> "N"
        }
        appendLine("${appContext.getString(R.string.psdkSwing)}=$swing")
        append("${appContext.getString(R.string.psdkSenSitivity)}=${sensitivityName()}")
    }

    val triggerDrawMap = mutableStateOf<Ch4PayloadJsonDTO?>(null)
    fun updateTriggerDrawMap(ch4PayloadJsonDTO: Ch4PayloadJsonDTO?) {
        viewModelScope.launch {
            triggerDrawMap.value = ch4PayloadJsonDTO
        }
    }


    //告警数据验证
    fun alarmCheck(payloadCh4Record: Ch4PayloadJsonDTO) {
        if (!flyPageLoadCompleted) {
            return
        }
        val isAlarm = payloadRepository.checkMethaneIsAlarmV2(payloadCh4Record)
        if (isAlarm && soundVibrationEnabled.value) msdkRepository.triggerAlarmOnce()
        updateTriggerDrawMap(payloadCh4Record)
    }

    // 飞行信息map
//    val flightInfoMap = mutableStateMapOf<String, String>()

    // 直接转发 Map
    val flightInfoMap = flightRepository.flightInfoMap

//    // 添加数据的方法
//    fun addFlightInfo(key: String, value: String) {
//        viewModelScope.launch {
//            flightInfoMap[key] = value
//        }
//
//    }
//
//    // 移除数据的方法
//    fun removeFlightInfo(key: String) {
//        viewModelScope.launch {
//            flightInfoMap.remove(key)
//        }
//    }

    /**
     * 是否显示甲烷窗格
     */
    private val _showCh4Info = MutableLiveData<Boolean>()
    val showCh4Info: LiveData<Boolean>
        get() = _showCh4Info

    fun setShowCh4Info(v: Boolean) {
        _showCh4Info.value = v
    }

    /**
     * 是否显示甲烷飞行记录窗格
     */
    private val _showCh4History = MutableLiveData<Boolean>()
    val showCh4History: LiveData<Boolean>
        get() = _showCh4History

    fun setShowCh4History(v: Boolean) {
        _showCh4History.value = v
        if (v) {
            setCurrentPayload(null)
        }
    }

    /**
     * 是否显示甲烷图标窗格
     */
    private val _showCh4Chart = MutableLiveData<Boolean>(true)
    val showCh4Chart: LiveData<Boolean>
        get() = _showCh4Chart

    fun setShowCh4Chart(v: Boolean) {
        _showCh4Chart.value = v
    }

    fun delayStopApiRequesting() {
        viewModelScope.launch {
            setApiRequestProcess(1f)
            delay(1000)
            // 定义结束请求
            setApiRequesting(false)
        }
    }

    fun startApiRequesting() {
        viewModelScope.launch {
            // 定义开始请求
            setApiRequesting(true)
            var processV = 0.2f
            setApiRequestProcess(processV)

            for (i in 1..6) {
                delay(500)
                if (apiRequestProcess.value == 1f) {
                    break
                }
//                    withContext(Dispatchers.Main) {
                setApiRequestProcess(0.2f + 0.1f * i)

//                    }
            }
        }
    }

    /**
     * 加载更多历史飞行数据（请求服务端）
     */
    fun observeLocalHistory(limit: Int) = payloadService.observeHistory(limit)

    suspend fun loadMoreHistoryLocal(pageNum: Int, pageSize: Int): List<LocalMetharenHistoryDO> {

//        val result = mutableListOf<LocalMetharenHistoryDO>()
//        // 由于目前historyList没有分页，所以当pageNum > 1时返回空；因为pageNum=1时返回了所有数据
//        if (pageNum > 1) {
//            return mutableListOf()
//        }
        // 查询后端接口，请求历史数据列表
        return payloadService.historyList(currentHistoryDataId(), pageNum, pageSize)
//        val historyRes = historyService.lo(pageNum, pageSize)
//        if (historyRes.isSuccess && historyRes.data != null) {
//            historyRes.data.forEach{
//                result.add(it)
//            }
//        }
//        return result
    }

    suspend fun loadMoreHistoryInfoLocal(
        versionKey: String,
        isAlarm: Boolean?,
        pageNum: Int,
        pageSize: Int
    ): List<LocalMetharenDO> {
        try {
            var alarmSearch: Boolean? = null
            if (isAlarm == true) {
                alarmSearch = true
            }
            return payloadService.historyInfoList(
                currentHistoryDataId(),
                versionKey,
                alarmSearch,
                pageNum,
                pageSize
            )
        } catch (e: Exception) {
            LogUtil.recordLog("loadMoreHistoryInfoLocal error ${e.message}")
            return listOf()
        }
    }

    /**
     * 负载widget按钮，点击触发时间； 如果是Button,  switch. 触发
     */
    fun payloadButtonClick(payloadWidget: PayloadWidget, state: Boolean) {
        if (payloadWidget.widgetType == WidgetType.BUTTON || payloadWidget.widgetType == WidgetType.SWITCH) {

            val port = _psdkCurrentType.value ?: return
            val manager = payloadManager[port] ?: return
            payloadWidgetRepository.setWidgetValue(port, manager, payloadWidget, if (state) 1 else 0, "local_main",
                object : CommonCallbacks.CompletionCallback {
                    override fun onFailure(p0: IDJIError) {
                        AppLog.i("setWidgetValue", "failure ${payloadWidget} ${state}")
                    }

                    override fun onSuccess() {
                        AppLog.i("setWidgetValue", "success ${payloadWidget} ${state}")
                    }
                }
            )
        } else {
            // 其他组件不做处理
        }
    }

    fun setPayloadWidgetValue(payloadWidget: PayloadWidget, data: Int) {
        // 修改当前widget数据
//        payloadWidget = data
        val newPayloadWidget = MyPayloadWidget()
        newPayloadWidget.sWidgetType = payloadWidget.widgetType
        newPayloadWidget.sWidgetIndex = payloadWidget.widgetIndex
        newPayloadWidget.sWidgetValue = data
        newPayloadWidget.sWidgetName = payloadWidget.widgetName
        newPayloadWidget.sHintMessage = payloadWidget.hintMessage
        newPayloadWidget.sIconFilePath = payloadWidget.iconFilePath
        newPayloadWidget.sSubItemsList = payloadWidget.subItemsList
        newPayloadWidget.sCustomizeRCButtonsConfig = payloadWidget.customizeRCButtonsConfig
        setPopupWindowPayloadWidget(newPayloadWidget)
        // 修改widiget列表中的数据
        // sdk widgetvalue修改
        AppLog.i(
            "setPayloadWidgetValue",
            "psdkCurrentType ${_psdkCurrentType.value} ${payloadManager.get(_psdkCurrentType.value)}"
        )
        val port = _psdkCurrentType.value
        val manager = payloadManager.get(port)
        val started = android.os.SystemClock.elapsedRealtime()
        val widgetEvent = "request_elapsed_ms=$started camera=${_psdkCurrentType.value} type=${payloadWidget.widgetType} index=${payloadWidget.widgetIndex} value=$data"
        LogUtil.recordLog("payload_widget_request $widgetEvent manager_available=${manager != null}")
        if (port == null || manager == null) return
        payloadWidgetRepository.setWidgetValue(port, manager, payloadWidget, data, "local_settings",
            object : CommonCallbacks.CompletionCallback {
                override fun onFailure(p0: IDJIError) {
                    LogUtil.recordLog("payload_widget_failure $widgetEvent duration_ms=${android.os.SystemClock.elapsedRealtime() - started} error=${p0.errorCode()}")
                    AppLog.i("setPayloadWidgetValue", "failure ${payloadWidget} ${data}")
                }

                override fun onSuccess() {
                    LogUtil.recordLog("payload_widget_success $widgetEvent duration_ms=${android.os.SystemClock.elapsedRealtime() - started}")
                    AppLog.i("setPayloadWidgetValue", "success ${payloadWidget} ${data}")
                    // 触发获取负载配置
                    payloadManager.get(psdkCurrentType.value)
                        ?.pullWidgetInfoFromPayload(object : CommonCallbacks.CompletionCallback {
                            override fun onFailure(p0: IDJIError) {
                                AppLog.i(
                                    "pullWidgetInfoFromPayload",
                                    "pullWidgetInfoFromPayload failure"
                                )
                            }

                            override fun onSuccess() {
                                AppLog.i(
                                    "pullWidgetInfoFromPayload",
                                    "pullWidgetInfoFromPayload success"
                                )
                            }
                        })


                }
            }
        )
    }


    fun resetGimbal(gimbalResetType: GimbalResetType, componentIndexType: ComponentIndexType?) {
        if (componentIndexType == null) {
            return
        }
        KeyManager.getInstance()
            .performAction(
                KeyTools.createKey(GimbalKey.KeyGimbalReset, componentIndexType),
                gimbalResetType,
                object :
                    CommonCallbacks.CompletionCallbackWithParam<EmptyMsg> {
                    override fun onSuccess(p0: EmptyMsg?) {
//                    AppLog.i("MainVm", "gimbalReset $gimbalResetType $p0")
                    }

                    override fun onFailure(p0: IDJIError) {
//                    AppLog.i("MainVm", "gimbalReset $gimbalResetType failure $p0")
                    }
                })
    }

    /**
     * 负载云台方向调整
     */
    fun psdkGimbalControl(
        gimbalControlType: String,
        componentIndexType: ComponentIndexType?,
        angleValue: Double = 16.0
    ) {
        val gimbalSpeedRotation = GimbalSpeedRotation()

        when (gimbalControlType) {
            "up" -> {
                gimbalSpeedRotation.pitch = angleValue
            }

            "down" -> {
                gimbalSpeedRotation.pitch = -angleValue
            }

            "left" -> {
                gimbalSpeedRotation.yaw = -angleValue
            }

            "right" -> {
                gimbalSpeedRotation.yaw = angleValue
            }
        }
        KeyManager.getInstance()
            .performAction(
                KeyTools.createKey(GimbalKey.KeyRotateBySpeed, componentIndexType),
                gimbalSpeedRotation,
                object :
                    CommonCallbacks.CompletionCallbackWithParam<EmptyMsg> {
                    override fun onSuccess(p0: EmptyMsg?) {
//                    AppLog.i("MainVm", "gimbalReset $gimbalControlType $p0 $gimbalSpeedRotation")
                    }

                    override fun onFailure(p0: IDJIError) {
//                    AppLog.i("MainVm", "gimbalReset $gimbalControlType failure $p0 $gimbalSpeedRotation")
                    }
                })
    }

    fun rotateByAngle(
        componentIndexType: ComponentIndexType?,
        pitch: Double?,
        yaw: Double?,
        roll: Double?
    ) {
        val gimbalAngleRotation = GimbalAngleRotation()

        gimbalAngleRotation.mode = GimbalAngleRotationMode.ABSOLUTE_ANGLE
        gimbalAngleRotation.duration = 1.0
        if (pitch != null) {
            gimbalAngleRotation.pitch = pitch
        }
        if (yaw != null) {
            gimbalAngleRotation.yaw = yaw
        }
        if (roll != null) {
            gimbalAngleRotation.roll = roll
        }

        KeyManager.getInstance()
            .performAction(
                KeyTools.createKey(GimbalKey.KeyRotateByAngle, componentIndexType),
                gimbalAngleRotation,
                object :
                    CommonCallbacks.CompletionCallbackWithParam<EmptyMsg> {
                    override fun onSuccess(p0: EmptyMsg?) {
//                    AppLog.i("MainVm", "gimbalReset  $p0 $gimbalAngleRotation")
                    }

                    override fun onFailure(p0: IDJIError) {
//                    AppLog.i("MainVm", "gimbalReset failure $p0 $gimbalAngleRotation")
                    }
                })
    }

    fun adjustDbData(methaneDOs: List<LocalMetharenDO>): List<LocalMetharenDO> {
        return payloadRepository.adjustDbData(methaneDOs)
//        val result = mutableListOf<LocalMetharenDO>()
//        methaneDOs.forEach {
//            // define Ch4DTO: 部分数据用于校准
////            val ch4DTO = defineCh4DTOFromDb(it)
////            adjustCh4Record(ch4DTO)
////            checkMethaneIsAlarm(ch4DTO)
////            payloadService.loadCh4FromDTO(it, ch4DTO)
////            it.isAlarm = ch4DTO.isAlarm
//            result.add(rePositionData(adjustDbData(it)))
//        }
//        return result
    }


    /**
     * 按甲烷数据重新计算数据的位置(处理所有数据，航线位置也会变化)
     */
    fun rePositionData(methaneDO: LocalMetharenDO): LocalMetharenDO {
        return payloadRepository.rePositionData(methaneDO)
//        // 判断是否进行位置重新计算,false 不向下进行
//        if (_methaneUseRealPosition.value != true) {
//            return methaneDO
//        }
//        // 获得记录的距离、 云台偏航角(北东坐标系)、俯仰角
//        // 距离,单位米(原单位分米)
//        val distance =  methaneDO.dc?.let{ it.toDouble()/10.0}
//        // 俯仰角 NED
//        val pitch = methaneDO.gimbalPitch?.toDouble() ?: 0.0
//        // 偏航角 NED
//        val yaw = methaneDO.gimbalYaw2?.toDouble() ?: 0.0
//        // 翻滚角 NED
//        val roll = methaneDO.gimbalRoll?.toDouble() ?: 0.0
//        // 飞机位置
//        val lat = methaneDO.lat
//        val lon = methaneDO.lon
//        // 飞机相对高度
//        val uavAlt = methaneDO.alt ?: 0.0
//
//        if (lat == null || lon == null) {
//            methaneDO.realLat = null
//            methaneDO.realLon = null
//            return methaneDO
//        }
//        // 计算实际位置
//        val realPosition  = PositionManager.toRealPositionForNED(lat, lon, uavAlt, yaw, pitch, roll, distance)
//        methaneDO.realLat = realPosition.latitude
//        methaneDO.realLon = realPosition.longitude
//
//        return methaneDO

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
        return payloadRepository.rePositionDataV2(payloadDataCh4)
//        // 判断是否进行位置重新计算,false 不向下进行
//        if (_methaneUseRealPosition.value != true) {
//            return payloadDataCh4
//        }
//        // 获得记录的距离、 云台偏航角(北东坐标系)、俯仰角
//        // 距离,单位米（原单位分米）
//        val distance = payloadDataCh4.dc?.let{ it.toDouble()/10.0}
//        // 俯仰角
//        val pitch = payloadDataCh4.attitudeList.getOrNull(4) ?: 0.0
//        // 偏航角
//        val yaw = payloadDataCh4.attitudeList.getOrNull(3) ?: 0.0
//        // 翻滚角 NED
//        val roll = payloadDataCh4.attitudeList.getOrNull(5) ?: 0.0
//        // 飞机位置
//        val lat = payloadDataCh4.baseList.getOrNull(3)?.toDoubleOrNull()
//        val lon = payloadDataCh4.baseList.getOrNull(2)?.toDoubleOrNull()
//        // 飞机相对高度
//        val uavAlt = payloadDataCh4.baseList.getOrNull(4)?.toDouble() ?: 0.0
//
//        if (lat == null || lon == null) {
//            payloadDataCh4.realLat = null
//            payloadDataCh4.realLon = null
//            return payloadDataCh4
//        }
//        // 计算实际位置
//        val realPosition  = PositionManager.toRealPositionForNED(lat, lon, uavAlt, yaw, pitch, roll, distance)
//        payloadDataCh4.realLat = realPosition.latitude
//        payloadDataCh4.realLon = realPosition.longitude
//        val useRealPosition = methaneUseRealPosition.value == true
//        if (useRealPosition) {
//            payloadDataCh4.mapLat = payloadDataCh4.realLat
//            payloadDataCh4.mapLon = payloadDataCh4.realLon
//        }
//        return payloadDataCh4
//        // 获得记录的距离、 云台偏航角(北东坐标系)、俯仰角
//        // 距离,单位米(原单位分米)
//        val distance =  methaneDO.dc?.let{ it.toDouble()/10.0}
//        // 俯仰角 NED
//        val pitch = methaneDO.gimbalPitch?.toDouble() ?: 0.0
//        // 偏航角 NED
//        val yaw = methaneDO.gimbalYaw2?.toDouble() ?: 0.0
//        // 翻滚角 NED
//        val roll = methaneDO.gimbalRoll?.toDouble() ?: 0.0
//        // 飞机位置
//        val lat = methaneDO.lat
//        val lon = methaneDO.lon
//        // 飞机相对高度
//        val uavAlt = methaneDO.alt ?: 0.0
//
//        if (lat == null || lon == null) {
//            return methaneDO
//        }
//        // 计算实际位置
//        val realPosition  = PositionManager.toRealPositionForNED(lat, lon, uavAlt, yaw, pitch, roll, distance)
//        methaneDO.realLat = realPosition.latitude
//        methaneDO.realLon = realPosition.longitude
//
//        return methaneDO
//
//        // 这几个计算元素有一个为空则返回原值
//        if (distance == null || distance <= 0 || pitch == null || yaw == null || lat == null || lon == null || (lat == 0.0 && lon == 0.0)) {
//            payloadDataCh4.realLat = lat
//            payloadDataCh4.realLon = lon
//            return payloadDataCh4
//        }
//        // 距离米，单位米
//        val distanceMeter = distance.toDouble() / 10
//        // 距离+俯仰角计算：水平偏航距离;单位米
//        val horizontalDistance = distanceMeter * cos(toRadians(pitch.toDouble()))
//        // 南北偏移，单位米
//        val nsOffset = horizontalDistance * cos(toRadians(yaw.toDouble()))
//        // 东西偏移，单位米
//        val ewOffset = horizontalDistance * sin(toRadians(yaw.toDouble()))
//        val newPosition =
//            GeoUtils.offsetGeo(GeoLngLatDTO(lon.toDouble(), lat.toDouble()), ewOffset, nsOffset)
//        payloadDataCh4.realLat = newPosition.lat
//        payloadDataCh4.realLon = newPosition.lng
//
//        val useRealPosition = methaneUseRealPosition.value == true
//        if (useRealPosition) {
//            payloadDataCh4.mapLat = payloadDataCh4.realLat
//            payloadDataCh4.mapLon = payloadDataCh4.realLon
//        }
////        AppLog.i("PayloadInfoVm", "rePositionData dc ${distance} pitch $pitch yaw $yaw " +
////                "($lat, $lon), horizontalDc $horizontalDistance nsOffset $nsOffset ewOffset $ewOffset" +
////                " (${newPosition.lat}, ${newPosition.lng})")
//        return payloadDataCh4
    }

    /**
     * 同步甲烷数据过滤（到本地数据对象，mqtt发送到服务端）
     */
    fun syncFilterToBasic() {
        // 强制定义：样本数量/光强值 = null，之后过滤规则只使用甲烷浓度过滤20251119
//        val filterCdValueStr =
//            SharedPreferencesManager.getStringData(ConstantUtil.SHR_FILTER_RULE_CD_VALUE_KEY) ?: ""
//        val filterCh4NumStr =
//            SharedPreferencesManager.getStringData(ConstantUtil.SHR_FILTER_RULE_CH4_SAMPLE_NUM_KEY)
//                ?: ""
        val filterCh4LeftValueStr =
            SharedPreferencesManager.getStringData(ConstantUtil.SHR_FILTER_RULE_CH4_VALUE_KEY) ?: ""
        var filterCdValue: Int? = null
        var filterCh4Num: Int? = null
        var filterCh4Left: Int? = filterCh4LeftValueStr.toIntOrNull()
        // 定义本机的数据对象
        val ruleDTO = MethaneAdjustRuleDTO(
            filterCd = filterCdValue,
            limitHz = filterCh4Num,
            validRangeLeft = filterCh4Left
        )
        payloadRepository.setMethaneAdjustRule(ruleDTO)
        viewModelScope.launch(Dispatchers.IO) {
            mqttManager.syncMethaneConfig(
                ruleDTO,
                "sync_methane_config", tId = System.currentTimeMillis().toString()
            )
        }
    }

    lateinit var exportHistory: LocalMetharenHistoryDO
    lateinit var exportHistoryDataList: List<LocalMetharenDO>
    var exportType: String? = null

    // 定义在 ViewModel中，管理导出job执行
    private val _isExportCancelled = AtomicBoolean(false)
    private var exportJob: Job? = null

    fun cancelExport() {
        if (exportJob?.isActive == true) {
            _isExportCancelled.set(true) // 通知内部逻辑停止
            exportJob?.cancel() // 取消协程
        }
    }

    fun cancelExporting() {
        cancelExport()
        setHistoryExportStatus(false)
    }
//    /**
//     * 导出甲烷检测全量数据
//     */
//    fun exportCh4Data(currentHistory:LocalMetharenHistoryDO, currentHistoryDataList:List<LocalMetharenDO>, context:Context, exportType:String) {
//        exportHistory = currentHistory
//        exportHistoryDataList = currentHistoryDataList
//        this.exportType = exportType
//        mainActivity.openDocumentTreeType = 1
//        mainActivity.openDocumentTreeLauncher.launch(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE))
//    }



    @SuppressLint("DefaultLocale")
    suspend fun exportHistory(directoryUri: Uri, context: MainActivity) {
        cancelExport()

        exportJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                // 重置取消标志
                _isExportCancelled.set(false)
                // 判断导出类型，进行后续处理
                when (exportType) {
                    "sourceDataCsv" -> exportSourceDataToCsv(directoryUri, context)
                    "sourceData" -> exportSourceDataToExcel(directoryUri, context)
                    "exportPdf" -> exportToExcel(directoryUri, context)
                    "exportWord" -> exportToWord(directoryUri, context)
                    "scanPoint" -> exportScanPoint(directoryUri, context)
                    else -> exportToExcel(directoryUri, context)
                }
            } catch (e: Exception) {
                if (e is CancellationException && _isExportCancelled.get()) {
                    AppLog.e("PayloadInfoVm", "exportHistory cancelled by users", e)
                } else {
                    AppLog.e("PayloadInfoVm", "exportHistory error", e)
                }
            } finally {
                exportJob = null
                _isExportCancelled.set(false)
                setHistoryExportStatus(false)
            }
        }

    }

    private fun defineSourceDataMap(
        localMetharenDO: LocalMetharenDO,
        allMediaFiles: Map<ComponentIndexType, List<MediaFile>>,
        waypointList: List<WaypointRecordDO>
    ): MutableMap<String, Any?> {
        var objMap: MutableMap<String, Any?> = mutableMapOf()
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())

        // 定义数据
        objMap.put("{sourceData.datetime}", dateFormat.format(localMetharenDO.createTime))
        objMap.put("{sourceData.ch4}", localMetharenDO.ch4)
        objMap.put("{sourceData.cd}", localMetharenDO.cd)
        objMap.put("{sourceData.lat}", localMetharenDO.lat ?: "")
        objMap.put("{sourceData.lon}", localMetharenDO.lon ?: "")
        objMap.put("{sourceData.destLat}", localMetharenDO.realLat ?: "")
        objMap.put("{sourceData.destLon}", localMetharenDO.realLon ?: "")
        objMap.put("{sourceData.dataId}", localMetharenDO.dataId)
        objMap.put("{sourceData.version}", localMetharenDO.versionKey)
        objMap.put("{sourceData.orderId}", localMetharenDO.orderId)
        objMap.put("{sourceData.relativeAltitude}", localMetharenDO.alt ?: "")
        objMap.put("{sourceData.altitude}", localMetharenDO.gpsAlt ?: "")
        objMap.put("{sourceData.distance}", localMetharenDO.dc?.let { it.toDouble() / 10 } ?: "")
        objMap.put("{sourceData.uavYaw}", localMetharenDO.uavYaw ?: "")
        objMap.put("{sourceData.uavPitch}", localMetharenDO.uavPitch ?: "")
        objMap.put("{sourceData.uavRoll}", localMetharenDO.uavRoll ?: "")
        objMap.put("{sourceData.gimbalYaw}", localMetharenDO.gimbalYaw ?: "")
        objMap.put("{sourceData.gimbalPitch}", localMetharenDO.gimbalPitch ?: "")
        objMap.put("{sourceData.gimbalRoll}", localMetharenDO.gimbalRoll ?: "")
        // 默认文件是空
        objMap.put("{sourceData.fileName}", "")
        // 从媒体库拉取文件信息，组装文件名
        if (!localMetharenDO.sourceFile.isNullOrEmpty()) {
            val fileNameList = defineFileNameList(
                localMetharenDO.sourceFile!!, allMediaFiles,
                ComponentIndexType.valueOf(
                    localMetharenDO.payloadIndex ?: ComponentIndexType.LEFT_OR_MAIN.name
                )
            )
            if (fileNameList.isNotEmpty()) {
                objMap.put("{sourceData.fileName}", fileNameList.joinToString(","))
            }
        }
        objMap.put("{sourceData.nedX}", localMetharenDO.nedX)
        objMap.put("{sourceData.nedY}", localMetharenDO.nedY)
        objMap.put("{sourceData.nedZ}", localMetharenDO.nedZ)
        objMap.put("{sourceData.err}", localMetharenDO.err)
        objMap.put("{sourceData.snr}", localMetharenDO.snr)
        objMap.put("{sourceData.temp}", localMetharenDO.temp)
        objMap.put("{sourceData.ver}", localMetharenDO.ver)
        objMap.put("{sourceData.windSpeed}", localMetharenDO.windSpeed)
        objMap.put(
            "{sourceData.windDirection}", when (localMetharenDO.windDirection) {
                WindDirection.WINDLESS.value() -> WindDirection.WINDLESS.name
                WindDirection.NORTH.value() -> WindDirection.NORTH.name
                WindDirection.NORTH_EAST.value() -> WindDirection.NORTH_EAST.name
                WindDirection.EAST.value() -> WindDirection.EAST.name
                WindDirection.SOUTH_EAST.value() -> WindDirection.SOUTH_EAST.name
                WindDirection.SOUTH.value() -> WindDirection.SOUTH.name
                WindDirection.SOUTH_WEST.value() -> WindDirection.SOUTH_WEST.name
                WindDirection.WEST.value() -> WindDirection.WEST.name
                WindDirection.NORTH_WEST.value() -> WindDirection.NORTH_WEST.name
                else -> WindDirection.WINDLESS.name
            }
        )
        objMap.put("{sourceData.swing}", if (localMetharenDO.swing == 1) "Y" else "N")
        objMap.put(
            "{sourceData.waypoint}",
            defineWaypointInfo(localMetharenDO.orderId, waypointList)
        )
        objMap.put(
            "{sourceData.sensitivityLevel}",
            defineSensitivityLevel(localMetharenDO.sensitivityLevel)
        )

        return objMap
    }

    private fun defineSensitivityLevel(sensitivityLevel: Int?):String {
        // 是否英文
        val isEn =
            ConfigConstant.systemLanguage?.language != Locale.SIMPLIFIED_CHINESE.language

        return when (sensitivityLevel) {
            0 -> if (isEn) "High" else "高"
            1 -> if (isEn) "Normal" else "常规"
            else -> if (isEn) "Normal" else "常规"
        }
    }

    private fun defineSourceDataList(
        localMetharenDO: LocalMetharenDO,
        allMediaFiles: Map<ComponentIndexType, List<MediaFile>>,
        waypointList: List<WaypointRecordDO>
    ): MutableList<Any?> {
        var oneCsvList = mutableListOf<Any?>()
        val dateFormat = SimpleDateFormat("yyyy/MM/dd HH:mm:ss", Locale.getDefault())

        // 定义数据
        oneCsvList.add(dateFormat.format(localMetharenDO.createTime))
        oneCsvList.add(localMetharenDO.ch4)
        oneCsvList.add(localMetharenDO.cd)
        oneCsvList.add(localMetharenDO.lat ?: "")
        oneCsvList.add(localMetharenDO.lon ?: "")
        oneCsvList.add(localMetharenDO.realLat ?: "")
        oneCsvList.add(localMetharenDO.realLon ?: "")
        oneCsvList.add(localMetharenDO.dataId)
        oneCsvList.add(localMetharenDO.versionKey)
        oneCsvList.add(localMetharenDO.orderId)
        oneCsvList.add(localMetharenDO.alt ?: "")
        oneCsvList.add(localMetharenDO.gpsAlt ?: "")
        oneCsvList.add(localMetharenDO.dc?.let { it.toDouble() / 10 } ?: "")
        oneCsvList.add(localMetharenDO.uavYaw ?: "")
        oneCsvList.add(localMetharenDO.uavPitch ?: "")
        oneCsvList.add(localMetharenDO.uavRoll ?: "")
        oneCsvList.add(localMetharenDO.gimbalYaw ?: "")
        oneCsvList.add(localMetharenDO.gimbalPitch ?: "")
        oneCsvList.add(localMetharenDO.gimbalRoll ?: "")
        // 默认文件是空
        // 从媒体库拉取文件信息，组装文件名
        if (!localMetharenDO.sourceFile.isNullOrEmpty()) {
            val fileNameList = defineFileNameList(
                localMetharenDO.sourceFile!!, allMediaFiles,
                ComponentIndexType.valueOf(
                    localMetharenDO.payloadIndex ?: ComponentIndexType.LEFT_OR_MAIN.name
                )
            )


            if (fileNameList.isNotEmpty()) {
                oneCsvList.add(fileNameList.joinToString(","))
            } else {
                oneCsvList.add("")
            }
        } else {
            oneCsvList.add("")
        }
        oneCsvList.add(localMetharenDO.nedX)
        oneCsvList.add(localMetharenDO.nedY)
        oneCsvList.add(localMetharenDO.nedZ)
        oneCsvList.add(localMetharenDO.err)
        oneCsvList.add(localMetharenDO.snr)
        oneCsvList.add(localMetharenDO.temp)
        oneCsvList.add(localMetharenDO.ver)
        oneCsvList.add(localMetharenDO.windSpeed)
        oneCsvList.add(
            when (localMetharenDO.windDirection) {
                WindDirection.WINDLESS.value() -> WindDirection.WINDLESS.name
                WindDirection.NORTH.value() -> WindDirection.NORTH.name
                WindDirection.NORTH_EAST.value() -> WindDirection.NORTH_EAST.name
                WindDirection.EAST.value() -> WindDirection.EAST.name
                WindDirection.SOUTH_EAST.value() -> WindDirection.SOUTH_EAST.name
                WindDirection.SOUTH.value() -> WindDirection.SOUTH.name
                WindDirection.SOUTH_WEST.value() -> WindDirection.SOUTH_WEST.name
                WindDirection.WEST.value() -> WindDirection.WEST.name
                WindDirection.NORTH_WEST.value() -> WindDirection.NORTH_WEST.name
                else -> WindDirection.WINDLESS.name
            }
        )
        oneCsvList.add(if (localMetharenDO.swing == 1) "Y" else "N")
        // 定义水平速度
        oneCsvList.add(computeHorizontalVelocity(localMetharenDO.nedX, localMetharenDO.nedY))
//        oneCsvList.add(defineWaypointInfo(localMetharenDO.orderId, waypointList))
        return oneCsvList
    }

    fun computeHorizontalVelocity(nedX: Double?, nedY: Double?): String {
        if (nedX != null && nedY != null) {
            return BigDecimal(Math.sqrt(nedX * nedX + nedY * nedY)).setScale(
                2,
                RoundingMode.HALF_UP
            ).toString();
        } else {
            return "";
        }
    }

    fun defineWaypointInfo(orderId: Int, waypointList: List<WaypointRecordDO>): String {
        var result = ""
        for (waypointRecordDO in waypointList) {
            if (waypointRecordDO.startOrderId == orderId) {
                result =
                    "S-" + (if (waypointRecordDO.waypointName.isNullOrBlank()) waypointRecordDO.waypointKey else waypointRecordDO.waypointName!!)
            }
            if (waypointRecordDO.endOrderId == orderId) {
                result =
                    "E-" + (if (waypointRecordDO.waypointName.isNullOrBlank()) waypointRecordDO.waypointKey else waypointRecordDO.waypointName!!)
            }
        }
        return result;
    }

    fun defineFileNameList(
        sourceFileList: List<String>,
        allMediaFiles: Map<ComponentIndexType, List<MediaFile>>,
        payloadIndex: ComponentIndexType
    ): List<String> {
        val fileNameList = mutableListOf<String>()
        // 判断文件内的sourceFile是文件名还是文件index
        val isIndexList = sourceFileList.all { it.toIntOrNull() != null }
        if (isIndexList) {
            val fileIndexList = sourceFileList.map { it.toInt() }
            allMediaFiles.get(payloadIndex)?.forEach { oneFile ->
                // 测出增加判断：fileIndexList 可能是index  可能是 filename

                if (fileIndexList.contains(oneFile.fileIndex)) {
                    fileNameList.add(oneFile.fileName)
                }
            }
        } else {
            fileNameList.addAll(sourceFileList)
        }
        return fileNameList;
    }
    /**
     * 写入csv头部
     */
    fun writeScanPointCsvHeadLine(writer: BufferedWriter, isChiness: Boolean) {
        val headList = mutableListOf<String>()
        if (isChiness) {
            headList.addAll(
                listOf(
                    "版本号",
                    "数据索引",
                    "甲烷",
                    "纬度",
                    "经度"
                )
            )
        } else {headList.addAll(
            listOf(
                "version",
                "order_id",
                "methane_concentration",
                "point_latitude",
                "point_longtitude"
            )
        )

        }
        writer.write(headList.joinToString(","))
        writer.newLine()
    }

    /**
     * 写入csv头部
     */
    fun writeCsvHeadLine(writer: BufferedWriter, isEn: Boolean) {
        val headList = mutableListOf<String>()
        if (isEn) {
            headList.addAll(
                listOf(
                    "time",
                    "methane_concentration",
                    "light_intensity",
                    "uav_latitude",
                    "uav_longitude",
                    "dest_latitude(beta)",
                    "dest_longtitude(beta)",
                    "data_id",
                    "version",
                    "order_id",
                    "relative_altitude(m)",
                    "gps_altitude(m)",
                    "distance(m)",
                    "uav_yaw",
                    "uav_pitch",
                    "uav_roll",
                    "gimbal_yaw",
                    "gimbal_pitch",
                    "gimbal_roll",
                    "fileName",
                    "ned_x",
                    "ned_y",
                    "ned_z",
                    "err",
                    "snr",
                    "temp",
                    "ver",
                    "windSpeed(m/s)",
                    "windDirection",
                    "swing",
                    "speed(m/s)"
//                ,"waypoint"

                )
            )
        } else {
            headList.addAll(
                listOf(
                    "时间",
                    "甲烷",
                    "光强",
                    "飞机纬度",
                    "飞机经度",
                    "目标纬度(beta)",
                    "目标经度(beta)",
                    "数据标识",
                    "版本号",
                    "数据索引",
                    "相对高度(m)",
                    "海拔高度(m)",
                    "测量距离(m)",
                    "飞机偏航角",
                    "飞机俯仰角",
                    "飞机横滚角",
                    "云台偏航角",
                    "云台俯仰角",
                    "云台横滚角",
                    "文件名称",
                    "ned_x",
                    "ned_y",
                    "ned_z",
                    "err",
                    "snr",
                    "temp",
                    "ver",
                    "风速(m/s)",
                    "风向",
                    "扫摆",
                    "速度(m/s)"
//                ,"航线"
                )
            )
        }
        writer.write(headList.joinToString(","))
        writer.newLine()
    }
    /**
     * 导出扫描点csv
     */
    @SuppressLint("DefaultLocale")
    suspend fun exportScanPoint(directoryUri: Uri, context: MainActivity) {
        AppLog.i("exportScanPoint", "开始导出扫描点")
        try {
            // 定义开始导出状态
            setHistoryExportStatus(true)
            AppLog.d("exportScanPoint", "historyData $exportHistory $exportHistoryDataList")
            val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
            val documentFile = DocumentFile.fromTreeUri(context, directoryUri)
            val newFile = documentFile?.createFile(
                "",
                "methane_scan_point_${dateFormat.format(exportHistory.createTime ?: Date())}.csv"
            )
            newFile?.let {
                context.contentResolver.openOutputStream(it.uri)?.use { out ->
                    out.bufferedWriter().use { writer ->
                        // 是否英文
                        val isEn = ConfigConstant.isChineseLanguage()
                            ConfigConstant.systemLanguage?.language != Locale.SIMPLIFIED_CHINESE.language
                        writeScanPointCsvHeadLine(writer, ConfigConstant.isChineseLanguage())
                        // 定义进度值
                        setHistoryExportProgress(5)

                        // 查询姿态数据详情
                        val attitudeMap = (exportHistory.versionKey?.let {
                            payloadService.attitudeList(it, 0, 10000)
                        } ?: emptyList()).associateBy { it.orderId }

                        val allSize = exportHistoryDataList.size

                        // 组合数据
                        for ((index, historyData) in exportHistoryDataList.withIndex()) {
                            // 获得前一个数据的姿态数据
                            val prevHistory = exportHistoryDataList.getOrNull(index -1)
                            val prevAttitude = prevHistory?.let{
                                attitudeMap[it.orderId]
                            }
                            // 获得后一个数据的姿态数据
                            val nextHistory = exportHistoryDataList.getOrNull(index +1)
                            val nextAttitude = nextHistory?.let{
                                attitudeMap[it.orderId]
                            }
                            val attitude = attitudeMap[historyData.orderId]
                            AppLog.d("exportScanPoint", "historyData $historyData $attitude $prevAttitude $nextAttitude")
                            // 甲烷数据
                            val ch4Data = historyData.sourceCh4

                            val ch4DataSize = ch4Data?.size ?: 0
                            // 填充到20个姿态数据
                            val filledData = fillAttitudes(attitude, historyData, prevAttitude, nextAttitude, if(ch4DataSize < 20) 20 else ch4DataSize)
                            AppLog.i("exportScanPoint", "filedData $filledData")
                            // 循环写入csv
                            filledData.forEach { oneData ->
                                val pointPosition = payloadRepository.pointPosition(oneData);
                                val csvLine = listOf(historyData.versionKey, historyData.orderId, oneData.ch4,
                                    pointPosition.latitude, pointPosition.longitude)
                                writer.write(csvLine.joinToString(","))
                                writer.newLine()
                            }
                            setHistoryExportProgress((index.toDouble() / allSize * 80).toInt() + 20)
                        }

//                        // 查询出关联航线数据
//                        val waypointList = exportHistory.versionKey?.let { version ->
//                            flightRepository.waypointRecordList(listOf(version));
////                            app.baseInfoVM.waypointRecordList(listOf(version));
//                        } ?: listOf()
//
//                        val allSize = exportHistoryDataList.size
//                        exportHistoryDataList.forEachIndexed { key, obj ->
//                            val csvLine = defineSourceDataList(obj, allMediaFiles, waypointList)
//                            writer.write(csvLine.joinToString(","))
//                            writer.newLine()
//                            setHistoryExportProgress((key.toDouble() / allSize * 80).toInt() + 20)
//                        }
                    }
                    setHistoryExportProgress(100)
                    out.flush()
                }
            }


        } catch (e: Exception) {
            AppLog.e("exportScanPoint", "导出扫描点失败", e)
        } finally {
            // 定义导出完成状态
            Thread.sleep(500)
            setHistoryExportStatus(false)
        }
    }

    /**
     * 插值数据（填充20条数据）
     */
    fun fillAttitudes(currentAttitude: MethaneHistoryAttitudeDO?, historyData: LocalMetharenDO,
                      prevAttitude: MethaneHistoryAttitudeDO?,
                      nextAttitude: MethaneHistoryAttitudeDO?, fillCount: Int) : List<HistoryWithAttitudeDTO>{
        var waitFillData = mutableListOf<SupplementedFrameMsgDTO>()
        // 使用甲烷记录姿态数据填充到20个
        if (currentAttitude?.attitudes.isNullOrEmpty()) {
            if(historyData.lat != 0.0 && historyData.lon != 0.0) {
                waitFillData.add(SupplementedFrameMsgDTO(
                    historyData.gimbalPitch?.toDouble() ?: 0.0,
                    historyData.gimbalYaw2?.toDouble() ?: 0.0,
                    historyData.gimbalRoll?.toDouble() ?: 0.0,
                    historyData.dc?.let{it/10.0} ?: 0.0,//单位m
                    historyData.lat ?: 0.0,
                    historyData.lon ?: 0.0,
                    historyData.alt ?: 0.0,
                    0
                ))
            }

        } else {
            // 肯定有位置
            waitFillData.addAll(currentAttitude.attitudes)
        }

        val msInterval = 1000/fillCount
        val resultData = mutableListOf<SupplementedFrameMsgDTO>()
        if (waitFillData.size == 1) {
            val oneData = waitFillData.last()
            for(i in 1..fillCount) {
                val ms = i*msInterval
                resultData.add(oneData.copy(mi = ms))
            }
        } else if(waitFillData.size > 1){
            // 原始多个数据，计算时间间距计算插值
            val prevAttitude = prevAttitude?.attitudes?.last()?.copy(mi =0) ?: waitFillData.first().copy(mi = 0)
            val nextAttitude = nextAttitude?.attitudes?.first()?.copy(mi = 1000) ?: waitFillData.last().copy(mi = 1000)
            if (waitFillData.first().mi > 0) {
                waitFillData.add(0, prevAttitude)
            }
            if (waitFillData.last().mi < 1000) {
                waitFillData.add(nextAttitude)
            }
            for(i in 1..fillCount) {
                val ms = i*msInterval
                // 找到前一个值，
                val prevData = waitFillData.lastOrNull{
                    it.mi <= ms
                } ?: waitFillData.first()
                // 后一个值
                val nextData = waitFillData.firstOrNull{
                    it.mi >= ms
                } ?: waitFillData.last()
                // 确保前面的数据都有值，计算插值数据
                val ratio = if(nextData.mi == prevData.mi) 0.0 else (ms - prevData.mi).toDouble() / (nextData.mi - prevData.mi).toDouble()
                resultData.add(SupplementedFrameMsgDTO(
                    prevData.p + (nextData.p - prevData.p)*ratio,
                    prevData.y + (nextData.y - prevData.y)*ratio,
                    prevData.r + (nextData.r - prevData.r)*ratio,
                        prevData.d + (nextData.d - prevData.d)*ratio,
                    prevData.lat + (nextData.lat - prevData.lat)*ratio,
                    prevData.lon + (nextData.lon - prevData.lon)*ratio,
                    prevData.alt + (nextData.alt - prevData.alt)*ratio,
                    ms
                ))
            }
        }
        // 组合填充数据
        val fillDatas = mutableListOf<HistoryWithAttitudeDTO>()
        if (resultData.isNotEmpty()) {
            // 填充甲烷数组
            val ch4FillData = MutableList(resultData.size){0.0}
            var startIndex = resultData.size - (historyData.sourceCh4?.size ?: 0)
            historyData.sourceCh4?.let{
                for(i in it.indices) {
                    ch4FillData[startIndex+i] = it[i].toDouble()
                }
            }
            for ((index, attitude) in resultData.withIndex()) {
                fillDatas.add(HistoryWithAttitudeDTO(ch4FillData[index], attitude))
            }
        } else {
            fillDatas.add(HistoryWithAttitudeDTO(0.0, SupplementedFrameMsgDTO(
                historyData.gimbalPitch?.toDouble() ?: 0.0,
                historyData.gimbalYaw2?.toDouble() ?: 0.0,
                historyData.gimbalRoll?.toDouble() ?: 0.0,
                historyData.dc?.let{it/10.0} ?: 0.0,//单位m
                historyData.lat ?: 0.0,
                historyData.lon ?: 0.0,
                historyData.alt ?: 0.0,
                0
            )))
        }
        return fillDatas
    }

    /**
     * 导出原始数据csv
     */
    @SuppressLint("DefaultLocale")
    suspend fun exportSourceDataToCsv(directoryUri: Uri, context: MainActivity) {
        try {
            // 定义开始导出状态
            setHistoryExportStatus(true)

            val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
            val documentFile = DocumentFile.fromTreeUri(context, directoryUri)
            val newFile = documentFile?.createFile(
                "",
                "methane_source_data_${dateFormat.format(exportHistory.createTime ?: Date())}.csv"
            )
            newFile?.let {
                context.contentResolver.openOutputStream(it.uri)?.use { out ->
                    out.bufferedWriter().use { writer ->
                        // 是否英文
                        val isEn =
                            ConfigConstant.systemLanguage?.language != Locale.SIMPLIFIED_CHINESE.language
                        writeCsvHeadLine(writer, isEn)
                        // 定义进度值
                        setHistoryExportProgress(5)
                        val allMediaFiles = withContext(Dispatchers.IO) {
                            pullAllMediaWithComponentIndex()
                        }
                        setHistoryExportProgress(20)
                        // 查询出关联航线数据
                        val waypointList = exportHistory.versionKey?.let { version ->
                            flightRepository.waypointRecordList(listOf(version));
//                            app.baseInfoVM.waypointRecordList(listOf(version));
                        } ?: listOf()

                        val allSize = exportHistoryDataList.size
                        exportHistoryDataList.forEachIndexed { key, obj ->
                            if (_isExportCancelled.get()) {
                                return@use
                            }
                            val csvLine = defineSourceDataList(obj, allMediaFiles, waypointList)
                            writer.write(csvLine.joinToString(","))
                            writer.newLine()
                            setHistoryExportProgress((key.toDouble() / allSize * 80).toInt() + 20)
                        }
                    }
                    setHistoryExportProgress(100)
                    out.flush()
                }
            }
        } catch (e: IOException) {
            AppLog.e("PayloadInfoVm", "exportSourceDataToExcel error", e)
        } finally {
            // 定义导出完成状态
            Thread.sleep(500)
            setHistoryExportStatus(false)
        }
    }

    /**
     * 导出原始数据excel
     */
    @SuppressLint("DefaultLocale")
    suspend fun exportSourceDataToExcel(directoryUri: Uri, context: MainActivity) {
        try {
            // 定义开始导出状态
            setHistoryExportStatus(true)

            val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
            val documentFile = DocumentFile.fromTreeUri(context, directoryUri)
            val newFile = documentFile?.createFile(
                "",
                "methane_source_data_${dateFormat.format(exportHistory.createTime ?: Date())}.xlsx"
            )
            newFile?.let {
                context.contentResolver.openOutputStream(it.uri)?.use { out ->
                    // 是否英文
                    val isEn =
                        ConfigConstant.systemLanguage?.language != Locale.SIMPLIFIED_CHINESE.language
                    val templateInputStream: InputStream =
                        if (!isEn)
                            context.assets.open("methane_source_data_template_v3.xlsx")
                        else
                            context.assets.open("methane_source_data_template_v3_en.xlsx")
                    // 定义进度值
                    setHistoryExportProgress(5)
                    // 导出数据整理
                    templateInputStream.use { fis ->
                        val workbook = XSSFWorkbook(fis)
                        val sheet = workbook.getSheetAt(0)

                        // 占位循环
                        var listPlaceHolderRow: Row? = null
                        sheet.forEach { row ->
                            row.forEach { cell ->
                                var cellStringValue = cell.stringCellValue
                                if (cellStringValue.contains("{sourceData.")) {
                                    listPlaceHolderRow = row
                                }
                            }
                        }
                        setHistoryExportProgress(20)

                        val allSize = exportHistoryDataList.size

                        val allMediaFiles = withContext(Dispatchers.IO) {
                            pullAllMediaWithComponentIndex()
                        }

                        // 查询出关联航线数据
                        val waypointList = exportHistory.versionKey?.let { version ->
                            flightRepository.waypointRecordList(listOf(version));
                        } ?: listOf()
                        listPlaceHolderRow?.let { placeHolderRow ->
                            val rowCellList: MutableList<String> = mutableListOf()
                            placeHolderRow.forEach { c ->
                                rowCellList.add(c.stringCellValue)
                            }
                            var rowIndex = placeHolderRow.rowNum

                            sheet.removeRow(placeHolderRow)
                            exportHistoryDataList.forEachIndexed { key, obj ->
                                if (_isExportCancelled.get()) {
                                    return@use
                                }
                                val objMap = defineSourceDataMap(obj, allMediaFiles, waypointList)

                                val addRow = sheet.createRow(rowIndex++)
                                var cellIndex = 0
                                rowCellList.forEach { cellString ->
                                    var cellKey = cellString
//                                    cellKey = cellKey.replace("{alarmData.","",true).replace("}","")
                                    val addCell = addRow.createCell(cellIndex)
                                    val cellValue = objMap.get(cellKey)
                                    if (cellValue is File) {
                                        addCell.setCellValue("")
                                        FileInputStream(cellValue)?.let { fi ->
                                            val bytes = fi.readBytes()
                                            val pictureIdx = workbook.addPicture(
                                                bytes,
                                                Workbook.PICTURE_TYPE_PNG
                                            )
                                            val drawing =
                                                sheet.createDrawingPatriarch() as XSSFDrawing
                                            val helper = workbook.creationHelper
                                            val anchor =
                                                helper.createClientAnchor() as XSSFClientAnchor
                                            anchor.setCol1(addCell.columnIndex)
                                            anchor.setCol2(addCell.columnIndex + 1)
                                            anchor.row1 = addCell.rowIndex
                                            anchor.row2 = addCell.rowIndex + 1
                                            drawing.createPicture(anchor, pictureIdx)
                                        }
                                    } else {
                                        addCell.setCellValue(cellValue?.toString() ?: "")
                                    }

                                    cellIndex++
                                }
                                setHistoryExportProgress((key.toDouble() / allSize * 80).toInt() + 20)
                            }

                        }

                        workbook.write(out)
                        workbook.close()
                    }


                    setHistoryExportProgress(100)

                    out.flush()
                }
            }
        } catch (e: IOException) {
            AppLog.e("PayloadInfoVm", "exportSourceDataToExcel error", e)
        } finally {
            // 定义导出完成状态
            Thread.sleep(500)
            setHistoryExportStatus(false)
        }
    }

    fun cutMapSnap(context: MainActivity): File? {
        // 截取地图
        val mapSnapDeferred = CoroutineScope(Dispatchers.Main).async {
            mapSnap(context)
        }

        return runBlocking {
            mapSnapDeferred.await()
        }
    }

    fun defineExportFillMap(
        exportHistory: LocalMetharenHistoryDO, userInfo: UserLoginDO?,
        mapSnap: File?, exportHistoryDataList: List<LocalMetharenDO>,
        waypointList: List<WaypointRecordDO>,
        methaneLineSnap: File? = null
    ): MutableMap<String, Any> {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        val reportDateFormat = SimpleDateFormat("MMMM d, yyyy", Locale.ENGLISH)

        // 获得飞行时间
        val durationTime = if (exportHistory.updateTime == null || exportHistory.createTime == null)
            0
        else (exportHistory.updateTime!!.time - exportHistory.createTime!!.time) / 1000
        val durationHour = durationTime / 3600
        val durationMinute = durationTime % 3600 / 60
        val durationSecond = durationTime % 60
        var timeStr =
            (if (durationHour > 0) String.format(Locale.US, "%02d", durationHour) + "h" else "") +
                    (if (durationMinute > 0) String.format(
                        Locale.US,
                        "%02d",
                        durationMinute
                    ) + "m" else "") +
                    (if (durationSecond > 0) String.format(
                        Locale.US,
                        "%02d",
                        durationSecond
                    ) + "s" else "")

        val fillMap: MutableMap<String, Any> = mutableMapOf()
        val exportDataId = userInfo?.dataId ?: exportHistory.dataId ?: "--"
        fillMap.put("userId", exportDataId);
        fillMap.put("dataId", exportDataId);
        fillMap.put("sn", userInfo?.thirdSn ?: "--");
        fillMap.put("flyTime", timeStr);
        fillMap.put("waypoint", waypointList.map {
            if (it.waypointName.isNullOrBlank()) it.waypointKey else it.waypointName
        }.distinct().joinToString(","))
        fillMap.put(
            "flyStartDatetime",
            exportHistory.createTime?.let { it1 -> dateFormat.format(it1) } ?: "");
        fillMap.put(
            "flyEndDatetime",
            exportHistory.updateTime?.let { it1 -> dateFormat.format(it1) } ?: "");
        fillMap.put(
            "reportDate",
            exportHistory.createTime?.let { it1 -> reportDateFormat.format(it1) } ?: "");
        fillMap.put("reportNum", reportNumForCurrentDay(exportHistory, listOf()));
        fillMap.put("deviceUavType", defineDeviceUavType());
        fillMap.put(
            "devicePayloadType",
            payloadRepository.ch4Payload()?.productName?.takeIf { it.isNotBlank() } ?: "BL-CH4"
        );
        fillMap.put("deviceTechnique", "TDLAS");
        fillMap.put(
            "maxMethane",
            BigDecimal(exportHistoryDataList.mapNotNull { it.ch4?.toDouble() }.maxOrNull() ?: 0.0)
                .setScale(2, RoundingMode.HALF_UP)
        );
        if (mapSnap != null) {
            fillMap.put("waylineImage", mapSnap)
        }
        if (methaneLineSnap != null) {
            fillMap.put("methaneLineImage", methaneLineSnap)
        }

        //计算区域数量、告警区域数量
        val allAreaMap: MutableSet<String> = mutableSetOf()
        val allAlarmMap: MutableSet<String> = mutableSetOf()
        var allDistanceMeter: Int = 0
        var startPosition: DJILatLng? = null
        var beforePosition: DJILatLng? = null
        exportHistoryDataList.forEach { oneData ->
            if (oneData.lat == null || oneData.lon == null || oneData.lat == 0.0 || oneData.lon == 0.0) {
                return@forEach
            }
            var uniqKey: String? = null
            if (startPosition == null) {
                startPosition = DJILatLng(oneData.lat!!, oneData.lon!!)
                beforePosition = startPosition
                uniqKey = "${oneData.lat!!},${oneData.lon!!}"
            } else {
                // 计算中心点距离，判断是否是新的数据点
                var currentPosition =
                    GeoLngLatDTO(oneData.lon!!.toDouble(), oneData.lat!!.toDouble())
                val oneDistance = GeoUtils.distanceMeter(
                    GeoLngLatDTO(beforePosition!!.longitude, beforePosition!!.latitude),
                    currentPosition
                )
                allDistanceMeter += oneDistance
                beforePosition = DJILatLng(oneData.lat!!, oneData.lon!!)

                val newCenterPosition = GeoUtils.computeCenterGeo(
                    GeoLngLatDTO(startPosition!!.longitude, startPosition!!.latitude),
                    GeoLngLatDTO(oneData.lon!!.toDouble(), oneData.lat!!.toDouble()),
                    MapUtils.getDataBlockWidth()
                )
                uniqKey = "${newCenterPosition.lat},${newCenterPosition.lng}"
            }
            allAreaMap.add(uniqKey)
            if (oneData.isAlarm == true) {
                allAlarmMap.add(uniqKey)
            }
        }
        fillMap.put(
            "areaSizeDesc", "${MapUtils.getDataBlockWidth()}m*${MapUtils.getDataBlockWidth()}m(${
                Math.pow(
                    MapUtils.getDataBlockWidth().toDouble(),
                    2.0
                ).toInt()
            }㎡)"
        );
        fillMap.put("areaNum", allAreaMap.size);
        fillMap.put(
            "area",
            allAreaMap.size * Math.pow(MapUtils.getDataBlockWidth().toDouble(), 2.0).toInt()
        );
        //飞行距离传的是米，换算成公里

        fillMap.put(
            "flyDistance",
            BigDecimal(allDistanceMeter).divide(BigDecimal(1000), 3, RoundingMode.HALF_UP)
        );
        fillMap.put("alarmAreaNum", allAlarmMap.size);
        fillMap.put("alarmRecordNum", exportHistory.alarmNum ?: 0);

        return fillMap
    }

    suspend fun pullAllMediaWithComponentIndex(): Map<ComponentIndexType, List<MediaFile>> {
        val result: MutableMap<ComponentIndexType, List<MediaFile>> = mutableMapOf()
        // 如果mop通道连接并且不可靠传输，返回空对象数据
        if (messageRetryService.pipelinIsUnreliable()) {
            return result
        }

        // 获得所有视频流
        payloadRepository.payloadMap.value.filter { it.value.isCamera == true }.forEach { it ->
            val allMediaFiles = mutableListOf<MediaFile>()

            var pullSuccess = false

            try {
                MediaManager.getInstance().setMediaFileDataSource(
                    MediaFileListDataSource.Builder().setIndexType(it.key).build()
                )
                val doneSignal = CompletableDeferred<Unit>()
                val pullParam = PullMediaFileListParam.Builder()
                pullParam.filter(MediaFileFilter.ALL)
                MediaManager.getInstance().pullMediaFileListFromCamera(
                    pullParam.build(),
                    object : CompletionCallback {
                        override fun onSuccess() {
                           AppLog.d("PayloadInfoVM", "pull medialistfromcamera success")
                            // 拉取媒体文件成功
                            allMediaFiles.addAll(MediaManager.getInstance().mediaFileListData.data)
                            pullSuccess = true
                            doneSignal.complete(Unit)
                        }

                        override fun onFailure(p0: IDJIError) {
                           AppLog.d("PayloadInfoVM", "pull medialistfromcamera failure $p0")

                            // 拉取媒体文件失败
                            pullSuccess = false
                            doneSignal.complete(Unit)
                        }
                    })
                doneSignal.await()
            } catch (e: Exception) {
            }
            if (pullSuccess) {
                result.put(it.key, allMediaFiles)
            }
        }

        return result
    }

    suspend fun defineAlarmData(
        context: MainActivity,
        exportHistoryDataList: List<LocalMetharenDO>,
        progressComputeBase: Int,
        prepareAlarmRow: (MethaneAlarmExportDTO, LocalMetharenDO) -> Unit = { row, sample ->
            row.wind = exportAlarmWind(sample)
        }
    ): MutableList<MethaneAlarmExportDTO> {
        val alarmDatas: MutableList<MethaneAlarmExportDTO> = mutableListOf()

        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())

        // 拉取负载所有媒体文件，传入循环
        val allMediaFiles = withContext(Dispatchers.IO) {
            pullAllMediaWithComponentIndex()
        }
        var oneAlarmIndex = 1
        // 计算进度
        val dataSize = exportHistoryDataList.size.toDouble()
        var currentKey = 0
        val initProgressValue = _historyExportProgress.value ?: 0
        exportHistoryDataList.forEach { oneData ->
            if (_isExportCancelled.get()) {
                throw CancellationException("export cancel")
            }
            currentKey++
            // 计算进度
            setHistoryExportProgress(initProgressValue + (currentKey / dataSize * progressComputeBase).toInt())
            if (oneData.isAlarm != true) {
                return@forEach
            }
            val outData = MethaneAlarmExportDTO(
                String.format(Locale.US, "A%02d", oneAlarmIndex),
                dateFormat.format(oneData.createTime),
                oneData.ch4?.toDouble() ?: 0.0,
                oneData.cd?.toDouble() ?: 0.0,
                oneData.alt ?: 0.0,
                oneData.gpsAlt ?: 0.0,
                if (oneData.alarmPositionSource == Ch4PayloadJsonDTO.UNAVAILABLE_POSITION) "—"
                else if (methaneUseRealPosition.value == true) "${oneData.realLat},${oneData.realLon}" else "${oneData.lat},${oneData.lon}",
                "",
                null
            )
            prepareAlarmRow(outData, oneData)
            if (oneData.sourceFile?.isNotEmpty() == true) {
                // 从媒体库拉取文件，并返回文件路径
                var oneMediaFile = pullMediaFromPayload(
                    thumbPicture(oneData.sourceFile!!.get(0)),
                    context,
                    allMediaFiles,
                    ComponentIndexType.valueOf(
                        oneData.payloadIndex ?: ComponentIndexType.LEFT_OR_MAIN.name
                    )
                )
                // 如果拉取缩略图失败，则还是拉取原图
                if (oneMediaFile == null) {
                    pullMediaFromPayload(
                        oneData.sourceFile!!.get(0),
                        context,
                        allMediaFiles,
                        ComponentIndexType.valueOf(
                            oneData.payloadIndex ?: ComponentIndexType.LEFT_OR_MAIN.name
                        )
                    )
                }
                AppLog.d(TAG, "pullMediaFileResult $oneAlarmIndex ${oneData.orderId} ${oneData.sourceFile} ${oneMediaFile?.length
                    ()}")
                outData.image = oneMediaFile?.let { it1 ->
                    handleMediaFileAddMethane(
                        it1, oneData, context
                    )
                }
            }
            alarmDatas.add(outData)
            oneAlarmIndex++
        }
        return alarmDatas
    }

    fun thumbPicture(sourceFile:String):String{
        return "thumb_"+sourceFile;
    }

    private fun assetExists(context: MainActivity, assetName: String): Boolean {
        return try {
            context.assets.open(assetName).close()
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun methaneWordTemplateName(context: MainActivity, isEn: Boolean): String {
        if (!isEn) {
            return "BLV_Methane_Report_v1.docx"
        }
        return listOf(
            "BLV_Methane_Report_v1_en.docx",
            "BLV_Methane Report_v1_en.docx"
        ).firstOrNull { assetExists(context, it) } ?: "BLV_Methane_Report_v1.docx"
    }

    private fun defineDeviceUavType(): String {
        val keyProductType = try {
            KeyManager.getInstance().getValue(KeyTools.createKey(ProductKey.KeyProductType))
        } catch (e: Exception) {
            null
        }
        val productType = keyProductType ?: flightRepository.productType.value
        val rcType = msdkRepository.rcType.value
        return when (productType) {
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
            else -> productType.name.replace("_", " ")
        }
    }

    private suspend fun generateMethaneLineChartSnap(
        context: MainActivity,
        historyDataList: List<LocalMetharenDO>
    ): File? = withContext(Dispatchers.Main) {
        try {
            val validData = historyDataList.filter { it.ch4 != null && it.cd != null }
            if (validData.isEmpty()) {
                return@withContext null
            }
            val startTimestamp = validData.first().createTime.time / 1000
            val ch4Entries = validData.map {
                Entry(
                    (it.createTime.time / 1000 - startTimestamp).toFloat(),
                    it.ch4 ?: 0f,
                    it.createTime.time
                )
            }
            val cdEntries = validData.map {
                Entry(
                    (it.createTime.time / 1000 - startTimestamp).toFloat(),
                    it.cd ?: 0f,
                    it.createTime.time
                )
            }
            val ch4DataSet = LineDataSet(ch4Entries, context.getString(R.string.charCh4)).apply {
                color = Color.parseColor("#f46d53")
                valueTextSize = 0f
                circleRadius = 1f
                setCircleColor(Color.parseColor("#66ffffff"))
                setDrawCircleHole(false)
                setDrawCircles(false)
                lineWidth = 1.5f
            }
            val cdDataSet = LineDataSet(cdEntries, context.getString(R.string.charCd)).apply {
                color = Color.parseColor("#62d9ab")
                valueTextSize = 0f
                circleRadius = 1f
                setCircleColor(Color.parseColor("#66ffffff"))
                setDrawCircleHole(false)
                setDrawCircles(false)
                lineWidth = 1.5f
            }
            val chartWidth = 900
            val chartHeight = 500
            val chart = LineChart(context).apply {
                setBackgroundColor(Color.parseColor("#ff1b1d21"))
                legend.isEnabled = false
                legend.textColor = Color.WHITE
                description = null
                xAxis.isEnabled = true
                xAxis.position = XAxis.XAxisPosition.BOTTOM
                xAxis.setDrawGridLines(false)
                xAxis.textColor = Color.WHITE
                xAxis.valueFormatter = object : ValueFormatter() {
                    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                    override fun getFormattedValue(value: Float): String {
                        return timeFormat.format(Date((value.toLong() + startTimestamp) * 1000))
                    }
                }
                xAxis.setLabelCount(6, true)
                axisRight.isEnabled = false
                axisLeft.textColor = Color.WHITE
                axisLeft.axisMinimum = 0f
                data = LineData(ch4DataSet, cdDataSet)
                setPinchZoom(false)
                isDoubleTapToZoomEnabled = false
                notifyDataSetChanged()
                measure(
                    View.MeasureSpec.makeMeasureSpec(chartWidth, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(chartHeight, View.MeasureSpec.EXACTLY)
                )
                layout(0, 0, chartWidth, chartHeight)
            }
            val bitmap = Bitmap.createBitmap(chartWidth, chartHeight, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.parseColor("#ff1b1d21"))
            chart.draw(canvas)
            val chartFile = generateFile(context, "png")
            FileOutputStream(chartFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.flush()
            }
            bitmap.recycle()
            chartFile
        } catch (e: Exception) {
            AppLog.e("PayloadInfoVm", "generate methane line chart snapshot error", e)
            null
        }
    }

    private fun reportNumForCurrentDay(
        currentHistory: LocalMetharenHistoryDO,
        allHistories: List<LocalMetharenHistoryDO>
    ): String {
        val reportDateFormat = SimpleDateFormat("yyyyMMdd", Locale.US)
        val currentCreateTime = currentHistory.createTime ?: Date()
        val reportDay = reportDateFormat.format(currentCreateTime)
        val serial = allHistories.count { oneHistory ->
            val createTime = oneHistory.createTime ?: return@count false
            oneHistory.versionKey != currentHistory.versionKey
                    && reportDateFormat.format(createTime) == reportDay
                    && createTime.before(currentCreateTime)
        } + 1
        return "BLV-$reportDay-${String.format(Locale.US, "%03d", serial)}"
    }

    private fun exportAlarmWind(oneData: LocalMetharenDO): String {
        val windSpeed = oneData.windSpeed ?: return ""
        return BigDecimal(windSpeed).setScale(2, RoundingMode.HALF_UP).toPlainString()
    }

    private fun isWordTextValue(value: Any?): Boolean {
        return value is String || value is Number
    }

    private fun wordPictureType(file: File): Int {
        return if (file.extension.equals("png", true)) {
            XWPFDocument.PICTURE_TYPE_PNG
        } else {
            XWPFDocument.PICTURE_TYPE_JPEG
        }
    }

    private fun clearParagraphText(paragraph: XWPFParagraph) {
        paragraph.runs.forEach { oneRun ->
            oneRun.setText("", 0)
        }
    }

    private fun clearCellParagraphs(cell: XWPFTableCell) {
        while (cell.paragraphs.isNotEmpty()) {
            cell.removeParagraph(0)
        }
    }

    private fun setCellTextWithTemplateStyle(
        addCell: XWPFTableCell,
        templateCell: XWPFTableCell,
        text: String
    ) {
        val templateParagraph = templateCell.paragraphs.firstOrNull()
        val templateRun = templateParagraph?.runs?.firstOrNull()
        val templateParagraphProperties = templateParagraph?.ctp?.pPr?.copy() as? CTPPr
        val templateRunProperties = templateRun?.ctr?.rPr?.copy() as? CTRPr
        clearCellParagraphs(addCell)

        val paragraph = addCell.addParagraph()
        templateParagraphProperties?.let {
            paragraph.ctp.pPr = it
        }

        val run = paragraph.createRun()
        templateRunProperties?.let {
            run.ctr.rPr = it
        }
        run.setText(text)
    }

    private fun fillParagraphImage(
        document: XWPFDocument,
        fillMap: Map<String, Any>,
        imageKey: String,
        width: Double,
        height: Double
    ) {
        document.paragraphs.forEach { oneParagraph ->
            val placeholder = "{$imageKey}"
            if (!oneParagraph.text.contains(placeholder, true)) {
                return@forEach
            }
            clearParagraphText(oneParagraph)
            val imageFile = fillMap[imageKey] as? File ?: return@forEach
            FileInputStream(imageFile).use { fis ->
                oneParagraph.createRun().addPicture(
                    fis,
                    wordPictureType(imageFile),
                    imageFile.name,
                    Units.toEMU(width),
                    Units.toEMU(height)
                )
            }
        }
    }

    private fun fillParagraphText(document: XWPFDocument, fillMap: Map<String, Any>) {
        document.paragraphs.forEach { oneParagraph ->
            val text = oneParagraph.text
            if (text.isBlank()) {
                return@forEach
            }

            var replaceText = text
            var replaced = false
            fillMap.forEach { (key, value) ->
                if (!isWordTextValue(value)) {
                    return@forEach
                }
                val placeholder = "{$key}"
                if (replaceText.contains(placeholder, true)) {
                    replaceText = replaceText.replace(placeholder, value.toString(), true)
                    replaced = true
                }
            }
            if (replaced) {
                clearParagraphText(oneParagraph)
                oneParagraph.createRun().setText(replaceText)
            }
        }
    }

    private fun nextWordAlarmPage(document: XWPFDocument, previous: XWPFTable): XWPFTable {
        // Insert before the landscape section ends, so the next report section keeps its layout.
        val next = previous.ctTbl.newCursor().use { cursor ->
            cursor.toEndToken()
            cursor.toNextToken()
            document.insertNewTbl(cursor)
        }
        next.ctTbl.newCursor().use { cursor ->
            document.insertNewParagraph(cursor).apply {
                isPageBreak = true
                spacingBefore = 0
                spacingAfter = 0
                setSpacingBetween(1.0, LineSpacingRule.EXACT)
            }
        }
        next.ctTbl.tblPr = previous.ctTbl.tblPr
        next.ctTbl.tblGrid = previous.ctTbl.tblGrid
        next.removeRow(0)
        next.addRow(XWPFTableRow(previous.getRow(0).ctRow.copy() as CTRow, next))
        return next
    }

    private fun fillWordTables(
        document: XWPFDocument,
        fillMap: Map<String, Any>,
        alarmDatas: List<MethaneAlarmExportDTO>,
        metricsBySerial: Map<String, HistoryMethaneMetrics>
    ) {
        document.tables.toList().forEach { oneTable ->
            val templateRowIndex = oneTable.rows.indexOfFirst { row ->
                row.tableCells.any { oneCell -> oneCell.text.contains("{alarmData.", true) }
            }

            if (templateRowIndex >= 0) {
                val templateRow = oneTable.getRow(templateRowIndex)
                var pageTable = oneTable
                alarmDatas.forEachIndexed { index, oneAlarmData ->
                    if (index > 0 && index % WORD_ALARMS_PER_PAGE == 0) {
                        pageTable = nextWordAlarmPage(document, pageTable)
                    }
                    val metrics = metricsBySerial.getValue(oneAlarmData.serial)
                    val objMap = methaneAlarmExportValueMap(oneAlarmData) + mapOf(
                        "windDirection" to metrics.windDirection,
                        "flowRateGph" to metrics.flowRateGph
                    )

                    val newRow = pageTable.createRow()
                    templateRow.ctRow.trPr?.let {
                        newRow.ctRow.trPr = it
                    }
                    templateRow.tableCells.forEachIndexed { cellIndex, templateCell ->
                        val addCell = newRow.getCell(cellIndex)
                        templateCell.ctTc.tcPr?.let {
                            addCell.ctTc.tcPr = it
                        }
                        val cellKey = templateCell.text
                            .replace("{alarmData.", "", true)
                            .replace("}", "")
                        when (val cellValue = objMap[cellKey]) {
                            is File -> {
                                clearCellParagraphs(addCell)
                                val paragraph = addCell.addParagraph()
                                paragraph.setSpacingAfter(0)
                                paragraph.setSpacingBefore(0)
                                FileInputStream(cellValue).use { fis ->
                                    paragraph.createRun().addPicture(
                                        fis,
                                        wordPictureType(cellValue),
                                        cellValue.name,
                                        Units.toEMU(99.0),
                                        Units.toEMU(66.0)
                                    )
                                }
                                cellValue.delete()
                            }
                            else -> setCellTextWithTemplateStyle(
                                addCell,
                                templateCell,
                                cellValue?.toString() ?: ""
                            )
                        }
                    }
                }
                oneTable.removeRow(templateRowIndex)
                return@forEach
            }

            oneTable.rows.forEach { oneRow ->
                oneRow.tableCells.forEach { oneCell ->
                    var cellText = oneCell.text
                    var replacedText = false
                    var imageFile: File? = null

                    fillMap.forEach { (key, value) ->
                        val placeholder = "{$key}"
                        if (!cellText.contains(placeholder, true)) {
                            return@forEach
                        }
                        if (isWordTextValue(value)) {
                            cellText = cellText.replace(placeholder, value.toString(), true)
                            replacedText = true
                        } else if (value is File) {
                            imageFile = value
                        }
                    }

                    if (imageFile != null) {
                        clearCellParagraphs(oneCell)
                        FileInputStream(imageFile!!).use { fis ->
                            oneCell.addParagraph().createRun().addPicture(
                                fis,
                                wordPictureType(imageFile!!),
                                imageFile!!.name,
                                Units.toEMU(240.0),
                                Units.toEMU(180.0)
                            )
                        }
                    } else if (replacedText) {
                        setCellTextWithTemplateStyle(oneCell, oneCell, cellText)
                    }
                }
            }
        }
    }

    private fun methaneAlarmExportValueMap(oneAlarmData: MethaneAlarmExportDTO): Map<String, Any?> {
        return mapOf(
            "serial" to oneAlarmData.serial,
            "datetime" to oneAlarmData.datetime,
            "ch4" to oneAlarmData.ch4,
            "cd" to oneAlarmData.cd,
            "alt" to oneAlarmData.alt,
            "height" to oneAlarmData.height,
            "location" to oneAlarmData.location,
            "wind" to oneAlarmData.wind,
            "image" to oneAlarmData.image,
        )
    }

    private fun cleanWordTempFiles(fillMap: Map<String, Any>) {
        fillMap.values.filterIsInstance<File>().distinctBy { it.absolutePath }.forEach { oneFile ->
            oneFile.delete()
        }
    }

    /**
     * 导出word报告
     */
    @SuppressLint("DefaultLocale")
    suspend fun exportToWord(directoryUri: Uri, context: MainActivity) {
        try {
            // 定义开始导出状态
            setHistoryExportStatus(true)

            val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
            val outputBytes = ByteArrayOutputStream()
            // 是否英文
            val isEn =
                ConfigConstant.systemLanguage?.language != Locale.SIMPLIFIED_CHINESE.language
            val templateName = methaneWordTemplateName(context, isEn)
            val templateInputStream: InputStream = context.assets.open(templateName)
            // 定义进度值
            setHistoryExportProgress(5)
//                    // 导出数据整理
            templateInputStream.use { fis ->
                val document = XWPFDocument(fis)
                // 截取地图
                val mapSnap = cutMapSnap(context)
                val methaneLineSnap = generateMethaneLineChartSnap(context, exportHistoryDataList)
                setHistoryExportProgress(15)

                // 查询出关联航线数据
                val waypointList = exportHistory.versionKey?.let { version ->
                    flightRepository.waypointRecordList(listOf(version));
                } ?: listOf()
                val fillMap = defineExportFillMap(
                    exportHistory, ConfigConstant.userInfo, mapSnap,
                    exportHistoryDataList, waypointList, methaneLineSnap
                )
                fillMap["reportNum"] = reportNumForCurrentDay(
                    exportHistory,
                    loadMoreHistoryLocal(1, 20000)
                )
                setHistoryExportProgress(40)

                val reportConfiguration = Configuration(context.resources.configuration).apply {
                    setLocale(if (isEn) Locale.ENGLISH else Locale.SIMPLIFIED_CHINESE)
                }
                val reportResources = context.createConfigurationContext(reportConfiguration).resources
                val metricsBySerial = mutableMapOf<String, HistoryMethaneMetrics>()
                val alarmDatas = defineAlarmData(context, exportHistoryDataList, 50) { row, sample ->
                    row.wind = if (sample.windSpeed?.isFinite() == false) "" else exportAlarmWind(sample)
                    metricsBySerial[row.serial] = sample.historyMetrics(reportResources)
                }
                fillParagraphImage(document, fillMap, "waylineImage", 450.0, 250.0)
                fillParagraphImage(document, fillMap, "methaneLineImage", 450.0, 250.0)
                fillParagraphText(document, fillMap)
                fillWordTables(document, fillMap, alarmDatas, metricsBySerial)
                setHistoryExportProgress(95)

                document.write(outputBytes)
                document.close()
                cleanWordTempFiles(fillMap)
            }

            val documentFile = DocumentFile.fromTreeUri(context, directoryUri)
            val newFile = documentFile?.createFile(
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "methane_export_${dateFormat.format(exportHistory.createTime ?: Date())}.docx"
            )
            newFile?.let {
                context.contentResolver.openOutputStream(it.uri)?.use { out ->
                    outputBytes.writeTo(out)
                    out.flush()
                }
            }
            setHistoryExportProgress(100)
        } catch (e: IOException) {
            AppLog.e("PayloadInfoVm", "exportSourceDataToExcel error", e)
        } finally {
            // 定义导出完成状态
            Thread.sleep(500)
            setHistoryExportStatus(false)
        }
    }

    /**
     * 导出pdf报告
     */
    @SuppressLint("DefaultLocale")
    suspend fun exportToExcel(directoryUri: Uri, context: MainActivity) {
        try {
            // 定义开始导出状态
            setHistoryExportStatus(true)

            val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
            val documentFile = DocumentFile.fromTreeUri(context, directoryUri)
            val newFile = documentFile?.createFile(
                "",
                "methane_export_${dateFormat.format(exportHistory.createTime ?: Date())}.xlsx"
            )
            newFile?.let {
                context.contentResolver.openOutputStream(it.uri)?.use { out ->

                    // 是否英文
                    val isEn =
                        ConfigConstant.systemLanguage?.language != Locale.SIMPLIFIED_CHINESE.language
                    val templateInputStream: InputStream =
                        if (!isEn)
                            context.assets.open("methane_export_template.xlsx")
                        else
                            context.assets.open("methane_export_template_en.xlsx")

                    setHistoryExportProgress(5)
                    // 开始获取数据，并写入excel模板
                    // 截取地图
                    val mapSnap = cutMapSnap(context)
                    setHistoryExportProgress(20)

                    if (_isExportCancelled.get()) {
                        return@use
                    }
                    // 查询出关联航线数据
                    val waypointList = exportHistory.versionKey?.let { version ->
                        flightRepository.waypointRecordList(listOf(version));
                    } ?: listOf()

                    val fillMap = defineExportFillMap(
                        exportHistory, ConfigConstant.userInfo, mapSnap,
                        exportHistoryDataList,
                        waypointList
                    )
                    setHistoryExportProgress(30)

                    val alarmDatas = defineAlarmData(context, exportHistoryDataList, 60)
                    setHistoryExportProgress(90)
                    templateInputStream.use { fis ->
                        val workbook = XSSFWorkbook(fis)
                        val sheet = workbook.getSheetAt(0)

                        // 占位循环
                        var listPlaceHolderRow: Row? = null
                        sheet.forEach { row ->
                            row.forEach { cell ->
                                var cellStringValue = cell.stringCellValue
                                if (cellStringValue.contains("alarmData.")) {
                                    listPlaceHolderRow = row
                                }
                                var cellReplaceType: String? = null
                                var cellReplaceFile: File? = null
                                fillMap.forEach { (key, value) ->
                                    val cellKey = "{${key}}"
                                    if (cellStringValue.contains(cellKey, true)) {
                                        if (value is String || value is Double || value is Int || value is BigDecimal) {
                                            AppLog.i(
                                                "payloadInfoVM",
                                                "cell $cell ${cellStringValue} $value $cellKey"
                                            )
                                            cellStringValue = cellStringValue.replace(
                                                cellKey,
                                                value.toString(),
                                                ignoreCase = true
                                            )
                                            cellReplaceType = "string"
                                        } else if (value is File) {
                                            cellReplaceType = "file"
                                            cellReplaceFile = value
                                        }
                                    }
                                }
                                if (cellReplaceType == "string") {
                                    AppLog.i("payloadInfoVM", "set cell $cell ${cellStringValue}")
                                    cell.setCellValue(cellStringValue)
                                } else if (cellReplaceType == "file") {
                                    cell.setCellValue("")
                                    cellReplaceFile?.let { fi ->
                                        val bytes = fi.readBytes()
                                        val pictureIdx =
                                            workbook.addPicture(bytes, Workbook.PICTURE_TYPE_PNG)
                                        val drawing = sheet.createDrawingPatriarch() as XSSFDrawing
                                        val helper = workbook.creationHelper
                                        val anchor = helper.createClientAnchor() as XSSFClientAnchor
                                        anchor.setCol1(cell.columnIndex)
                                        anchor.setCol2(cell.columnIndex + 8)
                                        anchor.row1 = cell.rowIndex
                                        anchor.row2 = cell.rowIndex + 1
                                        drawing.createPicture(anchor, pictureIdx)
                                        fi.delete()
                                    }
                                }
                            }
                        }
                        setHistoryExportProgress(95)
                        listPlaceHolderRow?.let { placeHolderRow ->
                            val rowCellList: MutableList<String> = mutableListOf()
                            placeHolderRow.forEach { c ->
                                rowCellList.add(c.stringCellValue)
                            }
                            var rowIndex = placeHolderRow.rowNum

                            sheet.removeRow(placeHolderRow)
                            alarmDatas.forEachIndexed { key, obj ->
                                val objMap = methaneAlarmExportValueMap(obj)

                                val addRow = sheet.createRow(rowIndex++)
                                var cellIndex = 0
                                rowCellList.forEach { cellString ->
                                    var cellKey = cellString
                                    cellKey =
                                        cellKey.replace("{alarmData.", "", true).replace("}", "")
                                    val addCell = addRow.createCell(cellIndex)
                                    val cellValue = objMap.get(cellKey)
                                    if (cellValue is File) {
                                        addCell.setCellValue("")
                                        FileInputStream(cellValue)?.let { fi ->
                                            val bytes = fi.readBytes()
                                            val pictureIdx = workbook.addPicture(
                                                bytes,
                                                Workbook.PICTURE_TYPE_PNG
                                            )
                                            val drawing =
                                                sheet.createDrawingPatriarch() as XSSFDrawing
                                            val helper = workbook.creationHelper
                                            val anchor =
                                                helper.createClientAnchor() as XSSFClientAnchor
                                            anchor.setCol1(addCell.columnIndex)
                                            anchor.setCol2(addCell.columnIndex + 1)
                                            anchor.row1 = addCell.rowIndex
                                            anchor.row2 = addCell.rowIndex + 1
                                            drawing.createPicture(anchor, pictureIdx)
                                            addRow.heightInPoints = 100.0f
                                        }
                                        cellValue.delete()
                                    } else {
                                        addCell.setCellValue(cellValue?.toString() ?: "")
                                    }

                                    cellIndex++
                                }
                            }

                        }


                        workbook.write(out)
                        workbook.close()
                    }
                    setHistoryExportProgress(100)

                    out.flush()
                } ?: run {
                    AppLog.i("PayloadInfoVm", "export ch4 data failure ${it}")
                }
            }

        } catch (e: IOException) {
            AppLog.e("PayloadInfoVm", "export ch4 data errror", e)
        } finally {
            // 定义导出完成状态
            Thread.sleep(500)
            setHistoryExportStatus(false)
        }
    }

    /**
     * 处理照片文件，增加水印
     */
    suspend fun handleMediaFileAddMethane(
        sourceMediaFile: File,
        localMetharenDO: LocalMetharenDO,
        context: MainActivity
    ): File? {
        val sourceBitmap = BitmapFactory.decodeFile(sourceMediaFile.absolutePath)
            .copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(sourceBitmap)
        val paint = Paint().apply {
            color = Color.WHITE
            textSize = 50f
            typeface = Typeface.DEFAULT_BOLD
            isAntiAlias = true
        }
        val x = 20f
        val y = 20f + paint.textSize
        val watermarkText = "concentration:${localMetharenDO.ch4}"
        canvas.drawText(watermarkText, x, y, paint)
        val waterMediaFile = generateFile(context, "history_ch4_watertext")
        withContext(Dispatchers.IO) {
            FileOutputStream(waterMediaFile).use { out ->
                sourceBitmap.compress(Bitmap.CompressFormat.JPEG, 100, out)
                out.flush()
            }
        }
        sourceMediaFile.delete()
        return waterMediaFile
    }

    /**
     * 此处只支持甲烷负载 mop通道拉取文件
     */
    suspend fun pullMediaFromMop(file: String, context: MainActivity): File? {
        AppLog.i("pullMediaFromMop", "尝试mop拉取文件")

        val fileData = messageRetryService.pullFileFromMop(file);
        if (fileData == null || fileData.isEmpty()) {
            return null;
        }
        AppLog.i("pullMediaFromMop", "mop拉取文件 $file ${fileData.size}")

        var mediaFile: File = generateFile(context, "jpg")
        // 3. 写入文件（use 自动关闭流）
        return try {
            FileOutputStream(mediaFile).use { output ->
                output.write(fileData)
                output.flush()
            }
            mediaFile  // 返回文件
        } catch (e: IOException) {
            AppLog.e("pullMediaFromMop", "写入文件失败: ${e.message}")
            null  // 写入失败返回 null
        }
    }

    /**
     * fileIndex: 可能是fileIndex  也可能是fileName
     */
    suspend fun pullMediaFromPayload(
        file: String,
        context: MainActivity,
        allMediaFiles: Map<ComponentIndexType, List<MediaFile>>,
        currentComponentIndexType: ComponentIndexType
    ): File? {
        try {
            // 文件列表空，且mop通道可用（不可靠传输）则去mop拉取文件
            if (allMediaFiles.isNullOrEmpty() && messageRetryService.pipelinIsUnreliable()) {
                return pullMediaFromMop(file, context)
            }

            val doneSignal = CompletableDeferred<File?>()

            var targetMediaFile: MediaFile? = null
            allMediaFiles.get(currentComponentIndexType)?.forEach { oneFile ->
                if (oneFile.fileIndex == file.toIntOrNull() || oneFile.fileName == file) {
                    targetMediaFile = oneFile
                }
            }
            if (targetMediaFile == null) {
                doneSignal.complete(null)
            } else {
                MediaManager.getInstance().setMediaFileDataSource(
                    MediaFileListDataSource.Builder().setIndexType(currentComponentIndexType)
                        .build()
                )
                var mediaFile: File? = null
                var mediaFileOut: OutputStream? = null
                targetMediaFile!!.pullOriginalMediaFileFromCamera(
                    0,
                    object : MediaFileDownloadListener {
                        override fun onStart() {
                            mediaFile = generateFile(context, "jpg")
                            mediaFile?.let {
                                mediaFileOut = FileOutputStream(it)
                            }
                        }

                        override fun onProgress(total: Long, current: Long) {
                        }

                        override fun onRealtimeDataUpdate(data: ByteArray?, position: Long) {
                            mediaFileOut?.write(data)
                        }

                        override fun onFinish() {
                            mediaFileOut?.close()
                            doneSignal.complete(mediaFile)
                        }

                        override fun onFailure(error: IDJIError?) {
                            doneSignal.complete(null)
                        }
                    })
            }
            return doneSignal.await()
        } catch (e: Exception) {
            return null
        }
    }

    suspend fun mapSnap(context: MainActivity): File? {
        val doneSignal = CompletableDeferred<File?>()
        MapUtils.getDjiMap()?.snapshot(object : MapScreenShotListener {
            override fun onMapScreenShot(bitmap: Bitmap?) {
//                AppLog.i("mapscreenShot", "test $bitmap")
                // 将图片保存到本地存储
                if (bitmap != null) {
                    doneSignal.complete(saveImage(bitmap, context))
                } else {
                    doneSignal.complete(null)
                }
            }
        }) ?: doneSignal.complete(null)

        return doneSignal.await()
    }

    fun generateFile(context: MainActivity, suffix: String): File {
        var tmpCh4HistoryImgDir =
            File(context.applicationContext.getExternalFilesDir(null), "history_ch4")
        if (!tmpCh4HistoryImgDir.exists()) {
            tmpCh4HistoryImgDir.mkdirs()
        }
        val oneImageName = UUID.randomUUID().toString() + ".${suffix}"
        return File(tmpCh4HistoryImgDir, oneImageName)
    }

    fun saveImage(bitmap: Bitmap, context: MainActivity): File? {
        val oneImage = generateFile(context, "png")
        try {
            FileOutputStream(oneImage)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            return oneImage
        } catch (e: IOException) {
            return null
        }
    }

    /**
     * 清除历史数据
     */
    suspend fun cleanHistory(history: LocalMetharenHistoryDO?) {
        payloadService.cleanHistory(history)
    }

    /**
     * 重新计算历史数据（通过过滤规则）
     */
    fun reComposeAlarmForMethane() {
        viewModelScope.launch(Dispatchers.IO) {
            // 查询所有历史数据
            val allHistory = loadMoreHistoryLocal(1, 20000)

            allHistory.forEach { oneHistory ->
                var alarmNum = 0
                // 循环查询所有历史数据的详细数据
                val allHistoryInfo =
                    loadMoreHistoryInfoLocal(oneHistory.versionKey!!, null, 1, 50000)
                allHistoryInfo.forEach { oneMethane ->
                    val sourceIsAlarm = oneMethane.isAlarm == true
                    val newOneMethane = payloadRepository.adjustDbData(oneMethane)
                    if (newOneMethane.isAlarm == true) {
                        alarmNum++
                    }
                    if (newOneMethane.isAlarm != sourceIsAlarm) {
                        //更新记录alarm值
                        payloadService.updateHistoryInfoAlarm(newOneMethane)
                    }
                }
                oneHistory.alarmNum = alarmNum
                payloadService.updateHistoryAlarmNum(oneHistory)
            }
        }


    }

//    /**
//     * 负载Channel消费者处理方法
//     */
//    private suspend fun handleChannelTask(payloadMsg: PayloadChannelMsgDTO) {
//       AppLog.d("PayloadChannel", "handle message $payloadMsg")
//        when (payloadMsg.msgType) {
//            PayloadChannelMsgDTO.PAYLOAD_MSG_TYPE_MEDIA -> {
//                handlePayloadMediaMsg(
//                    payloadMsg.msgContent as PayloadMediaMsgContentDTO,
//                    payloadMsg
//                )
//            }
////            PayloadChannelMsgDTO.PAYLOAD_MSG_TYPE_MEDIA_UPLOAD -> {
////                handlePayloadMediaUploadMsg(payloadMsg.msgContent as MessageRetryDO, payloadMsg)
////            }
//            else -> {}
//        }
//        // 处理后续逻辑（原：FlyMediaVm handlePayloadDataNewMediaFile)
//    }

//    /**
//     * 处理负载媒体文件上传消息
//     */
//    private suspend fun handlePayloadMediaUploadMsg(messageRetryDO: MessageRetryDO, payloadChannelMsg: PayloadChannelMsgDTO) {
//        // 此处的处理需要增加互斥锁，判断是否可以执行后续
//        viewModelScope.launch {
////           AppLog.d("handleMediaUploadState", "execute status $payloadChannelCanExecute $payloadChannelMsg")
//            payloadChannleMutex.withLock{
//                if (!payloadChannelCanExecute) {
////                   AppLog.d("handleMediaUploadState", "execute status 退出 $payloadChannelCanExecute $payloadChannelMsg")
//                    launch{
//                        delay(1000)
//                        productChannelMsg(payloadChannelMsg)
//                    }
//                    return@launch
//                }
//                payloadChannelCanExecute = false
//            }
////           AppLog.d("handleMediaUploadState", "execute status exec $payloadChannelCanExecute $payloadChannelMsg")
//
//            launch(Dispatchers.IO){
//
//                try{
//                    // 可以执行
//                    // 判断用户是否登录，如果没有登录则不触发上传
//                    if (ConfigConstant.dataId == null) {
//                        return@launch
//                    }
//                    // 处理文件上传,定义是否有待上传文件
//                   AppLog.d("handleMediaUpload", "start $payloadChannelMsg")
//                    val result = app.flyMediaVm.handleMediaUpload(messageRetryDO)
//                   AppLog.d("handleMediaUpload", "result $result")
//                    if(!result) {
//                        if (payloadChannelMsg.retryNum < 3) {
//                            payloadChannelMsg.retryNum++
//                            productChannelMsg(payloadChannelMsg)
//                        }
//                    }
//                    launch {
//                        delay(1000)
//                        val waitSyncData =  messageRetryService.waitSyncData(ConfigConstant.dataId)
//                       AppLog.d("handleMediaUpload", "waitSyncData $waitSyncData")
//                        // 定义判断需要显示上传按钮
//                        if (waitSyncData.isEmpty()) {
//                            app.flyMediaVm.setHaveWaitSyncData(false)
//                        }
//                    }
//
//                } finally {
////                   AppLog.d("handleMediaUploadState", "execute status reset $payloadChannelCanExecute $payloadChannelMsg")
//
//                    payloadChannelCanExecute = true
//                }
//            }
//
//
//        }
//    }

//    /**
//     * 延迟3秒处理（告警照片和传递的记录后一条记录的数据）
//     */
//    private suspend fun handleAfterChannelTask(payloadMsg: PayloadChannelMsgDTO) {
//       AppLog.d("PayloadAfterChannel", "handle message $payloadMsg")
//        when (payloadMsg.msgType) {
//            PayloadChannelMsgDTO.PAYLOAD_MSG_TYPE_MEDIA -> {
//                val payloadData = payloadMsg.msgContent as PayloadMediaMsgContentDTO
//                // 查询当前orderId数据，然后进行数据过滤；如果是甲烷数据则。重新放入原来的队列处理
//                val localData = payloadService.getHistoryData(
//                    payloadData.dataId,
//                    payloadData.version,
//                    payloadData.orderId
//                )
//               AppLog.d("PayloadAfterChannel", "handle historydata localData  $localData")
//
//                if (localData == null) {
//                    return
//                }
//                // 如果已经关联照片了，也不向下处理
//                if (!localData.sourceFile.isNullOrEmpty()) {
//                    return
//                }
//                // 非告警数据也不向下处理
//                adjustDbData(localData);
//                val ch4 = localData.ch4 ?: 0.0f
//                if (ch4 <= 0) {
//                    return
//                }
//               AppLog.d("PayloadAfterChannel", "rehandle payloadMsg $payloadMsg")
//                handlePayloadMediaMsg(payloadData, payloadMsg)
//            }
////            PayloadChannelMsgDTO.PAYLOAD_MSG_TYPE_MEDIA_UPLOAD -> {
////                handlePayloadMediaUploadMsg(payloadMsg.msgContent as MessageRetryDO, payloadMsg)
////            }
//            else -> {}
//        }
//    }
//
//    /**
//     * 处理负载回传的媒体文件数据
//     */
//    private suspend fun handlePayloadMediaMsg(
//        payloadMsg: PayloadMediaMsgContentDTO,
//        payloadChannelMsg: PayloadChannelMsgDTO
//    ) {
//        // 如果没有甲烷负载直接返回
//        val ch4Payload = payloadRepository.ch4Payload() ?: return
////        val payloadDTO = app.baseInfoVM.ch4Payload.value
////        if (ch4Payload == null) {
////            return
////        }
//        val localData =
//            payloadService.getHistoryData(payloadMsg.dataId, payloadMsg.version, payloadMsg.orderId)
//        if (localData == null) {
//            // 如果查询不到数据，则等待1秒后，再次放入队列
//            if (payloadChannelMsg.retryNum < 3) {
//                delay(1000)
//                payloadChannelMsg.retryNum++
//                payloadChannelMsg.msgContent = payloadMsg
//                productChannelMsg(payloadChannelMsg)
//            }
//            return
//        }
//       AppLog.d("handlePayloadMediaMsg", "handlePayloadMediaMsg $localData , $payloadMsg")
//        // 如果查询到数据则判断甲烷数据是否为0（过滤后的数据）， 如果为0,则触发生成逻辑，不向下进行
//        adjustDbData(localData);
//        val ch4 = localData.ch4 ?: 0.0f
//        if (ch4 <= 0) {
//            // 增加处理逻辑，如果当前媒体关联的记录过滤后不是告警数据；则查询下一个序号数据；判断是否是告警数据；如果已则关联到这个上面（延迟3秒执行，防止数据错乱）
//            delay(3000)
//            val newPayloadMsg =
//                payloadMsg.copy(orderId = (payloadMsg.orderId.toInt() + 1).toString())
//            productAfterChannelMsg(payloadChannelMsg.copy(msgContent = newPayloadMsg, retryNum = 0))
//
//            mediaRepository.handlePhotoGenerate(payloadMsg.fileName)
//            return;
//        }
//
//        // 更新数据库
//        payloadService.handlePictureSync(
//            localData.dataId, localData.versionKey,
//            localData.orderId.toString(), null, payloadMsg.fileName, ch4Payload.componentIndexType!!
//        )
//
//        // 生成重试消息（重试消息包含文件上传重试）
//        val messageRetryDO = MessageRetryDO(
//            null,
//            payloadMsg.dataId,
//            payloadMsg.version,
//            "photo",
//            payloadMsg.orderId,
//            localData.lat?.toString(),
//            localData.lon?.toString(),
//            recordingStartTime = 0,
//            recordStartTime = payloadMsg.recordTime,
//            handleState = 0,
//            payloadIndex = ch4Payload.componentIndexType?.name
//        )
//        messageRetryDO.fileNameList = payloadMsg.fileName
//        messageRetryDO.fileIndexList = ""
//        val retryDOId = messageRetryService.saveMessageRetry(messageRetryDO)
//        messageRetryDO.id = retryDOId
//        mediaRepository.setHaveWaitSyncData(true)
////        // 发送触发上传的消息到消息队列
////        productChannelMsg(PayloadChannelMsgDTO(PayloadChannelMsgDTO.PAYLOAD_MSG_TYPE_MEDIA_UPLOAD, messageRetryDO, retryNum = 0))
//    }

    fun drawHistoryToMapHandle(currentHistory: LocalMetharenHistoryDO?, currentHistoryList: List<LocalMetharenDO>,
                         context: Context, forceDrawTile: Boolean? = null) {
        drawHistoryToMap(currentHistory, currentHistoryList, context,flightRepository,payloadRepository, forceDrawTile)
    }

    // 在所有属性完成初始化后再启动消费者，避免 StateFlow 立即回放时访问到尚未初始化的字段。
    init {
        viewModelScope.launch(Dispatchers.IO) {
            handleSensitivityState()
        }
        viewModelScope.launch(Dispatchers.IO) {
            handleMqttState()
        }
        viewModelScope.launch(Dispatchers.IO) {
            handleCh4Payload()
        }
//        viewModelScope.launch(Dispatchers.IO) {
//            handleProductTopoUpdate()
//        }

        viewModelScope.launch(Dispatchers.IO) {
            payloadWidgetRepository.payloadWidgetDataMap.collect { payloadWidgetMap ->
                viewModelScope.launch {
                    payloadWidgetMap.forEach { (key, value) ->
                        setPayloadWidgetInfoMap(key, value)
                    }
                }
            }
        }

        viewModelScope.launch(Dispatchers.IO) {
            payloadRepository.alarmPhotoEvents.collect { event ->
                if (flyPageLoadCompleted) mediaRepository.triggerAlarmPhoto(payloadRepository.getCh4AlarmTakePhotoPayload(), event)
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            payloadRepository.ch4PayloadCleanRecord.collect {
//                AppLog.d(TAG, "receive handle record $it")
                it?.let {
                    alarmCheck(it)
                }
            }
        }

        viewModelScope.launch {
            var generation = -1L
            methaneLiveFrame.collect { frame ->
                if (frame.generation != generation) {
                    generation = frame.generation
                    _lineChartDataCh4.value = emptyList()
                    _lineChartDataCd.value = emptyList()
                }
                frame.record?.let(::handleCh4DataLineShow)
            }
        }

        viewModelScope.launch(Dispatchers.IO) {
            payloadRepository.methaneAdjustRule.collect { rule ->
                viewModelScope.launch {
                    _methaneAdjustRule.value = rule
                }
            }
        }
    }
}
