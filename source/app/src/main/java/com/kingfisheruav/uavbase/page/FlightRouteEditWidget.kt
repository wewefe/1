package com.kingfisheruav.uavbase.page

//import com.amap.api.location.AMapLocationClient
import android.annotation.SuppressLint
import android.content.Context
import android.icu.text.DecimalFormat
import android.os.Bundle
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import com.dji.wpmzsdk.common.data.Template
import com.dji.wpmzsdk.common.utils.kml.data.MissionImportHeightMode
import com.dji.wpmzsdk.manager.WPMZManager
import com.kingfisheruav.uavbase.LocationVmLocal
import com.kingfisheruav.uavbase.MainVmLocal
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.WaypointMissionVmLocal
import com.kingfisheruav.uavbase.models.WaypointMissionVm
import com.kingfisheruav.uavbase.models.dto.GeoLngLatDTO
import com.kingfisheruav.uavbase.models.dto.MissionInfoDTO
import com.kingfisheruav.uavbase.models.dto.WaylineDTO
import com.kingfisheruav.uavbase.models.dto.WaypointInfoDTO
import com.kingfisheruav.uavbase.models.dto.WaypointMapDTO
import com.kingfisheruav.uavbase.models.enums.MapTypeEnum
import com.kingfisheruav.uavbase.models.enums.MissionTypeEnum
import com.kingfisheruav.uavbase.models.response.ApiCommonResponse
import com.kingfisheruav.uavbase.navigations.NavControllerAmbient
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.GeoUtils
import com.kingfisheruav.uavbase.utils.MapUtils
import com.kingfisheruav.uavbase.utils.RequestFactory
import dji.sdk.wpmz.value.mission.WaylineAltitudeMode
import dji.sdk.wpmz.value.mission.WaylineAvoidInfo
import dji.sdk.wpmz.value.mission.WaylineCoordinateMode
import dji.sdk.wpmz.value.mission.WaylineCoordinateParam
import dji.sdk.wpmz.value.mission.WaylineExitOnRCLostAction
import dji.sdk.wpmz.value.mission.WaylineExitOnRCLostBehavior
import dji.sdk.wpmz.value.mission.WaylineFinishedAction
import dji.sdk.wpmz.value.mission.WaylineFlyToWaylineMode
import dji.sdk.wpmz.value.mission.WaylineLocationCoordinate2D
import dji.sdk.wpmz.value.mission.WaylineLocationCoordinate3D
import dji.sdk.wpmz.value.mission.WaylineMission
import dji.sdk.wpmz.value.mission.WaylineMissionConfig
import dji.sdk.wpmz.value.mission.WaylinePayloadInfo
import dji.sdk.wpmz.value.mission.WaylineTemplateWaypointInfo
import dji.sdk.wpmz.value.mission.WaylineWaypoint
import dji.sdk.wpmz.value.mission.WaylineWaypointGimbalHeadingParam
import dji.sdk.wpmz.value.mission.WaylineWaypointPitchMode
import dji.sdk.wpmz.value.mission.WaylineWaypointTurnMode
import dji.sdk.wpmz.value.mission.WaylineWaypointTurnParam
import dji.sdk.wpmz.value.mission.WaylineWaypointYawMode
import dji.sdk.wpmz.value.mission.WaylineWaypointYawParam
import dji.sdk.wpmz.value.mission.WaylineWaypointYawPathMode
import dji.v5.common.utils.GpsUtils
import dji.v5.ux.core.util.ViewUtil
import dji.v5.ux.map.MapWidget
import dji.v5.ux.map.MapWidget.MapCenterLock
import dji.v5.ux.mapkit.amap.annotations.MapboxMarker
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.math.BigDecimal
import java.math.RoundingMode
import java.security.SecureRandom
import java.util.Locale
import java.util.UUID
import kotlin.collections.mutableListOf
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin


/**
 * 航线编辑导航
 */
@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
fun FlightRouteEdit(missionType: MissionTypeEnum? = null,routeId:String? = null) {
    val navController = NavControllerAmbient.current;

    // 上下文
    val context = LocalContext.current

    val locationVm = LocationVmLocal.current

    val mapCenterPosition by locationVm.mapCenterPosition.observeAsState()

    // 航线类型
    var missionEditType by remember { mutableStateOf(MissionTypeEnum.POINT) }
    // 地图图层类型
//    var mapType by remember{ mutableStateOf<MapTypeEnum>(MapTypeEnum.MAPBOX) }
    val mapType = MapTypeEnum.MAPBOX
    // 航线编辑对象(对象变化，使用mapInteractionState累加来触发状态监听)
    var missionEditInfo by remember { mutableStateOf<MissionInfoDTO?>(null) }
    // 航线对象数据变更监听值（用于判断航线对象的值有变化）
    var missionEditInfoState by remember { mutableStateOf(0) }
    //地图组件
    var mapWidget by remember { mutableStateOf<MapWidget?>(null) }
    var mapObj by remember { mutableStateOf<DJIMap?>(null) }
    val mainScope = MainScope()
    // 是否加载完地图类型
    var isLaunchedEffectCompleted by remember { mutableStateOf(false) }
    // 地图加载状态
    var mapInitState by remember { mutableStateOf(false) }
    // 地图最后中心点
    var mapCenterLocation by remember { mutableStateOf<DJICameraPosition?>(null) }
    // 高德地图地图定位服务
//    var amapLocationClient: AMapLocationClient? = null
    val mainVm = MainVmLocal.current
    val systemLanguage by mainVm.systemLanguage.observeAsState()

    // 遥控器实时位置
    val rcLocation by locationVm.rcLocation.observeAsState(null);
    // 遥控器最后一个位置
    val rcLastLocation by locationVm.rcLastLocation.observeAsState(null);
    // 飞行器最后一个位置
    val aircraftLastLocation by locationVm.aircraftLastLocation.observeAsState(null);
    // 组件加载状态
    var componentInitState by remember { mutableStateOf(false) }

    // 航点航线（航点坐标集合）
//    val waypointList = remember { mutableStateListOf<WaypointEditDTO>() }
    // 当前选中的航点
    var currentSelectWaypointIndex by remember { mutableStateOf<Int?>(null) }
    var previousSelectWaypointIndex by remember { mutableStateOf<Int?>(null) }
    // 地图交互数据状态变化监听,值累加
    var mapInteractionState by remember { mutableStateOf(0) }

    val waypointMissionVm = WaypointMissionVmLocal.current

    var panelVisible by remember { mutableStateOf(true) }
    var offsetX by remember { mutableStateOf(0.dp) }
    val animatedOffsetX by animateDpAsState(targetValue = offsetX,animationSpec = tween(
        durationMillis = 300, // 动画持续时间
        easing = LinearOutSlowInEasing // 缓动函数
    ))
    var editDataInitState by remember { mutableStateOf(false) }
    LaunchedEffect(mapInteractionState) {
        waypointMissionVm.changeWaypointEditChangeState()
    }

    /**
     * 更新当前选中的航点
     */
    fun updateSelectWaypointIndex(newIndex:Int, isInsert:Boolean = false) {
        currentSelectWaypointIndex = newIndex
        val prevIndexValue = previousSelectWaypointIndex?.let{if(isInsert && newIndex <= previousSelectWaypointIndex!!) previousSelectWaypointIndex!!+1 else previousSelectWaypointIndex}

        if (prevIndexValue != null && prevIndexValue != newIndex) {
            mapWidget?.map?.let { mapObj ->
                missionEditInfo?.let{
                    updatePointMap(prevIndexValue, missionEditInfo!!,2)
                    updatePointMap(newIndex, missionEditInfo!!,1)
                }

            }
        }

        previousSelectWaypointIndex = newIndex
    }

    DisposableEffect(Unit) {
        mainScope.launch {
            MapUtils.mapUseStatus = 1
            // 初始化
            missionType?.let{
                missionEditType = it
                missionEditInfo = initMissionEditObj(it, context,systemLanguage,waypointMissionVm)
            }
            routeId?.let{
                withContext(Dispatchers.IO) {
                    val waypointObj = waypointMissionVm.getWaylineInfo(routeId)
                    if (waypointObj == null) {
                        ViewUtil.showToast(context, "读取航线信息失败")
                        navController.popBackStack()
                        return@withContext
                    }
                    // 解析航线数据到航线编辑对象中
                    loadWaylineInfoToMissionEditInfo(waypointObj) { missionResult ->
                        missionEditType = missionResult.missionType
                        missionEditInfo = missionResult
                        // 绘制地图元素
                        currentSelectWaypointIndex = 0
                        previousSelectWaypointIndex = 0
                        if (mapInitState) {
                            editDataInitState = true
                            handleMissionDraw(missionEditInfo!!) {
                                waypointMissionVm.changeWaypointEditChangeState()

                                handleMapChange(missionEditInfo!!)
                            }
                        }
                    }
                }
            }
            isLaunchedEffectCompleted = true
        }
        onDispose {
            MapUtils.mapUseStatus = 0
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
                    mapCenterLock = MapCenterLock.NONE
                }

                if (mapType == MapTypeEnum.AMAP) {
                    mapWidget!!.initAMap(MapWidget.OnMapReadyListener { map: DJIMap ->
                        // 初始化amapUtils
                        MapUtils.init(context, map, mapWidget!!)
                        mapInitState = true
                        mapObj = map
                        if (mapCenterPosition != null) {
                            mapWidget!!.map?.moveCamera(
                                DJICameraUpdateFactory.newCameraPosition(
                                    DJICameraPosition
                                        .Builder()
                                        .bearing(0f)
                                        .target(mapCenterPosition!!.position)
                                        .zoom(
                                            convertMapLibreZoomToAmapZoom(mapCenterPosition!!.zoom)
                                        )
                                        .build()

                                )
                            )
                        }
                        // map.setOnMapClickListener(latLng -> onViewClick(mapWidget));
                        val uiSetting = map.uiSettings
                        uiSetting?.setZoomControlsEnabled(false)

                        map.setOnCameraChangeListener {
                            mapCenterLocation = it
                        }
                    })
                } else if (mapType == MapTypeEnum.MAPBOX) {
                    // 初始化mapbox
                    mapWidget!!.initMapboxMap(context.getString(R.string.mapbox_access_token)) { map: DJIMap ->
                        // 初始化mapbox后续操作
                        MapUtils.init(context, map, mapWidget!!)
                        mapInitState = true
                        mapObj = map
                        if (mapCenterPosition != null) {
                            mapWidget!!.map?.moveCamera(
                                DJICameraUpdateFactory.newCameraPosition(
                                    DJICameraPosition
                                        .Builder()
                                        .bearing(0f)
                                        .target(mapCenterPosition!!.position)
                                        .zoom(
                                            convertMapLibreZoomToAmapZoom(mapCenterPosition!!.zoom)
                                        )
                                        .build()

                                )
                            )
                        }
                        if (routeId != null && editDataInitState == false && missionEditInfo != null) {
                            handleMissionDraw(missionEditInfo!!){
                                waypointMissionVm.changeWaypointEditChangeState()
                                handleMapChange(missionEditInfo!!)
                            }
                        }


                        // 相机变化监听
                        map.setOnCameraChangeListener {
                            mapCenterLocation = it
                        }

                        // 地图标记对象拖动监听
                        map.setOnMarkerDragListener(object: DJIMap.OnMarkerDragListener {
                            override fun onMarkerDragStart(marker: DJIMarker?) {
//                                // 拖动前：定义拖动的对象
//                                marker?.let{
//                                    // 当前拖动的航点
//                                }
                            }

                            override fun onMarkerDrag(marker: DJIMarker?) {
                                // 拖动中：定义拖动对象关联数据的位置数据
                                marker?.let{
                                    missionEditInfo?.let { it1 ->
                                        handleMarkerDrag(marker,
                                            it1)
                                    }
                                }

                            }

                            override fun onMarkerDragEnd(marker: DJIMarker?) {
                                // 拖动结束，判断拖动的对象类型：判断是否增加航点，还是修改当前航点的经纬度
                                // 清空当前拖动的对象数据
                                marker?.let{
                                    missionEditInfo?.let { it1 ->
                                        handleMarkerDragEnd(marker,it1) { currentIndex ->
                                            updateSelectWaypointIndex(currentIndex, marker.title.startsWith("addpoint"))
                                            mapInteractionState += 1
                                        }
                                    }
                                }
                            }

                        })

                        // 地图标记对象点击监听
                        map.setOnMarkerClickListener{ it ->
                            // 地图标记点击事件
                            it?.let{
                                missionEditInfo?.let { it1 ->
                                    handleMarkerClick(it,it1){ currentIndex ->
                                        updateSelectWaypointIndex(currentIndex,it.title.startsWith("addpoint"))
                                        mapInteractionState += 1
                                    }
                                }
                            }

                            true
                        }

                        // 地图底层对象点击监听
                        map.setOnMapClickListener { it ->
                            missionEditInfo?.let { it1 ->
                                handleMapClickForWaypoint(it, it1,{ currentIndex ->
                                    updateSelectWaypointIndex(currentIndex)
                                    mapInteractionState += 1
                                })
                            }
                        }
                    }
                }
            }

        }
        onDispose {
//            // 停止amap定位
//            try {
//                amapLocationClient?.stopLocation()
//            } catch (e: Exception) {
//                AppLog.i("amapLocation", "stop loation Error", e)
//            }

            mapInitState = false
            mapWidget?.map?.removeAllOnCameraChangeListeners()
            mapWidget?.onDestroy()
            mapWidget = null
            mapObj?.let{
                MapUtils.destroy(it)
            }
            mapObj = null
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
            if (rcLocation != null) {
                MapUtils.rcLocationMarket(rcLocation!!, 1)
            } else if (rcLastLocation != null) {
                MapUtils.rcLocationMarket(rcLastLocation!!, 2)
            }
            // 如果航线定位后，则不向下执行定位
            if (routeId != null) {
                return@LaunchedEffect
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

            // 判断如果mapCenterLocation不为空，则定位到此处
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
    LaunchedEffect(rcLocation) {
        if (rcLocation != null) {
            // 遥控器实时位置
            MapUtils.rcLocationMarket(rcLocation!!, 1)
        }
    }
    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(Color.LightGray.copy(0.99f))
    ) {
        // 总宽度
        val fullWidth = maxWidth
        // 显示航线类型（航点航线，面积航线）
        missionEditInfo?.let {
            MapSysOperationItems(Modifier.align(Alignment.TopStart).padding(10.dp).zIndex(10f), currentSelectWaypointIndex,
                it
            )
        }

        MapOperationItems(Modifier.align(Alignment.TopStart).padding(10.dp).zIndex(9f).offset(y = 80.dp)) {
            // 删除航点
            mapWidget?.map?.let{
                currentSelectWaypointIndex?.let { it1 ->
                    missionEditInfo?.let{ missionEditInfoTo ->
                        handlePointDelete(it1, missionEditInfoTo) { currentIndex ->
                            currentSelectWaypointIndex = currentIndex
                            previousSelectWaypointIndex = currentIndex
                            mapInteractionState += 1
                        }
                    }

                }
            }

        }

        if (mapWidget != null) {
            AndroidView(
                factory = {
                    mapWidget!!.onCreate(Bundle())
                    mapWidget!!
                }
            )
        }

        Box(
            modifier = Modifier
                .zIndex(5f)
                .align(Alignment.TopEnd)
                .offset(x = (-6).dp, y = 100.dp)
        ) {
            mapWidget?.let { mapRightOptions(it, mapCenterLocation) }
        }

        missionEditInfo?.let {
            MapRightConfigComponent(panelVisible,modifier = Modifier.align(Alignment.BottomEnd).fillMaxHeight().zIndex(100f),
                it, mapInteractionState, currentSelectWaypointIndex,{ changedIndex ->
                    updateSelectWaypointIndex(changedIndex, false)
                }, {
                    // 处理地图变化
                    handleMapChange(missionEditInfo!!)
                }, {
                    panelVisible = it
                    if (it) {
                        offsetX = 0.dp
                    } else {
                        offsetX = 160.dp
                    }
                })
        }
        // 底部信息框
        Box(modifier = Modifier.align(Alignment.BottomStart).width(fullWidth - 320.dp).offset(x = animatedOffsetX).height(40.dp).background(Color.Black.copy(0.8f))) {
            WaylineBottomInfoComponent(missionEditInfo, waypointMissionVm)
        }


    }
}

