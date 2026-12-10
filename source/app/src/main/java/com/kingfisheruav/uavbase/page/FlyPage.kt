package com.kingfisheruav.uavbase.page

//import com.amap.api.location.AMapLocationClient
import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.icu.text.DecimalFormat
import android.os.Build
import android.os.Bundle
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.view.ViewGroup.LayoutParams
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.zIndex
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.github.skydoves.colorpicker.compose.ColorEnvelope
import com.github.skydoves.colorpicker.compose.HsvColorPicker
import com.github.skydoves.colorpicker.compose.rememberColorPickerController
import com.google.gson.reflect.TypeToken
import com.kingfisheruav.uavbase.BaseInfoVmLocal
import com.kingfisheruav.uavbase.FlyVmLocal
import com.kingfisheruav.uavbase.LiveStreamVmLocal
import com.kingfisheruav.uavbase.LocationVmLocal
import com.kingfisheruav.uavbase.MainVmLocal
import com.kingfisheruav.uavbase.MsdkInfoVmLocal
import com.kingfisheruav.uavbase.PayloadInfoVmLocal
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.WaypointMissionVmLocal
import com.kingfisheruav.uavbase.components.clearWaylineMap
import com.kingfisheruav.uavbase.components.drawWaylineToMap
import com.kingfisheruav.uavbase.components.map.MapEventManager
import com.kingfisheruav.uavbase.models.FlyVm
import com.kingfisheruav.uavbase.models.PreviewPolicy
import com.kingfisheruav.uavbase.models.MainVm
import com.kingfisheruav.uavbase.models.WaypointMissionVm
import com.kingfisheruav.uavbase.models.dto.GeoLngLatDTO
import com.kingfisheruav.uavbase.models.dto.HeatMapColorConfigPairDTO
import com.kingfisheruav.uavbase.models.dto.PayloadDTO
import com.kingfisheruav.uavbase.models.dto.WaypointInfoDTO
import com.kingfisheruav.uavbase.models.dto.WaypointMapDTO
import com.kingfisheruav.uavbase.models.enums.MapTypeEnum
import com.kingfisheruav.uavbase.modules.GsonSingleton
import com.kingfisheruav.uavbase.navigations.NavControllerAmbient
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.ConstantUtil
import com.kingfisheruav.uavbase.utils.GeoUtils
import com.kingfisheruav.uavbase.utils.MapUtils
import com.kingfisheruav.uavbase.utils.LogUtil
import com.kingfisheruav.uavbase.utils.PreviewDiagnostics
import com.kingfisheruav.uavbase.utils.PreviewFault
import com.kingfisheruav.uavbase.utils.VideoProblem
import com.tencent.bugly.crashreport.CrashReport
import dji.sampleV5.modulecommon.models.LiveStreamVM
import dji.sdk.keyvalue.key.CameraKey
import dji.sdk.keyvalue.key.KeyTools
import dji.sdk.keyvalue.value.camera.CameraType
import dji.sdk.keyvalue.value.camera.CameraVideoStreamSourceType
import dji.sdk.keyvalue.value.camera.LaserMeasureInformation
import dji.sdk.keyvalue.value.camera.LaserMeasureState
import dji.sdk.keyvalue.value.common.CameraLensType
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.sdk.keyvalue.value.gimbal.GimbalMode
import dji.sdk.keyvalue.value.gimbal.GimbalResetType
import dji.sdk.keyvalue.value.product.ProductType
import dji.sdk.keyvalue.value.remotecontroller.RemoteControllerType
import dji.v5.common.callback.CommonCallbacks
import dji.v5.common.callback.CommonCallbacks.KeyListener
import dji.v5.common.error.IDJIError
import dji.v5.manager.KeyManager
import dji.v5.manager.aircraft.payload.PayloadIndexType
import dji.v5.manager.datacenter.MediaDataCenter
import dji.v5.manager.datacenter.camera.CameraStreamManager
import dji.v5.manager.interfaces.ICameraStreamManager
import dji.v5.manager.interfaces.ICameraStreamManager.AvailableCameraUpdatedListener
import dji.v5.ux.cameracore.widget.cameracontrols.exposuresettings.ExposureSettingsPanel
import dji.v5.ux.cameracore.widget.cameracontrols.lenscontrol.LensControlWidget
import dji.v5.ux.cameracore.widget.fpvinteraction.FPVInteractionWidget
import dji.v5.ux.core.util.ViewUtil
import dji.v5.ux.core.widget.airsense.AirSenseWidget
import dji.v5.ux.core.widget.battery.BatteryWidget
import dji.v5.ux.core.widget.flightmode.FlightModeWidget
import dji.v5.ux.core.widget.gpssignal.GpsSignalWidget
import dji.v5.ux.core.widget.hsi.HorizontalSituationIndicatorWidget
import dji.v5.ux.core.widget.hsi.PrimaryFlightDisplayWidget
import dji.v5.ux.core.widget.perception.PerceptionStateWidget
import dji.v5.ux.core.widget.remainingflighttime.RemainingFlightTimeWidget
import dji.v5.ux.core.widget.remotecontrollersignal.RemoteControllerSignalWidget
import dji.v5.ux.core.widget.videosignal.VideoSignalWidget
import dji.v5.ux.map.MapWidget
import dji.v5.ux.map.MapWidget.MapCenterLock
import dji.v5.ux.mapkit.core.camera.DJICameraUpdateFactory
import dji.v5.ux.mapkit.core.maps.DJIMap
import dji.v5.ux.mapkit.core.models.DJIBitmapDescriptorFactory
import dji.v5.ux.mapkit.core.models.DJICameraPosition
import dji.v5.ux.mapkit.core.models.DJILatLng
import dji.v5.ux.mapkit.core.models.annotations.DJIMarker
import dji.v5.ux.mapkit.core.models.annotations.DJIMarkerOptions
import dji.v5.ux.mapkit.core.models.annotations.DJIPolylineOptions
import dji.v5.ux.mapkit.core.models.annotations.DJITextOptions
import dji.v5.ux.util.SharedPreferencesManager
import dji.v5.ux.visualcamera.zoom.FocalZoomWidget
import dji.v5.ux.warning.DeviceHealthAndStatusWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlin.collections.get
import kotlin.random.Random



@Composable
fun LifecycleEffect(
    onResume: () -> Unit = {},
    onPause: () -> Unit = {},
    onStart: () -> Unit = {},
    onStop: () -> Unit = {}
) {
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> onResume()
                Lifecycle.Event.ON_PAUSE -> onPause()
                Lifecycle.Event.ON_START -> onStart()
                Lifecycle.Event.ON_STOP -> onStop()
                else -> Unit
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            onPause() // 兜底
        }
    }
}
@Composable
fun CameraTextureView(
    modifier: Modifier = Modifier,
    onViewReady: (TextureView) -> Unit ={},
    onSurfaceAvailable: (Surface, Pair<Int, Int>) -> Unit,
    onSurfaceSizeChange: (Surface, Pair<Int, Int>) -> Unit,
    onSurfaceDestroyed: (Surface) -> Unit,
    onFrame: (Surface) -> Unit,
) {
    val latestOnFrame = rememberUpdatedState(onFrame)
    val latestOnViewReady = rememberUpdatedState(onViewReady)
    val latestOnSurfaceAvailable = rememberUpdatedState(onSurfaceAvailable)
    val latestOnSurfaceSizeChange = rememberUpdatedState(onSurfaceSizeChange)
    val latestOnSurfaceDestroyed = rememberUpdatedState(onSurfaceDestroyed)

    AndroidView(
        modifier = modifier,
        factory = { context ->
            TextureView(context).apply{
                isOpaque = false
                val diagnostics = PreviewDiagnostics(this)
                var output: Surface? = null
                surfaceTextureListener = object: TextureView.SurfaceTextureListener{
                    override fun onSurfaceTextureAvailable(
                        surface: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) {
                        val previewSurface = Surface(surface)
                        output = previewSurface
                        diagnostics.start(System.identityHashCode(previewSurface), width, height)
                        latestOnSurfaceAvailable.value(previewSurface, Pair(width, height))
                    }

                    override fun onSurfaceTextureSizeChanged(
                        surface: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) {
                        output?.let { latestOnSurfaceSizeChange.value(it, Pair(width, height)) }
                    }

                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                        diagnostics.stop()
                        output?.let {
                            latestOnSurfaceDestroyed.value(it)
                            it.release()
                        }
                        output = null
                        return true // 系统负责回收
                    }

                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {
                        output?.let(latestOnFrame.value)
                        diagnostics.frameRendered()
                    }
                }
                latestOnViewReady.value(this)
            }

        }
    )
}
/**
 * 主视频
 */
