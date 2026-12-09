package com.kingfisheruav.uavbase

//import org.eclipse.paho.client.mqttv3.MqttMessage

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.SystemClock
import android.provider.Settings
import android.text.TextUtils
import android.util.DisplayMetrics
import android.view.MotionEvent
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowInsets
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavController
import com.kingfisheruav.uavbase.models.BaseInfoVM
import com.kingfisheruav.uavbase.models.FlyMediaVm
import com.kingfisheruav.uavbase.models.FlyVm
import com.kingfisheruav.uavbase.models.LocationVm
import com.kingfisheruav.uavbase.models.MainVm
import com.kingfisheruav.uavbase.models.MsdkInfoVm
import com.kingfisheruav.uavbase.models.PayloadInfoVm
import com.kingfisheruav.uavbase.models.WaypointMissionVm
import com.kingfisheruav.uavbase.models.enums.MapTypeEnum
import com.kingfisheruav.uavbase.navigations.AppNavigation
import com.kingfisheruav.uavbase.page.PilotReturnButton
import com.kingfisheruav.uavbase.repository.FlightRepository
import com.kingfisheruav.uavbase.repository.MediaRepository
import com.kingfisheruav.uavbase.repository.PayloadRepository
import com.kingfisheruav.uavbase.services.ApplicationForegroundService
import com.kingfisheruav.uavbase.services.AuthService
import com.kingfisheruav.uavbase.services.MessageRetryService
import com.kingfisheruav.uavbase.services.MqttManager
import com.kingfisheruav.uavbase.services.MsdkRepository
import com.kingfisheruav.uavbase.services.UavProductHandleService
import com.kingfisheruav.uavbase.ui.theme.UavbaseTheme
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.ConfigConstant
import com.kingfisheruav.uavbase.utils.ConstantUtil
import com.kingfisheruav.uavbase.utils.LogUtil
import com.kingfisheruav.uavbase.utils.MapUtils
import com.kingfisheruav.uavbase.utils.RetrofitClient
import com.kingfisheruav.uavbase.utils.safeLaunch
import com.tencent.bugly.crashreport.CrashReport
import dagger.hilt.android.AndroidEntryPoint
import dji.open.pilot.base.ui.NavigateAction
import dji.open.pilot.client.manager.ui.NavigateManager
import dji.sampleV5.modulecommon.models.LiveStreamVM
import dji.sampleV5.modulecommon.models.MSDKInfoModel
import dji.sdk.keyvalue.key.CameraKey
import dji.sdk.keyvalue.key.KeyTools
import dji.sdk.keyvalue.value.camera.CameraMode
import dji.sdk.keyvalue.value.camera.CameraType
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.sdk.keyvalue.value.common.EmptyMsg
import dji.sdk.keyvalue.value.remotecontroller.RemoteControllerType
import dji.v5.common.callback.CommonCallbacks
import dji.v5.common.callback.CommonCallbacks.CompletionCallback
import dji.v5.common.callback.CommonCallbacks.CompletionCallbackWithParam
import dji.v5.common.error.IDJIError
import dji.v5.manager.KeyManager
import dji.v5.manager.datacenter.livestream.LiveStreamManager
import dji.v5.manager.datacenter.livestream.StreamQuality
import dji.v5.ux.core.util.ViewUtil
import dji.v5.ux.mapkit.core.models.DJILatLng
import dji.v5.ux.util.SharedPreferencesManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.runningReduce
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.ResponseBody
import org.eclipse.paho.client.mqttv3.MqttMessage
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale
import javax.inject.Inject
import kotlin.math.roundToInt


val MainVmLocal = compositionLocalOf<MainVm> {
    error("empty")
}

val MsdkInfoVmLocal = compositionLocalOf<MsdkInfoVm> {
    error("empty")
}

val PayloadInfoVmLocal = compositionLocalOf<PayloadInfoVm> {
    error("empty")
}

val LocationVmLocal = compositionLocalOf<LocationVm> {
    error("empty")
}

val FlyMediaVmLocal = compositionLocalOf<FlyMediaVm> {
    error("empty")
}

val LiveStreamVmLocal = compositionLocalOf<LiveStreamVM> {
    error("empty")
}

val WaypointMissionVmLocal = compositionLocalOf<WaypointMissionVm> {
    error("empty")
}

val BaseInfoVmLocal = compositionLocalOf<BaseInfoVM> {
    error("empty")
}

val FlyVmLocal = compositionLocalOf<FlyVm> {
    error("empty")
}
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    companion object {
        private const val REQUEST_CODE_POST_NOTIFICATIONS = 1001
        private const val MIN_SPLASH_DURATION_MS = 2_000L
    }

    /**
     * 最后一次消息和时间
     */
    private var lastReceiveData:ByteArray? = null
    private var lastReceiveTime:Long? =null

    private val TAG = this::class.simpleName

    @Inject
    lateinit var authService: AuthService;

    val baseInfoVM: BaseInfoVM by viewModels()

    @Inject
    lateinit var msdkRepository: MsdkRepository

    @Inject
    lateinit var mqttManager: MqttManager;

    @Inject
    lateinit var messageRetryService: MessageRetryService
    val mainVm: MainVm by viewModels();

    val flyMediaVm: FlyMediaVm  by viewModels()

    val payloadInfoVm: PayloadInfoVm  by viewModels()

    val flyVm: FlyVm by viewModels()
//    // 飞行记录相机关联的数据对象
//    val flyMediaVm by lazy {
//        (application as ZkApplication).flyMediaVm
//    }
//    val flyMediaVm: FlyMediaVm by viewModels();
    val msdkInfoVm: MsdkInfoVm by viewModels()
    private val msdkInfoModel: MSDKInfoModel = MSDKInfoModel()
//    val payloadInfoVm: PayloadInfoVm by viewModels()
//    val payloadInfoVm by lazy {
//        (application as ZkApplication).payloadInfoVm
//    }

    @Inject
    lateinit var payloadRepository: PayloadRepository

    @Inject
    lateinit var flightRepository: FlightRepository

    @Inject
    lateinit var mediaRepository: MediaRepository
    // h20相机负载位置
    private var h20PayloadComponentIndexType:ComponentIndexType? = null
//    private var hasListenH20: Boolean = false

    private val locationVm: LocationVm by viewModels();

    val liveStreamVm: LiveStreamVM by viewModels();

    //航线对象
    val waypointMissionVm: WaypointMissionVm by viewModels();

    lateinit var navController: NavController

//    lateinit var apkFile: File
    private var apkFile:File? = null

//    // 飞行数据监听器
//    private val flightStateFlowModel = FlightStateFlowModel()
//    private var flightStateJob: Job? = null

    // 处理远程控制类
    @Inject
    lateinit var uavProductHandleService: UavProductHandleService
//    val uavProductHandleService by lazy {
//        (application as ZkApplication).uavProductHandleService
//    }

    private var locationManager: LocationManager? = null
    private var locationListener: LocationListener? = null
    // 最后定位的时间
    private var lastPositionTime:Long? = null

    private var hasExecRegiste = false
    // 负载角度调整中
    private var gimbalAdjusting = false
    private var appBindStatusJob: Job? = null

    private val hasInitCameraListenKeys = mutableListOf<ComponentIndexType>()

//    lateinit var openDocumentTreeLauncher: ActivityResultLauncher<Intent?>
    var openDocumentTreeType:Int? = null

//    fun getFlightStateFlowModel():FlightStateFlowModel {
//        return flightStateFlowModel
//    }

    fun getPayloadVm():PayloadInfoVm {
        return payloadInfoVm
    }

    /**
     * apk安装
     */
    private val installLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
       AppLog.d(TAG, "installApk result $result")
       if (result.resultCode != Activity.RESULT_CANCELED && result.resultCode != Activity.RESULT_OK) {
            lifecycleScope.launch(Dispatchers.Main) {
                mainVm.downloadProgress.value = 0f
            }
        }
    }

    private fun keepSplashScreenForMinimumDuration(startTime: Long) {
        val contentView = findViewById<View>(android.R.id.content)
        contentView.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (SystemClock.uptimeMillis() - startTime < MIN_SPLASH_DURATION_MS) {
                    return false
                }

                if (contentView.viewTreeObserver.isAlive) {
                    contentView.viewTreeObserver.removeOnPreDrawListener(this)
                }
                return true
            }
        })
    }


    @SuppressLint("CheckResult")
    override fun onCreate(savedInstanceState: Bundle?) {
        val splashStartTime = SystemClock.uptimeMillis()
        val context =this
        super.onCreate(savedInstanceState)
        keepSplashScreenForMinimumDuration(splashStartTime)

//        // 启动前台服务(冗余操作)
//        if (msdkRepository.registerState.value) {
//            MsdkRepository.startForegroundService();
//        }
//        startForegroundServiceSafe();
//        // 检查设置的语言
//        applyUserLanguage()
        this.window.decorView.setBackgroundColor(Color.White.toArgb())
        AppLog.i("MainActivity", "baseInfoVM hashcode ${baseInfoVM.hashCode()}")

        computeScreen();

        mainVm.flyMediaVm = flyMediaVm
        mainVm.baseInfoVM = baseInfoVM
        mainVm.payloadInfoVm = payloadInfoVm
        mainVm.mainActivity = this

        flyMediaVm.mainVm = mainVm
        mqttManager.messageRetryService = messageRetryService

        uavProductHandleService.mainActivity = this
//        uavProductHandleService.flightStateFlowModel = flightStateFlowModel

        liveStreamVm.zkApplication= application as ZkApplication
        waypointMissionVm.baseInfoVM = baseInfoVM
        // 定义布局
        setContent {
            CompositionLocalProvider(
                MainVmLocal provides mainVm,
                MsdkInfoVmLocal provides msdkInfoVm,
                PayloadInfoVmLocal provides payloadInfoVm,
                LocationVmLocal provides locationVm,
                FlyMediaVmLocal provides flyMediaVm,
                LiveStreamVmLocal provides liveStreamVm,
                WaypointMissionVmLocal provides waypointMissionVm,
                BaseInfoVmLocal provides baseInfoVM,
                FlyVmLocal provides flyVm,
            ) {
                UavbaseTheme {
                    Box {
                        AppNavigation { navController = it }
                        if (Build.MODEL.equals("DJI RC PLUS 2", ignoreCase = true) ||
                            baseInfoVM.rcType.value == RemoteControllerType.DJI_RC_PLUS_2
                        ) {
                            PilotReturnButton(onClick = ::returnToPilot)
                        }
                    }
                }
            }
        }

        baseObserver()

        keepScreen()
        fullScreen();
        msdkInfoVm.setSdkVersion(msdkInfoModel.getSDKVersion());
//        // 注释定时任务
//        timerDo()

        appInfoInit()

        permisssionAsk();

//        val myApplication = application as MyApplication
//        myApplication.setInitializationCallback(this)

        //监听是否需要更新字段的变化，如果需要更新跳转到更新页面
        listenAppUpdate()
        // 检查是否需要升级
        lifecycleScope.launch {
            mainVm.checkAppUpdate(context)
        }

//        openDocumentTreeLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {result ->
//            if (result.resultCode == Activity.RESULT_OK) {
//                val data:Intent? = result.data
//                data?.let{
//                    it.data?.let{
//                        if (openDocumentTreeType == 1) {
//                            lifecycleScope.launch(Dispatchers.IO) {
//                                payloadInfoVm.exportHistory(it, this@MainActivity)
//                            }
//                        }
//
//                    }
//                }
//            }
//        }


    }

    private fun returnToPilot() {
        fun launchPilotTask() {
            if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
            val intent = packageManager.getLaunchIntentForPackage("com.dji.industry.pilot")
            if (intent != null) {
                try {
                    startActivity(intent)
                    return
                } catch (e: android.content.ActivityNotFoundException) {
                    AppLog.w(TAG, "Pilot launcher unavailable: ${e.message}")
                }
            }
            android.widget.Toast.makeText(this, R.string.pilot_unavailable, android.widget.Toast.LENGTH_SHORT).show()
        }

        if (!msdkRepository.pilotConnected.value) {
            launchPilotTask()
            return
        }
        NavigateManager.getInstance().navigateToPage(NavigateAction(NavigateAction.Value.PILOT_DEFAULT),
            object : CompletionCallback {
                override fun onSuccess() = Unit
                override fun onFailure(error: IDJIError) {
                    AppLog.w(TAG, "Return to Pilot failed: ${error.errorCode()}")
                    runOnUiThread { launchPilotTask() }
                }
            })
    }

    /**
     * 观察者注册
     */
    fun baseObserver() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