/**
 * 计算航线的长度/时间/航点
 * 长度 m
 * 时间 s
 * 航点 个
 */
fun recomputeWaylineInfo(missionEditInfo: MissionInfoDTO):List<Int> {
    var missionLength = 0
    var missionTime = 0
    var missionPointNum = missionEditInfo.waypointConfigList.size

    // 获得航线速度
    val missionSpeed = missionEditInfo.missionSpeed
    // 获得航线的高度
    val missionHeight = if(missionEditInfo.missionHeightMode == WaylineAltitudeMode.EGM96) missionEditInfo.egm96Height
                    else missionEditInfo.relativeToTakeOffPointHeight
    // 航点类型:耗时
    val missionTurnModeTime = if(missionEditInfo.waypointTurnMode == WaylineWaypointTurnMode.COORDINATE_TURN) 2 else 4
    missionEditInfo.waypointConfigList.forEachIndexed { index, waypointInfoDTO ->
        // 每个航点的速度，当前航点飞往下一个航点的速度
        val pointSpeed = if(waypointInfoDTO.speedFollow) missionSpeed else waypointInfoDTO.speed
        // 航点高度
        val pointHeight = if(waypointInfoDTO.heightModeFollow) missionHeight
                    else { if(missionEditInfo.missionHeightMode == WaylineAltitudeMode.EGM96) waypointInfoDTO.egm96Height
                            else waypointInfoDTO.relativeToTakeOffPointHeight}
        val nextPoint = missionEditInfo.waypointConfigList.getOrNull(index+1)
        // 下一个航点高度
        val nextPointHeight = nextPoint?.let{
            if(nextPoint.heightModeFollow) missionHeight
            else { if(missionEditInfo.missionHeightMode == WaylineAltitudeMode.EGM96) nextPoint.egm96Height
            else nextPoint.relativeToTakeOffPointHeight}
        }
        // 当前航点和下一个航点的经纬度距离
        val nextPointDistance = nextPoint?.let{GeoUtils.distanceMeterDouble(
            GeoLngLatDTO(waypointInfoDTO.position.longitude, waypointInfoDTO.position.latitude),
            GeoLngLatDTO(nextPoint.position.longitude, nextPoint.position.latitude)
            )
        }
        // 计算真实航点距离（两点间直线）
        val realDistance = nextPointDistance?.let{
            Math.sqrt(nextPointDistance.pow(2) + (nextPointHeight!!-pointHeight).toDouble().pow(2))
        }
        realDistance?.let{
            missionLength += Math.round(realDistance).toInt()
        }
        // 计算时间
        val realPointTime = realDistance?.let{
            Math.round(realDistance / pointSpeed)
        }
        realPointTime?.let{
            missionTime = missionTime.plus(realPointTime.toInt())
            if (index > 0) {
                missionTime = missionTime.plus(missionTurnModeTime)
            }
        }
    }
    return listOf(missionLength, missionTime, missionPointNum)
}


@Composable
fun WaylineBottomInfoComponent(missionEditInfo: MissionInfoDTO?, waypointMissionVm: WaypointMissionVm) {

    val context = LocalContext.current
    val waypointEditChangeState by waypointMissionVm.waypointEditChangeState.observeAsState()
    var waylineLength by remember{ mutableStateOf(0) }

    var waypointNum by remember { mutableStateOf(0) }

    var waylineEstimateTime by remember { mutableStateOf("0 m 0 s") }

    LaunchedEffect(waypointEditChangeState) {
        val computeResult = missionEditInfo?.let { recomputeWaylineInfo(it) }
        if (computeResult != null) {
            waylineLength = computeResult.get(0)
            waypointNum = computeResult.get(2)
            waylineEstimateTime = "${computeResult.get(1)/60} m ${computeResult.get(1)%60} s"
        } else {
            waylineLength = 0
            waypointNum = 0
            waylineEstimateTime = "0 m 0 s"
        }
    }

    Row(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.SpaceAround, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(context.getString(R.string.wpDistance), color = Color.White, fontSize = 12.sp, lineHeight = 20.sp)
            Text("${waylineLength} m",color = Color.White, fontSize = 10.sp,  lineHeight = 20.sp,fontWeight = FontWeight.Bold)
        }
        VerticalDivider(Modifier.width(1.dp),color = Color(0xff1a1a1a))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.SpaceAround, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(context.getString(R.string.wpEstimateTime), color = Color.White, fontSize = 12.sp, lineHeight = 20.sp)
            Text(waylineEstimateTime, color = Color.White, fontSize = 10.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold)
        }
        VerticalDivider(Modifier.width(1.dp),color = Color(0xff1a1a1a))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.SpaceAround, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(context.getString(R.string.wpPointText), color = Color.White, fontSize = 12.sp, lineHeight = 20.sp)
            Text("${waypointNum}", color = Color.White, fontSize = 10.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * 添加高度文本
 */
fun setHeightText(waypointMapDTO: WaypointInfoDTO,missionEditInfo: MissionInfoDTO) {
    val map = MapUtils.getDjiMap()!!
    val height =
        if (waypointMapDTO.heightModeFollow) {
            when(missionEditInfo.missionHeightMode) {
                WaylineAltitudeMode.EGM96 -> missionEditInfo.egm96Height
                else -> missionEditInfo.relativeToTakeOffPointHeight
            }
        } else {
            when(missionEditInfo.missionHeightMode) {
                WaylineAltitudeMode.EGM96 -> waypointMapDTO.egm96Height
                else -> waypointMapDTO.relativeToTakeOffPointHeight
            }
        }
    if (waypointMapDTO.waypointMapDTO.mapPointHeightText == null) {
        waypointMapDTO.waypointMapDTO.mapPointHeightText = map.addText(
            DJITextOptions().text("H ${DecimalFormat("#.#").format(height)}m").fontSize(MAP_TEXT_SIZE_2)
                .position(waypointMapDTO.position)
                .anchor(DJITextOptions.ANCHOR_BOTTOM)
                .offset(listOf(0.0, 2.2))
                .fontColor(android.graphics.Color.parseColor("#ffffffff"))
                .backgroundColor(android.graphics.Color.parseColor("#66000000")).zIndex(4f)
        )
    } else {
        waypointMapDTO.waypointMapDTO.mapPointHeightText?.let{
            it.setPosition(waypointMapDTO.position)
            it.setText("H ${DecimalFormat("#.#").format(height)}m")
        }
    }

}

/**
 * 高度文本变化
 */
fun checkAndSetHeightText(waypointMapDTO: WaypointInfoDTO,missionEditInfo: MissionInfoDTO) {
    if (missionEditInfo.showWaypointHeight) {
        setHeightText(waypointMapDTO, missionEditInfo)
    } else {
        waypointMapDTO.waypointMapDTO.mapPointHeightText?.remove()
        waypointMapDTO.waypointMapDTO.mapPointHeightText = null
    }
}

/**
 * 高度文本变化
 */
fun checkAndSetPointDistance(indexKey:Int, waypointMapDTO: WaypointInfoDTO,missionEditInfo: MissionInfoDTO, handleNextPoint:Boolean = false) {
    if (missionEditInfo.showWaylineDistance) {
        setDistanceText(indexKey, waypointMapDTO, missionEditInfo)
    } else {
        waypointMapDTO.waypointMapDTO.mapDistanceText?.remove()
        waypointMapDTO.waypointMapDTO.mapDistanceText = null
    }

    if (handleNextPoint) {
        val nextPoint = missionEditInfo.waypointConfigList.getOrNull(indexKey+1)
        if (nextPoint != null) {
            checkAndSetPointDistance(indexKey+1, nextPoint, missionEditInfo)
        }
    }
}


/**
 * 添加距离文本
 */
fun setDistanceText(indexKey:Int,waypointMapDTO: WaypointInfoDTO,missionEditInfo: MissionInfoDTO) {
    val map = MapUtils.getDjiMap()!!
    // 计算距离
    val prevPoint = missionEditInfo.waypointConfigList.getOrNull(indexKey-1)
    if (prevPoint != null) {
        waypointMapDTO.waypointMapDTO.mapPrevAddBtn?.let{ addBtn ->
            // 处理和前一个点的距离数据
            val toPrevDistance = GeoUtils.distanceMeterDouble(GeoLngLatDTO(waypointMapDTO.position.longitude,waypointMapDTO.position.latitude),
                GeoLngLatDTO(prevPoint.position.longitude,prevPoint.position.latitude), )
            if (waypointMapDTO.waypointMapDTO.mapDistanceText != null) {
                // 修改
                waypointMapDTO.waypointMapDTO.mapDistanceText?.let { distanceText ->
                    distanceText.setText("D ${DecimalFormat("#.#").format(toPrevDistance)}m")
                    distanceText.setPosition(addBtn.position)
                }
            } else {
                // 添加
                waypointMapDTO.waypointMapDTO.mapDistanceText =  map.addText(
                    DJITextOptions().text("D ${DecimalFormat("#.#").format(toPrevDistance)}m").fontSize(MAP_TEXT_SIZE_2)
                        .position(addBtn.position)
                        .anchor(DJITextOptions.ANCHOR_TOP)
                        .offset(listOf(0.0, -2.1))
                        .fontColor(android.graphics.Color.parseColor("#ff000000"))
                        .backgroundColor(android.graphics.Color.parseColor("#eeffffff")).zIndex(4f)
                )
            }
        }
    } else {
        // 如果前一个为空，则清除
        waypointMapDTO.waypointMapDTO.mapDistanceText?.remove()
    }
}

/**
 * 统一处理地图的状态变化
 */
fun handleMapChange(missionEditInfo: MissionInfoDTO) {
    // 航点为空不执行操作
    if (missionEditInfo.waypointConfigList.isEmpty()) {
        return
    }
    missionEditInfo.waypointConfigList.forEachIndexed {indexKey, onePoint ->
        // 航点高度显示
        checkAndSetHeightText(onePoint, missionEditInfo)
        checkAndSetPointDistance(indexKey,onePoint, missionEditInfo)
    }
}

@Composable
fun MapRightConfigComponent(panelVisible:Boolean,modifier: Modifier, missionEditInfo:MissionInfoDTO, mapInteractionState:Int,
                            currentPointIndex: Int?, changePointIndex:(index:Int) -> Unit, handleMapChange:() -> Unit,
                            changePanelVisible:(panelVisible:Boolean) -> Unit) {
    val waypointMissionVm = WaypointMissionVmLocal.current
    var offsetX by remember { mutableStateOf(0.dp) }
    val animatedOffsetX by animateDpAsState(targetValue = offsetX,animationSpec = tween(
        durationMillis = 300, // 动画持续时间
        easing = LinearOutSlowInEasing // 缓动函数
    ))
    var waypointSize by remember { mutableStateOf(0) }
    LaunchedEffect(mapInteractionState) {
        waypointSize = missionEditInfo.waypointConfigList.size
    }
    // 当前编辑的配置类型
    var currentTab by remember { mutableStateOf("home") }

    LaunchedEffect(panelVisible) {
        if (panelVisible) {
            offsetX = 0.dp
        } else {
            offsetX = 320.dp
        }
    }

    Box(modifier = modifier.width(320.dp).offset(x = animatedOffsetX).background(Color(0xff101510)).pointerInput(Unit){
        detectTapGestures {
            // 拦截box的手势、点击事件
        }
    }) {
        Image(
            painterResource(if(panelVisible) R.drawable.mission_ic_edit_panel_collapse_btn else R.drawable.mission_ic_edit_panel_expand_btn),
            contentDescription = "关闭隐藏", modifier = Modifier.align(Alignment.CenterStart).offset(x = -16.dp).clip(shape = RectangleShape).clickable {
                changePanelVisible(!panelVisible)
            })
        Row(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxHeight().width(40.dp), verticalArrangement = Arrangement.Top,
                horizontalAlignment = Alignment.CenterHorizontally
                ){
                Spacer(Modifier.height(20.dp))
                Image(
                    painterResource(if(currentTab == "home") R.drawable.ic_waypoint_tab_home else R.drawable.ic_waypoint_tab_home_unselect),
                    contentDescription="home",modifier =Modifier.size(32.dp).clickable {
                        currentTab = "home"
                    })
                Spacer(Modifier.height(20.dp))
                Image(painterResource(if(currentTab == "wayline") R.drawable.ic_waypoint_tab_line else R.drawable.ic_waypoint_tab_line_unselect),
                    contentDescription="wayline",modifier =Modifier.size(32.dp).clickable {
                        currentTab = "wayline"
                    })
                Spacer(Modifier.height(20.dp))
                Image(painter = painterResource(if(currentTab == "waypoint") R.drawable.ic_waypoint_tab_point else R.drawable.ic_waypoint_tab_point_unselect),
                    contentDescription="waypoint",modifier =Modifier.size(32.dp).clickable(enabled = waypointSize > 0) {
                        currentTab = "waypoint"
                    },
                    colorFilter = if(waypointSize <= 0) ColorFilter.tint(Color.Gray) else null
                    )
            }
            VerticalDivider(color = Color(0xff3c3736))
            Box(modifier = Modifier.fillMaxHeight().weight(1f).verticalScroll(rememberScrollState())) {
                // 不同配置项的内容
                when(currentTab) {
                    "home" -> {
                        MapRightConfigHomeComponent(missionEditInfo) {
                            // 回调：目前处理航点高度、航线距离的显示/隐藏
                            handleMapChange()
                        }
                    }
                    "wayline" -> {
                        MapRightConfigWaylineComponent(missionEditInfo) {
                            waypointMissionVm.changeWaypointEditChangeState()
                        }
                    }
                    "waypoint" -> {
                        if (waypointSize > 0) {
                            MapRightConfigWaypointComponent(missionEditInfo,mapInteractionState,{
                                waypointMissionVm.changeWaypointEditChangeState()
                            },currentPointIndex,changePointIndex)
                        }

                    }
                }
            }
        }
    }
}

@Composable
fun <T:Number> sliderNumberEditComponent(fieldTransValue:Float, range:ClosedFloatingPointRange<Float>,
                                         type:Class<T>,itemEnable:Boolean = true,handleFinished: (T) -> Unit) {
    var fieldValue by remember { mutableStateOf(1f) }
    var textFieldValue by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current

    var hasFocus by remember{ mutableStateOf<Boolean?>(null) }
    LaunchedEffect(fieldTransValue) {
        fieldValue = fieldTransValue
        textFieldValue = DecimalFormat("#.#").format(fieldTransValue)
    }

    Row(Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f).padding(4.dp, 0.dp)) {
            Slider(
                enabled = itemEnable,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(20.dp),
                value = fieldValue,
                valueRange = range,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White,
                    inactiveTrackColor = Color(android.graphics.Color.parseColor("#ff383838")),
                    disabledThumbColor = Color(0xff424441),
                    disabledActiveTrackColor = Color(0xff454845),
                    disabledInactiveTrackColor = Color(0xff454845),
                ),
                onValueChange = {
                    val roundedNumber: Number = when(type) {
                        Int::class.java -> BigDecimal(it.toDouble()).setScale(0, RoundingMode.HALF_UP).toInt()
                        Float::class.java -> BigDecimal(it.toDouble()).setScale(1, RoundingMode.HALF_UP).toFloat()
                        else -> BigDecimal(it.toDouble()).setScale(1, RoundingMode.HALF_UP).toFloat()
                    }
                    val roundValue = type.cast(roundedNumber)
                    fieldValue = roundValue.toFloat()
                    textFieldValue = DecimalFormat("#.#").format(fieldValue)
                    handleFinished(roundValue)
                }
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Text(DecimalFormat("#.#").format(range.start),color = if(itemEnable) Color.White else Color(0xff454845), fontSize = 12.sp)
                Text(DecimalFormat("#.#").format(range.endInclusive),color = if(itemEnable) Color.White else Color(0xff454845), fontSize = 12.sp)
            }
        }

        BasicTextField(modifier = Modifier.size(60.dp,20.dp).border(1.dp, Color.White, shape = RoundedCornerShape(4.dp))
            .wrapContentHeight(Alignment.CenterVertically)
            .onFocusChanged { focusState ->
                if (hasFocus == true && !focusState.isFocused) {
                    var newValueFloat = if(textFieldValue.isBlank()) 5f else textFieldValue.toFloat()
                    if (newValueFloat < range.start) {
                        newValueFloat = range.start
                    } else if (newValueFloat > range.endInclusive) {
                        newValueFloat = range.endInclusive
                    }
                    val roundedNumber: Number = when(type) {
                        Int::class.java -> BigDecimal(newValueFloat.toDouble()).setScale(0, RoundingMode.HALF_UP).toInt()
                        Float::class.java -> BigDecimal(newValueFloat.toDouble()).setScale(1, RoundingMode.HALF_UP).toFloat()
                        else -> BigDecimal(newValueFloat.toDouble()).setScale(1, RoundingMode.HALF_UP).toFloat()
                    }
                    val roundValue = type.cast(roundedNumber)
                    fieldValue = roundValue.toFloat()
                    textFieldValue = DecimalFormat("#.#").format(roundValue.toFloat())
                    handleFinished(roundValue)
                }
                hasFocus = focusState.isFocused
            },
            textStyle = TextStyle(
                color = Color(0xff139cff),
                lineHeight = 20.sp,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            ),
            cursorBrush = SolidColor(Color.White),
            maxLines = 1,
            value = textFieldValue, onValueChange = {
                textFieldValue = it
            },
            enabled = itemEnable,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done // 设置键盘的提交按钮为 Done
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    focusManager.clearFocus()
                }
            )
        )
    }
}

