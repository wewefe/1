package com.kingfisheruav.uavbase.page

import android.os.SystemClock
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kingfisheruav.uavbase.BaseInfoVmLocal
import com.kingfisheruav.uavbase.utils.currentWaylineBlockReason
import com.kingfisheruav.uavbase.FlyMediaVmLocal
import com.kingfisheruav.uavbase.FlyVmLocal
import com.kingfisheruav.uavbase.LiveStreamVmLocal
import com.kingfisheruav.uavbase.MainVmLocal
import com.kingfisheruav.uavbase.PayloadInfoVmLocal
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.WaypointMissionVmLocal
import com.kingfisheruav.uavbase.models.FlyVm
import com.kingfisheruav.uavbase.models.WaypointMissionVm
import com.kingfisheruav.uavbase.models.dto.WaylineDTO
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.LogUtil
import com.kingfisheruav.uavbase.utils.MapUtils
import dji.sdk.keyvalue.key.FlightControllerKey
import dji.sdk.keyvalue.key.KeyTools
import dji.sdk.keyvalue.value.flightcontroller.FlightMode
import dji.v5.common.callback.CommonCallbacks.CompletionCallback
import dji.v5.common.error.IDJIError
import dji.v5.manager.KeyManager
import dji.v5.manager.aircraft.waypoint3.WaypointMissionManager
import dji.v5.manager.aircraft.waypoint3.model.WaylineExecutingInfo
import dji.v5.manager.aircraft.waypoint3.model.WaypointMissionExecuteState
import dji.v5.manager.datacenter.livestream.LiveStreamManager
import dji.v5.manager.datacenter.livestream.LiveStreamType
import dji.v5.manager.datacenter.livestream.StreamQuality
import dji.v5.ux.core.util.ViewUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class LiveStreamPopupPosition(private val buttonOffsetY: Int) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize
    ): IntOffset {
        val x = if (layoutDirection == LayoutDirection.Ltr) anchorBounds.left else anchorBounds.right - popupContentSize.width
        val top = anchorBounds.top.coerceAtLeast(0)
        val lastTop = minOf(anchorBounds.bottom, windowSize.height) - popupContentSize.height
        return IntOffset(x, (anchorBounds.top + buttonOffsetY).coerceIn(top, maxOf(top, lastTop)))
    }
}