//                // 判断飞机是否上线
//                launch{
//                    snapshotFlow{ baseInfoVM.flightConnection.value }.runningReduce{previous, current ->
//                        AppLog.i(TAG, "snapshotflow flightConnection current $current previous $previous")
//                        current
//                    }.collect{ flightConnection ->
//                        // 定义负载数据为默认值
//                        AppLog.i(TAG, "snapshotflow flightConnection $flightConnection")
//                        if (flightConnection) {
//                            mainVm.setShowFPV(true)
//                        } else {
//                            mainVm.setShowFPV(false)
//                        }
//                    }
//                }

//                // 监听负载map的变化
//                launch{
//                    snapshotFlow{ baseInfoVM.payloadMapChangeState.value }.debounce(300).collect{
//                        // 如果有变化重新计算负载类型等
//                        val currentMap = baseInfoVM.payloadMap.toMutableMap()
//                        currentMap.forEach { componentIndex, payloadDTO ->
//                            // 验证是否h20
//                            checkIsH20AndDo(payloadDTO)
//                        }
//                    }
//                }

                // 监听飞机是否起飞状态：比较前后值
                launch{
                    snapshotFlow{ baseInfoVM.isFlying.value }.runningReduce{previous, current ->
                        AppLog.i(TAG, "snapshotflow isFlying current $current previous $previous")
                        if (current != previous) LogUtil.recordLog("flight_state flying=$current previous=$previous")
                        if (current == false) {
                            // 降落重置版本号(原来是飞行状态时)
                            if (previous == true) {
                                // 降落时提醒用户已完成一次飞行任务，可以跳转到历史记录
                                flightRepository.uavInfo.value?.let{
                                    payloadInfoVm.setRemindTaskVersion(it.version)
                                }
//                                baseInfoVM.flightStateFlowModel.flightStateDTO.version?.let{
//                                    payloadInfoVm.setRemindTaskVersion(it)
//                                }
                                // 此处清除版本号时应该清除地图的元素
                                flightRepository.clearVersion()
//                                baseInfoVM.flightStateFlowModel.clearVersion()
                                try {
                                    mainVm.mapDataObj = null
                                    mainVm.clearMapData()
//                                    mainVm.mapDataList.clear()
                                    MapUtils.clearMapAddMarker()
                                    MapUtils.clearDrawTilesMap()
//                                    MapUtils.drawTilesMap.clear()
                                }catch (ignore:Exception){

                                }
                                // 触发版本号初始化
                                flightRepository.initVersion()
//                                baseInfoVM.flightStateFlowModel.initVersion()

                                // 触发上传媒体文件
                                flyMediaVm.setEnableSyncData(true)
                            }
                        } else {
                            // 此处增加判断，如果处于查看历史状态；则将历史数据关闭
                            lifecycleScope.launch {
                                payloadInfoVm.setShowCh4History(false)
                                mainVm.mapDataStatus.value = 1
                            }
                        }
                        // 触发直播状态变化
                        handleFlyingChange(previous, current)
                        current
                    }.collect{currentV ->

                    }
                }

                // 监听版本号变化
//                launch{
//                    snapshotFlow{ payloadInfoVm.dataVersion.value}.runningReduce{previous, current ->
//                        if(current != previous) {
//
//                        }
//                        current
//                    }.debounce(300).collect{}
//                }

                // 监听甲烷数据库对象，触发mainvm地图数据变化
                launch(Dispatchers.IO){
                    payloadRepository.ch4PayloadDbRecord.collect{ current ->
                        if (current != null) {
                            // 此处增加到mapDataList需要判断地图是否是实时状态
                            if (mainVm.mapDataStatus.value == 1) {
                                mainVm.addMapData(current)
//                                mainVm.mapDataList.add(current)
                            }
                        }
                    }
                }
//                launch{
//                    snapshotFlow{ payloadRepository.mapDataChange.value}.collect{current ->
//                        if (current != null) {
//                            // 此处增加到mapDataList需要判断地图是否是实时状态
//                            if (mainVm.mapDataStatus.value == 1) {
//                                mainVm.mapDataList.add(current)
//                            }
//                        }
//
//                    }
//                }

                // 监听甲烷历史数据显示状态
                launch{
                    snapshotFlow{ payloadInfoVm.showCh4History.value}.collect{current ->
                        if (current == true) {
                            waypointMissionVm.setWaypointLibShow(false)
                        }

                    }
                }

                // 监听触发告警消息的地图绘制动作
                launch{
                    snapshotFlow{ payloadInfoVm.triggerDrawMap.value}.collect{current ->
                       current?.let{
                           mainVm.triggerMapDrawV2(current)
                       }
                    }
                }

            }
        }
    }



    /**
     * 处理飞行状态切换：直播状态的变化
     */
    fun handleFlyingChange(previous:Boolean?,current: Boolean?) {
        val flyToLiveStreaming = SharedPreferencesManager.getBooleanData("fly_auto_live_stream", false)
        val flyToRecording = SharedPreferencesManager.getBooleanData("fly_auto_recording", false)
        if (current == true && previous == false) {
            // 起飞
            if (flyToLiveStreaming) {
                // 开启直播
                LiveStreamManager.getInstance().liveStreamQuality = StreamQuality.SD
                liveStreamVm.currentCameraIndex.value?.let{
                    lifecycleScope.safeLaunch("MainActivity/startPushStream") {
                        liveStreamVm.startPushStream(it)
//                        if(liveStreamVm.startPushStream(it)) {
//                            liveStreamVm.setIsLiving(true)
//                            liveStreamVm.syncStreamingStart()
//                        }

                    }

                }
//                liveStreamVm.startCameraStream(object: CompletionCallback {
//                    override fun onSuccess() {
//                        flyMediaVm.setIsStreaming(true)
//                        liveStreamVm.syncStreamingStart()
//
//                    }
//
//                    override fun onFailure(p0: IDJIError) {
//                    }
//                })
            }
            if (flyToRecording) {
                // 切换录像模式，开启录像
                KeyManager.getInstance()
                    .setValue(KeyTools.createKey(CameraKey.KeyCameraMode),
                        CameraMode.VIDEO_NORMAL,
                        object : CompletionCallback {
                            override fun onSuccess() {
                                // 开启录像
                                KeyManager.getInstance().performAction(KeyTools.createKey(CameraKey.KeyStartRecord),
                                    object:CompletionCallbackWithParam<EmptyMsg>{
                                        override fun onSuccess(p0: EmptyMsg?) {
                                        }

                                        override fun onFailure(p0: IDJIError) {
                                        }

                                    })
                            }
                            override fun onFailure(p0: IDJIError) {
                            }
                        })
            }
        } else if (current == false && previous == true) {
            // 降落
            if (flyToLiveStreaming) {
                liveStreamVm.currentCameraIndex.value?.let {
                    lifecycleScope.safeLaunch("MainActivity/stopPushStream") {
                        if (liveStreamVm.stopPushStream(it)) {
                            liveStreamVm.setIsLiving(false)
                            liveStreamVm.syncStreamingStop()
                        }
                    }
                }
//                // 关闭直播
//                liveStreamVm.stopCameraStream(object: CompletionCallback {
//                    override fun onSuccess() {
//                        flyMediaVm.setIsStreaming(false)
//                        liveStreamVm.syncStreamingStop()
//                    }
//
//                    override fun onFailure(p0: IDJIError) {
//                    }
//                })
            }
            if (flyToRecording) {
                // 关闭录像
                KeyManager.getInstance().performAction(KeyTools.createKey(CameraKey.KeyStopRecord),
                    object:CompletionCallbackWithParam<EmptyMsg>{
                        override fun onSuccess(p0: EmptyMsg?) {
                        }

                        override fun onFailure(p0: IDJIError) {
                        }

                    })
            }
            // 触发查询是否有待上传数据，如果有提醒用户进行上传
//            triggerDataSyncRemind()
        }
    }

//    override fun attachBaseContext(newBase: Context?) {
//        super.attachBaseContext(generaContextWithLocal())
//    }

    fun listenAppUpdate() {
//        mainVm.appNeedUpdate.observe(this) {
//            if (it) {
//                // 跳转到更新页面
//                navController.navigate("appUpdatePage")
//            }
//        }
    }