/**
 * select list
 */
@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
fun <T> ItemSelectComponent(sourceValue:T, options:MutableMap<T,String>, enable:Boolean = true,handleFinished: (T) -> Unit) {
    var currentSelect by remember { mutableStateOf(sourceValue) }

    LaunchedEffect(sourceValue) {
        currentSelect = sourceValue
    }
    /**
     * 下拉选项是否显示
     */
    var showSelectList by remember { mutableStateOf(false) }
    BoxWithConstraints(Modifier.height(28.dp).fillMaxWidth()) {
        val parentWidthDp = with(LocalDensity.current) {
            constraints.maxWidth.toDp()
        }
        Row(modifier = Modifier.fillMaxSize()
            .border(1.dp, if(enable) Color.White else Color(0xff434845), shape = RoundedCornerShape(4.dp)).padding(4.dp).clickable(enable) {
                showSelectList = true
            }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Box(){}
            Box() {
                Text(options.getOrDefault(currentSelect, ""), color = if(enable) Color.White else Color(0xff434845),fontSize = 12.sp,lineHeight = 18.sp)
            }
            Box() {
                Text(if (showSelectList) "▲" else "▼", color = if(enable) Color.White else Color(0xff434845), fontSize = 12.sp, lineHeight =  18.sp)
            }
        }
        if (showSelectList) {
            Popup(alignment = Alignment.TopStart, offset = with(LocalDensity.current){IntOffset(0, 28.dp.toPx().toInt())},properties = PopupProperties(focusable = true),
                onDismissRequest = {showSelectList = false}) {
                Column(Modifier.width(parentWidthDp)
                    .background(Color.Black, shape = RoundedCornerShape(4.dp))
                    .border(1.dp, Color(0xff003477), shape = RoundedCornerShape(4.dp))

                ) {
                    options.forEach{(k,v) ->
                        Row(Modifier.fillMaxWidth().padding(8.dp).clickable {
                            currentSelect = k
                            handleFinished(k)
                            showSelectList = false
                        }, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            Text("$v", color = if(k == currentSelect) Color.White else Color(0xffc2c2c2), fontSize = 12.sp)
                        }
                    }
                }

            }
        }
    }
}

@Composable
fun <T:Number> stepNumberEditComponent(fieldTransValue:String,range:ClosedFloatingPointRange<Float>?,
                                       type:Class<T>,enable:Boolean=true,handleFinished: (T) -> Unit) {

    var fieldValue by remember { mutableStateOf(fieldTransValue) }
    val focusManager = LocalFocusManager.current
    var hasFocus by remember{ mutableStateOf<Boolean?>(null) }
    LaunchedEffect(fieldTransValue) {
        fieldValue = fieldTransValue
    }

    fun handleFieldChange(newValue:String,changeValue:Float):T {
        var newValueObj = BigDecimal(100)
        if (!newValue.isBlank()) {
            newValueObj = BigDecimal(newValue).setScale(1, RoundingMode.HALF_UP)
        }
        newValueObj = newValueObj.plus(BigDecimal(changeValue.toDouble()))

        range?.let{
            if (newValueObj.compareTo(BigDecimal(range.start.toDouble())) < 0) {
                newValueObj = BigDecimal(range.start.toDouble())
            } else if (newValueObj > BigDecimal(range.endInclusive.toDouble())) {
                newValueObj = BigDecimal(range.endInclusive.toDouble())
            }
        }

        fieldValue = newValueObj.toString()
        val roundedNumber: Number = when(type) {
            Int::class.java -> newValueObj.toInt()
            Float::class.java -> newValueObj.toFloat()
            else -> newValueObj.toFloat()
        }
        return type.cast(roundedNumber)
    }

    Row(modifier = Modifier.height(30.dp).fillMaxWidth()
        .border(1.dp, Color.White, shape = RoundedCornerShape(4.dp))) {
        Text("-100", fontSize = 10.sp,color = Color(0xffb7b7b7),
            modifier = Modifier.fillMaxHeight().weight(1f).clickable(enable) {
                handleFinished(handleFieldChange(fieldValue, -100f))
            },
            textAlign = TextAlign.Center, lineHeight = 30.sp)
        VerticalDivider(color = Color.White)
        Text("-10", fontSize = 10.sp,color = Color(0xffb7b7b7),
            modifier = Modifier.fillMaxHeight().weight(1f).clickable(enable) {
                handleFinished(handleFieldChange(fieldValue, -10f))
            },
            textAlign = TextAlign.Center, lineHeight = 30.sp)
        VerticalDivider(color = Color.White)
        Text("-1", fontSize = 10.sp,color = Color(0xffb7b7b7),
            modifier = Modifier.fillMaxHeight().weight(1f).clickable(enable) {
                handleFinished(handleFieldChange(fieldValue, -1f))
            },
            textAlign = TextAlign.Center, lineHeight = 30.sp)
        VerticalDivider(color = Color.White)
        BasicTextField(modifier = Modifier.fillMaxHeight().weight(2f)
            .wrapContentHeight(Alignment.CenterVertically)
            .onFocusChanged { focusState ->
                if (hasFocus == true && !focusState.isFocused) {
                    handleFinished(handleFieldChange(fieldValue, 0f))
                }
                hasFocus = focusState.isFocused
            },
            enabled = enable,
            textStyle = TextStyle(
                color = Color(0xff139cff),
                lineHeight = 30.sp,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            ),
            cursorBrush = SolidColor(Color.White),
            maxLines = 1,
            value = fieldValue, onValueChange = {
                if (it.length <= 8) {
                    fieldValue = it
                }

            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done // 设置键盘的提交按钮为 Done
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    focusManager.clearFocus()
                }
            )
        )
        VerticalDivider(color = Color.White)
        Text("+1", fontSize = 10.sp,color = Color(0xffb7b7b7),
            modifier = Modifier.fillMaxHeight().weight(1f).clickable(enable) {
                handleFinished(handleFieldChange(fieldValue, 1f))
            },
            textAlign = TextAlign.Center, lineHeight = 30.sp)
        VerticalDivider(color = Color.White)
        Text("+10", fontSize = 10.sp,color = Color(0xffb7b7b7),
            modifier = Modifier.fillMaxHeight().weight(1f).clickable(enable) {
                handleFinished(handleFieldChange(fieldValue, 10f))
            },
            textAlign = TextAlign.Center, lineHeight = 30.sp)
        VerticalDivider(color = Color.White)
        Text("+100", fontSize = 10.sp,color = Color(0xffb7b7b7),
            modifier = Modifier.fillMaxHeight().weight(1f).clickable(enable) {
                handleFinished(handleFieldChange(fieldValue, 100f))
            },
            textAlign = TextAlign.Center, lineHeight = 30.sp)
    }
}

/**
 * 航线编辑信息
 */