@Composable
fun PrimaryCameraView(flyVm: FlyVm, componentIndexType: ComponentIndexType?, modifier: Modifier, viewZoom: Int){
    if (componentIndexType == null) return
    var primaryView by remember { mutableStateOf<TextureView?>(null) }
    var primaryViewSize by remember { mutableStateOf(Pair(0, 0)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewActivity = LocalContext.current as? Activity
    var surfaceReady by remember { mutableStateOf(false) }
    var waitingForStream by remember(componentIndexType) { mutableStateOf(false) }
    val policy by flyVm.previewDiagnostics.policy.collectAsStateWithLifecycle()
    val product by flyVm.previewProduct.collectAsStateWithLifecycle()
    val managed = policy.manages(product, componentIndexType)

    LaunchedEffect(componentIndexType, surfaceReady, lifecycleOwner, managed) {
        if (surfaceReady) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                var keepHostVisible = false
                try {
                    val onWaiting: (Boolean) -> Unit = { waiting ->
                        waitingForStream = waiting
                        // Pilot can suspend the gimbal feed when its camera page becomes hidden.
                        if (waiting && !keepHostVisible && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            keepHostVisible = previewActivity?.setTranslucent(true) == true
                            LogUtil.recordLog("preview_keep_host_visible applied=$keepHostVisible")
                        }
                    }
                    if (managed) {
                        flyVm.previewNotices.collect { onWaiting(it[componentIndexType]?.problem == VideoProblem.STREAM_DISABLED) }
                    } else flyVm.monitorPrimaryStream(componentIndexType, onWaiting)
                } finally {
                    waitingForStream = false
                    if (keepHostVisible && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        previewActivity?.setTranslucent(false)
                    }
                }
            }
        }
    }

    LaunchedEffect(viewZoom, primaryViewSize) {
        primaryView?.let{
            val width = primaryViewSize.first.takeIf { size -> size > 0 } ?: it.width
            val height = primaryViewSize.second.takeIf { size -> size > 0 } ?: it.height
            if (width > 0 && height > 0) {
                setTransformMatrix(it, width, height, viewZoom)
            }
        }
    }

    Box(modifier) {
        CameraTextureView(
            modifier = Modifier.fillMaxSize().onGloballyPositioned {
                primaryViewSize = Pair(it.size.width, it.size.height)
            },
            onSurfaceAvailable = { surface, size ->
                flyVm.bindPrimarySurface(componentIndexType, surface, size)
                surfaceReady = true
            },
            onSurfaceSizeChange = { surface, size ->
                flyVm.bindPrimarySurface(componentIndexType, surface, size)
            },
            onSurfaceDestroyed = {
                surfaceReady = false
                flyVm.unbindPrimarySurface(it)
            },
            onFrame = flyVm::previewFrame,
            onViewReady = { primaryView = it }
        )
        if (waitingForStream && !managed) {
            Text(
                text = stringResource(R.string.preview_waiting_for_gimbal),
                color = Color.White,
                modifier = Modifier.align(Alignment.Center)
                    .background(Color.Black.copy(alpha = 0.8f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
fun SecondCameraView(flyVm: FlyVm, componentIndexType: ComponentIndexType?, modifier: Modifier,viewZoom: Int){
    if (componentIndexType == null) return

    var secondView by remember { mutableStateOf<TextureView?>(null) }

    LaunchedEffect(viewZoom) {
        secondView?.let{
            val matrix = Matrix()
            val centerX = it.width / 2f
            val centerY = it.height / 2f
            matrix.setScale(viewZoom.toFloat(), viewZoom.toFloat(), centerX, centerY)
            it.setTransform(matrix)
        }
    }
    Box(modifier) {
        CameraTextureView(
            modifier = Modifier.fillMaxSize(),
            onSurfaceAvailable = { surface, size -> flyVm.bindSecondSurface(componentIndexType, surface, size) },
            onSurfaceSizeChange = { surface, size -> flyVm.bindSecondSurface(componentIndexType, surface, size) },
            onSurfaceDestroyed = { flyVm.unbindSecondSurface(it) },
            onFrame = flyVm::previewFrame,
            onViewReady = { secondView = it }
        )
    }
}

@Composable
private fun PreviewFaultMessage(flyVm: FlyVm, camera: ComponentIndexType, modifier: Modifier) {
    val faults by flyVm.previewFaults.collectAsStateWithLifecycle()
    val fault = faults[camera] ?: return
    val reason = when (fault) {
        PreviewFault.NO_PACKETS -> R.string.preview_no_packets
        PreviewFault.NO_FRAMES -> R.string.preview_no_frames
        PreviewFault.CHECK_PILOT -> R.string.preview_check_pilot
    }
    Text(
        text = stringResource(reason),
        color = Color.White,
        modifier = modifier.background(Color.Black.copy(alpha = 0.8f), RoundedCornerShape(6.dp))
            .clickable { flyVm.retryPreview(camera) }.padding(6.dp)
    )
}

@Composable
fun BlinkingVideoMarkFrame(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition()
    val frameAlpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650),
            repeatMode = RepeatMode.Reverse
        )
    )

    val frameColor = Color(0xFF00E676)
    val lineWidth = 1.4.dp
    val cornerLength = 10.dp

    Box(
        modifier = modifier
            .width(64.dp)
            .height(54.dp)
            .graphicsLayer(alpha = frameAlpha)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .width(cornerLength)
                .height(lineWidth)
                .background(frameColor)
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .width(lineWidth)
                .height(cornerLength)
                .background(frameColor)
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .width(cornerLength)
                .height(lineWidth)
                .background(frameColor)
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .width(lineWidth)
                .height(cornerLength)
                .background(frameColor)
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .width(cornerLength)
                .height(lineWidth)
                .background(frameColor)
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .width(lineWidth)
                .height(cornerLength)
                .background(frameColor)
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .width(cornerLength)
                .height(lineWidth)
                .background(frameColor)
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .width(lineWidth)
                .height(cornerLength)
                .background(frameColor)
        )
    }
}

/**
 * 飞行界面
 */
@Composable
fun FlyPageV2() {
    val flyVm = FlyVmLocal.current
    var previewDetails by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    if (previewDetails) PreviewReport(flyVm) { previewDetails = false }
    val mainVm = MainVmLocal.current;
    val liveStreamVM = LiveStreamVmLocal.current
    val baseInfoVM = BaseInfoVmLocal.current
    // 延迟加载的组件数据
    val lazyLoadTimeKeys = mainVm.lazyLoadTimeKeys
    // 在视频和地图的按钮列之间移动同一个入口，保留负载监听和已打开的面板。
    val psdkButton = remember(mainVm) {
        movableContentOf {
            if (mainVm.lazyLoadTimeKeys.contains(2000)) PsdkButton()
        }
    }
    val fullScreenType by flyVm.fullScreenType.observeAsState(initial = 1);
    val context = LocalContext.current;
    val payloadInfoVm = PayloadInfoVmLocal.current
    // 是否有待提醒的历史记录
    val remindTaskVersion by payloadInfoVm.remindTaskVersion.observeAsState()
    val viewZoom by flyVm.viewZoom.observeAsState(null);
    // 窗口2的缩放切换
    var secondViewZoom by remember { mutableStateOf<Int?>(null) }
    // 是否显示视频组件（飞机上线：显示，飞机离线：不显示）
    val flightConnection by baseInfoVM.flightConnection
    val previewProduct by flyVm.previewProduct.collectAsStateWithLifecycle()
    val preflight = rememberPilotPreflightStatus(flightConnection)
    // 是否开启媒体库
    val openMediaLib by mainVm.openMediaLib.observeAsState(initial = false);

    // 是否显示飞行控制
    val showFlightControll by flyVm.showFlightControll.observeAsState(false)
    val showCh4History by payloadInfoVm.showCh4History.observeAsState(initial = false);
    // 已选择视频流的变化
    val selectStreams by flyVm.selectStreams.observeAsState()

    val validStream by flyVm.validStream.observeAsState()

    val selectedStreamList = remember {mutableStateListOf<ComponentIndexType>()}
    var showStreamSwitch by remember { mutableStateOf(false) }

    val primaryComponentIndexType by flyVm.primaryComponentIndexType.observeAsState()
    val secondComponentIndexType by flyVm.secondComponentIndexType.observeAsState()

    val secondFpvVisible by flyVm.secondFpvVisible.observeAsState(initial = true)
    val payloadMap = baseInfoVM.payloadMap

    val scope = rememberCoroutineScope()

    var lifecycleStatus by remember { mutableStateOf(true) }
    var pendingSwitchToPrimaryVideo by remember { mutableStateOf(false) }

    LaunchedEffect(fullScreenType, pendingSwitchToPrimaryVideo) {
        if (!pendingSwitchToPrimaryVideo || fullScreenType != 1) {
            return@LaunchedEffect
        }
        // 地图全屏切回视频主布局后，再执行主副视频流切换，避免和布局重建抢时序。
        delay(80)
        flyVm.switchSurface()
        pendingSwitchToPrimaryVideo = false
    }


    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(android.graphics.Color.parseColor("#ff0f0f0f")))

    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(android.graphics.Color.parseColor("#ff0f0f0f")))
                .zIndex(1f)
        ) {
            // 顶部状态栏
            panelTopBar(preflight)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(1f)
            ) {

                val density = LocalDensity.current
                val actionScroll = rememberScrollState()
                var actionListHeight by remember { mutableStateOf(0.dp) }
                val leftToolsTop = actionListHeight + FlightControlGap * 2
                val showSecondPreview = secondFpvVisible && (secondComponentIndexType == ComponentIndexType.FPV ||
                        secondComponentIndexType == ComponentIndexType.VISION_ASSIST ||
                        payloadMap[baseInfoVM.possibleIndex(secondComponentIndexType)] != null)
                // Reserve the XML footprint until the Android view reports its measured size.
                val initialInstrumentSize = DpSize(
                    dimensionResource(dji.v5.ux.R.dimen.uxsdk_350_dp).coerceAtMost(maxWidth),
                    (dimensionResource(dji.v5.ux.R.dimen.uxsdk_116_dp) +
                        dimensionResource(dji.v5.ux.R.dimen.uxsdk_5_dp) * 2).coerceAtMost(maxHeight)
                )
                var instrumentSize by remember(initialInstrumentSize, density) { mutableStateOf(initialInstrumentSize) }
                val previews = FlightPreviewLayout(maxWidth, maxHeight, fullScreenType == 2, showSecondPreview, instrumentSize)
                val preview = Modifier.align(Alignment.BottomEnd).size(previews.previewWidth, previews.previewHeight)
                    .offset(x = -FlightControlGap, y = -previews.previewBottom)
                    .zIndex(3f)
                    .graphicsLayer {
                        clip = true
                        shape = RoundedCornerShape(6.dp)
                    }

                // 主视频窗口
                var modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth()

                    .zIndex(1f);
                if (fullScreenType == 2) {
                    modifier = preview
                        .background(
                            color = Color(android.graphics.Color.parseColor("#ff0f0f0f")),
                            shape = RoundedCornerShape(6.dp)
                        )
                }
                if (flightConnection) {
                    Box(
                        modifier = modifier
                    ) {
                        if (lifecycleStatus) {
                            PrimaryCameraView(flyVm, primaryComponentIndexType, Modifier.fillMaxSize(), viewZoom ?: 1)
                        }
//                        val viewZoomV = (viewZoom ?: 1)
//                        if (primaryVideoView != null) {
//                            AndroidView(
//                                modifier = Modifier.fillMaxSize(),
//                                factory = {
//                                    primaryVideoView!!
//                                },
//
//                                update = { view ->
//                                    setTransformMatrix(primaryVideoView!!, viewZoomV)
//                                }
//                            )
//
//                        }
//                            }

                        if (fullScreenType == 2) {
                            Box(modifier = Modifier
                                .fillMaxSize()
                                .background(Color.White.copy(alpha = 0.1f))
                                .clickable {
                                    flyVm.setFullScreenType(1);
                                }) {
                            }
                        }
                        if (lifecycleStatus) {
                            primaryComponentIndexType?.let { PreviewFaultMessage(flyVm, it, Modifier.align(Alignment.Center)) }
                            if (fullScreenType == 1) ManagedPreviewOverlay(flyVm, primaryComponentIndexType,
                                payloadMap[baseInfoVM.possibleIndex(primaryComponentIndexType)]?.productName,
                                primarySlot = true) { previewDetails = true }
                        }
                    }
                } else if (lifecycleStatus && fullScreenType == 1 && PreviewPolicy.supports(previewProduct)) {
                    Box(modifier) {
                        ManagedPreviewOverlay(flyVm, null, null, primarySlot = true) { previewDetails = true }
                    }
                }

                if (showSecondPreview) {
                    val sourceLabel = when (secondComponentIndexType) {
                        ComponentIndexType.FPV -> null
                        ComponentIndexType.VISION_ASSIST -> "辅助影像"
                        else -> (payloadMap[baseInfoVM.possibleIndex(secondComponentIndexType)]?.productName ?: "PAYLOAD")
                            .takeUnless { it.equals("BL-CH4 400", ignoreCase = true) }
                    }
                    val modifierSecond = Modifier.offset(x = -(previews.previewWidth + FlightControlGap)).then(preview)
                    val secondvViewZoomV = (secondViewZoom ?: 1)
                    Box(
                        modifier = modifierSecond,
                    ) {
                        if (lifecycleStatus) {
                            SecondCameraView(flyVm, secondComponentIndexType, modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    clip = true // 开启裁剪
                                    shape = RoundedCornerShape(6.dp) // 设置圆角形状
                                }, secondViewZoom ?: 1)
                        }


                                Box(modifier = Modifier
                                .fillMaxSize()
//                                .background(Color.White.copy(alpha = 0.1f))
                                .clickable {
                                    // 切换时，重置缩放比例
                                    flyVm.setViewZoom(1)
                                    secondViewZoom = 1
                                    if (fullScreenType != 1) {
                                        pendingSwitchToPrimaryVideo = true
                                        flyVm.setFullScreenType(1)
                                    } else {
                                        flyVm.switchSurface()
                                    }
                                }
                            ){
                                if (showStreamSwitch) {

                                    Popup(
                                        alignment = Alignment.TopStart,
                                        offset = IntOffset(0, -300),
                                        properties = PopupProperties(
                                            focusable = false
                                        ),
                                        onDismissRequest = {
                                            showStreamSwitch = false
                                        }
                                    ) {
                                        Column(modifier = Modifier.height(120.dp).width(154.dp)
                                            .graphicsLayer {
                                                clip = true // 开启裁剪
                                                shape = RoundedCornerShape(6.dp) // 设置圆角形状
                                            }.background(Color(0xef151515))
                                        ) {
                                            LazyColumn() {
                                                validStream?.let {
                                                    items(validStream!!) { oneItem ->
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth()
                                                                .height(26.dp)
                                                                .padding(4.dp, 2.dp),
                                                            horizontalArrangement = Arrangement.SpaceBetween
                                                        ) {
                                                            Text(
                                                                tranctPsdkName(
                                                                    payloadMap[oneItem]?.productName ?: "PAYLOAD"
                                                                ),
                                                                color = Color.White,
                                                                fontSize = 12.sp,
                                                                lineHeight = 26.sp
                                                            )
                                                            Checkbox(
                                                                modifier = Modifier,
                                                                enabled = !(selectedStreamList.size >= 2 && !selectedStreamList.contains(oneItem)),
                                                                checked = selectedStreamList.contains(
                                                                    oneItem
                                                                ),
                                                                onCheckedChange = { checkState ->
                                                                    if (checkState) {
                                                                        selectedStreamList.add(
                                                                            oneItem
                                                                        )
                                                                    } else {
                                                                        selectedStreamList.remove(
                                                                            oneItem
                                                                        )
                                                                    }
                                                                })
                                                        }
                                                        HorizontalDivider(color = Color.Gray)
                                                    }
                                                }
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Row(
                                                modifier = Modifier.weight(1f).fillMaxWidth()
                                                    .background(Color(0xfe2f2f2f))
                                                    .padding(4.dp, 0.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    context.getString(R.string.commonConfirm),
                                                    color = Color.White,
                                                    fontSize = 14.sp,modifier = Modifier.clickable {
                                                        flyVm.setSelectStreams(selectedStreamList.toList())
                                                        showStreamSwitch = false
                                                    }
                                                )
                                                Text(
                                                    context.getString(R.string.commonCancel),
                                                    color = Color.White,
                                                    fontSize = 14.sp,modifier = Modifier.clickable {
                                                        showStreamSwitch = false
                                                    }
                                                )
                                            }
                                        }

                                    }
                                }
                                // 左侧切换视频流按钮
                                if (lifecycleStatus && !showStreamSwitch) secondComponentIndexType?.let {
                                    PreviewFaultMessage(flyVm, it, Modifier.align(Alignment.Center))
                                    ManagedPreviewOverlay(flyVm, it, null, primarySlot = false,
                                        showSourceLabel = sourceLabel != null) { previewDetails = true }
                                }
                                if (validStream != null && validStream!!.size > 2) {
                                    Icon(painterResource(R.drawable.ic_fpv_sec_liveview_switch_16), contentDescription = "切换视频源",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                            .background(Color.DarkGray.copy(0.6f), shape = RoundedCornerShape(4.dp))
                                            .align(Alignment.TopStart).clickable {
                                                showStreamSwitch = !showStreamSwitch
                                            })

                                }

                                if (sourceLabel != null) {
                                    Text(tranctPsdkName(sourceLabel), color = Color.White,
                                        modifier = Modifier.align(Alignment.TopEnd).padding(end = 2.dp),
                                        fontSize = 12.sp, lineHeight = 14.sp)
                                }
                            }
                    }
                }
                if (lazyLoadTimeKeys.contains(1500)) {
                    mapBox(if (fullScreenType == 2) Modifier.fillMaxSize().zIndex(1f) else preview,
                        leftToolsTop, previews.controlsBottomInset, psdkButton)
                    flyComponent(leftToolsTop, previews,
                        Modifier.onSizeChanged { size ->
                            instrumentSize = with(density) { DpSize(size.width.toDp(), size.height.toDp()) }
                        }, psdkButton)
                }
                if (lazyLoadTimeKeys.contains(500)) {
                    val maxListWidth = maxWidth * 0.3f
                    val maxListHeight = maxHeight * 0.7f
                    FlightActionOverlay(
                        listModifier = Modifier.widthIn(max = maxListWidth).heightIn(max = maxListHeight)
                            .onSizeChanged { actionListHeight = with(density) { it.height.toDp() } },
                        scrollState = actionScroll,
                        previews = previews
                    )
                    if (!remindTaskVersion.isNullOrBlank()) RemindTaskVersionWidget(remindTaskVersion!!)
                }
            }

        }
        if (lazyLoadTimeKeys.contains(2000)) {
            otherWidget(preflight)
            sidebarView()
            // 航线库
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .zIndex(11f)
            ) {
                waypointLibView()
            }
        }

        // 历史记录
        if (showCh4History) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .zIndex(11f)
            ) {
                ch4HistoryBox()
            }
        }
        // 媒体库内容
        if (openMediaLib) {
            mediaLibView(flyVm, baseInfoVM.getPayload(flyVm.primaryComponentIndexType.value))
        }

        if (showFlightControll) {
            FlighControlWidget()
        }
    }

    LifecycleEffect(onPause = {
        AppLog.i("FlyPageV2", "lifecycleEffect onPause")
        flyVm.cameraPlayPause()
        lifecycleStatus = false
    }, onResume = {
        AppLog.i("FlyPageV2", "lifecycleEffect onResume")
        flyVm.cameraPlayResume()
        lifecycleStatus = true
    }, onStart = {
        AppLog.i("FlyPageV2", "lifecycleEffect onStart")
    }, onStop = {
        AppLog.i("FlyPageV2", "lifecycleEffect onStop")
    })
    DisposableEffect(Unit) {
        AppLog.i("FlyPageV2", "DisposableEffect")
        payloadInfoVm.setFlyPageLoadCompleted(mainVm.lazyLoadTimeKeys.contains(4000))
        // 默认不显示延迟加载组件
        val lazyLoadJob = scope.launch {
            if (!mainVm.lazyLoadTimeKeys.contains(4000)) {
                repeat(8) { index ->
                    delay(500)
                    mainVm.addLazyLoadTimeKey((index + 1) * 500)
                }
            }
            payloadInfoVm.setFlyPageLoadCompleted(true)
        }
        onDispose {
            lazyLoadJob.cancel()
            payloadInfoVm.setFlyPageLoadCompleted(false)
            // 地图组件处理
            mainVm.mapDataStatus.value = 1
            mainVm.mapDataObj = null
            mainVm.clearMapData()
        }
    }
}

private fun getCurrentScale(matrix: Matrix): Pair<Float, Float> {
    val values = FloatArray(9)
    matrix.getValues(values)
    val scaleX = values[Matrix.MSCALE_X]
    val scaleY = values[Matrix.MSCALE_Y]
    return Pair(scaleX, scaleY)
}

private fun setTransformMatrix(primaryVideoView: TextureView, viewZoomV: Int) {

    val matrix = Matrix()
    val centerX = primaryVideoView!!.width / 2f
    val centerY = primaryVideoView!!.height / 2f

    // Set the scale and the center point for zooming
    matrix.setScale(viewZoomV.toFloat(), viewZoomV.toFloat(), centerX, centerY)
    primaryVideoView!!.setTransform(matrix)
}

private fun setTransformMatrix(primaryVideoView: TextureView, width: Int, height:Int,viewZoomV: Int) {

    val matrix = Matrix()
    val centerX = width / 2f
    val centerY = height / 2f

    // Set the scale and the center point for zooming
    matrix.setScale(viewZoomV.toFloat(), viewZoomV.toFloat(), centerX, centerY)
    primaryVideoView!!.setTransform(matrix)
}