//    @RequiresApi(Build.VERSION_CODES.O)
//    override fun onInitializationComplete(result: String) {
//        AppLog.i(TAG, "onInitializationComplete result $result")
//        // 在这里更新 UI，展示初始化结果
//        // 更新UI的操作
//        lifecycleScope.launch(Dispatchers.Main) {
//            mainVm.setRegisterStatus(true)
//        }
//        registListener(true)
//    }

    private fun permisssionAsk() {

        requestPermissions(
            arrayOf(
                android.Manifest.permission.ACCESS_COARSE_LOCATION,
                android.Manifest.permission.ACCESS_FINE_LOCATION,
                android.Manifest.permission.ACCESS_BACKGROUND_LOCATION
            ), 100
        )
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)


    }

    /**
     * 获得应用信息写入viewmodel
     */
    private fun appInfoInit() {
        val pInfo = packageManager.getPackageInfo(packageName, 0)

        ConfigConstant.appPackageName = packageName
        val appName = packageManager.getApplicationLabel(pInfo.applicationInfo).toString()
        mainVm.appName.value = appName
        ConfigConstant.appName = appName
        ConfigConstant.appVersion = pInfo.versionName
        ConfigConstant.androidVersion = Build.VERSION.SDK_INT.toString()
        ConfigConstant.androidModel = Build.MODEL
        ConfigConstant.androidManufacturer = Build.MANUFACTURER
        mainVm.appVersion.value = pInfo.versionName
    }


    private fun computeScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val windowMetrics = windowManager.currentWindowMetrics
            val bounds = windowMetrics.bounds
            val density = windowMetrics.density
            val screenWidthPx = bounds.width()
            val screenHeightPx = bounds.height()
            mainVm.fullScreenWidthPx.value = screenWidthPx;
            mainVm.fullScreenHeightPx.value = screenHeightPx;
            mainVm.fullScreenWidth.value = (screenWidthPx / density).roundToInt().dp;
            mainVm.fullScreenHeight.value = (screenHeightPx / density).roundToInt().dp;
        } else {
            val displayMetrics = DisplayMetrics()
            windowManager.defaultDisplay.getMetrics(displayMetrics)
            val screenWidthPixels = displayMetrics.widthPixels
            val screenHeightDp = displayMetrics.heightPixels;
            val density = resources.displayMetrics.density

            mainVm.fullScreenWidthPx.value = screenWidthPixels;
            mainVm.fullScreenHeightPx.value = screenHeightDp;
            mainVm.fullScreenWidth.value = (screenWidthPixels / density).roundToInt().dp;
            mainVm.fullScreenHeight.value = (screenHeightDp / density).roundToInt().dp;
        }
    }

//    private fun timerDo() {
//        val alarmManager = this.getSystemService(Context.ALARM_SERVICE) as AlarmManager
//        val intent = Intent(this, MainReceiver::class.java)
//        val pendingIntent =
//            PendingIntent.getBroadcast(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
//        val intervalMillis = 60000 // 间隔时间，单位为毫秒（这里是一分钟）
//
//        val triggerAtMillis = System.currentTimeMillis() // 触发时间为当前时间加上间隔时间
//
//        alarmManager.setRepeating(
//            AlarmManager.RTC_WAKEUP,
//            triggerAtMillis,
//            intervalMillis.toLong(),
//            pendingIntent
//        )
//    }

//    private fun isHarmonyOS(): Boolean {
//        val manufacturer = Build.MANUFACTURER
//        return manufacturer.equals("huawei", ignoreCase = true)
//                && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M // 假设 HarmonyOS 的 API 级别大于等于 Android 6.0
//    }

    private fun keepScreen() {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun fullScreen() {

        if (!isTaskRoot) {
            if (intent.hasCategory(Intent.CATEGORY_LAUNCHER) && Intent.ACTION_MAIN == intent.action) {
                finish()
                return
            }
        }

        supportActionBar?.hide()


        try {

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.insetsController?.let { controller ->
                    controller.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                }
            } else {
                window.decorView.apply {
                    systemUiVisibility = (
                            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                                    or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                                    or View.SYSTEM_UI_FLAG_FULLSCREEN
                                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            )
                }
            }

        } catch (e: Exception) {
            AppLog.e("Oncreate", "full screen error ${e.message}", e)
        }
    }

//    private fun clearListener() {
//        ProductKey.KeyProductType.create().cancelListen();
//
//        destroyPayloadListener()
////        PayloadCenter.getInstance().payloadManager.forEach {
////            it.value.clearAllPayloadDataListener()
////            it.value.clearAllPayloadWidgetInfoListener()
////            it.value.clearAllPayloadBasicInfoListener()
////        }
//
//        RemoteControllerKey.KeyMultiControlChannel.create().cancelListen()
//
//        CameraKey.KeyCameraType.create(ComponentIndexType.LEFT_OR_MAIN).cancelListen()
//        CameraKey.KeyCameraType.create(ComponentIndexType.UP).cancelListen()
//        CameraKey.KeyCameraType.create(ComponentIndexType.RIGHT).cancelListen()
//
//        // 开始监听前先注销之前的监听器
//        KeyIsRecording.create(ComponentIndexType.UP).cancelListen()
//        KeyIsRecording.create(ComponentIndexType.RIGHT).cancelListen()
//        KeyIsRecording.create(ComponentIndexType.LEFT_OR_MAIN).cancelListen()
//
//        KeyManager.getInstance().cancelListen(this)
//
//        KeyManager.getInstance().cancelListen(KeyTools.createKey(GimbalKey.KeyConnection))
//        KeyManager.getInstance().cancelListen(KeyTools.createKey(GimbalKey.KeyGimbalMode))
//        KeyManager.getInstance()
//            .cancelListen(KeyTools.createKey(GimbalKey.KeyGimbalCalibrationStatus))
//
////        hasListenH20 = false
//
//
//        mainVm.appNeedUpdate.removeObservers(this)
//
//        hasInitCameraListenKeys.clear()
//
//
//    }

//    private fun convertProductType(souceProductType:ProductType?):ProductType? {
//        return souceProductType
////        return when(souceProductType) {
////            ProductType.NOT_SUPPORTED_10 -> ProductType.DJI_MAVIC_3_ENTERPRISE_SERIES
////            else -> souceProductType
////        }
//    }

    // 注册飞行控制组件依赖
    @RequiresApi(Build.VERSION_CODES.O)
//    private fun registListener(registerStatus: Boolean = false) {
//
//        if (!registerStatus && baseInfoVM.registerStatus.value != true) {
//            return
//        }
//
//        if (hasExecRegiste) {
//            return
//        }
//        hasExecRegiste = true;
//        // 开始飞行数据监听
//        GlobalScope.launch(Dispatchers.IO) {
//            delay(4000)
////            startFlightStateFlowListener()
//        }
//        AppLog.i(TAG, "registListener start other listener")
////        return
//        // 初始设置中国区域
////        AreaCodeManager.getInstance().areaCode.areaCode = AreaCode.CHINA.code
////        AreaCodeManager.getInstance().areaCode.areaCodeEnum = AreaCode.CHINA
////        AreaCodeManager.getInstance().updateAreaCode(AreaCode.CHINA.code)
////        UASRemoteIDManager.getInstance().setUASRemoteIDAreaStrategy(AreaStrategy.CHINA_STRATEGY)
//        var hasInit = true
//        val productType = ProductKey.KeyProductType.create().get()
//        productType?.let {
//            // 增加机型转换
//            var productType = convertProductType(it)
//
//            // 定义负载数据为默认值
//            lifecycleScope.launch {
//                mainVm.resetPayloadList();
//            }
//            if (productType == ProductType.UNKNOWN || ProductType.UNRECOGNIZED == productType) {
//                lifecycleScope.launch {
//                    mainVm.setShowFPV(false)
////                    msdkInfoVm.setProductType(ProductType.UNRECOGNIZED)
//                    // 注销监听
//                    destroyPayloadListener();
//                    // 注销飞行数据版本号
//                    flightStateFlowModel.resetData()
//                    flightStateFlowModel.clearVersion()
//                }
//            } else {
//                // 定义飞行器类型
//                lifecycleScope.launch {
//
////                    msdkInfoVm.setProductType(productType!!)
//                    destroyPayloadListener();
//                    // 监听负载变化
//                    delay(1500)
//                    initPayloadListener();
//                    mainVm.setShowFPV(true)
//                    // 初始化飞行数据版本号
//                    flightStateFlowModel.initVersion()
//                    flightStateFlowModel.resetData()
//                }
//            }
//        }
//        ProductKey.KeyProductType.create().listen(this) {
//
//            var productType = convertProductType(it)
//            LogUtil.recordLog("KeyProductType: $it $productType")
//            AppLog.i(TAG, "KeyProductType:$it $productType")
//            if (hasInit) {
//                hasInit = false
//                return@listen;
//            }
//            productType?.let { productTypeV ->
//                // 定义负载数据为默认值
//                lifecycleScope.launch {
//                    mainVm.resetPayloadList();
//                }
//                if (productTypeV == ProductType.UNKNOWN || ProductType.UNRECOGNIZED == productTypeV) {
//                    lifecycleScope.launch {
//                        mainVm.setShowFPV(false)
////                        msdkInfoVm.setProductType(ProductType.UNRECOGNIZED)
//                        // 注销监听
//                        destroyPayloadListener();
//                        // 注销飞行数据版本号
//                        flightStateFlowModel.clearVersion()
//                        flightStateFlowModel.resetData()
//                    }
//                } else {
//                    // 定义飞行器类型
//                    lifecycleScope.launch {
////                        msdkInfoVm.setProductType(productTypeV)
//                        destroyPayloadListener();
//                        // 监听负载变化
//                        delay(1500)
//                        initPayloadListener();
//                        mainVm.setShowFPV(true)
//                        flightStateFlowModel.resetData()
//                        // 初始化飞行数据版本号
//                        flightStateFlowModel.initVersion()
//                    }
//                }
//            }
//        }
//        // 监听遥控器的gps经纬度，定义到响应对象中
//        listenRcGpsInfo()
//        // 云台连接状态监听
//        KeyManager.getInstance()
//            .listen(KeyTools.createKey(GimbalKey.KeyConnection), this) { _, v1 ->
//                mainVm.setGimbalConnected(v1 ?: false)
//            }
//        // 云台模式状态监听
//        KeyManager.getInstance()
//            .listen(KeyTools.createKey(GimbalKey.KeyGimbalMode), this) { _, v1 ->
//                mainVm.setGimbalMode(v1)
//            }
//        // 云台校准状态监听
//        KeyManager.getInstance()
//            .listen(KeyTools.createKey(GimbalKey.KeyGimbalCalibrationStatus), this) { _, v1 ->
//                if (v1?.status == GimbalCalibrationState.IN_PROGRESS) {
//                    mainVm.setGimbalCalibrationStatus(true)
//                } else {
//                    mainVm.setGimbalCalibrationStatus(false)
//                }
//            }
//        // 监听遥控器多控频道类型
//        RemoteControllerKey.KeyMultiControlChannel.create().listen(this) {
//            AppLog.i(TAG, "KeyMultiControlChannel $it")
//            mainVm.remoteChannelTag.value = it;
//        }
//
////        // 监听飞行器起降
////        KeyManager.getInstance()
////            .listen(KeyTools.createKey(FlightControllerKey.KeyIsFlying), this) { p0, p1 ->
////                flyMediaVm.setIsFlying(p1)
//////                AppLog.i("startListen", "KeyIsFlying $p0  -> $p1")
////            }
//        // 监听录像状态（相机接入云台主负载页面）
////        KeyManager.getInstance()
////            .listen(KeyTools.createKey(KeyIsRecording), this) { p0, p1 ->
////                if (p1 != null) {
////                    flyMediaVm.setIsRecording(p1)
////                }
//////            AppLog.i("startListen", "KeyIsRecording $p0  -> $p1")
////            }
//
//
//    }

    /**
     * 监听遥控器gps数据
     */
    fun listenRcGpsInfo() {
        val context = this
        lifecycleScope.safeLaunch("MainActivity/listenRcGpsInfo", Dispatchers.Main) {
            // 定位无人机位置
            if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
                locationListener = object :
                    LocationListener {
                    override fun onLocationChanged(location: Location) {
                        // 获取到 GPS 位置信息
                        val latitude = location.latitude
                        val longitude = location.longitude
                        val altitude = location.altitude

                        // 输出或者使用经纬度信息
//                        AppLog.i("mainTeste","Latitude: $latitude, Longitude: $longitude, Altitude: $altitude")
                        val currentTime = System.currentTimeMillis()
                        if (lastPositionTime == null || currentTime - lastPositionTime!! >= 10000) {
                            val djiLatLng = DJILatLng(latitude, longitude, altitude)
                            locationVm.setRcLocation(djiLatLng)
                            SharedPreferencesManager.setRcLastLocation(djiLatLng)
                            lastPositionTime = currentTime
                        }
                    }

                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}

                    override fun onProviderEnabled(provider: String) {}

                    override fun onProviderDisabled(provider: String) {}
                }
                // 权限已授予
                locationManager?.requestLocationUpdates(LocationManager.GPS_PROVIDER, 0L, 0f, locationListener!!)
            } else {
                // 请求权限
                ActivityCompat.requestPermissions(context, arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION), 1)
            }
        }

    }

    fun stopApp(){
        // 取消gps监听器
        locationListener?.let { locationManager?.removeUpdates(it) }
    }

    /**
     * app start时初始化动作
     * 媒体库负责退出媒体模式。普通预览启动时调用 MediaManager.disable() 会在
     * REMOTE_PILOT 辅助影像开启时中断主云台图传。
     */
    fun initApp() {
        // 判断系统语言，定义默认的地图类型
        val configuration = this.resources.configuration
        val local:Locale = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
            configuration.locales.get(0)
        } else {
            configuration.locale
        }

        ConfigConstant.systemLanguage = local

        lifecycleScope.safeLaunch("MainActivity/initAppLanguage", Dispatchers.Main) {
            mainVm.updateSystemLanguage(local)

            // 定义是否使用实际位置
            SharedPreferencesManager.getBooleanData(ConstantUtil.USE_REAL_POSITION_KEY, false)
        }
        if (!SharedPreferencesManager.contains(ConstantUtil.SPM_MAP_TYPE)){
            if (local.language == Locale.SIMPLIFIED_CHINESE.language) {
                // 中文语言
                SharedPreferencesManager.setStringData(ConstantUtil.SPM_MAP_TYPE, MapTypeEnum.AMAP.name)
            } else {
                // 英文语言
                SharedPreferencesManager.setStringData(ConstantUtil.SPM_MAP_TYPE, MapTypeEnum.MAPBOX.name)
            }
        }
        AppLog.i("initApp", "local language $local ${local.language} " +
                "${local == Locale.CHINESE} ${local == Locale.SIMPLIFIED_CHINESE} ${local == Locale.CHINA} ${local == Locale.TRADITIONAL_CHINESE}")
        // 判断更新服务端地址
        checkUpdateServerAddr(local)
        // 查询甲烷过滤规则，定义到viewmodel中
        payloadInfoVm.syncFilterToBasic()
        // 定义是否使用实际位置
        payloadInfoVm.setMethaneUseRealPosition(SharedPreferencesManager.getBooleanData(ConstantUtil.USE_REAL_POSITION_KEY, false))
        // 甲烷扫描范围拉取-定义
        payloadInfoVm.setMethaneScanRange(SharedPreferencesManager.getIntData(
            ConstantUtil.SHARED_METHANE_SCAN_RANGE,
            ConstantUtil.DEFAULT_DATA_BLOCK_RANGE
        ))
        // 监听遥控器的gps经纬度，定义到响应对象中
        listenRcGpsInfo()