@Composable
fun MapRightConfigWaylineComponent(missionEditInfo:MissionInfoDTO, changeCallBack:() -> Unit) {
    // 倾斜爬升到起飞点
    var rampUpToTakeOffPoint by remember { mutableStateOf(false) }
    val context = LocalContext.current

    LaunchedEffect(Unit) {
//        safeTakeOffAlt = missionEditInfo.safeTakeOffAlt.toString()

        rampUpToTakeOffPoint = missionEditInfo.rampUpToTakeOffPoint

//        relativeToTakeOffPointHeight =missionEditInfo.relativeToTakeOffPointHeight.toString()
//
//        egm96Height = missionEditInfo.egm96Height.toString()
    }
    Column() {
        ConfigItemColumn({
            Box(Modifier.padding(0.dp, 4.dp)) {
                Text(
                    context.getString(R.string.wpSafeTakeOffHeight),
                    color = Color.White,
                    fontSize = 14.sp
                )
            }
        }, {}) {
            stepNumberEditComponent(missionEditInfo.safeTakeOffAlt.toString(),2f..1500f, Int::class.java){ newValue ->
                missionEditInfo.safeTakeOffAlt = newValue
            }
            Text("(2~1500m)", color = Color(0xff9ba09a),fontSize = 12.sp)
        }

        ConfigItemRow({
            Box(Modifier.padding(0.dp, 4.dp)) {
                Text(
                    context.getString(R.string.wpClimbToStartPoint),
                    color = Color.White,
                    fontSize = 14.sp
                )
            }
        }, {}) {
            Switch(
                modifier = Modifier.height(30.dp),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = Color(android.graphics.Color.parseColor("#ff19a0fd"))
                ),
                checked = rampUpToTakeOffPoint, onCheckedChange = {
                    rampUpToTakeOffPoint = it
                    missionEditInfo.rampUpToTakeOffPoint = it
                    changeCallBack()
                })
        }

        ConfigItemColumn({
            Box(Modifier.padding(0.dp, 4.dp)) {
                Text(
                    "${context.getString(R.string.wpSpeed)}(m/s)",
                    color = Color.White,
                    fontSize = 14.sp
                )
            }
        }, {}) {
            sliderNumberEditComponent(missionEditInfo.missionSpeed, 1f..15f, Int::class.java) { newValue ->
                missionEditInfo.missionSpeed = newValue.toFloat()
                changeCallBack()
            }

        }

        ConfigItemColumn({
            Box(Modifier.padding(0.dp, 4.dp)) {
                Text(
                    if(missionEditInfo.missionHeightMode == WaylineAltitudeMode.EGM96) context.getString(R.string.wpHeightModeEgm96) else context.getString(R.string.wpHeightModeRelativeShort) ,
                    color = Color.White,
                    fontSize = 14.sp
                )
            }
        }, {}) {
            if (missionEditInfo.missionHeightMode == WaylineAltitudeMode.EGM96) {
                stepNumberEditComponent(missionEditInfo.egm96Height.toString(), null, Float::class.java){ newValue ->
                    missionEditInfo.egm96Height = newValue
                    // 触发地图信息变化(航点高度/航线长度)
                    handleMapChange(missionEditInfo)
                    changeCallBack()
                }
            } else {
                stepNumberEditComponent(missionEditInfo.relativeToTakeOffPointHeight.toString(), -1500f..1500f, Float::class.java){ newValue ->
                    missionEditInfo.relativeToTakeOffPointHeight = newValue
                    // 触发地图信息变化(航点高度/航线长度)
                    handleMapChange(missionEditInfo)
                    changeCallBack()
                }
                Text("(-1500~1500m)", color = Color(0xff9ba09a),fontSize = 12.sp)
            }

        }
        ConfigItemColumn({
            Box(Modifier.padding(0.dp, 4.dp)) {
                Text(context.getString(R.string.wpWaypointHeadingMode), color = Color.White, fontSize = 14.sp)
            }
        }, {}) {
            ItemSelectComponent(missionEditInfo.waypointHeadingMode, mutableMapOf(
                WaylineWaypointYawMode.FOLLOW_WAYLINE to context.getString(R.string.wpWaypointHeadingModeFollow),
                WaylineWaypointYawMode.MANUALLY to context.getString(R.string.wpWaypointHeadingManually),
                WaylineWaypointYawMode.FIXED to context.getString(R.string.wpWaypointHeadingFixed)
            )
            ){ newValue ->
                missionEditInfo.waypointHeadingMode = newValue
            }
        }
        ConfigItemColumn({
            Box(Modifier.padding(0.dp, 4.dp)) {
                Text(context.getString(R.string.wpGimbalPitchMode), color = Color.White, fontSize = 14.sp)
            }
        }, {}) {
            ItemSelectComponent(missionEditInfo.gimbalPitchMode, mutableMapOf(
                WaylineWaypointPitchMode.MANUALLY to context.getString(R.string.wpGimbalPitchModeManually),
                WaylineWaypointPitchMode.USE_POINT_SETTING to context.getString(R.string.wpGimbalPitchModeUsePoint),
            )
            ){ newValue ->
                missionEditInfo.gimbalPitchMode = newValue
            }
        }
        ConfigItemColumn({
            Box(Modifier.padding(0.dp, 4.dp)) {
                Text(context.getString(R.string.wpWaypointTurnMode), color = Color.White, fontSize = 14.sp)
            }
        }, {}) {
            ItemSelectComponent(missionEditInfo.waypointTurnMode, mutableMapOf(
                WaylineWaypointTurnMode.COORDINATE_TURN to context.getString(R.string.wpWaypointTurnModeTurn),
                WaylineWaypointTurnMode.TO_POINT_AND_STOP_WITH_DISCONTINUITY_CURVATURE to context.getString(R.string.wpWaypointTurnStopModeDiscontinuity),
                WaylineWaypointTurnMode.TO_POINT_AND_STOP_WITH_CONTINUITY_CURVATURE to context.getString(R.string.wpWaypointTurnModeStopContinuity),
                WaylineWaypointTurnMode.TO_POINT_AND_PASS_WITH_CONTINUITY_CURVATURE to context.getString(R.string.wpWaypointTurnModePassContinuity),
            )
            ){ newValue ->
                missionEditInfo.waypointTurnMode = newValue
                changeCallBack()
            }
        }
        ConfigItemColumn({
            Box(Modifier.padding(0.dp, 4.dp)) {
                Text(context.getString(R.string.wpFinishAction), color = Color.White, fontSize = 14.sp)
            }
        }, {}) {
            ItemSelectComponent(missionEditInfo.finishAction, mutableMapOf(
                WaylineFinishedAction.NO_ACTION to context.getString(R.string.wpFinishActionExist),
                WaylineFinishedAction.GO_HOME to context.getString(R.string.wpFinishActionGoHome),
                WaylineFinishedAction.AUTO_LAND to context.getString(R.string.wpFinishActionLand),
                WaylineFinishedAction.GOTO_FIRST_WAYPOINT to context.getString(R.string.wpFinishActionHover),
            )
            ){ newValue ->
                missionEditInfo.finishAction = newValue
            }
        }
        ConfigItemColumn({
            Box(Modifier.padding(0.dp, 4.dp)) {
                Text("${context.getString(R.string.wpTakeOffSpeed)}(m/s)", color = Color.White, fontSize = 14.sp)
            }
        }, {}) {
            sliderNumberEditComponent(missionEditInfo.takeOffSpeed, 1f..15f, Int::class.java) { newValue ->
                missionEditInfo.takeOffSpeed = newValue.toFloat()
            }
        }
    }


}

/**
 * 航点编辑信息
 */
@Composable
fun MapRightConfigWaypointComponent(missionEditInfo:MissionInfoDTO, mapInteractionState:Int,
                                    changeCallBack:() -> Unit,currentPointIndex: Int?,
                                    changePointIndex:(index:Int) -> Unit) {
    var currentPoint by remember{ mutableStateOf<WaypointInfoDTO?>(null) }

    val context = LocalContext.current
    LaunchedEffect(currentPointIndex,mapInteractionState) {
        currentPoint = currentPointIndex?.let { missionEditInfo.waypointConfigList.getOrNull(it) }

    }
    if (currentPoint == null) {
        return
    }
    Column() {
        ConfigItemColumn({}) {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                Image(painterResource(dji.v5.ux.R.drawable.uxsdk_arrow_left), contentDescription = "前一个",
                    modifier = Modifier.clickable {
                        var newPointIndex = currentPointIndex!! -1
                        if (newPointIndex < 0) {
                            newPointIndex = missionEditInfo.waypointConfigList.size - 1
                        }
                        changePointIndex(newPointIndex)
                })
                Text("${context.getString(R.string.wpPointText)}${currentPointIndex!! + 1}", color = Color.White)
                Image(painterResource(dji.v5.ux.R.drawable.uxsdk_arrow_next), contentDescription = "下一个",modifier = Modifier.clickable {
                    var newPointIndex = currentPointIndex +1
                    if (newPointIndex >= missionEditInfo.waypointConfigList.size) {
                        newPointIndex = 0
                    }
                    changePointIndex(newPointIndex)
                })
            }
        }

        ConfigItemColumnWithSpeed(currentPoint!!,missionEditInfo,"${context.getString(R.string.wpSpeed)}(m/s)",changeCallBack)

        ConfigItemColumnWithHeight(currentPoint!!,missionEditInfo, if(missionEditInfo.missionHeightMode == WaylineAltitudeMode.EGM96) context.getString(R.string.wpHeightModeEgm96) else context.getString(R.string.wpHeightModeRelativeShort),changeCallBack)

        ConfigItemColumnWithHeadMode(currentPoint!!,missionEditInfo,"${context.getString(R.string.wpWaypointHeadingMode)}(°)")

        // 飞行器旋转方向
        ConfigItemColumn({
            Box(Modifier.padding(0.dp, 4.dp)) {
                Text(context.getString(R.string.wpAircraftRotation), color = Color.White, fontSize = 14.sp)
            }
        }, {}) {
            ItemSelectComponent(currentPoint!!.headingPathMode, mutableMapOf(
                WaylineWaypointYawPathMode.CLOCKWISE to context.getString(R.string.wpAircraftRotationClockwise),
                WaylineWaypointYawPathMode.COUNTER_CLOCKWISE to context.getString(R.string.wpAircraftRotationCounterClockwise),
                WaylineWaypointYawPathMode.FOLLOW_BAD_ARC to context.getString(R.string.wpAircraftRotationAuto),
            )
            ){ newValue ->
                currentPoint!!.headingPathMode = newValue
            }
        }

        ConfigItemColumnWithTurnMode(currentPoint!!,missionEditInfo,context.getString(R.string.wpWaypointTurnMode),changeCallBack)

        ConfigItemColumn({
            Box(Modifier.padding(0.dp, 4.dp)) {
                Text("${context.getString(R.string.wpGimbalPitchAngle)}(°)", color = Color.White, fontSize = 14.sp)
            }
        }, {}) {
            sliderNumberEditComponent(currentPoint!!.gimbalPitchAngle, -120f..30f,
                Int::class.java,
                missionEditInfo.gimbalPitchMode == WaylineWaypointPitchMode.USE_POINT_SETTING) { newValue ->
                currentPoint!!.gimbalPitchAngle = newValue.toFloat()
            }
        }

        val enableAction = false
        ConfigItemColumn({
            Box(Modifier.padding(0.dp, 4.dp)) {
                Text(context.getString(R.string.wpWaypointAction), color = Color.White, fontSize = 14.sp)
            }
        }, {}) {
            Row(modifier = Modifier.fillMaxSize()
                .border(1.dp, if(enableAction) Color.White else Color(0xff434845), shape = RoundedCornerShape(4.dp)).padding(4.dp).clickable(enableAction) {

                }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Icon(painterResource(R.drawable.ic_icon_add), tint = if(enableAction) Color.White else Color(0xff434845), contentDescription = "添加动作")
                Text(context.getString(R.string.wpWaypointActionAdd), color = if(enableAction) Color(0xff139cff) else Color(0xff434845),fontSize = 12.sp,lineHeight = 18.sp)
            }
        }
        ConfigItemColumn({
            Box(Modifier.padding(0.dp, 4.dp)) {
                Text(context.getString(R.string.wpWaypointPosition), color = Color.White, fontSize = 14.sp)
            }
        }, {}) {
            Text("${String.format(Locale.getDefault(),"%.7f",currentPoint!!.position.longitude)},${String.format(Locale.getDefault(),"%.7f",currentPoint!!.position.latitude)}",
                fontSize = 12.sp,lineHeight = 18.sp, color = Color(0xff139cff))
        }
    }
}
@Composable
fun ConfigItemColumnWithTurnMode(currentPoint:WaypointInfoDTO,missionEditInfo: MissionInfoDTO,label:String,changeCallBack:() -> Unit) {
    var followState by remember{ mutableStateOf(true) }
    val context = LocalContext.current
    var turnMode by remember { mutableStateOf(currentPoint.turnMode) }
    LaunchedEffect(currentPoint) {
        followState = currentPoint.turnModeFollow ?: false
        if (followState == true) {
            turnMode = missionEditInfo.waypointTurnMode
            currentPoint.turnMode = missionEditInfo.waypointTurnMode
        } else {
            turnMode = currentPoint.turnMode
        }
    }
    ConfigItemColumn({
        Row(Modifier.fillMaxWidth().height(30.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                color = Color.White,
                fontSize = 14.sp,
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(followState, onCheckedChange = {
                    followState = it
                    currentPoint.turnModeFollow = it
                    if (it) {
                        turnMode = missionEditInfo.waypointTurnMode
                        currentPoint.turnMode = missionEditInfo.waypointTurnMode
                    }
                    changeCallBack()
                })
                Text(context.getString(R.string.wpFollowWayline),color = Color.White,
                    fontSize = 14.sp)
            }
        }
    }, {}) {
        ItemSelectComponent(turnMode, mutableMapOf(
            WaylineWaypointTurnMode.COORDINATE_TURN to context.getString(R.string.wpWaypointTurnModeTurn),
            WaylineWaypointTurnMode.TO_POINT_AND_STOP_WITH_DISCONTINUITY_CURVATURE to context.getString(R.string.wpWaypointTurnStopModeDiscontinuity),
            WaylineWaypointTurnMode.TO_POINT_AND_STOP_WITH_CONTINUITY_CURVATURE to context.getString(R.string.wpWaypointTurnModeStopContinuity),
            WaylineWaypointTurnMode.TO_POINT_AND_PASS_WITH_CONTINUITY_CURVATURE to context.getString(R.string.wpWaypointTurnModePassContinuity),
        ),!followState
        ){ newValue ->
            turnMode = newValue
            currentPoint.turnMode = newValue
            changeCallBack()
        }
    }

}

