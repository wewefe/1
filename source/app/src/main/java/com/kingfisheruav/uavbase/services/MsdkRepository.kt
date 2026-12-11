package com.kingfisheruav.uavbase.services

import com.kingfisheruav.uavbase.repository.MethaneHealth
import com.kingfisheruav.uavbase.repository.MethanePhase
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Base64
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.models.dto.Ch4PayloadJsonDTO
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.LogUtil
import com.kingfisheruav.uavbase.utils.ConfigConstant
import com.kingfisheruav.uavbase.utils.reportNonFatal
import com.kingfisheruav.uavbase.utils.safeLaunch
import com.kingfisheruav.uavbase.utils.safeRun
import com.tencent.bugly.crashreport.CrashReport
import dagger.hilt.android.qualifiers.ApplicationContext
import dji.open.pilot.base.manager.PluginAPPConfig
import dji.open.pilot.base.ui.NavigateAction
import dji.open.pilot.base.ui.RemoteView
import dji.open.pilot.base.ui.model.LayoutParam
import dji.open.pilot.base.ui.model.OperationResult
import dji.open.pilot.base.ui.model.RemoteViewProperty
import dji.open.pilot.base.ui.model.ViewPageType
import dji.open.pilot.base.ui.model.ViewSide
import dji.open.pilot.base.ui.model.ViewType
import dji.open.pilot.client.manager.ServerState
import dji.open.pilot.client.manager.ui.RemoteViewPageManager
import dji.sdk.keyvalue.key.KeyTools
import dji.sdk.keyvalue.key.RemoteControllerKey
import dji.sdk.keyvalue.value.remotecontroller.ControlMode
import dji.sdk.keyvalue.value.remotecontroller.RemoteControllerType
import dji.v5.common.error.IDJIError
import dji.v5.common.register.DJISDKInitEvent
import dji.v5.common.register.InitSettings
import dji.v5.common.register.SDKLinKMode
import dji.v5.manager.KeyManager
import dji.v5.manager.SDKManager
import dji.v5.manager.interfaces.SDKManagerCallback
import dji.v5.ux.util.SharedPreferencesManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.launch
import java.util.Locale
import java.text.DecimalFormat
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * msdk状态管理器：
 *
 * 管理msdk注册/msdk状态
 * 记录是否打开应用？  关闭前台-后台运行，还是界面打开
 *
 */
