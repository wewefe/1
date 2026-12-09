package com.kingfisheruav.uavbase.page

import android.annotation.SuppressLint
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.defaultDecayAnimationSpec
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.RangeSliderState
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import com.dji.wpmzsdk.common.data.KMZInfo
import com.dji.wpmzsdk.common.data.Template
import com.dji.wpmzsdk.manager.WPMZManager
import com.kingfisheruav.uavbase.BaseInfoVmLocal
import com.kingfisheruav.uavbase.FlyVmLocal
import com.kingfisheruav.uavbase.LocationVmLocal
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.WaypointMissionVmLocal
import com.kingfisheruav.uavbase.models.FlyVm
import com.kingfisheruav.uavbase.models.WaypointMissionVm
import com.kingfisheruav.uavbase.models.dto.WaylineDTO
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.WaylineAttempt
import com.kingfisheruav.uavbase.utils.readDiagnostic
import com.kingfisheruav.uavbase.utils.recordEnvironment
import com.kingfisheruav.uavbase.utils.recordFiles
import com.kingfisheruav.uavbase.utils.waylineDetails
import com.kingfisheruav.uavbase.utils.shouldUploadOriginalWayline
import com.kingfisheruav.uavbase.utils.waylineBlockReason
import com.kingfisheruav.uavbase.utils.currentWaylineBlockReason
import dji.sdk.keyvalue.key.BatteryKey
import dji.sdk.keyvalue.key.CameraKey
import dji.sdk.keyvalue.key.FlightControllerKey
import dji.sdk.keyvalue.key.KeyTools
import dji.sdk.keyvalue.key.RemoteControllerKey
import dji.sdk.keyvalue.value.common.EmptyMsg
import dji.sdk.keyvalue.value.common.LocationCoordinate2D
import dji.sdk.keyvalue.value.common.MultiControlChannel
import dji.sdk.keyvalue.value.flightcontroller.FailsafeAction
import dji.sdk.keyvalue.value.flightcontroller.FlightMode
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.sdk.keyvalue.value.remotecontroller.ControlMode
import dji.sdk.wpmz.value.mission.Wayline
import dji.sdk.wpmz.value.mission.WaylineExitOnRCLostAction
import dji.sdk.wpmz.value.mission.WaylineExitOnRCLostBehavior
import dji.sdk.wpmz.value.mission.WaylineFinishedAction
import dji.sdk.wpmz.value.mission.WaylineFlyToWaylineMode
import dji.v5.common.callback.CommonCallbacks.CompletionCallback
import dji.v5.common.callback.CommonCallbacks.CompletionCallbackWithParam
import dji.v5.common.callback.CommonCallbacks.CompletionCallbackWithProgress
import dji.v5.common.error.IDJIError
import dji.v5.manager.KeyManager
import dji.v5.manager.aircraft.perception.PerceptionManager
import dji.v5.manager.aircraft.perception.data.ObstacleAvoidanceType
import dji.v5.manager.aircraft.perception.data.PerceptionDirection
import dji.v5.manager.aircraft.perception.listener.PerceptionInformationListener
import dji.v5.manager.aircraft.rtk.RTKCenter
import dji.v5.manager.aircraft.rtk.RTKSystemState
import dji.v5.manager.aircraft.rtk.RTKSystemStateListener
import dji.v5.manager.aircraft.waypoint3.WaypointMissionManager
import dji.v5.manager.aircraft.waypoint3.model.WaypointMissionExecuteState
import dji.v5.manager.diagnostic.DJIDeviceHealthInfo
import dji.v5.manager.diagnostic.DJIDeviceHealthInfoChangeListener
import dji.v5.manager.diagnostic.DeviceHealthManager
import dji.v5.ux.core.util.ViewUtil
import dji.v5.ux.util.SharedPreferencesManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale


val textStyle = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold)
val iconColor = Color(android.graphics.Color.parseColor("#ffa0a4a5"))
val lineColor = Color(android.graphics.Color.parseColor("#ffe5e5e5"))

val otherTextStyle = TextStyle(fontSize = 12.sp, color = iconColor)
val itemMinWidth = 100.dp
@Composable
internal fun WaypointCheckPage(
    preflight: PilotPreflightStatus,
    waypointMissionVm: WaypointMissionVm = WaypointMissionVmLocal.current
) {
    val flyVm = FlyVmLocal.current

    val context = LocalContext.current
    val scrollState = rememberScrollState()

    val baseInfoVM = BaseInfoVmLocal.current

    //飞行模式：
    var flightMode by remember { mutableStateOf("N") }
    // 飞行器电池信息
    var leftBatteryConnected by remember { mutableStateOf(false) }
    var leftBatteryPercent by remember { mutableStateOf(0) }
    var leftBatteryVoltage by remember { mutableStateOf(0.0) }

    var rightBatteryConnected by remember { mutableStateOf(false) }
    var rightBatteryPercent by remember { mutableStateOf(0) }
    var rightBatteryVoltage by remember { mutableStateOf(0.0) }
    // 遥控器电池信息
    var remoteBatteryConnected by remember { mutableStateOf(false) }
    var remoteBatteryPercent by remember { mutableStateOf(0) }

    var remote2BatteryConnected by remember { mutableStateOf(false) }
    var remote2BatteryPercent by remember { mutableStateOf(0) }
    // 遥控器控制频道
    var rcChannel by remember { mutableStateOf("") }
    // 返航点信息
    var returnSetStatus by remember { mutableStateOf(false) }
    // RTK状态
    var rtkEnabled by remember { mutableStateOf(false) }
    var rtkHealthy by remember { mutableStateOf(false) }

    // 存储卡状态
    var storageLeftSize by remember { mutableStateOf("--") }

    var rtkSystemListener:RTKSystemStateListener? = null
    val missionState by waypointMissionVm.waypointMissionExecuteState.observeAsState()

    // 航线对象
    val waypointObj by waypointMissionVm.waypointObj.collectAsState()

    // 航线kmzinfo
    var waypointInfo by remember { mutableStateOf<KMZInfo?>(null) }

    // 上传航线进度
    val aircraft = baseInfoVM.productType.value
    val connected = baseInfoVM.flightConnection.value
    val plannedDrone = waypointInfo?.waylineMissionConfigParseInfo?.config?.droneInfo
    val blockReason = waylineBlockReason(connected, aircraft, plannedDrone, baseInfoVM.payloadMap[ComponentIndexType.LEFT_OR_MAIN]?.cameraType)
    val uploadScope = rememberCoroutineScope()
    var attempt by remember(waypointObj?.waylineID, waypointObj?.localFile, connected, aircraft) { mutableStateOf<WaylineAttempt?>(null) }
    var waylineUploadPercent by remember(waypointObj?.waylineID, waypointObj?.localFile, connected, aircraft) { mutableStateOf<Float?>(null) }
    DisposableEffect(waypointObj?.waylineID, waypointObj?.localFile, connected, aircraft) {
        onDispose { attempt?.takeUnless { it.startRequested }?.finished("check_closed_or_selection_changed") }
    }
    LaunchedEffect(attempt, preflight, blockReason, missionState, waylineUploadPercent == 100f) {
        val upload = attempt ?: return@LaunchedEffect
        val ready = waylineUploadPercent == 100f && blockReason == null && !preflight.blocked &&
            preflight.hasStartStatus && missionState == WaypointMissionExecuteState.READY
        upload.record("wayline_start_gate", "enabled=$ready sdkState=$missionState " +
            "aircraftBlock=${blockReason?.let { context.getString(it) }} ${preflight.logFields()}")
    }
    LaunchedEffect(waypointObj) {
        waypointInfo = null
        if (waypointObj?.localFile != null) {
            // 获取航线数据
            var kmzInfo = WPMZManager.getInstance().getKMZInfo(waypointObj?.localFile)
            if (kmzInfo.waylineWaylinesParseInfo.error.value.value() != 0) {
                // 尝试获取高度模式
                ViewUtil.showToast(
                    context,
                    context.getString(R.string.waylineFormatError),
                    Toast.LENGTH_SHORT
                )
                return@LaunchedEffect
            }
            waypointInfo = kmzInfo
        } else {
            waypointInfo = null
        }
    }

    DisposableEffect(Unit) {

        // 监听电池
        KeyManager.getInstance().listen(KeyTools.createKey(BatteryKey.KeyConnection, 0),this,) {
                _,p ->
            if (p != null) {
                leftBatteryConnected = p
            }

        }
        KeyManager.getInstance().listen(KeyTools.createKey(BatteryKey.KeyChargeRemainingInPercent, 0),this,) {
                _,p ->
            if (p != null) {
                leftBatteryPercent = p
            }

        }
        KeyManager.getInstance().listen(KeyTools.createKey(BatteryKey.KeyVoltage, 0),this,) {
                _,p ->
            if (p != null) {
                leftBatteryVoltage = BigDecimal(p).divide(BigDecimal(1000), 2, RoundingMode.HALF_UP).toDouble()
            }
        }
        KeyManager.getInstance().listen(KeyTools.createKey(BatteryKey.KeyConnection, 1),this,) {
                _,p ->
            if (p != null) {
                rightBatteryConnected = p
            }
        }
        KeyManager.getInstance().listen(KeyTools.createKey(BatteryKey.KeyChargeRemainingInPercent, 1),this,) {
                _,p ->
            if (p != null) {
                rightBatteryPercent = p
            }

        }
        KeyManager.getInstance().listen(KeyTools.createKey(BatteryKey.KeyVoltage, 1),this,) {
                _,p ->
            if (p != null) {
                rightBatteryVoltage = BigDecimal(p).divide(BigDecimal(1000), 2, RoundingMode.HALF_UP).toDouble()
            }
        }

        KeyManager.getInstance().listen(KeyTools.createKey(RemoteControllerKey.KeyBatteryInfo),this,) {
                _,p ->
            p?.let{
                remoteBatteryConnected = p.enabled
                remoteBatteryPercent = p.batteryPercent
            }
        }

        KeyManager.getInstance().listen(KeyTools.createKey(RemoteControllerKey.KeySecondBatteryInfo),this,) {
                _,p ->
            p?.let{
                remote2BatteryConnected = p.enabled
                remote2BatteryPercent = p.batteryPercent
            }
        }

        KeyManager.getInstance().listen(KeyTools.createKey(RemoteControllerKey.KeyMultiControlChannel),this,) {
                _,p ->
            p?.let{
                if (MultiControlChannel.CHANNEL_A == p) {
                    rcChannel = "A"
                } else {
                    rcChannel = "B"
                }
            }
        }
        // 存储状态
        KeyManager.getInstance().listen(KeyTools.createKey(CameraKey.KeyCameraStorageInfos),this,) {
                _,p ->
            p?.let{
                p.currentStorageType
                p.cameraStorageInfoList.forEach {
                    if (it.storageType == p.currentStorageType) {
                        val leftSize = it.storageLeftCapacity
                        if (leftSize > 100) {
                            storageLeftSize = "${BigDecimal(leftSize).divide(BigDecimal(1024),1, RoundingMode.HALF_UP).toDouble()} GB"
                        } else {
                            storageLeftSize = "$leftSize MB"
                        }
                    }
                }
                AppLog.i("flightCheckpage", "storageInfo $it")
            }
        }

        KeyManager.getInstance().listen(KeyTools.createKey(FlightControllerKey.KeyIsHomeLocationSet),this,) {
                _,p ->
            returnSetStatus = p == true
        }

        rtkSystemListener = object: RTKSystemStateListener{
            override fun onUpdate(p: RTKSystemState?) {
                rtkEnabled = p?.isRTKEnabled == true
                rtkHealthy = p?.rtkHealthy == true
            }

        }
        RTKCenter.getInstance().addRTKSystemStateListener(rtkSystemListener)

        onDispose {
            RTKCenter.getInstance().removeRTKSystemStateListener(rtkSystemListener)
            KeyManager.getInstance().cancelListen(this)
        }
    }


    Box(modifier = Modifier
        .fillMaxSize()
        .zIndex(12f)
        .clickable(enabled = false) {}
    ) {
        val lineHeight = 36.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .background(Color.White),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box() {}
                Text(stringResource(id = R.string.wpcTitle), fontWeight = FontWeight.Bold)
                IconButton(onClick = {
                    if (waypointMissionVm.waypointExecStatus.value == 2 ||
                        waypointMissionVm.waypointExecStatus.value == 3) {
                        waypointMissionVm.setWaypointExecStatus(0)
                    }
                    flyVm.setShowStatusPanel(false)
                }) {
                    Icon(Icons.Default.Close, contentDescription = "关闭航点航线检查")
                }
            }
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color(android.graphics.Color.parseColor("#ffe4e4e4")))
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(Color.White)
                    .padding(10.dp)

            ) {
                Column(modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(scrollState)) {
                    PilotPreflightDetails(preflight)
                    Row(
                        modifier = Modifier.height(30.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.widthIn(min = itemMinWidth)
                        ) {
                            Icon(
                                painterResource(id = R.drawable.ic_checklist_battery),
                                contentDescription = null, tint = iconColor,
                                modifier = Modifier
                                    .width(20.dp)
                                    .rotate(-90f)
                            )
                            Text(
                                text = if (leftBatteryConnected) "$leftBatteryPercent% ${leftBatteryVoltage}V" else "--",
                                style = textStyle
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.widthIn(min = itemMinWidth)
                        ) {
                            Icon(
                                painterResource(id = R.drawable.ic_checklist_battery),
                                contentDescription = null, tint = iconColor,
                                modifier = Modifier
                                    .width(20.dp)
                                    .rotate(-90f)
                            )
                            Text(
                                text = if (rightBatteryConnected) "$rightBatteryPercent% ${rightBatteryVoltage}V" else "--",
                                style = textStyle
                            )
                        }
                        val warningColor = Color(android.graphics.Color.parseColor("#fff4990d"))

                        var rtkStateColor = iconColor
                        var rtkStateText = context.getString(R.string.flcNotOpen)
                        if (!rtkEnabled) {
                            rtkStateColor = warningColor
                            rtkStateText = context.getString(R.string.flcNotOpen)
                        } else if (!rtkHealthy) {
                            rtkStateColor = Color.Red
                            rtkStateText = context.getString(R.string.flcNotConnect)
                        } else {
                            rtkStateText = context.getString(R.string.flcConnected)
                            rtkStateColor = Color.Green
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.widthIn(min = itemMinWidth)
                        ) {
                            Icon(
                                painterResource(id = R.drawable.ic_checklist_rtk),
                                contentDescription = null, tint = rtkStateColor
                            )
                            Text(text = "$rtkStateText", style = textStyle, color = rtkStateColor)
                        }


                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.widthIn(min = itemMinWidth)
                        ) {
                            Icon(
                                painterResource(id = R.drawable.ic_checklist_rc_battery),
                                contentDescription = null, tint = iconColor,
                                modifier = Modifier.width(20.dp)
                            )
                            Text(
                                text = if (remoteBatteryConnected) "$remoteBatteryPercent%" else "--",
                                style = textStyle
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.widthIn(min = itemMinWidth)
                        ) {
                            Icon(
                                painterResource(id = R.drawable.ic_checklist_rc_ext_battery),
                                contentDescription = null, tint = iconColor,
                                modifier = Modifier.width(20.dp)
                            )
                            Text(
                                text = if (remote2BatteryConnected) "$remote2BatteryPercent%" else "--",
                                style = textStyle
                            )
                        }


                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.widthIn(min = itemMinWidth)
                        ) {
                            Icon(
                                painterResource(id = R.drawable.ic_checklist_sdcard_1),
                                contentDescription = null, tint = iconColor
                            )
                            Text(text = storageLeftSize, style = textStyle)
                        }
                    }
                    HorizontalDivider(
                        color = lineColor,
                        thickness = 0.5.dp
                    )

                    Row(
                        modifier = Modifier
                            .height(56.dp)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${waypointObj?.waylineDistance} m", style = textStyle)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(context.getString(R.string.wpDistance),style = otherTextStyle)
                        }
                        Column() {
                            var timeM:Int? = null
                            var timeS:Int? = null
                            waypointObj?.let {
                                timeM = it.waylineExecTime / 60
                                timeS = it.waylineExecTime %60
                                if (timeS!! <= 0) {
                                    timeS = null
                                }
                            }
                            Text((if(timeM != null) "${timeM}m" else "")+(if(timeS != null) "${timeS}s" else ""), style = textStyle)
                            Text(context.getString(R.string.wpEstimateTime),style = otherTextStyle)
                        }
                        Column() {
                            Text("${waypointObj?.waylinePointNum}", style = textStyle)
                            Text(context.getString(R.string.wpPoints),style = otherTextStyle)
                        }

                        Box() {

                        }

                    }
                    HorizontalDivider(
                        color = lineColor,
                        thickness = 0.5.dp
                    )
                    if (shouldUploadOriginalWayline(waypointObj?.waylineType, waypointInfo?.waylineWaylinesParseInfo?.waylines?.size ?: 0)) {
                        Text(stringResource(R.string.wpOriginalSettings), style = textStyle)
                    } else {
                        Row(
                            modifier = Modifier
                                .height(lineHeight)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(16.dp, 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                SafeTakeoffCheck(waypointInfo)
                            }
                            VerticalDivider(color = lineColor, thickness = 0.5.dp)
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(16.dp, 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                            }
                        }
                        HorizontalDivider(
                            color = lineColor,
                            thickness = 0.5.dp
                        )
                        Row(
                            modifier = Modifier
                                .height(lineHeight)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(16.dp, 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                flightToStartTypeCheck(waypointInfo)
                            }
                            VerticalDivider(color = lineColor, thickness = 0.5.dp)
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(16.dp, 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                flightSpeedCheck(waypointInfo)
                            }
                        }
                        Row(
                            modifier = Modifier
                                .height(lineHeight)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(16.dp, 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                waypointFinishActionCheck(waypointInfo)
                            }
                            VerticalDivider(color = lineColor, thickness = 0.5.dp)
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(16.dp, 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                waypointLoseActionCheck(waypointInfo)
                            }
                        }
                    }
                    HorizontalDivider(
                        color = lineColor,
                        thickness = 0.5.dp
                    )
                }

                HorizontalDivider(
                    color = lineColor,
                    thickness = 0.5.dp
                )
                if (blockReason != null) Text(stringResource(blockReason), style = textStyle)
                if (blockReason == null && waylineUploadPercent != null && waylineUploadPercent!! < 100) {
                    // 显示上传进度
                    Row(modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(modifier = Modifier
                                .fillMaxWidth()
                                .height(28.dp), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(context.getString(R.string.wpcWaylineUploadingMsg), style = otherTextStyle)
                                Text("${waylineUploadPercent}%", style = otherTextStyle)
                            }
                            LinearProgressIndicator(
                                progress = { waylineUploadPercent!!/100 },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp),
                                color = Color(android.graphics.Color.parseColor("#ff5da9dd")),
                                trackColor = Color(android.graphics.Color.parseColor("#ffb4b4b4")),
                            )
                        }
                        TextButton(modifier = Modifier.width(80.dp), onClick = {
                            // 取消上传航线
                            attempt?.finished("upload_view_cancelled")
                            attempt = null
                            waylineUploadPercent = null
                            // 执行其他后续操作 todo
                        }) {
                            Text(context.getString(R.string.commonCancel), style = otherTextStyle, fontSize = 12.sp)
                        }
                    }
                } else if (blockReason == null && waylineUploadPercent == 100.0f) {
                    // 显示执行航线数据
                    if (!preflight.blocked && !preflight.hasStartStatus) {
                        Text(stringResource(R.string.flcStartStatusUnavailable), style = textStyle)
                    }
                    Row(modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center) {
                        Button(onClick = {
                            // 开始执行航线
                             currentWaylineBlockReason(plannedDrone)?.let {
                                 attempt?.record("wayline_start_blocked", "reason=${context.getString(it)}")
                                 attempt?.finished("start_blocked")
                                 waylineUploadPercent = null
                                 ViewUtil.showToast(context, context.getString(it))
                                 return@Button
                             }
                             val upload = attempt ?: return@Button
                             upload.record("wayline_preflight", "stage=start sdkState=$missionState ${preflight.logFields()}")
                             startWayline(waypointObj!!, upload) { executeState, msg ->
                                 if (attempt !== upload) return@startWayline
                                 if (executeState) {
                                     // 航线执行成功
                                     waypointMissionVm.setWaypointExecStatus(1)
                                     flyVm.setShowStatusPanel(false)
                                     waypointMissionVm.setWaypointLibShow(false)
                                 } else {
                                     // 航线执行失败
                                     upload.record("wayline_check_reset", "reason=start_failure errorCode=$msg")
                                     ViewUtil.showToast(context, msg)
                                     waylineUploadPercent = null
                                 }
                             }
                        }, enabled = !preflight.blocked && preflight.hasStartStatus && missionState == WaypointMissionExecuteState.READY,
                            modifier = Modifier
                            .height(34.dp)
                            .fillMaxWidth(0.5f),
                            shape = RoundedCornerShape(4.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(android.graphics.Color.parseColor("#ff444444"))
                            ),
                        ) {
                            Text(context.getString(R.string.wpcWaylineStartExecute), color = Color.White)
                        }
                    }
                } else {
                    Row(modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        Box(modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(), contentAlignment = Alignment.Center) {
                            Button(onClick = {
                                waypointMissionVm.setWaypointExecStatus(2)
                            },modifier = Modifier
                                .height(34.dp)
                                .fillMaxWidth(0.9f),
                                shape = RoundedCornerShape(4.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(android.graphics.Color.parseColor("#ffe5e5e5"))
                                ),
                            ) {
                                Text(context.getString(R.string.commonLastStep), color = Color.Black)
                            }
                        }
                        Box(modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(), contentAlignment = Alignment.Center) {
                            Button(onClick = {
                                if (preflight.blocked) {
                                    return@Button
                                }
                                if (waypointInfo == null) {
                                    ViewUtil.showToast(context,context.getString(R.string.wpcWaylineInvalid))
                                    return@Button
                                }

                                // 设置进度条数据
                                val route = waypointObj ?: return@Button
                                val info = waypointInfo ?: return@Button
                                val upload = WaylineAttempt.begin(route.waylineID)
                                attempt = upload
                                val lines = info.waylineWaylinesParseInfo.waylines
                                upload.record("wayline_selected", "displayName=${route.waylineName} missionName=${route.waylineID} " +
                                    "template=${route.waylineType} plannedAircraft=${plannedDrone?.droneType}/${plannedDrone?.droneSubType} " +
                                    "aircraft=$aircraft camera=${baseInfoVM.payloadMap[ComponentIndexType.LEFT_OR_MAIN]?.cameraType} " +
                                    "sourceIds=${lines.map { it.waylineId }} pointCount=${lines.sumOf { it.waypoints?.size ?: 0 }}")
                                upload.record("wayline_preflight", "stage=upload sdkState=$missionState ${preflight.logFields()}")
                                uploadScope.launch {
                                    executeWayline(route, info, context, upload) { percent ->
                                        if (attempt === upload) waylineUploadPercent = percent
                                    }
                                }
                            },
                                enabled = !preflight.blocked && blockReason == null && waypointInfo != null,
                                modifier = Modifier
                                    .height(34.dp)
                                    .fillMaxWidth(0.9f),
                                shape = RoundedCornerShape(4.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(android.graphics.Color.parseColor("#ff444444"))
                                ),
                            ) {
                                Text(context.getString(R.string.wpcWaylineUpload))
                            }
                        }
                    }
                }
            }
        }
    }
}