//        // 云台连接状态监听
//        KeyManager.getInstance()
//            .listen(KeyTools.createKey(GimbalKey.KeyConnection), this) { _, v1 ->
//                mainVm.setGimbalConnected(v1 ?: false)
//            }
//        // 云台模式状态监听
//        KeyManager.getInstance()
//            .listen(KeyTools.createKey(GimbalKey.KeyGimbalMode), this) { _, v1 ->
//                mainVm.setGimbalMode(v1)
//            }
//        // 云台校准状态监听
//        KeyManager.getInstance()
//            .listen(KeyTools.createKey(GimbalKey.KeyGimbalCalibrationStatus), this) { _, v1 ->
//                if (v1?.status == GimbalCalibrationState.IN_PROGRESS) {
//                    mainVm.setGimbalCalibrationStatus(true)
//                } else {
//                    mainVm.setGimbalCalibrationStatus(false)
//                }
//            }
        // 监听遥控器多控频道类型
//        RemoteControllerKey.KeyMultiControlChannel.create().listen(this) {
//            AppLog.i(TAG, "KeyMultiControlChannel $it")
//            mainVm.remoteChannelTag.value = it;
//        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            fullScreen()
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    override fun onStart() {
        super.onStart()
        AppLog.i(TAG, "onStart")
        LogUtil.recordLog("MainActivity start")
        startApplicationForegroundService()
        // app启动
        msdkRepository.setAppOpenState(true)
        payloadRepository.restartRuntimeIfNeeded("MainActivity.onStart")

//        baseInfoVM.waypointMissionVm = waypointMissionVm
//        baseInfoVM.mainVm = mainVm
        uavProductHandleService.initScope()


//        val registerStatusV = SDKManager.getInstance().isRegistered
//        if (registerStatusV) {
////            mainVm.setRegisterStatus(true)
//        }
//        registListener(registerStatusV);

        initApp()
        requestAppBindStatusOnStart()

    }

    private fun requestAppBindStatusOnStart() {
        appBindStatusJob?.cancel()
        if (!SharedPreferencesManager.getBooleanData(
                ConstantUtil.SPM_DEVICE_BIND_STATUS_QUERY_ENABLED_KEY,
                false
            )
        ) {
            AppLog.i(TAG, "skip app bind status polling because local binding status is disabled")
            return
        }
        appBindStatusJob = lifecycleScope.safeLaunch("MainActivity/requestAppBindStatusOnStart", Dispatchers.IO) {
            val pollIntervalMillis = 5000L
            val pollDurationMillis = 60_000L
            val pollEndTimeMillis = System.currentTimeMillis() + pollDurationMillis
            var attempt = 0
            var hasRequestedBindStatus = false

            while (System.currentTimeMillis() < pollEndTimeMillis) {
                if (!SharedPreferencesManager.getBooleanData(
                        ConstantUtil.SPM_DEVICE_BIND_STATUS_QUERY_ENABLED_KEY,
                        false
                    )
                ) {
                    AppLog.i(TAG, "stop app bind status polling because local binding status is disabled")
                    return@safeLaunch
                }
                if (hasRequestedBindStatus && mainVm.loginState.value == true) {
                    AppLog.i(TAG, "stop app bind status polling, device already bound")
                    return@safeLaunch
                }

                attempt++
                val remoteControllerSn = mainVm.refreshRemoteControllerBasicInfo(true).sn
                if (!remoteControllerSn.isNullOrBlank()) {
                    mqttManager.subscribeTopic()
                    var publishResult = mqttManager.requestDeviceBindingInfo(remoteControllerSn)
                    if (!publishResult) {
                        mqttManager.resetMqttClient()
                        withTimeoutOrNull<Boolean>(5000L) {
                            mqttManager.mqttConnectState.first { it }
                        }
                        mqttManager.subscribeTopic()
                        publishResult = mqttManager.requestDeviceBindingInfo(remoteControllerSn)
                    }
                    if (publishResult) {
                        hasRequestedBindStatus = true
                    }
                    AppLog.i(TAG, "app bind status poll attempt=$attempt sn=$remoteControllerSn result=$publishResult")
                } else {
                    AppLog.w(TAG, "remote controller sn is empty, app bind status poll attempt=$attempt")
                }

                val remainingMillis = pollEndTimeMillis - System.currentTimeMillis()
                if (remainingMillis <= 0L) break
                delay(minOf(pollIntervalMillis, remainingMillis))
            }

            AppLog.i(TAG, "app bind status polling finished after ${pollDurationMillis}ms")
        }
    }

    override fun onStop() {
        super.onStop()
        AppLog.i(TAG, "onStop")
        appBindStatusJob?.cancel()
        appBindStatusJob = null
        // app关闭
        msdkRepository.setAppOpenState(false)
        uavProductHandleService.destroy()
//        baseInfoVM.waypointMissionVm = null
//        clearListener()
        // 停止飞行数据监听
//        stopFlightStateFlowListener()
        hasExecRegiste = false
        stopApp()

    }

    override fun onPause() {
        super.onPause()
        AppLog.i(TAG, "onPause")
//        flyVm.mapWidget.value?.onPause()


    }

    override fun onResume() {
        super.onResume()
        AppLog.i(TAG, "onResume")

//        // 执行监听前先执行下清除监听
//        clearListener()
//        lifecycleScope.launch(Dispatchers.Main) {
//            delay(2000)
//            registListener()
//        }

        // 按键点击监听
        //compositeDisposable.add(ObservableInMemoryKeyedStore.getInstance()
        //                .addObserver(UXKeys.create(GlobalPreferenceKeys.GIMBAL_ADJUST_CLICKED))
        //                .observeOn(SchedulerProvider.ui())
        //                .subscribe(this::isGimableAdjustClicked));


    }

    override fun onDestroy() {
        super.onDestroy()
        AppLog.i(TAG, "onDestroy")
    }

    /**
     * 服务只在用户打开应用时启动；放到后台后继续运行，移除最近任务时由服务的
     * onTaskRemoved() 负责停止。
     */
    private fun startApplicationForegroundService() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                REQUEST_CODE_POST_NOTIFICATIONS
            )
        }

        ContextCompat.startForegroundService(
            this,
            Intent(this, ApplicationForegroundService::class.java).apply {
                action = "DJI_LISTEN_SERVICE"
            }
        )
    }

    private fun convertCameraType(cameraType: CameraType?):CameraType? {
        return cameraType
//        if (ProductType.DJI_MAVIC_3_ENTERPRISE_SERIES == msdkInfoVm.productType.value) {
//            return CameraType.M3T
//        } else {
//            return cameraType
//        }
    }