@OptIn(FlowPreview::class)
@Singleton
class MsdkRepository @Inject constructor(
    @param:ApplicationContext private val context: Context
){
    companion object {
        private const val TAG = "MsdkRepository"

        // 灵敏度缓存key
        const val SENSITIVITY_CACHE_KEY = "sensitivity_cache_key"

        /** 遥控器基础信息向 SDK 下发读取请求的最小间隔。 */
        private const val REMOTE_CONTROLLER_BASIC_INFO_REFRESH_INTERVAL_MS = 30_000L

        private const val PLUGIN_HOME_ACTIVITY = "com.kingfisheruav.uavbase.MainActivity"
        private const val PLUGIN_APP_ICON = "uavbase_plugin_app_icon.webp"
        private const val FLOATING_CHART_POINT_COUNT = 20
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * msdk重试参数
     */
    private var sdkRetryCount = 0
    private var sdkResetRetryNum = 10
    private var registerRetryJob: Job? = null
    private val sdkInitRequested = AtomicBoolean(false)
    private val remoteControllerBasicInfoLastRefreshAt = AtomicLong(-1L)
    private var floatingHealth = MethaneHealth(MethanePhase.WAITING_PAYLOAD)
    private var awaitingFirstSampleRender = true
    private val floatingCh4History = ArrayDeque<Double>()
    private val floatingCdHistory = ArrayDeque<Double>()
    private var floatingChartWebView: RemoteView? = null
    private val floatingChartLastUpdatedAt = AtomicLong(0L)

    /**
     * 注册状态:
     * 线程安全使用update更新（需要使用旧值）
     * 不要使用旧值则使用update  /  .value都可以
     */
    private val _registerState = MutableStateFlow(false)
    val registerState: StateFlow<Boolean> = _registerState.asStateFlow()

    private val _pilotServerState = MutableStateFlow<ServerState?>(null)
    val pilotServerState: StateFlow<ServerState?> = _pilotServerState.asStateFlow()

    private val _pilotConnected = MutableStateFlow(false)
    val pilotConnected: StateFlow<Boolean> = _pilotConnected.asStateFlow()
    private var nextPilotSession = 0L
    private val _pilotSession = MutableStateFlow(0L)
    val pilotSession = _pilotSession.asStateFlow()
    private val projectTelemetryActive = MutableStateFlow(false)
    internal val payloadRuntimeRequired = combine(pilotSession, projectTelemetryActive) { session, telemetry ->
        session != 0L || telemetry
    }.distinctUntilChanged().dropWhile { !it }

    internal fun hasAffectedPilotVideoService(): Boolean = try {
        context.packageManager.getPackageInfo("com.dji.industry.pilot", 0).versionName == "root-develop-40135"
    } catch (_: PackageManager.NameNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }

    /**
     * msdk版本号:默认空字符串
     */
    private val _msdkVersion = MutableStateFlow("")
    val msdkVersion: StateFlow<String> = _msdkVersion.asStateFlow()

    /**
     * app打开状态(关闭时定义false)
     */
    private val _appOpenState = MutableStateFlow(false)
    val appOpenState: StateFlow<Boolean> = _appOpenState.asStateFlow()

    /**
     * 遥控器类型
     */
    private val _rcType = MutableStateFlow(RemoteControllerType.NONE)
    val rcType: StateFlow<RemoteControllerType> = _rcType.asStateFlow()

    /**
     * 遥控器控制模式
     */
    private val _rcControlMode = MutableStateFlow<ControlMode?>(null)
    val rcControlMode: StateFlow<ControlMode?> = _rcControlMode.asStateFlow()

    /**
     * 遥控器固件版本
     */
    private val _rcFirmwareVersion = MutableStateFlow("")
    val rcFirmwareVersion: StateFlow<String> = _rcFirmwareVersion.asStateFlow()

    /**
     * 遥控器SN
     */
    private val _rcSn = MutableStateFlow("")
    val rcSn: StateFlow<String> = _rcSn.asStateFlow()

    /**
     * 系统语言
     */
    private val _sysLanguage = MutableStateFlow(Locale.SIMPLIFIED_CHINESE)
    val sysLanguage: StateFlow<Locale> = _sysLanguage.asStateFlow()


    /**
     * 告警声音
     */
    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var isAlarmActive = false
    private var debounceJob: Job? = null
    private val debounceTime = 300L // 状态变化防抖时间，单位 ms
    // 震动节奏：0ms 延迟 → 300ms 震动 → 700ms 停止 → 循环
    private val vibrationPattern = longArrayOf(0, 450, 550)
    private val soundPool: SoundPool = SoundPool.Builder().setMaxStreams(1).build()
    private var soundId: Int? =null

    init {
        initAlarmBase()
        // 获得系统语言（英文/中文）
        checkSysLanguage(context)
        // 订阅app打开状态
        scope.safeLaunch("MsdkRepository/appOpenState") {
            appOpenState.debounce(500).collect { isOpen ->
                if (isOpen) {
                    // 启动前台服务
                    checkAndRegisterSDK()
                }
            }
        }
        scope.safeLaunch("MsdkRepository/sdkAndPilotReady") {
            combine(_registerState, _pilotConnected) { registered, pilotConnected ->
                registered && pilotConnected
            }.distinctUntilChanged().collect { ready ->
                if (ready) {
                    startListener()
                } else {
                    stopListener()
                }
            }
        }
    }

    /**
     * 检查系统语言
     */
    fun checkSysLanguage(context: Context) {
        val config = context.resources.configuration
        val locale: Locale = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            config.locales.get(0)
        } else {
            config.locale
        }
        _sysLanguage.value = locale
        ConfigConstant.systemLanguage = locale
    }



    fun startListener() {
        refreshRemoteControllerBasicInfo(true)
        KeyManager.getInstance()
            .listen(KeyTools.createKey(RemoteControllerKey.KeyRemoteControllerType), this) { _, v1 ->
                AppLog.d(TAG, "rc type $v1")
                _rcType.value = v1 ?: RemoteControllerType.NONE
                CrashReport.setDeviceModel(context, v1.toString())

            }
        KeyManager.getInstance()
            .listen(KeyTools.createKey(RemoteControllerKey.KeySerialNumber), this) { _, v1 ->
                val sn = normalizeSn(v1)
                AppLog.d(TAG, "rc serialNumber $sn")
                _rcSn.value = sn
                CrashReport.setDeviceId(context, sn)
                CrashReport.setUserId(context, sn)
            }
        KeyManager.getInstance()
            .listen(KeyTools.createKey(RemoteControllerKey.KeyControlMode), this) { _, v1 ->
                AppLog.d(TAG, "rc controlMode $v1")
                _rcControlMode.value = v1
            }
        KeyManager.getInstance()
            .listen(KeyTools.createKey(RemoteControllerKey.KeyFirmwareVersion), this) { _, v1 ->
                val firmwareVersion = normalizeSn(v1)
                AppLog.d(TAG, "rc firmwareVersion $firmwareVersion")
                _rcFirmwareVersion.value = firmwareVersion
            }
    }

    fun stopListener() {
        KeyManager.getInstance().cancelListen(this)
    }

    fun refreshRemoteControllerBasicInfo(forceRefresh: Boolean = false) {
        if (!forceRefresh && _rcSn.value.isNotBlank() && _rcType.value != RemoteControllerType.NONE) {
            return
        }
        if (!tryAcquireRemoteControllerBasicInfoRefresh()) {
//            AppLog.d(TAG, "skip remote controller basic info refresh: throttled")
            return
        }
        safeRun("MsdkRepository/refreshRemoteControllerBasicInfo") {
            KeyManager.getInstance()
                .getValue(KeyTools.createKey(RemoteControllerKey.KeyRemoteControllerType))?.let {
                    _rcType.value = it
                    AppLog.d(TAG, "rc type $it")
                    CrashReport.setDeviceModel(context, it.toString())
                }
            KeyManager.getInstance()
                .getValue(KeyTools.createKey(RemoteControllerKey.KeyControlMode))?.let {
                    _rcControlMode.value = it
                    AppLog.d(TAG, "rc controlMode $it")
                }
            val firmwareVersion = normalizeSn(
                KeyManager.getInstance()
                    .getValue(KeyTools.createKey(RemoteControllerKey.KeyFirmwareVersion))
            )
            if (firmwareVersion.isNotBlank()) {
                _rcFirmwareVersion.value = firmwareVersion
            }
            val sn = normalizeSn(
                KeyManager.getInstance()
                    .getValue(KeyTools.createKey(RemoteControllerKey.KeySerialNumber))
            )
            if (sn.isNotBlank()) {
                _rcSn.value = sn
                CrashReport.setDeviceId(context, sn)
                CrashReport.setUserId(context, sn)
            }
        }
    }

    /**
     * 防止页面生命周期、SDK 注册回调等多个入口同时读取遥控器 Key。
     * 即使调用方传 forceRefresh，也最多每 30 秒向 SDK 执行一次读取。
     */
    private fun tryAcquireRemoteControllerBasicInfoRefresh(): Boolean {
        val now = SystemClock.elapsedRealtime()
        while (true) {
            val lastRefreshAt = remoteControllerBasicInfoLastRefreshAt.get()
            if (lastRefreshAt >= 0 && now - lastRefreshAt < REMOTE_CONTROLLER_BASIC_INFO_REFRESH_INTERVAL_MS) {
                return false
            }
            if (remoteControllerBasicInfoLastRefreshAt.compareAndSet(lastRefreshAt, now)) {
                return true
            }
        }
    }

    private fun normalizeSn(value: String?): String {
        return value?.trim('\u0000')?.takeIf { it.isNotBlank() }.orEmpty()
    }


    //定义app打开状态
    fun setAppOpenState(isOpen: Boolean) {
        _appOpenState.value = isOpen
        // 检查系统语言
        checkSysLanguage(context)
    }

    fun checkAndRegisterSDK() {
        if (SDKManager.getInstance().isRegistered) {
            AppLog.i(TAG, "checkAndRegisterSDK already registered")
            setRegisterState(true)
            return
        }
        if (sdkInitRequested.compareAndSet(false, true)) {
            registerSDK(context)
        } else {
            AppLog.i(TAG, "checkAndRegisterSDK initialization already requested")
        }
    }

    fun setRegisterState(isRegister: Boolean) {
        _registerState.value = isRegister
        // 其他操作
        if(isRegister) {
            // 获得msdk版本号
            _msdkVersion.value = SDKManager.getInstance().sdkVersion
        }
    }

    fun onProjectTelemetryStarted() {
        projectTelemetryActive.value = true
    }

    fun onProjectTelemetryStopped() {
        projectTelemetryActive.value = false
    }

    /**
     * 注册msdk
     */
    fun registerSDK(context: Context) {
        val settings = InitSettings(SDKLinKMode.REMOTE_PILOT).also {
            it.pluginAppConfig = buildPluginAppConfig()
        }
        SDKManager.getInstance().init(context, settings, object : SDKManagerCallback {
            override fun onInitProcess(event: DJISDKInitEvent, totalProcess: Int) {
                safeRun("MsdkRepository/onInitProcess") {
                    AppLog.i(TAG, "onInitProcess: $event $totalProcess")
                    if (event == DJISDKInitEvent.INITIALIZE_COMPLETE) {
                        scope.safeLaunch("MsdkRepository/registerApp") {
                            registerRetryJob?.cancel()
                            val registerStatusV = SDKManager.getInstance().isRegistered
                            AppLog.i(TAG, "checkRegisterStatus $registerStatusV")
                            if (registerStatusV) {
                                setRegisterState(true)
                                return@safeLaunch
                            }
                            SDKManager.getInstance().registerApp()
                        }
                    }
                }
            }

            override fun onRegisterSuccess() {
                safeRun("MsdkRepository/onRegisterSuccess") {
                    AppLog.i(TAG, "onRegisterSuccess: ")
                    registerRetryJob?.cancel()
                    registerRetryJob = null
                    setRegisterState(true)
                }
            }

            override fun onRegisterFailure(error: IDJIError?) {
                safeRun("MsdkRepository/onRegisterFailure") {
                    AppLog.i(TAG, "onRegisterFailure:  $error")
                    setRegisterState(false)

                    // 增加重试
                    if (sdkRetryCount > sdkResetRetryNum) {
                        sdkRetryCount = 0
                    }
                    val delayTime = 10000L * sdkRetryCount

                    AppLog.i(TAG, "retrySdkRegistry in $delayTime ms, retryCount=$sdkRetryCount")

                    registerRetryJob?.cancel()
                    registerRetryJob = scope.safeLaunch("MsdkRepository/retryRegister") {
                        delay(delayTime)
                        AppLog.i(TAG, "retrySdkRegistry, retryCount=$sdkRetryCount")
                        if (!SDKManager.getInstance().isRegistered) {
                            SDKManager.getInstance().registerApp()
                        }
                    }
                    sdkRetryCount++
                }
            }

            override fun onProductConnect(productId: Int) {
                safeRun("MsdkRepository/onProductConnect") {
                    AppLog.i(TAG, "onProductConnect: ")
                    setRegisterState(true)
                }
            }

            override fun onProductDisconnect(productId: Int) {
                safeRun("MsdkRepository/onProductDisconnect") {
                    AppLog.i(TAG, "onProductDisconnect: ")
                    setRegisterState(false)
                }
            }

            override fun onProductChanged(productId: Int) {
                safeRun("MsdkRepository/onProductChanged") {
                    AppLog.i(TAG, "onProductChanged: ")
                }

            }

            override fun
                    onDatabaseDownloadProgress(current: Long, total: Long) {
                safeRun("MsdkRepository/onDatabaseDownloadProgress") {
                    AppLog.i(TAG, "onDatabaseDownloadProgress: ${current / total}")
                }
            }

            override fun onRemoteServerStateUpdated(state: ServerState) {
                safeRun("MsdkRepository/onRemoteServerStateUpdated") {
                    AppLog.i(TAG, "onRemoteServerStateUpdated: $state")
                    recordPilotServerState(state)
                }
            }

            override fun onRemoteServerCompatibleError(error: IDJIError) {
                safeRun("MsdkRepository/onRemoteServerCompatibleError") {
                    AppLog.e(TAG, "onRemoteServerCompatibleError: $error")
                    recordPilotServerState(ServerState.INCOMPATIBLE)
                }
            }
        })
    }

    private fun buildPluginAppConfig(): PluginAPPConfig {
        return PluginAPPConfig().apply {
            title = context.getString(R.string.dji_open_pilot_plugin_name)
            description = context.getString(R.string.dji_open_pilot_plugin_description)
            iconResFileName = PLUGIN_APP_ICON
            homePageOnClickAction = NavigateAction(
                NavigateAction.Value.SELF_DEFINE,
                PLUGIN_HOME_ACTIVITY
            )
        }
    }

    // Only the SDK's Pilot link callbacks own the remote layout. The app service can restart independently.
    @Synchronized
    private fun recordPilotServerState(state: ServerState) {
        if (state == ServerState.CONNECTED && !_pilotConnected.value) {
            clearFloatingSamples()
            floatingHealth = MethaneHealth(MethanePhase.WAITING_PAYLOAD)
            _pilotSession.value = ++nextPilotSession
        } else if (state != ServerState.CONNECTED) {
            _pilotSession.value = 0L
        }
        if (_pilotServerState.value != state) {
            LogUtil.recordLog("pilot_link state=$state session=${_pilotSession.value} pid=${android.os.Process.myPid()}")
        }
        _pilotServerState.value = state
        _pilotConnected.value = state == ServerState.CONNECTED
        if (state == ServerState.CONNECTED && floatingChartWebView == null) {
            safeRun("MsdkRepository/addPilotFloatingBox") { addPilotFloatingBoxButton() }
        } else if (state != ServerState.CONNECTED && floatingChartWebView != null) {
            clearPilotFloatingBox()
        }
    }

    private fun addPilotFloatingBoxButton() {
        val pageType = ViewPageType.FLOATING_BOX
        val manager = RemoteViewPageManager.getInstance()
        manager.clearLayout(pageType)
        manager.setPageLayoutParam(pageType, LayoutParam(180))

        val root = RemoteView(ViewType.CONSTRAINT_LAYOUT, "", 200, 145, Color.parseColor("#E6121519"), "")
        val webView = RemoteView(ViewType.WEB_VIEW, "", 200, 180, Color.TRANSPARENT, "")
        val rootResult = manager.addView(pageType, root)
        if (rootResult != OperationResult.SUCCESS) {
            AppLog.w(TAG, "Pilot floating box root creation failed: $rootResult")
            return
        }
        val webResult = manager.addView(pageType, webView, root.getId(), null)
        if (webResult != OperationResult.SUCCESS) {
            manager.clearLayout(pageType)
            AppLog.w(TAG, "Pilot floating chart creation failed: $webResult")
            return
        }
        manager.setConstraints(pageType, root.getId(), webView.getId(), RemoteView.PARENT_ID, ViewSide.TOP, ViewSide.TOP, 0)
        manager.setConstraints(pageType, root.getId(), webView.getId(), RemoteView.PARENT_ID, ViewSide.START, ViewSide.START, 0)
        floatingChartWebView = webView
        renderPilotRemoteCurve(force = true)
        AppLog.i(TAG, "Pilot SVG curve floating window initialized")
    }

    /** 将 APP 使用的同一份清洗后甲烷数据同步到 Pilot 浮窗。 */
    @Synchronized
    internal fun updatePilotFloatingTelemetry(session: Long, record: Ch4PayloadJsonDTO) {
        if (_pilotSession.value != session || !_pilotConnected.value) return
        val ch4Values = record.cleanCh4.ifEmpty { record.ch4 }
        val cdValues = record.cleanCd.ifEmpty { record.cd }.map(Int::toDouble)
        if (ch4Values.isEmpty() && cdValues.isEmpty()) return

        val first = floatingCh4History.isEmpty() && floatingCdHistory.isEmpty()
        appendFloatingSamples(floatingCh4History, ch4Values)
        appendFloatingSamples(floatingCdHistory, cdValues)
        if (first) floatingChartLastUpdatedAt.set(0L)
        renderPilotRemoteCurve(force = false)
    }

    private fun clearFloatingSamples() {
        awaitingFirstSampleRender = true
        floatingCh4History.clear()
        floatingCdHistory.clear()
        floatingChartLastUpdatedAt.set(0)
    }

    @Synchronized
    internal fun setMethaneFloatingHealth(session: Long, health: MethaneHealth, reset: Boolean) {
        if (_pilotSession.value != session) return
        if (reset) clearFloatingSamples()
        floatingHealth = health
        if (_pilotConnected.value) renderPilotRemoteCurve(force = true)
    }

    private fun appendFloatingSamples(target: ArrayDeque<Double>, values: Collection<Number>) {
        values.forEach { value ->
            target.addLast(value.toDouble())
            while (target.size > FLOATING_CHART_POINT_COUNT) target.removeFirst()
        }
    }

    private fun renderPilotRemoteCurve(force: Boolean) = safeRun("MsdkRepository/renderMethaneCurve") {
        updatePilotRemoteCurve(force)
    }

    private fun updatePilotRemoteCurve(force: Boolean) {
        val webView = floatingChartWebView ?: return
        if (!_pilotConnected.value) return
        val now = SystemClock.elapsedRealtime()
        if (!force && now - floatingChartLastUpdatedAt.get() < 1_000L) return
        if (!force) floatingChartLastUpdatedAt.set(now)

        val ch4 = floatingCh4History.toList()
        val cd = floatingCdHistory.toList()
        val status = android.text.TextUtils.htmlEncode(floatingHealth.message(context))
        val axisMax = niceAxisMaximum((ch4 + cd).maxOrNull() ?: 0.0)
        val axisFormat = DecimalFormat("#,##0")
        data class ChartPoint(val x: Double, val y: Double)
        fun chartPoints(values: List<Double>): List<ChartPoint> {
            if (values.isEmpty()) return emptyList()
            return values.mapIndexed { index, value ->
                val x = 72.0 + 318.0 * index / (values.size - 1).coerceAtLeast(1)
                val y = 245.0 - value.coerceIn(0.0, axisMax) / axisMax * 225.0
                ChartPoint(x, y)
            }
        }
        fun smoothPath(values: List<Double>): String {
            val points = chartPoints(values)
            if (points.isEmpty()) return ""
            if (points.size == 1) {
                val point = points.first()
                return String.format(Locale.US, "M %.1f %.1f h 0.1", point.x, point.y)
            }
            val path = StringBuilder(String.format(Locale.US, "M %.1f %.1f", points[0].x, points[0].y))
            for (index in 0 until points.lastIndex) {
                val p0 = points[(index - 1).coerceAtLeast(0)]
                val p1 = points[index]
                val p2 = points[index + 1]
                val p3 = points[(index + 2).coerceAtMost(points.lastIndex)]
                val c1x = p1.x + (p2.x - p0.x) / 6.0
                val c1y = p1.y + (p2.y - p0.y) / 6.0
                val c2x = p2.x - (p3.x - p1.x) / 6.0
                val c2y = p2.y - (p3.y - p1.y) / 6.0
                path.append(String.format(Locale.US, " C %.1f %.1f %.1f %.1f %.1f %.1f", c1x, c1y, c2x, c2y, p2.x, p2.y))
            }
            return path.toString()
        }
        val grid = (0..5).joinToString("") { index ->
            val y = 245.0 - 225.0 * index / 5.0
            val label = axisFormat.format(axisMax * index / 5.0)
            "<line x1='72' y1='$y' x2='390' y2='$y' stroke='#667078' stroke-width='1'/>" +
                "<text x='64' y='${y + 6}' text-anchor='end' fill='white' font-size='18'>$label</text>"
        }
        val html = """
            <html><head><meta name='viewport' content='width=device-width,initial-scale=1'/></head>
            <body style='margin:0;background:#121518;overflow:hidden'>
            <svg xmlns='http://www.w3.org/2000/svg' width='100%' height='100%' viewBox='0 0 480 300' preserveAspectRatio='xMidYMin meet'>
              $grid
              <text x='85' y='42' fill='white' font-size='17'>$status</text>
              <path d='${smoothPath(ch4)}' fill='none' stroke='#f46d53' stroke-width='4' stroke-linejoin='round' stroke-linecap='round'/>
              <path d='${smoothPath(cd)}' fill='none' stroke='#62d9ab' stroke-width='4' stroke-linejoin='round' stroke-linecap='round'/>
              <rect x='78' y='273' width='22' height='24' fill='#f46d53'/><text x='108' y='295' fill='white' font-size='23'>甲烷</text>
              <rect x='222' y='273' width='22' height='24' fill='#62d9ab'/><text x='252' y='295' fill='white' font-size='23'>光强</text>
            </svg>
            </body></html>
        """.trimIndent()
        val url = "data:text/html;base64," + Base64.encodeToString(html.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val result = RemoteViewPageManager.getInstance().updateView(
            ViewPageType.FLOATING_BOX,
            webView.getId(),
            RemoteViewProperty.WEB_VIEW_URL,
            url
        )
        if (force) {
            AppLog.d(TAG, "Pilot SVG status redraw result=$result")
        } else {
            AppLog.d(TAG, "Pilot SVG curve update result=$result ch4=${ch4.size} cd=${cd.size}")
            if (awaitingFirstSampleRender && result == OperationResult.SUCCESS) {
                awaitingFirstSampleRender = false
                LogUtil.recordLog("methane_first_render session=${_pilotSession.value} elapsedRealtime=$now ch4=${ch4.size} cd=${cd.size}")
            }
        }
    }

    private fun niceAxisMaximum(value: Double): Double {
        if (value <= 0.0) return 10.0
        val targetStep = value * 1.05 / 5.0
        val magnitude = 10.0.pow(floor(log10(targetStep)))
        val normalized = targetStep / magnitude
        val niceStep = when {
            normalized <= 1.0 -> magnitude
            normalized <= 2.0 -> 2.0 * magnitude
            normalized <= 5.0 -> 5.0 * magnitude
            else -> 10.0 * magnitude
        }
        return ceil(value * 1.05 / niceStep) * niceStep
    }

    private fun clearPilotFloatingBox() {
        floatingChartWebView = null
        safeRun("MsdkRepository/clearPilotFloatingBox") {
            RemoteViewPageManager.getInstance().clearLayout(ViewPageType.FLOATING_BOX)
        }
    }

    private fun initAlarmBase() {
        // 初始化 vibrator
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }

        soundId = soundPool.load(context, R.raw.alarm_sound, 1)
    }

    fun alarmState(hasAlarm:Boolean) {
        debounceJob?.cancel()
        debounceJob = scope.safeLaunch("MsdkRepository/alarmState") {
            delay(debounceTime)
            if (hasAlarm && !isAlarmActive) {
                startAlarm()
                isAlarmActive = true
            } else if (!hasAlarm && isAlarmActive) {
                stopAlarm()
                isAlarmActive = false
            }
        }
    }

    fun triggerAlarmOnce() {
        safeRun("MsdkRepository/alarmVibration") { triggerVibration() }
        val stream = soundId?.let { soundPool.play(it, 1f, 1f, 1, 0, 1f) } ?: 0
        if (AppLog.APP_IS_DEBUG) AppLog.d("MethaneAlarm", "sound_stream=$stream")
    }

    fun triggerVibration() {
        vibrator?.vibrate(
            VibrationEffect.createOneShot(500, VibrationEffect.DEFAULT_AMPLITUDE)
        )
    }
    fun startAlarm() {
        startVibration()
        startSound()
    }

    fun stopAlarm() {
        stopVibration()
        stopSound()
    }

    private fun startVibration() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vibrator = vm.defaultVibrator
        } else {
            vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }

        vibrator?.vibrate(VibrationEffect.createWaveform(vibrationPattern, 0)) // 0 表示循环
    }

    private fun stopVibration() {
        vibrator?.cancel()
    }
    private fun startSound() {
        if (mediaPlayer == null) {
            mediaPlayer = MediaPlayer.create(context, R.raw.alarm_sound).apply {
                isLooping = true
                start()
            }
        } else if (!mediaPlayer!!.isPlaying) {
            mediaPlayer!!.start()
        }
    }

    private fun stopSound() {
        mediaPlayer?.let {
            if (it.isPlaying) it.stop()  // 停止播放，但不释放
        }
    }

    fun releaseAlarm() {
        stopVibration()
        mediaPlayer?.release()  // 只有释放才真正销毁
        mediaPlayer = null
    }

    fun vibratePhone() {
//        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
//            // Android API 31及以上使用VibratorManager
//            val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
//            val vibrator = vibratorManager.defaultVibrator
//            val effect = VibrationEffect.createOneShot(500, VibrationEffect.DEFAULT_AMPLITUDE)
//            vibrator.vibrate(effect)
//        } else {
//            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
//            if (vibrator.hasVibrator()) {
//                // Android API 30及以下使用Vibrator
//                @Suppress("DEPRECATION")
//                vibrator.vibrate(500)
//            }
//
//        }
    }

    fun alarmSound() {
//        val mediaPlayer = MediaPlayer.create(context, R.raw.alarm_sound)
//        mediaPlayer.start()
//        mediaPlayer.setOnCompletionListener {
//            mediaPlayer.release() // 释放资源
//        }
    }
}