//private fun cameraUpdatedListenter(
//    cameraList: List<ComponentIndexType>,
//    mainVm: MainVm,
//    payloadMap: Map<ComponentIndexType, PayloadDTO>
//) {
////
////    var transCameraList = mutableListOf<ComponentIndexType>(ComponentIndexType.FPV);
////
////    cameraList?.forEach { camera ->
////        if (camera != ComponentIndexType.FPV) {
////            val payloadDTO = payloadMap.get(camera);
////            if (!Objects.isNull(payloadDTO)) {
////                transCameraList.add(camera)
////            } else if (camera == ComponentIndexType.LEFT_OR_MAIN) {
////                // 此处如果为空，可能是M400,强制转换为PORT_1
////                transCameraList.add(ComponentIndexType.PORT_1)
////            }
////        }
////    }
////    AppLog.i("camera", "cameraUpdatedListenter $cameraList");
//    // 定义响应数据，有效流数组
//    mainVm.setValidSteams(cameraList.filter{ !it.equals(ComponentIndexType.VISION_ASSIST)})
////    if (cameraList.isEmpty()) {
////        flyVm.setSecondFpvVisible(false)
////        return;
////    }
////
////    if (cameraList.size == 1) {
////        flyVm.setSecondFpvVisible(false)
////        flyVm.setPrimaryComponentIndexType(cameraList[0], liveStreamVM)
////        if (primarySurface != null && primaryView != null) {
////            startCamera(cameraList[0], primaryView, primarySurface!!)
////        }
////
////        val res = KeyManager.getInstance()
////            .getValue(KeyTools.createCameraKey(CameraKey.KeyCameraType, cameraList[0], null))
////
////        // 增加视频监听
////        CameraKey.KeyCameraVideoStreamSource.create(cameraList[0]).listen(context) {
//////            AppLog.i("flypage", "KeyCameraVideoStreamSource primary $it")
////            val cameraLensType = transCameraLensType(it)
////            flyVm.setPrimaryLensType(cameraLensType)
////            if (cameraList[0] !== ComponentIndexType.FPV) {
////                flyVm.setMainLensType(cameraLensType)
////
////                res?.let {
////                    flyVm.reportPayloadCameraType(cameraList[0], res, cameraLensType)
////                }
////            }
////        }
////        return;
////    }
////
////    flyVm.setSecondFpvVisible(true)
////    // 多个
////    var hasSecond = false
////    cameraList.forEach {
////        if (ComponentIndexType.FPV == it) {
//////            AppLog.i("camera", "FPV $it")
//////                primaryCameraIndex = it;
////            flyVm.setPrimaryComponentIndexType(it, liveStreamVM)
////            if (primarySurface != null && primaryView != null) {
////                startCamera(ComponentIndexType.FPV, primaryView, primarySurface)
////            }
////            // 增加视频监听
////            CameraKey.KeyCameraVideoStreamSource.create(it)
////                .listen(context) { videoStreamSourceType ->
////                    AppLog.i("flypage", "KeyCameraVideoStreamSource primary $videoStreamSourceType")
////                    flyVm.setPrimaryLensType(transCameraLensType(videoStreamSourceType))
//////                flyVm.setMainLensType(transCameraLensType(videoStreamSourceType))
////                }
////        } else {
////            var res = KeyManager.getInstance()
////                .getValue(KeyTools.createCameraKey(CameraKey.KeyCameraType, it, null))
////            AppLog.i("camera", "Other $it  $res")
////            if (res == null) {
////                res = CameraType.PAYLOAD
////            }
////            if (hasSecond) {
////                return@forEach
////            }
////            hasSecond = true
////            flyVm.setSecondComponentIndexType(it)
////            if (secondView != null && secondSurface != null) {
////                startCamera(it, secondView, secondSurface)
////            }
////            // 增加视频监听
////            CameraKey.KeyCameraVideoStreamSource.create(it)
////                .listen(context) { videoStreamSourceType ->
////                    AppLog.i("flypage", "KeyCameraVideoStreamSource second $videoStreamSourceType")
////                    val cameraLensType = transCameraLensType(videoStreamSourceType)
////                    flyVm.setSecondLensType(cameraLensType)
////                    flyVm.setMainLensType(cameraLensType)
////                    flyVm.reportPayloadCameraType(it, res, cameraLensType)
////                }
////            // 第二个负载视频监听帧数据变化
////
////        }
////    }
//}

//private fun transCameraLensType(it: CameraVideoStreamSourceType?): CameraLensType {
//    return when (it) {
//        CameraVideoStreamSourceType.WIDE_CAMERA -> CameraLensType.CAMERA_LENS_WIDE
//        CameraVideoStreamSourceType.ZOOM_CAMERA -> CameraLensType.CAMERA_LENS_ZOOM
//        CameraVideoStreamSourceType.NDVI_CAMERA -> CameraLensType.CAMERA_LENS_MS_NDVI
////           CameraVideoStreamSourceType.INFRARED_CAMERA -> CameraLensType.CAMERA_LENS_MS_NDVI
//
//        CameraVideoStreamSourceType.INFRARED_CAMERA -> CameraLensType.CAMERA_LENS_THERMAL
//        CameraVideoStreamSourceType.MS_G_CAMERA -> CameraLensType.CAMERA_LENS_MS_G
//        CameraVideoStreamSourceType.MS_R_CAMERA -> CameraLensType.CAMERA_LENS_MS_R
//        CameraVideoStreamSourceType.MS_RE_CAMERA -> CameraLensType.CAMERA_LENS_MS_RE
//        CameraVideoStreamSourceType.MS_NIR_CAMERA -> CameraLensType.CAMERA_LENS_MS_NIR
//        CameraVideoStreamSourceType.RGB_CAMERA -> CameraLensType.CAMERA_LENS_RGB
//        else -> CameraLensType.CAMERA_LENS_DEFAULT
//    }
//}

//private fun removeSurface(surface: Surface?) {
//
//    surface?.let {
//        MediaDataCenter.getInstance().cameraStreamManager.removeCameraStreamSurface(
//            it
//        )
//    }
//}
//
//private fun removeCamera(primaryView: Surface?, secondView: Surface?) {
//
//    if (primaryView != null) {
//        MediaDataCenter.getInstance().cameraStreamManager.removeCameraStreamSurface(
//            primaryView
//        )
//    }
//    if (secondView != null) {
//        MediaDataCenter.getInstance().cameraStreamManager.removeCameraStreamSurface(
//            secondView
//        )
//    }
//}
//
//private fun startCamera(
//    cameraComponentIndexType: ComponentIndexType,
//    surfaceView: TextureView,
//    surface: Surface
//) {
//    surfaceView.surfaceTexture?.let {
//        MediaDataCenter.getInstance().cameraStreamManager.putCameraStreamSurface(
//            cameraComponentIndexType,
//            surface, surfaceView.width,
//            surfaceView.height, ICameraStreamManager.ScaleType.CENTER_CROP
//        )
//    }
//
//}