//    private fun destroyPayloadListener() {
//        AppLog.i("MainActivity", "payloadListener destroyPayloadListener")
//        // 重置负载状态数据
//        payloadInfoVm.setPayloadList(mutableListOf())
//        payloadInfoVm.setHasPayload(false)
//        payloadInfoVm.setPsdkCurrentType(null)
//        payloadInfoVm.setCurrentPayload(null)
//        // 清除负载监听
//        PayloadCenter.getInstance().payloadManager.forEach {
//            it.value.clearAllPayloadBasicInfoListener();
//            it.value.clearAllPayloadDataListener()
//            it.value.clearAllPayloadWidgetInfoListener()
//        }
//    }
//
//    fun checkAndListenCameraKeys(payloadDTO:PayloadDTO) {
//        if (hasInitCameraListenKeys.contains(payloadDTO.componentIndexType)) {
//            return
//        }
//        hasInitCameraListenKeys.add(payloadDTO.componentIndexType!!)
//        // 监听拍照状态
//        KeyManager.getInstance()
//            .listen(KeyTools.createKey(CameraKey.KeyIsShootingPhoto, payloadDTO.componentIndexType!!), this) { p0, p1 ->
//                if (p1 != null) {
//                   AppLog.d("checkAlarmTriggerPhoto", "4 listen Shooting photo status $p1 ${payloadDTO.componentIndexType}")
//
//                    // 判断如果负载版本号符合，不触发拍照
//                    if (payloadInfoVm.checkIsAppTakePhoto()) {
//                        flyMediaVm.setIsShooting(p1, payloadDTO.componentIndexType!!)
//                    }
//
//                }
////            AppLog.i("startListen", "KeyIsShootingPhoto $p0  -> $p1")
//            }
//        // 监听媒体文件数据
//        KeyManager.getInstance()
//            .listen(KeyTools.createKey(CameraKey.KeyNewlyGeneratedMediaFile, payloadDTO.componentIndexType!!), this) { p0, p1 ->
//                p1?.let {
//                   AppLog.d("checkAlarmTriggerPhoto", "4 listen mediaFile $p1 ${payloadDTO.componentIndexType}")
//
//                    if (it.type == MediaFileType.DNG || it.type == MediaFileType.JPEG) {
//                        // 照片(加入到队列首项对象列表中)
//                        flyMediaVm.handlePhotoGenerate(it, payloadDTO.componentIndexType!!)
//                    } else {
//                        // 视频
//                        flyMediaVm.addRecordingIndexList(it.index,payloadDTO.componentIndexType!!)
//                    }
//                }
////            AppLog.i("startListen", "KeyNewlyGeneratedMediaFile $p0  -> $p1")
//            }
//
//        KeyManager.getInstance()
//            .listen(KeyTools.createKey(CameraKey.KeyRecordingTime, payloadDTO.componentIndexType!!), this) { p0, p1 ->
//                p1?.let {
//                   AppLog.d("checkAlarmTriggerPhoto", "4 listen recording time $p1 ${payloadDTO.componentIndexType}")
//                    flyMediaVm.setRecordingTime(it,payloadDTO.componentIndexType!!)
//                }
////            AppLog.i("startListen", "KeyRecordingTime $p0  -> $p1")
//            }
//
//        KeyManager.getInstance()
//            .listen(KeyTools.createKey(KeyIsRecording, payloadDTO.componentIndexType!!), this) { p0, p1 ->
//                if (p1 != null) {
//                   AppLog.d("checkAlarmTriggerPhoto", "4 listen recording state $p1 ${payloadDTO.componentIndexType}")
//
//                    flyMediaVm.setIsRecording(p1, payloadDTO.componentIndexType!!)
//                }
////            AppLog.i("startListen", "KeyIsRecording $p0  -> $p1")
//            }
//
//        // 监听负载的psdk版本号
//        // psdk版本号验证
//        KeyManager.getInstance().listen(
//            KeyTools.createKey(
//                PayloadKey.KeyPayloadFirmwareVersion,
//                payloadDTO.componentIndexType!!
//            ), this
//        ) { _, v1 ->
//            payloadInfoVm.setPsdkVersion(if (v1 != null) {
//                v1.trim('\u0000')
//            } else {
//                ""
//            })
//        }
//    }

//    // 负载监听
//    @RequiresApi(Build.VERSION_CODES.O)
//    private fun initPayloadListener() {
//        payloadInfoVm.resetGimbalSpeedInitState();
//        AppLog.i("MainActivity", "payloacheckAndListenCameraKeysdListener initPayloadListener")
//        PayloadCenter.getInstance().payloadManager.forEach {
//            var listKey: Int = when (it.key) {
//                PayloadIndexType.LEFT_OR_MAIN -> 0
//                PayloadIndexType.RIGHT -> 1
//                PayloadIndexType.UP -> 2
//                PayloadIndexType.EXTERNAL -> 3
//                else -> 0
//            }
//            var componentIndexType = when (it.key) {
//                PayloadIndexType.LEFT_OR_MAIN -> ComponentIndexType.LEFT_OR_MAIN
//                PayloadIndexType.RIGHT -> ComponentIndexType.RIGHT
//                PayloadIndexType.UP -> ComponentIndexType.UP
//                PayloadIndexType.EXTERNAL -> ComponentIndexType.UP_TYPE_C
//                else -> null
//            }
//            it.value.addPayloadBasicInfoListener { payloadBasicInfo ->
//                AppLog.i(TAG, "payloadbasicinfo $payloadBasicInfo")
//
//
//                val payloadDTO = PayloadDTO(
//                    payloadIndexType = it.key,
//                    payloadIndexName = when (listKey) {
//                        0 -> resources.getString(R.string.mainPagePayloadIndex1)
//                        1 -> resources.getString(R.string.mainPagePayloadIndex2)
//                        2 -> resources.getString(R.string.mainPagePayloadIndex3)
//                        3 -> resources.getString(R.string.mainPagePayloadIndex4)
//                        else -> resources.getString(R.string.mainPagePayloadIndexOther)
//                    }
//                )
//                payloadDTO.isConnected = payloadBasicInfo.isConnected;
//                payloadDTO.isCamera = false;
//                payloadDTO.cameraType = null;
//                payloadDTO.productName = payloadBasicInfo.payloadProductName
//                payloadDTO.componentIndexType = componentIndexType
//                payloadDTO.payloadBasicInfo = payloadBasicInfo
//                mainVm.setPayLoadList(listKey, payloadDTO)
//
//                // 定义负载对象
//                if (payloadDTO.isConnected) {
//                    checkAndListenCameraKeys(payloadDTO)
//                    payloadInfoVm.addPayloadBasicInfo(payloadDTO)
//                } else {
//                    payloadInfoVm.removePayloadBasicInfo(payloadDTO)
//                }
//            }
//
//            // 监听widget
//            it.value.addPayloadWidgetInfoListener { payloadWidgetInfo ->
//
//
//                // 获得负载对应的组件，展示三方组件时使用；
//                payloadInfoVm.setPayloadWidgetInfoMap(it.key, payloadWidgetInfo)
//            }
//            // 监听数据
//            it.value.addPayloadDataListener { byteArray ->
//                // 获得负载的数据(组合分包)
//                handlePayloadData(byteArray);
//            }
//
//
//        }
//
//        // 摄像头位置监听
//        // 0
//        CameraKey.KeyCameraType.create(ComponentIndexType.LEFT_OR_MAIN).listen(this) {
//            var cameraType = convertCameraType(it)
//            if (cameraType == CameraType.PAYLOAD) {
//                return@listen
//            }
//            val payloadDTO = PayloadDTO(
//                payloadIndexType = PayloadIndexType.LEFT_OR_MAIN,
//                payloadIndexName = resources.getString(R.string.mainPagePayloadIndex1), componentIndexType = ComponentIndexType.LEFT_OR_MAIN
//            )
//            payloadDTO.isConnected = true;
//            payloadDTO.isCamera = true;
//            payloadDTO.cameraType = cameraType;
//
//            if (cameraType == null) {
//                payloadDTO.isConnected = false
//            }
//
//            var name = cameraType?.name ?: "Camera";
//            val nameAr = name.split("_")
//            if (nameAr.size > 1) {
//                name = nameAr[1];
//            }
//            if (CameraType.NOT_SUPPORTED == cameraType) {
//                name = "M3D"
//            }
//            // 如果产品名称无法识别，则使用飞机的型号
//            payloadDTO.productName = name
//            mainVm.mainPayloadType.value = name;
//            mainVm.setPayLoadList(0, payloadDTO)
//            checkIsH20AndDo(payloadDTO)
//            checkAndListenCameraKeys(payloadDTO)
//        }
//        // 1
//        CameraKey.KeyCameraType.create(ComponentIndexType.RIGHT).listen(this) {
//            if (it == CameraType.PAYLOAD) {
//                return@listen
//            }
//            val payloadDTO = PayloadDTO(
//                payloadIndexType = PayloadIndexType.RIGHT,
//                payloadIndexName = resources.getString(R.string.mainPagePayloadIndex2), componentIndexType = ComponentIndexType.RIGHT
//            )
//            payloadDTO.isConnected = true;
//            payloadDTO.isCamera = true;
//            payloadDTO.cameraType = it;
//            if (it == null) {
//                payloadDTO.isConnected = false
//            }
//            var name = it?.name ?: "Camera";
//            val nameAr = name.split("_")
//            if (nameAr.size > 1) {
//                name = nameAr[1];
//            }
//            payloadDTO.productName = name
//            mainVm.setPayLoadList(1, payloadDTO)
//            checkIsH20AndDo(payloadDTO)
//            checkAndListenCameraKeys(payloadDTO)
//
//        }
//        // 2
//        CameraKey.KeyCameraType.create(ComponentIndexType.UP).listen(this) {
//            if (it == CameraType.PAYLOAD) {
//                return@listen
//            }
//            val payloadDTO = PayloadDTO(
//                payloadIndexType = PayloadIndexType.UP,
//                payloadIndexName = resources.getString(R.string.mainPagePayloadIndex3), componentIndexType = ComponentIndexType.UP
//            )
//            payloadDTO.isConnected = true;
//            payloadDTO.isCamera = true;
//            payloadDTO.cameraType = it;
//            if (it == null) {
//                payloadDTO.isConnected = false
//            }
//            var name = it?.name ?: "Camera";
//            val nameAr = name.split("_")
//            if (nameAr.size > 1) {
//                name = nameAr[1];
//            }
//            payloadDTO.productName = name
//            mainVm.setPayLoadList(2, payloadDTO)
//            checkIsH20AndDo(payloadDTO)
//            checkAndListenCameraKeys(payloadDTO)
//        }
//    }

    private fun hideKeyboard(token: IBinder?) {
        if (token != null) {
            val im = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            im.hideSoftInputFromWindow(token, InputMethodManager.HIDE_NOT_ALWAYS)
        }
    }

    /**
     * 监听点击事件
     */
    override fun dispatchTouchEvent(ev: MotionEvent?): Boolean {
        // The preparation form handles dismissal after Compose has identified the tap target.
        if (ev?.action == MotionEvent.ACTION_DOWN && ::navController.isInitialized &&
            navController.currentDestination?.route != "mainPage"
        ) {
            hideKeyboard(currentFocus?.windowToken)
        }
        return super.dispatchTouchEvent(ev)
    }

    /**
     * 处理云台消息
     */
    fun handleCameraInfoWithMqtt(topic: String, message: MqttMessage) {
        if (topic == "config/test1t") {
            AppLog.i(TAG, "mqttM $message")
        }
    }

    /**
     * 处理mqtt 参数配置消息
     */
    private fun handleConfig(topic: String, message: MqttMessage) {
        if (topic.startsWith("config/methane/")) {
            // 甲烷配置消息，将甲烷配置写入payloadInfoVm中
//            payloadInfoVm.setMethaneAdjustRule(message.payload.toString(Charsets.UTF_8))
        } else if (topic.startsWith("config/")) {
            // 其他配置消息
        }
    }