@Composable
fun ConfigItemColumnWithHeadMode(currentPoint:WaypointInfoDTO,missionEditInfo: MissionInfoDTO,label:String) {
    var followState by remember{ mutableStateOf(true) }

    var headingMode by remember { mutableStateOf(currentPoint.headingMode) }

    var headingAngle by remember { mutableFloatStateOf(currentPoint.headingAngle) }
    val context = LocalContext.current
    LaunchedEffect(currentPoint) {
        followState = currentPoint.headingModeFollow
        if (followState) {
            headingMode = missionEditInfo.waypointHeadingMode
            currentPoint.headingMode = missionEditInfo.waypointHeadingMode
        } else {
            headingMode = currentPoint.headingMode
        }
        headingAngle = currentPoint.headingAngle

    }
    ConfigItemColumn({
        Row(Modifier.fillMaxWidth().height(30.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                color = Color.White,
                fontSize = 14.sp,
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(followState, onCheckedChange = {
                    followState = it
                    currentPoint.headingModeFollow = it
                    if (it) {
                        headingMode = missionEditInfo.waypointHeadingMode
                        currentPoint.headingMode = missionEditInfo.waypointHeadingMode
                    }
                })
                Text(context.getString(R.string.wpFollowWayline),color = Color.White,
                    fontSize = 14.sp)
            }
        }
    }, {}) {
        ItemSelectComponent(headingMode, mutableMapOf(
            WaylineWaypointYawMode.FOLLOW_WAYLINE to context.getString(R.string.wpWaypointHeadingModeFollow),
            WaylineWaypointYawMode.MANUALLY to context.getString(R.string.wpWaypointHeadingManually),
            WaylineWaypointYawMode.FIXED to context.getString(R.string.wpWaypointHeadingFixed),
            WaylineWaypointYawMode.SMOOTH_TRANSITION to context.getString(R.string.wpWaypointHeadingSmooth)
        ), !followState
        ){ newValue ->
            headingMode = newValue
            currentPoint.headingMode = newValue
        }

        // 如果是自定义，则显示偏航角的度数
        if (headingMode == WaylineWaypointYawMode.SMOOTH_TRANSITION) {
            Spacer(Modifier.height(6.dp))
            sliderNumberEditComponent(headingAngle, -180f..180f, Int::class.java, !followState) { newValue ->
                currentPoint.headingAngle = newValue.toFloat()
                headingAngle =newValue.toFloat()
            }
        }
    }
}

@Composable
fun ConfigItemColumnWithHeight(currentPoint:WaypointInfoDTO,missionEditInfo: MissionInfoDTO,label:String,changeCallBack:() -> Unit) {
    var followState by remember{ mutableStateOf(true) }

    var egm96Height by remember { mutableStateOf(currentPoint.egm96Height.toString()) }

    var relativeToTakeOffPointHeight by remember { mutableStateOf(currentPoint.relativeToTakeOffPointHeight.toString()) }
    val context = LocalContext.current
    LaunchedEffect(currentPoint) {
        followState = currentPoint.heightModeFollow
        if (followState) {
            egm96Height = missionEditInfo.egm96Height.toString()
            relativeToTakeOffPointHeight = missionEditInfo.relativeToTakeOffPointHeight.toString()
        } else {
            egm96Height = currentPoint.egm96Height.toString()
            relativeToTakeOffPointHeight = currentPoint.relativeToTakeOffPointHeight.toString()
        }

    }
    ConfigItemColumn({
        Row(Modifier.fillMaxWidth().height(30.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                color = Color.White,
                fontSize = 14.sp,
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(followState, onCheckedChange = {
                    followState = it
                    currentPoint.heightModeFollow = it
                    if (it) {
                        if (missionEditInfo.missionHeightMode == WaylineAltitudeMode.EGM96) {
                            egm96Height = missionEditInfo.egm96Height.toString()
                            currentPoint.egm96Height = missionEditInfo.egm96Height
                        } else {
                            relativeToTakeOffPointHeight = missionEditInfo.relativeToTakeOffPointHeight.toString()
                            currentPoint.relativeToTakeOffPointHeight = missionEditInfo.relativeToTakeOffPointHeight
                        }
                        checkAndSetHeightText(currentPoint,missionEditInfo)
                    }
                    changeCallBack()
                })
                Text(context.getString(R.string.wpFollowWayline),color = Color.White,
                    fontSize = 14.sp)
            }
        }
    }, {}) {
        if (missionEditInfo.missionHeightMode == WaylineAltitudeMode.EGM96) {
            stepNumberEditComponent(egm96Height, null, Float::class.java,!followState){ newValue ->
                currentPoint.egm96Height = newValue
                egm96Height = newValue.toString()
                checkAndSetHeightText(currentPoint,missionEditInfo)
                changeCallBack()
            }
        } else {
            stepNumberEditComponent(relativeToTakeOffPointHeight, -1500f..1500f, Float::class.java,!followState){ newValue ->
                currentPoint.relativeToTakeOffPointHeight = newValue
                relativeToTakeOffPointHeight = newValue.toString()
                checkAndSetHeightText(currentPoint,missionEditInfo)
                changeCallBack()
            }
            Text("(-1500~1500m)", color = Color(0xff9ba09a),fontSize = 12.sp)
        }

    }
}

@Composable
fun ConfigItemColumnWithSpeed(currentPoint:WaypointInfoDTO,missionEditInfo: MissionInfoDTO,label:String,changeCallBack:() -> Unit) {
    var itemFollowWayline by remember{ mutableStateOf(true) }
    var currentSpeed by remember { mutableStateOf(currentPoint.speed) }
    val context = LocalContext.current
    LaunchedEffect(currentPoint) {
        itemFollowWayline = currentPoint.speedFollow
        if (itemFollowWayline) {
            currentSpeed = missionEditInfo.missionSpeed
            currentPoint.speed = missionEditInfo.missionSpeed
        } else {
            currentSpeed = currentPoint.speed
        }

    }

    ConfigItemColumn({
        Row(Modifier.fillMaxWidth().height(30.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                color = Color.White,
                fontSize = 14.sp,
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(itemFollowWayline, onCheckedChange = {
                    itemFollowWayline = it
                    currentPoint.speedFollow = it
                    if (it) {
                        // 跟随航线速度，修改对应值
                        currentSpeed = missionEditInfo.missionSpeed
                        currentPoint.speed = missionEditInfo.missionSpeed
                    }
                    changeCallBack()
                })
                Text(context.getString(R.string.wpFollowWayline),color = Color.White,
                    fontSize = 14.sp)
            }
        }
    }, {}) {
        sliderNumberEditComponent(currentSpeed, 1f..15f, Int::class.java, !itemFollowWayline) { newValue ->
            currentPoint.speed = newValue.toFloat()
            currentSpeed =newValue.toFloat()
            changeCallBack()
        }

    }
}

/**
 * 航线基础信息
 */
@Composable
fun MapRightConfigHomeComponent(missionEditInfo:MissionInfoDTO, changeCallBack:() -> Unit) {

    var missionName by remember { mutableStateOf("") }

    val context = LocalContext.current

    var job:Job? = null
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val mainVm = MainVmLocal.current

    val systemLanguage by mainVm.systemLanguage.observeAsState()

    // 高度模式
    var heightMode by remember { mutableStateOf<WaylineAltitudeMode?>(null) }

    // 是否显示航点高度
    var showPointHeight by remember { mutableStateOf(true) }
    // 是否显示航线距离（水平距离）
    var showWaylineDistance by remember { mutableStateOf(true) }

    val waypointMissionVm = WaypointMissionVmLocal.current

    LaunchedEffect(Unit) {
        missionName = missionEditInfo.missionName

        heightMode = missionEditInfo.missionHeightMode

        showPointHeight = missionEditInfo.showWaypointHeight

        showWaylineDistance = missionEditInfo.showWaylineDistance
    }

    LaunchedEffect(heightMode) {
        heightMode?.let{
            if (heightMode != missionEditInfo.missionHeightMode) {
                missionEditInfo.missionHeightMode = it
                handleMapChange(missionEditInfo)
                waypointMissionVm.changeWaypointEditChangeState()
            }
        }

    }

    Column() {
        ConfigItemColumn({
            Box(Modifier.padding(0.dp,4.dp)) {
                Text(missionEditInfo.missionType.getLabelTransLate(systemLanguage), color = Color.White, fontSize = 14.sp)
            }
                         }, {}) {
           BasicTextField(modifier = Modifier.height(28.dp).fillMaxWidth()
               .border(1.dp, Color.White, shape = RoundedCornerShape(4.dp)).padding(4.dp),
               textStyle = TextStyle(color = Color(0xff139cff), lineHeight = 18.sp, fontSize = 12.sp),
               cursorBrush = SolidColor(Color.White),
                       maxLines = 1,
               value = missionName, onValueChange = {
                   missionName = it
                   job?.cancel()
                   job = scope.launch{
                       delay(800)
                       missionEditInfo.missionName = it
                   }
           },keyboardOptions = KeyboardOptions(
                   imeAction = ImeAction.Done // 设置键盘的提交按钮为 Done
               ),
               keyboardActions = KeyboardActions(
                   onDone = {
                       // 提交动作的逻辑
                       job?.cancel() // 确保之前的保存任务已取消
                       job = scope.launch {
                           missionEditInfo.missionName = missionName
                           // 其他保存操作
                           focusManager.clearFocus()
                       }
                   }
               )
               )
        }
        // 高度模式
        ConfigItemColumn({
            Box(Modifier.padding(0.dp,4.dp)) {
                Text(context.getString(R.string.wpHeightMode), color = Color.White, fontSize = 14.sp)
            }
        }, {}) {
            Box(modifier = Modifier.height(28.dp).fillMaxWidth()
                .border(1.dp, Color.White, shape = RoundedCornerShape(4.dp)).padding(4.dp).clickable {
                    when(heightMode) {
                        WaylineAltitudeMode.RELATIVE_TO_START_POINT -> {
                            heightMode = WaylineAltitudeMode.EGM96
                        }
                        WaylineAltitudeMode.EGM96 -> {
                            heightMode = WaylineAltitudeMode.RELATIVE_TO_START_POINT
                        }
                        else -> {
                            heightMode = WaylineAltitudeMode.RELATIVE_TO_START_POINT
                        }
                    }

                },
                contentAlignment = Alignment.Center) {
                Text(when(heightMode) {
                    WaylineAltitudeMode.RELATIVE_TO_START_POINT -> context.getString(R.string.wpHeightModeRelative)
                    WaylineAltitudeMode.EGM96 -> context.getString(R.string.wpHeightModeEgm96)
                    else -> ""
                }, color = Color.White,fontSize = 12.sp,lineHeight = 18.sp)
            }
            Text(when(heightMode) {
                WaylineAltitudeMode.RELATIVE_TO_START_POINT -> context.getString(R.string.wpHeightModeRelativeDesc)
                WaylineAltitudeMode.EGM96 -> context.getString(R.string.wpHeightModeEgm96Desc)
                else -> ""
            }, color = Color(0xff9ba09a),fontSize = 12.sp)
        }

        ConfigItemRow({
            Box(Modifier.padding(0.dp, 4.dp)) {
                Text(
                    context.getString(R.string.wpShowWaypointHeight),
                    color = Color.White,
                    fontSize = 14.sp
                )
            }
        }, {}) {
            Switch(
                modifier = Modifier.height(30.dp),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = Color(android.graphics.Color.parseColor("#ff19a0fd"))
                ),
                checked = showPointHeight, onCheckedChange = {
                    showPointHeight = it
                    missionEditInfo.showWaypointHeight = it
                    changeCallBack()
                })
        }

        ConfigItemRow({
            Box(Modifier.padding(0.dp, 4.dp)) {
                Text(
                    context.getString(R.string.wpShowWaypointDistance),
                    color = Color.White,
                    fontSize = 14.sp
                )
            }
        }, {}) {
            Switch(
                modifier = Modifier.height(30.dp),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = Color(android.graphics.Color.parseColor("#ff19a0fd"))
                ),
                checked = showWaylineDistance, onCheckedChange = {
                    showWaylineDistance = it
                    missionEditInfo.showWaylineDistance = it
                    changeCallBack()
                })
        }
    }
}

/**
 * 航线-操作组件
 */
@Composable
fun MapOperationItems(modifier:Modifier,handlePointDelete:() -> Unit) {
    Column(modifier = modifier) {
        Icon(painterResource(R.drawable.mission_ic_waypoint_delete),
            contentDescription = "delete", tint = Color.DarkGray,
            modifier = Modifier.size(38.dp)
                .background(Color.White, shape = RoundedCornerShape(8.dp)).padding(8.dp).clickable {
                    handlePointDelete()
                })
    }
}

/**
 * 地图-系统操作组件
 */
@Composable
fun MapSysOperationItems(modifier:Modifier, currentPointIndex: Int?,missionEditInfo:MissionInfoDTO) {
    val navController = NavControllerAmbient.current;

    val waypointMissionVm = WaypointMissionVmLocal.current;
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var waypointImporting by remember{ mutableStateOf(false) }
    Row(modifier = modifier) {
        Icon(painterResource(R.drawable.ic_back),
            contentDescription = "返回", tint = Color.DarkGray,
            modifier = Modifier.size(38.dp)
                .background(Color.White, shape = RoundedCornerShape(8.dp)).padding(4.dp).clickable {
                    navController.popBackStack()
                })
        Spacer(Modifier.width(10.dp))
        Row(modifier = Modifier.height(40.dp).background(Color.White, shape = RoundedCornerShape(8.dp)).padding(6.dp, 2.dp)
            .clickable {
                // 处理航线保存
                scope.launch{
                    if (waypointImporting) {
                        return@launch
                    }
                    waypointImporting = true
                    val result = withContext(Dispatchers.IO){
                        handleMissionSave(context,waypointMissionVm,missionEditInfo)
                    }
                    if (result.isSuccess) {

                        ViewUtil.showToast(context, if (missionEditInfo.waylineId.isNullOrBlank()) context.getString(R.string.wpWaypointAddSuccess) else context.getString(R.string.wpWaypointEditSuccess))
                        navController.popBackStack()
                    } else {
                        ViewUtil.showToast(context, result.errorMsg)
                    }
                    AppLog.i("importWayline", result.toString())
                    waypointImporting = false
                }

            },
            verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_save), contentDescription = "保存", tint = Color.White,
                modifier = Modifier.size(24.dp).background(Color.DarkGray, shape = RoundedCornerShape(20.dp)).padding(4.dp))

            Column(modifier = Modifier.padding(start = 6.dp), verticalArrangement = Arrangement.SpaceBetween) {
//                航线编辑类型： 航点飞行、 面状航线
                Text(context.getString(R.string.wpPointRoute), fontSize = 10.sp, color = Color.DarkGray.copy(0.9f),
                    modifier = Modifier.height(18.dp).padding(0.dp), lineHeight = 10.sp)
                Text("${context.getString(R.string.wpPointText)}${currentPointIndex?.let{it+1} ?: 0}", fontSize = 8.sp,color = Color.DarkGray,
                    modifier = Modifier.height(18.dp).padding(0.dp), lineHeight = 10.sp)
            }
        }
    }
}