//
@Composable
private fun flyComponent(leftToolsTop: Dp, previews: FlightPreviewLayout, instrumentModifier: Modifier, psdkButton: @Composable () -> Unit) {

    val flyVm = FlyVmLocal.current

    //基础数据对象
    val baseInfoVM = BaseInfoVmLocal.current
    val mainVm = MainVmLocal.current;
    val context = LocalContext.current
    val fullScreenType by flyVm.fullScreenType.observeAsState(initial = 1);
    val msdkInfoVm = MsdkInfoVmLocal.current
    val payloadVm = PayloadInfoVmLocal.current
    val productType by baseInfoVM.productType
    val rcType by baseInfoVM.rcType
    val primaryComponentIndexType by flyVm.primaryComponentIndexType.observeAsState(
        initial = ComponentIndexType.FPV
    );
    val mainLensType by flyVm.mainLensType.observeAsState()


    val showFPV by baseInfoVM.flightConnection

    if (fullScreenType != 1) {
        return;
    }

    val enableCameraFocusAdjust by mainVm.enableCameraFocusAdjust.observeAsState(false)

    val viewZoom by flyVm.viewZoom.observeAsState(null);
    val payloadRotationSweeping by payloadVm.payloadRotationSweeping.observeAsState(false)

    var primaryFlightDisplayWidget: PrimaryFlightDisplayWidget?

    var focalZoomWidget by remember { mutableStateOf<FocalZoomWidget?>(null) }
    var lensControlWidget by remember { mutableStateOf<LensControlWidget?>(null) }
//    var cameraControlsWidget by remember { mutableStateOf<CameraControlsWidget?>(null) }
    var fpvInteractionWidget by remember { mutableStateOf<FPVInteractionWidget?>(null) }
//    var autoExposureLockWidget by remember { mutableStateOf<AutoExposureLockWidget?>(null) }
//    var cameraVisiblePanelWidget by remember { mutableStateOf<CameraVisiblePanelWidget?>(null) }
//    var cameraNDVIPanelWidget by remember { mutableStateOf<CameraNDVIPanelWidget?>(null) }
    var exposureSettingsPanel by remember { mutableStateOf<ExposureSettingsPanel?>(null) }

    val mainScope = MainScope()

    // 激光测距
    var enableLens by remember { mutableStateOf(false) }
    var lensRngValue by remember { mutableStateOf("N/A") }

    // 显示云台控制窗口
    var showGimbalControBox by remember { mutableStateOf(false) }


    // 云台是否已连接
    val gimbalConnected by remember { mutableStateOf(false) }
    // 云台模式
    val gimbalMode by remember { mutableStateOf<GimbalMode?>(null) }
    // 云台校准状态
    val gimbalCalibrationStatus by remember { mutableStateOf<Boolean>(false) }

    // 是否有h20系列相机负载
//    val payloadWithH20Type by mainVm.payloadWithH20Type.observeAsState(initial = null);

    // 当前主视角负载设备
    var currentMainPayload by remember { mutableStateOf<PayloadDTO?>(null)}
    // 当前切换的相机镜头
    var cameraLensType by remember { mutableStateOf(CameraLensType.CAMERA_LENS_DEFAULT) }

    // 负载相机聚焦图标，居中偏移位置调整
    var cameraFocusOffsetX by remember { mutableStateOf(0.0) }
    var cameraFocusOffsetY by remember { mutableStateOf(0.0) }

    LaunchedEffect(baseInfoVM.payloadMap[primaryComponentIndexType],primaryComponentIndexType) {
        currentMainPayload = baseInfoVM.payloadMap.get(primaryComponentIndexType)
    }

//    LaunchedEffect(primaryComponentIndexType) {
//        currentMainPayload = baseInfoVM.payloadMap
//        val payloadListKey = mainVm.getComponentListKey(primaryComponentIndexType)
//        payloadListKey?.let{
//            currentMainPayload = mainVm.payloadList.value?.getOrNull(payloadListKey)
//        }
//    }


    LaunchedEffect(enableLens) {

        mainScope.launch {
            if (currentMainPayload?.componentIndexType != null && mainVm.checkIsH20(currentMainPayload)) {
                // 判断开启、关闭激光测距
                if (enableLens) {

                    val laserStateResult = KeyManager.getInstance().getValue(
                        KeyTools.createKey(
                            CameraKey.KeyLaserMeasureEnabled,
                            currentMainPayload?.componentIndexType!!
                        )
                    )
                    if (laserStateResult != true) {
                        KeyManager.getInstance().setValue(KeyTools.createKey(
                            CameraKey.KeyLaserMeasureEnabled,
                            currentMainPayload?.componentIndexType!!
                        ),
                            true, object : CommonCallbacks.CompletionCallback {
                                override fun onSuccess() {
                                    AppLog.i("KeyLaserMeasureEnabled setValue true", "set success")
                                }

                                override fun onFailure(p0: IDJIError) {
                                    AppLog.e("KeyLaserMeasureEnabled setValue true", "set failure $p0")
                                }

                            })
                    }
//                    AppLog.i("ttttt", "tttttttttt $laserStateResult")
//                    KeyManager.getInstance().setValue(KeyTools.createKey(
//                        CameraKey.KeyLaserMeasureEnabled,
//                        payloadWithH20Type?.componentIndexType!!
//                    ),
//                        true, object : CommonCallbacks.CompletionCallback {
//                            override fun onSuccess() {
//                                AppLog.i("KeyLaserMeasureEnabled setValue true", "set success")
//                            }
//
//                            override fun onFailure(p0: IDJIError) {
//                                AppLog.e("KeyLaserMeasureEnabled setValue true", "set failure $p0")
//                            }
//
//                        })

                    // 监听激光测距结果
                    KeyManager.getInstance().listen(KeyTools.createKey(
                        CameraKey.KeyLaserMeasureInformation,
                        currentMainPayload?.componentIndexType!!
                    ),
                        this, object : KeyListener<LaserMeasureInformation> {
                            override fun onValueChange(
                                p0: LaserMeasureInformation?,
                                p1: LaserMeasureInformation?
                            ) {
                                if (p1 != null && (LaserMeasureState.NORMAL == p1.laserMeasureState
                                            || LaserMeasureState.NO_SIGNAL == p1.laserMeasureState)
                                    && p1.distance != null && p1.distance >= 3
                                ) {
                                    lensRngValue = "${"%.2f".format(p1.distance)}m"
                                } else {
                                    lensRngValue = "N/A"
                                }
                            }
                        })
                } else {
//                    KeyManager.getInstance().setValue(KeyTools.createKey(
//                        CameraKey.KeyLaserMeasureEnabled,
//                        payloadWithH20Type?.componentIndexType!!
//                    ),
//                        false, object : CommonCallbacks.CompletionCallback {
//                            override fun onSuccess() {
//                                AppLog.i("setValue false", "set success")
//                            }
//
//                            override fun onFailure(p0: IDJIError) {
//                                AppLog.i("setValue false", "set failure")
//                            }
//                        })
                    KeyManager.getInstance().cancelListen(
                        KeyTools.createKey(
                            CameraKey.KeyLaserMeasureInformation,
                            currentMainPayload?.componentIndexType!!
                        ), this
                    )
                }
            }
        }
    }
    LaunchedEffect(Unit) {
        mainScope.launch {
            SharedPreferencesManager.getStringData(ConstantUtil.CAMERA_FOCUS_OFFSET_X)?.let{
                cameraFocusOffsetX = it.toDouble()
            }
            SharedPreferencesManager.getStringData(ConstantUtil.CAMERA_FOCUS_OFFSET_Y)?.let{
                cameraFocusOffsetY = it.toDouble()
            }


            checkWithViewZoom(flyVm, primaryComponentIndexType)
            focalZoomWidget = FocalZoomWidget(context).apply {
                visibility = View.INVISIBLE
            }
            lensControlWidget = LensControlWidget(context).apply {
                visibility = View.INVISIBLE
            }
//            cameraControlsWidget = CameraControlsWidget(context).apply {
//                setCameraSettingsMenuIndicatorWidgetVisibility(false)
//                setBackgroundColor(android.graphics.Color.TRANSPARENT)
//                setExposureSettingsIndicatorWidgetVisibility(false)
//            }
            fpvInteractionWidget = FPVInteractionWidget(context).apply {
            }
//            autoExposureLockWidget = AutoExposureLockWidget(context)
//            cameraVisiblePanelWidget = CameraVisiblePanelWidget(context)
//            cameraNDVIPanelWidget = CameraNDVIPanelWidget(context)
            exposureSettingsPanel = ExposureSettingsPanel(context)

        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(1.1f)
    ) {
        val shouldShowVideoMarkFrame = showFPV && viewZoom == 1 && !payloadRotationSweeping && (
                productType == ProductType.DJI_MAVIC_3_ENTERPRISE_SERIES ||
                        rcType == RemoteControllerType.DJI_RC_PRO ||
                        (rcType == RemoteControllerType.DJI_RC_PLUS_2 &&
                                productType != ProductType.DJI_MATRICE_400)
                )
        if (shouldShowVideoMarkFrame) {
            BlinkingVideoMarkFrame(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = 50.dp)
                    .zIndex(12f)
            )
        }

        val supportsLensControls = productType != ProductType.NOT_SUPPORTED_10 &&
                primaryComponentIndexType != ComponentIndexType.FPV
        if (!supportsLensControls) {
//        if (primaryComponentIndexType == ComponentIndexType.FPV) {

            AndroidView(
                modifier = Modifier.zIndex(2f),
                factory = {
                    primaryFlightDisplayWidget = PrimaryFlightDisplayWidget(context).apply {
                    }
                    primaryFlightDisplayWidget!!
                })

        } else {

            if (enableCameraFocusAdjust) {
                Box(modifier = Modifier
                    .size(100.dp)
                    .align(Alignment.TopCenter)
                    .zIndex(10f)) {
                    CameraFocusControlComponent({ x ->
                        cameraFocusOffsetX += x
                        SharedPreferencesManager.setStringData(ConstantUtil.CAMERA_FOCUS_OFFSET_X, cameraFocusOffsetX.toString())

                    }, { y ->
                        cameraFocusOffsetY += y
                        SharedPreferencesManager.setStringData(ConstantUtil.CAMERA_FOCUS_OFFSET_Y, cameraFocusOffsetY.toString())
                    })
                }
            }



            Column(
                modifier = Modifier
                    .width(34.dp)
                    .padding(start = 2.dp, top = leftToolsTop, bottom = previews.instrumentHeight)
                    .verticalScroll(rememberScrollState())
                    .align(Alignment.TopStart)
                    .zIndex(1.2f)
            ) {
                if (mainVm.checkIsH20(currentMainPayload)) {
                    IconButton(
                        modifier = Modifier.size(40.dp),
                        onClick = {
                            enableLens = !enableLens
                        }) {
                        Image(
                            painter = painterResource(id = if (!enableLens) R.drawable.ic_actionbar_fpv_laser_normal_24 else R.drawable.ic_actionbar_fpv_laser_active_24),
                            contentDescription = "激光测距",
                        )
                    }
                }
                if (gimbalConnected) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(modifier = Modifier.size(40.dp)) {
                        IconButton(
                            modifier = Modifier
                                .size(40.dp),
                            onClick = {
                                // 显示云台控制
                                showGimbalControBox = !showGimbalControBox
                            }) {
                            Image(
                                painter = painterResource(
                                    id =
                                    if (gimbalMode == GimbalMode.FREE || gimbalCalibrationStatus) {
                                        R.drawable.ic_actionbar_menu_gimbal_free_24
                                    } else {
                                        R.drawable.ic_fpv_actionbar_gimbal_follow_active_24
                                    }
                                ),
                                contentDescription = "云台控制-角度",
                            )

                        }
                        Icon(
                            painter = painterResource(id = R.drawable.ic_arrow_right_small),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier
                                .rotate(45f)
                                .size(14.dp)
                                .align(Alignment.BottomEnd)
//                                .offset(x = 30.dp,y = 12.dp)
                        )
                        androidx.compose.animation.AnimatedVisibility(
                            visible = showGimbalControBox,
                            enter = fadeIn() + slideInHorizontally(
                                initialOffsetX = { it }
                            ),
                            exit = fadeOut() + slideOutHorizontally(
                                targetOffsetX = { it }
                            ),
                        ) {
                            Popup(
                                offset = IntOffset(x = 90, y = -180),
                                properties = PopupProperties(
                                    focusable = false
                                ),
                                onDismissRequest = {
                                    showGimbalControBox = false
                                }
                            ) {
                                Column(
                                    modifier = Modifier
                                        .width(46.dp)
                                        .height(240.dp)
                                ) {
                                    Column(modifier = Modifier
                                        .size(46.dp)
                                        .graphicsLayer {
                                            clip = true
                                            shape = RoundedCornerShape(corner = CornerSize(4.dp))
                                        }
                                        .background(Color(android.graphics.Color.parseColor("#ee1c1c1c")))
                                        .padding(4.dp)

                                    ) {
                                        Box(modifier = Modifier.size(38.dp, 36.dp)) {
                                            IconButton(onClick = {
                                                // 设置云台模式
                                                mainScope.launch {
                                                    if (GimbalMode.FREE == gimbalMode) {
                                                        mainVm.toSetGimbalMode(GimbalMode.YAW_FOLLOW)
                                                        // 消息提醒
                                                        ViewUtil.showToast(
                                                            context,
                                                            context.getString(R.string.pSetGimbalFollow),
                                                            Toast.LENGTH_SHORT
                                                        )
                                                    } else {
                                                        mainVm.toSetGimbalMode(GimbalMode.FREE)
                                                        // 消息提醒
                                                        ViewUtil.showToast(
                                                            context,
                                                            context.getString(R.string.pSetGimbalFree),
                                                            Toast.LENGTH_SHORT
                                                        )
                                                    }
                                                }
                                            }) {
                                                Image(
                                                    painter = painterResource(
                                                        id =
                                                        if (gimbalMode == GimbalMode.FREE || gimbalCalibrationStatus) {
                                                            R.drawable.ic_actionbar_menu_gimbal_free_24
                                                        } else {
                                                            R.drawable.ic_fpv_actionbar_gimbal_follow_active_24
                                                        }
                                                    ),
                                                    contentDescription = "云台控制-角度",
                                                )
                                            }
                                        }

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth(0.5f)
                                                .align(Alignment.CenterHorizontally)
                                        ) {
                                            Spacer(
                                                modifier = Modifier
                                                    .weight(0.4f)
                                                    .height(1.dp)
                                                    .background(
                                                        if (gimbalMode == GimbalMode.FREE || gimbalCalibrationStatus) {
                                                            Color.Yellow
                                                        } else {
                                                            Color(
                                                                android.graphics.Color.parseColor(
                                                                    "#ff595959"
                                                                )
                                                            )
                                                        }

                                                    )
                                            )
                                            Spacer(modifier = Modifier.weight(0.1f))
                                            Spacer(
                                                modifier = Modifier
                                                    .weight(0.4f)
                                                    .height(1.dp)
                                                    .background(
                                                        if (gimbalMode == GimbalMode.FREE || gimbalCalibrationStatus) {
                                                            Color(
                                                                android.graphics.Color.parseColor(
                                                                    "#ff595959"
                                                                )
                                                            )
                                                        } else {
                                                            Color.Yellow
                                                        }
                                                    )
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Column(modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .graphicsLayer {
                                            clip = true
                                            shape = RoundedCornerShape(corner = CornerSize(4.dp))
                                        }
                                        .background(Color(android.graphics.Color.parseColor("#ee1c1c1c")))
                                        .padding(4.dp)) {
                                        IconButton(onClick = {
                                            mainScope.launch {
                                                mainVm.resetGimbal(GimbalResetType.PITCH_YAW)
                                                // 消息提醒
                                                ViewUtil.showToast(
                                                    context,
                                                    context.getString(R.string.pGimbalBackCenter),
                                                    Toast.LENGTH_SHORT
                                                )
                                            }
                                        }) {
                                            Image(
                                                painter = painterResource(id = R.drawable.ic_actionbar_menu_gimbal_middle_normal_24),
                                                contentDescription = "云台回中",
                                            )
                                        }
                                        IconButton(onClick = {
                                            mainScope.launch {
                                                mainVm.resetGimbal(GimbalResetType.PITCH_UP_OR_DOWN_WITH_YAW_CENTER)
                                                // 消息提醒
                                                ViewUtil.showToast(
                                                    context,
                                                    context.getString(R.string.pGimbalDown),
                                                    Toast.LENGTH_SHORT
                                                )
                                            }
                                        }) {
                                            Image(
                                                painter = painterResource(id = R.drawable.ic_actionbar_menu_gimbal_middledown_normal_24),
                                                contentDescription = "云台向下",
                                            )
                                        }
                                        IconButton(onClick = {
                                            mainScope.launch {
                                                mainVm.resetGimbal(GimbalResetType.ONLY_YAW)
                                                // 消息提醒
                                                ViewUtil.showToast(
                                                    context,
                                                    context.getString(R.string.pGimbalYawCenter),
                                                    Toast.LENGTH_SHORT
                                                )
                                            }
                                        }) {
                                            Image(
                                                painter = painterResource(id = R.drawable.ic_actionbar_menu_gimbal_specialmiddle_normal_24),
                                                contentDescription = "云台偏航回中",
                                            )
                                        }
                                        IconButton(onClick = {
                                            mainScope.launch {
                                                mainVm.resetGimbal(GimbalResetType.PITCH_UP_OR_DOWN)
                                                // 消息提醒
                                                ViewUtil.showToast(
                                                    context,
                                                    context.getString(R.string.pGimbalPitchDown),
                                                    Toast.LENGTH_SHORT
                                                )
                                            }
                                        }) {
                                            Image(
                                                painter = painterResource(id = R.drawable.ic_actionbar_menu_gimbal_down_normal_24),
                                                contentDescription = "云台俯仰朝下",
                                            )
                                        }
                                    }
                                }
                            }

                        }
                    }

                }

            }



            Box(
                modifier = Modifier
                    .width(100.dp)
                    .height(100.dp)
                    .align(Alignment.Center)
                    .offset(cameraFocusOffsetX.dp, cameraFocusOffsetY.dp)
            ) {
                Icon(
//                    painter = painterResource(R.drawable.uav_ic_focus),
                    painter = painterResource(R.drawable.ic_camera_focus_4),

                    contentDescription = "focus",
                    tint = if (!enableLens) Color.White else Color.Red,
                    modifier = Modifier
                        .width(36.dp)
                        .height(36.dp)
//                        .rotate(45f)
                        .align(Alignment.Center)
                )
                if (enableLens) {
                    Text(
                        text = "RNG $lensRngValue", fontSize = 10.sp,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .offset(x = 22.dp, y = 30.dp),
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (fpvInteractionWidget != null) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = {
                        fpvInteractionWidget!!
                    })
            }


        }

        AndroidView(
            modifier = instrumentModifier.align(Alignment.BottomCenter).zIndex(2f),
            factory = { context ->
                HorizontalSituationIndicatorWidget(context).apply {
                    layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
                }
            },
            update = { it.setSimpleModeEnable(supportsLensControls) }
        )

        val density = LocalDensity.current
        var controlsWidth by remember(primaryComponentIndexType, supportsLensControls, density) { mutableStateOf(Dp.Infinity) }
        Row(
            Modifier.align(Alignment.TopEnd).zIndex(2f)
                .onSizeChanged { controlsWidth = with(density) { it.width.toDp() } }
                .padding(top = FlightControlGap, end = FlightControlGap, bottom = previews.cameraControlsBottomInset(controlsWidth))
        ) {
            if (supportsLensControls) {
                focalZoomWidget?.let { widget ->
                    AndroidView(factory = { widget }, modifier = Modifier
                        .padding(top = FlightActionHeight + FlightControlGap, end = FlightControlGap)
                        .size(42.dp, 250.dp))
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(FlightControlGap)) {
                Column(
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (showFPV && viewZoom != null) {
                        FlightToolButton(stringResource(R.string.flight_magnify) + " " + viewZoom + "×",
                            R.drawable.flight_ic_magnify, active = viewZoom != 1) {
                            val next = (viewZoom ?: 1) * 2
                            flyVm.setViewZoom(if (next > 4) 1 else next)
                        }
                    }
                    if (supportsLensControls) {
                        lensControlWidget?.let { widget -> AndroidView(factory = { widget }) }
                    }
                    if (primaryComponentIndexType != ComponentIndexType.FPV) {
                        val cameraIndex = if (primaryComponentIndexType == ComponentIndexType.LEFT_OR_MAIN &&
                            productType == ProductType.DJI_MATRICE_400) ComponentIndexType.PORT_1 else primaryComponentIndexType
                        val cameraPayload = baseInfoVM.getPayload(primaryComponentIndexType)
                        key(cameraIndex, cameraPayload?.isConnected) {
                            CameraControlComponent(cameraIndex, cameraLensType, cameraPayload)
                        }
                    }
                }
                psdkButton()
            }
        }
        if (supportsLensControls) {
            exposureSettingsPanel?.let { panel ->
                AndroidView(modifier = Modifier.align(Alignment.TopEnd).zIndex(2f), factory = { panel })
            }
        }

        LaunchedEffect(primaryComponentIndexType) {
            var currentLensType = CameraLensType.CAMERA_LENS_DEFAULT;

            delay(500)

            if (ComponentIndexType.FPV == primaryComponentIndexType) {
                // 当前是主摄像头
                if (flyVm.primaryLensType.value != null) {
                    currentLensType = flyVm.primaryLensType.value!!
                    cameraLensType = currentLensType
                }
            } else {
//                if (mainLensType != null) {
//                    currentLensType = mainLensType!!
//                }
                // 云台摄像头
                if (flyVm.secondLensType.value != null) {
                    currentLensType = flyVm.secondLensType.value!!
                }
                cameraLensType = currentLensType
                // 定义视图可见
                updateViewVisibility(lensControlWidget, primaryComponentIndexType, currentLensType);
                updateViewVisibility(focalZoomWidget, primaryComponentIndexType, currentLensType);
//                updateViewVisibility(
//                    cameraControlsWidget,
//                    primaryComponentIndexType,
//                    currentLensType
//                );
//                updateViewVisibility(focusModeWidget, primaryComponentIndexType, currentLensType);
//                updateViewVisibility(
//                    autoExposureLockWidget,
//                    primaryComponentIndexType,
//                    currentLensType
//                );

//                updateViewVisibility(focusExposureSwitchWidget, primaryComponentIndexType, currentLensType);

                focalZoomWidget?.updateCameraSource(primaryComponentIndexType, currentLensType);
                lensControlWidget?.updateCameraSource(primaryComponentIndexType, currentLensType)
//                cameraControlsWidget?.updateCameraSource(primaryComponentIndexType, currentLensType)
//                cameraVisiblePanelWidget?.updateCameraSource(
//                    primaryComponentIndexType,
//                    currentLensType
//                )
//                if (currentLensType == CameraLensType.CAMERA_LENS_THERMAL) {
//                    cameraNDVIPanelWidget?.updateCameraSource(
//                        primaryComponentIndexType,
//                        currentLensType
//                    )
//                    cameraNDVIPanelWidget?.visibility = View.VISIBLE;
//                } else {
//                    cameraNDVIPanelWidget?.visibility = View.INVISIBLE;
//                }
                delay(500)
                fpvInteractionWidget?.updateCameraSource(primaryComponentIndexType, currentLensType)
//                autoExposureLockWidget?.updateCameraSource(
//                    primaryComponentIndexType,
//                    currentLensType
//                )
//                delay(500)
//                // 设置默认aelock
//                autoExposureLockWidget?.setAutoExposureLock(true)
//                focusModeWidget?.updateCameraSource(it, currentLensType)
            }


//                focusExposureSwitchWidget?.updateCameraSource(it, currentLensType)

//            exposureSettingsPanel?.updateCameraSource(primaryComponentIndexType, currentLensType);

        }


        LaunchedEffect(mainLensType) {
            if (mainLensType != null && flyVm.primaryComponentIndexType.value != ComponentIndexType.FPV
                && flyVm.primaryComponentIndexType.value != null
            ) {
                cameraLensType = mainLensType!!

//                if (CameraLensType.CAMERA_LENS_THERMAL == mainLensType) {
//                    cameraNDVIPanelWidget?.updateCameraSource(
//                        flyVm.primaryComponentIndexType.value!!,
//                        flyVm.secondLensType.value!!
//                    )
//                    cameraNDVIPanelWidget?.visibility = View.VISIBLE;
//                } else {
//                    cameraNDVIPanelWidget?.visibility = View.INVISIBLE;
//                }
                // 定义视图可见
                updateViewVisibility(lensControlWidget, primaryComponentIndexType, mainLensType!!);
                updateViewVisibility(focalZoomWidget, primaryComponentIndexType, mainLensType!!);
//                updateViewVisibility(
//                    cameraControlsWidget,
//                    primaryComponentIndexType,
//                    mainLensType!!
//                );
//                updateViewVisibility(focusModeWidget, primaryComponentIndexType, currentLensType);
//                updateViewVisibility(
//                    autoExposureLockWidget,
//                    primaryComponentIndexType,
//                    mainLensType!!
//                );
                focalZoomWidget?.updateCameraSource(
                    primaryComponentIndexType,
                    mainLensType!!
                )
                lensControlWidget?.updateCameraSource(primaryComponentIndexType, mainLensType!!)
//                cameraControlsWidget?.updateCameraSource(primaryComponentIndexType, mainLensType!!)
//                cameraVisiblePanelWidget?.updateCameraSource(
//                    primaryComponentIndexType,
//                    mainLensType!!
//                )
//                cameraNDVIPanelWidget?.updateCameraSource(primaryComponentIndexType, mainLensType!!)
//                fpvInteractionWidget?.updateCameraSource(primaryComponentIndexType, mainLensType!!)
//
////                focusModeWidget?.updateCameraSource(it, currentLensType)
//                autoExposureLockWidget?.updateCameraSource(
//                    primaryComponentIndexType,
//                    mainLensType!!
//                )
//                delay(500)
//                // 设置默认aelock
//                autoExposureLockWidget?.setAutoExposureLock(true)
            }
        }

    }
}

private fun checkWithViewZoom(flyVm: FlyVm, primaryComponentIndexType: ComponentIndexType) {
//    if (primaryComponentIndexType == ComponentIndexType.FPV) {
    if (flyVm.viewZoom.value == null) {
        flyVm.setViewZoom(1)
    }

//    }

}

private fun updateViewVisibility(
    constraintLayout: ConstraintLayout?,
    indexType: ComponentIndexType,
    lensType: CameraLensType
) {
    constraintLayout?.visibility =
        if (ComponentIndexType.FPV == indexType) View.INVISIBLE else View.VISIBLE

}

@Composable
private fun mapBox(
    modifier: Modifier,
    leftToolsTop: Dp,
    previewBottomInset: Dp,
    psdkButton: @Composable () -> Unit,
    waypointMissionVm: WaypointMissionVm = WaypointMissionVmLocal.current
) {
    val flyVm = FlyVmLocal.current

    val locationVm = LocationVmLocal.current
    val mainVm = MainVmLocal.current;

    // 地图配置
    val mapConfMap = mainVm.mapConfMap

    val payloadInfoVm = PayloadInfoVmLocal.current;
    val mapType by mainVm.currentMapType.observeAsState(MapTypeEnum.AMAP)

    // amap定位客户端
//    var amapLocationClient: AMapLocationClient? = null
    val context = LocalContext.current
    val fullScreenType by flyVm.fullScreenType.observeAsState(initial = 1);
    // 航线id
    val waypointId by waypointMissionVm.waypointId.collectAsState()
    val waypointObj by waypointMissionVm.waypointObj.collectAsState()

    var mapWidget by remember { mutableStateOf<MapWidget?>(null) }

    var mapObj by remember { mutableStateOf<DJIMap?>(null) }

    var mapInitState by remember { mutableStateOf(false) }
    val mainScope = MainScope()

    // 遥控器实时位置
    val rcLocation by locationVm.rcLocation.observeAsState(null);
    // 遥控器最后一个位置
    val rcLastLocation by locationVm.rcLastLocation.observeAsState(null);
    // 飞行器最后一个位置
    val aircraftLastLocation by locationVm.aircraftLastLocation.observeAsState(null);
    // 地图最后中心点
    val mapCenterLocation by locationVm.mapCenterPosition.observeAsState(null);
//    var mapCenterLocation by remember { mutableStateOf<DJICameraPosition?>(null) }

    var componentInitState by remember { mutableStateOf(false) }


    var isLaunchedEffectCompleted by remember { mutableStateOf(false) }

    val showCh4History by payloadInfoVm.showCh4History.observeAsState(initial = false);
    // 飞行参数数据
    val flightInfoMap by payloadInfoVm.flightInfoMap.collectAsState()
    // 航线执行状态
    val waypointExecStatus by waypointMissionVm.waypointExecStatus.observeAsState()
    val mapDataStatus by mainVm.mapDataStatus.observeAsState()


    val heatMapChangeState by mainVm.heatMapChangeState.observeAsState()

    // 地图操作状态(0 默认状态， 1地图测距状态)
    var mapOperateState by remember { mutableIntStateOf(0) }

    // 地图事件注册对象
    val mapEventManager = remember{ MapEventManager()}


    LaunchedEffect(key1 = showCh4History) {
        if(showCh4History == true) {
            flyVm.setFullScreenType(2)
        }
    }

    LaunchedEffect(mapConfMap[ConstantUtil.MAP_CONF_SHOW_DATA_BLOCK],
        mapConfMap[ConstantUtil.MAP_CONF_SHOW_FLIGHT_LINE],mapConfMap[ConstantUtil.MAP_CONF_SHOW_HEATMAP],
        heatMapChangeState,mapObj) {
        if (mapObj == null) {
            return@LaunchedEffect
        }
        AppLog.i("mapChange", "mapConfigChange ${mapConfMap}")
        if (mainVm.mapDataObj != null && mainVm.mapDataList.isNotEmpty()) {
            // 执行地图绘制
            MapUtils.clearMapAddMarker()
            MapUtils.clearDrawTilesMap()

//            return@LaunchedEffect

//            MapUtils.drawTilesMap.clear()
            mainVm.sortMapDataList()

//            mainVm.mapDataList.sortBy{ it.orderId}
            payloadInfoVm.drawHistoryToMapHandle(mainVm.mapDataObj, mainVm.mapDataList.toList(), context,mainVm
                .mapDataStatus.value == 1)
//            drawHistoryToMap(mainVm.mapDataObj, mainVm.mapDataList, context, payloadInfoVm,mainVm.mapDataStatus.value == 1)
        }
    }

    LaunchedEffect(Unit) {
        mainScope.launch {
            try {
                SharedPreferencesManager.getStringData(ConstantUtil.SPM_MAP_TYPE)?.let {
                    mainVm.setCurrentMapType(enumValueOf(it))
                }
            } catch (_: Exception) {
            }
            isLaunchedEffectCompleted = true
        }
    }

    DisposableEffect(isLaunchedEffectCompleted, mapType) {
        if (isLaunchedEffectCompleted) {
            mainScope.launch {
                mapWidget = MapWidget(context).apply {
                    setMapType(DJIMap.MapType.SATELLITE)
                    isHomeMarkerEnabled = true
                    isAircraftMarkerEnabled = true
                    isGimbalAttitudeEnabled = true
                    directionToHomeWidth = 4f
                    directionToHomeColor = android.graphics.Color.parseColor("#fffe9d0a")
                    flightPathWidth = 5f
                }




//                if (mapType == MapTypeEnum.MapTiler) {
//                    mapWidget!!.initMapLibreMap("", MapWidget.OnMapReadyListener { map: DJIMap ->
//                        // 初始化amapUtils
//                        MapUtils.init(context, map, mapWidget!!)
//
//                        mapInitState = true
//
//                        map.setOnCameraChangeListener {
//                            mapCenterLocation = it
//                        }
//                    })
//                } else
                    if (mapType == MapTypeEnum.AMAP) {
                    mapWidget!!.initAMap(MapWidget.OnMapReadyListener { map: DJIMap ->
                        // 初始化amapUtils
                        MapUtils.init(context, map, mapWidget!!)
                        mapObj=map
                        mapInitState = true
                        // map.setOnMapClickListener(latLng -> onViewClick(mapWidget));
                        val uiSetting = map.uiSettings
                        uiSetting?.setZoomControlsEnabled(false)

                        map.setOnCameraChangeListener {
//                            mapCenterLocation = it
                            locationVm.setMapCenterPosition(it)
                        }

                        map.setOnMarkerDragListener(object: DJIMap.OnMarkerDragListener {
                            override fun onMarkerDragStart(marker: DJIMarker?) {
                                mapEventManager.dragListeners.values.forEach { listener ->
                                    listener.onMarkerDragStart(marker)
                                }
                            }

                            override fun onMarkerDrag(marker: DJIMarker?) {
                                mapEventManager.dragListeners.values.forEach { listener ->
                                    listener.onMarkerDrag(marker)
                                }
                            }

                            override fun onMarkerDragEnd(marker: DJIMarker?) {
                                mapEventManager.dragListeners.values.forEach { listener ->
                                    listener.onMarkerDragEnd(marker)
                                }
                            }

                        })

                        map.setOnMarkerClickListener { it ->
                            // 地图标记点击事件
                            mapEventManager.markerListeners.values.forEach { listener ->
                                listener.onMarkerClick(it)
                            }
                            true
                        }

                        // 地图底层对象点击监听
                        map.setOnMapClickListener { it ->
                            mapEventManager.clickListeners.values.forEach { listener ->
                                listener.onMapClick(it)
                            }
                            true
                        }
                    })
                } else if (mapType == MapTypeEnum.MAPBOX) {
                    // 初始化mapbox
                    mapWidget!!.initMapboxMap(context.getString(R.string.mapbox_access_token)) { map: DJIMap ->
                        // 初始化mapbox后续操作
                        MapUtils.init(context, map, mapWidget!!)
                        mapObj=map
                        mapInitState = true

                        map.setOnCameraChangeListener {
//                            mapCenterLocation = it
                            locationVm.setMapCenterPosition(it)
                        }

                        map.setOnMarkerDragListener(object: DJIMap.OnMarkerDragListener {
                            override fun onMarkerDragStart(marker: DJIMarker?) {
                                mapEventManager.dragListeners.values.forEach { listener ->
                                    listener.onMarkerDragStart(marker)
                                }
                            }

                            override fun onMarkerDrag(marker: DJIMarker?) {
                                mapEventManager.dragListeners.values.forEach { listener ->
                                    listener.onMarkerDrag(marker)
                                }
                            }

                            override fun onMarkerDragEnd(marker: DJIMarker?) {
                                mapEventManager.dragListeners.values.forEach { listener ->
                                    listener.onMarkerDragEnd(marker)
                                }
                            }

                        })

                        map.setOnMarkerClickListener { it ->
                            // 地图标记点击事件
                            mapEventManager.markerListeners.values.forEach { listener ->
                                listener.onMarkerClick(it)
                            }
                            true
                        }

                        // 地图底层对象点击监听
                        map.setOnMapClickListener { it ->
                            mapEventManager.clickListeners.values.forEach { listener ->
                                listener.onMapClick(it)
                            }
                            true
                        }
                    }
                }


            }

        }
        onDispose {
//            MapUtils.destroy()
            // 停止amap定位
//            try {
//                amapLocationClient?.stopLocation()
//            } catch (e: Exception) {
//                AppLog.i("amapLocation", "stop loation Error", e)
//            }

            mapInitState = false
            mapWidget?.map?.removeAllOnCameraChangeListeners()
            mapWidget?.onDestroy()
            mapWidget = null

            // 清除已绘制的图块map
            MapUtils.startDrawPosition = null
            mainScope.launch{
                MapUtils.clearDrawTilesMap()
            }
//            MapUtils.drawTilesMap.clear()
            mapObj?.let{
                MapUtils.destroy(it)
            }

            locationVm.setRcLocation(null)
            locationVm.setRcLastLocation(null)
            locationVm.setAircraftLastLocation(null)
        }
    }

    LaunchedEffect(mapInitState) {
        if (mapInitState) {
            // 判断获得最后的遥控器位置信息，并定义
            val lastRcLocation = SharedPreferencesManager.getRcLastLocation()
            if (lastRcLocation != null) {
                locationVm.setRcLastLocation(lastRcLocation)
            }
            // 获得最后的飞机位置
            val lastAircraftLocation = SharedPreferencesManager.getAircraftLastLocation()
            if (lastAircraftLocation != null) {
                locationVm.setAircraftLastLocation(lastAircraftLocation)
            }

//
//            //            设备定位
//            AMapLocationClient.updatePrivacyShow(context, true, true)
//            AMapLocationClient.updatePrivacyAgree(context, true)
//            try {
//                amapLocationClient = AMapLocationClient(context)
//
//                val mOption = AMapLocationClientOption()
//                //设置返回地址信息，默认为true
//                mOption.setNeedAddress(true);
//                mOption.setLocationMode(AMapLocationClientOption.AMapLocationMode.Hight_Accuracy);
//                //设置定位间隔,单位毫秒,默认为2000ms
//                mOption.setInterval(10000);
//                //设置定位监听
//                amapLocationClient?.setLocationListener {
//                    val djiLatLng = dji.v5.ux.mapkit.amap.utils.AMapUtils.fromLatLng(
//                        LatLng(
//                            it.latitude,
//                            it.longitude
//                        )
//                    )
//                    locationVm.setRcLocation(djiLatLng)
//                    SharedPreferencesManager.setRcLastLocation(djiLatLng)
//                };
//                amapLocationClient?.setLocationOption(mOption);
//                amapLocationClient?.startLocation()
//            } catch (e: Exception) {
//
//                AppLog.i("amapLocation", "start location Error", e)
//            }
            if (rcLocation != null) {
                MapUtils.rcLocationMarket(rcLocation!!, 1)
            } else if (rcLastLocation != null) {
                MapUtils.rcLocationMarket(rcLastLocation!!, 2)
            }
            if (!componentInitState) {
                componentInitState = true
                if (lastAircraftLocation != null) {
                    mapWidget!!.map?.moveCamera(
                        DJICameraUpdateFactory.newCameraPosition(
                            DJICameraPosition
                                .Builder()
                                .bearing(0f)
                                .target(lastAircraftLocation)
                                .zoom(14f)
                                .build()
                        )
                    )
                } else if (lastRcLocation != null) {
                    mapWidget!!.map?.moveCamera(
                        DJICameraUpdateFactory.newCameraPosition(
                            DJICameraPosition
                                .Builder()
                                .bearing(0f)
                                .target(lastRcLocation)
                                .zoom(14f)
                                .build()
                        )
                    )
                }
            }

            //判断如果mapCenterLocation不为空，则定位到此处
            if (mapCenterLocation != null) {
                mapWidget!!.map?.moveCamera(
                    DJICameraUpdateFactory.newCameraPosition(
                        DJICameraPosition
                            .Builder()
                            .bearing(0f)
                            .target(mapCenterLocation!!.position)
                            .zoom(
                                convertMapLibreZoomToAmapZoom(mapCenterLocation!!.zoom)
                            )
                            .build()

                    )
                )
            }


        }
    }

    LaunchedEffect(fullScreenType) {
        mainScope.launch {
            if (mapWidget?.map != null && mapWidget?.map!!.cameraPosition != null) {
                mapWidget!!.map?.moveCamera(
                    DJICameraUpdateFactory.newCameraPosition(
                        DJICameraPosition
                            .Builder()
                            .bearing(0f)
                            .target(mapWidget!!.map!!.cameraPosition.target)
                            .zoom(mapWidget!!.map!!.cameraPosition.zoom)
                            .build()
                    )
                )
            }
        }
    }

    LaunchedEffect(rcLocation) {
        if (rcLocation != null) {
            // 遥控器实时位置
            MapUtils.rcLocationMarket(rcLocation!!, 1)
        }
    }

    DisposableEffect(waypointObj) {
        if (waypointObj != null && waypointObj?.kmzInfo != null && mapWidget?.map != null) {
            drawWaylineToMap(waypointObj!!, mapWidget?.map!!, context)
        }
        onDispose {
            mapWidget?.map?.let { clearWaylineMap() }
        }
    }

    Box(modifier = modifier) {

        if (mapWidget != null) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = {
                    mapWidget!!.onCreate(Bundle())
                    mapWidget!!
                }
            )
        }

        if (fullScreenType != 2) {
            Box(modifier = Modifier
                .fillMaxSize()
//                    .background(Color.White.copy(alpha = 0.1f))
                .clickable {
                    flyVm.setFullScreenType(2);
                }) {
            }
        }
        if (fullScreenType == 2) {

            // 地图左侧按钮
            mapWidget?.let{
                mapObj?.let{
                    MapLeftBtn(mapWidget!!,
                        Modifier.align(Alignment.TopStart).padding(start = 2.dp, top = leftToolsTop).zIndex(9f),
                        mapOperateState, mapEventManager, { state ->
                            mapOperateState = state
                        })
                }
            }
            // 地图顶部提醒消息按钮
            mapWidget?.let{
                MapTopMessage(it, Modifier.align(Alignment.TopCenter).padding(10.dp).zIndex(9f).offset(y = 10.dp), mapOperateState, { state ->
                    mapOperateState = state
                })
            }

            Column(
                Modifier.align(Alignment.TopEnd).zIndex(5f)
                    .padding(top = 10.dp, end = FlightControlGap, bottom = previewBottomInset)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(FlightControlGap)
            ) {
                mapWidget?.let { widget ->
                    mapRightConfBtn(widget)
                    mapRightOptions(widget, mapCenterLocation)
                }
                psdkButton()
            }

            // 飞行姿态信息
            if (!showCh4History && mapDataStatus == 1) {
                var boxHeight = if(waypointExecStatus == 1) 92.dp else 64.dp
                Column(modifier = Modifier.zIndex(5f)
                    .fillMaxWidth(0.5f).height(boxHeight)
                    .align(Alignment.BottomCenter)
                    .offset(x = 0.dp, y = (-6).dp)
                    .background(Color.Black.copy(0.8f),shape = RoundedCornerShape(6.dp))
                    .padding(6.dp)
                ) {
                    if (waypointExecStatus == 1 && waypointObj != null) {
                        Row(modifier = Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("RtLength:${waypointObj?.waylineDistance} m", color = Color.LightGray, fontSize = 8.sp)
                            Text("EstTime:${waypointObj?.waylineExecTime?.div(60) ?: 0} m ${waypointObj?.waylineExecTime?.rem(60) ?: 0} s", color = Color.LightGray, fontSize = 8.sp)
                            Text("Pos:${flightInfoMap.getOrDefault("Pos", "--,--")}", color = Color.LightGray, fontSize = 8.sp)
                        }
                        HorizontalDivider(Modifier.fillMaxWidth().background(Color.LightGray))
                        Row(modifier = Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("RelAlt:${flightInfoMap.getOrDefault("RelAlt", "-")}m", color = Color.LightGray, fontSize = 8.sp)
                            Text("GHDist:${flightInfoMap.getOrDefault("GHDist", "-")}m", color = Color.LightGray, fontSize = 8.sp)
//                                Text("Alt:${flightInfoMap.getOrDefault("Alt", "-")}m", color = Color.LightGray, fontSize = 8.sp)
                            Text("Spd:${flightInfoMap.getOrDefault("Spd", "-")}m/s", color = Color.LightGray, fontSize = 8.sp)
                            Text("VSpd:${flightInfoMap.getOrDefault("VSpd", "-")}m/s", color = Color.LightGray, fontSize = 8.sp)
                        }
                        HorizontalDivider(Modifier.fillMaxWidth().background(Color.LightGray))
                        Row(modifier = Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Points:${flightInfoMap.getOrDefault("Points", "-")}/${waypointObj?.waylinePointNum}", color = Color.LightGray, fontSize = 8.sp)
                            Text("Alarms:${flightInfoMap.getOrDefault("Alarms", "0")}", color = Color.LightGray, fontSize = 8.sp)
                            Text("AlarmArea:${flightInfoMap.getOrDefault("AlarmArea", "0")}", color = Color.LightGray, fontSize = 8.sp)
                        }
                    } else {
                        Row(modifier = Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("RelAlt:${flightInfoMap.getOrDefault("RelAlt", "-")}m", color = Color.LightGray, fontSize = 8.sp)
                            Text("GHDist:${flightInfoMap.getOrDefault("GHDist", "-")}m", color = Color.LightGray, fontSize = 8.sp)
//                                Text("Alt:${flightInfoMap.getOrDefault("Alt", "-")}m", color = Color.LightGray, fontSize = 8.sp)
                            Text("Spd:${flightInfoMap.getOrDefault("Spd", "-")}m/s", color = Color.LightGray, fontSize = 8.sp)
                            Text("VSpd:${flightInfoMap.getOrDefault("VSpd", "-")}m/s", color = Color.LightGray, fontSize = 8.sp)
                        }
                        HorizontalDivider(Modifier.fillMaxWidth().background(Color.LightGray))
                        Row(modifier = Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Alarms:${flightInfoMap.getOrDefault("Alarms", "0")}", color = Color.LightGray, fontSize = 8.sp)
                            Text("AlarmArea:${flightInfoMap.getOrDefault("AlarmArea", "0")}", color = Color.LightGray, fontSize = 8.sp)
                            Text("Pos:${flightInfoMap.getOrDefault("Pos", "--,--")}", color = Color.LightGray, fontSize = 8.sp)
                        }
                    }

                }
            }

        }

    }
}

fun convertAmapZoomToMapLibreZoom(amapZoom: Float): Float {
    return amapZoom - 1
//    val amapMinZoom = 3.0f
//    val amapMaxZoom = 19.0f
//    val maplibreMinZoom = 0.0f
//    val maplibreMaxZoom = 22.0f
//
//    return ((amapZoom - amapMinZoom) / (amapMaxZoom - amapMinZoom)) * (maplibreMaxZoom - maplibreMinZoom) + maplibreMinZoom
}

fun convertMapLibreZoomToAmapZoom(maplibreZoom: Float): Float {
    return maplibreZoom
//    val amapMinZoom = 3.0f
//    val amapMaxZoom = 19.0f
//    val maplibreMinZoom = 0.0f
//    val maplibreMaxZoom = 22.0f
//
//    return ((maplibreZoom - maplibreMinZoom) / (maplibreMaxZoom - maplibreMinZoom)) * (amapMaxZoom - amapMinZoom) + amapMinZoom
}
@Composable
fun ColorPickerComponentWidget(indexKey:Int, colorData:String, setColorData:(indexKey: Int?,colorData:String) -> Unit) {
    val controller = rememberColorPickerController()
    val itemColor = colorData.toLong(16).toInt()
    HsvColorPicker(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp)
            .padding(10.dp),
        controller = controller,
        initialColor = Color(itemColor),
        onColorChanged = { colorEnvelope: ColorEnvelope ->
//            // do something
//            AppLog.i("colorPicker", "colorValue $colorEnvelope")
            setColorData(indexKey, colorEnvelope.hexCode)
        })
}

