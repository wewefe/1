package com.kingfisheruav.uavbase

//import com.kingfisheruav.uavbase.models.BaseInfoVM
//import com.kingfisheruav.uavbase.models.BaseInfoVmFactory
import android.app.Application
import android.app.Activity
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import androidx.lifecycle.ViewModelStore
import com.kingfisheruav.uavbase.services.MsdkRepository
import com.kingfisheruav.uavbase.repository.PayloadRepository
import dagger.Lazy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import com.kingfisheruav.uavbase.utils.PilotActivityTracker
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.LogUtil
import com.kingfisheruav.uavbase.utils.safeRun
import com.kingfisheruav.uavbase.utils.ConfigConstant
import com.tencent.bugly.crashreport.CrashReport
import dagger.hilt.android.HiltAndroidApp
import dji.v5.common.utils.GeoidManager
import dji.v5.ux.util.SharedPreferencesManager
import javax.inject.Inject


@HiltAndroidApp
class ZkApplication: Application() {
    private val TAG = this::class.simpleName

    @Inject
    lateinit var msdkRepository: MsdkRepository

    @Inject lateinit var pilotPayload: Lazy<PayloadRepository>

    companion object {
        private const val DEFAULT_PLUGIN_ACTIVITY = "com.kingfisheruav.uavbase.MainActivity"
        private val pilotActivityTracker = PilotActivityTracker(DEFAULT_PLUGIN_ACTIVITY)

        val currentPilotActivityClassName: String
            get() = pilotActivityTracker.currentActivityClassName
    }

    // 共享的 ViewModelStore，生命周期与 Application 一致
    private val sharedViewModelStore by lazy { ViewModelStore() }

//    val uavProductHandleService by lazy {
//        UavProductHandleService(mqttManager)
//    }
//    @Inject
//    lateinit var uavProductHandleService: UavProductHandleService
//    @Inject
//    lateinit var messageRetryService: MessageRetryService
//
//    @Inject
//    lateinit var mqttManager: MqttManager

//    @Inject
//    lateinit var payloadService: PayloadService
//    @Inject
//    lateinit var historyService: HistoryService
//
//    @Inject
//    lateinit var waypointRecordService: WaypointRecordService
//
//    @Inject
//    lateinit var payloadWidgetRepository: PayloadWidgetRepository
//    val flyMediaVm: FlyMediaVm by lazy {
//        val entryPoint = EntryPointAccessors.fromApplication(this, FlyMediaVmEntryPoint::class.java)
//        entryPoint.getFlyMediaVm()
//    }
//
//    val payloadInfoVm: PayloadInfoVm by lazy {
//        val entryPoint = EntryPointAccessors.fromApplication(this, FlyMediaVmEntryPoint::class.java)
//        entryPoint.getPayloadInfoVM()
//    }
//    val flyMediaVm by lazy {
//        ViewModelProvider(sharedViewModelStore, FlyMediaVmFactory(this, messageRetryService, mqttManager, payloadService)).get(FlyMediaVm::class.java)
//    }

//    val payloadInfoVm by lazy {
//        ViewModelProvider(sharedViewModelStore, PayloadInfoVmFactory(this, mqttManager, historyService,messageRetryService, payloadService, payloadWidgetRepository)).get(PayloadInfoVm::class.java)

//        ViewModelProvider.AndroidViewModelFactory.getInstance(this).create(PayloadInfoVm::class.java)
//    }
//    val baseInfoVM by lazy {
//        ViewModelProvider(sharedViewModelStore, BaseInfoVmFactory(this,mqttManager,waypointRecordService)).get(BaseInfoVM::class.java)
//    }

//    // 全局MSDK注册状态
//    val msdkRegisterState = MutableStateFlow(false)

