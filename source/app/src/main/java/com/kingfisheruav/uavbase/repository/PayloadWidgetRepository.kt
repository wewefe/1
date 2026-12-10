package com.kingfisheruav.uavbase.repository

import com.kingfisheruav.uavbase.services.MsdkRepository
import com.kingfisheruav.uavbase.models.PayloadWindowText
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.reportNonFatal
import com.kingfisheruav.uavbase.utils.safeLaunch
import com.kingfisheruav.uavbase.utils.safeRun
import dji.sdk.keyvalue.value.payload.WidgetType
import dji.sdk.keyvalue.value.payload.WidgetValue
import dji.v5.common.callback.CommonCallbacks
import dji.v5.common.error.IDJIError
import dji.v5.manager.aircraft.payload.PayloadCenter
import dji.v5.manager.aircraft.payload.PayloadIndexType
import dji.v5.manager.aircraft.payload.data.PayloadWidgetInfo
import dji.v5.manager.aircraft.payload.listener.PayloadWidgetInfoListener
import dji.v5.manager.aircraft.payload.widget.PayloadWidget
import dji.v5.manager.interfaces.IPayloadManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 负载组件仓库
 */
@OptIn(FlowPreview::class)
@Singleton
class PayloadWidgetRepository  @Inject constructor(
    private val msdkRepository: MsdkRepository,
    private val flightRepository: FlightRepository,
    private val payloadRepository: PayloadRepository,
    private val payloadWidgetArchiveUploader: PayloadWidgetArchiveUploader
) {
    private val TAG = this::class.simpleName

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private class Registration(
        val connection: AlarmSnapshotInitialization.Connection<PayloadIndexType>?,
        val listener: PayloadWidgetInfoListener,
        val active: AtomicBoolean
    ) {
        @Volatile var settledInfo: PayloadWidgetInfo? = null
        @Volatile var pulled = false
    }
    private val payloadListeners = ConcurrentHashMap<PayloadIndexType, Registration>()

    // 处理负载组件数据
    private val debounceJobs = mutableMapOf<PayloadIndexType, Job>()
    // 负载组件最后处理时间
    private val lastHandleTimeMap = mutableMapOf<PayloadIndexType, Long>()
    // 每个已识别负载只做一次有限次数的主动拉取，避免持续轮询 PSDK。
    private val widgetInfoPullJobs = mutableMapOf<PayloadIndexType, Job>()
    private val widgetInfoPullScheduledPayloads = mutableSetOf<PayloadIndexType>()

//    // md5对象
//    private val md5 = MessageDigest.getInstance("MD5")

//    // 临时存储的widget json md5 用于判断数据是否有变化
//    private var tmpWidgetMd5:String? = null
//    /**
//     * 负载组件最后更新时间
//     */
//    private var lastHandleTime = 0L
    /**
     * 负载灵敏度状态: 0 高， 1常规
     */
    private val _sensitivityState = MutableStateFlow<Int?>(null)
    val sensitivityState: StateFlow<Int?> = _sensitivityState.asStateFlow()

    /**
     * 负载widget信息监听
     */
    private val _payloadWidgetDataMap = MutableStateFlow<Map<PayloadIndexType, PayloadWidgetInfo?>>(emptyMap())
    val payloadWidgetDataMap: StateFlow<Map<PayloadIndexType, PayloadWidgetInfo?>> = _payloadWidgetDataMap.asStateFlow()

    init {
        scope.safeLaunch("PayloadWidgetRepository/flightControllerConnection") {
            //监听飞控连接状态
            flightRepository.flightControllerConnection.debounce(1000L)
                .combine(payloadRepository.alarmSnapshotInitialization.connection, ::Pair)
                .collect { (connected, connection) ->
                    if (connected) {
                        registerListener(connection)
                    } else {
                        destroyListener()
                    }
                }

        }
        scope.safeLaunch("PayloadWidgetRepository/pullWidgetInfo") {
            payloadRepository.payloadMap.collect { payloadMap ->
                scheduleWidgetInfoPulls(payloadMap.values
                    .asSequence()
                    .filter { it.isConnected && it.isReady }
                    .map { it.payloadIndexType }
                    .toSet())
            }
        }
        scope.safeLaunch("PayloadWidgetRepository/alarmPhotoFilter") {
            payloadRepository.alarmSnapshotInitialization.photos.sentFilter.collect { sent ->
                val connection = payloadRepository.alarmSnapshotInitialization.connection.value
                if (connection != null && connection.generation == sent?.generation) {
                    val registration = payloadListeners[connection.port]
                    registration?.settledInfo?.let { applySnapshotDefault(registration, it) }
                }
            }
        }
    }

    internal data class WindowParameters(
        val connection: AlarmSnapshotInitialization.Connection<PayloadIndexType>,
        val frameGeneration: Long, val scan: Int?, val angle: String?, val speed: String?, val sensitivity: Int?
    )

    private val _windowParameters = MutableStateFlow<WindowParameters?>(null)
    internal val windowParameters = _windowParameters.asStateFlow()

    private fun windowParameters(
        info: PayloadWidgetInfo, connection: AlarmSnapshotInitialization.Connection<PayloadIndexType>, generation: Long
    ): WindowParameters {
        val config = info.configInterfaceWidgetList.orEmpty()
        fun choice(widget: PayloadWidget?): String? = widget?.let {
            if (it.widgetType == WidgetType.LIST) it.subItemsList.orEmpty().getOrNull(it.widgetValue)?.subItemsName
            else it.widgetValue.toString()
        }?.takeIf { it.isNotBlank() }
        fun named(vararg names: String) = config.firstOrNull {
            it.widgetName.orEmpty().trim().lowercase() in names
        }
        val hint = PayloadWindowText.parametersFromHint(info.floatingWindowWidget?.hintMessage.orEmpty())
        val angle = choice(named("转动角度", "旋转角度", "扫描角度", "角度", "rotation angle", "scan angle", "angle")) ?: hint.angle
        val speed = choice(named("转动速度", "旋转速度", "扫描速度", "速度", "rotation speed", "scan speed", "speed"))
        val scan = info.mainInterfaceWidgetList.orEmpty().firstOrNull {
            it.widgetType == WidgetType.SWITCH && it.isScanControl()
        }?.widgetValue
        return WindowParameters(connection, generation, scan?.takeIf { it in 0..1 } ?: hint.scan,
            angle?.let { if (it.toDoubleOrNull() != null) "$it°" else it }, speed ?: hint.speed,
            named("灵敏度", "sensitivity")?.widgetValue ?: hint.sensitivity)
    }

    private var version = 1;

    /**
     * PSDK 的 widget 定义不会随负载基础信息自动上报；打开遥控器 PSDK 设置页会触发
     * SDK 拉取。这里在识别到新负载后主动模拟该拉取过程，确保遥测 OSD 能尽快包含
     * psdk_settings。每个连接周期最多请求三次。
     */
    private fun scheduleWidgetInfoPulls(connectedPayloads: Set<PayloadIndexType>) {
        val disconnectedPayloads = widgetInfoPullScheduledPayloads - connectedPayloads
        disconnectedPayloads.forEach { payloadIndex ->
            widgetInfoPullJobs.remove(payloadIndex)?.cancel()
            widgetInfoPullScheduledPayloads.remove(payloadIndex)
            updatePayloadWidgetData(payloadIndex, null)
        }

        connectedPayloads
            .filter { widgetInfoPullScheduledPayloads.add(it) }
            .forEach { payloadIndex ->
                widgetInfoPullJobs[payloadIndex] = scope.safeLaunch(
                    "PayloadWidgetRepository/pullWidgetInfo/$payloadIndex"
                ) {
                    repeat(WIDGET_INFO_PULL_ATTEMPTS) { attempt ->
                        // 留出 SDK 注册监听器和 PSDK 初始化的时间；后两次处理设备启动较慢的情况。
                        delay(WIDGET_INFO_PULL_INITIAL_DELAY_MS + attempt * WIDGET_INFO_PULL_RETRY_INTERVAL_MS)
                        val payloadManager = PayloadCenter.getInstance().payloadManager[payloadIndex]
                        if (payloadManager == null) {
                            AppLog.w(TAG, "skip widget pull: payload manager missing payload=$payloadIndex")
                            return@repeat
                        }
                        val registration = payloadListeners[payloadIndex]
                        payloadManager.pullWidgetInfoFromPayload(object : CommonCallbacks.CompletionCallback {
                            override fun onSuccess() {
                                AppLog.i(TAG, "widget pull success payload=$payloadIndex attempt=${attempt + 1}")
                                if (registration != null && registration.active.get()) {
                                    registration.pulled = true
                                    registration.settledInfo?.let { applySnapshotDefault(registration, it) }
                                }
                            }

                            override fun onFailure(error: IDJIError) {
                                AppLog.w(TAG, "widget pull failed payload=$payloadIndex attempt=${attempt + 1} error=$error")
                            }
                        })
                    }
                }
            }
    }

    private fun updatePayloadWidgetData(payloadIndex: PayloadIndexType, newData: PayloadWidgetInfo?) {
        version++
        val newMap = _payloadWidgetDataMap.value.toMutableMap().apply{
            if (newData == null) {
                this.remove(payloadIndex)
            } else {
                this[payloadIndex] = newData
            }
            this[PayloadIndexType.UNKNOWN] = if(this[PayloadIndexType.UNKNOWN] == null) newData else null
        }.toMap()

        _payloadWidgetDataMap.value =  newMap
    }

    //注册监听(当前飞行器支持的负载位置)
    private fun registerListener(connection: AlarmSnapshotInitialization.Connection<PayloadIndexType>?) {
        PayloadCenter.getInstance().payloadManager.forEach { (payloadIndex,onePayloadManager) ->
            val bound = connection?.takeIf { it.port == payloadIndex }
            val old = payloadListeners[payloadIndex]
            if (old != null && old.connection == bound) return@forEach
            old?.let {
                it.active.set(false)
                onePayloadManager.removePayloadWidgetInfoListener(it.listener)
            }
            debounceJobs.remove(payloadIndex)?.cancel()
            var previousValues: Pair<Int?, Int?>? = null
            val active = AtomicBoolean(true)
            lateinit var registration: Registration
            val listener = PayloadWidgetInfoListener{ widgetInfo ->
                safeRun("PayloadWidgetRepository/listener/$payloadIndex") {
                    if (!active.get()) return@safeRun
                    if (bound != null && payloadRepository.alarmSnapshotInitialization.connection.value == bound) {
                        val photo = widgetInfo.configInterfaceWidgetList.orEmpty().singleOrNull { it.isAlarmPhoto() }
                        payloadRepository.alarmSnapshotInitialization.photos.readSwitch(bound.generation, photo?.widgetValue)
                        val frame = payloadRepository.liveFrame.value
                        if (frame.port == payloadIndex) {
                            _windowParameters.value = windowParameters(widgetInfo, bound, frame.generation)
                        }
                        val mainWidgets = widgetInfo.mainInterfaceWidgetList
                        val scan = mainWidgets.orEmpty().firstOrNull { it.isScanControl() }
                        val values = scan?.widgetValue to photo?.widgetValue
                        if (values != previousValues) {
                            previousValues = values
                            AppLog.i(TAG, "widget readback port=$payloadIndex generation=${bound.generation} scan=${values.first} photo=${values.second}")
                        }
                        // A positive read is sufficient to retire the default even in a partial update.
                        if (scan?.widgetValue == 1 || photo?.widgetValue == 1) {
                            payloadRepository.alarmSnapshotInitialization.explicitObservation(bound)
                        }
                    }
                    val lastHandleTime = lastHandleTimeMap[payloadIndex] ?: 0
                    val now = System.currentTimeMillis()
                    if (now - lastHandleTime < 5000) {
                        debounceJobs[payloadIndex]?.cancel()
                    }
                    debounceJobs[payloadIndex] = scope.safeLaunch("PayloadWidgetRepository/handle/$payloadIndex") {
                        delay(500L)
                        if (!active.get()) return@safeLaunch
                        handlePayloadWidgetInfo(payloadIndex, widgetInfo)
                        if (bound != null) {
                            registration.settledInfo = widgetInfo
                            applySnapshotDefault(registration, widgetInfo)
                        }
                        lastHandleTimeMap[payloadIndex] = now
                    }
                }
            }
            registration = Registration(bound, listener, active)
            payloadListeners[payloadIndex] = registration
            onePayloadManager.addPayloadWidgetInfoListener(listener)
        }
    }

    // 注销监听
    fun destroyListener() {
        _windowParameters.value = null
        payloadListeners.values.forEach { it.active.set(false) }
        debounceJobs.values.forEach { it.cancel() }
        debounceJobs.clear()
        widgetInfoPullJobs.values.forEach { it.cancel() }
        widgetInfoPullJobs.clear()
        widgetInfoPullScheduledPayloads.clear()
        // Aircraft restart disconnects the flight controller while the App process remains alive.
        // Allow the next connection cycle to publish the current PSDK widget archive again.
        payloadWidgetArchiveUploader.resetUploadState()
        PayloadCenter.getInstance().payloadManager.forEach { (payloadIndex,onePayloadManager)  ->
            payloadListeners[payloadIndex]?.let{
                onePayloadManager.removePayloadWidgetInfoListener(it.listener)
            }
        }
        payloadListeners.clear()
    }

    private companion object {
        val alarmPhotoNames = setOf("开启告警拍照", "是否告警拍照", "告警拍照", "开启警告拍照",
            "enable alertsnapshot", "alertsnapshot", "enable alarm snapshot", "alarm snapshot")
        val scanNames = setOf("启动", "自动扫描", "启动扫描", "旋转控制", "start", "start scan", "rotation control", "auto scan")
        const val WIDGET_INFO_PULL_ATTEMPTS = 3
        const val WIDGET_INFO_PULL_INITIAL_DELAY_MS = 1_000L
        const val WIDGET_INFO_PULL_RETRY_INTERVAL_MS = 1_500L
    }

    // 处理负载消息(判断是否有灵敏度配置，进行后续处理逻辑)
    fun handlePayloadWidgetInfo(payloadIndexType: PayloadIndexType, widgetInfo: PayloadWidgetInfo) {
        try {
            val configWidgets = widgetInfo.configInterfaceWidgetList
            updatePayloadWidgetData(payloadIndexType, widgetInfo)
            payloadWidgetArchiveUploader.scheduleUpload(payloadIndexType, widgetInfo)
            if (!configWidgets.isNullOrEmpty()) {
                var sensitivityWidget: PayloadWidget? = null
                // 不为空处理判断灵敏度逻辑
                configWidgets.forEach { oneWidget ->
                    if (oneWidget.widgetName == "灵敏度" || oneWidget.widgetName.lowercase() == "sensitivity") {
                        sensitivityWidget = oneWidget
                    }
                }
                if (sensitivityWidget != null) {
                    // 组件值：0 高， 1常规
                    val widgetValue = sensitivityWidget.widgetValue
                    _sensitivityState.value = widgetValue
                }

            }
        } catch (e: Exception) {
            reportNonFatal("PayloadWidgetRepository/handlePayloadWidgetInfo", e)
        }
    }

    private fun PayloadWidget.isAlarmPhoto(): Boolean =
        widgetType == WidgetType.SWITCH && widgetName.orEmpty().trim().lowercase() in alarmPhotoNames

    private fun PayloadWidget.isScanControl(): Boolean =
        (widgetType == WidgetType.SWITCH || widgetType == WidgetType.BUTTON) &&
            widgetName.orEmpty().trim().lowercase() in scanNames

    private fun applySnapshotDefault(registration: Registration, info: PayloadWidgetInfo) {
        val connection = registration.connection ?: return
        if (!registration.active.get()) return
        val config = info.configInterfaceWidgetList.orEmpty()
        val photo = config.singleOrNull { it.isAlarmPhoto() } ?: return
        val scan = info.mainInterfaceWidgetList.orEmpty().firstOrNull { it.isScanControl() }
        // Older payloads can expose only settings. Use a completed SDK pull in that case.
        if (scan == null && !registration.pulled) return
        if (scan != null && scan.widgetValue !in 0..1) return
        if (!registration.pulled && config.all { it.widgetValue == 0 }) return
        val cameraPayload = payloadRepository.ch4Payload()?.isCamera != false
        if (cameraPayload) payloadRepository.refreshAlarmPhotoThreshold()
        payloadRepository.alarmSnapshotInitialization.observe(connection, scan?.widgetValue == 1, photo.widgetValue, cameraPayload) {
            initAlarmSnapshotState(connection, photo)
        }
    }

    internal fun setWidgetValue(port: PayloadIndexType, manager: IPayloadManager, widget: PayloadWidget,
                                value: Int, source: String, callback: CommonCallbacks.CompletionCallback) {
        val sdkValue = WidgetValue(widget.widgetType, widget.widgetIndex, value)
        val photo = widget.isAlarmPhoto()
        if (!photo && !widget.isScanControl()) {
            manager.setWidgetValue(sdkValue, callback)
            return
        }
        val initialization = payloadRepository.alarmSnapshotInitialization
        if (photo || value == 1) initialization.explicitCommand(port)
        val connection = initialization.connection.value
        val command = if (photo && connection?.port == port) initialization.photos.requestSwitch(connection.generation, value) else null
        fun send() {
            AppLog.i(TAG, "widget request source=$source port=$port index=${widget.widgetIndex} value=$value")
            manager.setWidgetValue(sdkValue, object : CommonCallbacks.CompletionCallback {
                override fun onSuccess() = callback.onSuccess()
                override fun onFailure(error: IDJIError) {
                    initialization.photos.switchFailed(command)
                    callback.onFailure(error)
                }
            })
        }
        val methane = payloadRepository.ch4Payload()
        if (command?.enabled == true && methane?.isCamera == true) {
            val limit = payloadRepository.refreshAlarmPhotoThreshold()
            initialization.photos.enableAfterFilter(command, ::send)
            if (limit != null && initialization.photos.sentFilter.value == null) payloadRepository.syncCh4FilterToPayload(methane)
        } else send()
    }

    /**
     * 初始化开启告警照片的状态，定义widget值
     */
    private fun initAlarmSnapshotState(connection: AlarmSnapshotInitialization.Connection<PayloadIndexType>, oneWidget: PayloadWidget) {
        safeRun("PayloadWidgetRepository/initAlarmSnapshotState") {
            val manager = PayloadCenter.getInstance().payloadManager[connection.port] ?: return@safeRun
            val event = "source=init port=${connection.port} generation=${connection.generation} index=${oneWidget.widgetIndex} value=1"
            AppLog.i(TAG, "widget request $event")
            manager.setWidgetValue(
                WidgetValue(oneWidget.widgetType, oneWidget.widgetIndex, 1),
                object : CommonCallbacks.CompletionCallback {
                    override fun onFailure(p0: IDJIError) {
                        AppLog.w(TAG, "widget failure $event error=$p0")
                    }

                    override fun onSuccess() {
                        AppLog.i(TAG, "widget success $event")
                    }
                }
            )
        }
    }
}