/**
 * 处理航点航线-航点添加逻辑
 */
fun handleMapClickForWaypoint(point:DJILatLng, missionEditInfo: MissionInfoDTO,
                              handleFinished:(currentPointIndex:Int) -> Unit
                              ) {
    val map = MapUtils.getDjiMap() ?: return
    val context = MapUtils.getContext()
    val waypointList = missionEditInfo.waypointConfigList

    // 获得前一个航点
    val prevPoint = waypointList.lastOrNull()
    if (prevPoint == null) {
        waypointList.add(addPointMap(0, point, missionEditInfo = missionEditInfo))
        handleFinished(0)
    } else {
        // 当前航点数量
        val currentWaypointNum = waypointList.size
        // 处理航点增加、航线、等元素
        val waypointEditDTO = addPointMap(currentWaypointNum, point, missionEditInfo = missionEditInfo)

        // 添加航点添加按钮（计算两个航点的中心点）
        val addBtnPosition = computeCenterPoint(prevPoint.position, point)
        val addBtn = map.addMarker(DJIMarkerOptions().position(
            addBtnPosition)
            .icon(
                DJIBitmapDescriptorFactory.fromBitmap(
                    ViewUtil.getBitmapFromVectorDrawable(
//                        ContextCompat.getDrawable(context, R.drawable.mission_edit_waypoint_selected)!!)))
                        ContextCompat.getDrawable(context, R.drawable.mission_edit_waypoint_adder)!!)))

//                ContextCompat.getDrawable(context, R.drawable.mission_edit_waypoint_adder)!!, 64,64)))
            .title("addpoint_$currentWaypointNum")
            .anchor(0.5f, 0.5f).draggable(true)
            .zIndex(2)
            .draggable(true)
            .visible(true))
        // 添加航线(两条，一条上一个点到addBtn ,第二条addBtn 到第二个点)
        val polyLineResult0 = map.addPolyline(
            DJIPolylineOptions().zIndex(1f).addAll(
                mutableListOf(
                    DJILatLng(prevPoint.position.latitude, prevPoint.position.longitude),
                    addBtnPosition
                )
            ).width(10f).color(android.graphics.Color.parseColor("#ff11ea8d"))
        )
        val polyLineResult1 = map.addPolyline(
            DJIPolylineOptions().zIndex(1f).addAll(
                mutableListOf(
                    addBtnPosition,
                    DJILatLng(point.latitude, point.longitude)
                )
            ).width(10f).color(android.graphics.Color.parseColor("#ff11ea8d"))
        )
        waypointEditDTO.waypointMapDTO.mapPrevAddBtn = addBtn
        waypointEditDTO.waypointMapDTO.mapPrevLine0 = polyLineResult0
        waypointEditDTO.waypointMapDTO.mapPrevLine1 = polyLineResult1
        // 航点对应的地图元素, line = line_indexFirst_indexSecond, point = point_index, addPoint = point_indexFirst_indexSecond
        waypointList.add(waypointEditDTO)
        handleFinished(currentWaypointNum)
    }
}

/**
 * 计算两个点的中心点
 */
fun computeCenterPoint(prevPoint:DJILatLng, nextPoint:DJILatLng):DJILatLng {
    return DJILatLng((prevPoint.latitude+nextPoint.latitude)/2, (prevPoint.longitude+nextPoint.longitude)/2)
}

/**
 * 处理地图标记拖动事件
 */
fun handleMarkerDrag(djiMarker: DJIMarker,missionEditInfo: MissionInfoDTO) {
    // 只处理mapbox对象
    // 获得对象的key
    val titleKeyStr = djiMarker.title
    if (titleKeyStr.isNullOrBlank()) {
        return
    }
    val markerPosition = DJILatLng(djiMarker.position.latitude, djiMarker.position.longitude)

    val titleKeyAr = titleKeyStr.split("_")
    // 解析titleKey
    if (titleKeyStr.startsWith("addpoint")) {
        // 添加按钮的拖动
        val currentIndexKey = titleKeyAr[1].toInt()
        missionEditInfo.waypointConfigList.getOrNull(currentIndexKey)?.let{ onePoint ->
//            onePoint.position = markerPosition
            onePoint.waypointMapDTO.mapPrevLine0?.let{ line0 ->
                val line0StartPosition = DJILatLng(line0.points.get(0).latitude, line0.points.get(0).longitude)
                line0.points = listOf(line0StartPosition, markerPosition)
            }
            onePoint.waypointMapDTO.mapPrevLine1?.let{ line1 ->
                val line1StartPosition = DJILatLng(line1.points.get(1).latitude, line1.points.get(1).longitude)
                line1.points = listOf(markerPosition,line1StartPosition)
            }
            onePoint.waypointMapDTO.mapDistanceText?.let{ distanceText ->
                distanceText.setPosition(markerPosition)
            }
        }
    } else if(titleKeyStr.startsWith("point")) {
        val currentIndexKey = titleKeyAr[1].toInt()


        missionEditInfo.waypointConfigList.getOrNull(currentIndexKey)?.let{ onePoint ->
            updatePointMap(currentIndexKey, missionEditInfo, 3, markerPosition)
            onePoint.position = markerPosition
            // 获得前一个点的对象
            missionEditInfo.waypointConfigList.getOrNull(currentIndexKey-1)?.let { prevPoint ->
                val prevPosition = DJILatLng(prevPoint.position.latitude, prevPoint.position.longitude)

                updatePointMap(currentIndexKey-1, missionEditInfo, 3)
                val addBtnPosition = computeCenterPoint(prevPosition, markerPosition)
                onePoint.waypointMapDTO.mapPrevAddBtn?.let{ addBtn ->
                    addBtn.position = addBtnPosition
                }
                onePoint.waypointMapDTO.mapPrevLine0?.let{ line0 ->
                    val line0StartPosition = DJILatLng(line0.points.get(0).latitude, line0.points.get(0).longitude)
                    line0.points = listOf(line0StartPosition, addBtnPosition)
                }
                onePoint.waypointMapDTO.mapPrevLine1?.let{ line1 ->
                    line1.points = listOf(addBtnPosition,markerPosition)
                }
            }
            missionEditInfo.waypointConfigList.getOrNull(currentIndexKey+1)?.let{ nextPoint ->
                val addBtnPosition = computeCenterPoint(onePoint.position, nextPoint.position)
                nextPoint.waypointMapDTO.mapPrevAddBtn?.let{ addBtn ->
                    addBtn.position = addBtnPosition
                }
                nextPoint.waypointMapDTO.mapPrevLine0?.let{ line0 ->
                    line0.points = listOf(markerPosition, addBtnPosition)
                }
                nextPoint.waypointMapDTO.mapPrevLine1?.let{ line1 ->
                    val line1StartPosition = DJILatLng(line1.points.get(1).latitude, line1.points.get(1).longitude)

                    line1.points = listOf(addBtnPosition,line1StartPosition)
                }
            }
        }
    }
}

/**
 * 拖动结束-后续处理逻辑
 */
fun handleMarkerDragEnd(djiMarker: DJIMarker,missionEditInfo: MissionInfoDTO,
                        handleFinished:(currentPointIndex:Int) -> Unit) {
    // 只处理mapbox对象

    // 获得对象的key
    val titleKeyStr = djiMarker.title
    if (titleKeyStr.isNullOrBlank()) {
        return
    }
    val titleKeyAr = titleKeyStr.split("_")
    // 解析titleKey
    if (titleKeyStr.startsWith("addpoint")) {
        // 拖动结束，增加航点;修改后续航点的索引信息(航点插入)
        handleInsertPoint(djiMarker,titleKeyAr[1].toInt(), missionEditInfo)
        handleFinished(titleKeyAr[1].toInt())
    } else if (titleKeyStr.startsWith("point")) {
        // 拖动结束，修改航点的经纬度
        missionEditInfo.waypointConfigList.getOrNull(titleKeyAr[1].toInt())?.let{
            it.position = DJILatLng(djiMarker.position.latitude, djiMarker.position.longitude)
        }
        handleFinished(titleKeyAr[1].toInt())
    }
}

/**
 * 处理marker点击事件
 */
fun handleMarkerClick(djiMarker: DJIMarker,missionEditInfo: MissionInfoDTO,
                      handleFinished:(currentPointIndex:Int) -> Unit) {
    val titleKeyStr = djiMarker.title
    if (titleKeyStr.isNullOrBlank()) {
        return
    }
    val titleKeyAr = titleKeyStr.split("_")
    // 解析titleKey
    if (titleKeyStr.startsWith("addpoint")) {
        // 拖动结束，增加航点;修改后续航点的索引信息(航点插入)
        handleInsertPoint(djiMarker,titleKeyAr[1].toInt(), missionEditInfo)
        handleFinished(titleKeyAr[1].toInt())
    } else if (titleKeyStr.startsWith("point")) {
        // 拖动结束，修改航点的经纬度
        missionEditInfo.waypointConfigList.getOrNull(titleKeyAr[1].toInt())?.let{
            it.position = DJILatLng(djiMarker.position.latitude, djiMarker.position.longitude)
        }
        handleFinished(titleKeyAr[1].toInt())
    }
}

/**
 * 处理point insert操作
 */
fun handleInsertPoint(djiMarker: DJIMarker,insertIndex:Int,missionEditInfo:MissionInfoDTO) {
    if (!(djiMarker is MapboxMarker) || djiMarker.title?.startsWith("addpoint") != true) {
        return
    }
    val map = MapUtils.getDjiMap() ?: return
    val context = MapUtils.getContext()


    val currentPoint = missionEditInfo.waypointConfigList.getOrNull(insertIndex)
    // 获得前一个航点
    val prevPoint = missionEditInfo.waypointConfigList.getOrNull(insertIndex-1)
    if (prevPoint == null || currentPoint == null) {
        return
    }
    val markerPosition = DJILatLng(djiMarker.position.latitude, djiMarker.position.longitude)
    val currentPointPosition = DJILatLng(currentPoint.position.latitude, currentPoint.position.longitude)
    AppLog.i("FlightRouteEditWidget", "currentPointPosition $currentPointPosition ${currentPoint.position} ${djiMarker.position}")
    val prevPointPosition =  DJILatLng(prevPoint.position.latitude, prevPoint.position.longitude)
    // 更新当前航点的数据
    val addBtnPosition = computeCenterPoint(markerPosition, currentPointPosition)
    currentPoint.waypointMapDTO.mapPrevAddBtn?.let{ oneAddBtn ->
        oneAddBtn.position = addBtnPosition
    }
    currentPoint.waypointMapDTO.mapPrevLine0?.let{ line0 ->
        line0.points = listOf(markerPosition, addBtnPosition)
    }
    currentPoint.waypointMapDTO.mapPrevLine1?.let{ line1 ->
        line1.points = listOf(addBtnPosition,currentPointPosition)
    }
    // 向前插入新的航点+其他地图元素
    val waypointAdd = addPointMap(insertIndex,markerPosition,currentPointPosition, missionEditInfo)
    // 添加航点添加按钮（计算两个航点的中心点）
    val addBtnPositionNew = computeCenterPoint(prevPointPosition, markerPosition)
    val addBtn = map.addMarker(DJIMarkerOptions().position(
        addBtnPositionNew)
        .icon(
            DJIBitmapDescriptorFactory.fromBitmap(
                ViewUtil.getBitmapFromVectorDrawable(
//                        ContextCompat.getDrawable(context, R.drawable.mission_edit_waypoint_selected)!!)))
                    ContextCompat.getDrawable(context, R.drawable.mission_edit_waypoint_adder)!!)))

//                ContextCompat.getDrawable(context, R.drawable.mission_edit_waypoint_adder)!!, 64,64)))
        .title("addpoint_$insertIndex")
        .anchor(0.5f, 0.5f).draggable(true)
        .zIndex(2)
        .draggable(true)
        .visible(true))
    // 添加航线(两条，一条上一个点到addBtn ,第二条addBtn 到第二个点)
    val polyLineResult0 = map.addPolyline(
        DJIPolylineOptions().zIndex(1f).addAll(
            mutableListOf(
                prevPointPosition,
                addBtnPositionNew
            )
        ).width(10f).color(android.graphics.Color.parseColor("#ff11ea8d"))
    )
    val polyLineResult1 = map.addPolyline(
        DJIPolylineOptions().zIndex(1f).addAll(
            mutableListOf(
                addBtnPositionNew,
                markerPosition
            )
        ).width(10f).color(android.graphics.Color.parseColor("#ff11ea8d"))
    )
    waypointAdd.waypointMapDTO.mapPrevAddBtn = addBtn
    waypointAdd.waypointMapDTO.mapPrevLine0 = polyLineResult0
    waypointAdd.waypointMapDTO.mapPrevLine1 = polyLineResult1
    missionEditInfo.waypointConfigList.add(insertIndex,waypointAdd)
    // 更新后续元素的title
    missionEditInfo.waypointConfigList.forEachIndexed{ k, v ->
        if (k <= insertIndex) {
            return@forEachIndexed
        }
        updatePointMap(k, missionEditInfo, 4)
    }
}

/**
 * 航点删除操作
 */