    // 静态布尔标记，用于判断服务是否在前台运行
//    companion object {
//        @JvmStatic
//        var isForegroundServiceRunning = false;
//    }
    // 前台服务注册状态：保障只注册一次
//    private var foregroundServiceInitState = false
    // 前台服务
//    private val djiListenServiceIntent by lazy {
//        Intent(this, ApplicationForegroundService::class.java).apply {
//            action = "DJI_LISTEN_SERVICE"
//        }
//    }

//    interface InitializationCallback {
//        fun onInitializationComplete(result: String)
//    }
//
//    private lateinit var initializationCallback: InitializationCallback
//
//    fun setInitializationCallback(callback: InitializationCallback) {
//        initializationCallback = callback
//    }

//    /**
//     * msdk重试参数
//     */
//    private var sdkRetryCount = 0
//    private var sdkResetRetryNum = 10

//    fun checkAndRegister() {
//        val context = this
//
//        AppLog.i(TAG, "start sdkmanager init ${baseInfoVM.hashCode()}")
//        MsdkRepository.registerSDK(context)
//        // 判断是否需要注册
//        GlobalScope.launch(Dispatchers.Main) {
//            SDKManager.getInstance().init(context, object : SDKManagerCallback {
//                override fun onInitProcess(event: DJISDKInitEvent?, totalProcess: Int) {
//                    AppLog.i(TAG, "onInitProcess: ")
//                    if (event == DJISDKInitEvent.INITIALIZE_COMPLETE) {
//                        CoroutineScope(Dispatchers.IO).launch {
//                            val registerStatusV = SDKManager.getInstance().isRegistered
//                            AppLog.i(TAG, "checkRegisterStatus $registerStatusV")
//                            if (registerStatusV) {
//                                return@launch
//                            }
//                            SDKManager.getInstance().registerApp()
//                        }
//                    }
//                }
//
//                override fun onRegisterSuccess() {
//                    AppLog.i(TAG, "onRegisterSuccess: ")
//                    baseInfoVM.updateRegisterStatus(true)
//                    msdkRegisterState.value = true
//                    // 获得msdk版本号
//                    baseInfoVM.updateMsdkVersion(SDKManager.getInstance().sdkVersion)
//                    // 启动大疆监听前台服务
////                    initForegroundService(context)
////                    if (::initializationCallback.isInitialized) {
////                        initializationCallback.onInitializationComplete("resiger")
////                    }
//
//                }
//
//                override fun onRegisterFailure(error: IDJIError?) {
//                    AppLog.i(TAG, "onRegisterFailure:  ${error}")
//                    baseInfoVM.updateRegisterStatus(false)
//                    msdkRegisterState.value = false
//
//                    // 增加重试
//                    if (sdkRetryCount > sdkResetRetryNum) {
//                        sdkRetryCount = 0;
//                    }
//                    val delayTime = 10000L * sdkRetryCount;
//
//                    AppLog.i(TAG, "retrySdkRegistry in $delayTime ms, retryCount=$sdkRetryCount")
//
//                    CoroutineScope(Dispatchers.IO).launch {
//                        delay(delayTime)
//                        AppLog.i(TAG, "retrySdkRegistry, retryCount=$sdkRetryCount")
//
//                        SDKManager.getInstance().registerApp();
//                    }
//                    sdkRetryCount++;
////                    destroyForegroundService(context)
//                }
//
//                override fun onProductConnect(productId: Int) {
//                    AppLog.i(TAG, "onProductConnect: ")
//                    baseInfoVM.updateRegisterStatus(true)
//                    msdkRegisterState.value = true
////                    initForegroundService(context)
//                }
//
//                override fun onProductDisconnect(productId: Int) {
//                    AppLog.i(TAG, "onProductDisconnect: ")
//                    baseInfoVM.updateRegisterStatus(false)
//                    msdkRegisterState.value = false
////                    destroyForegroundService(context)
//                }
//
//                override fun onProductChanged(productId: Int) {
//                    AppLog.i(TAG, "onProductChanged: ")
//
//                }
//
//                override fun
//                        onDatabaseDownloadProgress(current: Long, total: Long) {
//                    AppLog.i(TAG, "onDatabaseDownloadProgress: ${current / total}")
//                }
//            })
//        }
//    }