@Composable
internal fun FlightCheckPage(
    preflight: PilotPreflightStatus,
    waypointMissionVm: WaypointMissionVm = WaypointMissionVmLocal.current
) {
    val context = LocalContext.current
    val flyVm = FlyVmLocal.current

    //飞行模式：
    var flightMode by remember { mutableStateOf("N") }
    // 飞行器电池信息
    var leftBatteryConnected by remember { mutableStateOf(false) }
    var leftBatteryPercent by remember { mutableStateOf(0) }
    var leftBatteryVoltage by remember { mutableStateOf(0.0) }

    var rightBatteryConnected by remember { mutableStateOf(false) }
    var rightBatteryPercent by remember { mutableStateOf(0) }
    var rightBatteryVoltage by remember { mutableStateOf(0.0) }
    // 遥控器电池信息
    var remoteBatteryConnected by remember { mutableStateOf(false) }
    var remoteBatteryPercent by remember { mutableStateOf(0) }

    var remote2BatteryConnected by remember { mutableStateOf(false) }
    var remote2BatteryPercent by remember { mutableStateOf(0) }
    // 遥控器控制频道
    var rcChannel by remember { mutableStateOf("") }
    // 返航点信息
    var returnSetStatus by remember { mutableStateOf(false) }
    // RTK状态
    var rtkEnabled by remember { mutableStateOf(false) }
    var rtkHealthy by remember { mutableStateOf(false) }

    // 存储卡状态
    var storageLeftSize by remember { mutableStateOf("--") }

    var rtkSystemListener:RTKSystemStateListener? = null
    var devicehealthListener: DJIDeviceHealthInfoChangeListener? = null
    val scrollState = rememberScrollState()
    // 提示信息，单条信息
    var remindMsgList = remember { mutableStateListOf<String>() }
    DisposableEffect(Unit) {
        // 监听飞行模式
        KeyManager.getInstance()
            .listen(KeyTools.createKey(FlightControllerKey.KeyFlightMode), this) { _, p ->
                when (p) {
                    FlightMode.GPS_SPORT ->
                        flightMode = "S"

                    FlightMode.GPS_TRIPOD ->
                        flightMode = "T"

                    else ->
                        flightMode = "N"
                }
                AppLog.i("flightCheckPage", "flightMode $p")
            }
        // 监听电池
        KeyManager.getInstance().listen(KeyTools.createKey(BatteryKey.KeyConnection, 0),this,) {
            _,p ->
            if (p != null) {
                leftBatteryConnected = p
            }

        }
        KeyManager.getInstance().listen(KeyTools.createKey(BatteryKey.KeyChargeRemainingInPercent, 0),this,) {
                _,p ->
            if (p != null) {
                leftBatteryPercent = p
            }

        }
        KeyManager.getInstance().listen(KeyTools.createKey(BatteryKey.KeyVoltage, 0),this,) {
                _,p ->
            if (p != null) {
                leftBatteryVoltage = BigDecimal(p).divide(BigDecimal(1000), 2, RoundingMode.HALF_UP).toDouble()
            }
        }
        KeyManager.getInstance().listen(KeyTools.createKey(BatteryKey.KeyConnection, 1),this,) {
                _,p ->
            if (p != null) {
                rightBatteryConnected = p
            }
        }
        KeyManager.getInstance().listen(KeyTools.createKey(BatteryKey.KeyChargeRemainingInPercent, 1),this,) {
                _,p ->
            if (p != null) {
                rightBatteryPercent = p
            }

        }
        KeyManager.getInstance().listen(KeyTools.createKey(BatteryKey.KeyVoltage, 1),this,) {
                _,p ->
            if (p != null) {
                rightBatteryVoltage = BigDecimal(p).divide(BigDecimal(1000), 2, RoundingMode.HALF_UP).toDouble()
            }
        }

        KeyManager.getInstance().listen(KeyTools.createKey(RemoteControllerKey.KeyBatteryInfo),this,) {
                _,p ->
            p?.let{
                remoteBatteryConnected = p.enabled
                remoteBatteryPercent = p.batteryPercent
            }
        }

        KeyManager.getInstance().listen(KeyTools.createKey(RemoteControllerKey.KeySecondBatteryInfo),this,) {
                _,p ->
            p?.let{
                remote2BatteryConnected = p.enabled
                remote2BatteryPercent = p.batteryPercent
            }
        }

        KeyManager.getInstance().listen(KeyTools.createKey(RemoteControllerKey.KeyMultiControlChannel),this,) {
                _,p ->
            p?.let{
                if (MultiControlChannel.CHANNEL_A == p) {
                    rcChannel = "A"
                } else {
                    rcChannel = "B"
                }
            }
        }
        // 存储状态
        KeyManager.getInstance().listen(KeyTools.createKey(CameraKey.KeyCameraStorageInfos),this,) {
                _,p ->
            p?.let{
                p.currentStorageType
                p.cameraStorageInfoList.forEach {
                    if (it.storageType == p.currentStorageType) {
                        val leftSize = it.storageLeftCapacity
                        if (leftSize > 100) {
                            storageLeftSize = "${BigDecimal(leftSize).divide(BigDecimal(1024),1, RoundingMode.HALF_UP).toDouble()} GB"
                        } else {
                            storageLeftSize = "$leftSize MB"
                        }
                    }
                }
               AppLog.i("flightCheckpage", "storageInfo $it")
            }
        }

        KeyManager.getInstance().listen(KeyTools.createKey(FlightControllerKey.KeyIsHomeLocationSet),this,) {
                _,p ->
            returnSetStatus = p == true
        }

        rtkSystemListener = object: RTKSystemStateListener{
            override fun onUpdate(p: RTKSystemState?) {
                rtkEnabled = p?.isRTKEnabled == true
                rtkHealthy = p?.rtkHealthy == true
            }

        }
        RTKCenter.getInstance().addRTKSystemStateListener(rtkSystemListener)
        devicehealthListener = object :DJIDeviceHealthInfoChangeListener{
            override fun onDeviceHealthInfoUpdate(infos: MutableList<DJIDeviceHealthInfo>?) {
                val remindList = mutableListOf<String>()
                infos?.forEach{
                    if(it.title()?.contains("电池安装不到位") == true) {
                        remindList.add("请将电池锁紧旋钮旋转到位")
                    }
                    if (it.title()?.contains("请检查右前机臂是否展开并固定到位") == true
                        || it.title()?.contains("请检查左前机臂是否展开并固定到位") == true) {
                        if (!remindList.contains("请确认飞行器的机臂已展开，机臂套筒、脚架套筒固定到位")) {
                            remindList.add("请确认飞行器的机臂已展开，机臂套筒、脚架套筒固定到位")
                        }
                    }
                    if (it.title()?.contains("连接USB阻飞") == true) {
                        remindList.add("请确认移除USB连接线")
                    }
                }
                remindMsgList.clear()
                remindMsgList.addAll(remindList)
            }
        }
        DeviceHealthManager.getInstance().addDJIDeviceHealthInfoChangeListener(devicehealthListener)
        onDispose {
            RTKCenter.getInstance().removeRTKSystemStateListener(rtkSystemListener)
            DeviceHealthManager.getInstance().removeDJIDeviceHealthInfoChangeListener(devicehealthListener)
            KeyManager.getInstance().cancelListen(this)
        }
    }
        Box(modifier = Modifier
            .fillMaxSize()
            .zIndex(12f)
            .clickable(enabled = false) {}
        ) {


            val lineHeight = 36.dp
            Column(
                modifier = Modifier
                    .fillMaxSize()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .background(Color.White),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box() {}
                    Text(stringResource(id = R.string.flcTitle), fontWeight = FontWeight.Bold)
                    IconButton(onClick = {
                        if (waypointMissionVm.waypointExecStatus.value == 2) {
                            waypointMissionVm.setWaypointExecStatus(0)
                        }
                        flyVm.setShowStatusPanel(false)
                    }) {
                        Icon(Icons.Default.Close, contentDescription = "关闭飞前检查")
                    }
                }
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color(android.graphics.Color.parseColor("#ffe4e4e4")))
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(Color.White)
                        .padding(10.dp)


                ) {
                    Column(modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(scrollState)) {
                        PilotPreflightDetails(preflight)
//                    飞行器状态信息
                        Row(
                            modifier = Modifier.height(30.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "${stringResource(id = R.string.flcTitle)}：",
                                style = textStyle,
                                color = iconColor,
                                modifier = Modifier.width(100.dp)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.widthIn(min = itemMinWidth)
                            ) {
                                Icon(
                                    painterResource(id = R.drawable.ic_checklist_flight_mode),
                                    contentDescription = null, tint = iconColor
                                )
                                Text(text = "$flightMode ${stringResource(id = R.string.flcENGAGE)}", style = textStyle)
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.widthIn(min = itemMinWidth)
                            ) {
                                Icon(
                                    painterResource(id = R.drawable.ic_checklist_battery),
                                    contentDescription = null, tint = iconColor,
                                    modifier = Modifier
                                        .width(20.dp)
                                        .rotate(-90f)
                                )
                                Text(
                                    text = if (leftBatteryConnected) "$leftBatteryPercent% ${leftBatteryVoltage}V" else "--",
                                    style = textStyle
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.widthIn(min = itemMinWidth)
                            ) {
                                Icon(
                                    painterResource(id = R.drawable.ic_checklist_battery),
                                    contentDescription = null, tint = iconColor,
                                    modifier = Modifier
                                        .width(20.dp)
                                        .rotate(-90f)
                                )
                                Text(
                                    text = if (rightBatteryConnected) "$rightBatteryPercent% ${rightBatteryVoltage}V" else "--",
                                    style = textStyle
                                )
                            }


                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.widthIn(min = itemMinWidth)
                            ) {
                                Icon(
                                    painterResource(id = R.drawable.ic_checklist_rc_battery),
                                    contentDescription = null, tint = iconColor,
                                    modifier = Modifier.width(20.dp)
                                )
                                Text(
                                    text = if (remoteBatteryConnected) "$remoteBatteryPercent%" else "--",
                                    style = textStyle
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.widthIn(min = itemMinWidth)
                            ) {
                                Icon(
                                    painterResource(id = R.drawable.ic_checklist_rc_ext_battery),
                                    contentDescription = null, tint = iconColor,
                                    modifier = Modifier.width(20.dp)
                                )
                                Text(
                                    text = if (remote2BatteryConnected) "$remote2BatteryPercent%" else "--",
                                    style = textStyle
                                )
                            }


                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.widthIn(min = itemMinWidth)
                            ) {
                                Icon(
                                    painterResource(id = R.drawable.ic_checklist_sdcard_1),
                                    contentDescription = null, tint = iconColor
                                )
                                Text(text = storageLeftSize, style = textStyle)
                            }
                        }

                        val warningColor = Color(android.graphics.Color.parseColor("#fff4990d"))
                        Row(
                            modifier = Modifier.height(30.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Spacer(modifier = Modifier.width(100.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.widthIn(min = itemMinWidth)
                            ) {
                                Icon(
                                    painterResource(id = R.drawable.ic_checklist_home_point),
                                    contentDescription = null, tint =
                                    if (returnSetStatus) iconColor else warningColor
                                )
                                if (returnSetStatus) {
                                    Text(text = stringResource(id = R.string.flcHaveSet), style = textStyle, color = Color.Black)
                                } else {
                                    Text(text = stringResource(id = R.string.flcNotSet), style = textStyle, color = warningColor)
                                }
                            }

                            var rtkStateColor = iconColor
                            var rtkStateText = stringResource(id = R.string.flcNotOpen)
                            if (!rtkEnabled) {
                                rtkStateColor = warningColor
                                rtkStateText = stringResource(id = R.string.flcNotOpen)
                            } else if (!rtkHealthy) {
                                rtkStateColor = Color.Red
                                rtkStateText = stringResource(id = R.string.flcNotConnect)
                            } else {
                                rtkStateText = stringResource(id = R.string.flcConnected)
                                rtkStateColor = Color.Green
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.widthIn(min = itemMinWidth)
                            ) {
                                Icon(
                                    painterResource(id = R.drawable.ic_checklist_rtk),
                                    contentDescription = null, tint = rtkStateColor
                                )
                                Text(
                                    text = "$rtkStateText",
                                    style = textStyle,
                                    color = rtkStateColor
                                )
                            }
                        }

                        if (remindMsgList.size > 0) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()

                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(android.graphics.Color.parseColor("#fffaeace")))
                                    .border(
                                        1.dp,
                                        Color(android.graphics.Color.parseColor("#fff0970c")),
                                        shape = RoundedCornerShape(6.dp)
                                    )
                                    .padding(6.dp)

                            ) {
                                remindMsgList.forEach {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Default.Warning,
                                            contentDescription = null,
                                            modifier = Modifier.size(12.dp),
                                            tint = Color(android.graphics.Color.parseColor("#fff0970c"))
                                        )
                                        Text(
                                            "${stringResource(id = R.string.commonRemind)}：",
                                            color = Color(android.graphics.Color.parseColor("#fff0970c")),
                                            fontSize = 12.sp
                                        )
                                        Text(
                                            it,
                                            color = Color(android.graphics.Color.parseColor("#fff0970c")),
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }
                        // 返航、限高等信息设置
                        Row(
                            modifier = Modifier
                                .height(lineHeight)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(16.dp, 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                returnCheck()
                            }
                            VerticalDivider(color = lineColor, thickness = 0.5.dp)
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(16.dp, 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                loseCheck()

                            }
                        }
                        HorizontalDivider(
                            color = lineColor,
                            thickness = 0.5.dp
                        )
                        Row(
                            modifier = Modifier
                                .height(lineHeight)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(16.dp, 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                limitHeightCheck()
                            }
                            VerticalDivider(color = lineColor, thickness = 0.5.dp)
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(16.dp, 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                limitDistanceCheck()

                            }
                        }
                        HorizontalDivider(
                            color = lineColor,
                            thickness = 0.5.dp
                        )
                        Row(
                            modifier = Modifier
                                .height(lineHeight)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(16.dp, 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                returnPointCheck()
                            }
                            VerticalDivider(color = lineColor, thickness = 0.5.dp)
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(16.dp, 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                controlTypeCheck()

                            }
                        }
                        HorizontalDivider(
                            color = lineColor,
                            thickness = 0.5.dp
                        )
                        // 电量告警
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(lineHeight)
                                .padding(16.dp, 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            BatteryAlarmCheck()
                        }
                        HorizontalDivider(
                            color = lineColor,
                            thickness = 0.5.dp
                        )
                        // 避障设置
                        AvoidAllCheck(lineHeight)
                        HorizontalDivider(
                            color = lineColor,
                            thickness = 0.5.dp
                        )
                        // 飞行媒体控制设置
                        FlyMediaCheck(lineHeight)
                    }
                    // 判断显示执行航线下一步
                    WaypointButton()
                }
            }
        }

}