fun handlePointDelete(index:Int, missionEditInfo:MissionInfoDTO, handleFinished: (currentPointIndex: Int?) -> Unit) {
    val currentPoint = missionEditInfo.waypointConfigList.getOrNull(index)
    if (currentPoint == null) {
        return
    }
    // 当前点位置
    val currentPointPosition = DJILatLng(currentPoint.position.latitude, currentPoint.position.longitude)

    // 删除当前航点
    currentPoint?.let{
        it.waypointMapDTO.mapPoint?.remove()
        it.waypointMapDTO.mapText?.remove()
        it.waypointMapDTO.mapPrevAddBtn?.remove()
        it.waypointMapDTO.mapPrevLine1?.remove()
        it.waypointMapDTO.mapPrevLine0?.remove()
        it.waypointMapDTO.mapPointHeightText?.remove()
        it.waypointMapDTO.mapDistanceText?.remove()
    }
    // 执行移除出数组
    missionEditInfo.waypointConfigList.removeAt(index)
    // 获得前一个点
    val prevPoint = missionEditInfo.waypointConfigList.getOrNull(index-1)

    val prevPosition = prevPoint?.let{
            DJILatLng(it.position.latitude, it.position.longitude)
        }

    // 获得下一个航点对象
    val nextPoint = missionEditInfo.waypointConfigList.getOrNull(index)
    val nextPosition = nextPoint?.let{
        DJILatLng(it.position.latitude, it.position.longitude)
    }
    if (prevPoint != null && nextPoint != null) {
        // 修改后面元素的航线连接
        val addBtnPositionNew = computeCenterPoint(prevPosition!!, nextPosition!!)
        nextPoint.waypointMapDTO.mapPrevAddBtn?.let{ addBtn ->
            addBtn.position = addBtnPositionNew
        }
        nextPoint.waypointMapDTO.mapPrevLine0?.let{ line0 ->
            line0.points = listOf(prevPosition, addBtnPositionNew)
        }
        nextPoint.waypointMapDTO.mapPrevLine1?.let{ line1 ->
            line1.points = listOf(addBtnPositionNew,nextPosition)
        }
        updatePointMap(index, missionEditInfo, 1)
        handleFinished(index)
    } else if (prevPoint == null && nextPoint != null) {
        // 修改后面的元素，且变为起始点
        nextPoint.waypointMapDTO.mapPrevAddBtn?.remove()
        nextPoint.waypointMapDTO.mapPrevLine0?.remove()
        nextPoint.waypointMapDTO.mapPrevLine1?.remove()
        nextPoint.waypointMapDTO.mapText?.remove()
        updatePointMap(0, missionEditInfo, 1)
        handleFinished(0)
    } else if (prevPoint != null) {
        // 重置前面的元素（地图标记图修改）
        updatePointMap(index-1, missionEditInfo, 1)
        handleFinished(index-1)
    } else {
        // 没有航点处理
        handleFinished(null)
    }

    missionEditInfo.waypointConfigList.forEachIndexed{k,v ->
        if (k <= index) {
            return@forEachIndexed
        }
        updatePointMap(k, missionEditInfo, 4)
    }
}

/**
 * 地图文字大小配置项
 */
val MAP_TEXT_SIZE_0 = 24
val MAP_TEXT_SIZE_1 = 20
val MAP_TEXT_SIZE_2 = 16
/**
 * 计算两个经纬度的第二个位置相对于第一个位置的偏航角度，北方向为0°，顺时针增加
 */
fun calculateBearing(prevPoint: DJILatLng, nextPosition: DJILatLng? = null): Double {
    if (nextPosition == null) {
        return 0.0
    }
    // 将经纬度转换为弧度
    val lat1Rad = Math.toRadians(prevPoint.latitude)
    val lon1Rad = Math.toRadians(prevPoint.longitude)
    val lat2Rad = Math.toRadians(nextPosition.latitude)
    val lon2Rad = Math.toRadians(nextPosition.longitude)

    // 计算经度差
    val dLon = lon2Rad - lon1Rad

    // 计算方位角
    val y = sin(dLon) * cos(lat2Rad)
    val x = cos(lat1Rad) * sin(lat2Rad) - sin(lat1Rad) * cos(lat2Rad) * cos(dLon)
    val bearing = atan2(y, x)

    // 转换为度，并确保角度为正值
    return (Math.toDegrees(bearing) + 360) % 360
}
/**
 * 地图航点标记绘制:添加   point标记+文字
 * nextPosition 如果不为空，表示插入的航点
 */
fun addPointMap(index:Int,pointPosition:DJILatLng,nextPosition:DJILatLng?=null,missionEditInfo: MissionInfoDTO):WaypointInfoDTO {
    val map = MapUtils.getDjiMap()!!
    val context = MapUtils.getContext()
    // 默认添加的行点高度，使用航线的高度
    var waypointInfo:WaypointInfoDTO? = null
    if (index == 0) {
        val startPoint =  map.addMarker(DJIMarkerOptions().position(pointPosition)
            .icon(
                DJIBitmapDescriptorFactory.fromBitmap(
                    ViewUtil.getBitmapFromVectorDrawable(
                        ContextCompat.getDrawable(context, R.drawable.mission_edit_waypoint_start_selected)!!)))
            .title("point_0")
            .anchor(0.5f, 0.5f).draggable(true)
            .zIndex(3)
            .draggable(true)
            .visible(true));
        waypointInfo = WaypointInfoDTO(position = pointPosition, waypointMapDTO = WaypointMapDTO(mapPoint = startPoint) )

    } else {
        // 计算偏航角度
        val rotation = calculateBearing(pointPosition, nextPosition)
        // 添加标记点
        val mapPoint = map.addMarker(DJIMarkerOptions().position(pointPosition)
            .icon(
                DJIBitmapDescriptorFactory.fromBitmap(
                    ViewUtil.getBitmapFromVectorDrawable(
                        ContextCompat.getDrawable(context, if(nextPosition != null) R.drawable.ic_waypoint_selected else R.drawable.mission_edit_waypoint_selected)!!)))
            .title("point_$index")
            .rotation(rotation.toFloat())
            .anchor(0.5f, 0.5f).draggable(true)
            .zIndex(3)
            .draggable(true)
            .visible(true))
        // 添加标记文字
        val textContent = index+1
        val mapText = map.addText(
            DJITextOptions().text("${textContent}").fontSize(if(textContent < 10) MAP_TEXT_SIZE_0 else if(textContent < 100) MAP_TEXT_SIZE_1 else MAP_TEXT_SIZE_2)
                .position(pointPosition)
                .fontColor(android.graphics.Color.parseColor("#ffffffff"))
                .backgroundColor(android.graphics.Color.TRANSPARENT).zIndex(4f)
        )
        waypointInfo = WaypointInfoDTO(position = pointPosition, waypointMapDTO = WaypointMapDTO(mapPoint = mapPoint,mapText = mapText) )
    }
    // 如果航线显示航点高度，则绘制航点高度text
    if (missionEditInfo.showWaypointHeight) {
        setHeightText(waypointInfo,missionEditInfo)
    }
    return waypointInfo
}

/**
 * 地图航点标记绘制：更新
 * selectedChangeType: 1选中，2未选中，3没有变化,4 更新text内容
 * newPosition 标记新的位置
 */
fun updatePointMap(index:Int, missionEditInfo: MissionInfoDTO, selectedChangeType:Int, newPosition:DJILatLng?=null) {
    // 当前对象
    val map = MapUtils.getDjiMap() ?: return
    val context = MapUtils.getContext()
    val currentPoint = missionEditInfo.waypointConfigList.getOrNull(index)
    if (currentPoint == null) {
        return;
    }
    //位置变化
    if (newPosition != null) {
        currentPoint.waypointMapDTO.mapPoint?.position = newPosition
        currentPoint.waypointMapDTO.mapText?.setPosition(newPosition)
        currentPoint.waypointMapDTO.mapPointHeightText?.setPosition(newPosition)
    }
    if(selectedChangeType == 1 || selectedChangeType == 2) {
        currentPoint.waypointMapDTO.mapPoint?.setIcon(
            // 标记背景需要变化
            if (index == 0) {
                DJIBitmapDescriptorFactory.fromBitmap(
                    ViewUtil.getBitmapFromVectorDrawable(
                        ContextCompat.getDrawable(
                            MapUtils.getContext(),
                            if (selectedChangeType == 1) R.drawable.mission_edit_waypoint_start_selected else R.drawable.mission_edit_waypoint_start
                        )!!
                    )
                )
            } else {
                if (index == missionEditInfo.waypointConfigList.size - 1) {
                    DJIBitmapDescriptorFactory.fromBitmap(
                        ViewUtil.getBitmapFromVectorDrawable(
                            ContextCompat.getDrawable(
                                MapUtils.getContext(),
                                if (selectedChangeType == 1) R.drawable.mission_edit_waypoint_selected else R.drawable.mission_edit_waypoint_normal
                            )!!
                        )
                    )
                } else {
                    DJIBitmapDescriptorFactory.fromBitmap(
                        ViewUtil.getBitmapFromVectorDrawable(
                            ContextCompat.getDrawable(
                                MapUtils.getContext(),
                                if (selectedChangeType == 1) R.drawable.ic_waypoint_selected else R.drawable.ic_waypoint_normal
                            )!!
                        )
                    )
                }
            }
        )
    }
    if(selectedChangeType == 1 || selectedChangeType == 2 || selectedChangeType == 4) {
        currentPoint.waypointMapDTO.mapPoint?.title = "point_$index"
        currentPoint.waypointMapDTO.mapPrevAddBtn?.let{
            it.title = "addpoint_$index"
        }
        // 文字需要变化
        currentPoint.waypointMapDTO.mapText?.let{
            it.remove()
            if (index > 0) {
                val textContent = index+1
                currentPoint.waypointMapDTO.mapText = map.addText(
                    DJITextOptions().text("${textContent}").fontSize(if(textContent < 10) MAP_TEXT_SIZE_0 else if(textContent < 100) MAP_TEXT_SIZE_1 else MAP_TEXT_SIZE_2)
                        .position(currentPoint.position)
                        .fontColor(if(selectedChangeType == 1) android.graphics.Color.parseColor("#ffffffff") else android.graphics.Color.parseColor("#ff159cfb"))
                        .backgroundColor(android.graphics.Color.TRANSPARENT).zIndex(4f)
                )
            }

        }
    }
    // 计算标记旋转角度:获得下一个点的位置，然后计算旋转
    if (index > 0) {
        missionEditInfo.waypointConfigList.getOrNull(index+1)?.let{ nextPoint ->
            val rotation = calculateBearing(currentPoint.position, nextPoint.position)
            currentPoint.waypointMapDTO.mapPoint?.rotation = rotation.toFloat()
        }
    } else {
        missionEditInfo.waypointConfigList.getOrNull(0)?.let{ nextPoint ->
            currentPoint.waypointMapDTO.mapPoint?.rotation = 0.0f
        }
    }
    // 重新判断计算距离文本
    checkAndSetPointDistance(index,currentPoint, missionEditInfo,true)

}

/**
 * 初始化航线编辑对象：创建时
 */
suspend fun initMissionEditObj(missionType: MissionTypeEnum, context:Context, systemLanguage:Locale?, waypointMissionVm: WaypointMissionVm):MissionInfoDTO {
    // 查询航线数量，定义航线名称
    val missionNamePrefix = if (systemLanguage?.language == Locale.SIMPLIFIED_CHINESE.language) "新建${missionType.getLabelTransLate(systemLanguage)}航线"
        else missionType.getLabelTransLate(systemLanguage)
    // 查询本地航线数量
    val requestParam = RequestFactory.waylineListReqInit()
    requestParam.waylineLibType = "cache"
    requestParam.pageSize = 100000
    requestParam.pageNum = 1
    val result = waypointMissionVm.waylineCahceData(requestParam)
    return MissionInfoDTO(missionType,"$missionNamePrefix${result.size+1}")
}


/**
 * 配置项-快捷配置框：label换行
 */
@Composable
fun ConfigItemColumn(
    labelBox: @Composable () -> Unit,
    boxClick: () -> Unit = {},
    rightContent: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(10.dp)
            .clickable {
                boxClick()
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(),
        ) {
            labelBox()
            rightContent()
        }
    }
    HorizontalDivider(color = Color(0xff3c3736))
}

/**
 * 配置项-快捷配置框：label不换行
 */
@Composable
fun ConfigItemRow(
    labelBox: @Composable () -> Unit,
    boxClick: () -> Unit = {},
    rightContent: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp)
            .clickable {
                boxClick()
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            labelBox()
            rightContent()
        }
    }
    HorizontalDivider(color = Color(0xff3c3736))
}

/**
 * 保存航线数据（新增/保存）,目前只能保存航点航线（template只支持航点航线）
 */