    override fun onCreate() {
        super.onCreate()
        LogUtil.init(this)
        LogUtil.recordLog("app_start version=${BuildConfig.VERSION_NAME} pid=${android.os.Process.myPid()}")
        AppLog.i(TAG, "onCreate pid=${android.os.Process.myPid()}")

        // Pilot 通过 ClientService 拉起插件进程时不会创建 MainActivity。
        // 必须在 Application 生命周期内初始化 REMOTE_PILOT，才能完成握手并创建浮窗。
        msdkRepository.checkAndRegisterSDK()

        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityResumed(activity: Activity) {
                pilotActivityTracker.markActivityResumed(activity.javaClass.name)
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityStarted(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })

        SharedPreferencesManager.init(applicationContext)
        // 定义后端服务地址
        ConfigConstant.initServerConfig(applicationContext)
        GeoidManager.getInstance().init(this)

        // Pilot and the app's foreground service share the payload listeners in the main process.
        val isMainProcess = if (android.os.Build.VERSION.SDK_INT >= 28) {
            getProcessName() == applicationInfo.processName
        } else {
            val manager = getSystemService(ACTIVITY_SERVICE) as android.app.ActivityManager
            manager.runningAppProcesses?.any {
                it.pid == android.os.Process.myPid() && it.processName == applicationInfo.processName
            } == true
        }
        if (isMainProcess) {
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                msdkRepository.payloadRuntimeRequired.collect { required ->
                    if (required) {
                        msdkRepository.checkAndRegisterSDK()
                        pilotPayload.get().startRuntime("Pilot or project telemetry")
                    } else {
                        safeRun("ZkApplication/stopPayloadRuntime") { pilotPayload.get().stopRuntime() }
                        msdkRepository.setRegisterState(false)
                    }
                }
            }
        }

//        checkAndRegister()


//        // 初始化mqtt服务
//        mqttManager.reconnectMqtt({})

        val appEnv = applicationContext.getString(R.string.app_env);

        // bugly
        CrashReport.initCrashReport(applicationContext, "ede66da8d0", if(appEnv == "debug"|| appEnv == "test") true else false);

        // 按照环境设置渠道
        CrashReport.setAppChannel(applicationContext, appEnv);
        //设置全局异常处理
        Thread.setDefaultUncaughtExceptionHandler(GlobalExceptionHandler());
    }

    override fun attachBaseContext(base: Context?) {
        super.attachBaseContext(base)
//        com.secneo.sdk.Helper.install(this)
        com.cySdkyc.clx.Helper.install(this)
    }

    /**
     * 获得网络情况
     */
    fun getNetworkType(): String? {
        val connectivityManager =
            this.baseContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

        val network = connectivityManager.activeNetwork
        val networkCapabilities = connectivityManager.getNetworkCapabilities(network)

        if (networkCapabilities != null) {
            if (networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                return "Wifi"
            }
            if (networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                return "4G"
            }
        }
        return "Unknown"
    }

    class GlobalExceptionHandler : Thread.UncaughtExceptionHandler {
        // 获取系统默认的异常处理器
        private val defaultHandler: Thread.UncaughtExceptionHandler? =
            Thread.getDefaultUncaughtExceptionHandler()

        override fun uncaughtException(thread: Thread, throwable: Throwable) {
            // 在这里处理异常，例如记录日志或上传到服务器
            AppLog.e("GlobalException", "Uncaught Exception: ", throwable)

            // 可以将异常信息保存到本地文件
            handleCrashInfo(throwable)

            // 调用默认的异常处理器（通常会导致应用崩溃）
            defaultHandler?.uncaughtException(thread, throwable)
        }

        fun handleCrashInfo(throwable: Throwable) {
            try {
                CrashReport.postCatchedException(throwable)
            } catch (e: java.lang.Exception) {
                AppLog.e("GlobalException", "Error saving crash info: ", e)
            }
        }
    }
}