@Composable
fun WaypointButton(
                   waypointMissionVm: WaypointMissionVm = WaypointMissionVmLocal.current) {

    // 航线对象
    val waypointObj by waypointMissionVm.waypointObj.collectAsState()
    // 航线执行状态
    val waypointExecStatus by waypointMissionVm.waypointExecStatus.observeAsState()
    if (waypointObj == null) {
        return
    }
    if (waypointExecStatus == 2) {
        Row(modifier = Modifier
            .fillMaxWidth()
            .height(40.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Button(onClick = {
                 waypointMissionVm.setWaypointExecStatus(3)
            },modifier = Modifier
                .height(34.dp)
                .fillMaxWidth(0.5f),
                shape = RoundedCornerShape(4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(android.graphics.Color.parseColor("#ff444444"))
                ),
                ) {
                Text(stringResource(id = R.string.commonNextStep), color = Color.White)
            }
        }

    }
//    else if (waypointExecStatus == 3) {
//        // 在外部编写，不再此处写了
//    }
}


@SuppressLint("SuspiciousIndentation")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlyMediaCheck(lineHeight:Dp) {
    val context = LocalContext.current

    var flyToLiveStreaming by remember { mutableStateOf(false) }
    var flyToRecording by remember { mutableStateOf(false) }


    DisposableEffect(Unit) {
        // 读取
        flyToLiveStreaming = SharedPreferencesManager.getBooleanData("fly_auto_live_stream", true)
        flyToRecording = SharedPreferencesManager.getBooleanData("fly_auto_recording", false)
        onDispose {

        }
    }

    Row(
        modifier = Modifier
            .height(lineHeight)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(16.dp, 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row() {
                Text(context.getString(R.string.flcTureOffLiving), style = textStyle)
            }

            Row(verticalAlignment = Alignment.CenterVertically,) {
                Switch(
                    modifier = Modifier.height(26.dp),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = Color(android.graphics.Color.parseColor("#ff19a0fd"))
                    ),
                    checked = flyToLiveStreaming, onCheckedChange = {
                        flyToLiveStreaming = it
                        SharedPreferencesManager.setBooleanData("fly_auto_live_stream",it)
                    })
            }
        }
        VerticalDivider(color = lineColor, thickness = 0.5.dp)
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(16.dp, 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row() {
                Text(context.getString(R.string.flcTureOffRecord), style = textStyle)
            }

            Row(verticalAlignment = Alignment.CenterVertically,) {
                Switch(
                    modifier = Modifier.height(26.dp),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = Color(android.graphics.Color.parseColor("#ff19a0fd"))
                    ),
                    checked = flyToRecording, onCheckedChange = {
                        flyToRecording = it
                        SharedPreferencesManager.setBooleanData("fly_auto_recording",it)
                    })
            }
        }
    }
}