/**
 * 地图顶部状态提醒消息组件，可以退出当前组件
 */
@Composable
fun MapTopMessage(mapWidget: MapWidget, modifier:Modifier, mapOperateState:Int, changeMapOperateState:(mapOperateState:Int) -> Unit) {
    if (mapOperateState == 0) {
        return
    }

    val message = when(mapOperateState) {
        1 -> stringResource(R.string.mapRulerMessage)
        else -> stringResource(R.string.mapDefaultMessage)
    }
    Row (modifier = modifier.background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(4.dp)).padding(5.dp), verticalAlignment = Alignment.CenterVertically){

        Text(message, color = Color.White)
        Spacer(Modifier.width(10.dp))
        Icon(painterResource(dji.v5.ux.R.drawable.uxsdk_ic_close),
            contentDescription = "close", tint = Color.White,
            modifier = Modifier.size(12.dp)
                .clickable {
                    changeMapOperateState(0)
                })
    }
}


/**
 * 地图左侧组件
 */
@Composable
fun MapLeftBtn(mapWidget: MapWidget, modifier:Modifier, mapOperateState:Int, mapEventManager: MapEventManager, changeMapOperateState:(mapOperateState:Int) -> Unit) {
    val map = MapUtils.getDjiMap()
    if (map == null) {
        return
    }
    val context = MapUtils.getContext()
    // 测量点数据
    val measurePoints = remember {mutableStateListOf<WaypointInfoDTO>()}


    LaunchedEffect(mapOperateState) {
        if (mapOperateState == 1) {
            mapEventManager.addClickListener({point ->
                // 地图点击处理
                AppLog.i("MapLeftBtn", "onMapClick $point")
                var pointSize = measurePoints.size
                // 地图添加点
                if (pointSize == 2) {
                    // 清除原来的数据
                    measurePoints.forEach { onePoint ->
                        onePoint.waypointMapDTO.mapPoint?.remove()
                        onePoint.waypointMapDTO.mapPrevLine0?.remove()
                        onePoint.waypointMapDTO.mapDistanceText?.remove()
                    }
                    measurePoints.clear()
                    pointSize = 0
                }
                // 添加标记点
                val mapPoint = map.addMarker(DJIMarkerOptions().position(point)
                    .icon(
                        DJIBitmapDescriptorFactory.fromBitmap(
                            ViewUtil.getBitmapFromVectorDrawable(
                                ContextCompat.getDrawable(context, R.drawable.map_measure_point)!!)))
                    .title("measure_point_$pointSize")
                    .anchor(0.5f, 0.5f).draggable(true)
                    .zIndex(3)
                    .draggable(true)
                    .visible(true))

                val waypointInfo = WaypointInfoDTO(position = point, waypointMapDTO = WaypointMapDTO(mapPoint = mapPoint,mapText = null) )

                if (pointSize == 1) {
                    val prevPoint = measurePoints.get(0)
                    // 添加线 和 距离
                    // 添加航线(两条，一条上一个点到addBtn ,第二条addBtn 到第二个点)
                    val polyLineResult0 = map.addPolyline(
                        DJIPolylineOptions().zIndex(1f).addAll(
                            mutableListOf(
                                DJILatLng(prevPoint.position.latitude, prevPoint.position.longitude),
                                point
                            )
                        ).width(10f).color(android.graphics.Color.parseColor("#fffbc12d"))
                    )
                    // 计算距离
                    val toPrevDistance = GeoUtils.distanceMeterDouble(GeoLngLatDTO(point.longitude,point.latitude),
                        GeoLngLatDTO(prevPoint.position.longitude,prevPoint.position.latitude))

                    val textPosition = DJILatLng((point.latitude+prevPoint.position.latitude)/2,(point.longitude+prevPoint.position.longitude)/2)

                    val lineText = map.addText(
                        DJITextOptions().text("D ${DecimalFormat("#.#").format(toPrevDistance)}m").fontSize(MAP_TEXT_SIZE_0)
                            .position(textPosition)
                            .anchor(DJITextOptions.ANCHOR_TOP)
                            .offset(listOf(0.0, -2.1))
                            .fontColor(android.graphics.Color.parseColor("#ff000000"))
                            .backgroundColor(android.graphics.Color.parseColor("#eeffffff")).zIndex(4f)
                    )
                    waypointInfo.waypointMapDTO.mapDistanceText = lineText
                    waypointInfo.waypointMapDTO.mapPrevLine0 = polyLineResult0
                }



                measurePoints.add(waypointInfo)

            },
                MapEventManager.MEASURE_DISTANCE_KEY)

            mapEventManager.addDragListener(object: DJIMap.OnMarkerDragListener {
                override fun onMarkerDragStart(marker: DJIMarker?) {
                    AppLog.i("MapLeftBtn", "onMarkerDragStart $marker")
                }

                override fun onMarkerDrag(marker: DJIMarker?) {
                    AppLog.i("MapLeftBtn", "onMarkerDrag $marker")
                    // 获得index
                    var pointIndex = 0
                    try {
                        if (marker?.title?.isNotBlank() != true) {
                            return
                        }
                        marker.title?.let {
                            pointIndex = it.substring(it.lastIndexOf("_")+1).toInt()
                        }
                        // 获得点
                        if (measurePoints.size < 2) {
                            return
                        }
                        val currentPoint = measurePoints.get(pointIndex)
                        marker.position?.let{
                            currentPoint.position = it
                        }
                        val prevPoint = if(pointIndex == 0) currentPoint else measurePoints.get(pointIndex-1)
                        val nextPoint =  if(pointIndex == 0) measurePoints.get(pointIndex+1) else currentPoint
                        nextPoint.waypointMapDTO.mapPrevLine0?.let{
                            it.points = listOf(prevPoint.position, nextPoint.position)
                        }
                        val textPosition = DJILatLng((prevPoint.position.latitude+nextPoint.position.latitude)/2,
                            (prevPoint.position.longitude+nextPoint.position.longitude)/2)

                        // 计算距离
                        val toPrevDistance = GeoUtils.distanceMeterDouble(GeoLngLatDTO(prevPoint.position.longitude,prevPoint.position.latitude),
                            GeoLngLatDTO(nextPoint.position.longitude,nextPoint.position.latitude))
                        nextPoint.waypointMapDTO.mapDistanceText?.let{
                            it.setText("D ${DecimalFormat("#.#").format(toPrevDistance)}m")
                            it.setPosition(textPosition)
                        }
                    }catch (e:Exception) {
                        return
                    }
                }

                override fun onMarkerDragEnd(marker: DJIMarker?) {
                    AppLog.i("MapLeftBtn", "onMarkerDragEnd $marker")

                }

            },MapEventManager.MEASURE_DISTANCE_KEY)
        } else {
            mapEventManager.removeDragListener(MapEventManager.MEASURE_DISTANCE_KEY)
            mapEventManager.removeClickListener(MapEventManager.MEASURE_DISTANCE_KEY)
            mapEventManager.removeMarkerListener(MapEventManager.MEASURE_DISTANCE_KEY)

            // 清除原来的数据
            measurePoints.forEach { onePoint ->
                onePoint.waypointMapDTO.mapPoint?.remove()
                onePoint.waypointMapDTO.mapPrevLine0?.remove()
                onePoint.waypointMapDTO.mapDistanceText?.remove()
            }
            measurePoints.clear()
        }
        AppLog.i("MapLeftBtn", "mapoperateState $mapOperateState")
    }

    Column(modifier = modifier) {
        Icon(painterResource(R.drawable.mission_ic_ruler_45),
            contentDescription = "ruler", tint = if (mapOperateState == 1) Color(0xff006cf6) else Color.DarkGray,
            modifier = Modifier.size(38.dp)
                .background(Color.White, shape = RoundedCornerShape(8.dp)).padding(8.dp).clickable {
                    if (mapOperateState == 1) {
                        changeMapOperateState(0)
                    } else {
                        changeMapOperateState(1)
                    }
                })
    }
}

/**
 * 地图右侧按钮组件
 */
@Composable
fun mapRightConfBtn(mapWidget: MapWidget) {
    val mainVm  = MainVmLocal.current

    val context = LocalContext.current
    // 地图配置
    val mapConfMap = mainVm.mapConfMap

    var showConfigPopup by remember { mutableStateOf(false) }
    val density = LocalDensity.current.density
    val (showDataBlock, onShowDataBlockChange) = remember { mutableStateOf(false) }
    val (showFlightLine, onShowFlightLineChange) = remember {
        mutableStateOf(true)
    }
    val (showHeatMap,onShowHeatMapChange) =  remember {
        mutableStateOf(true)
    }

    val (showHeatMapConfig, setShowHeatMapConfig) = remember{
        mutableStateOf(false)
    }
    val heatMapColorConfigs = mainVm.heatMapColorConfig

    val (showColorPicker, setShowColorPicker) = remember{
        mutableStateOf(false)
    }
    val scope = rememberCoroutineScope();


    val (colorPickerIndexKey,setColorPickerIndexKey) = remember { mutableStateOf<Int?>(null) }

    val (colorPickerData,setColorPickerData) = remember { mutableStateOf<String?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }


    val localHeatMapConfigs = remember { mutableStateListOf<HeatMapColorConfigPairDTO>() }
    LaunchedEffect(Unit) {
        localHeatMapConfigs.clear()
        localHeatMapConfigs.addAll(mainVm.heatMapColorConfig)

        val heatMapConfigJsonStr = SharedPreferencesManager.getStringData(ConstantUtil.HEATMAP_COLOR_CONFIG)
        try {
            val type = object : TypeToken<MutableList<HeatMapColorConfigPairDTO>>() {}.type

            var parseResult:MutableList<HeatMapColorConfigPairDTO> = GsonSingleton.gson.fromJson(heatMapConfigJsonStr, type)
            if (parseResult.size != 4) {
                parseResult = mutableListOf(HeatMapColorConfigPairDTO(0, "ffa0d6a4", "0"),
                    HeatMapColorConfigPairDTO(1250, "fff7f536", "1250"),
                    HeatMapColorConfigPairDTO(10000, "ffff7f0e", "10000"),
                    HeatMapColorConfigPairDTO(25000, "ffd62728", "25000"))
            }
            mainVm.saveHeatMapColorConfig(parseResult)
        } catch (e:Exception){
            CrashReport.postCatchedException(e)
            mainVm.saveHeatMapColorConfig(mutableListOf(HeatMapColorConfigPairDTO(0, "ffa0d6a4", "0"),
                HeatMapColorConfigPairDTO(1250, "fff7f536", "1250"),
                HeatMapColorConfigPairDTO(10000, "ffff7f0e", "10000"),
                HeatMapColorConfigPairDTO(25000, "ffd62728", "25000")))
        }
    }

    // 地图绘制元素的基础配置按钮，点击按钮弹窗
    LaunchedEffect(showConfigPopup) {
        if (showConfigPopup) {
            onShowDataBlockChange(mapConfMap.getOrDefault(ConstantUtil.MAP_CONF_SHOW_DATA_BLOCK, false))
            onShowFlightLineChange(mapConfMap.getOrDefault(ConstantUtil.MAP_CONF_SHOW_FLIGHT_LINE, true))
            onShowHeatMapChange(mapConfMap.getOrDefault(ConstantUtil.MAP_CONF_SHOW_HEATMAP, true))
        }
    }

    LaunchedEffect(colorPickerIndexKey) {
        setShowColorPicker(false)
        if (colorPickerIndexKey != null) {
            setShowColorPicker(true)
        }
    }

    Row() {
        if (mapConfMap[ConstantUtil.MAP_CONF_SHOW_HEATMAP] == true && mainVm.mapDataStatus.value == 2) {
            Column(Modifier.clickable {
                setShowHeatMapConfig(true)
            }) {
                Box(modifier = Modifier.width(120.dp).height(20.dp)
                    .background(
                        Brush.horizontalGradient(
                            colorStops = heatMapColorConfigs.map{ it.data.toFloat()/25000 to Color(it.color.toLong(16).toInt())}.toTypedArray()
//                            arrayOf(0.0f to Color.Green, 0.2f to Color.Yellow, 0.9f to Color.Blue, 1.0f to Color.Red)
                        )
                    )){
                }
                Row(modifier = Modifier.width(120.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("0", color = Color.White, fontSize = 10.sp, lineHeight = 10.sp, fontWeight = FontWeight.Bold)
                    Text("25000", color = Color.White, fontSize = 10.sp,lineHeight = 10.sp,fontWeight = FontWeight.Bold)
                }
                if (showHeatMapConfig) {




//                    val heatMapColorConfigs = mainVm.heatMapColorConfig

                    Popup(alignment = Alignment.TopEnd,
                        onDismissRequest = {
                            setShowHeatMapConfig(false)
                        },
                        properties = PopupProperties(
                            focusable = true
                        ),
                        ) {
                        Column(modifier = Modifier
                            .width(200.dp)
//                            .height(140.dp)
                            .background(Color.White, RoundedCornerShape(6.dp))
                            .padding(12.dp, 6.dp)) {
                            Text("Heatmap Color Config", fontSize = 12.sp)
                            Spacer(Modifier.height(4.dp))
                            // 第一个值的配置
                            LazyColumn{
                                itemsIndexed(localHeatMapConfigs) { indexKey,item ->
                                    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp)) {
                                        Box(modifier = Modifier
                                            .size(100.dp, 28.dp)
                                            .background(
                                                Color(android.graphics.Color.parseColor("#fff0f0f0")),
                                                shape = RoundedCornerShape(4.dp)
                                            )
                                            .align(Alignment.CenterVertically)
                                            .padding(start = 6.dp),
                                            contentAlignment = Alignment.Center) {
                                            BasicTextField(
                                                value = "${item.dataStr}",
                                                onValueChange = { newData ->
                                                    val beforeObj = localHeatMapConfigs.get(indexKey)
                                                    localHeatMapConfigs.set(indexKey, HeatMapColorConfigPairDTO(beforeObj.data, beforeObj.color, newData))
                                                    job?.cancel()
                                                    job = scope.launch(Dispatchers.IO) {
                                                        delay(1000)
                                                        try {
                                                            // 检查数据是否超出范围
                                                            val prevData =
                                                                if (indexKey > 0) localHeatMapConfigs.get(
                                                                    indexKey - 1
                                                                ).data else 0
                                                            val nextData =
                                                                if (indexKey < 3) localHeatMapConfigs.get(
                                                                    indexKey + 1
                                                                ).data else 25000
                                                            if (newData.toInt() <= prevData || newData.toInt() >= nextData) {
                                                                if (!(indexKey == 0 && newData.toInt() == 0) || (indexKey == 3 && newData.toInt() == 25000)) {
                                                                    localHeatMapConfigs.set(indexKey, HeatMapColorConfigPairDTO(beforeObj.data, beforeObj.color, beforeObj.dataStr))
                                                                    ViewUtil.showToast(
                                                                        context,
                                                                        "HeatMap Config Data must in ($prevData, $nextData)"
                                                                    )
                                                                    return@launch
                                                                }
                                                            }
                                                            localHeatMapConfigs.set(indexKey, HeatMapColorConfigPairDTO(newData.toInt(), beforeObj.color, newData))

                                                        } catch (e: Exception) {
                                                            localHeatMapConfigs.set(indexKey, HeatMapColorConfigPairDTO(beforeObj.data, beforeObj.color, beforeObj.dataStr))
                                                            ViewUtil.showToast(
                                                                context,
                                                                "HeatMap Config Data value is incorrect"
                                                            )
                                                            return@launch
                                                        }

                                                    }
                                                },singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                            )
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        val itemColor = item.color.toLong(16).toInt()
                                        Box(Modifier.size(28.dp).border(if(colorPickerIndexKey == indexKey) 2.dp else 1.dp, Color.DarkGray).background(Color(itemColor)).clickable {
                                            // 显示调色板，
                                            setColorPickerIndexKey(indexKey)
                                            setColorPickerData(item.color)

                                        })
                                    }
                                    Spacer(Modifier.height(3.dp))
                                }
                            }
                            if (showColorPicker) {
                                colorPickerIndexKey?.let{
                                    colorPickerData?.let{
                                        key(colorPickerIndexKey) {
                                            ColorPickerComponentWidget(colorPickerIndexKey,colorPickerData) { index,colorData ->
                                                localHeatMapConfigs.set(index!!, HeatMapColorConfigPairDTO(localHeatMapConfigs.get(index).data, colorData, localHeatMapConfigs.get(index).data.toString()))

                                            }
                                        }

                                    }
                                }

                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Box(modifier = Modifier.background(Color(0xff8b8b8b),shape = RoundedCornerShape(4.dp)).padding(6.dp).clickable {
                                    localHeatMapConfigs.clear()
                                    localHeatMapConfigs.addAll(mainVm.heatMapColorConfig)
                                    setShowHeatMapConfig(false)
                                }) {
                                    Text(stringResource(id=R.string.commonCancel), fontSize = 14.sp, color = Color.White)
                                }
                                Box(modifier = Modifier.background(Color(0xff1e79fe),shape = RoundedCornerShape(4.dp)).padding(6.dp).clickable {
                                    mainVm.saveHeatMapColorConfig(localHeatMapConfigs)
                                    setShowHeatMapConfig(false)
                                }) {
                                    Text(stringResource(id=R.string.commonConfirm), fontSize = 14.sp, color = Color.White)
                                }
                            }
                        }
                    }
                }
            }
        }


        Spacer(Modifier.width(20.dp))
        Column {
            if (showConfigPopup) {
                Popup(
                    alignment = Alignment.TopEnd,
                    offset = IntOffset((density*(-46)).toInt(), 0),
////                offset = IntOffset(-860, -520),
                    onDismissRequest = {
                        showConfigPopup = false
                    },
                    properties = PopupProperties(
                        focusable = true
                    ),
                ) {
                    Column(modifier = Modifier
                        .width(200.dp)
                        .height(140.dp)
                        .background(Color.White, RoundedCornerShape(6.dp))
                        .padding(6.dp)) {
                        Row(modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = showDataBlock,
                                onValueChange = {
                                    onShowDataBlockChange(it)
                                },
                                role = Role.Checkbox
                            ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = showDataBlock, onCheckedChange = null)
                            Text(stringResource(id=R.string.mapSetShowDataTile), fontSize = 12.sp, color = Color(0xff222222))
                        }
                        Row(modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = showFlightLine,
                                onValueChange = {
                                    onShowFlightLineChange(it)
                                },
                                role = Role.Checkbox
                            ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = showFlightLine, onCheckedChange = null)
                            Text(stringResource(id=R.string.mapSetShowWayline), fontSize = 12.sp, color = Color(0xff222222))
                        }
                        Row(modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = showHeatMap,
                                onValueChange = {
                                    onShowHeatMapChange(it)
                                },
                                role = Role.Checkbox
                            ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = showHeatMap, onCheckedChange = null)
                            Text(stringResource(id=R.string.mapSetShowHeatMap), fontSize = 12.sp, color = Color(0xff222222))
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Box(modifier = Modifier.background(Color(0xff1e79fe),shape = RoundedCornerShape(4.dp)).padding(6.dp).clickable {
                                showConfigPopup = false
                                // 定义地图展示的数据变化
                                mainVm.mapConfMap.put("showDataBlock", showDataBlock)
                                mainVm.mapConfMap.put("showFlightLine",showFlightLine)
                                mainVm.mapConfMap.put("showHeatmap",showHeatMap)

                                // 大疆自己地图widget方法，设置航线不显示
                                if (!showFlightLine) {
                                    mapWidget.isFlightPathEnabled = false
                                } else {
                                    mapWidget.isFlightPathEnabled = true
                                }

                                MapUtils.mapConf = mainVm.mapConfMap.toMap()
                            }) {
                                Text(stringResource(id=R.string.commonConfirm), fontSize = 14.sp, color = Color.White)
                            }
//                        Button(onClick = {
//                            showConfigPopup = false
//                            // 定义地图展示的数据变化
//                            mainVm.mapConfMap.put("showDataBlock", showDataBlock)
//                            mainVm.mapConfMap.put("showFlightLine",showFlightLine)
//                            mainVm.mapConfMap.put("showHeatmap",showHeatMap)
//
//                            // 大疆自己地图widget方法，设置航线不显示
//                            if (!showFlightLine) {
//                                mapWidget.isFlightPathEnabled = false
//                            } else {
//                                mapWidget.isFlightPathEnabled = true
//                            }
//
//                            MapUtils.mapConf = mainVm.mapConfMap.toMap()
//
//                        },modifier = Modifier.padding(0.dp).fillMaxWidth(0.49f),
//                            shape = RoundedCornerShape(4.dp),
//                            colors = ButtonDefaults.buttonColors(
//                                containerColor = Color(
//                                    android.graphics.Color.parseColor(
//                                        "#ff1e79fe"
//                                    )
//                                )
//                            ),
//                            ) {
//                            Text(stringResource(id=R.string.commonConfirm), fontSize = 14.sp)
//                        }

                            Spacer(Modifier.width(10.dp))
                            Box(modifier = Modifier.background(Color(0xff8b8b8b),shape = RoundedCornerShape(4.dp)).padding(6.dp).clickable {
                                showConfigPopup = false
                                // 定义地图展示的数据变化
                                mainVm.mapConfMap.put("showDataBlock", showDataBlock)
                                mainVm.mapConfMap.put("showFlightLine",showFlightLine)
                                mainVm.mapConfMap.put("showHeatmap",showHeatMap)

                                // 大疆自己地图widget方法，设置航线不显示
                                if (!showFlightLine) {
                                    mapWidget.isFlightPathEnabled = false
                                } else {
                                    mapWidget.isFlightPathEnabled = true
                                }

                                MapUtils.mapConf = mainVm.mapConfMap.toMap()
                            }) {
                                Text(stringResource(id=R.string.commonCancel), fontSize = 14.sp, color = Color.White)
                            }

//                        Button(onClick = {
//                            showConfigPopup = false
//                        },
//                            modifier = Modifier.padding(0.dp).fillMaxWidth(1f),
//                            shape = RoundedCornerShape(4.dp),
//                            colors = ButtonDefaults.buttonColors(
//                                containerColor = Color(
//                                   0xff8b8b8b
//                                )
//                            ),) {
//                            Text(stringResource(id=R.string.commonCancel), fontSize = 14.sp)
//                        }
                        }

                    }
                }

            }
            SmallFloatingActionButton(
                onClick = {
                    showConfigPopup = true
                },
                modifier = Modifier
                    .width(40.dp)
                    .height(40.dp),
                containerColor = Color.White,
                shape = RoundedCornerShape(6.dp),
                contentColor = Color(android.graphics.Color.parseColor("#ff222222"))
            ) {
                Icon(
                    Icons.Default.Settings,
                    contentDescription = "地图配置",
                    tint = Color(0xff222222)
                )
            }
        }
    }


}