//    fun handlePayloadVersion(payloadMsg:String) {
//        val psdkVersion = payloadMsg.replace(ConstantUtil.PAYLOAD_MSG_PREFIX_PAYLOAD_VERSION+",", "").trim()
//        val ch4Payload = baseInfoVM.ch4Payload.value
//        ch4Payload?.let{
//            try {
//                val transJson = GsonSingleton.gson.toJson(baseInfoVM.payloadMap.getOrDefault(ch4Payload.componentIndexType, ch4Payload))
//                val newPayloadDTO = GsonSingleton.gson.fromJson(transJson, PayloadDTO::class.java)
//                newPayloadDTO.payloadVersion = psdkVersion
//                ch4Payload.componentIndexType?.let { it1 -> baseInfoVM.setPayloadMap(it1, newPayloadDTO) }
//            } catch (e:Exception) {
//                CrashReport.postCatchedException(e)
//            }
//
//
//        }
//    }

//    /**
//     * 处理负载上传的数据
//     */
//    @RequiresApi(Build.VERSION_CODES.O)
//    fun handlePayloadData(partRecord: ByteArray) {
//        val currentTimestamp = System.currentTimeMillis()
//        // 增加判断数据重复：如果数据消息重复，且消息间隔相差50ms内。则丢弃第二条消息
//        if (lastReceiveData != null && lastReceiveData.contentEquals(partRecord) && lastReceiveTime != null && currentTimestamp - lastReceiveTime!! < 50) {
//            return
//        }
//        lastReceiveData = partRecord
//        lastReceiveTime = currentTimestamp
//
////        AppLog.i("MainActivityPayloadData", "payload: ${String(partRecord, Charset.defaultCharset())}")
////        val checkPayloadResult = mainVm.checkPayloadResponseMsg(partRecord)
////        if (checkPayloadResult) {
////            //如果是负载响应消息则进入其他环节处理
////            mainVm.handlePayloadResponse(partRecord)
////            return
////        }
//
////        lifecycleScope.launch(Dispatchers.Main) {
//        var partRecordStr = String(partRecord, Charset.defaultCharset())
////       AppLog.d(TAG, "handlePayloadData debug : partData $partRecordStr")
//        try {
//
//            if (partRecordStr.startsWith(PAYLOAD_MSG_PREFIX_NEW_MDEIA)) {
//                AppLog.i(TAG, "mediaFileMsg: payloadData $partRecordStr")
//                flyMediaVm.handlePayloadDataNewMediaFile(partRecordStr)
//                return
//            }
//
//            if (partRecordStr.startsWith(PAYLOAD_MSG_PREFIX_PAYLOAD_VERSION)) {
//                AppLog.i(TAG, "PsdkVersionMsg: payloadData $partRecordStr")
//                handlePayloadVersion(partRecordStr)
//                return
//            }
//
//            payloadInfoVm.payloadRecordTmp = payloadInfoVm.payloadRecordTmp + partRecordStr
//            if (partRecordStr.endsWith("}")) {
//                val startKey = payloadInfoVm.payloadRecordTmp.indexOf("{")
//                if (startKey >= 0) {
//                    payloadInfoVm.setPayloadRecord(payloadInfoVm.payloadRecordTmp.substring(startKey))
//                }
//                payloadInfoVm.payloadRecordTmp = ""
//            }
//        } catch (e: Exception) {
//            AppLog.e(
//                TAG,
//                "handlePayloadData error $partRecord $partRecordStr ${payloadInfoVm.payloadRecordTmp}",
//                e
//            )
//        }
////        }
//    }

//    /**
//     * 验证是否包含云台相机(CameraType不为空)，如果包含则执行监听录像状态（注：及时注销监听器）
//     */
//    fun checkIsH20AndDo(payloadDTO: PayloadDTO) {
//        if(h20PayloadComponentIndexType != null) {
//            return
//        }
//        h20PayloadComponentIndexType = payloadDTO.componentIndexType
//
//        KeyManager.getInstance()
//            .listen(
//                KeyTools.createKey(KeyIsRecording, payloadDTO.componentIndexType!!),
//                this
//            ) { p0, p1 ->
//
//                AppLog.i("recordStatus", "isRecord Is before $p0 now $p1")
//                // 获得当前最新记录数据
//                lifecycleScope.launch(Dispatchers.Main) {
//                    val ch4Record = payloadInfoVm.payloadRecord.value
//                    if (p0 == false && p1 == true) {
//                        // 开启录像
//                        mqttManager.pubVideoRecordStateMsg(ch4Record, true)
//                    } else if (p0 == true && p1 == false) {
//                        // 结束录像
//                        mqttManager.pubVideoRecordStateMsg(ch4Record, false)
//                    }
//                }
//
//            }
//    }


    /**
     * 文件下载处理任务（用于取消）
     */
    private var downloadCall: Call<ResponseBody>? = null
    private var downloadJob: Job? = null


    fun appGetSuspend() {
        downloadCall?.cancel()

        downloadJob?.cancel()

        mainVm.appIsDownloading.postValue(false)

        mainVm.downloadProgress.postValue(0f)
    }
    /**
     * 文件下载
     */
    fun appGet(fileUrl: String, filePath: String, context: Context) {
        if (mainVm.downloadProgress.value == 1f) {
            if (apkFile != null) {
                CoroutineScope(Dispatchers.Main).launch {
                    checkAndRequestInstallPermission(apkFile!!)
                }
            } else {
                ViewUtil.showToast(context, "Load apkFile error")
                lifecycleScope.launch {
                    mainVm.stopAppUpdate(context)
                }

            }

            return
        }


//        // 定义一个接受进度的方法
//        RetrofitClient.progressData = {
//            mainVm.downloadProgress.postValue(
//                BigDecimal(it).divide(
//                    BigDecimal(100),
//                    2,
//                    RoundingMode.HALF_DOWN
//                ).toFloat()
//            )
//        }

//        val retrofit = Retrofit.Builder().baseUrl("https://api2.kingfisheruav.com:9203/appApi/v2/").build()
//        val service = retrofit.create(AppDownloadApi::class.java)
//        val call = service.appGet(fileUrl)
        // 开始下载时，显示进度条：
        mainVm.appIsDownloading.value = true
        mainVm.downloadProgress.postValue(0f)
        downloadCall = RetrofitClient.getAppDownloadApi().appGet(fileUrl)
        downloadCall?.enqueue(object : Callback<ResponseBody> {
            override fun onResponse(call: Call<ResponseBody>, response: Response<ResponseBody>) {
                if (!response.isSuccessful) {
                    mainVm.appIsDownloading.postValue(false)
                    mainVm.downloadProgress.postValue(0f)
                    ViewUtil.showToast(context, context.getString(R.string.downloadError))
                    lifecycleScope.launch {
                        mainVm.stopAppUpdate(context)
                        mainVm.checkAppUpdate(context)
                    }
                    return
                }
                downloadJob = CoroutineScope(Dispatchers.IO).launch {
                    // 使用协程来异步保存文件，避免阻塞UI线程
                    val responseBody = response.body()
                    val contentLength = responseBody?.contentLength()?.takeIf { it > 0 }?.toDouble()
                    if (responseBody == null) {
                        mainVm.downloadProgress.postValue(0f)
                        ViewUtil.showToast(context, context.getString(R.string.downloadError))
                        lifecycleScope.launch {
                            mainVm.stopAppUpdate(context)
                            mainVm.checkAppUpdate(context)
                        }
                        return@launch
                    }
                    if (responseBody.contentType()?.toString()?.contains("json", ignoreCase = true) == true) {
                        AppLog.w("appGet", "download endpoint returned JSON instead of an APK")
                        mainVm.appIsDownloading.postValue(false)
                        mainVm.downloadProgress.postValue(0f)
                        ViewUtil.showToast(context, context.getString(R.string.downloadError))
                        return@launch
                    }
                    AppLog.i("appGet", "responseAppGet  header responseLength ${contentLength} ")

                        try {
                            // 指定文件输出位置和名称
                            val file = File(filePath)
                            if (file.exists()) {
                                file.delete()
                            }
                            var inputStream: InputStream? = null
                            var outputStream: OutputStream? = null
                            var downloadSize:Long = 0
                            try {
                                // 获取响应体的输入流
                                inputStream = responseBody.byteStream()
                                // 创建文件输出流
                                outputStream = FileOutputStream(file)
                                // 缓冲区
                                val buffer = ByteArray(4096)
                                var read: Int
                                // 读取输入流并写入文件
                                while (inputStream.read(buffer).also { read = it } != -1) {
                                    if (mainVm.appIsDownloading.value != true) {
                                        throw CancellationException("Download canceled")
                                    }
                                    outputStream.write(buffer, 0, read)
                                    downloadSize+=read
                                    contentLength?.let { total ->
                                        mainVm.downloadProgress.postValue(
                                            BigDecimal(downloadSize)
                                                .divide(BigDecimal(total), 2, RoundingMode.HALF_DOWN)
                                                .toFloat()
                                        )
                                    }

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
                                "appGet",
                                "responseAppGet  fileLength ${file.length()} responseLength ${responseBody.contentLength()} "
                            )
                            mainVm.appIsDownloading.postValue(false)
                            AppLog.d("AppGet", "responseAppGet fileLength ${file.length()} contentHeaderLength ${contentLength?.toLong()}")
                            if (file.length() <= 0L || (contentLength != null && file.length() != contentLength.toLong())) {
                                mainVm.downloadProgress.postValue(0f)
                                ViewUtil.showToast(context, context.getString(R.string.downloadError))
                                return@launch
                            }
                            // 文件下载完成，可以在这里进行安装操作
                            // 注意：安装APK的操作需要在主线程中执行
                            withContext(Dispatchers.Main){
                                apkFile = file
                                checkAndRequestInstallPermission(file)
                            }
                        } catch (e: IOException) {
                            e.printStackTrace()
                        }
                }
            }

            override fun onFailure(call: Call<ResponseBody>, t: Throwable) {
                // 处理错误
                AppLog.w("appGet", "APK download request failed: ${t.message}")
                mainVm.appIsDownloading.postValue(false)
                mainVm.downloadProgress.postValue(0f)
                ViewUtil.showToast(context, context.getString(R.string.downloadError))
            }
        })
    }


    fun installApk(file: File, context: Context) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            val uri: Uri =
                FileProvider.getUriForFile(
                    context,
                    "${context.applicationContext.packageName}.provider",
                    file
                )
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        installLauncher.launch(intent)
    }

    fun checkAndRequestInstallPermission(file: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (!packageManager.canRequestPackageInstalls()) {
                val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivityForResult(intent, 1)
            } else {
                // 已有权限，可以直接安装
                installApk(file, this)
            }
        } else {
            // 在Android O以下版本不需要这个权限，直接安装
            installApk(file, this)
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1) {
            // 用户从设置页面返回，再次检查是否可以安装未知来源应用
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (packageManager.canRequestPackageInstalls()) {
                    // 用户已授权，继续安装流程
                    // 请确保你之前已经定义了要安装的APK文件
                    apkFile?.let{
                        installApk(it, this)
                    }
                } else {
                    // 用户没有授权，你可以处理这种情况或者向用户展示一些信息
                }
            }
        }
    }