suspend fun handleMissionSave(context: Context, waypointMissionVm:WaypointMissionVm,missionEditInfo: MissionInfoDTO):ApiCommonResponse<String> {
    if (missionEditInfo.missionName.isNullOrBlank()) {
        return ApiCommonResponse(false, errorCode = "500", errorMsg = "请填写航线名称")
    }
    if (missionEditInfo.waypointConfigList.size < 2) {
        return ApiCommonResponse(false, errorCode = "500", errorMsg = "请选择航点")
    }

    // 组合航线对象
    val currentTimeDouble = System.currentTimeMillis().toDouble() / 1000.0
    // 航线文件信息
    val waylineMission = WaylineMission(currentTimeDouble,currentTimeDouble,"zk")
    // 航线任务全局信息(失控动作：退出航线、执行失控动作-悬停)
    //  飞向首行点模式
    val flyToWaylineMode = if(missionEditInfo.rampUpToTakeOffPoint) WaylineFlyToWaylineMode.POINT_TO_POINT else WaylineFlyToWaylineMode.SAFELY
    val waylineMissionConfig = WaylineMissionConfig(
        flyToWaylineMode,
        missionEditInfo.finishAction, WaylineExitOnRCLostBehavior.EXCUTE_RC_LOST_ACTION, WaylineExitOnRCLostAction.HOVER,
        missionEditInfo.takeOffSpeed.toDouble(), missionEditInfo.safeTakeOffAlt.toDouble(), true,
        WaylineLocationCoordinate3D(), false,
        0.0,false,
        0.0, // takeOffPositionYaw (SDK default)
        WaylineLocationCoordinate3D(), false,
        null,
        mutableListOf<WaylinePayloadInfo>(),
        null,false,
        WaylineAvoidInfo(),false, false, null,false
    )
    // 航线任务信息模板类
    val template = Template()
    template.templateId = 0
    template.autoFlightSpeed = missionEditInfo.missionSpeed.toDouble()
    template.coordinateParam = WaylineCoordinateParam(WaylineCoordinateMode.WGS84,
        missionEditInfo.missionHeightMode,null,false,null,false,null,false, "")
    template.payloadParam = mutableListOf()
    template.useGlobalTransitionalSpeed = false
    template.transitionalSpeed = missionEditInfo.takeOffSpeed.toDouble()
    template.payloadParam = mutableListOf()
    // 航线高度
    val missionHeight = if(missionEditInfo.missionHeightMode == WaylineAltitudeMode.EGM96) missionEditInfo.egm96Height.toDouble() else missionEditInfo.relativeToTakeOffPointHeight.toDouble()
    val waypointList = missionEditInfo.waypointConfigList.mapIndexed {indexKey, point ->
        var pointHeight = if(point.heightModeFollow) missionHeight else if(missionEditInfo.missionHeightMode == WaylineAltitudeMode.EGM96) point.egm96Height.toDouble() else point.relativeToTakeOffPointHeight.toDouble()
        // 判断如果是海拔高度，则进行高度的转换
        if (missionEditInfo.missionHeightMode == WaylineAltitudeMode.EGM96) {
            pointHeight = GpsUtils.wgs84Altitude(pointHeight, point.position.latitude, point.position.longitude)
        }
        var waylineWaypointYawParam:WaylineWaypointYawParam? = WaylineWaypointYawParam()
        if (point.headingModeFollow) {
            waylineWaypointYawParam = null
        } else {
            waylineWaypointYawParam?.yawPathMode = point.headingPathMode
            waylineWaypointYawParam?.yawMode = point.headingMode
            if (waylineWaypointYawParam?.yawMode == WaylineWaypointYawMode.SMOOTH_TRANSITION) {
                waylineWaypointYawParam.enableYawAngle = true
                waylineWaypointYawParam.yawAngle = point.headingAngle.toDouble()
            }
        }
        // 云台俯仰角设置
        var turnParam = if(!point.turnModeFollow) WaylineWaypointTurnParam( point.turnMode,0.0) else null

        var pointSpeed = if(point.speedFollow) null else point.speed

        var pitchAngle = if(missionEditInfo.gimbalPitchMode == WaylineWaypointPitchMode.USE_POINT_SETTING) point.gimbalPitchAngle else null

        WaylineWaypoint(indexKey, WaylineLocationCoordinate2D(point.position.latitude, point.position.longitude),
            pointHeight, point.heightModeFollow, pointHeight,
            waylineWaypointYawParam,
            waylineWaypointYawParam != null,
            waylineWaypointYawParam == null,
            WaylineWaypointGimbalHeadingParam(),
            false,
            true,
            turnParam,
            turnParam != null,
            turnParam == null,
            pointSpeed?.toDouble(),
            pointSpeed == null,
            true,
            pitchAngle?.toDouble(),
            false,
            false
        )
    }

    template.waypointInfo = WaylineTemplateWaypointInfo(
        WaylineWaypointYawParam(
            missionEditInfo.waypointHeadingMode,false,null,null,WaylineWaypointYawPathMode.FOLLOW_BAD_ARC,0
        ), true, WaylineWaypointGimbalHeadingParam(), false,missionEditInfo.waypointTurnMode,true,true,
        null,false,
        missionHeight,
        true,
        waypointList,
        mutableListOf(),
        missionEditInfo.gimbalPitchMode,
        false,null
    )

    val waylineId = missionEditInfo.waylineId ?: "${UUID.randomUUID()}${SecureRandom().nextInt(100)}"
    // 保存航线信息到文件目录
    var waylineDir =
        File(context.getExternalFilesDir(null), "wayline")
    if (!waylineDir.exists()) {
        waylineDir.mkdirs()
    }
    var tmpWaylineFile = File(waylineDir, "${waylineId}.kmz")
    if (tmpWaylineFile.exists()) {
        tmpWaylineFile.delete()
    }
//    while(tmpWaylineFile.exists()) {
//        missionEditInfo.missionName = "${missionEditInfo.missionName}-1"
//        tmpWaylineFile = File(waylineDir, "${missionEditInfo.missionName}.kmz")
//    }
    // 生成航线文件
    WPMZManager.getInstance().generateKMZFile(tmpWaylineFile.absolutePath, waylineMission, waylineMissionConfig, template)
    // 保存航线数据到数据库
    val saveResult = waypointMissionVm.saveWaylineFromDraw(
        WaylineDTO(
            waylineId,missionEditInfo.missionName,
            localFile = tmpWaylineFile.absolutePath,
            waylineHighMode = if(missionEditInfo.missionHeightMode == WaylineAltitudeMode.EGM96) MissionImportHeightMode.WGS84.name else MissionImportHeightMode.RELATIVE.name))
//    val saveResult = waypointMissionVm.checkAndSaveWayline(tmpWaylineFile!!, missionEditInfo.missionName,
//        if(missionEditInfo.missionHeightMode == WaylineAltitudeMode.EGM96) MissionImportHeightMode.EGM96 else MissionImportHeightMode.RELATIVE)
    if (!saveResult.isSuccess) {
        return ApiCommonResponse(false, errorMsg = saveResult.errorMsg, errorCode = saveResult.errorCode)
    }
    return ApiCommonResponse(true, message = "mission save success")
}

/**
 * 解析航线数据库对象，解析数据到航线编辑对象中
 */
fun loadWaylineInfoToMissionEditInfo(waylineDTO:WaylineDTO, callBack:(missionEditInfo:MissionInfoDTO) -> Unit) {
    val missionEditInfo = MissionInfoDTO(MissionTypeEnum.POINT, waylineDTO.waylineName)
    missionEditInfo.waylineId = waylineDTO.waylineID
    // 高度模式
    waylineDTO.kmzInfo?.let{ kmzInfo ->
        missionEditInfo.missionHeightMode = when(waylineDTO.waylineHighMode) {
            MissionImportHeightMode.WGS84.name -> WaylineAltitudeMode.EGM96
            else -> WaylineAltitudeMode.RELATIVE_TO_START_POINT
        }
        missionEditInfo.safeTakeOffAlt = kmzInfo.waylineMissionConfigParseInfo.config.securityTakeOffHeight.toInt()
        missionEditInfo.rampUpToTakeOffPoint = kmzInfo.waylineMissionConfigParseInfo.config.flyToWaylineMode == WaylineFlyToWaylineMode.POINT_TO_POINT
        missionEditInfo.missionSpeed = kmzInfo.waylineTemplatesParseInfo.templates.get(0).autoFlightSpeed.toFloat()
        kmzInfo.waylineTemplatesParseInfo.templates.get(0).waypointInfo.globalFlightHeight?.let{ flightHeight ->
            missionEditInfo.relativeToTakeOffPointHeight = flightHeight.toFloat()
            missionEditInfo.egm96Height = flightHeight.toFloat()
        }
        missionEditInfo.waypointHeadingMode = kmzInfo.waylineTemplatesParseInfo.templates.get(0).waypointInfo.globalYawParam.yawMode
        missionEditInfo.gimbalPitchMode = kmzInfo.waylineTemplatesParseInfo.templates.get(0).waypointInfo.pitchMode
        missionEditInfo.waypointTurnMode = kmzInfo.waylineTemplatesParseInfo.templates.get(0).waypointInfo.globalTurnMode
        missionEditInfo.finishAction = kmzInfo.waylineMissionConfigParseInfo.config.finishAction
        missionEditInfo.takeOffSpeed = kmzInfo.waylineMissionConfigParseInfo.config.globalTransitionalSpeed.toFloat()
        missionEditInfo.waypointConfigList = kmzInfo.waylineTemplatesParseInfo.templates.get(0).waypointInfo.waypoints.mapIndexed{ indexKey, waypoint ->
            val waypointInfo = WaypointInfoDTO(position = DJILatLng(waypoint.location.latitude, waypoint.location.longitude), waypointMapDTO = WaypointMapDTO())
            if (waypoint.useGlobalAutoFlightSpeed) {
                waypointInfo.speedFollow = true
            } else {
                waypointInfo.speedFollow = false
                waypointInfo.speed = waypoint.speed.toFloat()
            }
            if (waypoint.useGlobalFlightHeight) {
                waypointInfo.heightModeFollow = true
            } else {
                waypointInfo.heightModeFollow = false
                waypointInfo.egm96Height = waypoint.height.toFloat()
                waypointInfo.relativeToTakeOffPointHeight = waypoint.height.toFloat()
            }
            if (waypoint.useGlobalYawParam) {
                waypointInfo.headingModeFollow = true
            } else {
                waypointInfo.headingModeFollow = false
                waypointInfo.headingMode = waypoint.yawParam?.yawMode
                waypoint.yawParam.yawAngle?.let{ angle ->
                    waypointInfo.headingAngle = angle.toFloat()
                }
                waypointInfo.headingPathMode = waypoint.yawParam.yawPathMode
            }

            if(waypoint.useGlobalTurnParam) {
                waypointInfo.turnModeFollow = true
            } else {
                waypointInfo.turnModeFollow = false
                waypointInfo.turnMode = waypoint.turnParam.turnMode
            }
            waypointInfo.gimbalPitchAngle = waypoint.gimbalPitchAngle.toFloat()
            waypointInfo
        }.toMutableList()
    }
    callBack(missionEditInfo)
}

/**
 * 处理查询到的数据的地图绘制
 */
fun handleMissionDraw(missionEditInfo: MissionInfoDTO,handleFinish:() -> Unit) {
    val map = MapUtils.getDjiMap() ?: return
    val context = MapUtils.getContext()
    val allPositions = mutableListOf<DJILatLng>()
    missionEditInfo.waypointConfigList?.forEachIndexed { index, waypointInfoDTO ->
        allPositions.add(waypointInfoDTO.position)
        if (index == 0) {
            val startPoint =  map.addMarker(DJIMarkerOptions().position(waypointInfoDTO.position)
                .icon(
                    DJIBitmapDescriptorFactory.fromBitmap(
                        ViewUtil.getBitmapFromVectorDrawable(
                            ContextCompat.getDrawable(context, R.drawable.mission_edit_waypoint_start_selected)!!)))
                .title("point_0")
                .anchor(0.5f, 0.5f).draggable(true)
                .zIndex(3)
                .draggable(true)
                .visible(true));
            waypointInfoDTO.waypointMapDTO.mapPoint = startPoint
        } else {
            val prevPoint = missionEditInfo.waypointConfigList.get(index-1).position
            // 处理航点增加、航线、等元素
            val nextPosition = missionEditInfo.waypointConfigList.getOrNull(index+1)?.position
            // 计算偏航角度
            val rotation = calculateBearing(waypointInfoDTO.position, nextPosition)
            // 添加标记点
            waypointInfoDTO.waypointMapDTO.mapPoint =  MapUtils.getDjiMap()!!.addMarker(DJIMarkerOptions().position(waypointInfoDTO.position)
                .icon(
                    DJIBitmapDescriptorFactory.fromBitmap(
                        ViewUtil.getBitmapFromVectorDrawable(
                            ContextCompat.getDrawable(MapUtils.getContext(), if(nextPosition != null) R.drawable.ic_waypoint_normal else R.drawable.mission_edit_waypoint_normal)!!)))
                .title("point_$index")
                .rotation(rotation.toFloat())
                .anchor(0.5f, 0.5f).draggable(true)
                .zIndex(3)
                .draggable(true)
                .visible(true))
            // 添加标记文字
            val textContent = index+1
            waypointInfoDTO.waypointMapDTO.mapText  = map.addText(
                DJITextOptions().text("${textContent}").fontSize(if(textContent < 10) MAP_TEXT_SIZE_0 else if(textContent < 100) MAP_TEXT_SIZE_1 else MAP_TEXT_SIZE_2)
                    .position(waypointInfoDTO.position)
                    .fontColor(android.graphics.Color.parseColor("#ff159cfb"))
                    .backgroundColor(android.graphics.Color.TRANSPARENT).zIndex(4f)
            )

            // 添加航点添加按钮（计算两个航点的中心点）
            val addBtnPosition = computeCenterPoint(prevPoint, waypointInfoDTO.position)
            waypointInfoDTO.waypointMapDTO.mapPrevAddBtn = map.addMarker(DJIMarkerOptions().position(
                addBtnPosition)
                .icon(
                    DJIBitmapDescriptorFactory.fromBitmap(
                        ViewUtil.getBitmapFromVectorDrawable(
//                        ContextCompat.getDrawable(context, R.drawable.mission_edit_waypoint_selected)!!)))
                            ContextCompat.getDrawable(context, R.drawable.mission_edit_waypoint_adder)!!)))

//                ContextCompat.getDrawable(context, R.drawable.mission_edit_waypoint_adder)!!, 64,64)))
                .title("addpoint_$index")
                .anchor(0.5f, 0.5f).draggable(true)
                .zIndex(2)
                .draggable(true)
                .visible(true))
            // 添加航线(两条，一条上一个点到addBtn ,第二条addBtn 到第二个点)
            waypointInfoDTO.waypointMapDTO.mapPrevLine0 = map.addPolyline(
                DJIPolylineOptions().zIndex(1f).addAll(
                    mutableListOf(
                        DJILatLng(prevPoint.latitude, prevPoint.longitude),
                        addBtnPosition
                    )
                ).width(10f).color(android.graphics.Color.parseColor("#ff11ea8d"))
            )
            waypointInfoDTO.waypointMapDTO.mapPrevLine1 = map.addPolyline(
                DJIPolylineOptions().zIndex(1f).addAll(
                    mutableListOf(
                        addBtnPosition,
                        DJILatLng(waypointInfoDTO.position.latitude, waypointInfoDTO.position.longitude)
                    )
                ).width(10f).color(android.graphics.Color.parseColor("#ff11ea8d"))
            )
        }
    }
    MapUtils.animateCamera(allPositions)
    handleFinish()
}