@Composable
internal fun FlightActionOverlay(
    listModifier: Modifier,
    scrollState: ScrollState,
    previews: FlightPreviewLayout
) {
    val flyMediaVm = FlyMediaVmLocal.current
   val payloadInfoVm = PayloadInfoVmLocal.current
    val mainVm = MainVmLocal.current
    val liveStreamVm = LiveStreamVmLocal.current
    val baseInfoVM = BaseInfoVmLocal.current

    val context = LocalContext.current

    var liveSiteShow by remember { mutableStateOf(false) }

    // 是否开始直播
    val liveState by liveStreamVm.isLiving.observeAsState(false)
    val liveOperationPending by liveStreamVm.isLiveOperationPending.observeAsState(false)
    val liveStatus by liveStreamVm.curLiveStreanmStatus.observeAsState()
    val currentLiveAddr by liveStreamVm.liveAddr.observeAsState("")
//    var liveState by remember { mutableStateOf(false) }
    // 直播类型
    var liveType by remember { mutableStateOf("") }
    // 直播类型参数
    var liveParamStr by remember { mutableStateOf("") }

    // 直播码率KB/s
    var liveVbps by remember { mutableStateOf(0) }

    // 云端 MQTT 与遥控器组件共用同一清晰度状态，避免 UI 持有过期副本。
    val resolutionType by liveStreamVm.liveStreamQuality.collectAsState()
//    var resolutionTypeShow by remember { mutableStateOf("fixed/sd") }

    // 是否有甲烷负载
    val payloadWithCh4 by baseInfoVM.ch4Payload
    val showCh4Chart by payloadInfoVm.showCh4Chart.observeAsState(initial = false);
    val showReadings by payloadInfoVm.showFloatingWindow.observeAsState(false)
    val showFlowRate by payloadInfoVm.showFlowRate.collectAsStateWithLifecycle()
    val readingsTitle by payloadInfoVm.floatingWindowWidgetTitle.observeAsState()
    val selectedPort by payloadInfoVm.floatingWindowPayloadIndex.observeAsState()
    val methanePort = payloadWithCh4?.takeIf {
        if (selectedPort != null) selectedPort == it.payloadIndexType
        else readingsTitle != null && readingsTitle.equals(it.productName, ignoreCase = true)
    }?.payloadIndexType
    val parameters by payloadInfoVm.showMethaneWindowSettings.collectAsStateWithLifecycle()
    val scan by payloadInfoVm.showWindowScan.collectAsStateWithLifecycle()
    val sensitivity by payloadInfoVm.showWindowSensitivity.collectAsStateWithLifecycle()


    // 直播参数
    var liveFps by remember { mutableStateOf<Int?>(null) }
    var livePacketCacheLen by remember { mutableStateOf<Int?>(null) }
    var livePacketLoss by remember { mutableStateOf<Int?>(null) }
    var liveRtt by remember { mutableStateOf<Int?>(null) }

    val showCh4History by payloadInfoVm.showCh4History.observeAsState(initial = false);

    val mapDataStatus by mainVm.mapDataStatus.observeAsState()
    // 是否有待上传数据
    val haveWaitSyncData by flyMediaVm.haveWaitSyncData.observeAsState(false)


    LaunchedEffect(showCh4History) {
        if (showCh4History) {
            payloadInfoVm.setCurrentPayload(null)
        } else {
            if (mainVm.mapDataStatus.value == 2) {
                mainVm.mapDataStatus.value = 1
                // 清除地图
                MapUtils.clearMapAddMarker()
                mainVm.mapDataObj = null
                mainVm.clearMapData()
//                                mainVm.mapDataList.clear()
                MapUtils.clearDrawTilesMap()

//                MapUtils.drawTilesMap.clear()
            }
        }
    }
//    var haveWaitUploadMedia by remember { mutableStateOf(false) }

    // 显示待上传数据
//    val showWaitUploadData by flyMediaVm.showWaitUploadData.observeAsState(false)
//
//    // 是否显示航线库
//    val waypointLibShow by waypointMissionVm.waypointLibShow.observeAsState(false)
//    // 航线id
//    val waypointObj by waypointMissionVm.waypointObj.observeAsState()
//    // 是否显示航线信息框
//    var waypointInfoShow by remember { mutableStateOf(false) }
//
//    // 航线执行状态
//    val waypointExecStatus by waypointMissionVm.waypointExecStatus.observeAsState()


    // 结束
    LaunchedEffect(payloadWithCh4) {
        if (payloadWithCh4 == null) {
            payloadInfoVm.setShowCh4Chart(false)
            payloadInfoVm.setShowCh4History(false)
            payloadInfoVm.setShowCh4Info(false)
        } else {
            payloadInfoVm.setShowCh4Chart(true)
        }
    }

    LaunchedEffect(Unit) {
        // 查询是否有待上传数据
        val waitUploadData = withContext(Dispatchers.IO) {
            flyMediaVm.waitSyncData()
        }
        flyMediaVm.setHaveWaitSyncData(waitUploadData.size > 0)
    }

    LaunchedEffect(liveStatus) {
        liveStatus?.let {
            liveVbps = it.vbps
            liveFps = it.fps
            livePacketLoss = it.packetLoss
            livePacketCacheLen = it.packetCacheLen
            liveRtt = it.rtt
        }
    }

//        when (resolutionType) {
////            "auto/hd" -> {
////                liveStreamVM.setLiveStreamQuality(StreamQuality.HD)
////                liveStreamVM.setLiveVideoBitRateMode(LiveVideoBitrateMode.AUTO)
////            }
//
//            "fixed/sd" -> {
//                liveStreamVM.setLiveStreamQuality(StreamQuality.SD)
//                liveStreamVM.setLiveVideoBitRateMode(LiveVideoBitrateMode.AUTO)
//            }
//
//            "fixed/hd" -> {
//                liveStreamVM.setLiveStreamQuality(StreamQuality.HD)
//                liveStreamVM.setLiveVideoBitRateMode(LiveVideoBitrateMode.AUTO)
//            }
//
//            "fixed/fhd" -> {
//                liveStreamVM.setLiveStreamQuality(StreamQuality.FULL_HD)
//                liveStreamVM.setLiveVideoBitRateMode(LiveVideoBitrateMode.AUTO)
//            }
//
//            else -> {
//
//            }
//        }

    Row(
        Modifier.fillMaxSize().zIndex(4f)
            .padding(top = FlightControlGap, bottom = FlightControlGap, end = FlightPanelEndInset),
        horizontalArrangement = Arrangement.spacedBy(FlightControlGap)
    ) {
        Column(
            modifier = Modifier.padding(bottom = previews.panelsBottomInset).then(listModifier).verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(FlightControlGap)
        ) {
            Row(Modifier.height(FlightActionHeight), verticalAlignment = Alignment.CenterVertically) {
                waylineButtonInfo()
            }
            Box {
                FlightToolButton(stringResource(R.string.flight_live), R.drawable.flight_ic_live,
                    active = liveSiteShow || liveState) {
                    liveSiteShow = true
                    // 获得配置项，并定义到响应数据中
                    val tmpConfig = liveStreamVm.getLiveStreamConfig()
                    if (liveStreamVm.liveType.value == "ARTC") {
                        liveType = "ARTC"
                        liveParamStr = liveStreamVm.liveAddr.value ?: ""
                    } else {
                        if (tmpConfig?.liveStreamType == LiveStreamType.RTMP) {
                            liveType = "RTMP"
                            liveParamStr = tmpConfig.rtmpSettings?.url ?: ""
                        } else if (tmpConfig?.liveStreamType == LiveStreamType.RTSP) {
                            liveType = "RTSP"
                            liveParamStr = ""
                        } else if (tmpConfig?.liveStreamType == LiveStreamType.GB28181) {
                            liveType = "GB28181"
                            liveParamStr = ""
                        } else if (tmpConfig?.liveStreamType == LiveStreamType.AGORA) {
                            liveType = "AGORA"
                            liveParamStr = ""
                        }
                    }
                }
                if (liveState) Image(painterResource(R.drawable.uav_ic_video_status), null,
                    modifier = Modifier.align(Alignment.TopEnd).padding(end = 7.dp, top = 3.dp).size(6.dp))
            }
            if (payloadWithCh4 != null) {
                FlightToolButton(stringResource(R.string.flight_plot), R.drawable.ic_btn_chart_area,
                    active = showCh4Chart) { payloadInfoVm.setShowCh4Chart(!showCh4Chart) }
            }
            FlightToolButton(stringResource(R.string.flight_history_data), R.drawable.uav_ic_history_ch4,
                active = showCh4History || mapDataStatus == 2) {
                if (!showCh4History && mainVm.getUavInfo().uavState == "flying") {
                    ViewUtil.showToast(context, context.getString(R.string.cannotViewHistoryInFlying))
                } else {
                    payloadInfoVm.setShowCh4History(!showCh4History)
                }
            }
            // 数据同步入口常显，不再依赖是否存在待同步数据
            if (payloadWithCh4 != null) {
                MediaUploadButton()
            }

        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
            FlightMethanePanels(
                showChart = mainVm.lazyLoadTimeKeys.contains(1500) && showCh4Chart,
                showReadings = mainVm.lazyLoadTimeKeys.contains(2000) && showReadings &&
                    payloadWithCh4 != null && readingsTitle != null,
                methanePort = methanePort,
                sections = if (methanePort == null) MethaneWindowSections()
                    else MethaneWindowSections(showFlowRate, parameters && scan, parameters && sensitivity),
                previews = previews,
                chartTop = (FlightActionHeight + FlightControlGap) * 2 -
                    with(LocalDensity.current) { scrollState.value.toDp() }
            )
            if (liveSiteShow) BoxWithConstraints(Modifier.fillMaxWidth().height((maxHeight - previews.panelsBottomInset).coerceAtLeast(0.dp))) {
                var childOptionType by remember { mutableStateOf<String?>(null) }
                val buttonOffsetY = with(LocalDensity.current) { (FlightActionHeight + FlightControlGap).roundToPx() } - scrollState.value
                val panelBounds = Modifier.sizeIn(maxWidth = maxWidth, maxHeight = maxHeight)
                Popup(
                    popupPositionProvider = remember(buttonOffsetY) { LiveStreamPopupPosition(buttonOffsetY) },
                    onDismissRequest = { liveSiteShow = false },
                    properties = PopupProperties(focusable = true)
                ) {
                    LiveStreamInfoView(
                        if (currentLiveAddr.isNotBlank()) "RTMP" else liveType,
                        currentLiveAddr.ifBlank { liveParamStr },
                        liveVbps, resolutionType, liveState, liveFps, livePacketCacheLen,
                        livePacketLoss, liveRtt, childOptionType, { childOptionType = it },
                        setResolutionType = { liveStreamVm.setLiveStreamQuality(it) },
                        setLiveState = { liveStreamVm.setIsLiving(it) },
                        modifier = panelBounds
                    )
                }
            }
        }
    }
}

