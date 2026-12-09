//package com.kingfisheruav.uavbase.page
//
//import android.annotation.SuppressLint
//import android.content.Context
//import android.graphics.Canvas
//import android.graphics.Matrix
//import android.graphics.drawable.ColorDrawable
//import android.os.Build
//import android.os.Bundle
//import android.util.Log
//import android.view.Surface
//import android.view.SurfaceHolder
//import android.view.SurfaceHolder.Callback
//import android.view.SurfaceView
//import android.view.TextureView
//import android.view.View
//import android.widget.FrameLayout
//import android.widget.Toast
//import androidx.annotation.RequiresApi
//import androidx.compose.animation.AnimatedVisibility
//import androidx.compose.animation.fadeIn
//import androidx.compose.animation.fadeOut
//import androidx.compose.animation.slideInHorizontally
//import androidx.compose.animation.slideOutHorizontally
//import androidx.compose.foundation.Image
//import androidx.compose.foundation.background
//import androidx.compose.foundation.border
//import androidx.compose.foundation.clickable
//import androidx.compose.foundation.layout.Arrangement
//import androidx.compose.foundation.layout.Box
//import androidx.compose.foundation.layout.BoxWithConstraints
//import androidx.compose.foundation.layout.Column
//import androidx.compose.foundation.layout.Row
//import androidx.compose.foundation.layout.Spacer
//import androidx.compose.foundation.layout.fillMaxHeight
//import androidx.compose.foundation.layout.fillMaxSize
//import androidx.compose.foundation.layout.fillMaxWidth
//import androidx.compose.foundation.layout.height
//import androidx.compose.foundation.layout.offset
//import androidx.compose.foundation.layout.padding
//import androidx.compose.foundation.layout.size
//import androidx.compose.foundation.layout.width
//import androidx.compose.foundation.layout.wrapContentSize
//import androidx.compose.foundation.shape.CornerSize
//import androidx.compose.foundation.shape.RoundedCornerShape
//import androidx.compose.material.icons.Icons
//import androidx.compose.material.icons.filled.AccountCircle
//import androidx.compose.material.icons.filled.Add
//import androidx.compose.material.icons.filled.KeyboardArrowLeft
//import androidx.compose.material.icons.filled.MoreVert
//import androidx.compose.material3.FilledIconButton
//import androidx.compose.material3.Icon
//import androidx.compose.material3.IconButton
//import androidx.compose.material3.OutlinedIconButton
//import androidx.compose.material3.SmallFloatingActionButton
//import androidx.compose.material3.Text
//import androidx.compose.material3.TextButton
//import androidx.compose.runtime.Composable
//import androidx.compose.runtime.DisposableEffect
//import androidx.compose.runtime.LaunchedEffect
//import androidx.compose.runtime.getValue
//import androidx.compose.runtime.livedata.observeAsState
//import androidx.compose.runtime.mutableStateOf
//import androidx.compose.runtime.remember
//import androidx.compose.runtime.setValue
//import androidx.compose.ui.Alignment
//import androidx.compose.ui.Modifier
//import androidx.compose.ui.draw.clipToBounds
//import androidx.compose.ui.draw.rotate
//import androidx.compose.ui.graphics.Color
//import androidx.compose.ui.graphics.graphicsLayer
//import androidx.compose.ui.platform.LocalContext
//import androidx.compose.ui.platform.LocalDensity
//import androidx.compose.ui.res.painterResource
//import androidx.compose.ui.text.TextStyle
//import androidx.compose.ui.text.font.FontWeight
//import androidx.compose.ui.unit.IntOffset
//import androidx.compose.ui.unit.dp
//import androidx.compose.ui.unit.sp
//import androidx.compose.ui.viewinterop.AndroidView
//import androidx.compose.ui.window.Popup
//import androidx.compose.ui.window.PopupProperties
//import androidx.compose.ui.zIndex
//import androidx.constraintlayout.widget.ConstraintLayout
//import androidx.hilt.navigation.compose.hiltViewModel
//import com.amap.api.location.AMapLocationClient
//import com.amap.api.location.AMapLocationClientOption
//import com.amap.api.maps.model.LatLng
//import com.kingfisheruav.uavbase.LiveStreamVmLocal
//import com.kingfisheruav.uavbase.LocationVmLocal
//import com.kingfisheruav.uavbase.MainVmLocal
//import com.kingfisheruav.uavbase.MsdkInfoVmLocal
//import com.kingfisheruav.uavbase.PayloadInfoVmLocal
//import com.kingfisheruav.uavbase.R
//import com.kingfisheruav.uavbase.WaypointMissionVmLocal
//import com.kingfisheruav.uavbase.components.clearWaylineMap
//import com.kingfisheruav.uavbase.components.drawWaylineToMap
//import com.kingfisheruav.uavbase.models.FlyVm
//import com.kingfisheruav.uavbase.models.WaypointMissionVm
//import com.kingfisheruav.uavbase.models.dto.PayloadDTO
//import com.kingfisheruav.uavbase.navigations.NavControllerAmbient
//import com.kingfisheruav.uavbase.utils.AMapUtils
//import dji.sampleV5.modulecommon.models.LiveStreamVM
//import dji.sdk.keyvalue.key.CameraKey
//import dji.sdk.keyvalue.key.KeyTools
//import dji.sdk.keyvalue.value.camera.CameraVideoStreamSourceType
//import dji.sdk.keyvalue.value.camera.LaserMeasureInformation
//import dji.sdk.keyvalue.value.camera.LaserMeasureState
//import dji.sdk.keyvalue.value.common.CameraLensType
//import dji.sdk.keyvalue.value.common.ComponentIndexType
//import dji.sdk.keyvalue.value.common.EmptyMsg
//import dji.sdk.keyvalue.value.gimbal.GimbalMode
//import dji.sdk.keyvalue.value.gimbal.GimbalResetType
//import dji.sdk.keyvalue.value.product.ProductType
//import dji.v5.common.callback.CommonCallbacks
//import dji.v5.common.callback.CommonCallbacks.CompletionCallback
//import dji.v5.common.callback.CommonCallbacks.CompletionCallbackWithParam
//import dji.v5.common.callback.CommonCallbacks.KeyListener
//import dji.v5.common.error.IDJIError
//import dji.v5.et.create
//import dji.v5.et.listen
//import dji.v5.manager.KeyManager
//import dji.v5.manager.aircraft.payload.PayloadIndexType
//import dji.v5.manager.datacenter.MediaDataCenter
//import dji.v5.manager.datacenter.livestream.LiveStreamManager
//import dji.v5.manager.datacenter.livestream.StreamQuality
//import dji.v5.manager.interfaces.ICameraStreamManager
//import dji.v5.manager.interfaces.ICameraStreamManager.AvailableCameraUpdatedListener
//import dji.v5.ux.cameracore.widget.autoexposurelock.AutoExposureLockWidget
//import dji.v5.ux.cameracore.widget.cameracontrols.CameraControlsWidget
//import dji.v5.ux.cameracore.widget.cameracontrols.exposuresettings.ExposureSettingsPanel
//import dji.v5.ux.cameracore.widget.cameracontrols.lenscontrol.LensControlWidget
//import dji.v5.ux.cameracore.widget.fpvinteraction.FPVInteractionWidget
//import dji.v5.ux.core.panel.systemstatus.SystemStatusListPanelWidget
//import dji.v5.ux.core.util.ViewUtil
//import dji.v5.ux.core.widget.airsense.AirSenseWidget
//import dji.v5.ux.core.widget.battery.BatteryWidget
//import dji.v5.ux.core.widget.flightmode.FlightModeWidget
//import dji.v5.ux.core.widget.gpssignal.GpsSignalWidget
//import dji.v5.ux.core.widget.hsi.HorizontalSituationIndicatorWidget
//import dji.v5.ux.core.widget.hsi.PrimaryFlightDisplayWidget
//import dji.v5.ux.core.widget.perception.PerceptionStateWidget
//import dji.v5.ux.core.widget.remainingflighttime.RemainingFlightTimeWidget
//import dji.v5.ux.core.widget.remotecontrollersignal.RemoteControllerSignalWidget
//import dji.v5.ux.core.widget.systemstatus.CustomSystemStatusWidget
//import dji.v5.ux.core.widget.videosignal.VideoSignalWidget
//import dji.v5.ux.map.MapWidget
//import dji.v5.ux.mapkit.core.camera.DJICameraUpdateFactory
//import dji.v5.ux.mapkit.core.maps.DJIMap
//import dji.v5.ux.mapkit.core.models.DJICameraPosition
//import dji.v5.ux.util.SharedPreferencesManager
//import dji.v5.ux.visualcamera.CameraNDVIPanelWidget
//import dji.v5.ux.visualcamera.CameraVisiblePanelWidget
//import dji.v5.ux.visualcamera.zoom.FocalZoomWidget
//import dji.v5.ux.warning.DeviceHealthAndStatusWidget
//import kotlinx.coroutines.MainScope
//import kotlinx.coroutines.delay
//import kotlinx.coroutines.flow.flow
//import kotlinx.coroutines.launch
//import javax.xml.transform.Result
//import kotlin.random.Random
//
//
//@RequiresApi(Build.VERSION_CODES.O)
//@Composable
//fun flyPage(flyVm: FlyVm = hiltViewModel()) {
//    val mainVm = MainVmLocal.current;
//    val liveStreamVM = LiveStreamVmLocal.current
//
//
//    if (mainVm.userInfo.value != null) {
//        liveStreamVM.dataId.value = mainVm.userInfo.value!!.dataId;
//    }
//
//    val showFPV by mainVm.showFPV.observeAsState(initial = false)
//
//    val secondFpvVisible by flyVm.secondFpvVisible.observeAsState(initial = true)
//
//    val fullScreenType by flyVm.fullScreenType.observeAsState(initial = 1);
//
//    val context = LocalContext.current;
//    val payloadInfoVm = PayloadInfoVmLocal.current
//    val showCh4History by payloadInfoVm.showCh4History.observeAsState(initial = false);
//
//    val viewZoom by flyVm.viewZoom.observeAsState(null);
//
//    // 是否开启媒体库
//    val openMediaLib by mainVm.openMediaLib.observeAsState(initial = false);
//
//    // 是否显示飞行控制
//    val showFlightControll by flyVm.showFlightControll.observeAsState(false)
////
//    var primarySurfaceView by remember {
//        mutableStateOf<SurfaceView?>(SurfaceView(context).apply {
//            setZOrderMediaOverlay(false)
//        })
//    }
//    var secondSurfaceView by remember {
//        mutableStateOf<SurfaceView?>(
//            SurfaceView(context).apply {
//            setZOrderMediaOverlay(true)
//        })
//    }
////    var primaryVideoView by remember {
////        mutableStateOf<TextureView?>(SurfaceView(context).apply {
////            setZOrderMediaOverlay(false)
////        })
////    }
////    var secondVideoView by remember {
////        mutableStateOf<TextureView?>(
////            SurfaceView(context).apply {
////                setZOrderMediaOverlay(true)
////            })
////    }
//
//    val mainScope = MainScope()
//
//
//    var initCameraListenerState by remember { mutableStateOf(true) }
//
//    var updateListener: AvailableCameraUpdatedListener? = null;
//
//
//    var primaryCallBack by remember { mutableStateOf<Callback?>(null) }
//    var secondCallBack by remember { mutableStateOf<Callback?>(null) }
//
//
//
//    // 是否模拟数据
//    val simulateMethaneData by payloadInfoVm.simulateMethaneData.observeAsState(false)
//
//    //button触发生成异常数据
//    val simulateAlarmData by payloadInfoVm.simulateAlarmData.observeAsState(false)
//
//    LaunchedEffect(viewZoom) {
//        if (viewZoom == null) {
//            return@LaunchedEffect
//        }
//
////        primarySurfaceView?.holder?.surface?.let {
////            MediaDataCenter.getInstance().cameraStreamManager.putCameraStreamSurface(
////                ComponentIndexType.FPV,
////                it, primarySurfaceView!!.width*viewZoom!!,
////                primarySurfaceView!!.height*viewZoom!!, ICameraStreamManager.ScaleType.CENTER_INSIDE
////            )
////        }
//
//    }
//
//     //判断是否生成模拟甲烷数据
//    LaunchedEffect(simulateMethaneData) {
//        if (simulateMethaneData) {
//            // 定义甲烷设备
//            mainVm.setPayloadWithCh4(PayloadDTO(payloadIndexType = PayloadIndexType.RIGHT,
//                payloadIndexName = "负载Ⅱ",
//                isConnected = true,
//                isCamera = false,
//                ))
//            val versionId = Random.Default.nextInt(10000, 99999)
//            var startLng = 123.204876
//            var startLat = 41.268321
//            flow {
//                var currentTime = 1
//                while (true) {
//                    emit(currentTime)
//                    delay(1000L)
//
//                    val ch4List = mutableListOf<Int>()
//                    val cdList = mutableListOf<Int>()
//                    if (simulateAlarmData) {
//                        for (i in 0..49) {
//                            ch4List.add(Random.Default.nextInt(6000, 20000))
//                            cdList.add(Random.Default.nextInt(100, 15000))
//                        }
//                        payloadInfoVm.setSimulateAlarmData(false)
//                    } else {
//                        for (i in 0..Random.Default.nextInt(1,50)) {
//                            ch4List.add(0)
//                            cdList.add(10000)
//                        }
//                    }
//
//                    startLat += 0.000002
//
//
//                    // 生成模拟数据
//                    payloadInfoVm.setPayloadRecord("{\n" +
//                    "  \"base\": \"${versionId},${currentTime},${startLng},${startLat},90,0,0,90,30,12,30\",\n" +
//                    "  \"ch4\":[${ch4List.joinToString(",")}],\n" +
//                    "  \"cd\":[${cdList.joinToString(",")}]}")
//                    currentTime++
//                }
//            }.collect {}
//        }
//    }
//
//    Box(
//        modifier = Modifier
//            .fillMaxSize()
//            .background(Color(android.graphics.Color.parseColor("#ff0f0f0f")))
//
//    ) {
//        Column(
//            modifier = Modifier
//                .fillMaxSize()
//                .background(Color(android.graphics.Color.parseColor("#ff0f0f0f")))
//                .zIndex(1f)
//
//        ) {
//            panelTopBar()
//
//            Box(
//                modifier = Modifier
//                    .fillMaxSize()
//                    .zIndex(1f)
//            ) {
//
//                floatButton()
//
//
//                var modifier = Modifier
//                    .fillMaxHeight()
//                    .fillMaxWidth()
//                    .zIndex(1f);
//                if (fullScreenType == 2) {
//                    modifier = Modifier
//                        .size(154.dp, 92.dp)
//                        .align(Alignment.BottomStart)
//                        .offset(x = 20.dp, y = (-6).dp)
//                        .zIndex(3f)
//                        .graphicsLayer {
//                            clip = true // 开启裁剪
//                            shape = RoundedCornerShape(6.dp) // 设置圆角形状
//                        }
//                        .background(
//                            color = Color(android.graphics.Color.parseColor("#ff0f0f0f")),
//                            shape = RoundedCornerShape(6.dp)
//                        )
//                }
//                val density = LocalDensity.current
//                if (showFPV) {
//                    Box(
//                        modifier = modifier
//                    ) {
//                        BoxWithConstraints(modifier = Modifier.fillMaxSize().wrapContentSize() ) {
//                            val maxheight = maxHeight
//                            val maxwidth = maxWidth
//                            Box(modifier = Modifier.height(maxheight*4).width(maxwidth*4).wrapContentSize().border(2.dp, Color.Red)) {
//                                if (primarySurfaceView != null) {
//                                    AndroidView(
//                                        modifier = Modifier.height(maxheight/2*(viewZoom?:1)).width(maxwidth/2*(viewZoom?:1)),
//                                        factory = {
//                                            FrameLayout(it).apply{
//                                                addView(primarySurfaceView!!)}
//                                        },
//                                        update = {view ->
//                                            val viewZoomV = (viewZoom?:1)
//                                            val widthInPx = with(density) { (maxwidth/2*viewZoomV).toPx().toInt() }
//                                            val heightInPx = with(density) { (maxheight/2*viewZoomV).toPx().toInt() }
//                                            view.layoutParams = view.layoutParams.apply {
//                                                width = widthInPx
//                                                height = heightInPx
//                                            }
//                                        }
//                                    )
//                                }
//                            }
//
//                            if (fullScreenType == 2) {
//                                Box(modifier = Modifier
//                                    .fillMaxSize()
//                                    .background(Color.White.copy(alpha = 0.1f))
//                                    .clickable {
//                                        flyVm.setFullScreenType(1);
//                                    }) {
//                                }
//                            }
//                        }
//
//                    }
//                }
//
//                if (secondFpvVisible) {
//                    var modifierSecond = Modifier
//                        .size(154.dp, 92.dp)
//                        .align(Alignment.BottomEnd)
//                        .offset(x = (-20).dp, y = (-6).dp)
//                        .zIndex(3f)
//                        .graphicsLayer {
//                            clip = true // 开启裁剪
//                            shape = RoundedCornerShape(6.dp) // 设置圆角形状
//                        }
//
//
//                    Box(
//                        modifier = modifierSecond,
//                    ) {
//                        if (secondSurfaceView != null) {
//                            AndroidView(
//                                modifier = Modifier
//                                    .fillMaxSize()
//                                    .graphicsLayer {
//                                        clip = true // 开启裁剪
//                                        shape = RoundedCornerShape(6.dp) // 设置圆角形状
//                                    },
//                                factory = {
//                                    secondSurfaceView!!
//                                })
//                        }
//
//                        if (primarySurfaceView != null && secondSurfaceView != null) {
//                            Box(modifier = Modifier
//                                .fillMaxSize()
////                                .background(Color.White.copy(alpha = 0.1f))
//                                .clickable {
//                                    if (fullScreenType != 1) {
//                                        flyVm.setFullScreenType(1);
//                                    }
//                                    changeCamera(
//                                        flyVm,
//                                        primarySurfaceView,
//                                        secondSurfaceView,
//                                        liveStreamVM
//                                    )
//                                }
//                            )
//                        }
//                    }
//                }
//                mapBox();
//                flyComponent()
//                ch4ComponentBox()
//            }
//
//        }
//        otherWidget()
//        sidebarView()
//        // 航线库
//        Box(
//            modifier = Modifier
//                .align(Alignment.TopEnd)
//                .zIndex(11f)
//        ) {
//            waypointLibView()
//        }
//        // 历史记录
//        if (showCh4History) {
//            Box(
//                modifier = Modifier
//                    .align(Alignment.TopEnd)
//                    .zIndex(11f)
//            ) {
//                ch4HistoryBox()
//            }
//        }
//        // 媒体库内容
//        if (openMediaLib) {
//            mediaLibView(flyVm)
//        }
//
//        // psdk内容
//        psdkWidget()
//
//        if (showFlightControll) {
//            FlighControlWidget()
//        }
//
//    }
//
//    DisposableEffect(Unit) {
//        AppLog.i("flyPage", "initPageEffect")
//
//        if (initCameraListenerState) {
////            // 测试代码 todo delete
////            payloadInfoVm.setPayloadRecord("{\n" +
////                    "  \"base\": \"1,7,123.283058,41.267193,90,0,0,90,30,12,30\",\n" +
////                    "  \"ch4\":[6001,99998,6001],\n" +
////                    "  \"cd\":[2,2,2]}")
////            // todo delete end
//            // 设置直播参数（查询数据库，如果有则设置）
//            mainScope.launch {
//                liveStreamVM.getAndSetConfig()
//            }
//
//            updateListener = AvailableCameraUpdatedListener {
//                cameraUpdatedListenter(it, flyVm, primarySurfaceView, secondSurfaceView, context, liveStreamVM)
//            }
//            MediaDataCenter.getInstance().cameraStreamManager.addAvailableCameraUpdatedListener(
//                updateListener!!
//            )
//
//            primaryCallBack = object : SurfaceHolder.Callback {
//                override fun surfaceCreated(holder: SurfaceHolder) {
//                    AppLog.i("primarySurface", "primarySurface created")
//
//                    flyVm.primaryComponentIndexType.value?.let {
//                        if (primarySurfaceView != null) {
//                            startCamera(
//                                it,
//                                primarySurfaceView!!
//                            )
//                        }
//                    }
//                }
//
//                override fun surfaceChanged(
//                    holder: SurfaceHolder,
//                    format: Int,
//                    width: Int,
//                    height: Int
//                ) {
//
//
//                    flyVm.primaryComponentIndexType.value?.let {
//                        if (primarySurfaceView != null) {
//                            startCamera(
//                                it,
//                                primarySurfaceView!!
//                            )
//                        }
//                    }
//                }
//
//                override fun surfaceDestroyed(holder: SurfaceHolder) {
//                    AppLog.i("primarySurface", "primarySurface destroyed")
//                    // 此处增加移除surface的操作
//                    removeSurface(holder.surface)
//                }
//            }
//            primarySurfaceView?.holder?.addCallback(primaryCallBack)
//            secondCallBack = object : SurfaceHolder.Callback {
//                override fun surfaceCreated(holder: SurfaceHolder) {
//                    AppLog.i("secondSurface", "secondSurface createed")
//                    flyVm.secondComponentIndexType.value?.let {
//                        secondSurfaceView?.let { it1 ->
//                            startCamera(
//                                it,
//                                it1
//                            )
//                        }
//                    }
//                }
//
//                override fun surfaceChanged(
//                    holder: SurfaceHolder,
//                    format: Int,
//                    width: Int,
//                    height: Int
//                ) {
//                    flyVm.secondComponentIndexType.value?.let {
//                        secondSurfaceView?.let { it1 ->
//                            startCamera(
//                                it,
//                                it1
//                            )
//                        }
//                    }
//                }
//
//                override fun surfaceDestroyed(holder: SurfaceHolder) {
//                    AppLog.i("secondSurface", "secondSurface destroyed")
//                    // 此处增加移除surface的操作
//                    removeSurface(holder.surface)
//                }
//            }
//            secondSurfaceView?.holder?.addCallback(secondCallBack)
//
//            initCameraListenerState = false
//        }
//
//        onDispose {
//            if (updateListener != null) {
//                MediaDataCenter.getInstance().cameraStreamManager.removeAvailableCameraUpdatedListener(
//                    updateListener!!
//                )
//            }
//            if (primaryCallBack != null) {
//                primarySurfaceView?.holder?.removeCallback(primaryCallBack)
//            }
//            if (secondCallBack != null) {
//                secondSurfaceView?.holder?.removeCallback(secondCallBack)
//            }
//            removeCamera(primarySurfaceView, secondSurfaceView)
//        }
//    }
//}
//
//
//private fun cameraUpdatedListenter(
//    cameraList: List<ComponentIndexType>, flyVm: FlyVm,
//    primaryView: SurfaceView?, secondView: SurfaceView?,
//    context: Context,
//    liveStreamVM: LiveStreamVM
//) {
////    AppLog.i("camera", "cameraUpdatedListenter $cameraList");
//    if (cameraList.isEmpty()) {
//        flyVm.setSecondFpvVisible(false)
//        return;
//    }
//
//    if (cameraList.size == 1) {
//        flyVm.setSecondFpvVisible(false)
//        flyVm.setPrimaryComponentIndexType(cameraList[0],liveStreamVM)
//        if (primaryView != null) {
//            startCamera(cameraList[0], primaryView)
//        }
//
//        val res = KeyManager.getInstance()
//            .getValue(KeyTools.createCameraKey(CameraKey.KeyCameraType, cameraList[0], null))
//
//        // 增加视频监听
//        CameraKey.KeyCameraVideoStreamSource.create(cameraList[0]).listen(context) {
////            AppLog.i("flypage", "KeyCameraVideoStreamSource primary $it")
//            val cameraLensType = transCameraLensType(it)
//            flyVm.setPrimaryLensType(cameraLensType)
//            if (cameraList[0] !== ComponentIndexType.FPV) {
//                flyVm.setMainLensType(cameraLensType)
//
//                res?.let {
//                    flyVm.reportPayloadCameraType(cameraList[0], res, cameraLensType)
//                }
//            }
//        }
//        return;
//    }
//
//    flyVm.setSecondFpvVisible(true)
//    // 多个
//    var hasSecond = false
//    cameraList.forEach {
//        if (ComponentIndexType.FPV == it) {
////            AppLog.i("camera", "FPV $it")
////                primaryCameraIndex = it;
//            flyVm.setPrimaryComponentIndexType(it,liveStreamVM)
//            if (primaryView != null) {
//                startCamera(it, primaryView);
//            }
//            // 增加视频监听
//            CameraKey.KeyCameraVideoStreamSource.create(it)
//                .listen(context) { videoStreamSourceType ->
//                    AppLog.i("flypage", "KeyCameraVideoStreamSource primary $videoStreamSourceType")
//                    flyVm.setPrimaryLensType(transCameraLensType(videoStreamSourceType))
////                flyVm.setMainLensType(transCameraLensType(videoStreamSourceType))
//                }
//        } else {
//            val res = KeyManager.getInstance()
//                .getValue(KeyTools.createCameraKey(CameraKey.KeyCameraType, it, null))
//            AppLog.i("camera", "Other $it  $res")
//            if (res == null || hasSecond) {
//                return@forEach
//            }
//            hasSecond = true
//            flyVm.setSecondComponentIndexType(it)
//            if (secondView != null) {
//                startCamera(it, secondView)
//            }
//            // 增加视频监听
//            CameraKey.KeyCameraVideoStreamSource.create(it)
//                .listen(context) { videoStreamSourceType ->
//                    AppLog.i("flypage", "KeyCameraVideoStreamSource second $videoStreamSourceType")
//                    val cameraLensType = transCameraLensType(videoStreamSourceType)
//                    flyVm.setSecondLensType(cameraLensType)
//                    flyVm.setMainLensType(cameraLensType)
//                    flyVm.reportPayloadCameraType(it, res, cameraLensType)
//                }
//            // 第二个负载视频监听帧数据变化
//
//        }
//    }
//}
//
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
//
//private fun removeSurface(surface: Surface?) {
//
//    surface?.let {
//        MediaDataCenter.getInstance().cameraStreamManager.removeCameraStreamSurface(
//            it
//        )
//    }
//}
//
//private fun removeCamera(primaryView: SurfaceView?, secondView: SurfaceView?) {
//
//    if (primaryView != null) {
//        MediaDataCenter.getInstance().cameraStreamManager.removeCameraStreamSurface(
//            primaryView.holder.surface
//        )
//    }
//    if (secondView != null) {
//        MediaDataCenter.getInstance().cameraStreamManager.removeCameraStreamSurface(
//            secondView.holder.surface
//        )
//    }
//}
//
//private fun startCamera(
//    cameraComponentIndexType: ComponentIndexType,
//    surfaceView: SurfaceView
//) {
//    MediaDataCenter.getInstance().cameraStreamManager.putCameraStreamSurface(
//        cameraComponentIndexType,
//        surfaceView.holder.surface, surfaceView.width,
//        surfaceView.height, ICameraStreamManager.ScaleType.CENTER_CROP
//    )
//}
//
////
//@Composable
//fun flyComponent(flyVm: FlyVm = hiltViewModel()) {
//    val mainVm = MainVmLocal.current;
//    val context = LocalContext.current
//    val fullScreenType by flyVm.fullScreenType.observeAsState(initial = 1);
//    val msdkInfoVm = MsdkInfoVmLocal.current
//    val productType by msdkInfoVm.productType.observeAsState()
//    val primaryComponentIndexType by flyVm.primaryComponentIndexType.observeAsState(
//        initial = ComponentIndexType.FPV
//    );
//    val mainLensType by flyVm.mainLensType.observeAsState()
//    if (fullScreenType != 1) {
//        return;
//    }
//
//
//    val viewZoom by flyVm.viewZoom.observeAsState(null);
//
//    var primaryFlightDisplayWidget: PrimaryFlightDisplayWidget?
//    var horizontalSituationIndicatorWidget: HorizontalSituationIndicatorWidget?
//
//    var focalZoomWidget by remember { mutableStateOf<FocalZoomWidget?>(null) }
//    var lensControlWidget by remember { mutableStateOf<LensControlWidget?>(null) }
////    var cameraControlsWidget by remember { mutableStateOf<CameraControlsWidget?>(null) }
//    var fpvInteractionWidget by remember { mutableStateOf<FPVInteractionWidget?>(null) }
////    var autoExposureLockWidget by remember { mutableStateOf<AutoExposureLockWidget?>(null) }
////    var cameraVisiblePanelWidget by remember { mutableStateOf<CameraVisiblePanelWidget?>(null) }
////    var cameraNDVIPanelWidget by remember { mutableStateOf<CameraNDVIPanelWidget?>(null) }
//    var exposureSettingsPanel by remember { mutableStateOf<ExposureSettingsPanel?>(null) }
//
//    val mainScope = MainScope()
//
//    // 激光测距
//    var enableLens by remember { mutableStateOf(false) }
//    var lensRngValue by remember { mutableStateOf("N/A") }
//
//    // 显示云台控制窗口
//    var showGimbalControBox by remember { mutableStateOf(false) }
//
//
//    // 云台是否已连接
//    val gimbalConnected by mainVm.gimbalConnected.observeAsState(initial = false);
//    // 云台模式
//    val gimbalMode by mainVm.gimbalMode.observeAsState(initial = null);
//    // 云台校准状态
//    val gimbalCalibrationStatus by mainVm.gimbalCalibrationStatus.observeAsState(initial = false);
//
//    // 是否有h20系列相机负载
//    val payloadWithH20Type by mainVm.payloadWithH20Type.observeAsState(initial = null);
//
//    // 当前切换的相机镜头
//    var cameraLensType by remember { mutableStateOf(CameraLensType.CAMERA_LENS_DEFAULT) }
//
//    LaunchedEffect(enableLens) {
//
//        mainScope.launch {
//            if (payloadWithH20Type?.componentIndexType != null) {
//                // 判断开启、关闭激光测距
//                if (enableLens) {
//
//                    val laserStateResult = KeyManager.getInstance().getValue(KeyTools.createKey(
//                        CameraKey.KeyLaserMeasureEnabled,
//                        payloadWithH20Type?.componentIndexType!!
//                    ))
//                    if (laserStateResult != true) {
//                        KeyManager.getInstance().setValue(KeyTools.createKey(
//                            CameraKey.KeyLaserMeasureEnabled,
//                            payloadWithH20Type?.componentIndexType!!
//                        ),
//                            true, object : CommonCallbacks.CompletionCallback {
//                                override fun onSuccess() {
//                                    AppLog.i("KeyLaserMeasureEnabled setValue true", "set success")
//                                }
//
//                                override fun onFailure(p0: IDJIError) {
//                                    AppLog.e("KeyLaserMeasureEnabled setValue true", "set failure $p0")
//                                }
//
//                            })
//                    }
////                    AppLog.i("ttttt", "tttttttttt $laserStateResult")
////                    KeyManager.getInstance().setValue(KeyTools.createKey(
////                        CameraKey.KeyLaserMeasureEnabled,
////                        payloadWithH20Type?.componentIndexType!!
////                    ),
////                        true, object : CommonCallbacks.CompletionCallback {
////                            override fun onSuccess() {
////                                AppLog.i("KeyLaserMeasureEnabled setValue true", "set success")
////                            }
////
////                            override fun onFailure(p0: IDJIError) {
////                                AppLog.e("KeyLaserMeasureEnabled setValue true", "set failure $p0")
////                            }
////
////                        })
//
//                    // 监听激光测距结果
//                    KeyManager.getInstance().listen(KeyTools.createKey(
//                        CameraKey.KeyLaserMeasureInformation,
//                        payloadWithH20Type?.componentIndexType!!
//                    ),
//                        this, object : KeyListener<LaserMeasureInformation> {
//                            override fun onValueChange(
//                                p0: LaserMeasureInformation?,
//                                p1: LaserMeasureInformation?
//                            ) {
//                                if (p1 != null && (LaserMeasureState.NORMAL == p1.laserMeasureState
//                                            || LaserMeasureState.NO_SIGNAL == p1.laserMeasureState)
//                                    && p1.distance != null && p1.distance >= 3
//                                ) {
//                                    lensRngValue = "${"%.2f".format(p1.distance)}m"
//                                } else {
//                                    lensRngValue = "N/A"
//                                }
//                            }
//                        })
//                } else {
////                    KeyManager.getInstance().setValue(KeyTools.createKey(
////                        CameraKey.KeyLaserMeasureEnabled,
////                        payloadWithH20Type?.componentIndexType!!
////                    ),
////                        false, object : CommonCallbacks.CompletionCallback {
////                            override fun onSuccess() {
////                                AppLog.i("setValue false", "set success")
////                            }
////
////                            override fun onFailure(p0: IDJIError) {
////                                AppLog.i("setValue false", "set failure")
////                            }
////                        })
//                    KeyManager.getInstance().cancelListen(
//                        KeyTools.createKey(
//                            CameraKey.KeyLaserMeasureInformation,
//                            payloadWithH20Type?.componentIndexType!!
//                        )
//                    ,this)
//                }
//            }
//        }
//    }
//
//    LaunchedEffect(Unit) {
//        mainScope.launch {
//            checkWithViewZoom(flyVm, primaryComponentIndexType)
//            focalZoomWidget = FocalZoomWidget(context).apply {
//                visibility = View.INVISIBLE
//            }
//            lensControlWidget = LensControlWidget(context).apply {
//                visibility = View.INVISIBLE
//            }
////            cameraControlsWidget = CameraControlsWidget(context).apply {
////                setCameraSettingsMenuIndicatorWidgetVisibility(false)
////                setBackgroundColor(android.graphics.Color.TRANSPARENT)
////                setExposureSettingsIndicatorWidgetVisibility(false)
////            }
//            fpvInteractionWidget = FPVInteractionWidget(context).apply {
//            }
////            autoExposureLockWidget = AutoExposureLockWidget(context)
////            cameraVisiblePanelWidget = CameraVisiblePanelWidget(context)
////            cameraNDVIPanelWidget = CameraNDVIPanelWidget(context)
//            exposureSettingsPanel = ExposureSettingsPanel(context)
//
//        }
//    }
//    Box(
//        modifier = Modifier
//            .fillMaxSize()
//            .zIndex(1.1f)
//    ) {
//
//        if (viewZoom != null) {
//            Box(
//                modifier = Modifier
//                    .offset(x = (-20).dp, y = 8.dp)
//                    .height(28.dp)
//                    .background(
//                        Color(
//                            android.graphics.Color.parseColor(
//                                "#cc141414"
//                            )
//                        ), shape = RoundedCornerShape(6.dp)
//                    )
//                    .align(Alignment.TopEnd)
//
//                    .clickable {
//                        var zoomV = (viewZoom ?: 1) * 2
//                        if (zoomV > 4) {
//                            zoomV = 1
//                        }
//                        flyVm.setViewZoom(zoomV)
//                    }
//                    .padding(8.dp, 4.dp)){
//                Text("${viewZoom}X", color = Color.White)
//            }
//        }
//
//
//        if (ProductType.NOT_SUPPORTED_10 == productType || primaryComponentIndexType == ComponentIndexType.FPV) {
////        if (primaryComponentIndexType == ComponentIndexType.FPV) {
//
//                AndroidView(
//                modifier = Modifier.zIndex(2f),
//                factory = {
//                    primaryFlightDisplayWidget = PrimaryFlightDisplayWidget(context).apply {
//                    }
//                    primaryFlightDisplayWidget!!
//                })
//            AndroidView(
//                modifier = Modifier
//                    .align(Alignment.BottomCenter)
//                    .zIndex(2f),
//                factory = {
//                    horizontalSituationIndicatorWidget =
//                        HorizontalSituationIndicatorWidget(context).apply {
//                            setSimpleModeEnable(false)
//                        }
//                    horizontalSituationIndicatorWidget!!
//                })
//        } else {
//
//            Column(
//                modifier = Modifier
//                    .width(34.dp)
//                    .offset(x = 6.dp, y = 80.dp)
//                    .align(Alignment.TopStart)
//                    .zIndex(1.2f)
//            ) {
//                if (payloadWithH20Type != null) {
//                    IconButton(
//                        modifier = Modifier.size(40.dp),
//                        onClick = {
//                            enableLens = !enableLens
//                        }) {
//                        Image(
//                            painter = painterResource(id = if (!enableLens) R.drawable.ic_actionbar_fpv_laser_normal_24 else R.drawable.ic_actionbar_fpv_laser_active_24),
//                            contentDescription = "激光测距",
//                        )
//                    }
//                }
//                if (gimbalConnected) {
//                    Spacer(modifier = Modifier.height(10.dp))
//                    Box(modifier = Modifier.size(40.dp)) {
//                        IconButton(
//                            modifier = Modifier
//                                .size(40.dp),
//                            onClick = {
//                                // 显示云台控制
//                                showGimbalControBox = !showGimbalControBox
//                            }) {
//                            Image(
//                                painter = painterResource(
//                                    id =
//                                    if (gimbalMode == GimbalMode.FREE || gimbalCalibrationStatus) {
//                                        R.drawable.ic_actionbar_menu_gimbal_free_24
//                                    } else {
//                                        R.drawable.ic_fpv_actionbar_gimbal_follow_active_24
//                                    }
//                                ),
//                                contentDescription = "云台控制-角度",
//                            )
//
//                        }
//                        Icon(
//                            painter = painterResource(id = R.drawable.ic_arrow_right_small),
//                            contentDescription = null,
//                            tint = Color.White,
//                            modifier = Modifier
//                                .rotate(45f)
//                                .size(14.dp)
//                                .align(Alignment.BottomEnd)
////                                .offset(x = 30.dp,y = 12.dp)
//                        )
//                        androidx.compose.animation.AnimatedVisibility(
//                            visible = showGimbalControBox,
//                            enter = fadeIn() + slideInHorizontally(
//                                initialOffsetX = { it }
//                            ),
//                            exit = fadeOut() + slideOutHorizontally(
//                                targetOffsetX = { it }
//                            ),
//                        ) {
//                            Popup(
//                                offset = IntOffset(x = 90, y = -180),
//                                properties = PopupProperties(
//                                    focusable = false
//                                ),
//                                onDismissRequest = {
//                                    showGimbalControBox = false
//                                }
//                            ) {
//                                Column(
//                                    modifier = Modifier
//                                        .width(46.dp)
//                                        .height(240.dp)
//                                ) {
//                                    Column(modifier = Modifier
//                                        .size(46.dp)
//                                        .graphicsLayer {
//                                            clip = true
//                                            shape = RoundedCornerShape(corner = CornerSize(4.dp))
//                                        }
//                                        .background(Color(android.graphics.Color.parseColor("#ee1c1c1c")))
//                                        .padding(4.dp)
//
//                                    ) {
//                                        Box(modifier = Modifier.size(38.dp, 36.dp)) {
//                                            IconButton(onClick = {
//                                                // 设置云台模式
//                                                mainScope.launch {
//                                                    if (GimbalMode.FREE == gimbalMode) {
//                                                        mainVm.toSetGimbalMode(GimbalMode.YAW_FOLLOW)
//                                                        // 消息提醒
//                                                        ViewUtil.showToast(
//                                                            context,
//                                                            "跟随模式",
//                                                            Toast.LENGTH_SHORT
//                                                        )
//                                                    } else {
//                                                        mainVm.toSetGimbalMode(GimbalMode.FREE)
//                                                        // 消息提醒
//                                                        ViewUtil.showToast(
//                                                            context,
//                                                            "自由模式",
//                                                            Toast.LENGTH_SHORT
//                                                        )
//                                                    }
//                                                }
//                                            }) {
//                                                Image(
//                                                    painter = painterResource(
//                                                        id =
//                                                        if (gimbalMode == GimbalMode.FREE || gimbalCalibrationStatus) {
//                                                            R.drawable.ic_actionbar_menu_gimbal_free_24
//                                                        } else {
//                                                            R.drawable.ic_fpv_actionbar_gimbal_follow_active_24
//                                                        }
//                                                    ),
//                                                    contentDescription = "云台控制-角度",
//                                                )
//                                            }
//                                        }
//
//                                        Row(
//                                            modifier = Modifier
//                                                .fillMaxWidth(0.5f)
//                                                .align(Alignment.CenterHorizontally)
//                                        ) {
//                                            Spacer(
//                                                modifier = Modifier
//                                                    .weight(0.4f)
//                                                    .height(1.dp)
//                                                    .background(
//                                                        if (gimbalMode == GimbalMode.FREE || gimbalCalibrationStatus) {
//                                                            Color.Yellow
//                                                        } else {
//                                                            Color(
//                                                                android.graphics.Color.parseColor(
//                                                                    "#ff595959"
//                                                                )
//                                                            )
//                                                        }
//
//                                                    )
//                                            )
//                                            Spacer(modifier = Modifier.weight(0.1f))
//                                            Spacer(
//                                                modifier = Modifier
//                                                    .weight(0.4f)
//                                                    .height(1.dp)
//                                                    .background(
//                                                        if (gimbalMode == GimbalMode.FREE || gimbalCalibrationStatus) {
//                                                            Color(
//                                                                android.graphics.Color.parseColor(
//                                                                    "#ff595959"
//                                                                )
//                                                            )
//                                                        } else {
//                                                            Color.Yellow
//                                                        }
//                                                    )
//                                            )
//                                        }
//                                    }
//                                    Spacer(modifier = Modifier.height(2.dp))
//                                    Column(modifier = Modifier
//                                        .fillMaxWidth()
//                                        .weight(1f)
//                                        .graphicsLayer {
//                                            clip = true
//                                            shape = RoundedCornerShape(corner = CornerSize(4.dp))
//                                        }
//                                        .background(Color(android.graphics.Color.parseColor("#ee1c1c1c")))
//                                        .padding(4.dp)) {
//                                        IconButton(onClick = {
//                                            mainScope.launch {
//                                                mainVm.resetGimbal(GimbalResetType.PITCH_YAW)
//                                                // 消息提醒
//                                                ViewUtil.showToast(
//                                                    context,
//                                                    "云台回中",
//                                                    Toast.LENGTH_SHORT
//                                                )
//                                            }
//                                        }) {
//                                            Image(
//                                                painter = painterResource(id = R.drawable.ic_actionbar_menu_gimbal_middle_normal_24),
//                                                contentDescription = "云台回中",
//                                            )
//                                        }
//                                        IconButton(onClick = {
//                                            mainScope.launch {
//                                                mainVm.resetGimbal(GimbalResetType.PITCH_UP_OR_DOWN_WITH_YAW_CENTER)
//                                                // 消息提醒
//                                                ViewUtil.showToast(
//                                                    context,
//                                                    "云台向下",
//                                                    Toast.LENGTH_SHORT
//                                                )
//                                            }
//                                        }) {
//                                            Image(
//                                                painter = painterResource(id = R.drawable.ic_actionbar_menu_gimbal_middledown_normal_24),
//                                                contentDescription = "云台向下",
//                                            )
//                                        }
//                                        IconButton(onClick = {
//                                            mainScope.launch {
//                                                mainVm.resetGimbal(GimbalResetType.ONLY_YAW)
//                                                // 消息提醒
//                                                ViewUtil.showToast(
//                                                    context,
//                                                    "云台偏航回中",
//                                                    Toast.LENGTH_SHORT
//                                                )
//                                            }
//                                        }) {
//                                            Image(
//                                                painter = painterResource(id = R.drawable.ic_actionbar_menu_gimbal_specialmiddle_normal_24),
//                                                contentDescription = "云台偏航回中",
//                                            )
//                                        }
//                                        IconButton(onClick = {
//                                            mainScope.launch {
//                                                mainVm.resetGimbal(GimbalResetType.PITCH_UP_OR_DOWN)
//                                                // 消息提醒
//                                                ViewUtil.showToast(
//                                                    context,
//                                                    "云台俯仰朝下",
//                                                    Toast.LENGTH_SHORT
//                                                )
//                                            }
//                                        }) {
//                                            Image(
//                                                painter = painterResource(id = R.drawable.ic_actionbar_menu_gimbal_down_normal_24),
//                                                contentDescription = "云台俯仰朝下",
//                                            )
//                                        }
//                                    }
//                                }
//                            }
//
//                        }
//                    }
//
//                }
//
//            }
//
//
//
//            Box(
//                modifier = Modifier
//                    .width(100.dp)
//                    .height(100.dp)
//                    .align(Alignment.Center)
//                    .offset(36.dp, 12.dp)
//            ) {
//                Icon(
////                    painter = painterResource(R.drawable.uav_ic_focus),
//                    painter = painterResource(dji.v5.ux.R.drawable.uxsdk_ic_centerpoint_cross),
//
//                    contentDescription = "focus",
//                    tint = if (!enableLens) Color.White else Color.Red,
//                    modifier = Modifier
//                        .width(36.dp)
//                        .height(36.dp)
//                        .rotate(45f)
//                        .align(Alignment.Center)
//                )
//                if (enableLens) {
//                    Text(
//                        text = "RNG $lensRngValue", fontSize = 10.sp,
//                        modifier = Modifier
//                            .align(Alignment.Center)
//                            .offset(x = 22.dp, y = 30.dp),
//                        color = Color.White,
//                        fontWeight = FontWeight.Bold
//                    )
//                }
//            }
//            if (fpvInteractionWidget != null) {
//                AndroidView(
//                    modifier = Modifier.fillMaxSize(),
//                    factory = {
//                        fpvInteractionWidget!!
//                    })
//            }
//
//
//            AndroidView(
//                modifier = Modifier
//                    .align(Alignment.BottomCenter)
//                    .zIndex(2f),
//                factory = {
//                    horizontalSituationIndicatorWidget =
//                        HorizontalSituationIndicatorWidget(context).apply {
//                            setSimpleModeEnable(false)
//                        }
//                    horizontalSituationIndicatorWidget!!
//                }
//            )
//
//            if (focalZoomWidget != null) {
//                AndroidView(
//                    modifier = Modifier
//                        .align(Alignment.TopEnd)
//                        .offset(x = (-52).dp, y = 40.dp),
//                    factory = {
//                        focalZoomWidget!!
//                    })
//
//            }
//
//            // 切换first second镜头
//            if (lensControlWidget != null) {
//                AndroidView(
//                    modifier = Modifier
//                        .align(Alignment.BottomStart)
//                        .offset(x = 10.dp, y = (-100).dp),
//                    factory = {
//                        lensControlWidget!!
//                    })
//            }
//
//            // 返航按钮
////            AndroidView(
////                modifier = Modifier.width(100.dp).height(100.dp).zIndex(2f).border(2.dp, Color.Yellow),
////                factory = {
////                ReturnHomeWidget(it).apply {
////
////                }
////            })
//            //起飞按钮
////            AndroidView(
////                modifier = Modifier.width(100.dp).height(100.dp).zIndex(2f).border(2.dp, Color.Yellow),
////                factory = {
////                TakeOffWidget(it).apply {
////
////                }
////            })
//
//            Column(
//                modifier = Modifier
//                    .width(40.dp)
//                    .align(Alignment.TopEnd)
//                    .offset(y = 80.dp, x = (-10).dp)
//                    .height(280.dp)
//            ) {
//
//                CameraControlComponent(primaryComponentIndexType, cameraLensType)
////                Column(
////                    modifier = Modifier
////                        .fillMaxWidth().border(1.dp, Color.White)
//////                        .weight(1f)
////                ) {
////                    if (cameraControlsWidget != null) {
////                        AndroidView(
////                            modifier = Modifier
////                                .width(40.dp)
////                                .height(140.dp),
////                            factory = {
////                                cameraControlsWidget!!
////                            })
////                    }
////                    Column(modifier = Modifier.offset(y = (-40).dp)) {
////                        IconButton(onClick = {
////                            KeyManager.getInstance().performAction(
////                                KeyTools.createKey(CameraKey.KeyStartShootPhoto), object:CompletionCallbackWithParam<EmptyMsg>{
////                                    override fun onSuccess(p0: EmptyMsg?) {
////                                        AppLog.i("testaa", "startShootPhoto $p0")
////                                    }
////
////                                    override fun onFailure(p0: IDJIError) {
////                                        AppLog.i("testaa", "startShootPhoto $p0")
////                                    }
////                                })
////                        }) {
////                            Icon(Icons.Default.Add, tint = Color.White, contentDescription = "拍照")
////                        }
////                    }
//
////                }
//            }
//
////            AndroidView(
////                modifier = Modifier.width(30.dp).height(30.dp).align(Alignment.TopEnd).zIndex(20f),
////                factory = {
////                    flyVm.focusExposureSwitchWidget.value!!
////            })
////
////            AndroidView(modifier = Modifier.width(200.dp).height(200.dp).border(2.dp, Color.Green).align(Alignment.Center),
////            factory = {
////                flyVm.focusModeWidget.value!!
////            })
////
////            if (autoExposureLockWidget != null) {
////                AndroidView(
////                    modifier = Modifier
////                        .height(34.dp)
////                        .width(34.dp)
////                        .align(Alignment.TopEnd)
////                        .offset(x = (-40).dp),
////                    factory = {
////                        autoExposureLockWidget!!
////                    })
////            }
////            if (cameraVisiblePanelWidget != null) {
////                AndroidView(
////                    modifier = Modifier
////                        .align(Alignment.TopEnd)
////                        .offset(x = (-74).dp),
////                    factory = {
////                        cameraVisiblePanelWidget!!
////                    })
////            }
////            if (cameraNDVIPanelWidget != null) {
////                AndroidView(
////                    modifier = Modifier.align(Alignment.TopEnd),
////                    factory = {
////                        cameraNDVIPanelWidget!!
////                    })
////            }
//            if (exposureSettingsPanel != null) {
//                AndroidView(
//                    modifier = Modifier.align(Alignment.TopEnd),
//                    factory = {
//                        exposureSettingsPanel!!
//                    })
//            }
//
//        }
//
//        LaunchedEffect(primaryComponentIndexType) {
//            var currentLensType = CameraLensType.CAMERA_LENS_DEFAULT;
//
//            delay(500)
//
//            if (ComponentIndexType.FPV == primaryComponentIndexType) {
//                // 当前是主摄像头
//                if (flyVm.primaryLensType.value != null) {
//                    currentLensType = flyVm.primaryLensType.value!!
//                    cameraLensType = currentLensType
//                }
//            } else {
////                if (mainLensType != null) {
////                    currentLensType = mainLensType!!
////                }
//                // 云台摄像头
//                if (flyVm.secondLensType.value != null) {
//                    currentLensType = flyVm.secondLensType.value!!
//                }
//                cameraLensType = currentLensType
//                // 定义视图可见
//                updateViewVisibility(lensControlWidget, primaryComponentIndexType, currentLensType);
//                updateViewVisibility(focalZoomWidget, primaryComponentIndexType, currentLensType);
////                updateViewVisibility(
////                    cameraControlsWidget,
////                    primaryComponentIndexType,
////                    currentLensType
////                );
////                updateViewVisibility(focusModeWidget, primaryComponentIndexType, currentLensType);
////                updateViewVisibility(
////                    autoExposureLockWidget,
////                    primaryComponentIndexType,
////                    currentLensType
////                );
//
////                updateViewVisibility(focusExposureSwitchWidget, primaryComponentIndexType, currentLensType);
//
//                focalZoomWidget?.updateCameraSource(primaryComponentIndexType, currentLensType);
//                lensControlWidget?.updateCameraSource(primaryComponentIndexType, currentLensType)
////                cameraControlsWidget?.updateCameraSource(primaryComponentIndexType, currentLensType)
////                cameraVisiblePanelWidget?.updateCameraSource(
////                    primaryComponentIndexType,
////                    currentLensType
////                )
////                if (currentLensType == CameraLensType.CAMERA_LENS_THERMAL) {
////                    cameraNDVIPanelWidget?.updateCameraSource(
////                        primaryComponentIndexType,
////                        currentLensType
////                    )
////                    cameraNDVIPanelWidget?.visibility = View.VISIBLE;
////                } else {
////                    cameraNDVIPanelWidget?.visibility = View.INVISIBLE;
////                }
//                delay(500)
//                fpvInteractionWidget?.updateCameraSource(primaryComponentIndexType, currentLensType)
////                autoExposureLockWidget?.updateCameraSource(
////                    primaryComponentIndexType,
////                    currentLensType
////                )
////                delay(500)
////                // 设置默认aelock
////                autoExposureLockWidget?.setAutoExposureLock(true)
////                focusModeWidget?.updateCameraSource(it, currentLensType)
//            }
//
//
////                focusExposureSwitchWidget?.updateCameraSource(it, currentLensType)
//
////            exposureSettingsPanel?.updateCameraSource(primaryComponentIndexType, currentLensType);
//
//        }
//
//
//        LaunchedEffect(mainLensType) {
//            if (mainLensType != null && flyVm.primaryComponentIndexType.value != ComponentIndexType.FPV
//                && flyVm.primaryComponentIndexType.value != null
//            ) {
//                cameraLensType = mainLensType!!
//
////                if (CameraLensType.CAMERA_LENS_THERMAL == mainLensType) {
////                    cameraNDVIPanelWidget?.updateCameraSource(
////                        flyVm.primaryComponentIndexType.value!!,
////                        flyVm.secondLensType.value!!
////                    )
////                    cameraNDVIPanelWidget?.visibility = View.VISIBLE;
////                } else {
////                    cameraNDVIPanelWidget?.visibility = View.INVISIBLE;
////                }
//                // 定义视图可见
//                updateViewVisibility(lensControlWidget, primaryComponentIndexType, mainLensType!!);
//                updateViewVisibility(focalZoomWidget, primaryComponentIndexType, mainLensType!!);
////                updateViewVisibility(
////                    cameraControlsWidget,
////                    primaryComponentIndexType,
////                    mainLensType!!
////                );
////                updateViewVisibility(focusModeWidget, primaryComponentIndexType, currentLensType);
////                updateViewVisibility(
////                    autoExposureLockWidget,
////                    primaryComponentIndexType,
////                    mainLensType!!
////                );
//                focalZoomWidget?.updateCameraSource(
//                    primaryComponentIndexType,
//                    mainLensType!!
//                )
//                lensControlWidget?.updateCameraSource(primaryComponentIndexType, mainLensType!!)
////                cameraControlsWidget?.updateCameraSource(primaryComponentIndexType, mainLensType!!)
////                cameraVisiblePanelWidget?.updateCameraSource(
////                    primaryComponentIndexType,
////                    mainLensType!!
////                )
////                cameraNDVIPanelWidget?.updateCameraSource(primaryComponentIndexType, mainLensType!!)
////                fpvInteractionWidget?.updateCameraSource(primaryComponentIndexType, mainLensType!!)
////
//////                focusModeWidget?.updateCameraSource(it, currentLensType)
////                autoExposureLockWidget?.updateCameraSource(
////                    primaryComponentIndexType,
////                    mainLensType!!
////                )
////                delay(500)
////                // 设置默认aelock
////                autoExposureLockWidget?.setAutoExposureLock(true)
//            }
//        }
//
//    }
//}
//
//private fun checkWithViewZoom(flyVm: FlyVm, primaryComponentIndexType: ComponentIndexType) {
//    if (primaryComponentIndexType == ComponentIndexType.FPV) {
//        flyVm.setViewZoom(1)
//    }
//
//}
//
//private fun updateViewVisibility(
//    constraintLayout: ConstraintLayout?,
//    indexType: ComponentIndexType,
//    lensType: CameraLensType
//) {
//    constraintLayout?.visibility =
//        if (ComponentIndexType.FPV == indexType) View.INVISIBLE else View.VISIBLE
//
//}
//
//@Composable
//fun mapBox(flyVm: FlyVm = hiltViewModel(),waypointMissionVm: WaypointMissionVm = WaypointMissionVmLocal.current) {
//    val locationVm = LocationVmLocal.current
//    // amap定位客户端
//    var amapLocationClient: AMapLocationClient? = null
//    val context = LocalContext.current
//    val fullScreenType by flyVm.fullScreenType.observeAsState(initial = 1);
//    // 航线id
//    val waypointId by waypointMissionVm.waypointId.observeAsState()
//    val waypointObj by waypointMissionVm.waypointObj.observeAsState()
//
//    var mapWidget by remember { mutableStateOf<MapWidget?>(null) }
//
//    val mainScope = MainScope()
//
//    // 遥控器实时位置
//    val rcLocation by locationVm.rcLocation.observeAsState(null);
//    // 遥控器最后一个位置
//    val rcLastLocation by locationVm.rcLastLocation.observeAsState(null);
//    // 飞行器最后一个位置
//    val aircraftLastLocation by locationVm.aircraftLastLocation.observeAsState(null);
//
//
//
//    DisposableEffect(Unit) {
//        mainScope.launch {
//            mapWidget = MapWidget(context).apply {
//                setMapType(DJIMap.MapType.NORMAL)
//                isHomeMarkerEnabled = true
//                isAircraftMarkerEnabled = true
//                isGimbalAttitudeEnabled = true
//                directionToHomeWidth = 4f
//                directionToHomeColor = android.graphics.Color.parseColor("#fffe9d0a")
//                flightPathWidth = 5f
//            }
//            mapWidget!!.initAMap(MapWidget.OnMapReadyListener { map: DJIMap ->
//                // 初始化amapUtils
//                AMapUtils.init(context, map, mapWidget!!)
//                // map.setOnMapClickListener(latLng -> onViewClick(mapWidget));
//                val uiSetting = map.uiSettings
//                uiSetting?.setZoomControlsEnabled(false)
//
//                // 地图准备好后，执行定位监听
//                // 判断获得最后的遥控器位置信息，并定义
//                val lastRcLocation = SharedPreferencesManager.getRcLastLocation()
//                if (lastRcLocation != null) {
//                    locationVm.setRcLastLocation(lastRcLocation)
//                }
//                // 获得最后的飞机位置
//                val lastAircraftLocation = SharedPreferencesManager.getAircraftLastLocation()
//                if (lastAircraftLocation != null) {
//                    locationVm.setAircraftLastLocation(lastAircraftLocation)
//                }
//                // 进入时启动amap定位
//                // 高德地图定位
//                AMapLocationClient.updatePrivacyShow(context, true, true)
//                AMapLocationClient.updatePrivacyAgree(context, true)
//                try {
//                    amapLocationClient = AMapLocationClient(context)
//
//                    val mOption = AMapLocationClientOption()
//                    //设置返回地址信息，默认为true
//                    mOption.setNeedAddress(true);
//                    mOption.setLocationMode(AMapLocationClientOption.AMapLocationMode.Hight_Accuracy);
//                    //设置定位间隔,单位毫秒,默认为2000ms
//                    mOption.setInterval(10000);
//                    //设置定位监听
//                    amapLocationClient?.setLocationListener {
//                        val djiLatLng = dji.v5.ux.mapkit.amap.utils.AMapUtils.fromLatLng(
//                            LatLng(
//                                it.latitude,
//                                it.longitude
//                            )
//                        )
//                        locationVm.setRcLocation(djiLatLng)
//                        SharedPreferencesManager.setRcLastLocation(djiLatLng)
//                    };
//                    amapLocationClient?.setLocationOption(mOption);
//                    amapLocationClient?.startLocation()
//                } catch (e: Exception) {
//
//                    AppLog.i("amapLocation", "start location Error", e)
//                }
//            })
//        }
//        onDispose {
//            // 停止amap定位
//            try {
//                amapLocationClient?.stopLocation()
//            } catch (e: Exception) {
//                AppLog.i("amapLocation", "stop loation Error", e)
//            }
//            mapWidget?.onDestroy()
//        }
//    }
//
//    LaunchedEffect(fullScreenType) {
//        mainScope.launch {
//            if (mapWidget?.map != null && mapWidget?.map!!.cameraPosition != null) {
//                mapWidget!!.map?.moveCamera(
//                    DJICameraUpdateFactory.newCameraPosition(
//                        DJICameraPosition
//                            .Builder()
//                            .bearing(0f)
//                            .target(mapWidget!!.map!!.cameraPosition.target)
//                            .zoom(mapWidget!!.map!!.cameraPosition.zoom)
//                            .build()
//                    )
//                )
//            }
//        }
//    }
//
//    LaunchedEffect(rcLocation, rcLastLocation) {
//        if (rcLocation != null) {
//            // 遥控器实时位置
//            AMapUtils.rcLocationMarket(rcLocation!!, 1)
//        } else if (rcLastLocation != null) {
//            // 遥控器最后一次的位置（离线状态）
//            AMapUtils.rcLocationMarket(rcLastLocation!!, 2)
//        }
//    }
//
//    DisposableEffect(waypointObj) {
//        if (waypointObj != null && waypointObj?.kmzInfo != null && mapWidget?.map != null) {
//            drawWaylineToMap(waypointObj!!, mapWidget?.map!!, context)
//        }
//        onDispose {
//            mapWidget?.map?.let { clearWaylineMap(it,context) }
//        }
//    }
//
//    Box(
//        modifier =
//        if (fullScreenType == 2) {
//            Modifier
//                .fillMaxSize()
//                .zIndex(1f)
//        } else {
//            Modifier
//                .fillMaxSize()
//                .zIndex(10f)
//        }
//    ) {
//        val mapBoxModifier = if (fullScreenType == 2) {
//            Modifier
//                .fillMaxSize()
//                .zIndex(1f)
//        } else {
//            Modifier
//                .size(154.dp, 92.dp)
//                .align(Alignment.BottomStart)
//                .offset(x = 20.dp, y = (-6).dp)
//                .graphicsLayer {
//                    clip = true
//                    shape = RoundedCornerShape(corner = CornerSize(6.dp))
//                }
//                .zIndex(3f)
//        }
//
//
//        Box(modifier = mapBoxModifier) {
//            if (mapWidget != null) {
//                AndroidView(
//                    factory = {
//                        mapWidget!!.onCreate(Bundle())
//                        mapWidget!!
//                    }
//                )
//            }
//
//
//            if (fullScreenType != 2) {
//                Box(modifier = Modifier
//                    .fillMaxSize()
////                    .background(Color.White.copy(alpha = 0.1f))
//                    .clickable {
//                        flyVm.setFullScreenType(2);
//                    }) {
//                }
//            }
//            if (fullScreenType == 2) {
//                // 地图搜索按钮
//                // 地图按钮
//                Box(
//                    modifier = Modifier
//                        .zIndex(5f)
//                        .align(Alignment.TopEnd)
//                        .offset(x = (-6).dp, y = 100.dp)
//                ) {
//                    mapWidget?.let { mapRightOptions(it) }
//                }
//
//            }
//
//        }
//    }
//}
//
//@Composable
//fun mapRightOptions(mapWidget: MapWidget) {
//    // 图层popup show
//    var layerPopupShow by remember { mutableStateOf(false) }
//    // 定位popup show
//    var locationPopupShow by remember { mutableStateOf(false) }
//
//    // 图层切换、定位
//    Column() {
//        SmallFloatingActionButton(
//            onClick = {
//                layerPopupShow = true
//            },
//            modifier = Modifier
//                .width(40.dp)
//                .height(40.dp),
//            containerColor = Color.White,
//            shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp),
//            contentColor = Color(android.graphics.Color.parseColor("#ff222222"))
//        ) {
//            Image(
//                painter = painterResource(R.drawable.uav_ic_map_layer),
//                contentDescription = "图层"
//            )
//        }
//        Spacer(
//            modifier = Modifier
//                .width(40.dp)
//                .height(1.dp)
//                .background(Color(android.graphics.Color.parseColor("#ffeeeeee")))
//        )
//        SmallFloatingActionButton(
//            onClick = { locationPopupShow = true },
//            modifier = Modifier
//                .width(40.dp)
//                .height(40.dp),
//            containerColor = Color.White,
//            shape = RoundedCornerShape(bottomEnd = 6.dp, bottomStart = 6.dp),
//            contentColor = Color(android.graphics.Color.parseColor("#ff222222"))
//        ) {
//            Icon(
//                painter = painterResource(R.drawable.uav_ic_map_location),
//                contentDescription = "定位"
//            )
//        }
//    }
//    AnimatedVisibility(visible = locationPopupShow) {
//        Popup(
//            offset = IntOffset(x = -110, y = 100),
//            properties = PopupProperties(
//                focusable = true
//            ),
//            onDismissRequest = {
//                locationPopupShow = false
//            }
//        ) {
//            Column(
//                modifier = Modifier
//                    .width(40.dp)
////                    .padding(8.dp)
//                    .background(Color.White, shape = RoundedCornerShape(6.dp))
//            ) {
//                IconButton(onClick = {
//                    // 定位到飞机
//                    mapWidget.setMapCenterLock(MapWidget.MapCenterLock.AIRCRAFT)
//                }) {
//                    Icon(
//                        painter = painterResource(id = R.drawable.uav_ic_map_uav),
//                        contentDescription = "无人机"
//                    )
//                }
//                IconButton(onClick = {
//                    // 定位到遥控器
//                    mapWidget.setMapCenterLock(MapWidget.MapCenterLock.RC)
//                }) {
//                    Icon(
//                        painter = painterResource(id = dji.v5.ux.R.drawable.uxsdk_ic_setting_rc_active),
//                        contentDescription = "遥控器"
//                    )
//                }
//            }
//        }
//    }
//
//
//    AnimatedVisibility(visible = layerPopupShow) {
//        Popup(
//            offset = IntOffset(x = -150, y = 0),
//            properties = PopupProperties(
//                focusable = true
//            ),
//            onDismissRequest = {
//                layerPopupShow = false
//            }
//        ) {
//            Column(
//                modifier = Modifier
//                    .width(60.dp)
//                    .padding(4.dp)
//                    .background(Color.White, shape = RoundedCornerShape(6.dp))
//            ) {
//                Spacer(modifier = Modifier.height(10.dp))
//                Box(modifier = Modifier
//                    .width(46.dp)
//                    .align(Alignment.CenterHorizontally)
//                    .clickable {
//                        mapWidget.setMapType(DJIMap.MapType.NORMAL)
//                        layerPopupShow = false
//                    }
//                ) {
//                    Column() {
//                        Image(
//                            modifier = Modifier.border(0.2.dp, Color.Black.copy(alpha = 0.6f)),
//                            painter = painterResource(id = R.drawable.uav_map_stand_layer),
//                            contentDescription = "标准"
//                        )
//                        Text(
//                            modifier = Modifier.align(Alignment.CenterHorizontally),
//                            text = "标准",
//                            color = Color(android.graphics.Color.parseColor("#ffaaaaaa")),
//                            style = TextStyle(
//                                fontSize = 10.sp
//                            )
//                        )
//                    }
//                }
//                Spacer(modifier = Modifier.height(10.dp))
//                Box(modifier = Modifier
//                    .width(46.dp)
//                    .align(Alignment.CenterHorizontally)
//                    .clickable {
//                        mapWidget.setMapType(DJIMap.MapType.HYBRID)
//                        layerPopupShow = false
//
//                    }) {
//                    Column() {
//                        Image(
//                            modifier = Modifier.border(0.2.dp, Color.Black.copy(alpha = 0.6f)),
//                            painter = painterResource(id = R.drawable.uav_map_star_layer),
//                            contentDescription = "卫星"
//                        )
//                        Text(
//                            modifier = Modifier.align(Alignment.CenterHorizontally),
//                            text = "卫星",
//                            color = Color(android.graphics.Color.parseColor("#ffaaaaaa")),
//                            style = TextStyle(
//                                fontSize = 10.sp
//                            )
//                        )
//                    }
//                }
//                Spacer(modifier = Modifier.height(10.dp))
//            }
//        }
//    }
//
//}
//
////
//@SuppressLint("CheckResult")
//@Composable
//fun otherWidget(flyVm: FlyVm = hiltViewModel(),waypointMissionVm: WaypointMissionVm = WaypointMissionVmLocal.current) {
//    val showStatusPanel by flyVm.showStatusPanel.observeAsState(false)
//    // 航线对象
//    val waypointObj by waypointMissionVm.waypointObj.observeAsState()
//    // 航线执行状态
//    val waypointExecStatus by waypointMissionVm.waypointExecStatus.observeAsState()
//    if (showStatusPanel) {
//        // 显示飞前检查数据等
//        if (waypointExecStatus == 3 && waypointObj != null) {
//            WaypointCheckPage()
//        } else {
//            FlightCheckPage()
//        }
//    }
////    val context = LocalContext.current
////    var systemStatusListPanelWidget by remember { mutableStateOf<SystemStatusListPanelWidget?>(null) }
////    val mainScope = MainScope()
////
////    LaunchedEffect(Unit) {
////        mainScope.launch {
////            systemStatusListPanelWidget = SystemStatusListPanelWidget(context).apply {
////                background = ColorDrawable(android.graphics.Color.parseColor("#dd000000"))
////                z = 1f
////                visibility = View.INVISIBLE
////            }
////            systemStatusListPanelWidget!!.closeButtonPressed().subscribe {
////                if (it) {
////                    flyVm.setShowStatusPanel(false)
////                    systemStatusListPanelWidget!!.visibility = View.INVISIBLE
////                }
////            }
////        }
////    }
////
////    if (systemStatusListPanelWidget != null) {
////        AndroidView(
////            modifier = Modifier
////                .fillMaxHeight()
////                .fillMaxWidth()
////                .zIndex(11f),
////            factory = {
////                systemStatusListPanelWidget!!
////            }
////        )
////        LaunchedEffect(showStatusPanel) {
////            if (showStatusPanel == true) {
////                systemStatusListPanelWidget!!.visibility = View.VISIBLE
////            } else {
////                systemStatusListPanelWidget!!.visibility = View.INVISIBLE
////            }
////        }
////    }
//
//
//}
//
////
//@Composable
//fun panelTopBar(flyVm: FlyVm = hiltViewModel()) {
//    val navController = NavControllerAmbient.current;
//    val context = LocalContext.current
//    val mainScope = MainScope()
//    var deviceHealthAndStatusWidget by remember { mutableStateOf<DeviceHealthAndStatusWidget?>(null) }
//    var customSystemStatusWidget by remember { mutableStateOf<CustomSystemStatusWidget?>(null) }
//    var gpsSignalWidget by remember { mutableStateOf<GpsSignalWidget?>(null) }
//    var flightModeWidget by remember { mutableStateOf<FlightModeWidget?>(null) }
//    var airSenseWidget by remember { mutableStateOf<AirSenseWidget?>(null) }
//
//    var perceptionStateWidget by remember { mutableStateOf<PerceptionStateWidget?>(null) }
//    var remoteControllerSignalWidget by remember {
//        mutableStateOf<RemoteControllerSignalWidget?>(
//            null
//        )
//    }
//    var videoSignalWidget by remember { mutableStateOf<VideoSignalWidget?>(null) }
//    var batteryWidget by remember { mutableStateOf<BatteryWidget?>(null) }
//    var remainingFlightTimeWidget by remember { mutableStateOf<RemainingFlightTimeWidget?>(null) }
//
//    LaunchedEffect(Unit) {
//        mainScope.launch {
//            deviceHealthAndStatusWidget = DeviceHealthAndStatusWidget(context)
//
//            customSystemStatusWidget = CustomSystemStatusWidget(context).apply {
//            }
//            customSystemStatusWidget!!.setOnClickListener(View.OnClickListener { _: View? ->
//                flyVm.setShowStatusPanel(!flyVm.showStatusPanel.value!!)
//            })
//
//            gpsSignalWidget = GpsSignalWidget(context)
//
//            flightModeWidget = FlightModeWidget(context)
//            airSenseWidget = AirSenseWidget(context)
//            perceptionStateWidget = PerceptionStateWidget(context)
//            remoteControllerSignalWidget = RemoteControllerSignalWidget(context)
//            videoSignalWidget = VideoSignalWidget(context)
//            batteryWidget = BatteryWidget(context)
//            remainingFlightTimeWidget = RemainingFlightTimeWidget(context)
//
//
//        }
//    }
//    Box(
//        modifier = Modifier
//            .fillMaxWidth()
//            .height(48.dp)
//            .zIndex(2f)
//    ) {
//
//
//        Row(
//            modifier = Modifier
//                .background(Color.Black)
//                .fillMaxWidth()
//                .padding(6.dp, 0.dp)
//                .height(44.dp)
//                .zIndex(2f)
//        ) {
//            IconButton(modifier = Modifier
//                .size(30.dp, 44.dp)
//                .align(Alignment.CenterVertically),
//                onClick = { navController.navigate("mainPage") }) {
//                Icon(
//                    Icons.Default.KeyboardArrowLeft,
//                    contentDescription = "返回",
//                    tint = Color.White
//                )
//            }
//
//            Spacer(modifier = Modifier.width(10.dp))
//
//            if (deviceHealthAndStatusWidget != null) {
//                AndroidView(
//                    modifier = Modifier.align(Alignment.CenterVertically),
//                    factory = {
//                        deviceHealthAndStatusWidget!!
//                    }
//                )
//            }
//
//            if (customSystemStatusWidget != null) {
//                AndroidView(
//                    modifier = Modifier
//                        .align(Alignment.CenterVertically)
//                        .width(160.dp)
//                        .height(30.dp),
//                    factory = {
//                        customSystemStatusWidget!!
//                    }
//                )
//            }
//
//
//            Row(
//                modifier = Modifier
//                    .weight(1f)
//                    .height(24.dp)
//                    .align(Alignment.CenterVertically),
//                horizontalArrangement = Arrangement.End
//
//            ) {
//
//                if (gpsSignalWidget != null) {
//                    AndroidView(
//                        modifier = Modifier.width(20.dp),
//                        factory = {
//                            gpsSignalWidget!!
//                        })
//                }
//
//                Spacer(modifier = Modifier.width(6.dp))
//                if (flightModeWidget != null) {
//                    AndroidView(
//                        modifier = Modifier
//                            .height(18.dp),
//                        factory = {
//                            flightModeWidget!!
//                        })
//                }
//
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
//                Spacer(modifier = Modifier.width(6.dp))
//                if (perceptionStateWidget != null) {
//                    AndroidView(
//                        modifier = Modifier
//                            .width(18.dp)
//                            .height(18.dp),
//                        factory = {
//                            perceptionStateWidget!!
//
//                        }
//                    )
//                }
//
//                Spacer(modifier = Modifier.width(6.dp))
//                if (remoteControllerSignalWidget != null) {
//                    AndroidView(
//                        modifier = Modifier
//                            .height(24.dp)
//                            .width(20.dp),
//                        factory = {
//                            remoteControllerSignalWidget!!
//                        }
//                    )
//                }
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
//                Spacer(modifier = Modifier.width(6.dp))
//                if (batteryWidget != null) {
//                    AndroidView(
//                        modifier = Modifier,
//                        factory = {
//                            batteryWidget!!
//                        })
//                }
//                Spacer(modifier = Modifier.width(6.dp))
//
//                IconButton(modifier = Modifier
//                    .size(30.dp, 44.dp)
//                    .align(Alignment.CenterVertically),
//                    onClick = {
//                        flyVm.showRightSidebar.value = true
//                    }) {
//                    Icon(
//                        Icons.Default.MoreVert,
//                        contentDescription = "设置",
//                        tint = Color.White,
//                        modifier = Modifier.rotate(90f)
//                    )
//                }
//            }
//        }
//        if (remainingFlightTimeWidget != null) {
//            AndroidView(
//                modifier = Modifier
//                    .height(16.dp)
//                    .offset(y = 40.dp)
//                    .fillMaxWidth()
//                    .zIndex(3f),
//                factory = {
//                    remainingFlightTimeWidget!!
//                })
//        }
//    }
//}
//
//
//private fun changeCamera(flyVm: FlyVm, primaryView: SurfaceView?, secondView: SurfaceView?, liveStreamVM: LiveStreamVM) {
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
//                    primaryView.holder.surface,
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
//                    secondView.holder.surface,
//                    secondView.width,
//                    secondView.height,
//                    ICameraStreamManager.ScaleType.CENTER_CROP
//                )
//            }
//        }
//    }
//}
//
//