//    private fun startFlightStateFlowListener() {
//        if (flightStateJob != null) {
//            return
//        }
//        // 添加监听器
//        // 遥控器类型
//        flightStateFlowModel.addKeyListener(KeyTools.createKey(RemoteControllerKey.KeyRemoteControllerType)) { ov, nv ->
//            mainVm.rcType.postValue(nv)
//        }
//
//        // 添加监听器:飞行器状态
//        flightStateFlowModel.addKeyListener(KeyTools.createKey(FlightControllerKey.KeyIsFlying)) {ov,nv ->
//
//            LogUtil.recordLog("KeyIsFlying: $ov $nv")
//            flyMediaVm.setIsFlying(nv)
//            if (nv == false) {
//
//                // 降落重置版本号(原来是飞行状态时)
//                if (ov == true) {
//                    // 降落时提醒用户已完成一次飞行任务，可以跳转到历史记录
//                    flightStateFlowModel.flightStateDTO.version?.let{
//                        payloadInfoVm.setRemindTaskVersion(it)
//                    }
//                    // 此处清除版本号时应该清除地图的元素
//                    flightStateFlowModel.clearVersion()
//                    try {
//                        mainVm.mapDataObj = null
//                        mainVm.mapDataList.clear()
//                        MapUtils.clearMapAddMarker()
//                        payloadInfoVm.drawTilesMap.clear()
//                    }catch (ignore:Exception){
//
//                    }
//
//                    flightStateFlowModel.initVersion()
//                }
//
//                flightStateFlowModel.flightStateDTO.uavState = "notFly"
//            } else {
//                if (flightStateFlowModel.flightStateDTO.uavState == "goHome" || flightStateFlowModel.flightStateDTO.uavState == "landing") {
//                    return@addKeyListener
//                }
//                flightStateFlowModel.flightStateDTO.uavState = "flying"
//
//                // 此处增加判断，如果处于查看历史状态；则将历史数据关闭
//                lifecycleScope.launch {
//                    payloadInfoVm.setShowCh4History(false)
//                    mainVm.mapDataStatus.value = 1
//                }
//
//            }
//        }
//        flightStateFlowModel.addKeyListener(KeyTools.createKey(FlightControllerKey.KeyGoHomeStatus)) {ov,nv ->
//            LogUtil.recordLog("KeyGoHomeStatus: $ov $nv")
//            if (GoHomeState.RETURNING_TO_HOME == nv) {
//                flightStateFlowModel.flightStateDTO.uavState = "goHome"
//            } else if (GoHomeState.LANDING == nv) {
//                flightStateFlowModel.flightStateDTO.uavState = "landing"
//            } else {
//                val isFlying = KeyManager.getInstance().getValue(KeyTools.createKey(FlightControllerKey.KeyIsFlying));
//                flightStateFlowModel.flightStateDTO.uavState = if(isFlying == true) "flying" else "notFly"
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
//        // 添加位置监听器
//        KeyManager.getInstance().getValue(KeyTools.createKey(FlightControllerKey.KeyAircraftLocation3D),
//            object:CommonCallbacks.CompletionCallbackWithParam<LocationCoordinate3D>{
//                override fun onSuccess(p0: LocationCoordinate3D?) {
//                    if (p0 != null) {
//                        flightStateFlowModel.flightStateDTO.lon = p0.longitude
//                        flightStateFlowModel.flightStateDTO.lat = p0.latitude
//                        flightStateFlowModel.flightStateDTO.alt = p0.altitude
//                        flightStateFlowModel.flightStateDTO.havePositionInfo = true
//
//                        payloadInfoVm.addFlightInfo("Pos", "${"%.6f".format(p0.longitude, Locale.US)},${"%.6f".format(p0.latitude, Locale.US)}")
//                        payloadInfoVm.addFlightInfo("RelAlt", "%.1f".format(p0.altitude, Locale.US))
//                    } else {
//                        flightStateFlowModel.flightStateDTO.lon = 0.0
//                        flightStateFlowModel.flightStateDTO.lat = 0.0
//                        flightStateFlowModel.flightStateDTO.alt = 0.0
//                        flightStateFlowModel.flightStateDTO.havePositionInfo = false
//                    }
//                }
//
//                override fun onFailure(p0: IDJIError) {
//                    flightStateFlowModel.flightStateDTO.lon = 0.0
//                    flightStateFlowModel.flightStateDTO.lat = 0.0
//                    flightStateFlowModel.flightStateDTO.alt = 0.0
//                    flightStateFlowModel.flightStateDTO.havePositionInfo = false
//                }
//
//            })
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
//                GlobalScope.launch(Dispatchers.IO){
//                    if (flightStateFlowModel.flightTmpStateList.size > FlightStateFlowModel.FLIGHT_STATE_LIST_LIMIT) {
//                        flightStateFlowModel.flightTmpStateList.removeFirst()
//                    }
//                    flightStateFlowModel.flightTmpStateList.add(FlightTmpStateDTO(System.currentTimeMillis(),
//                        it.longitude, it.latitude, it.altitude, yaw = flightStateFlowModel.flightStateDTO.uavAttr.yaw,
//                        roll = flightStateFlowModel.flightStateDTO.uavAttr.roll, pitch = flightStateFlowModel.flightStateDTO.uavAttr.pitch,
//                        velocityX = flightStateFlowModel.flightStateDTO.uavAttr.velocityX,
//                        velocityY = flightStateFlowModel.flightStateDTO.uavAttr.velocityY,
//                        velocityZ = flightStateFlowModel.flightStateDTO.uavAttr.velocityZ,
//                        gimbalRoll = flightStateFlowModel.flightStateDTO.gimbalAttr.roll,
//                        gimbalYaw = flightStateFlowModel.flightStateDTO.gimbalAttr.yaw,
//                        gimbalHeadingYaw = flightStateFlowModel.flightStateDTO.gimbalAttr.headingYaw,
//                        gimbalPitch = flightStateFlowModel.flightStateDTO.gimbalAttr.pitch
//                        ))
//
//                }
//
//                val egm = GpsUtils.egm96Altitude(flightStateFlowModel.flightStateDTO.rtkTakeOffAlt, it.latitude, it.longitude)
//                flightStateFlowModel.flightStateDTO.rtkTakeOffAltEGM96 = egm
//                flightStateFlowModel.flightStateDTO.takeOffAlt = egm
//
//                payloadInfoVm.addFlightInfo("Pos", "${"%.6f".format(it.longitude, Locale.US)},${"%.6f".format(it.latitude, Locale.US)}")
//                payloadInfoVm.addFlightInfo("RelAlt", "%.1f".format(it.altitude, Locale.US))
//                payloadInfoVm.addFlightInfo("Alt", "%.1f".format((egm + it.altitude), Locale.US))
//                // 计算返航距离
//                if (flightStateFlowModel.flightStateDTO.takeOffLat != 0.0 && flightStateFlowModel.flightStateDTO.takeOffLon != 0.0) {
//                    payloadInfoVm.addFlightInfo("GHDist", GeoUtils.distanceMeter(GeoLngLatDTO(it.longitude, it.latitude),
//                        GeoLngLatDTO(flightStateFlowModel.flightStateDTO.takeOffLon,flightStateFlowModel.flightStateDTO.takeOffLat)).toString())
//                }
//            }
//        }
//
//        flightStateFlowModel.addKeyListener(KeyTools.createKey(FlightControllerKey.KeyHomeLocation)) {ov,nv ->
//            nv?.let{
//                flightStateFlowModel.flightStateDTO.takeOffLat = it.latitude
//                flightStateFlowModel.flightStateDTO.takeOffLon = it.longitude
//            }
//        }
//
//        // 监听起飞点海拔高度
////        flightStateFlowModel.addKeyListener(KeyTools.createKey(FlightControllerKey.KeyTakeoffLocationAltitude)) { ov, nv ->
////            nv?.let {
////                flightStateFlowModel.flightStateDTO.takeOffAlt = it
////            }
////            payloadInfoVm.refreshFlightSourceDataDebug(flightStateFlowModel)
////        }
//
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
//            payloadInfoVm.refreshFlightSourceDataDebug(flightStateFlowModel)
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
//                                GNSSType.UNKNOWN -> {}
//                            }
//                        }
//                        rtkSatelliteInfo.mobileStationReceiver2Info.forEach { one ->
//                            when(one.type) {
//                                GNSSType.GPS -> gpsCount+=one.count
//                                GNSSType.GLONASS -> glonass+=one.count
//                                GNSSType.GALILEO -> galileo+=one.count
//                                GNSSType.BEIDOU -> beidou+=one.count
//                                GNSSType.UNKNOWN -> {}
//                            }
//                        }
//                        rtkSatelliteInfo.baseStationReceiverInfo.forEach { one ->
//                            when(one.type) {
//                                GNSSType.GPS -> gpsCount+=one.count
//                                GNSSType.GLONASS -> glonass+=one.count
//                                GNSSType.GALILEO -> galileo+=one.count
//                                GNSSType.BEIDOU -> beidou+=one.count
//                                GNSSType.UNKNOWN -> {}
//                            }
//                        }
//                    }
//                    flightStateFlowModel.flightStateDTO.rtkState.count = maxOf(gpsCount, glonass,galileo,beidou)
//                }
//            }
//        }
//        //rtk位置(开启rtk只使用rtk坐标，关闭rtk使用KeyAircraftLocation3D的坐标)
//        flightStateFlowModel.addRtkLocationListener(){
//            it?.let{
//                if (flightStateFlowModel.flightStateDTO.rtkState.state == "working") {
//                    val realLocation = it.real3DLocation
//                    flightStateFlowModel.flightStateDTO.lon = realLocation.longitude
//                    flightStateFlowModel.flightStateDTO.lat = realLocation.latitude
//                    flightStateFlowModel.flightStateDTO.alt = realLocation.altitude
//
//                    //rtk的坐标更新临时数据（判断逻辑)
//                    GlobalScope.launch(Dispatchers.IO){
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
//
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
//                payloadInfoVm.addFlightInfo("Spd", "%.2f".format(sqrt(nv.x * nv.x + nv.y * nv.y), Locale.US))
//                payloadInfoVm.addFlightInfo("VSpd", "%.2f".format(abs(nv.z), Locale.US))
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
//                if (mainVm.limitGimbalYaw.value != null && !gimbalAdjusting) {
//                    if (nv > mainVm.limitGimbalYaw.value!!) {
//                        gimbalAdjusting = true
//                        val gimbalAngleRotation = GimbalAngleRotation()
//                        gimbalAngleRotation.mode = GimbalAngleRotationMode.ABSOLUTE_ANGLE
//                        gimbalAngleRotation.duration = 1.0
//                        gimbalAngleRotation.yaw = mainVm.limitGimbalYaw.value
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
//                    } else if (nv < -mainVm.limitGimbalYaw.value!!) {
//                        gimbalAdjusting = true
//                        val gimbalAngleRotation = GimbalAngleRotation()
//                        gimbalAngleRotation.mode = GimbalAngleRotationMode.ABSOLUTE_ANGLE
//                        gimbalAngleRotation.duration = 1.0
//                        gimbalAngleRotation.yaw = -mainVm.limitGimbalYaw.value!!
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
//        // 飞行器状态监听 todo
//        // 飞行器告警状态监听 todo
//        // 负载监听
//        flightStateFlowModel.addKeyListener(KeyTools.createKey(CameraKey.KeyCameraType, ComponentIndexType.LEFT_OR_MAIN)) { ov, nv ->
//            flightStateFlowModel.flightStateDTO.payloadList.remove("89-0-0")
//            nv?.let {
//                val lensRange:MutableList<String> = mutableListOf()
//                val lensResult = KeyManager.getInstance().getValue(KeyTools.createKey(CameraKey.KeyCameraVideoStreamSourceRange, ComponentIndexType.LEFT_OR_MAIN))
//                lensResult?.let {
//                    lensRange.add(it.toString())
//                }
//                flightStateFlowModel.flightStateDTO.payloadList.put("89-0-0", FlightPayloadDTO("89-0-0", "camera",lensRange))
//
//            }
//        }
//        // 直播状态监听
//        flightStateFlowModel.addListener(object:LiveStreamStatusListener {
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
//                    liveStreamVm.curLiveStreanmStatus.postValue(it)
//                }
//            }
//
//            override fun onError(error: IDJIError?) {
//                flightStateFlowModel.flightStateDTO.cameraState.isLiveStreaming = false
//                error?.let{
//                    liveStreamVm.curLiveStreamError.postValue(it)
//                }
//            }
//
//        })
//        // 录像状态监听
//        flightStateFlowModel.addKeyListener(KeyTools.createKey(KeyIsRecording, ComponentIndexType.LEFT_OR_MAIN)) { ov, nv ->
//            flightStateFlowModel.flightStateDTO.cameraState.isRecording = nv == true
//        }
//        // 相机镜头监听
//        flightStateFlowModel.addKeyListener(KeyTools.createKey(CameraKey.KeyCameraVideoStreamSource, ComponentIndexType.LEFT_OR_MAIN)) { ov, nv ->
//            flightStateFlowModel.flightStateDTO.cameraState.videoType = nv?.toString() ?: "default"
//        }
//        // 虚拟摇杆控制权监听
//        flightStateFlowModel.addListener(object:VirtualStickStateListener{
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
//        flightStateFlowModel.addListener(object:WaypointMissionExecuteStateListener{
//            override fun onMissionStateUpdate(missionState: WaypointMissionExecuteState?) {
//                LogUtil.recordLog("WaypointMissionExecuteState: $missionState")
//                // 监听航线执行状态
//                AppLog.i(TAG, "flightStateFlowModel onMissionStateUpdate ${flightStateFlowModel.missionStateDTO} $missionState")
//                if (flightStateFlowModel.missionStateDTO.waylineId != null) {
//                    var stateStr:String? = null
//                    // 航线id存在，开始监听状态
//                    when(missionState) {
////                        WaypointMissionExecuteState.ENTER_WAYLINE -> stateStr = "in_progress"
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
//                            // 判断当前的航线名称是否是指点飞行，如果是则清除航线信息
////                            if (waypointMissionVm.loadWaypointDTO?.waylineName == "指点飞行航线") {
//                        waypointMissionVm.cleanWaypointId()
////                            }
//                    }
//                }
//                // 原航线信息展示逻辑
//                val waypointMissionExecuteState = waypointMissionVm.waypointMissionExecuteState.value
//                val waylineExecutingInfo = waypointMissionVm.waylineExecutingInfo.value
//
//
//                waypointMissionVm.setWaypointMissionExecuteState(missionState)
//                if (WaypointMissionExecuteState.EXECUTING == missionState ||
//                    WaypointMissionExecuteState.INTERRUPTED == missionState ||
//                    WaypointMissionExecuteState.RECOVERING == missionState
//                ) {
//                    waypointMissionVm.setWaypointExecStatus(1)
//                    waypointMissionVm.setWaypointLibShow(false)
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
//                    waypointMissionVm.setWaypointExecStatus(0)
//                }
//                // 原航线信息展示逻辑
//            }
//        })
//
//        // 航线进度监听器
//        flightStateFlowModel.addListener(object:WaylineExecutingInfoListener{
//            override fun onWaylineExecutingInfoUpdate(excutingWaylineInfo: WaylineExecutingInfo?) {
//                LogUtil.recordLog("WaylineExecutingInfoListener: ${excutingWaylineInfo?.waylineID} ${excutingWaylineInfo?.missionFileName} ${excutingWaylineInfo?.currentWaypointIndex}")
//                // 原航线进度监听逻辑
//                waypointMissionVm.setWaylineExecutingInfo(excutingWaylineInfo)
//                // 原航线进度监听逻辑end
//                // 航线执行信息
//                AppLog.i(TAG, "WaylineExecutingInfoListener ${excutingWaylineInfo?.waylineID} ${excutingWaylineInfo?.missionFileName} ${excutingWaylineInfo?.currentWaypointIndex}")
//                excutingWaylineInfo?.let{
//                    if (it.missionFileName.isNullOrBlank()) {
//                        return@let
//                    }
//                    GlobalScope.launch(Dispatchers.IO){
//                        val currentWaylineId = it?.missionFileName!!.substring(0,
//                            it?.missionFileName!!.length-4)
//                        if (flightStateFlowModel.missionStateDTO.waylineId != currentWaylineId && flightStateFlowModel.missionStateDTO.status != "ok") {
//                            flightStateFlowModel.missionStateDTO.waylineId = currentWaylineId
//                            flightStateFlowModel.missionStateDTO.progress = 0
//                            if (waypointMissionVm.loadWaypointDTO == null || waypointMissionVm.loadWaypointDTO?.waylineID != currentWaylineId) {
//                                async {
//                                    waypointMissionVm.cloudSetWaypoint(WaylineDTO(waylineID = currentWaylineId, "云航线执行",))
//                                }.await()
//                            }
//
//                        }
//
//                        var currentRealPointId = it.currentWaypointIndex + flightStateFlowModel.missionStateDTO.skipPointNum
//                        flightStateFlowModel.missionStateDTO.pointId = currentRealPointId
//                        payloadInfoVm.addFlightInfo("Points", (currentRealPointId+1).toString())
//                        var progressVal:Int? = null
//                        waypointMissionVm.loadWaypointDTO?.let { waylineDTO ->
//                            progressVal =
//                                (currentRealPointId+ 1) * 100 / waylineDTO.waylinePointNum
////                            flightStateFlowModel.missionStateDTO.progress = (it.currentWaypointIndex+1)*100 / waylineDTO.waylinePointNum                        }
//                        }
//                            // 发送数据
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
//                AppLog.i(TAG, "WaylineExecutingInfoListener interrupt reason ${error?.errorCode()} ${error.toString()}")
//
//            }
//        })
//
//        // 监听是否需要强制降落
//        flightStateFlowModel.addKeyListener(KeyTools.createKey(FlightControllerKey.KeyIsLandingConfirmationNeeded)) {ov,nv ->
//            LogUtil.recordLog("KeyIsLandingConfirmationNeeded: $ov $nv")
//
//            if (nv == true) {
//                // 需要强制降落
//                uavProductHandleService.syncDataState(FlightStatusDTO("waitConfirmLanding"), methodStr = uavProductHandleService.METHOD_FLIGHT_STATUS)
//            }
//        }
////        // 监听数据变化
////        flightStateJob = lifecycleScope.launch(Dispatchers.IO) {
////            flightStateFlowModel.startListenDataToFlow().flowOn(Dispatchers.IO)
////                .collect {
////                    // 同步到mqtt
//////                    AppLog.i("waitSyncData", "data ${it}")
////                    launch(Dispatchers.IO) {
////
////                        // 定义飞行数据对象、版本号、索引号等   20240608  不使用飞行数据定义版本号（有甲烷数据定义了）
////
//////                        flyMediaVm.setVersionOrderId(it.version, it.orderId.toString(), it.lat.toString(), it.lon.toString())
////                        // 发送mqtt消息
////                        val result = async {
////                            mqttManager.syncFlightState(
////                                it, null, "osd"
////                            )
////                        }
////                        if (!result.await()) {
////                            flyMediaVm.setHaveWaitSyncData(true)
////                        }
////                    }
////                }
////        }
//    }