/**
 * 甲烷操作框
 */
@Composable
fun ch4InfoBox() {
    val payloadInfoVm = PayloadInfoVmLocal.current

    val showCh4History by payloadInfoVm.showCh4History.observeAsState(initial = false);
    val showCh4Chart by payloadInfoVm.showCh4Chart.observeAsState(initial = false);
    DisposableEffect(Unit) {
        payloadInfoVm.setShowCh4Chart(true)
        onDispose {
            payloadInfoVm.setShowCh4Chart(false)
        }
    }
    Column(
        modifier = Modifier
    ) {
//        Box(
//            modifier = Modifier
//                .height(40.dp)
//                .background(
//                    Color(
//                        android.graphics.Color.parseColor(
//                            "#cc141414"
//                        )
//                    ), shape = RoundedCornerShape(6.dp)
//                )
//                .clickable {
//                    payloadInfoVm.setShowCh4Chart(!showCh4Chart)
//                }
//                .padding(8.dp)){
//                Icon(painter = painterResource(id = R.drawable.uav_ic_chart_ch4), contentDescription = "图表",
//                    tint = if (showCh4Chart) Color.Yellow else Color.White)
//        }
//        Spacer(modifier = Modifier.height(4.dp))
//        Box(
//            modifier = Modifier
//                .height(40.dp)
//                .background(
//                    Color(
//                        android.graphics.Color.parseColor(
//                            "#cc141414"
//                        )
//                    ), shape = RoundedCornerShape(6.dp)
//                )
//                .clickable {
//                    payloadInfoVm.setShowCh4History(!showCh4History)
//                }
//                .padding(8.dp)){
//                Icon(painter = painterResource(id = R.drawable.uav_ic_history_ch4), contentDescription = "历史",
//                    tint = if (showCh4History) Color.Yellow else Color.White)
//        }


    }
}