@Composable
fun mapRightOptions(mapWidget: MapWidget, cameraPosition:DJICameraPosition?) {
    // 图层popup show
    var layerPopupShow by remember { mutableStateOf(false) }
    // 定位popup show
    var locationPopupShow by remember { mutableStateOf(false) }

    // 是否锁定方向
    var lockDirectionState by remember { mutableStateOf(false) }

    // 方向旋转角度
    var directionAngle by remember { mutableStateOf(0f) }

    val mainVm = MainVmLocal.current;
    val mapCenterLockMode by mainVm.mapCenterLockModeState.collectAsState()
    /**
     * 组件初始化，逻辑
     */
    LaunchedEffect(Unit) {
        mainVm.mapCenterLock(mapWidget.mapCenterLock)
    }

    LaunchedEffect(cameraPosition) {
        // 定义旋转角度
        directionAngle = 360f - (cameraPosition?.bearing ?: 0f)
    }

    LaunchedEffect(lockDirectionState) {
        if (lockDirectionState) {
            //锁定正北
            directionAngle = 0f
            mapWidget.map?.setDirectionMode(true)
        } else {
            //
            mapWidget.map?.setDirectionMode(false)
        }
    }

    // 图层切换、定位
    Column() {
        // 方向显示
        SmallFloatingActionButton(
            onClick = {
               // 点击锁定/解锁方向锁定
                lockDirectionState = !lockDirectionState
            },
            modifier = Modifier
                .width(40.dp)
                .height(40.dp),
            containerColor = if (lockDirectionState) Color(0xff0077ff) else Color.White,
            shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp),
            contentColor = Color(android.graphics.Color.parseColor("#ff222222"))
        ) {
            Icon(painterResource(R.drawable.ic_direction_north), contentDescription = "direction",
                modifier = Modifier.size(28.dp).rotate(directionAngle),
                tint = if (lockDirectionState) Color.White else Color(0xff222222))
        }
        Spacer(
            modifier = Modifier
                .width(40.dp)
                .height(1.dp)
                .background(Color(android.graphics.Color.parseColor("#ffeeeeee")))
        )
        // 图层切换
        SmallFloatingActionButton(
            onClick = {
                layerPopupShow = true
            },
            modifier = Modifier
                .width(40.dp)
                .height(40.dp),
            containerColor = Color.White,
            shape = RoundedCornerShape(0.dp),
            contentColor = Color(android.graphics.Color.parseColor("#ff222222"))
        ) {
            Image(
                painter = painterResource(R.drawable.uav_ic_map_layer),
                contentDescription = "图层"
            )
        }
        Spacer(
            modifier = Modifier
                .width(40.dp)
                .height(1.dp)
                .background(Color(android.graphics.Color.parseColor("#ffeeeeee")))
        )
        SmallFloatingActionButton(
            onClick = { locationPopupShow = true },
            modifier = Modifier
                .width(40.dp)
                .height(40.dp),
            containerColor = Color.White,
            shape = RoundedCornerShape(bottomEnd = 6.dp, bottomStart = 6.dp),
            contentColor = Color(android.graphics.Color.parseColor("#ff222222"))
        ) {
            Icon(
                painter = painterResource(R.drawable.uav_ic_map_location),
                contentDescription = "定位",
                tint = if(mapCenterLockMode == MapCenterLock.NONE) Color(0xff333333) else Color(0xff0077ff)
            )
        }
    }
    AnimatedVisibility(visible = locationPopupShow) {
        Popup(
            offset = IntOffset(x = -110, y = 100),
            properties = PopupProperties(
                focusable = true
            ),
            onDismissRequest = {
                locationPopupShow = false
            }
        ) {
            Column(
                modifier = Modifier
                    .width(40.dp)
//                    .padding(8.dp)
                    .background(Color.White, shape = RoundedCornerShape(6.dp))
            ) {
                IconButton(onClick = {
                    mainVm.mapCenterLock(if(mapCenterLockMode == MapCenterLock.AIRCRAFT) MapCenterLock.NONE else MapCenterLock.AIRCRAFT)
                    // 定位到飞机
                    mapWidget.setMapCenterLock(if(mapCenterLockMode == MapCenterLock.AIRCRAFT) MapCenterLock.NONE else MapCenterLock.AIRCRAFT)
                }) {
                    Icon(
                        painter = painterResource(id = R.drawable.uav_ic_map_uav),
                        contentDescription = "无人机",
                        tint = if(mapCenterLockMode == MapCenterLock.AIRCRAFT) Color(0xff0077ff) else Color(0xff333333)
                    )
                }
                IconButton(onClick = {
                    // 定位到遥控器
                    mainVm.mapCenterLock(if(mapCenterLockMode == MapCenterLock.RC) MapCenterLock.NONE else MapCenterLock.RC)

                    mapWidget.setMapCenterLock(if(mapCenterLockMode == MapCenterLock.RC) MapCenterLock.NONE else MapCenterLock.RC)
                }) {
                    Icon(
                        painter = painterResource(id = dji.v5.ux.R.drawable.uxsdk_ic_setting_rc_active),
                        contentDescription = "遥控器",
                        tint = if(mapCenterLockMode == MapCenterLock.RC) Color(0xff0077ff) else Color(0xff333333)
                    )
                }
            }
        }
    }


    AnimatedVisibility(visible = layerPopupShow) {
        Popup(
            offset = IntOffset(x = -150, y = 0),
            properties = PopupProperties(
                focusable = true
            ),
            onDismissRequest = {
                layerPopupShow = false
            }
        ) {
            Column(
                modifier = Modifier
                    .width(60.dp)
                    .padding(4.dp)
                    .background(Color.White, shape = RoundedCornerShape(6.dp))
            ) {
                Spacer(modifier = Modifier.height(10.dp))
                Box(modifier = Modifier
                    .width(46.dp)
                    .align(Alignment.CenterHorizontally)
                    .clickable {
                        mapWidget.setMapType(DJIMap.MapType.NORMAL)
                        layerPopupShow = false
                    }
                ) {
                    Column() {
                        Image(
                            modifier = Modifier.border(0.2.dp, Color.Black.copy(alpha = 0.6f)),
                            painter = painterResource(id = R.drawable.uav_map_stand_layer),
                            contentDescription = "标准"
                        )
                        Text(
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                            text = stringResource(R.string.mapSetTypeVector),
                            color = Color(android.graphics.Color.parseColor("#ffaaaaaa")),
                            style = TextStyle(
                                fontSize = 10.sp
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Box(modifier = Modifier
                    .width(46.dp)
                    .align(Alignment.CenterHorizontally)
                    .clickable {
                        mapWidget.setMapType(DJIMap.MapType.SATELLITE)
                        layerPopupShow = false

                    }) {
                    Column() {
                        Image(
                            modifier = Modifier.border(0.2.dp, Color.Black.copy(alpha = 0.6f)),
                            painter = painterResource(id = R.drawable.uav_map_star_layer),
                            contentDescription = "卫星"
                        )
                        Text(
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                            text =  stringResource(R.string.mapSetTypeSatellite),
                            color = Color(android.graphics.Color.parseColor("#ffaaaaaa")),
                            style = TextStyle(
                                fontSize = 10.sp
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }

}

//
@SuppressLint("CheckResult")
@Composable
internal fun otherWidget(
    preflight: PilotPreflightStatus,
    waypointMissionVm: WaypointMissionVm = WaypointMissionVmLocal.current
) {
    val flyVm = FlyVmLocal.current

    val showStatusPanel by flyVm.showStatusPanel.observeAsState(false)
    // 航线对象
    val waypointObj by waypointMissionVm.waypointObj.collectAsState()
    // 航线执行状态
    val waypointExecStatus by waypointMissionVm.waypointExecStatus.observeAsState()
    if (showStatusPanel) {
        // 显示飞前检查数据等
        if (waypointExecStatus == 3 && waypointObj != null) {
            WaypointCheckPage(preflight)
        } else {
            FlightCheckPage(preflight)
        }
    }
//    val context = LocalContext.current
//    var systemStatusListPanelWidget by remember { mutableStateOf<SystemStatusListPanelWidget?>(null) }
//    val mainScope = MainScope()
//
//    LaunchedEffect(Unit) {
//        mainScope.launch {
//            systemStatusListPanelWidget = SystemStatusListPanelWidget(context).apply {
//                background = ColorDrawable(android.graphics.Color.parseColor("#dd000000"))
//                z = 1f
//                visibility = View.INVISIBLE
//            }
//            systemStatusListPanelWidget!!.closeButtonPressed().subscribe {
//                if (it) {
//                    flyVm.setShowStatusPanel(false)
//                    systemStatusListPanelWidget!!.visibility = View.INVISIBLE
//                }
//            }
//        }
//    }
//
//    if (systemStatusListPanelWidget != null) {
//        AndroidView(
//            modifier = Modifier
//                .fillMaxHeight()
//                .fillMaxWidth()
//                .zIndex(11f),
//            factory = {
//                systemStatusListPanelWidget!!
//            }
//        )
//        LaunchedEffect(showStatusPanel) {
//            if (showStatusPanel == true) {
//                systemStatusListPanelWidget!!.visibility = View.VISIBLE
//            } else {
//                systemStatusListPanelWidget!!.visibility = View.INVISIBLE
//            }
//        }
//    }


}

//
@Composable
internal fun panelTopBar(preflight: PilotPreflightStatus) {
    val flyVm = FlyVmLocal.current

    val navController = NavControllerAmbient.current;
    val context = LocalContext.current
    val mainScope = MainScope()
    var deviceHealthAndStatusWidget by remember { mutableStateOf<DeviceHealthAndStatusWidget?>(null) }
    var gpsSignalWidget by remember { mutableStateOf<GpsSignalWidget?>(null) }
    var flightModeWidget by remember { mutableStateOf<FlightModeWidget?>(null) }
    var airSenseWidget by remember { mutableStateOf<AirSenseWidget?>(null) }

    var perceptionStateWidget by remember { mutableStateOf<PerceptionStateWidget?>(null) }
    var remoteControllerSignalWidget by remember {
        mutableStateOf<RemoteControllerSignalWidget?>(
            null
        )
    }
    var videoSignalWidget by remember { mutableStateOf<VideoSignalWidget?>(null) }
    var batteryWidget by remember { mutableStateOf<BatteryWidget?>(null) }
    var remainingFlightTimeWidget by remember { mutableStateOf<RemainingFlightTimeWidget?>(null) }

    LaunchedEffect(Unit) {
        mainScope.launch {
            deviceHealthAndStatusWidget = DeviceHealthAndStatusWidget(context)

            gpsSignalWidget = GpsSignalWidget(context)

            flightModeWidget = FlightModeWidget(context)
//            airSenseWidget = AirSenseWidget(context)
            perceptionStateWidget = PerceptionStateWidget(context)
            remoteControllerSignalWidget = RemoteControllerSignalWidget(context)
//            videoSignalWidget = VideoSignalWidget(context)
            batteryWidget = BatteryWidget(context)
            remainingFlightTimeWidget = RemainingFlightTimeWidget(context)


        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(FlightPanelColor)
            .zIndex(2f)
    ) {


        Row(
            modifier = Modifier
                .background(FlightPanelColor)
                .fillMaxWidth()
                .padding(6.dp, 0.dp)
                .height(44.dp)
                .zIndex(2f)
        ) {
            IconButton(modifier = Modifier
                .size(30.dp, 44.dp)
                .align(Alignment.CenterVertically),
                onClick = { navController.navigate("mainPage") }) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "返回",
                    tint = Color.White
                )
            }

            Text(stringResource(R.string.flight_inspection), color = Color.White, fontSize = 13.sp,
                modifier = Modifier.align(Alignment.CenterVertically))
            Spacer(modifier = Modifier.width(6.dp))

            if (deviceHealthAndStatusWidget != null) {
                AndroidView(
                    modifier = Modifier.align(Alignment.CenterVertically),
                    factory = {
                        deviceHealthAndStatusWidget!!
                    }
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.CenterVertically)
                    .widthIn(max = 130.dp)
                    .fillMaxHeight()
                    .clickable(enabled = preflight.connected, role = Role.Button) {
                        flyVm.setShowStatusPanel(flyVm.showStatusPanel.value != true)
                    }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(preflight.label(), color = preflight.labelColor(), fontSize = 14.sp, maxLines = 2)
            }


            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(24.dp)
                    .align(Alignment.CenterVertically),
                horizontalArrangement = Arrangement.End

            ) {

                if (gpsSignalWidget != null) {
                    AndroidView(
                        modifier = Modifier.width(20.dp),
                        factory = {
                            gpsSignalWidget!!
                        })
                }

                Spacer(modifier = Modifier.width(6.dp))
                if (flightModeWidget != null) {
                    AndroidView(
                        modifier = Modifier
                            .height(18.dp).align(Alignment.CenterVertically),
                        factory = {
                            flightModeWidget!!
                        })
                }

//                Spacer(modifier = Modifier.width(6.dp))
//                if (airSenseWidget != null) {
//                    AndroidView(
//                        modifier = Modifier
//                            .width(18.dp)
//                            .height(18.dp),
//                        factory = {
//                            airSenseWidget!!
//                        })
//                }
                Spacer(modifier = Modifier.width(6.dp))
                if (perceptionStateWidget != null) {
                    AndroidView(
                        modifier = Modifier
                            .width(18.dp)
                            .height(18.dp).align(Alignment.Bottom),
                        factory = {
                            perceptionStateWidget!!

                        }
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))
                if (remoteControllerSignalWidget != null) {
                    AndroidView(
                        modifier = Modifier
                            .height(24.dp)
                            .width(20.dp),
                        factory = {
                            remoteControllerSignalWidget!!
                        }
                    )
                }
//                Spacer(modifier = Modifier.width(6.dp))
//                if (videoSignalWidget != null) {
//                    AndroidView(
//                        modifier = Modifier
//                            .height(24.dp)
//                            .width(20.dp),
//                        factory = {
//                            videoSignalWidget!!
//                        }
//                    )
//                }
                Spacer(modifier = Modifier.width(6.dp))
                if (batteryWidget != null) {
                    AndroidView(
                        modifier = Modifier,
                        factory = {
                            batteryWidget!!
                        })
                }
                Spacer(modifier = Modifier.width(6.dp))

                IconButton(modifier = Modifier
                    .size(30.dp, 44.dp)
                    .align(Alignment.CenterVertically),
                    onClick = {
                        flyVm.showRightSidebar.value = true
                    }) {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = "设置",
                        tint = Color.White,
                        modifier = Modifier.rotate(90f)
                    )
                }
            }
        }
        if (remainingFlightTimeWidget != null) {
            AndroidView(
                modifier = Modifier
                    .height(16.dp)
                    .offset(y = 40.dp)
                    .fillMaxWidth()
                    .zIndex(3f),
                factory = {
                    remainingFlightTimeWidget!!
                })
        }
    }
}


//private fun changeCamera(
//    flyVm: FlyVm, primaryView: TextureView?, primarySurface: Surface, secondView: TextureView?,
//    secondSurface: Surface,
//    liveStreamVM: LiveStreamVM
//) {
//    val primaryIndex = flyVm.primaryComponentIndexType.value;
//    val secondIndex = flyVm.secondComponentIndexType.value;
//
////    AppLog.i("test111", "primary$primaryIndex second$secondIndex")
//    // 执行切换
//    if (secondIndex != null) {
//        flyVm.setPrimaryComponentIndexType(secondIndex, liveStreamVM)
//    }
//    if (primaryIndex != null) {
//        flyVm.setSecondComponentIndexType(primaryIndex)
//    }
////    AppLog.i(
////        "test111",
////        "primary${flyVm.primaryComponentIndexType.value} second${flyVm.secondComponentIndexType.value}"
////    )
//    if (flyVm.primaryComponentIndexType.value != null) {
//        if (secondIndex != null) {
//            if (primaryView != null) {
////                AppLog.i(
////                    "test111",
////                    "primaryComponentIndexType${flyVm.primaryComponentIndexType.value} second${secondIndex} primaryview${primaryView}"
////                )
//
//                MediaDataCenter.getInstance().cameraStreamManager.putCameraStreamSurface(
//                    secondIndex,
//                    primarySurface,
////                    primaryView.holder.surface,
//                    primaryView.width,
//                    primaryView.height,
//                    ICameraStreamManager.ScaleType.CENTER_CROP
//                )
//            }
//        }
//    }
//
//    if (flyVm.secondComponentIndexType.value != null) {
//        if (primaryIndex != null) {
//            if (secondView != null) {
////                AppLog.i(
////                    "test111",
////                    "secondComponentIndexType${flyVm.secondComponentIndexType.value} primary${primaryIndex} secondview${secondView}"
////                )
//
//                MediaDataCenter.getInstance().cameraStreamManager.putCameraStreamSurface(
//                    primaryIndex,
//                    secondSurface,
//                    secondView.width,
//                    secondView.height,
//                    ICameraStreamManager.ScaleType.CENTER_CROP
//                )
//            }
//        }
//    }
//}

/**
 * 相机聚焦调控组件
 */
@Composable
fun CameraFocusControlComponent(adjustX:(x:Double) -> Unit, adjustY:(y:Double) -> Unit) {

    var gimbalControlType by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(gimbalControlType) {
        if (gimbalControlType != null) {
            var xAdjustV = if (gimbalControlType == "left") -0.2 else 0.2
            var yAdjustV = if (gimbalControlType == "up") -0.2 else 0.2
            while (gimbalControlType != null) {
                when(gimbalControlType) {
                    "up" -> {
                        yAdjustV += -0.2
                        adjustY(yAdjustV)
                    }
                    "down" -> {
                        yAdjustV += 0.2
                        adjustY(yAdjustV)
                    }
                    "left" -> {
                        xAdjustV += -0.2
                        adjustX(xAdjustV)
                    }
                    "right" -> {
                        xAdjustV += 0.2
                        adjustX(xAdjustV)
                    }
                    else -> {}
                }
                delay(200)
            }
        }
    }
    Box(modifier = Modifier
        .fillMaxSize()
        .clickable {

        }
    ) {
        Image(painter = painterResource(id = R.drawable.psdk_yuntai_control_panel_bg),
            contentDescription = null,modifier = Modifier
                .fillMaxSize()
                .align(Alignment.Center))

        Image(painter = painterResource(id = if(gimbalControlType == "up") R.drawable.psdk_yuntai_control_up_active else R.drawable.psdk_yuntai_control_up),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onLongPress = {
                            gimbalControlType = "up"
                            AppLog.i("onLongPress up", "onLongPress")

                            // 按下事件
                        },
                        onPress = {
                            gimbalControlType = "up"
                            AppLog.i("onPress up", "onPress")
                            if (this.tryAwaitRelease()) {
                                gimbalControlType = null
                                AppLog.i("tryAwaitRelease", "tryAwaitRelease")
                            }
                        }
                    )
                })

        Image(painter = painterResource(id = if(gimbalControlType == "down") R.drawable.psdk_yuntai_control_down_active else R.drawable.psdk_yuntai_control_down),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onLongPress = {
                            gimbalControlType = "down"
                            AppLog.i("onLongPress down", "onLongPress")

                            // 按下事件
                        },
                        onPress = {
                            gimbalControlType = "down"
                            AppLog.i("onPress down", "onPress")
                            if (this.tryAwaitRelease()) {
                                gimbalControlType = null
                                AppLog.i("tryAwaitRelease", "tryAwaitRelease")
                            }
                        }
                    )
                })

        Image(painter = painterResource(id = if(gimbalControlType == "left") R.drawable.psdk_yuntai_control_left_active else R.drawable.psdk_yuntai_control_left),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onLongPress = {
                            gimbalControlType = "left"
                            AppLog.i("onLongPress left", "onLongPress")

                            // 按下事件
                        },
                        onPress = {
                            gimbalControlType = "left"
                            AppLog.i("onPress left", "onPress")
                            if (this.tryAwaitRelease()) {
                                gimbalControlType = null
                                AppLog.i("tryAwaitRelease", "tryAwaitRelease")
                            }
                        }
                    )
                })

        Image(painter = painterResource(id = if(gimbalControlType == "right") R.drawable.psdk_yuntai_control_right_active else R.drawable.psdk_yuntai_control_right),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onLongPress = {
                            gimbalControlType = "right"
                            AppLog.i("onLongPress right", "onLongPress")

                            // 按下事件
                        },
                        onPress = {
                            gimbalControlType = "right"
                            AppLog.i("onPress right", "onPress")
                            if (this.tryAwaitRelease()) {
                                gimbalControlType = null
                                AppLog.i("tryAwaitRelease", "tryAwaitRelease")
                            }
                        }
                    )
                })
    }


}

/**
 * 提醒版本号完成
 */
@Composable
fun RemindTaskVersionWidget(remindTaskVersion:String) {
    val payloadInfoVm = PayloadInfoVmLocal.current
    AlertDialog(
        containerColor = Color(android.graphics.Color.parseColor("#ff1b1c20")),
        onDismissRequest = {  },
        shape = RoundedCornerShape(6.dp),
        title = { Text(stringResource(id = R.string.RemindTaskFinish),color = Color.White) },
        text = { Text(stringResource(id = R.string.RemindTaskFinishDesc),color = Color.White) },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = Color(android.graphics.Color.parseColor("#ff1e79fe"))),
                shape = RoundedCornerShape(4.dp),

                onClick = {
                    payloadInfoVm.setShowCh4History(true)
                }
            ) {
                Text(stringResource(id = R.string.RemindToView),color = Color.White)
            }
        },
        dismissButton = {
            OutlinedButton(
                shape = RoundedCornerShape(4.dp),
                onClick = {
                    payloadInfoVm.setRemindTaskVersion(null)
                }
            ) {
                Text(stringResource(id = R.string.RemindToClose),color = Color.White)
            }
        }
    )
}