@SuppressLint("SuspiciousIndentation")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AvoidAllCheck(lineHeight:Dp) {
    val context = LocalContext.current
    // 避障行为
    var avoidanceType by remember { mutableStateOf(ObstacleAvoidanceType.CLOSE) }

    // 水平避障开启状态
    var horizontalObstacleEnabled by remember { mutableStateOf(false) }
    var horizontalStopDistance by remember { mutableStateOf(0.0f) }
    var horizontalAlarmDistance by remember { mutableStateOf(0.0f) }

    // 上避障
    var upObstacleEnabled by remember { mutableStateOf(false) }
    var upStopDistance by remember { mutableStateOf(0.0f) }
    var upAlarmDistance by remember { mutableStateOf(0.0f) }
    // 下避障
    var downObstacleEnabled by remember { mutableStateOf(false) }
    var downStopDistance by remember { mutableStateOf(0.0f) }
    var downAlarmDistance by remember { mutableStateOf(0.0f) }

    var avoidanceListener: PerceptionInformationListener?= null
    DisposableEffect(Unit) {

        avoidanceListener = PerceptionInformationListener {perceptionInfo ->
            // 获取避障参数
            horizontalObstacleEnabled = perceptionInfo.isHorizontalObstacleAvoidanceEnabled
            // 水平避障告警距离
            horizontalAlarmDistance = perceptionInfo.horizontalObstacleAvoidanceWarningDistance.toFloat()
            // 水平避障刹停距离
            horizontalStopDistance = perceptionInfo.horizontalObstacleAvoidanceBrakingDistance.toFloat()

            upObstacleEnabled = perceptionInfo.isUpwardObstacleAvoidanceEnabled
            // 水平避障告警距离
            upAlarmDistance = perceptionInfo.upwardObstacleAvoidanceWarningDistance.toFloat()
            // 水平避障刹停距离
            upStopDistance = perceptionInfo.upwardObstacleAvoidanceBrakingDistance.toFloat()


            downObstacleEnabled = perceptionInfo.isDownwardObstacleAvoidanceEnabled
            // 水平避障告警距离
            downAlarmDistance = perceptionInfo.downwardObstacleAvoidanceWarningDistance.toFloat()
            // 水平避障刹停距离
            downStopDistance = perceptionInfo.downwardObstacleAvoidanceBrakingDistance.toFloat()

            // 避障行为
            PerceptionManager.getInstance().getObstacleAvoidanceType(object: CompletionCallbackWithParam<ObstacleAvoidanceType>{
                override fun onSuccess(p0: ObstacleAvoidanceType?) {
                    p0?.let {
                        avoidanceType = it
                    }
                }

                override fun onFailure(p0: IDJIError) {
                    ViewUtil.showToast(context, context.getString(R.string.loadAvoidanceFailure))
                }
            })
        }


        PerceptionManager.getInstance().addPerceptionInformationListener(avoidanceListener!!)
        onDispose {
            if (avoidanceListener != null) {
                PerceptionManager.getInstance().removePerceptionInformationListener(avoidanceListener!!)
                avoidanceListener = null
            }
            KeyManager.getInstance().cancelListen(this)
        }
    }
    
    
    Row(modifier = Modifier
        .fillMaxWidth()
        .height(lineHeight)
        .padding(16.dp, 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(modifier = Modifier, verticalAlignment = Alignment.CenterVertically) {
            Text(context.getString(R.string.flcAvoidanceBehavior), style = textStyle)

            Spacer(modifier = Modifier.width(200.dp))

            Row(){
                Box(modifier = Modifier
                    .width(40.dp)
                    .height(28.dp)
                    .border(0.5.dp, iconColor, shape = RoundedCornerShape(4.dp, 0.dp, 0.dp, 4.dp))
                    .background(
                        if (ObstacleAvoidanceType.BRAKE == avoidanceType) {
                            Color(android.graphics.Color.parseColor("#ff444444"))
                        } else {
                            Color.Transparent
                        }, shape = RoundedCornerShape(4.dp, 0.dp, 0.dp, 4.dp)
                    )
                    .clickable {
                        PerceptionManager
                            .getInstance()
                            .setObstacleAvoidanceType(
                                ObstacleAvoidanceType.BRAKE,
                                object : CompletionCallback {
                                    override fun onSuccess() {
                                        avoidanceType = ObstacleAvoidanceType.BRAKE
                                    }

                                    override fun onFailure(p0: IDJIError) {
                                        ViewUtil.showToast(
                                            context,
                                            context.getString(R.string.flcAvoidanceBehaviorFailure)
                                        )
                                    }

                                })
                    }
                    ,
                    contentAlignment = Alignment.Center
                ) {
                    Text(context.getString(R.string.flcAvoidanceBehaviorBrake), style= textStyle, color = if (ObstacleAvoidanceType.BRAKE == avoidanceType) Color.White else Color.Black)
                }
                Box(modifier = Modifier
                    .width(40.dp)
                    .height(28.dp)
                    .border(0.5.dp, iconColor, shape = RoundedCornerShape(0.dp, 4.dp, 4.dp, 0.dp))
                    .background(
                        if (ObstacleAvoidanceType.CLOSE == avoidanceType) {
                            Color(android.graphics.Color.parseColor("#ff444444"))
                        } else {
                            Color.Transparent
                        }, shape = RoundedCornerShape(0.dp, 4.dp, 4.dp, 0.dp)
                    )
                    .clickable {
                        PerceptionManager
                            .getInstance()
                            .setObstacleAvoidanceType(
                                ObstacleAvoidanceType.CLOSE,
                                object : CompletionCallback {
                                    override fun onSuccess() {
                                        avoidanceType = ObstacleAvoidanceType.CLOSE
                                    }

                                    override fun onFailure(p0: IDJIError) {
                                        ViewUtil.showToast(
                                            context,
                                            context.getString(R.string.flcAvoidanceBehaviorFailure)
                                        )
                                    }

                                })
                    },
                    contentAlignment = Alignment.Center) {
                    Text(context.getString(R.string.flcAvoidanceBehaviorClose),style= textStyle, color = if (ObstacleAvoidanceType.CLOSE == avoidanceType) Color.White else Color.Black)
                }
            }
        }
    }
    HorizontalDivider(
        color = lineColor,
        thickness = 0.5.dp
    )
    Row(modifier = Modifier
        .fillMaxWidth()
        .height(lineHeight)
        .padding(16.dp, 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.width(260.dp)) {
            Text(context.getString(R.string.flcAvoidanceHorizontal), style = textStyle)
//            Spacer(modifier = Modifier.width(120.dp))
            Box(modifier = Modifier
                .width(38.dp)
                .height(24.dp)
                .border(
                    0.5.dp,
                    if (horizontalObstacleEnabled) Color(android.graphics.Color.parseColor("#ff007bff")) else iconColor,
                    shape = RoundedCornerShape(4.dp)
                )
                .clickable {
                    PerceptionManager
                        .getInstance()
                        .setObstacleAvoidanceEnabled(
                            !horizontalObstacleEnabled,
                            PerceptionDirection.HORIZONTAL,
                            object : CompletionCallback {
                                override fun onSuccess() {
                                }

                                override fun onFailure(p0: IDJIError) {
                                }
                            })
                },
                contentAlignment = Alignment.Center
            ){
                if (horizontalObstacleEnabled) {
                    Image(painter = painterResource(id = R.drawable.ic_checklist_vision_active),
                        modifier = Modifier.size(20.dp),
                        contentDescription = null)
                } else {
                    Image(painter = painterResource(id = R.drawable.ic_checklist_vision_dark),
                        modifier = Modifier.size(20.dp),
                        contentDescription = null)
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (horizontalObstacleEnabled) {
                Text("${context.getString(R.string.flcAvoidanceBehaviorBrake)}：${horizontalStopDistance}m", style = otherTextStyle)
                Spacer(modifier = Modifier.width(16.dp))
            }
            Text("${context.getString(R.string.flcAvoidanceBehaviorAlarm)}：${horizontalAlarmDistance}m", style = otherTextStyle)
            Spacer(modifier = Modifier.width(16.dp))

            if (horizontalObstacleEnabled) {
                RangeSlider(modifier = Modifier.width(160.dp),
                    value = horizontalStopDistance..horizontalAlarmDistance,
                    onValueChange = {
                    var left = BigDecimal(it.start.toDouble()).setScale(1, RoundingMode.HALF_UP).toFloat()
                    var right = BigDecimal(it.endInclusive.toDouble()).setScale(1, RoundingMode.HALF_UP).toFloat()
                    if (right == horizontalAlarmDistance && left != horizontalStopDistance) {
                        if (left >= 10) {
                            left = 10f
                        }
                        if (left >= right -1) {
                            left = right-1
                        }
                    }
                    if (right != horizontalAlarmDistance && left == horizontalStopDistance) {
                        if (right <= left+1) {
                            right = left+1
                        }
                    }
                    horizontalStopDistance = BigDecimal(left.toDouble()).setScale(1, RoundingMode.HALF_UP).toFloat()
                    horizontalAlarmDistance = BigDecimal(right.toDouble()).setScale(1, RoundingMode.HALF_UP).toFloat()
                }, valueRange = 1f..40f,
                    onValueChangeFinished = {
                        PerceptionManager.getInstance()
                            .setObstacleAvoidanceBrakingDistance(horizontalStopDistance.toDouble(), PerceptionDirection.HORIZONTAL, object: CompletionCallback{
                                override fun onSuccess() {
                                }

                                override fun onFailure(p0: IDJIError) {
                                }

                            })
                        PerceptionManager.getInstance().setObstacleAvoidanceWarningDistance(horizontalAlarmDistance.toDouble(), PerceptionDirection.HORIZONTAL, object: CompletionCallback{
                            override fun onSuccess() {
                            }

                            override fun onFailure(p0: IDJIError) {
                            }

                        })
                    }, track = {rangeSliderState ->
                        CustomTrack(
                            colors = SliderDefaults.colors(
                                activeTrackColor = Color(android.graphics.Color.parseColor("#fff29708"))
                            ),
                            rangeSliderState = rangeSliderState,
                            modifier = Modifier.height(1.dp)
                        )
                    }, startThumb =
                    {
                        Image(painter = painterResource(id = R.drawable.ic_slider_block_red), contentDescription = null)
                    },
                    endThumb = {
                        Image(painter = painterResource(id = R.drawable.ic_slider_block_orange), contentDescription = null)
                    })
            } else {
                Slider(modifier = Modifier.width(160.dp),
                    value = horizontalAlarmDistance, valueRange = 1f..40f, onValueChange = {
                    if (it <= horizontalStopDistance+1) {
                        horizontalAlarmDistance = BigDecimal((horizontalStopDistance+1).toDouble()).setScale(1,RoundingMode.HALF_UP).toFloat()
                    } else {
                        horizontalAlarmDistance = BigDecimal(it.toDouble()).setScale(1,RoundingMode.HALF_UP).toFloat()
                    }
                        PerceptionManager.getInstance().setObstacleAvoidanceWarningDistance(horizontalAlarmDistance.toDouble(), PerceptionDirection.HORIZONTAL, object: CompletionCallback{
                            override fun onSuccess() {
                            }

                            override fun onFailure(p0: IDJIError) {
                            }

                        })
                }, colors = SliderDefaults.colors(
                        activeTrackColor = Color(android.graphics.Color.parseColor("#fff29708"))
                    ), thumb = {
                        Image(painter = painterResource(id = R.drawable.ic_slider_block_orange), contentDescription = null)
                    },track = {
                        CustomTrack(
                            colors = SliderDefaults.colors(
                                activeTrackColor = Color(android.graphics.Color.parseColor("#fff29708"))
                            ),
                            sliderState = it,
                        )
                    })
            }


        }
    }
    HorizontalDivider(
        color = lineColor,
        thickness = 0.5.dp
    )
    Row(modifier = Modifier
        .fillMaxWidth()
        .height(lineHeight)
        .padding(16.dp, 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.width(260.dp)) {
            Text(context.getString(R.string.flcAvoidanceBehaviorUp), style = textStyle)
//            Spacer(modifier = Modifier.width(120.dp))
            Box(modifier = Modifier
                .width(38.dp)
                .height(24.dp)
                .border(
                    0.5.dp,
                    if (upObstacleEnabled) Color(android.graphics.Color.parseColor("#ff007bff")) else iconColor,
                    shape = RoundedCornerShape(4.dp)
                )
                .clickable {
                    PerceptionManager
                        .getInstance()
                        .setObstacleAvoidanceEnabled(
                            !upObstacleEnabled,
                            PerceptionDirection.UPWARD,
                            object : CompletionCallback {
                                override fun onSuccess() {
                                }

                                override fun onFailure(p0: IDJIError) {
                                }
                            })
                },
                contentAlignment = Alignment.Center
            ){
                if (upObstacleEnabled) {
                    Image(painter = painterResource(id = R.drawable.ic_checklist_vision_active),
                        modifier = Modifier.size(20.dp),
                        contentDescription = null)
                } else {
                    Image(painter = painterResource(id = R.drawable.ic_checklist_vision_dark),
                        modifier = Modifier.size(20.dp),
                        contentDescription = null)
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (upObstacleEnabled) {
                Text("${context.getString(R.string.flcAvoidanceBehaviorBrake)}：${upStopDistance}m", style = otherTextStyle)
                Spacer(modifier = Modifier.width(16.dp))
            }
            Text("${context.getString(R.string.flcAvoidanceBehaviorAlarm)}：${upAlarmDistance}m", style = otherTextStyle)
            Spacer(modifier = Modifier.width(16.dp))

            if (upObstacleEnabled) {
                RangeSlider(modifier = Modifier.width(160.dp),
                    value = upStopDistance..upAlarmDistance,
                    onValueChange = {
                        var left = BigDecimal(it.start.toDouble()).setScale(1, RoundingMode.HALF_UP).toFloat()
                        var right = BigDecimal(it.endInclusive.toDouble()).setScale(1, RoundingMode.HALF_UP).toFloat()
                        if (right == upAlarmDistance && left != upStopDistance) {
                            if (left >= 10) {
                                left = 10f
                            }
                            if (left >= right -1) {
                                left = right-1
                            }
                        }
                        if (right != upAlarmDistance && left == upStopDistance) {
                            if (right <= left+1) {
                                right = left+1
                            }
                        }
                        upStopDistance = BigDecimal(left.toDouble()).setScale(1, RoundingMode.HALF_UP).toFloat()
                        upAlarmDistance = BigDecimal(right.toDouble()).setScale(1, RoundingMode.HALF_UP).toFloat()
                    }, valueRange = 1f..30f,
                    onValueChangeFinished = {
                        PerceptionManager.getInstance()
                            .setObstacleAvoidanceBrakingDistance(upStopDistance.toDouble(), PerceptionDirection.UPWARD, object: CompletionCallback{
                                override fun onSuccess() {
                                }

                                override fun onFailure(p0: IDJIError) {
                                }

                            })
                        PerceptionManager.getInstance().setObstacleAvoidanceWarningDistance(upAlarmDistance.toDouble(), PerceptionDirection.UPWARD, object: CompletionCallback{
                            override fun onSuccess() {
                            }

                            override fun onFailure(p0: IDJIError) {
                            }

                        })
                    }, track = {rangeSliderState ->
                        CustomTrack(
                            colors = SliderDefaults.colors(
                                activeTrackColor = Color(android.graphics.Color.parseColor("#fff29708"))
                            ),
                            rangeSliderState = rangeSliderState,
                            modifier = Modifier.height(1.dp)
                        )
                    }, startThumb =
                    {
                        Image(painter = painterResource(id = R.drawable.ic_slider_block_red), contentDescription = null)
                    },
                    endThumb = {
                        Image(painter = painterResource(id = R.drawable.ic_slider_block_orange), contentDescription = null)
                    })
            } else {
                Slider(modifier = Modifier.width(160.dp),
                    value = upAlarmDistance, valueRange = 1f..30f, onValueChange = {
                        if (it <= upStopDistance+1) {
                            upAlarmDistance = BigDecimal((upStopDistance+1).toDouble()).setScale(1,RoundingMode.HALF_UP).toFloat()
                        } else {
                            upAlarmDistance = BigDecimal(it.toDouble()).setScale(1,RoundingMode.HALF_UP).toFloat()
                        }
                        PerceptionManager.getInstance().setObstacleAvoidanceWarningDistance(upAlarmDistance.toDouble(), PerceptionDirection.UPWARD, object: CompletionCallback{
                            override fun onSuccess() {
                            }

                            override fun onFailure(p0: IDJIError) {
                            }

                        })
                    }, colors = SliderDefaults.colors(
                        activeTrackColor = Color(android.graphics.Color.parseColor("#fff29708"))
                    ), thumb = {
                        Image(painter = painterResource(id = R.drawable.ic_slider_block_orange), contentDescription = null)
                    },track = {
                        CustomTrack(
                            colors = SliderDefaults.colors(
                                activeTrackColor = Color(android.graphics.Color.parseColor("#fff29708"))
                            ),
                            sliderState = it,
                        )
                    })
            }


        }
    }
    HorizontalDivider(
        color = lineColor,
        thickness = 0.5.dp
    )
    Row(modifier = Modifier
        .fillMaxWidth()
        .height(lineHeight)
        .padding(16.dp, 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.width(260.dp)) {
            Text(context.getString(R.string.flcAvoidanceBehaviorDown), style = textStyle)
            Box(modifier = Modifier
                .width(38.dp)
                .height(24.dp)
                .border(
                    0.5.dp,
                    if (downObstacleEnabled) Color(android.graphics.Color.parseColor("#ff007bff")) else iconColor,
                    shape = RoundedCornerShape(4.dp)
                )
                .clickable {
                    PerceptionManager
                        .getInstance()
                        .setObstacleAvoidanceEnabled(
                            !downObstacleEnabled,
                            PerceptionDirection.DOWNWARD,
                            object : CompletionCallback {
                                override fun onSuccess() {
                                }

                                override fun onFailure(p0: IDJIError) {
                                }
                            })
                },
                contentAlignment = Alignment.Center
            ){
                if (downObstacleEnabled) {
                    Image(painter = painterResource(id = R.drawable.ic_checklist_vision_active),
                        modifier = Modifier.size(20.dp),
                        contentDescription = null)
                } else {
                    Image(painter = painterResource(id = R.drawable.ic_checklist_vision_dark),
                        modifier = Modifier.size(20.dp),
                        contentDescription = null)
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (downObstacleEnabled) {
                Text("${context.getString(R.string.flcAvoidanceBehaviorBrake)}：${downStopDistance}m", style = otherTextStyle)
                Spacer(modifier = Modifier.width(16.dp))
            }
            Text("${context.getString(R.string.flcAvoidanceBehaviorAlarm)}：${downAlarmDistance}m", style = otherTextStyle)
            Spacer(modifier = Modifier.width(16.dp))

            if (downObstacleEnabled) {
                RangeSlider(modifier = Modifier.width(160.dp),
                    value = downStopDistance..downAlarmDistance,
                    onValueChange = {
                        var left = BigDecimal(it.start.toDouble()).setScale(1, RoundingMode.HALF_UP).toFloat()
                        var right = BigDecimal(it.endInclusive.toDouble()).setScale(1, RoundingMode.HALF_UP).toFloat()
                        if (right == downAlarmDistance && left != downStopDistance) {
                            if (left >= 3) {
                                left = 3f
                            }
                            if (left >= right -0.5) {
                                left = (right-0.5).toFloat()
                            }
                        }
                        if (right != downAlarmDistance && left == downStopDistance) {
                            if (right <= left+0.5) {
                                right = (left+0.5).toFloat()
                            }
                        }
                        downStopDistance = BigDecimal(left.toDouble()).setScale(1, RoundingMode.HALF_UP).toFloat()
                        downAlarmDistance = BigDecimal(right.toDouble()).setScale(1, RoundingMode.HALF_UP).toFloat()
                    }, valueRange = 0.5f..30f,
                    onValueChangeFinished = {
                        PerceptionManager.getInstance()
                            .setObstacleAvoidanceBrakingDistance(downStopDistance.toDouble(), PerceptionDirection.DOWNWARD, object: CompletionCallback{
                                override fun onSuccess() {
                                }

                                override fun onFailure(p0: IDJIError) {
                                }

                            })
                        PerceptionManager.getInstance().setObstacleAvoidanceWarningDistance(downAlarmDistance.toDouble(), PerceptionDirection.DOWNWARD, object: CompletionCallback{
                            override fun onSuccess() {
                            }

                            override fun onFailure(p0: IDJIError) {
                            }

                        })
                    }, track = {rangeSliderState ->
                        CustomTrack(
                            colors = SliderDefaults.colors(
                                activeTrackColor = Color(android.graphics.Color.parseColor("#fff29708"))
                            ),
                            rangeSliderState = rangeSliderState,
                            modifier = Modifier.height(1.dp)
                        )
                    }, startThumb =
                    {
                        Image(painter = painterResource(id = R.drawable.ic_slider_block_red), contentDescription = null)
                    },
                    endThumb = {
                        Image(painter = painterResource(id = R.drawable.ic_slider_block_orange), contentDescription = null)
                    })
            } else {
                Slider(modifier = Modifier.width(160.dp),
                    value = downAlarmDistance, valueRange = 0.5f..30f, onValueChange = {
                        if (it <= downStopDistance+0.5) {
                            downAlarmDistance = BigDecimal((downStopDistance+0.5)).setScale(1,RoundingMode.HALF_UP).toFloat()
                        } else {
                            downAlarmDistance = BigDecimal(it.toDouble()).setScale(1,RoundingMode.HALF_UP).toFloat()
                        }
                        PerceptionManager.getInstance().setObstacleAvoidanceWarningDistance(downAlarmDistance.toDouble(), PerceptionDirection.DOWNWARD, object: CompletionCallback{
                            override fun onSuccess() {
                            }

                            override fun onFailure(p0: IDJIError) {
                            }

                        })
                    }, colors = SliderDefaults.colors(
                        activeTrackColor = Color(android.graphics.Color.parseColor("#fff29708"))
                    ), thumb = {
                        Image(painter = painterResource(id = R.drawable.ic_slider_block_orange), contentDescription = null)
                    },track = {
                        CustomTrack(
                            colors = SliderDefaults.colors(
                                activeTrackColor = Color(android.graphics.Color.parseColor("#fff29708"))
                            ),
                            sliderState = it,
                        )
                    })
            }


        }
    }
    HorizontalDivider(
        color = lineColor,
        thickness = 0.5.dp
    )
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomTrack(
    sliderState: SliderState,
    modifier: Modifier = Modifier,
    colors: SliderColors = SliderDefaults.colors(),
    enabled: Boolean = true
) {
    val inactiveTrackColor = trackColor(enabled, active = false, colors)
    val activeTrackColor = trackColor(enabled, active = true, colors)
    val inactiveTickColor = trackColor(enabled, active = false, colors)
    val activeTickColor = trackColor(enabled, active = true, colors)
    Canvas(
        modifier
            .fillMaxWidth()
            .height(2.dp)
    ) {
        drawTrack(
            stepsToTickFractions(sliderState.steps),
            0f,
            calcFraction(
                sliderState.valueRange.start,
                sliderState.valueRange.endInclusive,
                sliderState.value.coerceIn(sliderState.valueRange.start, sliderState.valueRange.endInclusive)
            ),
            inactiveTrackColor,
            activeTrackColor,
            inactiveTickColor,
            activeTickColor
        )
    }
}

/**
 * 自定义电量告警
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatteryAlarmCheck() {
    var sliderPosition by remember { mutableStateOf(10f..50f) }

    val context = LocalContext.current

    DisposableEffect(Unit) {
        // 低电量
        KeyManager.getInstance().listen(KeyTools.createKey(FlightControllerKey.KeyLowBatteryWarningThreshold),this,) {
                _,p ->
            p?.let{
                sliderPosition = sliderPosition.start..it.toFloat()
            }
        }
        // 严重低电量
        KeyManager.getInstance().listen(KeyTools.createKey(FlightControllerKey.KeySeriousLowBatteryWarningThreshold),this,) {
                _,p ->
            p?.let{
                sliderPosition = it.toFloat()..sliderPosition.endInclusive
            }
        }
        onDispose {
            KeyManager.getInstance().cancelListen(this)
        }
    }

    Row() {
        Text(context.getString(R.string.flcCustomBatteryAlarm), style = textStyle)
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("${context.getString(R.string.flcBatterySevereLow)}：${sliderPosition.start.toInt()}%", style = otherTextStyle)
        Spacer(modifier = Modifier.width(16.dp))
        Text("${context.getString(R.string.flcBatteryLow)}：${sliderPosition.endInclusive.toInt()}%",style = otherTextStyle)
        Spacer(modifier = Modifier.width(16.dp))
        RangeSlider(modifier = Modifier.width(160.dp),value = sliderPosition, onValueChange = {
            var left = it.start
            var right = it.endInclusive
            if (right >= 50) {
                right = 50f
            }
            if (right <= 15) {
                right = 15f
            }
            if (left >= right) {
                left = right
            }
            sliderPosition = left..right
        }, valueRange = 10f..50f,
            onValueChangeFinished = {
            // 变化范围完成后的操作，最终操作
                KeyManager.getInstance().setValue(KeyTools.createKey(FlightControllerKey.KeyLowBatteryWarningThreshold), sliderPosition.endInclusive.toInt(), object:CompletionCallback{
                    override fun onSuccess() {
                    }

                    override fun onFailure(p0: IDJIError) {
                    }
                })
                KeyManager.getInstance().setValue(KeyTools.createKey(FlightControllerKey.KeySeriousLowBatteryWarningThreshold), sliderPosition.start.toInt(), object:CompletionCallback{
                    override fun onSuccess() {
                    }
                    override fun onFailure(p0: IDJIError) {
                    }
                })
        }, track = {rangeSliderState ->
            CustomTrack(
                colors = SliderDefaults.colors(
                    activeTrackColor = Color(android.graphics.Color.parseColor("#fff29708"))
                ),
                rangeSliderState = rangeSliderState,
                modifier = Modifier.height(1.dp)
            )
        }, startThumb = {
            Image(painter = painterResource(id = R.drawable.ic_slider_block_red), contentDescription = null)
        },endThumb = {
            Image(painter = painterResource(id = R.drawable.ic_slider_block_orange), contentDescription = null)
        })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomTrack(rangeSliderState: RangeSliderState,
                modifier: Modifier = Modifier,
                colors: SliderColors = SliderDefaults.colors(),
                enabled: Boolean = true) {
    val inactiveTrackColor = trackColor(enabled, active = false, colors)
    val activeTrackColor = trackColor(enabled, active = true, colors)
    val inactiveTickColor = trackColor(enabled, active = false, colors)
    val activeTickColor = trackColor(enabled, active = true, colors)
    Canvas(
        modifier
            .fillMaxWidth()
            .height(2.dp)
    ) {
        drawTrack(
            stepsToTickFractions(rangeSliderState.steps),
            calcFraction(
                rangeSliderState.valueRange.start,
                rangeSliderState.valueRange.endInclusive,
                rangeSliderState.activeRangeStart
            ),
            calcFraction(
                rangeSliderState.valueRange.start,
                rangeSliderState.valueRange.endInclusive,
                rangeSliderState.activeRangeEnd
            ),
            inactiveTrackColor,
            activeTrackColor,
            inactiveTickColor,
            activeTickColor
        )
    }
}

private fun calcFraction(a: Float, b: Float, pos: Float) =
    (if (b - a == 0f) 0f else (pos - a) / (b - a)).coerceIn(0f, 1f)
private fun stepsToTickFractions(steps: Int): FloatArray {
    return if (steps == 0) floatArrayOf() else FloatArray(steps + 2) { it.toFloat() / (steps + 1) }
}

fun trackColor(enabled: Boolean, active: Boolean, colors: SliderColors): Color =
    if (enabled) {
        if (active) colors.activeTrackColor else colors.inactiveTrackColor
    } else {
        if (active) colors.disabledActiveTrackColor else colors.disabledInactiveTrackColor
    }


private fun DrawScope.drawTrack(
    tickFractions: FloatArray,
    activeRangeStart: Float,
    activeRangeEnd: Float,
    inactiveTrackColor: Color,
    activeTrackColor: Color,
    inactiveTickColor: Color,
    activeTickColor: Color
) {
    val isRtl = layoutDirection == LayoutDirection.Rtl
    val sliderLeft = Offset(0f, center.y)
    val sliderRight = Offset(size.width, center.y)
    val sliderStart = if (isRtl) sliderRight else sliderLeft
    val sliderEnd = if (isRtl) sliderLeft else sliderRight
    val tickSize = 2.dp.toPx()
    val trackStrokeWidth = 2.dp.toPx()
    drawLine(
        inactiveTrackColor,
        sliderStart,
        sliderEnd,
        trackStrokeWidth,
        StrokeCap.Round
    )
    val sliderValueEnd = Offset(
        sliderStart.x +
                (sliderEnd.x - sliderStart.x) * activeRangeEnd,
        center.y
    )

    val sliderValueStart = Offset(
        sliderStart.x +
                (sliderEnd.x - sliderStart.x) * activeRangeStart,
        center.y
    )

    drawLine(
        Color.Red,
        sliderStart,
        sliderValueStart,
        trackStrokeWidth,
        StrokeCap.Round
    )

    drawLine(
        activeTrackColor,
        sliderValueStart,
        sliderValueEnd,
        trackStrokeWidth,
        StrokeCap.Round
    )

    for (tick in tickFractions) {
        val outsideFraction = tick > activeRangeEnd || tick < activeRangeStart
        drawCircle(
            color = if (outsideFraction) inactiveTickColor else activeTickColor,
            center = Offset(lerp(sliderStart, sliderEnd, tick).x, center.y),
            radius = tickSize / 2f
        )
    }
}

@Composable
fun returnPointCheck() {
    val context = LocalContext.current
    val locationVm = LocationVmLocal.current
    val rcLocation by locationVm.rcLocation.observeAsState(null);

    DisposableEffect(Unit) {
        // 存储状态
        KeyManager.getInstance().listen(KeyTools.createKey(FlightControllerKey.KeyGoHomeHeightRange),this,) {
                _,p ->
            p?.let{

            }
        }
        onDispose {
            KeyManager.getInstance().cancelListen(this)
        }
    }

    Row() {
        Text(context.getString(R.string.flcReturnPoint), style = textStyle)
    }

    Row(verticalAlignment = Alignment.CenterVertically,) {
        Box(modifier = Modifier
            .size(40.dp, 28.dp)
            .clip(RoundedCornerShape(6.dp))
            .border(1.dp, iconColor, shape = RoundedCornerShape(6.dp))
            .clickable {
                // 飞机
                KeyManager
                    .getInstance()
                    .performAction(
                        KeyTools.createKey(FlightControllerKey.KeyHomeLocationUsingCurrentAircraftLocation),
                        object : CompletionCallbackWithParam<EmptyMsg> {
                            override fun onSuccess(p0: EmptyMsg?) {
                                ViewUtil.showToast(context, context.getString(R.string.returnPointSetSuccess))
                            }

                            override fun onFailure(p0: IDJIError) {
                                ViewUtil.showToast(context, context.getString(R.string.returnPointSetFailure))
                            }
                        })
            },
            contentAlignment = Alignment.Center) {
            Icon(modifier = Modifier.size(24.dp), painter = painterResource(id = R.drawable.ic_checklist_home_point_drone), contentDescription = null)
        }

        Spacer(modifier = Modifier.width(10.dp))
        Box(modifier = Modifier
            .size(40.dp, 28.dp)
            .clip(RoundedCornerShape(6.dp))
            .border(1.dp, iconColor, shape = RoundedCornerShape(6.dp))
            .clickable {
                if (rcLocation == null) {
                    ViewUtil.showToast(context, context.getString(R.string.returnPointSetFailureNoRcLocation))
                    return@clickable
                }
                KeyManager
                    .getInstance()
                    .setValue(KeyTools.createKey(FlightControllerKey.KeyHomeLocation),
                        LocationCoordinate2D(rcLocation!!.latitude, rcLocation!!.longitude),


                        object : CompletionCallback {
                            override fun onSuccess() {
                                ViewUtil.showToast(context, context.getString(R.string.returnPointSetSuccess))
                            }

                            override fun onFailure(p0: IDJIError) {
                                ViewUtil.showToast(context, context.getString(R.string.returnPointSetFailure))
                            }
                        })
            }, contentAlignment = Alignment.Center) {
            Icon(modifier = Modifier.size(24.dp), painter = painterResource(id = R.drawable.ic_checklist_rc_type), contentDescription = null)
        }
    }
}

fun setControlType(context: Context, action:ControlMode, setAction:() -> Unit) {
    KeyManager.getInstance().setValue(KeyTools.createKey(RemoteControllerKey.KeyControlMode), action, object: CompletionCallback{
        override fun onSuccess() {
            setAction()
            ViewUtil.showToast(context, context.getString(R.string.rcModelSetSuccess))
        }

        override fun onFailure(p0: IDJIError) {
            ViewUtil.showToast(context, p0.description())
        }

    })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun controlTypeCheck() {

    var controlType by remember { mutableStateOf("") }

    val context = LocalContext.current

    DisposableEffect(Unit) {
        // 存储状态
        KeyManager.getInstance().getValue(KeyTools.createKey(RemoteControllerKey.KeyControlMode), object:CompletionCallbackWithParam<ControlMode> {
            override fun onSuccess(p0: ControlMode?) {
                when(p0) {
                    ControlMode.CH -> controlType = context.getString(R.string.flcControlStickModeCH)
                    ControlMode.USA -> controlType = context.getString(R.string.flcControlStickModeUSA)
                    ControlMode.JP -> controlType = context.getString(R.string.flcControlStickModeJP)
                    else -> controlType = ""
                }
            }

            override fun onFailure(p0: IDJIError) {
            }


        })


        onDispose {
        }
    }

    var downOpen by remember{ mutableStateOf(false)}
    Text(context.getString(R.string.flcControlStickMode), style = textStyle)

    Box() {
        Row(modifier = Modifier
            .width(160.dp)
            .height(28.dp)
            .background(
                Color(android.graphics.Color.parseColor("#fff0f0f0")),
                shape = RoundedCornerShape(4.dp)
            )
            .clickable {
                downOpen = true
            }
            .padding(10.dp, 0.dp)
            , verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(controlType, style = textStyle)
            ExposedDropdownMenuDefaults.TrailingIcon(expanded = downOpen)
        }
        DropdownMenu(
            expanded = downOpen,
            onDismissRequest = {
                downOpen = false
            },
        ) {
            DropdownMenuItem(text = {
                Text(context.getString(R.string.flcControlStickModeCH))
            }, onClick = {
                setControlType(context, ControlMode.CH) {
                    controlType = context.getString(R.string.flcControlStickModeCH)
                }
                downOpen = false
            })

            DropdownMenuItem(text = {
                Text(context.getString(R.string.flcControlStickModeUSA))
            }, onClick = {
                setControlType(context, ControlMode.USA) {
                    controlType = context.getString(R.string.flcControlStickModeUSA)
                }
                downOpen = false
            })
            DropdownMenuItem(text = {
                Text(context.getString(R.string.flcControlStickModeJP))
            }, onClick = {
                setControlType(context, ControlMode.JP) {
                    controlType = context.getString(R.string.flcControlStickModeJP)
                }
                downOpen = false
            })
        }
    }
}

fun setLimitHeight(context: Context, targetHeight: Int?, setHeight: (validHeight:Int) -> Unit) {

    if (targetHeight == null) {
        ViewUtil.showToast(context, context.getString(R.string.invalidLimitHeight))
        return
    }
    KeyManager.getInstance().setValue(KeyTools.createKey(FlightControllerKey.KeyHeightLimit), targetHeight, object: CompletionCallback{
        override fun onSuccess() {
            setHeight(targetHeight)
            ViewUtil.showToast(context, context.getString(R.string.limitHeightSetSuccess))

        }

        override fun onFailure(p0: IDJIError) {
            ViewUtil.showToast(context, p0.description())
        }

    })
}
@Composable
fun limitHeightCheck() {
    var limitHeightStr by remember { mutableStateOf("") }

    var limitHeight by remember { mutableStateOf(0) }

    var limitHeightMin by remember { mutableStateOf(0) }
    var limitHeightMax by remember { mutableStateOf(0) }
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
// 用于防抖
    var debounceJob by remember { mutableStateOf<Job?>(null) }
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    fun checkSetHeight(targetHeight:Int) {
        var toChangeHeight = targetHeight
        if (targetHeight < limitHeightMin) {
            toChangeHeight = limitHeightMin

        } else if (targetHeight > limitHeightMax) {
            toChangeHeight = limitHeightMax

        }
        if (toChangeHeight == limitHeight) {
            limitHeightStr = limitHeight.toString()
            return;
        }
        setLimitHeight(context, toChangeHeight) {
            limitHeight = it
            limitHeightStr = it.toString()
        }
    }
    DisposableEffect(Unit) {
        // 存储状态
        KeyManager.getInstance().listen(KeyTools.createKey(FlightControllerKey.KeyHeightLimitRange),this,) {
                _,p ->
            p?.let{
                limitHeightMin = it.min
                limitHeightMax = it.max
            }
        }
        KeyManager.getInstance().listen(KeyTools.createKey(FlightControllerKey.KeyHeightLimit),this,) {
                _,p ->
            p?.let{
                limitHeight = p
            }
        }
        onDispose {
            KeyManager.getInstance().cancelListen(this)
        }
    }
    LaunchedEffect(limitHeight) {
        limitHeightStr = limitHeight.toString()
    }

    Row() {
        Text(context.getString(R.string.flcHighLimit), style = textStyle)
        Text("(${limitHeightMin}m~${limitHeightMax}m)", style = otherTextStyle)
    }

    Row(verticalAlignment = Alignment.CenterVertically,) {
        Text(text = "-100",
            modifier = Modifier
                .size(36.dp, 28.dp)
                .background(
                    Color(android.graphics.Color.parseColor("#ffe5e5e5")),
                    shape = RoundedCornerShape(4.dp, 0.dp, 0.dp, 4.dp)
                )
                .clickable {
                    checkSetHeight(limitHeight - 100)
                },
            fontSize = 12.sp, lineHeight = 28.sp, textAlign = TextAlign.Center,color = Color(android.graphics.Color.parseColor("#ff444444")))
        Spacer(modifier = Modifier.width(1.dp))
        Text(text = "-10",
            modifier = Modifier
                .size(36.dp, 28.dp)
                .background(
                    Color(android.graphics.Color.parseColor("#ffe5e5e5")),
                    shape = RoundedCornerShape(0.dp, 4.dp, 4.dp, 0.dp)
                )
                .clickable {
                    checkSetHeight(limitHeight - 10)
                },
            fontSize = 12.sp, lineHeight = 28.sp, textAlign = TextAlign.Center,color = Color(android.graphics.Color.parseColor("#ff444444")))
        Spacer(modifier = Modifier.width(4.dp))
        Box(modifier = Modifier
            .size(38.dp, 28.dp)
            .background(
                Color(android.graphics.Color.parseColor("#fff0f0f0")),
                shape = RoundedCornerShape(4.dp)
            )
            .align(Alignment.CenterVertically)
            .padding(start = 6.dp),
            contentAlignment = Alignment.Center){
            BasicTextField(value = limitHeightStr, onValueChange = {
                limitHeightStr = it
                debounceJob?.cancel()
                debounceJob = coroutineScope.launch {
                    delay(500)
                    if (it.isEmpty()) {
                        return@launch
                    }
                    val targetValue = it.toIntOrNull()
                    if (targetValue == null) {
                        return@launch
                    }
                    if (targetValue < limitHeightMin || targetValue > limitHeightMax) {
                        return@launch
                    }
                    checkSetHeight(targetValue)
                }
            }, modifier = Modifier.horizontalScroll(scrollState, enabled=false).fillMaxWidth().onFocusChanged{
                if (!it.isFocused) {
                    try {
                        checkSetHeight(limitHeightStr.toIntOrNull() ?: limitHeight)
                    } catch (e: Exception) {
                    }
                }
            },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                keyboardActions = KeyboardActions(
                    onDone = {
                        focusManager.clearFocus()
                    }
                ))
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = "+10",
            modifier = Modifier
                .size(36.dp, 28.dp)
                .background(
                    Color(android.graphics.Color.parseColor("#ffe5e5e5")),
                    shape = RoundedCornerShape(4.dp, 0.dp, 0.dp, 4.dp)
                )
                .clickable {
                    checkSetHeight(limitHeight + 10)
                },
            fontSize = 12.sp, lineHeight = 28.sp, textAlign = TextAlign.Center,color = Color(android.graphics.Color.parseColor("#ff444444")))
        Spacer(modifier = Modifier.width(1.dp))
        Text(text = "+100",
            modifier = Modifier
                .size(36.dp, 28.dp)
                .background(
                    Color(android.graphics.Color.parseColor("#ffe5e5e5")),
                    shape = RoundedCornerShape(0.dp, 4.dp, 4.dp, 0.dp)
                )
                .clickable {
                    checkSetHeight(limitHeight + 100)
                },
            fontSize = 12.sp, lineHeight = 28.sp, textAlign = TextAlign.Center,color = Color(android.graphics.Color.parseColor("#ff444444")))
    }
}

fun setDistanceLimit(context: Context, target: Int?, setHeight: (validHeight:Int) -> Unit) {

    if (target == null) {
        ViewUtil.showToast(context, context.getString(R.string.invalidLimitDistance))
        return
    }
    KeyManager.getInstance().setValue(KeyTools.createKey(FlightControllerKey.KeyDistanceLimit), target, object: CompletionCallback{
        override fun onSuccess() {
            setHeight(target)
            ViewUtil.showToast(context, context.getString(R.string.limitDistanceSetSuccess))

        }

        override fun onFailure(p0: IDJIError) {
            ViewUtil.showToast(context, p0.description())
        }

    })
}

@Composable
fun limitDistanceCheck() {
    var limitDistanceState by remember { mutableStateOf(false) }
    var limitDistance by remember { mutableStateOf("") }

    var limitDistanceSource by remember {mutableStateOf<Int?>(null)}
    var limitDistanceMin by remember { mutableStateOf("") }
    var limitDistanceMax by remember { mutableStateOf("") }

    val context = LocalContext.current

    val focusManager = LocalFocusManager.current
    // 用于防抖
    var debounceJob by remember { mutableStateOf<Job?>(null) }
    val coroutineScope = rememberCoroutineScope()

    val scrollState = rememberScrollState()

    fun checkSetDistance(targetDistance:Int?) {
            var doDistance = targetDistance
            if (targetDistance == null) {
                doDistance = limitDistanceSource
            } else if (targetDistance < limitDistanceMin.toInt()) {
                doDistance = limitDistanceMin.toInt()
            } else if (targetDistance > limitDistanceMax.toInt()) {
                doDistance = limitDistanceMax.toInt()
            }
            if (doDistance == null) {
                limitDistance = ""
                return
            }
            if (doDistance == limitDistanceSource) {
                limitDistance = doDistance.toString()
                return
            }
            setDistanceLimit(context, doDistance) { v ->
                limitDistance = v.toString()
            }

    }

    DisposableEffect(Unit) {
        KeyManager.getInstance().listen(KeyTools.createKey(FlightControllerKey.KeyDistanceLimitRange),this,) {
                _,p ->
            p?.let{
                limitDistanceMin = it.min.toString()
                limitDistanceMax = it.max.toString()
            }
        }
        KeyManager.getInstance().listen(KeyTools.createKey(FlightControllerKey.KeyDistanceLimit),this,) {
                _,p ->
            p?.let{

                if (limitDistanceState) {
                    limitDistanceSource = it
                    limitDistance = it.toString()
                } else {
                    limitDistance = ""
                }
            }
        }
        // 存储状态
        KeyManager.getInstance().listen(KeyTools.createKey(FlightControllerKey.KeyDistanceLimitEnabled),this,) {
                _,p ->
            p?.let{
                limitDistanceState = it
                if (limitDistanceState) {
                    val result = KeyManager.getInstance().getValue(KeyTools.createKey(FlightControllerKey.KeyDistanceLimit))
                    result?.let{
                        limitDistanceSource = result
                        limitDistance = result.toString()
                    }
                } else {
                    limitDistance = ""
                }
            }
        }


        onDispose {
            KeyManager.getInstance().cancelListen(this)
        }
    }

    LaunchedEffect(limitDistanceState) {
        if (!limitDistanceState) {
            limitDistanceMin = ""
            limitDistanceMax = ""
            limitDistance = ""
        }
    }

    Row() {
        Text(context.getString(R.string.flcDistanceLimit), style = textStyle)
        if (limitDistanceState) {
            Text("(${limitDistanceMin}m~${limitDistanceMax}m)", style = otherTextStyle)
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically,) {
        Switch(
            modifier = Modifier.height(26.dp),
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Color(android.graphics.Color.parseColor("#ff19a0fd"))
            ),
            checked = limitDistanceState, onCheckedChange = {
                focusManager.clearFocus()
                // 设置大疆key
                KeyManager.getInstance().setValue(KeyTools.createKey(FlightControllerKey.KeyDistanceLimitEnabled), it, object : CompletionCallback {
                    override fun onSuccess() {
                        limitDistanceState = it
                        if (!it) {
                            limitDistance = ""
                            limitDistanceMin = ""
                            limitDistanceMax = ""
                        } else {
                            val result = KeyManager.getInstance()
                                .getValue(KeyTools.createKey(FlightControllerKey.KeyDistanceLimitRange))
                            result?.let {
                                limitDistanceMin = it.min.toString()
                                limitDistanceMax = it.max.toString()
                            }

                            val result2 = KeyManager.getInstance()
                                .getValue(KeyTools.createKey(FlightControllerKey.KeyDistanceLimit))
                            result2?.let {
                                limitDistance = it.toString()
                            }
                        }
                    }

                    override fun onFailure(p0: IDJIError) {
                    }

                })
            })
        Spacer(modifier = Modifier.width(4.dp))
        Box(modifier = Modifier
            .size(100.dp, 28.dp)
            .background(
                Color(android.graphics.Color.parseColor("#fff0f0f0")),
                shape = RoundedCornerShape(4.dp)
            )
            .align(Alignment.CenterVertically)
            .padding(start = 6.dp),
            contentAlignment = Alignment.Center){
            BasicTextField(value = limitDistance, readOnly = !limitDistanceState, onValueChange = {
                limitDistance = it
                debounceJob?.cancel()
                debounceJob = coroutineScope.launch {
                    delay(1000)
                    val toDistance = it.toIntOrNull()
                    if (toDistance == null || toDistance < limitDistanceMin.toInt() || toDistance > limitDistanceMax.toInt()) {
                        return@launch
                    }
                    checkSetDistance(toDistance)
                }



            }, modifier = Modifier.horizontalScroll(scrollState, enabled=false).fillMaxWidth().onFocusChanged{
                if (!it.isFocused) {
                    try {
                        checkSetDistance(limitDistance.toIntOrNull())
                    } catch (e: Exception) {
                    }
                }
            }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                keyboardActions = KeyboardActions(
                    onDone = {
                        focusManager.clearFocus()
                    }
                ))
        }
    }
}

// 设置返航高度
fun setGoHomeHeight(context: Context, targetHeight: Int?, setHeight: (validHeight:Int) -> Unit) {

    if (targetHeight == null) {
        ViewUtil.showToast(context, context.getString(R.string.invalidReturnHeight))
        return
    }
    KeyManager.getInstance().setValue(KeyTools.createKey(FlightControllerKey.KeyGoHomeHeight), targetHeight, object: CompletionCallback{
        override fun onSuccess() {
            setHeight(targetHeight)
            ViewUtil.showToast(context, context.getString(R.string.ReturnHeightSetSuccess))

        }

        override fun onFailure(p0: IDJIError) {
            ViewUtil.showToast(context, p0.description())
        }

    })
}

//返航高度设置
@Composable
fun returnCheck() {

    var returnHeightStr by remember { mutableStateOf("") }
    var returnHeight by remember { mutableStateOf(0) }

    var returnHeightMin by remember { mutableStateOf(0) }
    var returnHeightMax by remember { mutableStateOf(0) }

    val focusManager = LocalFocusManager.current
    val context = LocalContext.current

    // 用于防抖
    var debounceJob by remember { mutableStateOf<Job?>(null) }
    val coroutineScope = rememberCoroutineScope()

    val scrollState = rememberScrollState()
    fun checkSetHeight(targetHeight:Int) {
        var toChangeHeight = targetHeight
        if (targetHeight < returnHeightMin) {
            toChangeHeight = returnHeightMin

        } else if (targetHeight > returnHeightMax) {
            toChangeHeight = returnHeightMax
        }
        if (toChangeHeight == returnHeight) {
            returnHeightStr = returnHeight.toString()
            return;
        }
        setGoHomeHeight(context, toChangeHeight) {
            returnHeight = it
            returnHeightStr = it.toString()
        }
    }
    DisposableEffect(Unit) {
        // 存储状态
        KeyManager.getInstance().listen(KeyTools.createKey(FlightControllerKey.KeyGoHomeHeightRange),this,) {
                _,p ->
            p?.let{
                returnHeightMin = p.min
                returnHeightMax = p.max
            }
        }
        KeyManager.getInstance().listen(KeyTools.createKey(FlightControllerKey.KeyGoHomeHeight),this,) {
                _,p ->
            p?.let{
                returnHeight = p
            }
        }
        onDispose {
            KeyManager.getInstance().cancelListen(this)
        }
    }
    LaunchedEffect(returnHeight) {
        returnHeightStr = returnHeight.toString()
    }


    Row() {
        Text(stringResource(id = R.string.flcReturnAltitude), style = textStyle)
        Text("(${returnHeightMin}m~${returnHeightMax}m)", style = otherTextStyle)
    }

    Row(verticalAlignment = Alignment.CenterVertically,) {
        Text(text = "-100",
            modifier = Modifier
                .size(36.dp, 28.dp)
                .background(
                    Color(android.graphics.Color.parseColor("#ffe5e5e5")),
                    shape = RoundedCornerShape(4.dp, 0.dp, 0.dp, 4.dp)
                )
                .clickable {
                    checkSetHeight(returnHeight - 100)
                },
            fontSize = 12.sp, lineHeight = 28.sp, textAlign = TextAlign.Center,color = Color(android.graphics.Color.parseColor("#ff444444")))
        Spacer(modifier = Modifier.width(1.dp))
        Text(text = "-10",
            modifier = Modifier
                .size(36.dp, 28.dp)
                .background(
                    Color(android.graphics.Color.parseColor("#ffe5e5e5")),
                    shape = RoundedCornerShape(0.dp, 4.dp, 4.dp, 0.dp)
                )
                .clickable {
                    checkSetHeight(returnHeight - 10)

                },
            fontSize = 12.sp, lineHeight = 28.sp, textAlign = TextAlign.Center,color = Color(android.graphics.Color.parseColor("#ff444444")))
        Spacer(modifier = Modifier.width(4.dp))
        Box(modifier = Modifier
            .size(38.dp, 28.dp)
            .background(
                Color(android.graphics.Color.parseColor("#fff0f0f0")),
                shape = RoundedCornerShape(4.dp)
            )
            .align(Alignment.CenterVertically)
            .padding(start = 6.dp),
            contentAlignment = Alignment.Center){
            BasicTextField(value = returnHeightStr, onValueChange = {
                returnHeightStr = it
                debounceJob?.cancel()
                debounceJob = coroutineScope.launch {
                    delay(500)
                    if (it.isEmpty()) {
                        return@launch
                    }
                    val targetValue = it.toIntOrNull()
                    if (targetValue == null) {
                        return@launch
                    }
                    if (targetValue < returnHeightMin || targetValue > returnHeightMax) {
                        return@launch
                    }
                    checkSetHeight(targetValue)
                }


            },modifier = Modifier.horizontalScroll(scrollState, enabled=false).fillMaxWidth().onFocusChanged{
                if (!it.isFocused) {
                    try {
                        checkSetHeight(returnHeightStr.toIntOrNull() ?: returnHeight)
                    } catch (e: Exception) {
                    }
                }
            }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType =
                KeyboardType.Number),
                keyboardActions = KeyboardActions(
                    onDone = {
                        focusManager.clearFocus()
                    }
                )
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = "+10",
            modifier = Modifier
                .size(36.dp, 28.dp)
                .background(
                    Color(android.graphics.Color.parseColor("#ffe5e5e5")),
                    shape = RoundedCornerShape(4.dp, 0.dp, 0.dp, 4.dp)
                )
                .clickable {
                    checkSetHeight(returnHeight + 10)
                },
            fontSize = 12.sp, lineHeight = 28.sp, textAlign = TextAlign.Center,color = Color(android.graphics.Color.parseColor("#ff444444")))
        Spacer(modifier = Modifier.width(1.dp))
        Text(text = "+100",
            modifier = Modifier
                .size(36.dp, 28.dp)
                .background(
                    Color(android.graphics.Color.parseColor("#ffe5e5e5")),
                    shape = RoundedCornerShape(0.dp, 4.dp, 4.dp, 0.dp)
                )
                .clickable {
                    checkSetHeight(returnHeight + 100)
                },
            fontSize = 12.sp, lineHeight = 28.sp, textAlign = TextAlign.Center,color = Color(android.graphics.Color.parseColor("#ff444444")))
    }
}

fun setFailSafeAction(context: Context, action:FailsafeAction, setAction:() -> Unit) {
    KeyManager.getInstance().setValue(KeyTools.createKey(FlightControllerKey.KeyFailsafeAction), action, object: CompletionCallback{
        override fun onSuccess() {
            setAction()
            ViewUtil.showToast(context, context.getString(R.string.LostActionSetSuccess))
        }

        override fun onFailure(p0: IDJIError) {
            ViewUtil.showToast(context, p0.description())
        }

    })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun loseCheck() {

    var failSafeAction by remember { mutableStateOf("") }

    val context = LocalContext.current

    DisposableEffect(Unit) {
        // 存储状态
        KeyManager.getInstance().listen(KeyTools.createKey(FlightControllerKey.KeyFailsafeAction),this,) {
                _,p ->
            p?.let{
                when(it) {
                    FailsafeAction.HOVER -> failSafeAction = context.getString(R.string.flcLossActionHover)
                    FailsafeAction.GOHOME -> failSafeAction = context.getString(R.string.flcLossActionReturn)
                    FailsafeAction.LANDING -> failSafeAction = context.getString(R.string.flcLossActionLanding)
                    else -> failSafeAction = context.getString(R.string.flcLossActionUnknow)
                }
            }
        }
        onDispose {
            KeyManager.getInstance().cancelListen(this)
        }
    }

    var loseDropDownOpen by remember{ mutableStateOf(false)}
    Text(stringResource(id = R.string.flcLossAction), style = textStyle)

    Box() {
        Row(modifier = Modifier
            .width(160.dp)
            .height(28.dp)
            .background(
                Color(android.graphics.Color.parseColor("#fff0f0f0")),
                shape = RoundedCornerShape(4.dp)
            )
            .clickable {
                loseDropDownOpen = true
            }
            .padding(10.dp, 0.dp)
            , verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(failSafeAction, style = textStyle)
            ExposedDropdownMenuDefaults.TrailingIcon(expanded = loseDropDownOpen)
        }
        DropdownMenu(
            expanded = loseDropDownOpen,
            onDismissRequest = {
                loseDropDownOpen = false
            },
        ) {
            DropdownMenuItem(text = {
                Text(context.getString(R.string.flcLossActionHover))
            }, onClick = {
                setFailSafeAction(context, FailsafeAction.HOVER) {
                    failSafeAction = context.getString(R.string.flcLossActionHover)
                }
                loseDropDownOpen = false
            })

            DropdownMenuItem(text = {
                Text(context.getString(R.string.flcLossActionReturn))
            }, onClick = {
                setFailSafeAction(context, FailsafeAction.GOHOME) {
                    failSafeAction = context.getString(R.string.flcLossActionReturn)
                }
                loseDropDownOpen = false
            })
            DropdownMenuItem(text = {
                Text(context.getString(R.string.flcLossActionLanding))
            }, onClick = {
                setFailSafeAction(context, FailsafeAction.LANDING) {
                    failSafeAction = context.getString(R.string.flcLossActionLanding)
                }
                loseDropDownOpen = false
            })
        }
    }


}


@Composable
fun SafeTakeoffCheck(waypointInfo: KMZInfo?) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var securityTakeOffHeight by remember { mutableStateOf<String>("") }

    LaunchedEffect(waypointInfo?.waylineMissionConfigParseInfo?.config?.securityTakeOffHeight) {
        waypointInfo?.waylineMissionConfigParseInfo?.config?.securityTakeOffHeight?.let {
            securityTakeOffHeight = it.toString()
        }
    }

    Row() {
        Text(context.getString(R.string.wpcSafeTakeOff), style = textStyle)
    }

    Row(verticalAlignment = Alignment.CenterVertically,) {
        Text(text = "-100",
            modifier = Modifier
                .size(36.dp, 28.dp)
                .background(
                    Color(android.graphics.Color.parseColor("#ffe5e5e5")),
                    shape = RoundedCornerShape(4.dp, 0.dp, 0.dp, 4.dp)
                )
                .clickable {
                    var data = securityTakeOffHeight.toDoubleOrNull()
                    if (data == null) {
                        data = 2.0
                    }
                    data -= 100
                    if (data <= 2) {
                        data = 2.0
                    }
                    securityTakeOffHeight = data.toString()
                    waypointInfo?.waylineMissionConfigParseInfo?.config?.securityTakeOffHeight?.let {
                        waypointInfo?.waylineMissionConfigParseInfo?.config?.securityTakeOffHeight =
                            data
                    }
                },
            fontSize = 12.sp, lineHeight = 28.sp, textAlign = TextAlign.Center,color = Color(android.graphics.Color.parseColor("#ff444444")))
        Spacer(modifier = Modifier.width(1.dp))
        Text(text = "-10",
            modifier = Modifier
                .size(36.dp, 28.dp)
                .background(
                    Color(android.graphics.Color.parseColor("#ffe5e5e5")),
                    shape = RoundedCornerShape(0.dp, 4.dp, 4.dp, 0.dp)
                )
                .clickable {
                    var data = securityTakeOffHeight.toDoubleOrNull()
                    if (data == null) {
                        data = 2.0
                    }
                    data = data!! - 10
                    if (data!! <= 2) {
                        data = 2.0
                    }
                    securityTakeOffHeight = data.toString()
                    waypointInfo?.waylineMissionConfigParseInfo?.config?.securityTakeOffHeight?.let {
                        waypointInfo?.waylineMissionConfigParseInfo?.config?.securityTakeOffHeight =
                            data
                    }
                },
            fontSize = 12.sp, lineHeight = 28.sp, textAlign = TextAlign.Center,color = Color(android.graphics.Color.parseColor("#ff444444")))
        Spacer(modifier = Modifier.width(4.dp))
        Box(modifier = Modifier
            .size(38.dp, 28.dp)
            .background(
                Color(android.graphics.Color.parseColor("#fff0f0f0")),
                shape = RoundedCornerShape(4.dp)
            )
            .align(Alignment.CenterVertically)
            .padding(start = 6.dp),
            contentAlignment = Alignment.Center){
            BasicTextField(value = securityTakeOffHeight, onValueChange = {
                securityTakeOffHeight = it
                coroutineScope.launch {
                    delay(1000)
                    waypointInfo?.waylineMissionConfigParseInfo?.config?.securityTakeOffHeight?.let {
                        source ->
                        var data = it.toDoubleOrNull()
                        if (data == null) {
                            data = 2.0
                        }
                        if (data!! <= 2) {
                            data = 2.0
                        } else if (data!! >= 1500) {
                            data = 1500.0
                        }
                        securityTakeOffHeight = data.toString()
                        waypointInfo?.waylineMissionConfigParseInfo?.config?.securityTakeOffHeight = data
                    }
                }
            }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = "+10",
            modifier = Modifier
                .size(36.dp, 28.dp)
                .background(
                    Color(android.graphics.Color.parseColor("#ffe5e5e5")),
                    shape = RoundedCornerShape(4.dp, 0.dp, 0.dp, 4.dp)
                )
                .clickable {
                    var data = securityTakeOffHeight.toDoubleOrNull()
                    if (data == null) {
                        data = 2.0
                    }
                    data = data!! + 10
                    if (data!! >= 1500) {
                        data = 1500.0
                    }
                    securityTakeOffHeight = data.toString()
                    waypointInfo?.waylineMissionConfigParseInfo?.config?.securityTakeOffHeight?.let {
                        waypointInfo?.waylineMissionConfigParseInfo?.config?.securityTakeOffHeight =
                            data
                    }
                },
            fontSize = 12.sp, lineHeight = 28.sp, textAlign = TextAlign.Center,color = Color(android.graphics.Color.parseColor("#ff444444")))
        Spacer(modifier = Modifier.width(1.dp))
        Text(text = "+100",
            modifier = Modifier
                .size(36.dp, 28.dp)
                .background(
                    Color(android.graphics.Color.parseColor("#ffe5e5e5")),
                    shape = RoundedCornerShape(0.dp, 4.dp, 4.dp, 0.dp)
                )
                .clickable {
                    var data = securityTakeOffHeight.toDoubleOrNull()
                    if (data == null) {
                        data = 2.0
                    }
                    data = data!! + 100
                    if (data!! >= 1500) {
                        data = 1500.0
                    }
                    securityTakeOffHeight = data.toString()
                    waypointInfo?.waylineMissionConfigParseInfo?.config?.securityTakeOffHeight?.let {
                        waypointInfo?.waylineMissionConfigParseInfo?.config?.securityTakeOffHeight =
                            data
                    }
                },
            fontSize = 12.sp, lineHeight = 28.sp, textAlign = TextAlign.Center,color = Color(android.graphics.Color.parseColor("#ff444444")))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun waypointFinishActionCheck(waypointInfo: KMZInfo?) {
    val context = LocalContext.current
    var controlType by remember { mutableStateOf("") }

    var downOpen by remember{ mutableStateOf(false)}

    LaunchedEffect(waypointInfo) {
        when(waypointInfo?.waylineMissionConfigParseInfo?.config?.finishAction) {
            WaylineFinishedAction.NO_ACTION -> controlType = context.getString(R.string.wpcWaylineFinishActionExit)
            WaylineFinishedAction.GO_HOME -> controlType = context.getString(R.string.wpcWaylineFinishActionReturn)
            WaylineFinishedAction.AUTO_LAND -> controlType = context.getString(R.string.wpcWaylineFinishActionLanding)
            WaylineFinishedAction.GOTO_FIRST_WAYPOINT -> controlType = context.getString(R.string.wpcWaylineFinishActionReturnStart)
            else -> ""
        }
    }

    Row() {
        Text(context.getString(R.string.wpcWaylineFinishAction), style = textStyle)
    }

    Row(verticalAlignment = Alignment.CenterVertically,) {
        Box() {
            Row(modifier = Modifier
                .width(160.dp)
                .height(28.dp)
                .background(
                    Color(android.graphics.Color.parseColor("#fff0f0f0")),
                    shape = RoundedCornerShape(4.dp)
                )
                .clickable {
                    downOpen = true
                }
                .padding(10.dp, 0.dp)
                , verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(controlType, style = textStyle)
                ExposedDropdownMenuDefaults.TrailingIcon(expanded = downOpen)
            }
            DropdownMenu(
                expanded = downOpen,
                onDismissRequest = {
                    downOpen = false
                },
            ) {
                DropdownMenuItem(text = {
                    Text(context.getString(R.string.wpcWaylineFinishActionExit), color = if(controlType == context.getString(R.string.wpcWaylineFinishActionExit)) Color.Blue  else Color.Black)
                }, onClick = {
                    controlType = context.getString(R.string.wpcWaylineFinishActionExit)
                    waypointInfo?.waylineMissionConfigParseInfo?.config?.finishAction?.let{
                        waypointInfo?.waylineMissionConfigParseInfo?.config?.finishAction = WaylineFinishedAction.NO_ACTION
                    }
                    downOpen = false
                })

                DropdownMenuItem(text = {
                    Text(context.getString(R.string.wpcWaylineFinishActionReturn),color = if(controlType == context.getString(R.string.wpcWaylineFinishActionReturn)) Color.Blue  else Color.Black)
                }, onClick = {
                    controlType = context.getString(R.string.wpcWaylineFinishActionReturn)
                    downOpen = false
                    waypointInfo?.waylineMissionConfigParseInfo?.config?.finishAction?.let{
                        waypointInfo?.waylineMissionConfigParseInfo?.config?.finishAction = WaylineFinishedAction.GO_HOME
                    }
                })
                DropdownMenuItem(text = {
                    Text(context.getString(R.string.wpcWaylineFinishActionLanding),color = if(controlType == context.getString(R.string.wpcWaylineFinishActionLanding)) Color.Blue  else Color.Black)
                }, onClick = {
                    controlType = context.getString(R.string.wpcWaylineFinishActionLanding)
                    downOpen = false
                    waypointInfo?.waylineMissionConfigParseInfo?.config?.finishAction?.let{
                        waypointInfo?.waylineMissionConfigParseInfo?.config?.finishAction = WaylineFinishedAction.AUTO_LAND
                    }
                })
                DropdownMenuItem(text = {
                    Text(context.getString(R.string.wpcWaylineFinishActionReturnStart),color = if(controlType == context.getString(R.string.wpcWaylineFinishActionReturnStart)) Color.Blue  else Color.Black)
                }, onClick = {
                    controlType = context.getString(R.string.wpcWaylineFinishActionReturnStart)
                    downOpen = false
                    waypointInfo?.waylineMissionConfigParseInfo?.config?.finishAction?.let{
                        waypointInfo?.waylineMissionConfigParseInfo?.config?.finishAction = WaylineFinishedAction.GOTO_FIRST_WAYPOINT
                    }
                    waypointInfo?.waylineMissionConfigParseInfo?.config?.exitOnRCLostType?.let{
                        waypointInfo?.waylineMissionConfigParseInfo?.config?.exitOnRCLostType = WaylineExitOnRCLostAction.HOVER
                    }
                })
            }
        }
    }
}

@Composable
fun flightToStartTypeCheck(waypointInfo: KMZInfo?) {
    val context = LocalContext.current

    Row() {
        Text(context.getString(R.string.wpcRampUpToStart), style = textStyle)
    }

    Row(verticalAlignment = Alignment.CenterVertically,) {
        Switch(
            modifier = Modifier.height(26.dp),
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Color(android.graphics.Color.parseColor("#ff19a0fd"))
            ),
            checked = waypointInfo?.waylineMissionConfigParseInfo?.config?.flyToWaylineMode == WaylineFlyToWaylineMode.POINT_TO_POINT,
            onCheckedChange = { currentState ->
                    waypointInfo?.waylineMissionConfigParseInfo?.config?.flyToWaylineMode?.let {
                        if (currentState) {
                            waypointInfo?.waylineMissionConfigParseInfo?.config?.flyToWaylineMode = WaylineFlyToWaylineMode.POINT_TO_POINT
                        } else {
                            waypointInfo?.waylineMissionConfigParseInfo?.config?.flyToWaylineMode = WaylineFlyToWaylineMode.SAFELY
                        }
                    }

            })
    }
}

@Composable
fun flightSpeedCheck(waypointInfo: KMZInfo?) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var speed by remember { mutableStateOf<String>("") }

    var job by remember { mutableStateOf<Job?>(null) }


    LaunchedEffect(waypointInfo?.waylineWaylinesParseInfo?.waylines?.get(0)?.autoFlightSpeed) {
        waypointInfo?.waylineWaylinesParseInfo?.waylines?.get(0)?.autoFlightSpeed?.let{
            speed = String.format(Locale.US, "%.1f", it)
        }
    }

//    LaunchedEffect(waypointInfo?.waylineMissionConfigParseInfo?.config?.globalTransitionalSpeed) {
//        waypointInfo?.waylineMissionConfigParseInfo?.config?.globalTransitionalSpeed?.let {
//            speed = it.toString()
//        }
//    }

    Row() {
        Text(context.getString(R.string.wpcWaylineSpeed), style = textStyle)
        Text("（1.0~15.0m/s）", style = otherTextStyle)
    }

    Row(verticalAlignment = Alignment.CenterVertically,) {
        Box(modifier = Modifier
            .size(100.dp, 28.dp)
            .background(
                Color(android.graphics.Color.parseColor("#fff0f0f0")),
                shape = RoundedCornerShape(4.dp)
            )
            .align(Alignment.CenterVertically)
            .padding(start = 6.dp),
            contentAlignment = Alignment.Center){
            BasicTextField(value = speed?.toString() ?: "", onValueChange = {
                speed = it
                job?.cancel()
                job = coroutineScope.launch {
                    delay(1000)
                    waypointInfo?.waylineWaylinesParseInfo?.waylines?.get(0)?.let{ template ->
                        var data = it.toDoubleOrNull()
                        if (data == null) {
                            data = template.autoFlightSpeed
                        }
                        if (data!! < 1.0) {
                            data = 1.0
                        } else if (data!! > 15.0) {
                            data =15.0
                        }
                        template.autoFlightSpeed = data
                    }
//                    waypointInfo?.waylineMissionConfigParseInfo?.config?.globalTransitionalSpeed?.let{
//                        sourceSpeed ->
//                            var data = it.toDoubleOrNull()
//                            if (data == null) {
//                                data = sourceSpeed
//                            }
//                            if (data < 1.0) {
//                                data = 1.0
//                            } else if (data > 15.0) {
//                                data =15.0
//                            }
//                            waypointInfo?.waylineMissionConfigParseInfo?.config?.globalTransitionalSpeed = data
//                    }
                }

            }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun waypointLoseActionCheck(waypointInfo: KMZInfo?) {
    val context = LocalContext.current
    var controlType by remember { mutableStateOf("") }

    var downOpen by remember{ mutableStateOf(false)}

    LaunchedEffect(waypointInfo) {
        when(waypointInfo?.waylineMissionConfigParseInfo?.config?.exitOnRCLostBehavior) {
            WaylineExitOnRCLostBehavior.GO_ON -> controlType = context.getString(R.string.wpcLossActionKeepExecuting)
            else -> {
                when(waypointInfo?.waylineMissionConfigParseInfo?.config?.exitOnRCLostType) {
                    WaylineExitOnRCLostAction.HOVER -> controlType = context.getString(R.string.wpcLossActionHover)
                    WaylineExitOnRCLostAction.LANDING -> controlType = context.getString(R.string.wpcLossActionLanding)
                    WaylineExitOnRCLostAction.GO_BACK -> controlType = context.getString(R.string.wpcLossActionReturn)
                    else -> {}
                }
            }
        }

    }

    Row() {
        Text(context.getString(R.string.wpcLossAction), style = textStyle)
    }

    Row(verticalAlignment = Alignment.CenterVertically,) {
        Box() {
            Row(modifier = Modifier
                .width(160.dp)
                .height(28.dp)
                .background(
                    Color(android.graphics.Color.parseColor("#fff0f0f0")),
                    shape = RoundedCornerShape(4.dp)
                )
                .clickable {
                    downOpen = true
                }
                .padding(10.dp, 0.dp)
                , verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(controlType, style = textStyle)
                ExposedDropdownMenuDefaults.TrailingIcon(expanded = downOpen)
            }
            DropdownMenu(
                expanded = downOpen,
                onDismissRequest = {
                    downOpen = false
                },
            ) {
                DropdownMenuItem(text = {
                    Text(context.getString(R.string.wpcLossActionHover), color = if(controlType == context.getString(R.string.wpcLossActionHover)) Color.Blue  else Color.Black)
                }, onClick = {
                    controlType = context.getString(R.string.wpcLossActionHover)
                    downOpen = false
                    waypointInfo?.waylineMissionConfigParseInfo?.config?.exitOnRCLostBehavior?.let{
                        waypointInfo?.waylineMissionConfigParseInfo?.config?.exitOnRCLostBehavior = WaylineExitOnRCLostBehavior.EXCUTE_RC_LOST_ACTION
                    }
                    waypointInfo?.waylineMissionConfigParseInfo?.config?.exitOnRCLostType?.let{
                        waypointInfo?.waylineMissionConfigParseInfo?.config?.exitOnRCLostType = WaylineExitOnRCLostAction.HOVER
                    }
                })

                DropdownMenuItem(text = {
                    Text(context.getString(R.string.wpcLossActionLanding),color = if(controlType == context.getString(R.string.wpcLossActionLanding)) Color.Blue  else Color.Black)
                }, onClick = {
                    controlType = context.getString(R.string.wpcLossActionLanding)
                    downOpen = false
                    waypointInfo?.waylineMissionConfigParseInfo?.config?.exitOnRCLostBehavior?.let{
                        waypointInfo?.waylineMissionConfigParseInfo?.config?.exitOnRCLostBehavior = WaylineExitOnRCLostBehavior.EXCUTE_RC_LOST_ACTION
                    }
                    waypointInfo?.waylineMissionConfigParseInfo?.config?.exitOnRCLostType?.let{
                        waypointInfo?.waylineMissionConfigParseInfo?.config?.exitOnRCLostType = WaylineExitOnRCLostAction.LANDING
                    }
                })
                DropdownMenuItem(text = {
                    Text(context.getString(R.string.wpcLossActionReturn),color = if(controlType == context.getString(R.string.wpcLossActionReturn)) Color.Blue  else Color.Black)
                }, onClick = {
                    controlType = context.getString(R.string.wpcLossActionReturn)
                    downOpen = false
                    waypointInfo?.waylineMissionConfigParseInfo?.config?.exitOnRCLostBehavior?.let{
                        waypointInfo?.waylineMissionConfigParseInfo?.config?.exitOnRCLostBehavior = WaylineExitOnRCLostBehavior.EXCUTE_RC_LOST_ACTION
                    }
                    waypointInfo?.waylineMissionConfigParseInfo?.config?.exitOnRCLostType?.let{
                        waypointInfo?.waylineMissionConfigParseInfo?.config?.exitOnRCLostType = WaylineExitOnRCLostAction.GO_BACK
                    }
                })
                DropdownMenuItem(text = {
                    Text(context.getString(R.string.wpcLossActionKeepExecuting),color = if(controlType == context.getString(R.string.wpcLossActionKeepExecuting)) Color.Blue  else Color.Black)
                }, onClick = {
                    controlType = context.getString(R.string.wpcLossActionKeepExecuting)
                    downOpen = false
                    waypointInfo?.waylineMissionConfigParseInfo?.config?.exitOnRCLostBehavior?.let{
                        waypointInfo?.waylineMissionConfigParseInfo?.config?.exitOnRCLostBehavior = WaylineExitOnRCLostBehavior.GO_ON
                    }
                    waypointInfo?.waylineMissionConfigParseInfo?.config?.exitOnRCLostType?.let{
                        waypointInfo?.waylineMissionConfigParseInfo?.config?.exitOnRCLostType = WaylineExitOnRCLostAction.HOVER
                    }
                })
            }
        }
    }
}

/**
 * 执行航线操作
 */
private fun PilotPreflightStatus.logFields() =
    "connected=$connected device=$deviceStatus motorFailure=$motorFailure takeoffFailure=$takeoffFailure " +
        "blocked=$blocked hasStartStatus=$hasStartStatus"

private suspend fun executeWayline(waypointObj: WaylineDTO, waypointInfo: KMZInfo, context: Context,
                                   attempt: WaylineAttempt, setProgressPercent: (Float?) -> Unit) {
    setProgressPercent(0f)
    // 判断当前飞机类型，定义drondType
//    when(productType) {
//
//        ProductType.M30_SERIES,ProductType.NOT_SUPPORTED_10 -> {
//            waypointInfo.waylineMissionConfigParseInfo.config.droneInfo = WaylineDroneInfo(
//                WaylineDroneType.PM320, 0)
//        }
//        ProductType.M300_RTK -> {
//            waypointInfo.waylineMissionConfigParseInfo.config.droneInfo = WaylineDroneInfo(
//                WaylineDroneType.PM430, 0)
//        }
//        ProductType.M350_RTK -> {
//            waypointInfo.waylineMissionConfigParseInfo.config.droneInfo = WaylineDroneInfo(
//                WaylineDroneType.PM431, 0)
//        }
//        else -> {
//            waypointInfo.waylineMissionConfigParseInfo.config.droneInfo = WaylineDroneInfo(
//                WaylineDroneType.PM430, 0)
//        }
//    }
    // 生成航线
//    WPMZManager.getInstance().generateKMZFile(waylineLocalFile.absolutePath,
//        waypointInfo.waylineMissionParseInfo.mission,
//        waypointInfo.waylineMissionConfigParseInfo.config,
//        waypointInfo.waylineTemplatesParseInfo.templates.get(0))

    val shouldUploadOriginal = shouldUploadOriginalWayline(
        waypointObj.waylineType,
        waypointInfo.waylineWaylinesParseInfo.waylines.size
    )
    val sourceFile = waypointObj.localFile?.let(::File)
    val uploadFile = if (shouldUploadOriginal) {
        if (sourceFile?.exists() != true) {
            attempt.finished("source_file_missing")
            ViewUtil.showToast(context, context.getString(R.string.UploadWaylineFailure))
            setProgressPercent(null)
            return
        }
        sourceFile
    } else {
        // 单区域航点航线沿用原流程，重生成临时文件以应用飞前检查页的速度等设置。
        val waylineTmpDir = File(context.getExternalFilesDir(null), "waylineTmp/${attempt.id}")
        if (!waylineTmpDir.exists()) {
            waylineTmpDir.mkdirs()
        }
        val waylineLocalFile = File(waylineTmpDir, "${waypointObj.waylineID}.kmz")
        val wayline = waypointInfo.waylineWaylinesParseInfo.waylines.get(0)
        val previousGroupCount = wayline.actionGroups.size
        // 增加处理不执行航线拍照动作
        wayline.actionGroups.clear()

        // 判断处理飞行速度：1.如果是航点航线，判断模板数据航点速度 航线速度； 2 如果不是航点航线，则使用autoFlightSpeed定义航点速度
        checkSetSpeed(waypointInfo.waylineTemplatesParseInfo.templates.getOrNull(0), wayline)
        val generated = try {
            WPMZManager.getInstance().generateKMZFile(
                waylineLocalFile.absolutePath,
                waypointInfo.waylineMissionParseInfo.mission,
                waypointInfo.waylineMissionConfigParseInfo.config,
                wayline
            )
            waylineLocalFile.isFile
        } catch (e: Exception) {
            attempt.record("wayline_generate_failure", "error=$e")
            false
        }
        if (!generated) {
            waylineLocalFile.delete()
            waylineTmpDir.delete()
            attempt.finished("generation_failed")
            ViewUtil.showToast(context, context.getString(R.string.UploadWaylineFailure))
            setProgressPercent(null)
            return
        }
        attempt.record("wayline_generated", "file=${waylineLocalFile.name} waylineId=${wayline.waylineId} " +
            "actionGroupsBefore=$previousGroupCount actionGroupsAfter=${wayline.actionGroups.size}")
        waylineLocalFile
    }
    val startMissionName = waypointObj.waylineID
    fun cleanGeneratedFile() {
        if (!shouldUploadOriginal) {
            uploadFile.delete()
            uploadFile.parentFile?.delete()
        }
    }
    // Finish the fingerprints before handing these bytes to DJI; retries use separate temp directories.
    try {
        withContext(Dispatchers.IO) {
            attempt.recordFiles(sourceFile, uploadFile)
            attempt.recordEnvironment(context)
        }
    } catch (cancelled: CancellationException) {
        cleanGeneratedFile()
        attempt.finished("preparation_cancelled")
        throw cancelled
    }
    if (WaylineAttempt.active !== attempt) {
        cleanGeneratedFile()
        return
    }
    currentWaylineBlockReason(waypointInfo.waylineMissionConfigParseInfo?.config?.droneInfo)?.let {
        attempt.record("wayline_upload_blocked", "reason=${context.getString(it)}")
        attempt.finished("upload_blocked")
        cleanGeneratedFile()
        setProgressPercent(null)
        ViewUtil.showToast(context, context.getString(it))
        return
    }
    attempt.record("wayline_upload", "file=${uploadFile.name} bytes=${uploadFile.length()} template=${waypointObj.waylineType} original=$shouldUploadOriginal")
    val uploadCallback = object: CompletionCallbackWithProgress<Double> {
        override fun onProgressUpdate(p0: Double?) {
            p0?.let {
                setProgressPercent(it.toFloat().coerceIn(0f, 99f))
            }
        }

        override fun onSuccess() {
            attempt.record("pushKMZFileToAircraft success", "file=${uploadFile.name}")
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    logUploadedWayline(uploadFile, startMissionName, attempt)
                } finally {
                    cleanGeneratedFile()
                    withContext(Dispatchers.Main) { setProgressPercent(100f) }
                }
            }
        }

        override fun onFailure(p0: IDJIError) {
           AppLog.d("flightCheckPage", "pushKmzFile to aircraft failure $p0")
            attempt.record("pushKMZFileToAircraft failure", p0.waylineDetails())
            attempt.finished("upload_failure")
            ViewUtil.showToast(context, context.getString(R.string.UploadWaylineFailure)+",${p0.errorCode()}")
            setProgressPercent(null)
            cleanGeneratedFile()
        }
    }
    try {
        WaypointMissionManager.getInstance().pushKMZFileToAircraft(uploadFile.absolutePath, uploadCallback)
    } catch (e: Exception) {
        attempt.record("wayline_upload_exception", "error=$e")
        attempt.finished("upload_exception")
        cleanGeneratedFile()
        setProgressPercent(null)
        ViewUtil.showToast(context, context.getString(R.string.UploadWaylineFailure))
    }
}


private fun logUploadedWayline(file: File, startMissionName: String, attempt: WaylineAttempt) {
    attempt.record("wayline_uploaded", "file=${file.name} startMissionName=$startMissionName")
    val checks = attempt.readDiagnostic("validation") {
        WPMZManager.getInstance().checkValidation(file.absolutePath)?.value
    }
    attempt.record("wayline_validation", "file=${file.name} result=$checks")
    for (queryName in listOf(startMissionName, file.name).distinct()) {
        val ids = attempt.readDiagnostic("nameLookup") {
            WaypointMissionManager.getInstance().getAvailableWaylineIDs(queryName)
        }
        attempt.record("wayline_lookup", "name=$queryName ids=$ids")
    }
    // 用实际上传的本地文件作对照，单独标记，避免与任务名查询混淆。
    val ids = attempt.readDiagnostic("absolutePathLookup") {
        WaypointMissionManager.getInstance().getAvailableWaylineIDs(file.absolutePath)
    }
    attempt.record("wayline_file_lookup", "file=${file.name} input=absolutePath ids=$ids")
    attempt.record("wayline_start_preview", attempt.preview(ids))
}

// 开始执行航线
private fun startWayline(waypointObj:WaylineDTO, attempt: WaylineAttempt, setAction: (state:Boolean,msg:String) -> Unit) {
    val startMissionName = waypointObj.waylineID
    attempt.recordStart(startMissionName)
    WaypointMissionManager.getInstance().startMission(startMissionName, object:CompletionCallback{
        override fun onSuccess() {
            attempt.record("startMission success", "startMissionName=$startMissionName")
            AppLog.i("checkPage", "startMission success")
            setAction(true,"")
        }

        override fun onFailure(p0: IDJIError) {
            attempt.record("startMission failure", "startMissionName=$startMissionName ${p0.waylineDetails()}")
            attempt.finished("start_failure")
            AppLog.e("checkPage", "startMission error ${p0.errorCode()}")

            setAction(false,p0.errorCode())
        }

    })
}

// 验证定义航线执行速度（航点）
fun checkSetSpeed(template: Template?, wayline: Wayline) {
    val waypoints = template?.waypointInfo?.waypoints
    val autoFlightSpeed = wayline.autoFlightSpeed

    wayline.waypoints?.forEachIndexed { index, waypoint ->
        val templatePoint = waypoints?.getOrNull(index)
        if (templatePoint == null || templatePoint.useGlobalAutoFlightSpeed == true) {
            waypoint.speed = autoFlightSpeed
        }
    }
}