@Composable
fun waypointInfoBox(waypointObj: WaylineDTO?, waypointMissionExecuteState:Int?,
                    waylineExecutingInfo:WaylineExecutingInfo?, closeBox:() -> Unit) {

    val context = LocalContext.current
    val contentColor = Color(android.graphics.Color.parseColor("#fff8f8f8"))
    Box(modifier = Modifier
        .width(260.dp)
        .height(170.dp)
        .background(
            Color(android.graphics.Color.parseColor("#fe131313")),
            shape = RoundedCornerShape(6.dp)
        )
        .padding(10.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier
                .fillMaxWidth()
                .weight(1f)) {
                Row(
                    modifier = Modifier
                        .height(40.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,

                        ) {
                        Image(
                            painter = painterResource(R.drawable.uav_ic_air_line),
                            contentDescription = "航线",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        var waylineName = "--"
                        if (waypointObj?.waylineName != null) {
                            waylineName = waypointObj?.waylineName!!
                        } else if (waylineExecutingInfo?.missionFileName != null) {

                            waylineName = if( waylineExecutingInfo.missionFileName!!.length > 4) waylineExecutingInfo?.missionFileName!!.substring(0,
                                waylineExecutingInfo?.missionFileName!!.length-4) else waylineExecutingInfo.missionFileName
                        }
                        Text(text = waylineName, style = MaterialTheme.typography.titleSmall.copy(
                            color = Color.White,
                            fontSize = 18.sp
                        ), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    Box(){}
                }
                if (waypointObj != null) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(text = context.getString(R.string.wpDistance), color = contentColor, fontSize = 14.sp)
                        Text(text = "${waypointObj?.waylineDistance} m", color = contentColor, fontSize = 14.sp)
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(text = context.getString(R.string.wpEstimateTime), color = contentColor, fontSize = 14.sp)
                        Text(text = "${waypointObj?.waylineExecTime?.div(60) ?: 0} m ${waypointObj?.waylineExecTime?.rem(60) ?: 0} s", color = contentColor, fontSize = 14.sp)
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(text =context.getString(R.string.wpPoints), color = contentColor, fontSize = 14.sp)

                        Text(text = "${waypointObj?.waylinePointNum}", color = contentColor, fontSize = 14.sp)
                    }
                }
            }

            if (waypointMissionExecuteState == 1 && waylineExecutingInfo != null) {
                Row(modifier = Modifier
                    .fillMaxWidth()
                    .height(30.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center) {
                    Text(context.getString(R.string.waylineStop), color = Color.Red, modifier = Modifier.clickable {
                        WaypointMissionManager.getInstance().stopMission(waylineExecutingInfo?.missionFileName, object:CompletionCallback{
                            override fun onSuccess() {
                                ViewUtil.showToast(context, context.getString(R.string.waylineStoped))
                                closeBox()
                            }

                            override fun onFailure(p0: IDJIError) {
                                AppLog.i("pageRightButton", "stopMissionError ${p0.description()}")
                                ViewUtil.showToast(context, context.getString(R.string.waylineStopFailure))
                            }

                        })
                    })
                }

            }
        }
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveStreamInfoView(liveType:String,liveParamStr:String, liveVbps:Int,

                       resolutionType:StreamQuality?, liveState:Boolean,
                       liveFps:Int?,
                       livePacketCacheLen:Int?,
                       livePacketLoss:Int?,
                       liveRtt:Int?,
                       childOptionType: String?, selectPage: (String?) -> Unit,
                       setResolutionType: (StreamQuality) -> Unit, setLiveState: (Boolean) -> Unit,
                       modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val flyVm = FlyVmLocal.current

    val liveStreamVM = LiveStreamVmLocal.current
    val liveOperationPending by liveStreamVM.isLiveOperationPending.observeAsState(false)
    val scope = rememberCoroutineScope()

    Box(
        modifier = modifier.width(320.dp).heightIn(max = 344.dp)
            .clip(RoundedCornerShape(6.dp)).background(FlightPanelColor)
    ) {
        if (childOptionType == null) {
            FlowRow(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                    .heightIn(min = 64.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
            ) {
                Column(Modifier.align(Alignment.CenterVertically).clickable { selectPage("param") }.padding(4.dp)) {
                    Text(stringResource(R.string.pSetLiveString), color = Color.White, style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.liveParam) + " ›", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                }
                val quality = when (resolutionType) {
                    StreamQuality.HD -> R.string.liveQualityHD
                    StreamQuality.FULL_HD -> R.string.liveQualityFULLHD
                    else -> R.string.liveQualitySD
                }
                Text(stringResource(quality) + " ▾", Modifier.align(Alignment.CenterVertically)
                    .clickable { selectPage("resolution") }.padding(8.dp), color = Color.White,
                    style = MaterialTheme.typography.labelLarge)
                Text(stringResource(if (liveState) R.string.liveBtnStop else R.string.liveBtnStart),
                    Modifier.align(Alignment.CenterVertically).clickable(enabled = !liveOperationPending) {
                        scope.launch {
                            flyVm.primaryComponentIndexType.value?.let {
                                if (liveState) {
                                    if (liveStreamVM.stopPushStream(it)) {
                                        setLiveState(false)
                                        ViewUtil.showToast(
                                            context,
                                            context.getString(R.string.liveBtnStop),
                                            Toast.LENGTH_SHORT
                                        )
                                        liveStreamVM.syncStreamingStop()
                                    }
                                } else {
                                    liveStreamVM.setCameraIndex(it)
                                    if (liveStreamVM.startPushStream(it)) {
                                        ViewUtil.showToast(
                                            context,
                                            context.getString(R.string.liveBtnStart),
                                            Toast.LENGTH_SHORT
                                        )
                                    } else {
                                        ViewUtil.showToast(
                                            context,
                                            "${context.getString(R.string.liveBtnStart)}: Failure",
                                            Toast.LENGTH_SHORT
                                        )
                                    }

                                }

                            }
                        }
                    }.padding(8.dp), color = if (liveOperationPending) Color.Gray else if (liveState) FlightOrange else Color.Cyan,
                    style = MaterialTheme.typography.labelLarge)
            }
        } else {
            // 显示子选项
            if (childOptionType == "resolution") {
                val scrollState = rememberScrollState()
                // 清晰度选择
                Column() {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(modifier = Modifier
                                .size(48.dp),
                                onClick = { selectPage(null) }) {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = "返回",
                                    tint = Color.White
                                )
                            }

                            Text(
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                text = stringResource(id = R.string.liveQuality), color = Color.White
                            )
                        }
                    }
                    Spacer(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(
                                Color(
                                    android.graphics.Color.parseColor(
                                        "#ff333333"
                                    )
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(scrollState)
                            .padding(8.dp)
                    ) {
                        Column {

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 60.dp)
                                    .padding(8.dp)
                                    .clickable {
                                        setResolutionType(StreamQuality.SD)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(2f)
                                    ) {
                                        Text(
                                            text = stringResource(id = R.string.liveQualitySD),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Color.White
                                        )
                                        Text(
                                            text = "540P/30FPS/0.5M",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color(
                                                android.graphics.Color.parseColor(
                                                    "#ff5c5c5c"
                                                )
                                            )
                                        )
                                    }

                                    RadioButton(
                                        modifier = Modifier.weight(1f),
                                        selected = resolutionType == StreamQuality.SD,
                                        onClick = {
                                            setResolutionType(StreamQuality.SD)
                                        }, colors = RadioButtonDefaults.colors(
                                            selectedColor = Color.White
                                        )
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 60.dp)
                                    .padding(8.dp)
                                    .clickable {
                                        setResolutionType(StreamQuality.HD)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(2f)
                                    ) {
                                        Text(
                                            text = stringResource(id = R.string.liveQualityHD),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Color.White
                                        )
                                        Text(
                                            text = "720P/30FPS/1M",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color(
                                                android.graphics.Color.parseColor(
                                                    "#ff5c5c5c"
                                                )
                                            )
                                        )
                                    }

                                    RadioButton(
                                        modifier = Modifier.weight(1f),
                                        selected = resolutionType == StreamQuality.HD,
                                        onClick = {
                                            setResolutionType(StreamQuality.HD)
                                        },
                                        colors = RadioButtonDefaults.colors(
                                            selectedColor = Color.White
                                        )
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 60.dp)
                                    .padding(8.dp)
                                    .clickable {
                                        setResolutionType(StreamQuality.FULL_HD)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(2f)
                                    ) {
                                        Text(
                                            text = stringResource(id = R.string.liveQualityFULLHD),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Color.White
                                        )
                                        Text(
                                            text = "1080P/30FPS/3M",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color(
                                                android.graphics.Color.parseColor(
                                                    "#ff5c5c5c"
                                                )
                                            )
                                        )
                                    }

                                    RadioButton(
                                        modifier = Modifier.weight(1f),
                                        selected = resolutionType == StreamQuality.FULL_HD,
                                        onClick = {
                                            setResolutionType(StreamQuality.FULL_HD)
                                        }, colors = RadioButtonDefaults.colors(
                                            selectedColor = Color.White
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (childOptionType == "param") {
                // 参数展示
                val scrollState = rememberScrollState()
                // 清晰度选择
                Column() {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(modifier = Modifier
                                .size(48.dp),
                                onClick = { selectPage(null) }) {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = "返回",
                                    tint = Color.White
                                )
                            }

                            Text(
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                text = stringResource(id = R.string.liveParam), color = Color.White
                            )
                        }
                    }
                    Spacer(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(
                                Color(
                                    android.graphics.Color.parseColor(
                                        "#ff333333"
                                    )
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(scrollState)
                            .padding(8.dp)
                    ) {
                        Column {
                            Text("$liveType  $liveVbps KB/s", color = Color.White, fontSize = 12.sp)
                            if (liveParamStr.isNotBlank()) Text(liveParamStr, color = Color.LightGray, fontSize = 11.sp)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 32.dp)
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {

                                    Text(
                                        modifier = Modifier.weight(1f),
                                        text =stringResource(id = R.string.liveParamNetwork),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(
                                            android.graphics.Color.parseColor(
                                                "#ffafafaf"
                                            )
                                        )
                                    )
                                    Text(
                                        modifier = Modifier.weight(1f),
                                        textAlign = TextAlign.End,
                                        text = "N/A",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 32.dp)
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {

                                    Text(
                                        modifier = Modifier.weight(1f),
                                        text = stringResource(id = R.string.liveParamFps),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(
                                            android.graphics.Color.parseColor(
                                                "#ffafafaf"
                                            )
                                        )
                                    )
                                    Text(
                                        modifier = Modifier.weight(1f),
                                        textAlign = TextAlign.End,
                                        text = if (liveFps != null) "${liveFps} fps" else "N/A",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 32.dp)
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {

                                    Text(
                                        modifier = Modifier.weight(1f),
                                        text = stringResource(id = R.string.liveParamVbps),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(
                                            android.graphics.Color.parseColor(
                                                "#ffafafaf"
                                            )
                                        )
                                    )
                                    Text(
                                        modifier = Modifier.weight(1f),
                                        textAlign = TextAlign.End,
                                        text = "${liveVbps} Kbps",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 32.dp)
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {

                                    Text(
                                        modifier = Modifier.weight(1f),
                                        text = stringResource(id = R.string.liveParamNPacketCacheLen),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(
                                            android.graphics.Color.parseColor(
                                                "#ffafafaf"
                                            )
                                        )
                                    )
                                    Text(
                                        modifier = Modifier.weight(1f),
                                        textAlign = TextAlign.End,
                                        text = if (livePacketCacheLen != null) "${livePacketCacheLen}" else "N/A",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 32.dp)
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {

                                    Text(
                                        modifier = Modifier.weight(1f),
                                        text = stringResource(id = R.string.liveParamLoss),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(
                                            android.graphics.Color.parseColor(
                                                "#ffafafaf"
                                            )
                                        )
                                    )
                                    Text(
                                        modifier = Modifier.weight(1f),
                                        textAlign = TextAlign.End,
                                        text = if (livePacketLoss != null) "$livePacketLoss %" else "N/A",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 32.dp)
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {

                                    Text(
                                        modifier = Modifier.weight(1f),
                                        text = stringResource(id = R.string.liveParamRTT),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(
                                            android.graphics.Color.parseColor(
                                                "#ffafafaf"
                                            )
                                        )
                                    )
                                    Text(
                                        modifier = Modifier.weight(1f),
                                        textAlign = TextAlign.End,
                                        text = if (liveRtt != null) "$liveRtt ms" else "N/A",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun waylineButtonInfo(waypointMissionVm: WaypointMissionVm = WaypointMissionVmLocal.current,
                      ) {
    val flyVm = FlyVmLocal.current

    val context = LocalContext.current

    val mainVm = MainVmLocal.current

    val payloadInfoVm = PayloadInfoVmLocal.current

    // 是否显示航线库
    val waypointLibShow by waypointMissionVm.waypointLibShow.observeAsState(false)
    // 航线id
    val waypointObj by waypointMissionVm.waypointObj.collectAsState()
    // 是否显示航线信息框
    var waypointInfoShow by remember { mutableStateOf(false) }

    // 航线执行状态
    val waypointExecStatus by waypointMissionVm.waypointExecStatus.observeAsState()

    // 航线执行状态（提交后）
    val waypointMissionExecuteState by waypointMissionVm.waypointMissionExecuteState.observeAsState()

    // 航线执行信息
    val waylineExecutingInfo by waypointMissionVm.waylineExecutingInfo.observeAsState()

    var longPressKey by remember { mutableStateOf<String?>(null) } // 用于跟踪长按状态

    var longPressJob by remember { mutableStateOf<Job?>(null) }
    LaunchedEffect(longPressKey) {
        val startTime = SystemClock.uptimeMillis()
        longPressJob?.cancel()
        longPressJob = launch{
            delay(3000)
            if (longPressKey == "resume") {
                waypointMissionVm.setWaypointMissionExecuteState(WaypointMissionExecuteState.EXECUTING)
            } else if (longPressKey == "pause") {
                waypointMissionVm.setWaypointMissionExecuteState(WaypointMissionExecuteState.INTERRUPTED)

            }
        }
    }
//    DisposableEffect(Unit) {
//        // 监听航线状态
//        var waypointExecListener = object:WaypointMissionExecuteStateListener{
//            override fun onMissionStateUpdate(missionState: WaypointMissionExecuteState?) {
//                waypointMissionVm.setWaypointMissionExecuteState(missionState)
//                if (WaypointMissionExecuteState.EXECUTING == waypointMissionExecuteState ||
//                    WaypointMissionExecuteState.INTERRUPTED == waypointMissionExecuteState ||
//                    WaypointMissionExecuteState.RECOVERING == waypointMissionExecuteState
//                    ) {
//                    waypointMissionVm.setWaypointExecStatus(1)
//                    waypointMissionVm.setWaypointLibShow(false)
//                    if (WaypointMissionExecuteState.INTERRUPTED == waypointMissionExecuteState
//                        && waylineExecutingInfo == null) {
//                        // 暂停航线
//                        WaypointMissionManager
//                            .getInstance()
//                            .resumeMission(object : CompletionCallback {
//                                override fun onSuccess() {
//                                    WaypointMissionManager
//                                        .getInstance()
//                                        .pauseMission(object : CompletionCallback {
//                                            override fun onSuccess() {
//                                            }
//                                            override fun onFailure(p0: IDJIError) {
//                                            }
//                                        })
//                                }
//                                override fun onFailure(p0: IDJIError) {
//                                }
//                            })
//
//                    }
//                } else if (WaypointMissionExecuteState.FINISHED == waypointMissionExecuteState ) {
//                    waypointMissionVm.setWaypointExecStatus(0)
//                }
//                AppLog.i("missionState", "waypointMissionExecute $missionState")
//            }
//        }
//        WaypointMissionManager.getInstance().addWaypointMissionExecuteStateListener(waypointExecListener)


//        var waylineExecInfoListener = object:WaylineExecutingInfoListener{
//            override fun onWaylineExecutingInfoUpdate(excutingWaylineInfo: WaylineExecutingInfo?) {
//                waypointMissionVm.setWaylineExecutingInfo(excutingWaylineInfo)
//                AppLog.i("missionState", "WaylineExecutingInfo $excutingWaylineInfo")
//            }
//
//            override fun onWaylineExecutingInterruptReasonUpdate(error: IDJIError?) {
//                AppLog.i("missionState", "onWaylineExecutingInterruptReasonUpdate ${error?.description()}")
//            }
//        }
//        WaypointMissionManager.getInstance().addWaylineExecutingInfoListener(waylineExecInfoListener)

//        var waypintActionListener = object: WaypointActionListener {
//            override fun onExecutionStart(actionId: Int) {
//                AppLog.i("missionState", "onExecutionStart $actionId")
//            }
//
//            override fun onExecutionStart(actionGroup: Int, actionId: Int) {
//                AppLog.i("missionState", "onExecutionStart $actionGroup, $actionId")
//            }
//
//            override fun onExecutionFinish(actionId: Int, error: IDJIError?) {
//                AppLog.i("missionState", "onExecutionFinish $actionId")
//            }
//
//            override fun onExecutionFinish(actionGroup: Int, actionId: Int, error: IDJIError?) {
//                AppLog.i("missionState", "onExecutionFinish $actionGroup $actionId")
//            }
//
//        }
//        WaypointMissionManager.getInstance().addWaypointActionListener(waypintActionListener)

//        onDispose {
//            WaypointMissionManager.getInstance().removeWaypointMissionExecuteStateListener(waypointExecListener)
//            WaypointMissionManager.getInstance().removeWaylineExecutingInfoListener(waylineExecInfoListener)
//            WaypointMissionManager.getInstance().removeWaypointActionListener(waypintActionListener)
//        }
//    }

    if (waypointExecStatus != 1) {
        FlightToolButton(stringResource(R.string.wpWaylineText), R.drawable.uav_ic_air_line,
            active = waypointLibShow) {
            if (!waypointInfoShow) payloadInfoVm.setShowCh4History(false)
            waypointMissionVm.setWaypointLibShow(!waypointLibShow)
        }
    }

    AnimatedVisibility(
        visible = waypointInfoShow,
        enter = fadeIn() + slideInVertically(),
        exit = fadeOut() + slideOutVertically(),
    ) {
        Popup(
            offset = IntOffset(x= -72, y = 60),
            properties = PopupProperties(
                focusable = true
            ),
            onDismissRequest = {
                waypointInfoShow = false
            }
        ) {
            waypointInfoBox(waypointObj, waypointExecStatus,waylineExecutingInfo,{
                waypointInfoShow = false
            })
        }
    }
    if (waypointObj != null || waypointExecStatus == 1) {
        if (waypointExecStatus != 1) {
            Spacer(modifier = Modifier.width(6.dp))
            Spacer(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(1.dp)
                    .background(Color(android.graphics.Color.parseColor("#ff5f5f5f")))
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Row(
            modifier = Modifier.clickable {
                waypointInfoShow = true
            },
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (waypointExecStatus == 1) {
                // 暂停
                if (waypointMissionExecuteState == WaypointMissionExecuteState.INTERRUPTED) {
                    Image(painter = painterResource(id = R.drawable.mission_ic_preview_resume),
                        contentDescription = "恢复航线",modifier = Modifier
                            .clickable {

                            }.pointerInput(Unit) {
                                detectTapGestures(
                                    onLongPress = {
                                        longPressKey = "resume"
                                        AppLog.i("onLongPress up", "onLongPress")

                                        // 按下事件
                                    },
                                    onPress = {
                                        longPressKey = "resume"
                                        AppLog.i("onPress up", "onPress")
                                        if (this.tryAwaitRelease()) {
                                            longPressKey = null
                                            // 开始执行航线，判断飞行器是否连接
                                            val flightConnected = KeyManager
                                                .getInstance()
                                                .getValue(KeyTools.createKey(FlightControllerKey.KeyConnection))
                                            if (flightConnected != true) {
                                                ViewUtil.showToast(context, context.getString(R.string.waylineErrNoUav))
                                                waypointMissionVm.setWaypointExecStatus(0)
                                                return@detectTapGestures
                                            }
                                            // 重新启动航线
                                            WaypointMissionManager
                                                .getInstance()
                                                .resumeMission(object : CompletionCallback {
                                                    override fun onSuccess() {
                                                        LogUtil.recordLog("waypoint resumeMission success")
                                                        ViewUtil.showToast(context, context.getString(R.string.waylineRestart))
                                                    }

                                                    override fun onFailure(p0: IDJIError) {
                                                        LogUtil.recordLog("waypoint resumeMission failure $p0")
                                                        ViewUtil.showToast(context, context.getString(R.string.waylineRestartFailure))
//                                            waypointMissionVm.setWaypointExecStatus(0)
                                                    }

                                                })
                                            AppLog.i("tryAwaitRelease", "tryAwaitRelease")
                                        }
                                    }
                                )
                            }
                            .size(38.dp), contentScale = ContentScale.Crop)
                } else {
                    Image(painter = painterResource(id = R.drawable.mission_ic_preview_pause),
                        contentDescription = "暂停航线",modifier = Modifier
                            .clickable {

                            }.pointerInput(Unit) {
                                detectTapGestures(
                                    onLongPress = {
                                        longPressKey = "pause"
                                        AppLog.i("onLongPress up", "onLongPress")

                                        // 按下事件
                                    },
                                    onPress = {
                                        longPressKey = "pause"
                                        AppLog.i("onPress up", "onPress")
                                        if (this.tryAwaitRelease()) {
                                            longPressKey = null
                                            // 开始执行航线，判断飞行器是否连接
                                            val flightConnected = KeyManager
                                                .getInstance()
                                                .getValue(KeyTools.createKey(FlightControllerKey.KeyConnection))
                                            if (flightConnected != true) {
                                                ViewUtil.showToast(context, context.getString(R.string.waylineErrNoUav))
                                                waypointMissionVm.setWaypointExecStatus(0)
                                                return@detectTapGestures
                                            }
                                            // 暂停航线
                                            WaypointMissionManager
                                                .getInstance()
                                                .pauseMission(object : CompletionCallback {
                                                    override fun onSuccess() {
                                                        LogUtil.recordLog("waypoint pauseMission success")
                                                        ViewUtil.showToast(context, context.getString(R.string.waylinePause))
                                                    }

                                                    override fun onFailure(p0: IDJIError) {
                                                        // 航线暂停失败，还是保持原来的状态
                                                        LogUtil.recordLog("waypoint pauseMission failure $p0")
                                                        ViewUtil.showToast(context, context.getString(R.string.waylinePauseFailure)+",erroCode:${p0.errorCode()}")
//                                            waypointMissionVm.setWaypointExecStatus(0)
                                                    }
                                                })
                                            AppLog.i("tryAwaitRelease", "tryAwaitRelease")
                                        }
                                    }
                                )
                            }
                            .size(38.dp), contentScale = ContentScale.Crop)
                }

            } else {
                Image(painter = painterResource(id = R.drawable.mission_ic_preview_resume),
                    contentDescription = "开始航线",modifier = Modifier
                        .clickable {
                            // 开始执行航线，判断飞行器是否连接
                            val flightConnected = KeyManager
                                .getInstance()
                                .getValue(KeyTools.createKey(FlightControllerKey.KeyConnection))
                            if (flightConnected != true) {
                                ViewUtil.showToast(context, context.getString(R.string.waylineErrNoUav))
                                return@clickable
                            }
                            currentWaylineBlockReason(waypointObj?.kmzInfo?.waylineMissionConfigParseInfo?.config?.droneInfo)?.let {
                                ViewUtil.showToast(context, context.getString(it))
                                return@clickable
                            }
                            // 判断飞机状态如果处于返航状态不允许执行航线
                            val flightMode = KeyManager.getInstance().getValue(KeyTools.createKey(FlightControllerKey.KeyFlightMode))
                            if (flightMode == FlightMode.FORCE_LANDING || flightMode == FlightMode.AUTO_LANDING
                                || flightMode == FlightMode.WAYPOINT  || flightMode == FlightMode.GO_HOME) {
                                ViewUtil.showToast(context, context.getString(R.string.waylineCannotExecute)+",FlightMode error: $flightMode")
                                return@clickable
                            }
                            // 定义显示飞前检查页面
                            flyVm.setShowStatusPanel(true)
                            // 定义航线执行状态：待执行
                            waypointMissionVm.setWaypointExecStatus(2)
                        }
                        .size(38.dp), contentScale = ContentScale.Crop)
            }

            Spacer(modifier = Modifier.width(6.dp))
            if (waypointExecStatus == 1) {
                if (waypointMissionExecuteState == WaypointMissionExecuteState.INTERRUPTED) {
                    Text(text = stringResource(R.string.waylinePause)
                        ,color = Color(android.graphics.Color.parseColor("#ffc4c4c4"))
                    )
                } else {
                    Text(text = stringResource(R.string.waylineExecuting)
                        ,color = Color(android.graphics.Color.parseColor("#ffc4c4c4"))
                    )
                }
            } else {
                Text(text = waypointObj?.waylineName ?: "",
                    modifier = Modifier.weight(1f, fill = false),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = Color(android.graphics.Color.parseColor("#ffc4c4c4"))
                )
            }

            if (waypointInfoShow) {
                Icon(imageVector = Icons.Default.KeyboardArrowUp, contentDescription = "",
                    tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(12.dp))
            } else {
                Icon(imageVector = Icons.Default.KeyboardArrowDown, contentDescription = "",
                    tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(12.dp))
            }
        }
    }
}