//    private fun stopFlightStateFlowListener() {
//        flightStateJob?.cancel()
//        flightStateJob = null
//    }

    fun checkUpdateServerAddr(local: Locale) {
        val serverAddr = SharedPreferencesManager.getStringData(ConstantUtil.SPM_BASIC_SERVER_URI_KEY)
        if (serverAddr != null) {
            ConfigConstant.serviceBaseUrl = serverAddr
        } else if (local.language == Locale.SIMPLIFIED_CHINESE.language) {
            ConfigConstant.serviceBaseUrl = this.getString(R.string.service_base_url)
        } else {
            ConfigConstant.serviceBaseUrl = ConstantUtil.SERVER_ADDR_HK
        }
        // This only restores the bootstrap selection; AppApi builds its own Retrofit
        // from MQTT server_config_get and does not use serviceBaseUrl.
        RetrofitClient.updateRetrofit()
        CrashReport.putUserData(application, "serviceBaseUrl", ConfigConstant.serviceBaseUrl)
    }

    /**
     * 启动前台服务
     */
//    fun startForegroundServiceSafe() {
//        val intent = Intent(this, ApplicationForegroundService::class.java).apply {
//            action = "DJI_LISTEN_SERVICE"
//        }
//        try {
//            // 验证是否已经注册前台服务
//            if (MyApplication.isForegroundServiceRunning) {
//                return
//            }
//
//            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
//                ContextCompat.startForegroundService(this, intent)
//            } else {
//                startService(intent)
//            }
//        } catch (e: Exception) {
//            e.printStackTrace()
//            AppLog.e("MyApp", "启动前台服务失败: ${e.message}")
//        }
//    }
}
