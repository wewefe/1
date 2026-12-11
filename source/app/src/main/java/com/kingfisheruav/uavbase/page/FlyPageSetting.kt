package com.kingfisheruav.uavbase.page

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kingfisheruav.uavbase.BaseInfoVmLocal
import com.kingfisheruav.uavbase.FlyMediaVmLocal
import com.kingfisheruav.uavbase.FlyVmLocal
import com.kingfisheruav.uavbase.LiveStreamVmLocal
import com.kingfisheruav.uavbase.LocationVmLocal
import com.kingfisheruav.uavbase.MainVmLocal
import com.kingfisheruav.uavbase.PayloadInfoVmLocal
import com.kingfisheruav.uavbase.R as AppR
import com.kingfisheruav.uavbase.components.EchoWebSocketListener
import com.kingfisheruav.uavbase.models.FlyVm
import com.kingfisheruav.uavbase.models.FlyVm_HiltModules
import com.kingfisheruav.uavbase.models.dto.PayloadDTO
import com.kingfisheruav.uavbase.models.enums.MapTypeEnum
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.ConfigConstant
import com.kingfisheruav.uavbase.utils.ConstantUtil
import com.kingfisheruav.uavbase.utils.WsClient
import dji.sdk.keyvalue.key.GimbalKey
import dji.sdk.keyvalue.key.KeyTools
import dji.sdk.keyvalue.key.PayloadKey
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.sdk.keyvalue.value.gimbal.GimbalMode
import dji.sdk.keyvalue.value.mop.PipelineDeviceType
import dji.sdk.keyvalue.value.mop.PipelineState
import dji.sdk.keyvalue.value.mop.TransmissionControlType
import dji.sdk.keyvalue.value.payload.PayloadType
import dji.sdk.keyvalue.value.payload.WidgetType
import dji.v5.common.callback.CommonCallbacks
import dji.v5.common.callback.CommonCallbacks.CompletionCallback
import dji.v5.common.callback.CommonCallbacks.CompletionCallbackWithParam
import dji.v5.common.error.IDJIError
import dji.v5.manager.KeyManager
import dji.v5.manager.aircraft.payload.PayloadCenter
import dji.v5.manager.aircraft.payload.PayloadIndexType
import dji.v5.manager.aircraft.payload.data.PayloadWidgetInfo
import dji.v5.manager.aircraft.payload.widget.PayloadWidget
import dji.v5.manager.datacenter.camera.CameraStreamManager
import dji.v5.manager.datacenter.livestream.LiveStreamType
import dji.v5.manager.datacenter.media.MediaFileDownloadListener
import dji.v5.manager.datacenter.media.MediaFileFilter
import dji.v5.manager.datacenter.media.MediaFileListState
import dji.v5.manager.datacenter.media.MediaFileListStateListener
import dji.v5.manager.datacenter.media.MediaManager
import dji.v5.manager.datacenter.media.PullMediaFileListParam
import dji.v5.manager.interfaces.ICameraStreamManager
import dji.v5.manager.mop.Pipeline
import dji.v5.manager.mop.PipelineManager
import dji.v5.ux.R
import dji.v5.ux.accessory.RTKEnabledWidget
import dji.v5.ux.accessory.RTKKeepStatusWidget
import dji.v5.ux.accessory.RTKSatelliteStatusWidget
import dji.v5.ux.accessory.RTKTypeSwitchWidget
import dji.v5.ux.core.panel.listitem.rcstickmode.RCStickModeListItemWidget
import dji.v5.ux.core.util.ViewUtil
import dji.v5.ux.core.widget.battery.BatterySettingWidget
import dji.v5.ux.core.widget.common.CommonAboutWidget
import dji.v5.ux.core.widget.common.CommonDeviceNameWidget
import dji.v5.ux.core.widget.hd.FrequencyTabSelectWidget
import dji.v5.ux.core.widget.hd.HdmiSettingWidget
import dji.v5.ux.core.widget.hd.InfoWidget
import dji.v5.ux.core.widget.perception.PerceptionStateWidget
import dji.v5.ux.flight.flightparam.DistanceLimitWidget
import dji.v5.ux.flight.flightparam.HomePointWidget
import dji.v5.ux.flight.flightparam.LostActionWidget
import dji.v5.ux.flight.returnhome.ReturnHomeWidget
import dji.v5.ux.gimbal.GimbalSettingWidget
import dji.v5.ux.obstacle.AvoidanceShortcutWidget
import dji.v5.ux.obstacle.PrecisionLandingWidget
import dji.v5.ux.obstacle.VisionPositionWidget
import dji.v5.ux.remotecontroller.RCPairingWidget
import dji.v5.ux.util.SharedPreferencesManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okio.ByteString
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.Charset
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Locale
import kotlin.collections.copyOfRange
import kotlin.collections.joinToString


@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun sidebarView() {
    val flyVm = FlyVmLocal.current

    val showSidebar by flyVm.showRightSidebar.observeAsState(initial = false)
    val mainVm = MainVmLocal.current;
    val context = LocalContext.current;
    val payloadVm = PayloadInfoVmLocal.current
    val baseInfoVm = BaseInfoVmLocal.current
    // 是否有psdk配置
    val ch4Payload by baseInfoVm.ch4Payload
    var showSidebarContainer by remember { mutableStateOf(false) }
    var offsetX by remember { mutableStateOf(0f) }

    var settingLabel by remember { mutableStateOf(1) }
    var showWindowSettings by remember(settingLabel, showSidebar) { mutableStateOf(false) }
    BackHandler(enabled = showSidebar && showWindowSettings) { showWindowSettings = false }

    val sidebarWidth = mainVm.fullScreenWidth.value;

    val iconSpace = 20.dp;

    val scrollState = rememberScrollState()
    val keyboardController = LocalSoftwareKeyboardController.current


    Row(
        modifier = Modifier
            .fillMaxSize()
            .offset {
                IntOffset(
                    x = if (showSidebarContainer) 0 else sidebarWidth!!.roundToPx(),
                    y = 0
                )
            }
            .zIndex(if (showSidebarContainer) 20f else 0f)
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.4f)
                .clickable {
                    flyVm.showRightSidebar.value = false
                })
        LaunchedEffect(showSidebar) {
            if (showSidebar) {
                showSidebarContainer = true
                // 关闭psdk弹窗
//                payloadVm.setPsdkCurrentType(null)
                payloadVm.setCurrentPayload(null)
            } else {
                delay(200)
                showSidebarContainer = false
                offsetX = 0f
            }
        }
        AnimatedVisibility(
            visible = showSidebar,
            enter = slideInHorizontally(
                initialOffsetX = { fullWidth -> fullWidth },
                animationSpec = tween(200)
            ),
            exit = slideOutHorizontally(
                targetOffsetX = { fullWidth -> fullWidth },
                animationSpec = tween(200)
            ),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth()
                        .offset(x = offsetX.dp)
                        .background(Color(android.graphics.Color.parseColor("#ee141414")))
                        .clickable {
                            return@clickable;
                        }

                        .pointerInput(Unit) {
                            detectHorizontalDragGestures(onDragCancel = {
                                if (offsetX > 200) {
                                    flyVm.showRightSidebar.value = false
                                } else {
                                    offsetX = 0f
                                    // 如果需要处理向左滑动的情况，可以在这里添加逻辑
                                }
                            }, onDragEnd = {
                                if (offsetX > 200) {
                                    flyVm.showRightSidebar.value = false
                                } else {
                                    offsetX = 0f
                                    // 如果需要处理向左滑动的情况，可以在这里添加逻辑
                                }
                            }) { change, _ ->
                                // 计算水平拖动的距离
                                val dragDistanceX = change.positionChange().x
                                offsetX += dragDistanceX;
                                // 根据拖动的距离执行相应操作（例如，向右滑动大于某个阈值时隐藏侧边栏）
                                if (offsetX > 200) {
                                    flyVm.showRightSidebar.value = false
                                } else if (dragDistanceX < 0) {
                                    offsetX = 0f
                                    // 如果需要处理向左滑动的情况，可以在这里添加逻辑
                                }
                            }
                        }
            ) {
                Row {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(46.dp)
                            .background(Color(android.graphics.Color.parseColor("#ff141414")))
                            .padding(0.dp, 20.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = { settingLabel = 1 },
                            modifier = Modifier
                                .size(20.dp)
                                .align(Alignment.CenterHorizontally)
                        ) {
                            Icon(
                                painter = painterResource(
                                    id = if (settingLabel == 1) {
                                        R.drawable.uxsdk_ic_setting_drone_active
                                    } else {
                                        R.drawable.uxsdk_ic_setting_drone
                                    }
                                ),
                                tint = androidx.compose.ui.graphics.Color.White,
                                contentDescription = null,
                            )
                        }
                        Spacer(modifier = Modifier.height(iconSpace))
                        IconButton(
                            onClick = { settingLabel = 2 },
                            modifier = Modifier
                                .size(20.dp)
                                .align(Alignment.CenterHorizontally)
                        ) {
                            Icon(
                                painter = painterResource(
                                    id = if (settingLabel == 2) {
                                        R.drawable.uxsdk_ic_setting_obstacl_avoidance_active
                                    } else {
                                        R.drawable.uxsdk_ic_setting_obstacl_avoidance
                                    }
                                ),
                                tint = androidx.compose.ui.graphics.Color.White,
                                contentDescription = null,
                            )
                        }
                        Spacer(modifier = Modifier.height(iconSpace))
                        IconButton(
                            onClick = { settingLabel = 3 },
                            modifier = Modifier
                                .size(20.dp)
                                .align(Alignment.CenterHorizontally)
                        ) {
                            Icon(
                                painter = painterResource(
                                    id = if (settingLabel == 3) {
                                        R.drawable.uxsdk_ic_setting_rc_active
                                    } else {
                                        R.drawable.uxsdk_ic_setting_rc
                                    }
                                ),
                                tint = androidx.compose.ui.graphics.Color.White,
                                contentDescription = null,
                            )
                        }
                        Spacer(modifier = Modifier.height(iconSpace))
                        IconButton(
                            onClick = { settingLabel = 4 },
                            modifier = Modifier
                                .size(20.dp)
                                .align(Alignment.CenterHorizontally)
                        ) {
                            Icon(
                                painter = painterResource(
                                    id = if (settingLabel == 4) {
                                        R.drawable.uxsdk_ic_setting_hd_active
                                    } else {
                                        R.drawable.uxsdk_ic_setting_hd
                                    }
                                ),
                                tint = androidx.compose.ui.graphics.Color.White,
                                contentDescription = null,
                            )
                        }
                        Spacer(modifier = Modifier.height(iconSpace))
                        IconButton(
                            onClick = { settingLabel = 5 },
                            modifier = Modifier
                                .size(20.dp)
                                .align(Alignment.CenterHorizontally)
                        ) {
                            Icon(
                                painter = painterResource(
                                    id = if (settingLabel == 5) {
                                        R.drawable.uxsdk_ic_setting_plane_electricity_active
                                    } else {
                                        R.drawable.uxsdk_ic_setting_plane_electricity
                                    }
                                ),
                                tint = androidx.compose.ui.graphics.Color.White,
                                contentDescription = null,
                            )
                        }
                        Spacer(modifier = Modifier.height(iconSpace))
                        IconButton(
                            onClick = { settingLabel = 6 },
                            modifier = Modifier
                                .size(20.dp)
                                .align(Alignment.CenterHorizontally)
                        ) {
                            Icon(
                                painter = painterResource(
                                    id = if (settingLabel == 6) {
                                        R.drawable.uxsdk_ic_setting_camera_active
                                    } else {
                                        R.drawable.uxsdk_ic_setting_camera
                                    }
                                ),
                                tint = androidx.compose.ui.graphics.Color.White,
                                contentDescription = null,
                            )
                        }
                        if (ch4Payload != null || true) {
                            Spacer(modifier = Modifier.height(iconSpace))
                            IconButton(
                                onClick = { settingLabel = 101 },
                                modifier = Modifier
                                    .size(20.dp)
                                    .align(Alignment.CenterHorizontally)
                            ) {
                                Image(
                                    painter = painterResource(
                                        id = if (settingLabel == 101) {
                                            R.drawable.uxsdk_ic_setting_psdk_active
                                        } else {
                                            R.drawable.uxsdk_ic_setting_psdk
                                        }
                                    ),
                                    contentDescription = null,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(iconSpace))
                        IconButton(
                            onClick = { settingLabel = 7 },
                            modifier = Modifier
                                .size(20.dp)
                                .align(Alignment.CenterHorizontally)
                        ) {
                            Icon(
                                painter = painterResource(
                                    id = R.drawable.uxsdk_ic_topbar_gps
                                ),
                                tint = if (settingLabel == 7) {
                                    androidx.compose.ui.graphics.Color.White
                                } else {
                                    Color(android.graphics.Color.parseColor("#ff898989"))
                                },
                                contentDescription = null,
                            )
                        }

                        Spacer(modifier = Modifier.height(iconSpace))
                        IconButton(
                            onClick = { settingLabel = 8 },
                            modifier = Modifier
                                .size(20.dp)
                                .align(Alignment.CenterHorizontally)
                        ) {
                            Image(
                                painter = painterResource(
                                    id = if (settingLabel == 8) {
                                        R.drawable.uxsdk_ic_setting_more_active
                                    } else {
                                        R.drawable.uxsdk_ic_setting_more
                                    }
                                ),
                                contentDescription = null,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(1.dp)
                            .background(
                                Color(android.graphics.Color.parseColor("#ff333333"))
                            )
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth()
                            .padding(10.dp)
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .height(60.dp)
                                    .fillMaxWidth()
                                    .padding(8.dp)
                            ) {
                                if (settingLabel == 2) {
                                    AndroidView(
                                        modifier = Modifier
                                            .width(20.dp)
                                            .height(20.dp),
                                        factory = {
                                            PerceptionStateWidget(it)
                                        })
                                }
                                if (showWindowSettings) {
                                    IconButton(onClick = { showWindowSettings = false }) {
                                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                            contentDescription = stringResource(AppR.string.back_to_psdk_settings), tint = Color.White)
                                    }
                                }
                                Text(
                                    text = if (showWindowSettings) stringResource(AppR.string.methane_window_settings_title)
                                        else settingLabelTitle(settingLabel, context),
                                    textAlign = TextAlign.Center,
                                    color = androidx.compose.ui.graphics.Color.White,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { flyVm.showRightSidebar.value = false },
                                    modifier = Modifier
                                        .size(20.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(
                                            id = R.drawable.uxsdk_navigation_close
                                        ),
                                        tint = androidx.compose.ui.graphics.Color.White,
                                        contentDescription = null,
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(if (showWindowSettings) rememberScrollState() else scrollState)
                                    .pointerInput(Unit) {
                                        detectTapGestures {
                                            keyboardController?.hide()
                                        }
                                    }
                            ) {
                                settingContent(settingLabel, showWindowSettings) { showWindowSettings = true }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun settingContent(settingLabel: Int, showWindowSettings: Boolean, openWindowSettings: () -> Unit) {
    when (settingLabel) {
        1 ->
            settingContentFC()

        2 ->
            settingContentBZ()

        3 ->
            settingContentRC()

        4 ->
            settingContentHD()

        5 ->
            settingContentBattery()

        6 ->
            SettingContentYT()

        7 ->
            settingContentRTK()

        8 ->
            settingContentMore()

        101 ->
            SettingContentPsdk(showWindowSettings, openWindowSettings)

        else -> {

        }

    }
}

/**
 * RTK设置
 */
@Composable
fun settingContentRTK() {
    val context = LocalContext.current
    val mainScope = MainScope()

    var rtkEnabledWidget by remember { mutableStateOf<RTKEnabledWidget?>(null) }
    var rtkKeepStatusWidget by remember { mutableStateOf<RTKKeepStatusWidget?>(null) }
    var rtkTypeSwitchWidget by remember { mutableStateOf<RTKTypeSwitchWidget?>(null) }
    var rtkSatelliteStatusWidget by remember { mutableStateOf<RTKSatelliteStatusWidget?>(null) }



    LaunchedEffect(Unit) {
        mainScope.launch {
            rtkEnabledWidget = RTKEnabledWidget(context).apply {}
            rtkKeepStatusWidget = RTKKeepStatusWidget(context).apply {}
            rtkTypeSwitchWidget = RTKTypeSwitchWidget(context)
            rtkSatelliteStatusWidget = RTKSatelliteStatusWidget(context)
        }
    }
    Column {
        if (rtkEnabledWidget != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxWidth(),
                    factory = {
                        rtkEnabledWidget!!
                    })
            }
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color(android.graphics.Color.parseColor("#ff333333")))
            )
        }
        if (rtkKeepStatusWidget != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxWidth(),
                    factory = {
                        rtkKeepStatusWidget!!
                    })
            }
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color(android.graphics.Color.parseColor("#ff333333")))
            )
        }
        if (rtkTypeSwitchWidget != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxWidth(),
                    factory = {
                        rtkTypeSwitchWidget!!
                    })
            }
        }
        if (rtkSatelliteStatusWidget != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxWidth(),
                    factory = {
                        rtkSatelliteStatusWidget!!
                    })
            }
        }
    }
}

/**
 * 更多设置
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun settingContentMore() {
    val context = LocalContext.current
    val mainScope = MainScope()
    val mainVm = MainVmLocal.current
    val flyMediaVm = FlyMediaVmLocal.current

    val flyVm = FlyVmLocal.current

    val enableCameraFocusAdjust by mainVm.enableCameraFocusAdjust.observeAsState(false)

    var commonDeviceNameWidget by remember { mutableStateOf<CommonDeviceNameWidget?>(null) }
    var commonAboutWidget by remember { mutableStateOf<CommonAboutWidget?>(null) }

    // 是否显示子配置项
    var showChildCfg by remember { mutableStateOf(false) }
    // 子配置项标识
    var childCfgTag by remember { mutableStateOf("") }

    // 地图类型
    val mapType by mainVm.currentMapType.observeAsState(MapTypeEnum.AMAP)
    var mapChoiceOpen by remember { mutableStateOf(false) }
    var showClearLocalCacheConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        mainScope.launch {
            commonDeviceNameWidget = CommonDeviceNameWidget(context).apply {}
            commonAboutWidget = CommonAboutWidget(context)

            try {
                SharedPreferencesManager.getStringData(ConstantUtil.SPM_MAP_TYPE)?.let {
                    mainVm.setCurrentMapType(enumValueOf(it))
                }
            } catch (_: Exception) {
            }
        }
    }

    if (showClearLocalCacheConfirm) {
        AlertDialog(
            containerColor = Color(android.graphics.Color.parseColor("#ff1b1c20")),
            onDismissRequest = {
                showClearLocalCacheConfirm = false
            },
            shape = RoundedCornerShape(6.dp),
            title = {
                Text(
                    stringResource(id = com.kingfisheruav.uavbase.R.string.clearLocalCacheConfirmTitle),
                    color = Color.White
                )
            },
            text = {
                Text(
                    stringResource(id = com.kingfisheruav.uavbase.R.string.clearLocalCacheConfirmContent),
                    color = Color.White
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = Color(android.graphics.Color.parseColor("#ff1e79fe"))),
                    shape = RoundedCornerShape(4.dp),
                    onClick = {
                        showClearLocalCacheConfirm = false
                        flyMediaVm.clearLocalCache { success ->
                            ViewUtil.showToast(
                                context,
                                context.getString(
                                    if (success) {
                                        com.kingfisheruav.uavbase.R.string.clearLocalCacheSuccess
                                    } else {
                                        com.kingfisheruav.uavbase.R.string.clearLocalCacheFailure
                                    }
                                )
                            )
                        }
                    }
                ) {
                    Text(
                        stringResource(id = com.kingfisheruav.uavbase.R.string.commonConfirm),
                        color = Color.White
                    )
                }
            },
            dismissButton = {
                OutlinedButton(
                    shape = RoundedCornerShape(4.dp),
                    onClick = {
                        showClearLocalCacheConfirm = false
                    }
                ) {
                    Text(
                        stringResource(id = com.kingfisheruav.uavbase.R.string.commonCancel),
                        color = Color.White
                    )
                }
            }
        )
    }


    if (showChildCfg) {
        Column() {
            when (childCfgTag) {
                "live" -> liveSitingWidget(setShowChildCfg = {
                    showChildCfg = it
                    childCfgTag = ""
                })

                "ai" -> aiSitingWidget(setShowChildCfg = {
                    showChildCfg = it
                    childCfgTag = ""
                }
                )

                "methaneAngleCorrection" -> methaneAngleCorrectionWidget(setShowChildCfg = {
                    showChildCfg = it
                    childCfgTag = ""
                }
                )

                "methaneSimulate" -> methaneSimulateChild(setShowChildCfg = {
                    showChildCfg = it
                    childCfgTag = ""
                }
                )

                "pipeline" -> PipelineTestChild(setShowChildCfg = {
                    showChildCfg = it
                    childCfgTag = ""
                })

                "deviceLog" -> DeviceLogChild(setShowChildCfg = {
                    showChildCfg = it
                    childCfgTag = ""
                })

                "deviceDebug" -> DeviceDebugChild(setShowChildCfg = {
                    showChildCfg = it
                    childCfgTag = ""
                })

                else -> {}
            }
        }
    } else {
        Column {
            ConfigOneColumn(label = stringResource(id = com.kingfisheruav.uavbase.R.string.pSetMapType)) {
                Box(modifier = Modifier.width(100.dp)) {
                    ExposedDropdownMenuBox(
                        modifier = Modifier.border(
                            1.dp,
                            Color.White,
                            shape = RoundedCornerShape(4.dp)
                        ),
                        expanded = mapChoiceOpen,
                        onExpandedChange = { mapChoiceOpen = it }) {


                        BasicTextField(
                            modifier = Modifier
                                .menuAnchor()
                                .height(28.dp)
                                .padding(6.dp)
                                .align(Alignment.CenterEnd),
                            readOnly = true,
                            value = when(mapType){
                                MapTypeEnum.AMAP -> stringResource(id = com.kingfisheruav.uavbase.R.string.pSetMapTypeAmap)
                                MapTypeEnum.MapTiler -> MapTypeEnum.MAPBOX.getLabel()
                                else -> mapType.getLabel()
                            }, onValueChange = {},
                            textStyle = TextStyle.Default.copy(color = Color.White)
                        )
                        Icon(
                            Icons.Filled.ArrowDropDown,
                            null,
                            Modifier
                                .rotate(if (mapChoiceOpen) 180f else 0f)
                                .align(Alignment.CenterEnd),
                            tint = Color.White
                        )

                        MaterialTheme(
                            colorScheme = lightColorScheme(
//                            surface = Color(0xee141414))
                                surface = Color.Transparent
                            ),

                            ) {
                            ExposedDropdownMenu(
                                    modifier = Modifier
                                        .border(1.dp, Color.White, shape = RoundedCornerShape(4.dp))
                                        .background(Color(0xee141414)),
                                    expanded = mapChoiceOpen,
                                    onDismissRequest = { mapChoiceOpen = false },
                                ) {
                                    DropdownMenuItem(

                                        colors = MenuDefaults.itemColors().copy(
                                            textColor = Color(0xffd5d5d5),
                                        ),
                                        text = { Text(stringResource(com.kingfisheruav.uavbase.R.string.pSetMapTypeAmap)) },
                                        onClick = {
                                            mainVm.setCurrentMapType(MapTypeEnum.AMAP)
                                            mapChoiceOpen = false
                                        },
                                        contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                                    )
    //                                DropdownMenuItem(
    //                                    colors = MenuDefaults.itemColors().copy(
    //                                        textColor = Color(0xffd5d5d5),
    //                                    ),
    //                                    text = { Text(MapTypeEnum.MapTiler.getLabel()) },
    //                                    onClick = {
    //                                        mainVm.setCurrentMapType(MapTypeEnum.MapTiler)
    //                                        mapChoiceOpen = false
    //                                    },
    //                                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
    //                                )

                                    DropdownMenuItem(
                                        colors = MenuDefaults.itemColors().copy(
                                            textColor = Color(0xffd5d5d5),
                                        ),
                                        text = { Text(MapTypeEnum.MAPBOX.getLabel()) },
                                        onClick = {
                                            mainVm.setCurrentMapType(MapTypeEnum.MAPBOX)
                                            mapChoiceOpen = false
                                        },
                                        contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                                    )


                                }
                            }


                    }
                }
            }

            ConfigOneColumn(label = stringResource(id = com.kingfisheruav.uavbase.R.string.clearLocalCache)) {
                Button(
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier
                        .border(1.dp, Color.White)
                        .height(32.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(android.graphics.Color.parseColor("#ff1a1c20"))
                    ),
                    onClick = {
                        showClearLocalCacheConfirm = true
                    }
                ) {
                    Text(
                        stringResource(id = com.kingfisheruav.uavbase.R.string.clearLocalCacheAction),
                        color = Color.White
                    )
                }
            }

            // 直播参数设置
            liveSiteingLabel(setShowChildCfg = {
                showChildCfg = it
                childCfgTag = "live"
            })

            // 显示相机聚焦框调整按钮
            if (AppLog.APP_IS_DEBUG) {
                ConfigOneColumn(label = stringResource(id = com.kingfisheruav.uavbase.R.string.pSetCameraFocus)) {
                    Button(
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .border(1.dp, Color.White)
                            .height(32.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(
                                android.graphics.Color.parseColor(
                                    "#ff1a1c20"
                                )
                            )
                        ),
                        onClick = {
                            mainVm.enableCameraFocusAdjust.postValue(!enableCameraFocusAdjust)
                            flyVm.showRightSidebar.postValue(false)
                        }) {
                        Text(
                            stringResource(id = if (enableCameraFocusAdjust) com.kingfisheruav.uavbase.R.string.commonClose else com.kingfisheruav.uavbase.R.string.commonOpen),
                            color = Color.White
                        )
                    }
                }
            }
            // AI识别设置
//            aiSitingLabel(setShowChildCfg = {
//                showChildCfg = it
//                childCfgTag = "ai"
//            })

//            // 甲烷角度修正
//            methaneAngleCorrection(setShowChildCfg = {
//                showChildCfg = it
//                childCfgTag = "methaneAngleCorrection"
//            })
//
            if (AppLog.APP_IS_DEBUG) {
                // 甲烷模拟数据（调试）
                MethaneSimulateLabel(
                    setShowChildCfg = {
                        showChildCfg = it
                        childCfgTag = "methaneSimulate"
                    }
                )
            }

            if (AppLog.APP_IS_DEBUG) {
                // 设备日志查看(调试)
                PipelineLabel(
                    setShowChildCfg = {
                        showChildCfg = it
                        childCfgTag = "pipeline"
                    }
                )
            }

            DeviceLogLabel(
                setShowChildCfg = {
                    showChildCfg = it
                    childCfgTag = "deviceLog"
                }
            )

            // 设备日志查看(功能调试)
            if (AppLog.APP_IS_DEBUG) {
                DeviceDebugLabel(
                    setShowChildCfg = {
                        showChildCfg = it
                        childCfgTag = "deviceDebug"
                    }
                )
            }

            if (commonDeviceNameWidget != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp)
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxWidth(),
                        factory = {
                            commonDeviceNameWidget!!
                        })
                }
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color(android.graphics.Color.parseColor("#ff333333")))
                )
            }
            if (commonAboutWidget != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp)
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxWidth(),
                        factory = {
                            commonAboutWidget!!
                        })
                }
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color(android.graphics.Color.parseColor("#ff333333")))
                )
            }
        }
    }

}

/**
 * 甲烷角度修正配置视图
 */
@Composable
fun methaneAngleCorrectionWidget(
    setShowChildCfg: (Boolean) -> Unit
) {
    // 是否修正
    var autoCorrect by remember { mutableStateOf(true) };

    // 偏航角度修正
    var yawCorrection by remember { mutableStateOf("0") };

    // 俯仰角度修正
    var pitchCorrection by remember { mutableStateOf("0") };


    // 是否自动修正
    var autoCorrectState by remember { mutableStateOf(false) };

    LaunchedEffect(Unit) {
        val yaw = SharedPreferencesManager.getStringData("methane_correction_yaw")
        if (yaw != null) {
            yawCorrection = yaw
        }
        val pitch = SharedPreferencesManager.getStringData("methane_correction_pitch")
        if (pitch != null) {
            pitchCorrection = pitch
        }

        autoCorrectState =
            SharedPreferencesManager.getBooleanData("methane_correction_auto_state", false)

        autoCorrect = SharedPreferencesManager.getBooleanData("methane_correction_state", false)
    }


    Row(
        modifier =
            Modifier.fillMaxWidth()
    ) {
        Icon(
            Icons.Default.KeyboardArrowLeft,
            contentDescription = "甲烷角度修正",
            tint = Color.White,
            modifier = Modifier.clickable {
                setShowChildCfg(false)
            }
        )
        Text(
            text = "甲烷角度修正", style = MaterialTheme.typography.labelLarge, color = Color.White,
            modifier = Modifier.weight(1f), textAlign = TextAlign.Center
        )
    }
    ConfigOneColumn(label = "开启角度修正") {
        // 是否显示浮窗
        Switch(
            modifier = Modifier.height(40.dp),
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Color(android.graphics.Color.parseColor("#ff19a0fd"))
            ),
            checked = autoCorrect, onCheckedChange = {
                autoCorrect = it
                SharedPreferencesManager.setBooleanData("methane_correction_state", it)
            })
    }
    ConfigOneColumn(label = "是否自动修正") {
        // 是否显示浮窗
        Switch(
            modifier = Modifier.height(40.dp),
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Color(android.graphics.Color.parseColor("#ff19a0fd"))
            ),
            checked = autoCorrectState, onCheckedChange = {
                autoCorrectState = it
                SharedPreferencesManager.setBooleanData("methane_correction_auto_state", it)
            })
    }
    if (!autoCorrectState) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "偏航角度修正",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White
                )
                Row() {
                    OutlinedTextField(
                        modifier = Modifier.fillMaxWidth(0.4f),
                        value = yawCorrection, onValueChange = {
                            yawCorrection = it
                            SharedPreferencesManager.setStringData("methane_correction_yaw", it)

                        }, colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        maxLines = 1,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    Text(text = "°", color = Color.White)
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "俯仰角度修正",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White
                )
                Row() {
                    OutlinedTextField(
                        modifier = Modifier.fillMaxWidth(0.4f),
                        value = pitchCorrection, onValueChange = {
                            pitchCorrection = it
                            SharedPreferencesManager.setStringData("methane_correction_pitch", it)

                        }, colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        maxLines = 1,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    Text(text = "°", color = Color.White)
                }

            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {

            TextButton(onClick = {
                pitchCorrection = "-0.4"
                yawCorrection = "-4.2"
                SharedPreferencesManager.setStringData("methane_correction_yaw", yawCorrection)
                SharedPreferencesManager.setStringData("methane_correction_pitch", pitchCorrection)
            }) {

                Text("10米参考值", color = Color.Blue)
            }
            TextButton(onClick = {
                pitchCorrection = "0"
                yawCorrection = "-4.7"
                SharedPreferencesManager.setStringData("methane_correction_yaw", yawCorrection)
                SharedPreferencesManager.setStringData("methane_correction_pitch", pitchCorrection)
            }) {
                Text("30米参考值", color = Color.Blue)
            }
            TextButton(onClick = {
                pitchCorrection = "0"
                yawCorrection = "-2.2"
                SharedPreferencesManager.setStringData("methane_correction_yaw", yawCorrection)
                SharedPreferencesManager.setStringData("methane_correction_pitch", pitchCorrection)
            }) {
                Text("50米参考值", color = Color.Blue)
            }
            TextButton(onClick = {
                pitchCorrection = "-1.2"
                yawCorrection = "-3.0"
                SharedPreferencesManager.setStringData("methane_correction_yaw", yawCorrection)
                SharedPreferencesManager.setStringData("methane_correction_pitch", pitchCorrection)
            }) {
                Text("80米参考值", color = Color.Blue)
            }
        }
    }

}

/**
 * 甲烷模拟数据子菜单
 */
@Composable
fun DeviceLogChild(setShowChildCfg: (Boolean) -> Unit) {
    val mainVm = MainVmLocal.current

    // 日期格式化
    val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    // 默认当天日期
    var currentDate by remember { mutableStateOf(Calendar.getInstance()) }

    // 分批数据数量
    val onePageSize = 100

    // 详细数据分页
    var pageNum by remember { mutableIntStateOf(1) }

    var dataHasNotMore by remember { mutableStateOf(false) }

    // 滚动状态
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    // 日志数据
    var logList = remember { mutableStateListOf<String>() }

    val context = LocalContext.current

    val directory = File(context.getExternalFilesDir(null) ?: context.filesDir, ConstantUtil.DEVICE_LOG_DIR)
    val day = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(currentDate.time)
    val logFiles = listOf(File(directory, "$day.previous.log"), File(directory, "$day.log"))
    var refreshCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(currentDate, refreshCount) {
        // 日期变化重新加载日志文件
        dataHasNotMore = false
        pageNum = 1
        logList.clear()
        listState.scrollToItem(scrollOffset = 0, index = 0)
//        val logResultList = mainVm.loadLogList(formatter.format(currentDate.time), pageNum, onePageSize)
//        if (logResultList.size != onePageSize) {
//            dataHasNotMore = true
//        }

        val lines = withContext(Dispatchers.IO) {
            logFiles.flatMap { file ->
                try {
                    file.readLines()
                } catch (_: java.io.IOException) {
                    emptyList()
                }
            }.mapIndexed { index, line -> "${index + 1}-$line" }.asReversed()
        }
        logList.addAll(lines)
        dataHasNotMore = lines.isEmpty()

    }

//    LaunchedEffect(listState) {
//        snapshotFlow { listState.layoutInfo.visibleItemsInfo }.filter{
//
//            val totalItems = listState.layoutInfo.totalItemsCount
//            val lastVisibleItemIndex = it.lastOrNull()?.index ?: -1
//            totalItems > 0 && lastVisibleItemIndex >= totalItems - 10
//        }.distinctUntilChanged()
//            .debounce(300)
//            .collectLatest{
//                if (dataHasNotMore) {
//                    return@collectLatest
//                }
//                pageNum +=1
//                val logResultList = mainVm.loadLogList(formatter.format(currentDate.time), pageNum, onePageSize)
//                if (logResultList.size != onePageSize) {
//                    dataHasNotMore = true
//                }
//            }
//    }

    DisposableEffect(Unit) {
        onDispose {
            scope.launch {
                listState.scrollToItem(scrollOffset = 0, index = 0)
            }
        }
    }

    Row(
        modifier =
            Modifier.fillMaxWidth()
    ) {
        Icon(
            Icons.Default.KeyboardArrowLeft,
            contentDescription = "Device Log",
            tint = Color.White,
            modifier = Modifier.clickable {
                setShowChildCfg(false)
            }
        )
        Text(
            text = "Device Log(debug)",
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row() {
            Icon(
                Icons.Default.Refresh,
                tint = Color.White,
                contentDescription = "refresh",
                modifier = Modifier.clickable {
                    var newCurrentDate = (currentDate.clone() as Calendar)
                    newCurrentDate.add(Calendar.SECOND, -1)
                    currentDate = newCurrentDate
                })
        }

        Row() {
            Icon(Icons.Filled.PlayArrow, modifier = Modifier
                .size(18.dp)
                .rotate(180f)
                .clickable {
                    var newCurrentDate = (currentDate.clone() as Calendar)
                    newCurrentDate.add(Calendar.DAY_OF_YEAR, -1)
                    currentDate = newCurrentDate
                }, tint = Color.LightGray, contentDescription = "左")
            Text(
                "${formatter.format(currentDate.time)}",
                color = Color.White,
                modifier = Modifier
                    .padding(4.dp)
                    .background(Color.Black)
            )
            Icon(Icons.Filled.PlayArrow, modifier = Modifier
                .size(18.dp)
                .clickable {
                    var newCurrentDate = (currentDate.clone() as Calendar)
                    newCurrentDate.add(Calendar.DAY_OF_YEAR, 1)
                    if (newCurrentDate.after(Calendar.getInstance())) {
                        newCurrentDate = Calendar.getInstance().clone() as Calendar
                    }
                    currentDate = newCurrentDate

                }, tint = Color.LightGray, contentDescription = "右")
        }

        Row() {
            Icon(
                Icons.Default.Delete,
                tint = Color.White,
                contentDescription = "delete",
                modifier = Modifier.clickable {
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            logFiles.forEach { it.delete() }
                        }
                        refreshCount++
                    }
                })
        }
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .height(300.dp)
            .background(Color.Black)
            .border(1.dp, Color.DarkGray)
            .padding(4.dp),
        state = listState,
    ) {
        items(logList) { oneLog ->
            Text("$oneLog", color = Color.White, fontSize = 8.sp, softWrap = true)
        }
        if (dataHasNotMore) {
            item {
                listNoMore()
            }
        }
    }
}

@Composable
fun DeviceDebugChild(setShowChildCfg: (Boolean) -> Unit) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
    ) {
        Icon(
            Icons.Default.KeyboardArrowLeft,
            contentDescription = "设备功能调试",
            tint = Color.White,
            modifier = Modifier.clickable {
                setShowChildCfg(false)
            }
        )
        Text(
            text = "Device Debug",
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center
        )
    }
    TestMediaLib()
}


/**
 * 测试组件1
 */
@OptIn(ExperimentalStdlibApi::class)
@Composable
fun TestMediaLib(){
    val mainVm = MainVmLocal.current
    // 媒体库打开状态
    var mediaLibOpenState by remember { mutableStateOf(false) }

    var mediaDebugType by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
// 媒体文件列表状态监听器
    var mediaFileListStateListener: MediaFileListStateListener? = null

    // 媒体文件列表状态
    var mediaFileListStateListen by remember { mutableStateOf<MediaFileListState?>(null) }

    var mediaTestMsg by remember { mutableStateOf("") }

    var mediaIndex by remember {mutableStateOf(0)}

    var testPullMediaName by remember { mutableStateOf("")}

    val scope = rememberCoroutineScope()
    fun pullMedia(pullType:String) {
        mediaDebugType = pullType
        mediaTestMsg = "${LocalTime.now()}:start pullMedia-${pullType};\n"
        // 拉取媒体
        MediaManager.getInstance()
            .pullMediaFileListFromCamera(PullMediaFileListParam.Builder().filter(MediaFileFilter.ALL).build(), object : CompletionCallback {
                override fun onSuccess() {
                    // 拉取文件成功
                    ViewUtil.showToast(context, "拉取媒体文件成功")
                    mediaTestMsg += "${LocalTime.now()}:pullSuccess;\n"
                }

                override fun onFailure(p0: IDJIError) {
                    ViewUtil.showToast(context, context.getString(com.kingfisheruav.uavbase.R.string.PullMediaFailure))
                    mediaTestMsg += "${LocalTime.now()}:pullFailure;\n"
                }
            })
    }

    LaunchedEffect(mediaFileListStateListen) {
        if (mediaFileListStateListen == MediaFileListState.UP_TO_DATE) {
            // 拉取成功，获得所有文件数据
            val mediaList = MediaManager.getInstance().mediaFileListData
            AppLog.i("TestMediaLib", "pull mediaList $mediaList")
            val testFile = mediaList.data.getOrNull(mediaIndex++);
            if (mediaIndex >= mediaList.data.size) {
                mediaIndex = 0
            }
            if (mediaDebugType == "thumb") {
                AppLog.i("TestMediaLib", "thumb file $testFile")
                mediaTestMsg += "${LocalTime.now()}:thumb start,${testFile?.fileName};\n"
                testFile?.pullThumbnailFromCamera(object :
                    CompletionCallbackWithParam<Bitmap> {
                    override fun onSuccess(p0: Bitmap?) {
                        val imageBitmap = p0?.asImageBitmap()
                        mediaTestMsg += "${LocalTime.now()}:publlThumbSuccess;imageSize:${p0?.byteCount}\n"
                    }

                    override fun onFailure(p0: IDJIError) {
                        mediaTestMsg += "${LocalTime.now()}:publlThumbFailure;\n"

                    }

                })
                mediaDebugType = null
            } else if (mediaDebugType == "preview") {
                AppLog.i("TestMediaLib", "preview file $testFile")
                mediaTestMsg += "${LocalTime.now()}:preview start,${testFile?.fileName};\n"
                testFile?.pullPreviewFromCamera(object :
                    CompletionCallbackWithParam<Bitmap> {
                    override fun onSuccess(p0: Bitmap?) {
                        mediaTestMsg += "${LocalTime.now()}:pullPreviewSuccess;imageSize:${p0?.byteCount}\n"
                    }

                    override fun onFailure(p0: IDJIError) {
                        mediaTestMsg += "${LocalTime.now()}:pullPreviewFailure;\n"

                    }

                })
                mediaDebugType = null
            } else if (mediaDebugType == "origin") {
                AppLog.i("TestMediaLib", "origin file $testFile")
                mediaTestMsg += "${LocalTime.now()}:origin start;\n"
                var pullSize = 0L
                testFile?.pullOriginalMediaFileFromCamera(0,object : MediaFileDownloadListener {
                    override fun onStart() {
                    }

                    override fun onProgress(total: Long, current: Long) {

                    }

                    override fun onRealtimeDataUpdate(data: ByteArray?, position: Long) {
                        pullSize += data?.size ?: 0
                    }

                    override fun onFinish() {
                        mediaTestMsg += "${LocalTime.now()}:pullOriginSuccess;pullSize:${pullSize}\n"
                    }

                    override fun onFailure(error: IDJIError?) {
                    }
                })
                mediaDebugType = null
            } else if (mediaDebugType == "mopThumb" || mediaDebugType == "mopOrigin") {


            }
        }
    }

    LaunchedEffect(mediaLibOpenState) {
        mediaIndex= 0
        if (mediaLibOpenState) {
            MediaManager.getInstance().enable(object : CompletionCallback {
                override fun onSuccess() {
                    // 消息提醒
                    ViewUtil.showToast(
                        context,
                        "Medialib Open success",
                        Toast.LENGTH_SHORT
                    )
                }

                override fun onFailure(p0: IDJIError) {
                    // 消息提醒
                    ViewUtil.showToast(
                        context,
                        "Medialib Open failure",
                        Toast.LENGTH_SHORT
                    )
                }
            })
            mediaFileListStateListener = object : MediaFileListStateListener {
                override fun onUpdate(mediaFileListState: MediaFileListState?) {
                    mediaFileListStateListen = mediaFileListState
                    AppLog.i("mediaLibComponent", "mediaFileListState $mediaFileListState")
                }

            }
            MediaManager.getInstance().addMediaFileListStateListener(mediaFileListStateListener)

        } else {

            MediaManager.getInstance().removeAllMediaFileListStateListener()
            MediaManager.getInstance().stopPullMediaFileListFromCamera()
            MediaManager.getInstance().release()
            MediaManager.getInstance().disable(object : CompletionCallback {
                override fun onSuccess() {
                    // 消息提醒
                    ViewUtil.showToast(
                        context,
                        "Medialib close success",
                        Toast.LENGTH_SHORT
                    )
                }

                override fun onFailure(p0: IDJIError) {
                    // 消息提醒
                    ViewUtil.showToast(
                        context,
                        "Medialib close failure",
                        Toast.LENGTH_SHORT
                    )
                }
            })
        }
    }

    ConfigOneColumn(label = "MediaLibOpen") {
        // 是否显示浮窗
        Switch(
            modifier = Modifier.height(40.dp),
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Color(android.graphics.Color.parseColor("#ff19a0fd"))
            ),
            checked = mediaLibOpenState, onCheckedChange = {
                mediaLibOpenState = !mediaLibOpenState
            })
    }

    ConfigOneColumn(label = "") {
        // 上传文件测试
        Button(
            modifier = Modifier
                .padding(0.dp)
                .height(32.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(
                    android.graphics.Color.parseColor(
                        "#ff1e79fe"
                    )
                )
            ),
            shape = RoundedCornerShape(4.dp),
            contentPadding = PaddingValues(6.dp),
            onClick = {
                // 测试缩略图拉取时间
                pullMedia("thumb")
            }) {
            Text("PullThumb")
        }
    }

    ConfigOneColumn(label = "") {
        // 上传文件测试
        Button(
            modifier = Modifier
                .padding(0.dp)
                .height(32.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(
                    android.graphics.Color.parseColor(
                        "#ff1e79fe"
                    )
                )
            ),
            shape = RoundedCornerShape(4.dp),
            contentPadding = PaddingValues(6.dp),
            onClick = {
                // 测试缩略图拉取时间
                pullMedia("preview")
            }) {
            Text("PullPreview")
        }
    }

    ConfigOneColumn(label = "") {
        // 上传文件测试
        Button(
            modifier = Modifier
                .padding(0.dp)
                .height(32.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(
                    android.graphics.Color.parseColor(
                        "#ff1e79fe"
                    )
                )
            ),
            shape = RoundedCornerShape(4.dp),
            contentPadding = PaddingValues(6.dp),
            onClick = {
                // 测试缩略图拉取时间
                pullMedia("origin")
            }) {
            Text("PullOrigin")
        }
    }


    fun pullMopMedia(pullType:String) {
        mediaDebugType = pullType
        mediaTestMsg = "${LocalTime.now()}:\n"


        var handleFile = "JW_20251225132003_1.jpg"
        if (testPullMediaName?.isNotBlank() == true) {
            handleFile = testPullMediaName
        }
        scope.launch(Dispatchers.IO) {
//            var handleFile = testFile?.fileName ?: return@launch
            if (mediaDebugType == "mopThumb") {
                handleFile = "thumb_" + handleFile;
            }
            mediaTestMsg += "${LocalTime.now()}:mopstart $mediaDebugType,${handleFile};\n"
            // 发送拉取文件请求
            var sendData = ByteBuffer.allocate(4 + handleFile.length)
                .put(ConstantUtil.PAYLOAD_MOP_MSG_CONTROL_HEAD)
                .putShort(0.toShort())
                .put(ConstantUtil.PAYLOAD_MSG_CONTROL_TYPE_PAYLOAD_UPDATE)
                .put(handleFile.toByteArray(Charset.defaultCharset())).array()
            val result = mainVm.pipelineWrite(sendData)
            AppLog.i(
                "pipelineSettingTest",
                "send ${sendData.size} ${sendData.joinToString(" ") { "%02x".format(it.toInt() and 0XFF) }} result $result"
            )
            val pipelineResult = mainVm.pipelineRead()
            AppLog.i(
                "pipelineSettingTest",
                "pipeline partResultResult ${pipelineResult?.size}"
            )
//
            if (pipelineResult == null) {
                mediaTestMsg += "${LocalTime.now()}:mopResult null;\n"
                return@launch
            }
            AppLog.i(
                "pipelineSettingTest",
                "pipeline result msg ${
                    pipelineResult.joinToString(" ") {
                        "%02x".format(it.toInt() and 0xFF)
                    }
                }"
            )
            if (pipelineResult.get(0) == ConstantUtil.PAYLOAD_MOP_MSG_CONTROL_RESP_HEAD
                && pipelineResult.get(4) == ConstantUtil.PAYLOAD_MSG_ACK
            ) {
                // 表示成功
                mediaTestMsg += "${LocalTime.now()}:mopResult startPull;\n"
            } else {
                mediaTestMsg += "${LocalTime.now()}:mopResult pullFailure with 0;\n"
                return@launch
            }

            // 如果成功，则循环发送拉取文件请求（按序号拉取)
            var partSort = 1
            val baos = ByteArrayOutputStream() // 用于在内存中合并文件流
            while (true) {
                // 开始拉取
                var sendData = ByteBuffer.allocate(4)
                    .put(ConstantUtil.PAYLOAD_MOP_MSG_FILE_HEAD)
                    .putShort(partSort.toShort())
                    .put(ConstantUtil.PAYLOAD_MSG_CONTROL_HEAD).array()
                var resultData = mainVm.pipelineWrite(sendData)
                AppLog.i(
                    "MessageRetryService",
                    "$partSort send ${sendData.size} ${
                        sendData.joinToString(" ") {
                            "%02x".format(it.toInt() and 0XFF)
                        }
                    } result $resultData"
                )
                // 判断响应
                val partResult = mainVm.pipelineRead()
                AppLog.i(
                    "MessageRetryService",
                    "$partSort pipeline partResultResult ${partResult?.size}"
                )

                if (partResult != null) {
                    AppLog.i(
                        "MessageRetryService",
                        "$partSort pipeline result msg ${
                            partResult.joinToString(" ") {
                                "%02x".format(it.toInt() and 0xFF)
                            }
                        }"
                    )

                }
                if (partResult != null && partResult.get(0) == ConstantUtil.PAYLOAD_MOP_MSG_FILE_RESP_HEAD
                ) {
                    // 表示成功,生成文件流
                    baos.write(partResult.copyOfRange(4, partResult.size))
                } else if (partResult != null && partResult.get(0) == ConstantUtil.PAYLOAD_MOP_MSG_FILE_END_RESP_HEAD) {

                    // 判断如果接收到的数据长度是5,且最后一位是00.表示失败
                    if (partResult.size == 5 && partResult.get(4) == ConstantUtil.PAYLOAD_MSG_NULL) {
                        mediaTestMsg += "${LocalTime.now()}:mopResult pull failure with 00;\n"

                        return@launch
                    }

                    //表示文件接收完成，验证文件md5码
//                        val endMd5 =
//                            partResult.copyOfRange(4, 9).toString(
//                                Charset.defaultCharset()
//                            );
                    // 获取合并后的完整文件数据
                    val mergedData = baos.toByteArray()

                    // 取索引1,2的byte，转换为int 比较文件大小
                    val resultSize =
                        ByteBuffer.wrap(partResult.copyOfRange(4, 8)).order(ByteOrder.BIG_ENDIAN).int
                    if (resultSize == mergedData.size) {
                        // 文件接收完成处理
                        mediaTestMsg += "${LocalTime.now()}:mopResult pullSuccess ${mergedData.size};\n"
                        return@launch
                    } else {
                        return@launch
                    }

//                        // 计算MD5
//                        val md = MessageDigest.getInstance("MD5")
//                        val md5Bytes = md.digest(mergedData)
//
//                        val md5Str = md5Bytes.toHexString()
//                        val checkResult = md5Str == endMd5
//                        if (!checkResult) {
//                            return@repeat
//                        }
//                        return mergedData
                } else {
                    return@launch
                }
                partSort++
            }
        }
//        // 拉取媒体
//        MediaManager.getInstance()
//            .pullMediaFileListFromCamera(
//                PullMediaFileListParam.Builder().filter(MediaFileFilter.ALL).build(),
//                object : CompletionCallback {
//                    override fun onSuccess() {
//                        // 拉取文件成功
//                        ViewUtil.showToast(context, "拉取媒体文件成功")
//                    }
//
//                    override fun onFailure(p0: IDJIError) {
//                        ViewUtil.showToast(
//                            context,
//                            context.getString(com.kingfisheruav.uavbase.R.string.PullMediaFailure)
//                        )
//                    }
//                })
    }
    /**
     * mop拉取照片内容
     */
    ConfigOneColumn(label = "MopPullDebug") {
        Box(
            modifier = Modifier
                .height(34.dp).fillMaxWidth()
                .border(1.dp, Color(0xff7d7578), RoundedCornerShape(4.dp))
                .padding(start = 6.dp),
            contentAlignment = Alignment.Center
        ) {
        BasicTextField(
            value = testPullMediaName,
            cursorBrush = SolidColor(Color.White),
            textStyle = TextStyle.Default.copy(color = Color.White),
            onValueChange = {
                testPullMediaName = it
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                imeAction = ImeAction.Done
            )
        )
            }
    }
    ConfigOneColumn(label = "") {

            Button(
                modifier = Modifier
                    .padding(0.dp)
                    .height(32.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(
                        android.graphics.Color.parseColor(
                            "#ff1e79fe"
                        )
                    )
                ),
                shape = RoundedCornerShape(4.dp),
                contentPadding = PaddingValues(6.dp),
                onClick = {
                    // 测试缩略图拉取时间
                    pullMopMedia("mopThumb")
                }) {
                Text("PullThumb")
            }
    }
    ConfigOneColumn(label = "") {
            Button(
                modifier = Modifier
                    .padding(0.dp)
                    .height(32.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(
                        android.graphics.Color.parseColor(
                            "#ff1e79fe"
                        )
                    )
                ),
                shape = RoundedCornerShape(4.dp),
                contentPadding = PaddingValues(6.dp),
                onClick = {
                    // 测试缩略图拉取时间
                    pullMopMedia("mopOrigin")
                }) {
                Text("PullOrigin")
            }
    }
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(mediaTestMsg, color = Color.White)
    }

}


/**
 * 管道测试子组件
 */
@OptIn(ExperimentalStdlibApi::class)
@Composable
fun PipelineTestChild(setShowChildCfg: (Boolean) -> Unit) {

    val payloadInfoVm = PayloadInfoVmLocal.current

    // 是否开启通道
    var pipelineReceive by remember { mutableStateOf(false) }
    var pipelineSend by remember { mutableStateOf(false) }

    val pipelines = remember { mutableStateMapOf<Int, Pipeline>() }

    val pipelinesContent = remember { mutableStateMapOf<Int, String>() }

    var sendCount by remember { mutableStateOf(0) }
    var receivedCount by remember { mutableStateOf(0) }
//    val pipelineTransState = remember { mutableStateMapOf<Int, Map<String,Int>>() }
    val coroutineScope = rememberCoroutineScope()

    val receiveList = remember { mutableStateListOf<String>() }

    val mainVm = MainVmLocal.current

//
//    //button触发生成异常数据
//    val simulateAlarmData by payloadInfoVm.simulateAlarmData.observeAsState(false)
//
//    // 甲烷接收到的数据
//    val payloadRecord by payloadInfoVm.payloadRecord.observeAsState(null)
//    // 飞行数据
//    val flightSourceDataDebug by payloadInfoVm.flightSourceDataDebug.observeAsState("")
//
//
//    // 甲烷过滤规则
//    val methaneAdjustRule by payloadInfoVm.methaneAdjustRule.observeAsState(null)

    LaunchedEffect(pipelineSend) {
        coroutineScope.launch(Dispatchers.IO) {
            if (pipelineSend) {
                while (pipelineSend) {

                    payloadInfoVm.handleQueue.offer(
                        mutableMapOf(
                            "type" to "string",
                            "content" to "appPiplineMsg 123456789"
                        )
                    )
//
//                pipelines.forEach { t, u ->
//                    val sendMsg = "appPiplineMsg 123456789".toByteArray()
//                    val result = u.writeData(sendMsg)
//                    var stateMap = pipelineTransState.get(t)
//                    if (stateMap == null) {
//                        stateMap = mutableMapOf("send" to result.length)
//                    }
//                    pipelineTransState.put(t, stateMap!!)
//                }
                    delay(1000)
                }
            }
        }
    }

    LaunchedEffect(pipelineReceive) {
        coroutineScope.launch(Dispatchers.IO) {
            var receiveNumber = 0
            receiveList.clear()
            val data = ByteArray(1024000)
            if (pipelineReceive) {
                receivedCount = 0
                while (pipelineReceive) {
                    pipelines.forEach { t, u ->
                        data.fill(0)
                        val result = u.readData(data)
                        receiveNumber++
                        receiveList.add("$receiveNumber:${result.length}  ")
                        AppLog.i("pipelineReceived", "received result $result")
                        if (result.length > 0) {
                            coroutineScope.launch {
//                                pipelinesContent.put(t, String(data.copyOf(result.length), Charsets.UTF_8))
                                receivedCount += result.length
                            }

                        }

                    }
                    delay(100)
                }
            }
        }

    }

//    DisposableEffect(Unit) {
//
//        payloadInfoVm.handleQueue.clear()
//        pipelinesContent.clear()
//        //添加管道监听器
//        val listenerObj= object:PipelineConnectionListener{
//            override fun onPipelineConnectionUpdate(pipelineMap: MutableMap<Int, Pipeline>?) {
//                AppLog.i("pipelineManager", "pipelineMap $pipelineMap")
//
//                pipelines.clear()
//                pipelineMap?.forEach { t, u ->
//                    pipelines.put(u.id, u )
//                }
//            }
//        }
//        PipelineManager.getInstance().addPipelineConnectionListener(listenerObj)
//        // 进入页面触发管道连接
//        val rs = PipelineManager.getInstance().connectPipeline(ConstantUtil.CH4_PAYLOAD_PIPELINE_ID,
//            PipelineDeviceType.PAYLOAD, TransmissionControlType.UNRELIABLE)
//        AppLog.i("pipelineConnect", "result $rs")
//        coroutineScope.launch(Dispatchers.IO) {
//            while(true) {
//                delay(100)
//                val handleData = payloadInfoVm.handleQueue.take()
//                AppLog.i("waitHandleMsg", "handleData $handleData")
//                val handleType = handleData.get("type")
//
//
//                val pipeline = pipelines.get(ConstantUtil.CH4_PAYLOAD_PIPELINE_ID)
//                if (pipeline == null || pipeline.pipelineState != PipelineState.CONNECTED) {
//                    payloadInfoVm.handleQueue.offer(handleData)
//                    delay(1000)
//                    val rs = PipelineManager.getInstance().connectPipeline(ConstantUtil.CH4_PAYLOAD_PIPELINE_ID,
//                        PipelineDeviceType.PAYLOAD, TransmissionControlType.UNRELIABLE)
//                    AppLog.i("pipelineConnect", "result $rs")
//                    if (rs != null) {
//                        delay(1000)
//                        val rs = PipelineManager.getInstance().disconnectPipeline(ConstantUtil.CH4_PAYLOAD_PIPELINE_ID,
//                            PipelineDeviceType.PAYLOAD, TransmissionControlType.UNRELIABLE)
//                        AppLog.i("pipelineDisConnect", "result $rs")
//                    }
//                    continue
//                }
//                var resultData:DataResult
//                if (handleType == "string") {
//                    resultData = pipeline.writeData(handleData.get("content").toString().toByteArray())
//                    coroutineScope.launch{
//                        sendCount += resultData.length
//                    }
//                } else if(handleType == "file"){
//
//                    // 处理文件并分批发送消息，如果还失败则写入队列
//                    withContext(Dispatchers.IO) {
//                        val handleFile = handleData.get("file") as File
//                        val raf = RandomAccessFile(handleFile, "r")
//                        var handlePosition = handleData.get("position") as Long
//                        if (handlePosition >= raf.length())
//                        {
//                            // 已经处理完毕
//                            return@withContext
//                        }
//                        raf.seek(handlePosition)
//
//                        val buffer = ByteArray(1024)
//                        var bytesRead:Int
//                        while(raf.read(buffer).also{ bytesRead = it} != -1) {
//                            val chunk = buffer.copyOfRange(0, bytesRead)
//                            buffer.fill(0)
//                            resultData = pipeline.writeData(chunk)
//                            AppLog.i("piplineSendFile", "send ${chunk.size} result $resultData")
//                            if (resultData.length != -1) {
//                                handlePosition+=bytesRead
//                            } else {
//                                payloadInfoVm.handleQueue.offer(mutableMapOf("type" to "file","file" to handleFile,"position" to handlePosition ))
//                                // 如果传输出错，断开连接
//                                val rs = PipelineManager.getInstance().disconnectPipeline(ConstantUtil.CH4_PAYLOAD_PIPELINE_ID,
//                                    PipelineDeviceType.PAYLOAD, TransmissionControlType.UNRELIABLE)
//                                AppLog.i("pipelineDisConnect", "trans error to disconnect result $rs")
//                                delay(1000)
//                                break
//                            }
//                            coroutineScope.launch{
//                                sendCount += resultData.length
//                            }
//                            delay(100)
//                        }
//                    }
//                }
//            }
//        }
//
//
//        onDispose {
//            PipelineManager.getInstance().removePipelineConnectionListener(listenerObj)
//            payloadInfoVm.handleQueue.clear()
//            val rs = PipelineManager.getInstance().disconnectPipeline(ConstantUtil.CH4_PAYLOAD_PIPELINE_ID,
//                PipelineDeviceType.PAYLOAD, TransmissionControlType.UNRELIABLE)
//            AppLog.i("pipelineDisConnect", "result $rs")
//        }
//    }
    val context = LocalContext.current;
    var testFileName by remember { mutableStateOf("") };

    var testFile by remember { mutableStateOf<File?>(null) }
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->

        uri?.let {
            val rs = PipelineManager.getInstance().disconnectPipeline(
                ConstantUtil.CH4_PAYLOAD_PIPELINE_ID,
                PipelineDeviceType.PAYLOAD, TransmissionControlType.UNRELIABLE
            )
            AppLog.i("pipelineDisConnect", "trans error to disconnect result $rs")
            // 进入页面触发管道连接
            val rs2 = PipelineManager.getInstance().connectPipeline(
                ConstantUtil.CH4_PAYLOAD_PIPELINE_ID,
                PipelineDeviceType.PAYLOAD, TransmissionControlType.UNRELIABLE
            )
            AppLog.i("pipelineConnect", "result $rs2")

            testFile = copyUriToFile(context, it)
            if (testFileName.isBlank()) {
                uri.path?.let {
                    val pathAr = it.split("/")
                    testFileName = pathAr.get(pathAr.size - 1)
                }
            }
            payloadInfoVm.handleQueue.offer(
                mutableMapOf(
                    "type" to "file",
                    "file" to testFile!!,
                    "position" to 0L
                )
            )
        }
    }

    Row(
        modifier =
            Modifier.fillMaxWidth()
    ) {
        Icon(
            Icons.Default.KeyboardArrowLeft,
            contentDescription = "甲烷数据模拟",
            tint = Color.White,
            modifier = Modifier.clickable {
                setShowChildCfg(false)
            }
        )
        Text(
            text = "Pipeline Connect(debug)",
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center
        )
    }
    ConfigOneColumn(label = "Start Pipeline Receiver") {
        // 是否显示浮窗
        Switch(
            modifier = Modifier.height(40.dp),
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Color(android.graphics.Color.parseColor("#ff19a0fd"))
            ),
            checked = pipelineReceive, onCheckedChange = {
                pipelineReceive = !pipelineReceive
            })
    }
    ConfigOneColumn(label = "Start Pipeline Sender") {
        // 是否显示浮窗
        Switch(
            modifier = Modifier.height(40.dp),
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Color(android.graphics.Color.parseColor("#ff19a0fd"))
            ),
            checked = pipelineSend, onCheckedChange = {
                pipelineSend = !pipelineSend
            })
    }
    pipelines.forEach { (t, u) ->
        Row() {
            Text(
                "Pipeline(${t})：${if (u.pipelineState == PipelineState.CONNECTED) "Connected" else "Disconnected"}, send:${sendCount},received:${receivedCount}",
                color = Color.White,
                fontSize = 8.sp
            )
        }
        Row() {
            Text("Pipeline(${t}):", color = Color.White, fontSize = 8.sp)
            Text(receiveList.joinToString(";"), color = Color.White, fontSize = 8.sp)
        }
    }

    ConfigOneColumn(label = "Test file Send") {
        // 上传文件测试
        Button(
            modifier = Modifier
                .padding(0.dp)
                .height(32.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(
                    android.graphics.Color.parseColor(
                        "#ff1e79fe"
                    )
                )
            ),
            shape = RoundedCornerShape(4.dp),
            contentPadding = PaddingValues(6.dp),
            onClick = {
                pipelineSend = false
                pipelinesContent.clear()
                sendCount = 0
                receivedCount = 0
                launcher.launch("*/*")
            }) {
            Text("Select File")
        }
    }

    suspend fun receivePipelineResult(validPipeline: Pipeline, readBuffer: ByteArray): ByteArray? {
        val startTag = System.currentTimeMillis();

        while (true) {
            readBuffer.fill(0)
            val result = validPipeline.readData(readBuffer)
            if (result.length > 0) {
                return readBuffer.copyOfRange(0, result.length)
            }
            if (System.currentTimeMillis() - startTag > 5000) {
                // 如果接收数据超过5秒表示接收失败
                break;
            }
            delay(100)
        }
        return null;
    }

    fun logTimeTag(logTag: String): String {
        val now = LocalDateTime.now()
        val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS")
        val formatted = now.format(formatter)
        return formatted + " " + logTag
    }
    ConfigOneColumn(label = "Test file pull") {
        // 上传文件测试
        Button(
            modifier = Modifier
                .padding(0.dp)
                .height(32.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(
                    android.graphics.Color.parseColor(
                        "#ff1e79fe"
                    )
                )
            ),
            shape = RoundedCornerShape(4.dp),
            contentPadding = PaddingValues(6.dp),
            onClick = {
                receiveList.clear()
                pipelineSend = false
                pipelinesContent.clear()
                sendCount = 0
                receivedCount = 0
//                launcher.launch("*/*")
                // 开始发送拉取文件消息


                coroutineScope.launch(Dispatchers.IO) {
                    outer@ for (i in 0 until 1) {
                        // 20251011拉取文件
                        val testFilePath = "JW_20251016152841_1.jpg"

                        val logTag = testFilePath + "$i"

                        receiveList.add("${logTimeTag(logTag)} start pullfile from mop")
                        // 发送拉取文件请求
                        var sendData = ByteBuffer.allocate(4 + testFilePath.length)
                            .put(ConstantUtil.PAYLOAD_MOP_MSG_CONTROL_HEAD)
                            .putShort(0.toShort())
                            .put(ConstantUtil.PAYLOAD_MSG_CONTROL_TYPE_PAYLOAD_UPDATE)
                            .put(testFilePath.toByteArray(Charset.defaultCharset())).array()
                        val result = mainVm.pipelineWrite(sendData)
                        AppLog.i(
                            "pipelineSettingTest",
                            "send ${sendData.size} ${sendData.joinToString(" ") { "%02x".format(it.toInt() and 0XFF) }} result $result"
                        )
                        receiveList.add("${logTimeTag(logTag)} start pull file")

                        val pipelineResult = mainVm.pipelineRead()
                        AppLog.i(
                            "pipelineSettingTest",
                            "pipeline partResultResult ${pipelineResult?.size}"
                        )
//
                        if (pipelineResult == null) {
                            receiveList.add("${logTimeTag(logTag)} start pull file resp error null")
                            continue@outer
                        }
                        AppLog.i(
                            "pipelineSettingTest",
                            "pipeline result msg ${
                                pipelineResult.joinToString(" ") {
                                    "%02x".format(it.toInt() and 0xFF)
                                }
                            }"
                        )
                        if (pipelineResult.get(0) == ConstantUtil.PAYLOAD_MOP_MSG_CONTROL_RESP_HEAD
                            && pipelineResult.get(4) == ConstantUtil.PAYLOAD_MSG_ACK
                        ) {
                            // 表示成功
                            receiveList.add("${logTimeTag(logTag)} start pull file success with start")
                        } else {
                            receiveList.add("${logTimeTag(logTag)} start pull file error resp code")
                            continue@outer
                        }

                        // 如果成功，则循环发送拉取文件请求（按序号拉取)
                        var partSort = 1
                        val baos = ByteArrayOutputStream() // 用于在内存中合并文件流
                        while (true) {
                            // 开始拉取
                            var sendData = ByteBuffer.allocate(4)
                                .put(ConstantUtil.PAYLOAD_MOP_MSG_FILE_HEAD)
                                .putShort(0.toShort())
                                .put(partSort.toByte()).array()
                            var resultData = mainVm.pipelineWrite(sendData)
                            AppLog.i(
                                "pipelineSettingTest",
                                "$partSort send ${sendData.size} ${
                                    sendData.joinToString(" ") {
                                        "%02x".format(it.toInt() and 0XFF)
                                    }
                                } result $resultData"
                            )

                            receiveList.add("${logTimeTag(logTag)} start pull file $partSort")

                            // 判断响应
                            val partResult = mainVm.pipelineRead()
                            AppLog.i(
                                "pipelineSettingTest",
                                "$partSort pipeline partResultResult ${partResult?.size}"
                            )

                            if (partResult != null) {
                                AppLog.i(
                                    "pipelineSettingTest",
                                    "$partSort pipeline result msg ${
                                        partResult.joinToString(" ") {
                                            "%02x".format(it.toInt() and 0xFF)
                                        }
                                    }"
                                )

                            }
                            if (partResult != null && partResult.get(0) == ConstantUtil.PAYLOAD_MOP_MSG_FILE_RESP_HEAD
                            ) {
                                // 表示成功,生成文件流
                                baos.write(partResult.copyOfRange(4, partResult.size))
                                receiveList.add("${logTimeTag(logTag)} pull file $partSort success with ${partResult.size}")
                            } else if (partResult != null && partResult.get(0) == ConstantUtil.PAYLOAD_MOP_MSG_FILE_END_RESP_HEAD) {
                                // 判断如果接收到的数据长度是5,且最后一位是00.表示失败
                                if (partResult.size == 5 && partResult.get(4) == ConstantUtil.PAYLOAD_MSG_NULL)  {
                                    receiveList.add("${logTimeTag(logTag)} pull file $partSort error with 00")
                                    continue@outer
                                    break;
                                }

                                //表示文件接收完成，验证文件md5码
                                val endMd5 =
                                    partResult.copyOfRange(4, partResult.size).toString(
                                        Charset.defaultCharset()
                                    );
                                receiveList.add("${logTimeTag(logTag)} pull file $partSort finished md5 $endMd5")
                                // 获取合并后的完整文件数据
                                val mergedData = baos.toByteArray()

                                // 计算MD5
                                val md = MessageDigest.getInstance("MD5")
                                val md5Bytes = md.digest(mergedData)

                                val md5Str = md5Bytes.toHexString()
                                val checkResult = md5Str == endMd5
                                receiveList.add("${logTimeTag(logTag)} pull file checkmd5 $checkResult $endMd5 $md5Str ")
                                if (!checkResult) {
                                    continue@outer
                                }
                                break;
                            } else {
                                receiveList.add("${logTimeTag(logTag)} pull filePart $partSort error")
                            }
                            partSort++
                        }
                        // 文件接收完成处理
                        receiveList.add("${logTimeTag(logTag)} pull fillFinish length ${baos.size()}")

                        continue@outer
//                        if (validPipeline == null || validPipeline.pipelineState != PipelineState.CONNECTED) {
//                            receiveList.add("${logTimeTag(logTag)} checkpipelinestate error")
//                            continue@outer
//                        }
//                        // 发送拉取文件请求
//                        var sendData = ByteBuffer.allocate(4 + testFilePath.length)
//                            .put(ConstantUtil.PAYLOAD_MOP_MSG_CONTROL_HEAD)
//                            .putShort(0.toShort())
//                            .put(ConstantUtil.PAYLOAD_MSG_CONTROL_TYPE_PAYLOAD_UPDATE)
//                            .put(testFilePath.toByteArray(Charset.defaultCharset())).array()
//
//                        var resultData: DataResult = validPipeline.writeData(sendData)
//                        AppLog.i(
//                            "pipelineSettingTest",
//                            "send ${sendData.size} ${sendData.joinToString(" ") { "%02x".format(it.toInt() and 0XFF) }} result $resultData"
//                        )
//
//                        receiveList.add("${logTimeTag(logTag)} start pull file")
//                        val readDataBuffer = ByteArray(1124000)//1MB
//                        // 接收文件请求响应
//                        val pullRespResult = receivePipelineResult(validPipeline, readDataBuffer)
//                        AppLog.i(
//                            "pipelineSettingTest",
//                            "pipeline partResultResult ${pullRespResult?.size}"
//                        )
//
//                        if (pullRespResult == null) {
//                            receiveList.add("${logTimeTag(logTag)} start pull file resp error null")
//                            continue@outer
//                        }
//                        AppLog.i(
//                            "pipelineSettingTest",
//                            "pipeline result msg ${
//                                pullRespResult.joinToString(" ") {
//                                    "%02x".format(it.toInt() and 0xFF)
//                                }
//                            }"
//                        )
//                        if (pullRespResult.get(0) == ConstantUtil.PAYLOAD_MOP_MSG_CONTROL_RESP_HEAD
//                            && pullRespResult.get(4) == ConstantUtil.PAYLOAD_MSG_ACK
//                        ) {
//                            // 表示成功
//                            receiveList.add("${logTimeTag(logTag)} start pull file success with start")
//                        } else {
//                            receiveList.add("${logTimeTag(logTag)} start pull file error resp code")
//                            continue@outer
//                        }
//                        // 如果成功，则循环发送拉取文件请求（按序号拉取)
//                        var partSort = 1
//                        val baos = ByteArrayOutputStream() // 用于在内存中合并文件流
//                        while (true) {
//                            // 开始拉取
//                            var sendData = ByteBuffer.allocate(4)
//                                .put(ConstantUtil.PAYLOAD_MOP_MSG_FILE_HEAD)
//                                .putShort(0.toShort())
//                                .put(partSort.toByte()).array()
//                            var resultData: DataResult = validPipeline.writeData(sendData)
//                            AppLog.i(
//                                "pipelineSettingTest",
//                                "$partSort send ${sendData.size} ${
//                                    sendData.joinToString(" ") {
//                                        "%02x".format(it.toInt() and 0XFF)
//                                    }
//                                } result $resultData"
//                            )
//
//                            receiveList.add("${logTimeTag(logTag)} start pull file $partSort")
//
//                            // 判断响应
//                            val partResult = receivePipelineResult(validPipeline, readDataBuffer)
//                            AppLog.i(
//                                "pipelineSettingTest",
//                                "$partSort pipeline partResultResult ${partResult?.size}"
//                            )
//
//                            if (partResult != null) {
//                                AppLog.i(
//                                    "pipelineSettingTest",
//                                    "$partSort pipeline result msg ${
//                                        partResult.joinToString(" ") {
//                                            "%02x".format(it.toInt() and 0xFF)
//                                        }
//                                    }"
//                                )
//
//                            }
//                            if (partResult != null && partResult.get(0) == ConstantUtil.PAYLOAD_MOP_MSG_FILE_RESP_HEAD
//                            ) {
//                                // 表示成功,生成文件流
//                                baos.write(partResult.copyOfRange(4, partResult.size))
//                                receiveList.add("${logTimeTag(logTag)} pull file $partSort success with ${partResult.size}")
//                            } else if (partResult != null && partResult.get(0) == ConstantUtil.PAYLOAD_MOP_MSG_FILE_END_RESP_HEAD) {
//                                // 判断如果接收到的数据长度是5,且最后一位是00.表示失败
//                                if (partResult.size == 5 && partResult.get(4) == ConstantUtil.PAYLOAD_MSG_NULL)  {
//                                    receiveList.add("${logTimeTag(logTag)} pull file $partSort error with 00")
//                                    continue@outer
//                                    break;
//                                }
//
//                                //表示文件接收完成，验证文件md5码
//                                val endMd5 =
//                                    readDataBuffer.copyOfRange(4, partResult.size).toString(
//                                        Charset.defaultCharset()
//                                    );
//                                receiveList.add("${logTimeTag(logTag)} pull file $partSort finished md5 $endMd5")
//                                // 获取合并后的完整文件数据
//                                val mergedData = baos.toByteArray()
//
//                                // 计算MD5
//                                val md = MessageDigest.getInstance("MD5")
//                                val md5Bytes = md.digest(mergedData)
//
//                                val md5Str = md5Bytes.toHexString()
//                                val checkResult = md5Str == endMd5
//                                receiveList.add("${logTimeTag(logTag)} pull file checkmd5 $checkResult $endMd5 $md5Str ")
//                                if (!checkResult) {
//                                    continue@outer
//                                }
//                                break;
//                            } else {
//                                receiveList.add("${logTimeTag(logTag)} pull filePart $partSort error")
//                            }
//                            partSort++
//                        }
//                        // 文件接收完成处理
//                        receiveList.add("${logTimeTag(logTag)} pull fillFinish length ${baos.size()}")
                    }
                }
                // 循环接收响应文件流
                // 如果接收到结束标识，则判断结果；验证文件md5

//                    val startSendContentByte =
//                        "JW_20250303155037_1.jpg".toByteArray(Charset.defaultCharset())
//                    val result = withContext(Dispatchers.IO) {
////                        val sendData = ByteBuffer.allocate(4 + startSendContentByte.size)
////                            .put(ConstantUtil.PAYLOAD_MSG_CONTROL_HEAD)
////                            .putShort(0.toShort())
////                            .put(ConstantUtil.PAYLOAD_MSG_CONTROL_TYPE_MEDIA_DOWN)
////                            .put(startSendContentByte).array()
//
//                        var fileName = "test.png"
//                        var sendData = ByteBuffer.allocate(4 + fileName.length)
//                            .put(ConstantUtil.PAYLOAD_MOP_MSG_CONTROL_HEAD)
//                            .putShort(0.toShort())
//                            .put(ConstantUtil.PAYLOAD_MSG_CONTROL_TYPE_PAYLOAD_UPDATE)
//                            .put(fileName.toByteArray(Charset.defaultCharset())).array()
//                        val validPipeline = withContext(Dispatchers.IO) {
//                            mainVm.checkPipelineStatusAndConnect()
//                        }
//                        var resultData:DataResult = validPipeline!!.writeData(sendData)
//                        AppLog.i("pipelineSettingTest", "send ${sendData.size} ${sendData.joinToString(" ") { "%02x".format(it.toInt() and 0XFF)  }} result $resultData")
//                        if (resultData.length == -1) {
//                            false
//                        }
//                        // 比较时间
//                        val targetTime = System.currentTimeMillis()
//                        val readDataBuffer = ByteArray(1124000)//1MB
//                        val externalFilesDir = context.getExternalFilesDir(null)
//                        val projectPackageDir = File(externalFilesDir, "testDownloadMedia")
//                        if (!projectPackageDir.exists()) {
//                            projectPackageDir.mkdirs()
//                        }
//                        val projectFile = File(projectPackageDir, "testMedia${System.currentTimeMillis()}.jpg")
//
//                        try {
//                            val baos = ByteArrayOutputStream() // 用于在内存中合并文件流
////                            var outputStream = FileOutputStream(projectFile)
//
//                            while(true) {
//                                readDataBuffer.fill(0)
//                                delay(100)
//                                // 获得响应消息变量值，判断是否相等
//                                val result = validPipeline.readData(readDataBuffer)
//                                AppLog.i("pipelineSettingTest", "pipeline result $result")
//                                if (result.length > -1) {
//                                    val compareHead = readDataBuffer.copyOfRange(0, result.length)
//                                    val compareHeadControl = readDataBuffer.get(0);
//                                    val compareHeadType = readDataBuffer.get(3)
//                                    AppLog.i("pipelineSettingTest", "pipeline result msg ${compareHead.joinToString(" ") { "%02x".format(it.toInt() and 0xFF) }}")
//                                    if (compareHeadControl == ConstantUtil.PAYLOAD_MOP_MSG_FILE_HEAD
//                                        ) {
//                                        baos.write(readDataBuffer.copyOfRange(4, result.length))
//                                        continue
//                                    }else if (compareHeadControl == ConstantUtil.PAYLOAD_MOP_MSG_FILE_END_HEAD
//                                        ) {
//                                        val endResult = readDataBuffer.copyOfRange(4, result.length);
//                                        AppLog.i("pipelineSettingTest", "pipline result md5 ${endResult.toString(Charset.defaultCharset())}")
//                                        break;
//                                    }
//                                }
//                                if (System.currentTimeMillis() - targetTime > 10000) {
//                                    break
//                                }
//                            }
//                            baos.flush()
//
//                            // 获取合并后的完整文件数据
//                            val mergedData = baos.toByteArray()
//
//                            // 计算MD5
//                            val md = MessageDigest.getInstance("MD5")
//                            val md5Bytes = md.digest(mergedData)
//
//                            val md5Str = md5Bytes.toHexString()
//
//                            receiveList.add(md5Str)
//                            // 将MD5字节数组转换为十六进制字符串
//                            AppLog.i("pipelineSettingTest","real file md5 $md5Str")
//                        } catch (e:Exception) {
//
//                        }
//                        true
//                    }
//                }

                // 接收拉取的文件
            }) {
            Text("test pull file")
        }
    }
    // 垂直滚动列表，一行一个元素
    LazyColumn(
        modifier = Modifier
            .height(200.dp)
            .fillMaxWidth()
    ) {
        items(receiveList) { item ->
            Text(
                text = item,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                color = Color.White,
                fontSize = 10.sp
            )
        }
    }
    Row() {
        testFile?.path?.let {
            val pathAr = it.split("/")
            val fileName = pathAr.get(pathAr.size - 1)
            Text("File:$fileName Size:${testFile?.length()}", color = Color.White)
        }
    }
}


/**
 * 甲烷模拟数据子菜单
 */
@Composable
fun methaneSimulateChild(setShowChildCfg: (Boolean) -> Unit) {

    val payloadInfoVm = PayloadInfoVmLocal.current

    // 是否模拟数据
    val simulateMethaneData by payloadInfoVm.simulateMethaneData.observeAsState(false)

    //button触发生成异常数据
    val simulateAlarmData by payloadInfoVm.simulateAlarmData.observeAsState(false)

    // 甲烷接收到的数据
    val payloadRecord by payloadInfoVm.payloadRecord.observeAsState(null)
//    // 飞行数据
//    val flightSourceDataDebug by payloadInfoVm.flightSourceDataDebug.observeAsState("")


    // 甲烷过滤规则
    val methaneAdjustRule by payloadInfoVm.methaneAdjustRule.observeAsState(null)


    LaunchedEffect(Unit) {
    }


    Row(
        modifier =
            Modifier.fillMaxWidth()
    ) {
        Icon(
            Icons.Default.KeyboardArrowLeft,
            contentDescription = "甲烷数据模拟",
            tint = Color.White,
            modifier = Modifier.clickable {
                setShowChildCfg(false)
            }
        )
        Text(
            text = "Methane Simulate(debug)",
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center
        )
    }
    ConfigOneColumn(label = "Enable data simulation") {
        // 是否显示浮窗
        Switch(
            modifier = Modifier.height(40.dp),
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Color(android.graphics.Color.parseColor("#ff19a0fd"))
            ),
            checked = simulateMethaneData, onCheckedChange = {
                payloadInfoVm.setSimulateMethaneData(it)
            })
    }
    ConfigOneColumn(label = "") {
        // 触发生成异常数据
        Button(enabled = !simulateAlarmData, onClick = {
            payloadInfoVm.setSimulateAlarmData(true)
        }) {
            Text("Generate Exception", color = Color.White)
        }
    }
    Row() {
        Text("Methane Filter Rule：", color = Color.White, fontSize = 8.sp)
        Text(methaneAdjustRule.toString(), color = Color.White, fontSize = 6.sp)
    }

    Row() {
        Text("Simulation Data：", color = Color.White, fontSize = 8.sp)
        payloadRecord?.formatToJson()?.let { Text(it, color = Color.White, fontSize = 6.sp) }
    }

//    Row() {
//        Text("Source Flight Data：", color = Color.White, fontSize = 8.sp)
//        Text(flightSourceDataDebug, color = Color.White,fontSize = 6.sp)
//    }

}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun aiSitingWidget(setShowChildCfg: (Boolean) -> Unit) {
    val flyVm = FlyVmLocal.current

    // socket地址
    var socketAddr by remember { mutableStateOf("") };
    // 请求频率
    var accessFrequency by remember { mutableStateOf("5") };

    // 是否开始执行socket推流
    var enableAi by remember { mutableStateOf(false) }

    var componentIndexOpen by remember { mutableStateOf(false) }

    var componenetIndexStr by remember { mutableStateOf("") }

    val primaryComponentIndexType by flyVm.primaryComponentIndexType.observeAsState()
    val secondComponentIndexType by flyVm.secondComponentIndexType.observeAsState()
    val scope = rememberCoroutineScope()
    var cameraFrameListener: ICameraStreamManager.CameraFrameListener? = null

    var frameData: ByteArray? = null
    var frameWidth: Int? = null
    var frameHeight: Int? = null

    var jpegByteData: ByteArray? = null

    var testBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(enableAi) {
        if (cameraFrameListener != null) {
            CameraStreamManager.getInstance().removeFrameListener(cameraFrameListener!!);
            cameraFrameListener = null
        }
        if (!enableAi) {
            // 结束socket
            WsClient.closeAiWsClient()
        } else {
            // 开始监听帧数据，并进行处理
            var componentIndexType: ComponentIndexType? = null
            if (componenetIndexStr == primaryComponentIndexType?.name) {
                componentIndexType = primaryComponentIndexType
            } else if (componenetIndexStr == secondComponentIndexType?.name) {
                componentIndexType = secondComponentIndexType
            }
            if (componentIndexType != null) {
                cameraFrameListener =
                    ICameraStreamManager.CameraFrameListener { data, offset, length, width, height, frameFormat ->
                        if (frameData != null) {
                            return@CameraFrameListener
                        }
                        AppLog.i(
                            "frameData",
                            "frameData $data ${data.size} offset $offset $length $width, $height $frameFormat"
                        )
                        frameData = data
                        frameWidth = width
                        frameHeight = height
                    }
                CameraStreamManager.getInstance().addFrameListener(
                    componentIndexType!!,
                    ICameraStreamManager.FrameFormat.RGBA_8888, cameraFrameListener!!
                )
            }

            // 开始执行socket
            try {
                WsClient.initAiWsClient(socketAddr, EchoWebSocketListener(handleMessage = {
                    AppLog.i("FlyPageSetting", "socket receive msg: ${it}")
                }, handleByteMessage = {
                    AppLog.i("FlyPageSetting", "socket receive byte msg: ${it}")
                    val onByteArray = it.toByteArray()
                    val bitmap = BitmapFactory.decodeByteArray(onByteArray, 0, onByteArray.size)

                    testBitmap = bitmap.asImageBitmap()
                }))
            } catch (e: Exception) {
                AppLog.e("FlyPageSetting", "init ai wsclient error", e)
            }

        }
        if (enableAi) {
            flow {
                var currentTime = 0
                while (true) {
                    emit(currentTime)
                    delay(accessFrequency.toInt() * 1000L)
                    var frameDataMd5 = "";
                    if (frameData != null) {
                        frameDataMd5 =
                            MessageDigest.getInstance("MD5").digest(frameData!!).joinToString("") {
                                String.format(Locale.US, "%02x", it)
                            }
                    }

                    AppLog.i(
                        "delayTest",
                        "frameData $frameData ${frameData?.size}  ${frameDataMd5}, frameWidth $frameWidth, frameHeight $frameHeight"
                    )

                    frameData?.let {
                        try {
                            if (it.isNotEmpty()) {

                                val bitmap = Bitmap.createBitmap(
                                    frameWidth!!,
                                    frameHeight!!,
                                    Bitmap.Config.ARGB_8888
                                )
                                val argbData = ByteArray(frameData!!.size)
                                for (i in frameData!!.indices step 4) {
                                    // 在RGBA和ARGB之间转换颜色通道的顺序
                                    argbData[i] = frameData!![i + 3] // Alpha
                                    argbData[i + 1] = frameData!![i] // Red
                                    argbData[i + 2] = frameData!![i + 1] // Green
                                    argbData[i + 3] = frameData!![i + 2] // Blue
                                }


                                val intArray = IntArray(argbData.size / 4) // 因为ARGB占用4字节
                                ByteBuffer.wrap(argbData).asIntBuffer().get(intArray)
                                bitmap.setPixels(
                                    intArray,
                                    0,
                                    frameWidth!!,
                                    0,
                                    0,
                                    frameWidth!!,
                                    frameHeight!!
                                )
                                AppLog.i("delayTest2", "bitmap $bitmap dataMd5 $it size ${it.size}")
                                val outputStream = ByteArrayOutputStream()
                                bitmap.compress(Bitmap.CompressFormat.JPEG, 100, outputStream)
                                jpegByteData = outputStream.toByteArray()

                                // 发送数据
                                if (jpegByteData != null && WsClient.aiWebsocketClient != null) {
                                    WsClient.aiWebsocketClient!!.send(ByteString.of(*jpegByteData!!))
                                } else {

                                }
                                //                            bitmap?.let { oneData ->
////                               val picturesDirectory = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
//                                val picturesDirectory = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
//
//                                val file = File(picturesDirectory, "${currentTime}.jpeg")
//                                AppLog.i("flypage", "pictureFile path ${file.absolutePath}")
//// 创建文件输出流
//                                var outputStream: OutputStream? = null
//                                try {
//                                    outputStream = FileOutputStream(file)
//                                    bitmap.compress(Bitmap.CompressFormat.JPEG, 90, outputStream)
//                                    outputStream.flush()
//                                } catch (e:Exception) {
//                                    AppLog.e("FlyPage", "bitmap write file ${file.absolutePath}", e)
//                                } finally {
//                                    try {
//                                        outputStream?.close()
//                                    } catch (e: Exception) {
//                                        AppLog.e("FlyPage", "bitmap close stream error", e)
//                                    }
//                                }
//                                testBitmap = oneData.asImageBitmap()
//                            }

                            } else {

                            }
                        } catch (e: Exception) {
                            AppLog.e("FlyPage", "bitmap error", e)
                        }
                    }
                    currentTime++
                }
            }.collect {}
        }

    }

    DisposableEffect(Unit) {
        val socketAddrShared = SharedPreferencesManager.getStringData("ai_siting_socketAddr")
        val accessFrequencyShared =
            SharedPreferencesManager.getStringData("ai_siting_accessFrequency")
        if (socketAddrShared != null) {
            socketAddr = socketAddrShared
        }
        if (accessFrequencyShared != null) {
            accessFrequency = accessFrequencyShared
        }
        onDispose {

        }
    }

    Row(
        modifier =
            Modifier.fillMaxWidth()
    ) {
        Icon(
            Icons.Default.KeyboardArrowLeft,
            contentDescription = "返回上级设置",
            tint = Color.White,
            modifier = Modifier.clickable {
                setShowChildCfg(false)
            }
        )
        Text(
            text = "AI识别配置", style = MaterialTheme.typography.labelLarge, color = Color.White,
            modifier = Modifier.weight(1f), textAlign = TextAlign.Center
        )
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "SOCKET地址",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White
            )
            OutlinedTextField(
                value = socketAddr, onValueChange = {
                    socketAddr = it
                    SharedPreferencesManager.setStringData("ai_siting_socketAddr", it)

                }, colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                )
            )
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "请求频率",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White
            )
            OutlinedTextField(
                value = accessFrequency, onValueChange = {
                    accessFrequency = it
                    SharedPreferencesManager.setStringData("ai_siting_accessFrequency", it)

                }, colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            Text(text = "s", color = Color.White)
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "相机位置",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White
            )

            Box(modifier = Modifier.width(160.dp)) {
                ExposedDropdownMenuBox(
                    expanded = componentIndexOpen,
                    onExpandedChange = { componentIndexOpen = it }) {
                    TextField(
                        modifier = Modifier.menuAnchor(),
                        value = componenetIndexStr,
                        readOnly = true,
                        onValueChange = {},
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = componentIndexOpen)
                        },
                        colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )
                    ExposedDropdownMenu(
                        expanded = componentIndexOpen,
                        onDismissRequest = { componentIndexOpen = false },
                    ) {
                        if (primaryComponentIndexType != null) {
                            DropdownMenuItem(
                                text = { Text(primaryComponentIndexType!!.name) },
                                onClick = {
                                    componenetIndexStr = primaryComponentIndexType!!.name
                                    componentIndexOpen = false
                                },
                                contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                            )
                        }
                        if (secondComponentIndexType != null) {
                            DropdownMenuItem(
                                text = { Text(secondComponentIndexType!!.name) },
                                onClick = {
                                    componenetIndexStr = secondComponentIndexType!!.name
                                    componentIndexOpen = false
                                },
                                contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                            )
                        }

                    }
                }
            }

        }
    }


    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
    ) {
        TextButton(onClick = {
            enableAi = !enableAi
        }) {
            if (enableAi) {
                Text("停止运行")
            } else {
                Text("开始执行")
            }


        }
    }

    if (testBitmap != null) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Image(bitmap = testBitmap!!, contentDescription = "")
        }
    }

}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun liveSitingWidget(setShowChildCfg: (Boolean) -> Unit) {
    val mainVm = MainVmLocal.current
    val liveVm = LiveStreamVmLocal.current

    val userInfo = mainVm.userInfo.value
    val context = LocalContext.current
    // 直播类型
    var liveType by remember { mutableStateOf("") };
    // rtmp参数：rtmp地址
    var rtmpAddr by remember { mutableStateOf("") };
    // GB28181参数
    var gbServerIp by remember { mutableStateOf("") };
    var gbServerPort by remember { mutableStateOf<Int?>(null) };
    var gbServerId by remember { mutableStateOf("") };
    var gbAgentId by remember { mutableStateOf("") };
    var gbChannel by remember { mutableStateOf("") };
    var gbLocalPort by remember { mutableStateOf<Int?>(null) };
    var gbPassword by remember { mutableStateOf("") };

    //RTSP参数
    var rtspUsername by remember { mutableStateOf("") };
    var rtspPassword by remember { mutableStateOf("") };
    var rtspPort by remember { mutableStateOf<Int?>(null) };
    // AGORA参数
    var agoraChannelID by remember { mutableStateOf("") };
    var agoraToken by remember { mutableStateOf("") };
    var agoraUid by remember { mutableStateOf("") };

    var liveTypeOpen by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        // 查询当前直播配置
        scope.launch {
            // 获得当前直播配置
            val liveConfig = liveVm.getLiveStreamConfig()
            if (liveConfig !== null) {
                // 解析配置放入对象
                if (LiveStreamType.RTMP == liveConfig.liveStreamType) {
                    liveType = "RTMP"
                    rtmpAddr = liveConfig.rtmpSettings.url
                } else if (LiveStreamType.GB28181 == liveConfig.liveStreamType) {
                    liveType = "GB28181"
                    gbServerIp = liveConfig.gb28181Settings.serverIP
                    gbServerPort = liveConfig.gb28181Settings.serverPort
                    gbServerId = liveConfig.gb28181Settings.serverID
                    gbAgentId = liveConfig.gb28181Settings.agentID
                    gbChannel = liveConfig.gb28181Settings.channel
                    gbLocalPort = liveConfig.gb28181Settings.localPort
                    gbPassword = liveConfig.gb28181Settings.password
                } else if (LiveStreamType.AGORA == liveConfig.liveStreamType) {
                    liveType = "AGORA"
                    agoraToken = liveConfig.agoraSettings.token
                    agoraChannelID = liveConfig.agoraSettings.channelId
                    agoraUid = liveConfig.agoraSettings.uid
                } else if (LiveStreamType.RTSP == liveConfig.liveStreamType) {
                    liveType = "RTSP"
                    rtspPort = liveConfig.rtspSettings.port
                    rtspUsername = liveConfig.rtspSettings.userName
                    rtspPassword = liveConfig.rtspSettings.password
                }
            }
        }
    }

    Row(
        modifier =
            Modifier.fillMaxWidth()
    ) {
        Icon(
            Icons.Default.KeyboardArrowLeft,
            contentDescription = "返回上级设置",
            tint = Color.White,
            modifier = Modifier.clickable {
                setShowChildCfg(false)
            }
        )
        Text(
            text = stringResource(id = com.kingfisheruav.uavbase.R.string.pSetLiveString),
            style = MaterialTheme.typography.labelLarge, color = Color.White,
            modifier = Modifier.weight(1f), textAlign = TextAlign.Center
        )
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(id = com.kingfisheruav.uavbase.R.string.pSetLiveStringType),
                style = MaterialTheme.typography.labelLarge,
                color = Color.White
            )

            Box(modifier = Modifier.width(160.dp)) {
                ExposedDropdownMenuBox(
                    expanded = liveTypeOpen,
                    onExpandedChange = { liveTypeOpen = it }) {
                    TextField(
                        modifier = Modifier.menuAnchor(),
                        value = liveType,
                        readOnly = true,
                        onValueChange = {},
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = liveTypeOpen)
                        },
                        colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )
                    ExposedDropdownMenu(
                        expanded = liveTypeOpen,
                        onDismissRequest = { liveTypeOpen = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("RTMP") },
                            onClick = {
                                liveType = "RTMP"
                                liveTypeOpen = false
                            },
                            contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                        )
                        DropdownMenuItem(
                            text = { Text("GB28181") },
                            onClick = {
                                liveType = "GB28181"
                                liveTypeOpen = false
                            },
                            contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                        )
                        DropdownMenuItem(
                            text = { Text("AGORA") },
                            onClick = {
                                liveType = "AGORA"
                                liveTypeOpen = false
                            },
                            contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                        )
                        DropdownMenuItem(
                            text = { Text("RTSP") },
                            onClick = {
                                liveType = "RTSP"
                                liveTypeOpen = false
                            },
                            contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                        )

                    }
                }
            }

        }
    }
    if (liveType == "RTMP") {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "RTMP Addr",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White
                )
                OutlinedTextField(
                    value = rtmpAddr, onValueChange = {
                        rtmpAddr = it
                    }, colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    )
                )
            }
        }
    } else if (liveType == "GB28181") {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "ServerIP",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White
                )
                OutlinedTextField(
                    value = gbServerIp, onValueChange = {
                        gbServerIp = it
                    }, colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next
                    )
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "ServerPort",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White
                )
                OutlinedTextField(
                    value = if (gbServerPort !== null) gbServerPort.toString() else "",
                    onValueChange = {
                        gbServerPort = it.toInt()
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    )
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "ServerId",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White
                )
                OutlinedTextField(
                    value = gbServerId, onValueChange = {
                        gbServerId = it
                    }, colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next
                    )
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "AgentId",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White
                )
                OutlinedTextField(
                    value = gbAgentId, onValueChange = {
                        gbAgentId = it
                    }, colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next
                    )
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Channel",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White
                )
                OutlinedTextField(
                    value = gbChannel, onValueChange = {
                        gbChannel = it
                    }, colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next
                    )
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "LocalPort",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White
                )
                OutlinedTextField(
                    value = if (gbLocalPort !== null) gbLocalPort.toString() else "",
                    onValueChange = {
                        gbLocalPort = it.toInt()
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    )
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Password",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White
                )
                OutlinedTextField(
                    value = gbPassword, onValueChange = {
                        gbPassword = it
                    }, colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Done
                    )
                )
            }
        }
    } else if (liveType == "AGORA") {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Token",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White
                )
                OutlinedTextField(
                    value = agoraToken, onValueChange = {
                        agoraToken = it
                    }, colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next
                    )
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "ChannelID",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White
                )
                OutlinedTextField(
                    value = agoraChannelID, onValueChange = {
                        agoraChannelID = it
                    }, colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next
                    )
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Uid",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White
                )
                OutlinedTextField(
                    value = agoraUid, onValueChange = {
                        agoraUid = it
                    }, colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Done
                    )
                )
            }
        }
    } else if (liveType == "RTSP") {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "UserName",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White
                )
                OutlinedTextField(
                    value = rtspUsername, onValueChange = {
                        rtspUsername = it
                    }, colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next
                    )
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Password",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White
                )
                OutlinedTextField(
                    value = rtspPassword, onValueChange = {
                        rtspPassword = it
                    }, colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next
                    )
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "PORT",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White
                )
                OutlinedTextField(
                    value = if (rtspPort !== null) rtspPort.toString() else "", onValueChange = {
                        rtspPort = it.toInt()
                    }, colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Done
                    )
                )
            }
        }
    }
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Color(android.graphics.Color.parseColor("#ff333333")))
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = {
                    if (liveType == "RTMP") {
                        liveVm.setRTMPConfigWithDB(rtmpAddr);
                    } else if (liveType == "GB28181") {
                        if (gbServerPort !== null && gbLocalPort !== null) {
                            liveVm.setGB28181WithDB(
                                gbServerIp,
                                gbServerPort!!,
                                gbServerId,
                                gbAgentId,
                                gbChannel,
                                gbLocalPort!!,
                                gbPassword
                            )
                        } else {
                            // 消息提醒
                            ViewUtil.showToast(
                                context,
                                context.getString(com.kingfisheruav.uavbase.R.string.LiveSetSaveFailure),
                                Toast.LENGTH_SHORT
                            )
                            return@TextButton;
                        }

                    } else if (liveType == "AGORA") {
                        liveVm.setAgoraConfigWithDB(agoraChannelID, agoraToken, agoraUid)
                    } else if (liveType == "RTSP") {
                        if (rtspPort !== null) {
                            liveVm.setRTSPConfigWithDB(rtspUsername, rtspPassword, rtspPort!!)
                        } else {
                            // 消息提醒
                            ViewUtil.showToast(
                                context,
                                context.getString(com.kingfisheruav.uavbase.R.string.LiveSetSaveFailure),
                                Toast.LENGTH_SHORT
                            )
                        }
                    }
                    // 消息提醒
                    ViewUtil.showToast(
                        context,
                        context.getString(com.kingfisheruav.uavbase.R.string.LiveSetSaved),
                        Toast.LENGTH_SHORT
                    )
                }) {
                Text(stringResource(id = com.kingfisheruav.uavbase.R.string.commonSave))
            }

        }
    }
}

/**
 * 甲烷数据模拟
 */
@Composable
fun PayloadSendDataLabel(setShowChildCfg: (Boolean) -> Unit) {

    val context = LocalContext.current;
    var sendFile by remember { mutableStateOf<File?>(null) }

    var fileName by remember { mutableStateOf("") };
    val coroutineScope = rememberCoroutineScope()


    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {


            coroutineScope.launch(Dispatchers.IO) {
                val inputStream: InputStream? = context.contentResolver.openInputStream(uri)
                val chunkSize = 98
                var allSendLength = 0
                inputStream?.use { stream ->
                    val buffer = ByteArray(chunkSize)
                    var bytesRead: Int
                    val startTime = LocalDateTime.now();
                    while (stream.read(buffer).also { bytesRead = it } != -1) {
                        // 如果最后一个块小于缓冲区大小，则需要截取
                        val chunk = if (bytesRead < chunkSize) {
                            buffer.copyOf(bytesRead)
                        } else {
                            buffer
                        }
                        delay(30)

                        // 发送读取到的块
                        PayloadCenter.getInstance().payloadManager.get(PayloadIndexType.RIGHT)
                            ?.sendDataToPayload(
                                chunk, object : CompletionCallback {
                                    override fun onSuccess() {
                                        allSendLength += chunk.size
                                        AppLog.i(
                                            "payloadmanger",
                                            "paylaod left_or_main send success ${chunk.size} ${allSendLength}"
                                        )
                                    }

                                    override fun onFailure(p0: IDJIError) {
                                        AppLog.i(
                                            "payloadmanger",
                                            "paylaod left_or_main send error $p0"
                                        )
                                    }

                                }
                            )
                    }
                    AppLog.i(
                        "payloadmanger",
                        "payload send start ${startTime}  end  ${LocalDateTime.now()}"
                    )
                }

            }
        }

    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth(),
//                .clickable {
//                    setShowChildCfg(true)
//                },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "负载数据发送",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White
            )

            Button(
                modifier = Modifier
                    .padding(0.dp)
                    .height(32.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(
                        android.graphics.Color.parseColor(
                            "#ff1e79fe"
                        )
                    )
                ),
                shape = RoundedCornerShape(4.dp),
                contentPadding = PaddingValues(6.dp),
                onClick = {
                    launcher.launch("*/*")
                }) {
                Text(stringResource(id = com.kingfisheruav.uavbase.R.string.wpWaylineImportWaylineChoice))
            }
            sendFile?.path?.let {
                val pathAr = it.split("/")
                val fileName = pathAr.get(pathAr.size - 1)
                Text(fileName)
            }

//            Button(onClick = {
//                    PayloadCenter.getInstance().payloadManager.get(PayloadIndexType.LEFT_OR_MAIN)?.sendDataToPayload(
//                        "test message 00001".toByteArray(Charset.defaultCharset()), object:CompletionCallback{
//                            override fun onSuccess() {
//                                AppLog.i("payloadmanger", "paylaod left_or_main send success")
//                            }
//
//                            override fun onFailure(p0: IDJIError) {
//                                AppLog.i("payloadmanger", "paylaod left_or_main send error $p0")
//                            }
//
//                        }
//                    )
//
//            }) {
//                Text("发送测试数据", color = Color.White)
//            }

//            Icon(
//                Icons.AutoMirrored.Filled.KeyboardArrowRight,
//                contentDescription = "设置",
//                tint = Color.White,
//            )
        }
    }
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Color(android.graphics.Color.parseColor("#ff333333")))
    )
}

@Composable
fun PipelineLabel(setShowChildCfg: (Boolean) -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    setShowChildCfg(true)
                },
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Pipeline Debug",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White
            )

            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "设置",
                tint = Color.White,
            )
        }
    }
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Color(android.graphics.Color.parseColor("#ff333333")))
    )
}

/**
 * 设备日志查看
 */
@Composable
fun DeviceLogLabel(setShowChildCfg: (Boolean) -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    setShowChildCfg(true)
                },
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Device Logs",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White
            )

            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "设置",
                tint = Color.White,
            )
        }
    }
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Color(android.graphics.Color.parseColor("#ff333333")))
    )
}

/**
 * 设备功能调试
 */
@Composable
fun DeviceDebugLabel(setShowChildCfg: (Boolean) -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    setShowChildCfg(true)
                },
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Device Debug",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White
            )

            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "设置",
                tint = Color.White,
            )
        }
    }
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Color(android.graphics.Color.parseColor("#ff333333")))
    )
}

/**
 * 负载数据发送
 */
@Composable
fun MethaneSimulateLabel(setShowChildCfg: (Boolean) -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    setShowChildCfg(true)
                },
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Methane Simulate",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White
            )

            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "设置",
                tint = Color.White,
            )
        }
    }
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Color(android.graphics.Color.parseColor("#ff333333")))
    )
}

/**
 * 甲烷检测仪角度修正
 */
@Composable
fun methaneAngleCorrection(setShowChildCfg: (Boolean) -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    setShowChildCfg(true)
                },
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "甲烷角度修正",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White
            )

            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "设置",
                tint = Color.White,
            )
        }
    }
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Color(android.graphics.Color.parseColor("#ff333333")))
    )
}

@Composable
fun aiSitingLabel(setShowChildCfg: (Boolean) -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    setShowChildCfg(true)
                },
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "AI识别配置",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White
            )

            Icon(
                Icons.Default.KeyboardArrowRight,
                contentDescription = "设置",
                tint = Color.White,
            )
        }
    }
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Color(android.graphics.Color.parseColor("#ff333333")))
    )
}

@Composable
fun liveSiteingLabel(setShowChildCfg: (Boolean) -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    setShowChildCfg(true)
                },
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(id = com.kingfisheruav.uavbase.R.string.pSetLiveString),
                style = MaterialTheme.typography.labelLarge,
                color = Color.White
            )

            Icon(
                Icons.Default.KeyboardArrowRight,
                contentDescription = "设置",
                tint = Color.White,
            )
        }
    }
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Color(android.graphics.Color.parseColor("#ff333333")))
    )
}

/**
 * 云台设置，暂无内容
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingContentYT() {
    val payloadVm = PayloadInfoVmLocal.current

    val baseInfoVM = BaseInfoVmLocal.current
    val mainVm = MainVmLocal.current
    // 是否显示云台配置（云台是否连接）
    var gimbalConnection by remember { mutableStateOf(false) }
    // 限位扩展
    var extensionEnabled by remember { mutableStateOf(false) }
    // 云台列表(固定四个位置)
    val gimbalList = remember { mutableStateListOf<ComponentIndexType?>(null, null, null, null) }
    // 当前选择配置的云台
    var currentComponentIndexType by remember { mutableStateOf<ComponentIndexType?>(null) }
    // 云台模式
    var gimbalMode by remember { mutableStateOf(GimbalMode.FREE) }
    // 云台俯仰缓启停
    var pitchMaxSpeed by remember { mutableStateOf(0) }
    // 云台俯仰轴最大速度
    var pitchSmoothingFactor by remember { mutableStateOf(0) }
    // 云台偏航缓启停
    var yawMaxSpeed by remember { mutableStateOf(0) }
    // 云台偏航轴最大速度
    var yawSmoothingFactor by remember { mutableStateOf(0) }
    // 多云台同步
    val multiGimbalSync by baseInfoVM.multiGimbalSync

    // 用于防抖
    var debounceJob by remember { mutableStateOf<Job?>(null) }
    val coroutineScope = rememberCoroutineScope()

    DisposableEffect(currentComponentIndexType) {
        // 获得云台负载信息
        baseInfoVM.payloadMap.get(currentComponentIndexType)?.let {
            gimbalMode = it.gimbalMode ?: GimbalMode.FREE
        }
        if (currentComponentIndexType != null) {
            KeyManager.getInstance().listen(
                KeyTools.createKey(
                    GimbalKey.KeyPitchControlMaxSpeed,
                    currentComponentIndexType!!
                ), this
            ) { _, p1 ->
                pitchMaxSpeed = p1 ?: 0
            }
            KeyManager.getInstance().listen(
                KeyTools.createKey(
                    GimbalKey.KeyPitchSmoothingFactor,
                    currentComponentIndexType!!
                ), this
            ) { _, p1 ->
                pitchSmoothingFactor = p1 ?: 0
            }
            KeyManager.getInstance().listen(
                KeyTools.createKey(
                    GimbalKey.KeyYawControlMaxSpeed,
                    currentComponentIndexType!!
                ), this
            ) { _, p1 ->
                yawMaxSpeed = p1 ?: 0
            }
            KeyManager.getInstance().listen(
                KeyTools.createKey(
                    GimbalKey.KeyYawSmoothingFactor,
                    currentComponentIndexType!!
                ), this
            ) { _, p1 ->
                yawSmoothingFactor = p1 ?: 0
            }
            // 云台模式状态监听
            KeyManager.getInstance().listen(
                KeyTools.createKey(GimbalKey.KeyGimbalMode, currentComponentIndexType!!),
                this
            ) { _, p1 ->
                p1?.let {
                    gimbalMode = p1
                }
            }
//            KeyManager.getInstance()
//                .listen(
//                    KeyTools.createKey(GimbalKey.KeyGimbalMode, currentComponentIndexType!!),
//                    this
//                ) { _, v1 ->
//                    baseInfoVM.payloadMap.get(currentComponentIndexType)?.let { onePayload ->
//                        try {
//                            val transJson = GsonSingleton.gson.toJson(onePayload)
//                            val newPayloadDTO =
//                                GsonSingleton.gson.fromJson(transJson, PayloadDTO::class.java)
//                            newPayloadDTO.gimbalMode = v1
//                            baseInfoVM.setPayloadMap(currentComponentIndexType!!, newPayloadDTO)
//                        } catch (e: Exception) {
//                            CrashReport.postCatchedException(e)
//                        }
//                    }
//                }
        }

        onDispose {
            KeyManager.getInstance().cancelListen(this)
        }
    }

    DisposableEffect(Unit) {
        KeyManager.getInstance().listen(
            KeyTools.createKey(GimbalKey.KeyConnection, ComponentIndexType.LEFT_OR_MAIN), this
        ) { p0, p1 ->
            AppLog.i("gimbalConnection", "LEFT_OR_MAIN state $p0  $p1")
            if (p1 == true) {
                gimbalList.add(0, ComponentIndexType.LEFT_OR_MAIN)
                gimbalConnection = true
            } else {
                gimbalList.add(0, null)
            }
        }
        KeyManager.getInstance().listen(
            KeyTools.createKey(GimbalKey.KeyConnection, ComponentIndexType.PORT_1), this
        ) { p0, p1 ->
            AppLog.i("gimbalConnection", "PORT_1 state $p0  $p1")
            if (p1 == true) {
                gimbalList.add(0, ComponentIndexType.PORT_1)
                gimbalConnection = true
            } else {
                gimbalList.add(0, null)
            }
        }
        KeyManager.getInstance().listen(
            KeyTools.createKey(GimbalKey.KeyConnection, ComponentIndexType.RIGHT), this
        ) { p0, p1 ->
            AppLog.i("gimbalConnection", "RIGHT state $p0  $p1")
            if (p1 == true) {
                gimbalList.add(1, ComponentIndexType.RIGHT)
                gimbalConnection = true
            } else {
                gimbalList.add(1, null)
            }
        }
        KeyManager.getInstance().listen(
            KeyTools.createKey(GimbalKey.KeyConnection, ComponentIndexType.PORT_2), this
        ) { p0, p1 ->
            AppLog.i("gimbalConnection", "PORT_2 state $p0  $p1")
            if (p1 == true) {
                gimbalList.add(1, ComponentIndexType.PORT_2)
                gimbalConnection = true
            } else {
                gimbalList.add(1, null)
            }
        }
        KeyManager.getInstance().listen(
            KeyTools.createKey(GimbalKey.KeyConnection, ComponentIndexType.UP), this
        ) { p0, p1 ->
            AppLog.i("gimbalConnection", "UP state $p0  $p1")
            if (p1 == true) {
                gimbalList.add(2, ComponentIndexType.UP)
                gimbalConnection = true
            } else {
                gimbalList.add(2, null)
            }
        }

        KeyManager.getInstance().listen(
            KeyTools.createKey(GimbalKey.KeyConnection, ComponentIndexType.PORT_3), this
        ) { p0, p1 ->
            AppLog.i("gimbalConnection", "PORT_3 state $p0  $p1")
            if (p1 == true) {
                gimbalList.add(2, ComponentIndexType.PORT_3)
                gimbalConnection = true
            } else {
                gimbalList.add(2, null)
            }
        }
        // 监听限位扩展
        KeyManager.getInstance().listen(
            KeyTools.createKey(GimbalKey.KeyPitchRangeExtensionEnabled), this
        ) { p0, p1 ->
            AppLog.i("KeyPitchRangeExtensionEnabled", "state $p0  $p1")
            extensionEnabled = p1 == true
        }
        onDispose {
            KeyManager.getInstance().cancelListen(this)
        }
    }
    if (!gimbalConnection) {
        Text(
            stringResource(id = com.kingfisheruav.uavbase.R.string.pSetGimbalNotConnected),
            color = Color(0xff8b8b8b)
        )
        return
    }

    Column {
        // 多云台同步
        val gimbalCount = gimbalList.count { it != null }
        if (gimbalCount >= 2) {
            ConfigOneColumn(stringResource(id = com.kingfisheruav.uavbase.R.string.pSetMultiGimbalSync)) {
                Switch(
                    modifier = Modifier.height(26.dp),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = Color(android.graphics.Color.parseColor("#ff19a0fd"))
                    ),
                    checked = multiGimbalSync, onCheckedChange = {
                        // 设置大疆key
                        baseInfoVM.setMultiGimbalSync(it)
                    })
            }
        }

        // 云台俯仰限位开关
        ConfigOneColumn(stringResource(id = com.kingfisheruav.uavbase.R.string.pSetPitchLimitExt)) {
            Switch(
                modifier = Modifier.height(26.dp),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = Color(android.graphics.Color.parseColor("#ff19a0fd"))
                ),
                checked = extensionEnabled, onCheckedChange = {
                    // 设置大疆key
                    KeyManager.getInstance().setValue(
                        KeyTools.createKey(GimbalKey.KeyPitchRangeExtensionEnabled),
                        it,
                        object : CommonCallbacks.CompletionCallback {
                            override fun onSuccess() {
                                AppLog.i("KeyPitchRangeExtensionEnabled setValue true", "set success")
                            }

                            override fun onFailure(p0: IDJIError) {
                                AppLog.e(
                                    "KeyPitchRangeExtensionEnabled setValue true",
                                    "set failure $p0"
                                )
                            }

                        })
                })
        }
        // 云台选择
        ConfigOneColumn(stringResource(id = com.kingfisheruav.uavbase.R.string.pSetGimbalIndex)) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .height(34.dp)
                    .border(
                        1.dp,
                        Color.White,
                        shape = RoundedCornerShape(corner = CornerSize(6.dp))
                    )
                    .graphicsLayer {
                        clip = true
                        shape = RoundedCornerShape(corner = CornerSize(6.dp))
                    }
            ) {
                gimbalList.forEach { item ->
                    if (item == null) {
                        return@forEach
                    }
                    if (currentComponentIndexType == null) {
                        currentComponentIndexType = item
                    }
                    SegmentedButton(
                        selected = currentComponentIndexType == item,
                        onClick = { currentComponentIndexType = item },
                        colors = SegmentedButtonDefaults.colors(
                            activeContentColor = Color.Black,
                            activeContainerColor = Color.White,
                            inactiveContentColor = Color.White,
                            inactiveContainerColor = Color.Transparent,
                            activeBorderColor = Color.Transparent,
                            inactiveBorderColor = Color.Transparent,
                        ),
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3), icon = {
                        }) {
                        var textShow = ""
                        when (item) {
                            ComponentIndexType.LEFT_OR_MAIN -> {
                                textShow =
                                    stringResource(id = com.kingfisheruav.uavbase.R.string.pSetGimbalIndexMain)
                            }

                            ComponentIndexType.RIGHT -> textShow =
                                stringResource(id = com.kingfisheruav.uavbase.R.string.pSetGimbalIndex)

                            ComponentIndexType.UP -> textShow =
                                stringResource(id = com.kingfisheruav.uavbase.R.string.pSetGimbalIndex)

                            else -> {
                                textShow =
                                    stringResource(id = com.kingfisheruav.uavbase.R.string.pSetGimbalIndex)
                            }
                        }
                        Text("${textShow}", fontSize = 10.sp)
                    }
                }

            }
        }
        // 云台模式
        ConfigOneColumn(stringResource(id = com.kingfisheruav.uavbase.R.string.pSetGimbalFollowMode)) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .height(34.dp)
                    .border(
                        1.dp,
                        Color.White,
                        shape = RoundedCornerShape(corner = CornerSize(6.dp))
                    )
                    .graphicsLayer {
                        clip = true
                        shape = RoundedCornerShape(corner = CornerSize(6.dp))
                    }
            ) {
                SegmentedButton(
                    selected = GimbalMode.FREE == gimbalMode,
                    onClick = {
                        if (currentComponentIndexType != null) {
                            KeyManager.getInstance().setValue(
                                KeyTools.createKey(
                                    GimbalKey.KeyGimbalMode,
                                    currentComponentIndexType!!
                                ),
                                GimbalMode.FREE, object : CompletionCallback {
                                    override fun onSuccess() {
                                    }

                                    override fun onFailure(p0: IDJIError) {
                                    }

                                })

                        }
                    },
                    colors = SegmentedButtonDefaults.colors(
                        activeContentColor = Color.Black,
                        activeContainerColor = Color.White,
                        inactiveContentColor = Color.White,
                        inactiveContainerColor = Color.Transparent,
                        activeBorderColor = Color.Transparent,
                        inactiveBorderColor = Color.Transparent,
                    ),
                    modifier = Modifier.width(100.dp),
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3), icon = {
                    }) {
                    Text(
                        stringResource(id = com.kingfisheruav.uavbase.R.string.pSetGimbalFree),
                        fontSize = 10.sp
                    )
                }


                SegmentedButton(
                    selected = GimbalMode.YAW_FOLLOW == gimbalMode,
                    onClick = {
                        if (currentComponentIndexType != null) {
                            KeyManager.getInstance().setValue(
                                KeyTools.createKey(
                                    GimbalKey.KeyGimbalMode,
                                    currentComponentIndexType!!
                                ),
                                GimbalMode.YAW_FOLLOW, object : CompletionCallback {
                                    override fun onSuccess() {
                                    }

                                    override fun onFailure(p0: IDJIError) {
                                    }

                                })

                        }
                    },
                    colors = SegmentedButtonDefaults.colors(
                        activeContentColor = Color.Black,
                        activeContainerColor = Color.White,
                        inactiveContentColor = Color.White,
                        inactiveContainerColor = Color.Transparent,
                        activeBorderColor = Color.Transparent,
                        inactiveBorderColor = Color.Transparent,
                    ),
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3), icon = {
                    }) {
                    Text(
                        stringResource(id = com.kingfisheruav.uavbase.R.string.pSetGimbalFollow),
                        fontSize = 10.sp
                    )
                }

            }
        }
        // 云台俯仰缓启/停
        ConfigOneColumn(stringResource(id = com.kingfisheruav.uavbase.R.string.pSetGimbalPitchSlowStartStop)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Slider(
                    modifier = Modifier
                        .widthIn(100.dp, 150.dp)
                        .height(40.dp),
                    value = pitchSmoothingFactor.toFloat(),
                    valueRange = 0f..30f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color(android.graphics.Color.parseColor("#ff383838")),
                    ),
                    onValueChange = {
                        pitchSmoothingFactor = it.toInt()
                        debounceJob?.cancel()
                        debounceJob = coroutineScope.launch {
                            delay(500)
                            if (currentComponentIndexType != null) {
                                KeyManager.getInstance().setValue(
                                    KeyTools.createKey(
                                        GimbalKey.KeyPitchSmoothingFactor,
                                        currentComponentIndexType!!
                                    ),
                                    it.toInt(), object : CompletionCallback {
                                        override fun onSuccess() {
                                        }

                                        override fun onFailure(p0: IDJIError) {
                                        }

                                    })

                            }
                        }
                    }
                )
                Text("${pitchSmoothingFactor}", color = Color.White,
                    modifier = Modifier.width(30.dp), textAlign = TextAlign.Right)
            }

        }
        // 云台俯仰轴最大速度
        ConfigOneColumn(stringResource(id = com.kingfisheruav.uavbase.R.string.pSetGimbalPitchMaximum)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Slider(
                    modifier = Modifier
                        .widthIn(100.dp, 150.dp)
                        .height(40.dp),
                    value = pitchMaxSpeed.toFloat(),
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color(android.graphics.Color.parseColor("#ff383838")),
                    ),
                    onValueChange = {
                        pitchMaxSpeed = it.toInt()
                        debounceJob?.cancel()
                        debounceJob = coroutineScope.launch {
                            delay(500)
                            if (currentComponentIndexType != null) {
                                KeyManager.getInstance().setValue(
                                    KeyTools.createKey(
                                        GimbalKey.KeyPitchMaxSpeed,
                                        currentComponentIndexType!!
                                    ),
                                    it.toInt(), object : CompletionCallback {
                                        override fun onSuccess() {
                                        }

                                        override fun onFailure(p0: IDJIError) {
                                        }

                                    })

                            }
                        }

                    }
                )
                Text("${pitchMaxSpeed}", color = Color.White,
                    modifier = Modifier.width(30.dp), textAlign = TextAlign.Right)
            }
        }
        // 云台偏航缓启停
        ConfigOneColumn(stringResource(id = com.kingfisheruav.uavbase.R.string.pSetGimbalYawSlowStartStop)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Slider(
                    modifier = Modifier
                        .widthIn(100.dp, 150.dp)
                        .height(40.dp),
                    value = yawSmoothingFactor.toFloat(),
                    valueRange = 0f..30f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color(android.graphics.Color.parseColor("#ff383838")),
                    ),
                    onValueChange = {
                        yawSmoothingFactor = it.toInt()
                        debounceJob?.cancel()
                        debounceJob = coroutineScope.launch {
                            delay(500)
                            if (currentComponentIndexType != null) {
                                KeyManager.getInstance().setValue(
                                    KeyTools.createKey(
                                        GimbalKey.KeyYawSmoothingFactor,
                                        currentComponentIndexType!!
                                    ),
                                    it.toInt(), object : CompletionCallback {
                                        override fun onSuccess() {
                                        }

                                        override fun onFailure(p0: IDJIError) {
                                        }

                                    })

                            }
                        }

                    }
                )
                Text("${yawSmoothingFactor}", color = Color.White,
                    modifier = Modifier.width(30.dp), textAlign = TextAlign.Right)
            }
        }
        // 云台偏航轴最大速度
        ConfigOneColumn(stringResource(id = com.kingfisheruav.uavbase.R.string.pSetGimbalYawMaximum)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Slider(
                    modifier = Modifier
                        .widthIn(100.dp, 150.dp)
                        .height(40.dp),
                    value = yawMaxSpeed.toFloat(),
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color(android.graphics.Color.parseColor("#ff383838")),
                    ),
                    onValueChange = {
                        yawMaxSpeed = it.toInt()
                        debounceJob?.cancel()
                        debounceJob = coroutineScope.launch {
                            delay(500)
                            if (currentComponentIndexType != null) {
                                KeyManager.getInstance().setValue(
                                    KeyTools.createKey(
                                        GimbalKey.KeyYawControlMaxSpeed,
                                        currentComponentIndexType!!
                                    ),
                                    it.toInt(), object : CompletionCallback {
                                        override fun onSuccess() {
                                        }

                                        override fun onFailure(p0: IDJIError) {
                                        }

                                    })

                            }
                        }

                    }
                )
                Text("${yawMaxSpeed}", color = Color.White,
                    modifier = Modifier.width(30.dp), textAlign = TextAlign.Right)
            }
        }

        //
        AndroidView(
            modifier = Modifier.fillMaxWidth(),
            factory = {
                GimbalSettingWidget(it)
            })
    }


//    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
//    val scope = rememberCoroutineScope()
//    ModalNavigationDrawer(
//        drawerState = drawerState,
//        drawerContent = {
//            Box(modifier = Modifier.fillMaxSize().background(Color.White)) {
//                Text(text = "Drawer title",color = Color.Yellow)
//            }
//
////        ModalDrawerSheet {
////            Text(text = "Drawer title")
////            Divider()
////            NavigationDrawerItem(label = {Text("Drawer item") }, selected = false, onClick = {
////                scope.launch {
////                    drawerState.close()
////                }
////                 })
////        }
//
//    }){
//        Button(onClick = {
//            scope.launch {
//                drawerState.apply {
//                    if (isClosed) open() else close()
//                }
//            }
//        }) {
//            Text(text = "点击测试", color = Color.White)
//        }
//
//    }
}

/**
 * 电池设置
 */
@Composable
fun settingContentBattery() {
    val context = LocalContext.current
    val mainScope = MainScope()

    var batterySettingWidget by remember { mutableStateOf<BatterySettingWidget?>(null) }


    LaunchedEffect(Unit) {
        mainScope.launch {
            batterySettingWidget = BatterySettingWidget(context).apply {}

        }
    }
    Column {
        if (batterySettingWidget != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxWidth(),
                    factory = {
                        batterySettingWidget!!
                    })
            }
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color(android.graphics.Color.parseColor("#ff333333")))
            )
        }
    }

}

/**
 * 图传配置
 */
@Composable
fun settingContentHD() {
    val context = LocalContext.current
    val mainScope = MainScope()

    var frequencyTabSelectWidget by remember { mutableStateOf<FrequencyTabSelectWidget?>(null) }
    var infoWidget by remember { mutableStateOf<InfoWidget?>(null) }
    var hdmiSettingWidget by remember { mutableStateOf<HdmiSettingWidget?>(null) }

    LaunchedEffect(Unit) {
        mainScope.launch {
            frequencyTabSelectWidget = FrequencyTabSelectWidget(context).apply {}
            infoWidget = InfoWidget(context).apply {}
            hdmiSettingWidget = HdmiSettingWidget(context).apply {}
        }
    }
    Column {
        if (frequencyTabSelectWidget != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxWidth(),
                    factory = {
                        frequencyTabSelectWidget!!
                    })
            }
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color(android.graphics.Color.parseColor("#ff333333")))
            )
        }
        if (hdmiSettingWidget != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
            ) {
                AndroidView(
                    factory = {
                        hdmiSettingWidget!!
                    })
            }
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color(android.graphics.Color.parseColor("#ff333333")))
            )
        }
        if (infoWidget != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
                    .offset(y = (-300).dp)
            ) {
                AndroidView(
                    modifier = Modifier,
                    factory = {
                        infoWidget!!
                    })
            }
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color(android.graphics.Color.parseColor("#ff333333")))
            )
        }

    }
}


/**
 * 遥控器配置
 */
@Composable
fun settingContentRC() {
    val context = LocalContext.current
    val mainScope = MainScope()

    var rcPairingWidget by remember { mutableStateOf<RCPairingWidget?>(null) }
    var rcStickModeListItemWidget by remember { mutableStateOf<RCStickModeListItemWidget?>(null) }

    LaunchedEffect(Unit) {
        mainScope.launch {
            rcPairingWidget = RCPairingWidget(context).apply {}
            rcStickModeListItemWidget = RCStickModeListItemWidget(context).apply {
                this.listItemTitleIcon = null
                this.listItemTitle =
                    context.getString(com.kingfisheruav.uavbase.R.string.pSetControlStickMode)
                this.listItemTitleTextSize = 12f
                this.optionTextSize = 10f
            }
        }
    }
    Column {
        if (rcPairingWidget != null) {
            AndroidView(
                modifier = Modifier.fillMaxWidth(),
                factory = {
                    rcStickModeListItemWidget!!
                })
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color(android.graphics.Color.parseColor("#ff333333")))
            )
        }
        if (rcPairingWidget != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
            ) {
                AndroidView(factory = {
                    rcPairingWidget!!
                })
            }
        }
    }
}

/**
 * 避障配置
 */
@Composable
fun settingContentBZ() {
    val context = LocalContext.current
    val mainScope = MainScope()

    var visionPositionWidget by remember { mutableStateOf<VisionPositionWidget?>(null) }
    var avoidanceShortcutWidget by remember { mutableStateOf<AvoidanceShortcutWidget?>(null) }
    var precisionLandingWidget by remember { mutableStateOf<PrecisionLandingWidget?>(null) }

    LaunchedEffect(Unit) {
        mainScope.launch {
            visionPositionWidget = VisionPositionWidget(context).apply {}
            avoidanceShortcutWidget = AvoidanceShortcutWidget(context)

            precisionLandingWidget = PrecisionLandingWidget(context)
        }
    }
    Column {
        if (avoidanceShortcutWidget != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
            ) {
                AndroidView(factory = {
                    avoidanceShortcutWidget!!
                })
            }
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color(android.graphics.Color.parseColor("#ff333333")))
            )
        }


        if (visionPositionWidget != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
            ) {

                AndroidView(factory = {
                    visionPositionWidget!!
                })
            }
        }
        if (precisionLandingWidget != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
            ) {
                AndroidView(factory = {
                    precisionLandingWidget!!
                })
            }
        }


    }
}

/**
 * 飞行控制配置
 */
@Composable
fun settingContentFC() {
    val context = LocalContext.current
    val mainScope = MainScope()
    val locationVm = LocationVmLocal.current
    // 遥控器实时位置
    val rcLocation by locationVm.rcLocation.observeAsState(null);
    var homePointWidget by remember { mutableStateOf<HomePointWidget?>(null) }
    var distanceLimitWidget by remember { mutableStateOf<DistanceLimitWidget?>(null) }
    var lostActionWidget by remember { mutableStateOf<LostActionWidget?>(null) }
    var returnHomeWidget by remember { mutableStateOf<ReturnHomeWidget?>(null) }

    LaunchedEffect(Unit) {
        mainScope.launch {
            homePointWidget = HomePointWidget(context).apply {
                rcCurrentLocation = rcLocation
            }
            distanceLimitWidget = DistanceLimitWidget(context).apply {}
            lostActionWidget = LostActionWidget(context).apply {}
            returnHomeWidget = ReturnHomeWidget(context).apply {}
        }
    }
    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            if (homePointWidget != null) {
                AndroidView(factory = {
                    homePointWidget!!
                })
            }

        }
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color(android.graphics.Color.parseColor("#ff333333")))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            if (distanceLimitWidget != null) {
                AndroidView(
                    modifier = Modifier.fillMaxWidth(),
                    factory = {
                        distanceLimitWidget!!
                    })
            }

        }
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color(android.graphics.Color.parseColor("#ff333333")))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            if (lostActionWidget != null) {
                AndroidView(
                    modifier = Modifier.fillMaxWidth(),
                    factory = {
                        lostActionWidget!!
                    })
            }

        }
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color(android.graphics.Color.parseColor("#ff333333")))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            if (returnHomeWidget != null) {
                AndroidView(
                    modifier = Modifier.fillMaxWidth(),
                    factory = {
                        returnHomeWidget!!
                    })
            }

        }
    }
}

fun settingLabelTitle(settingLabel: Int, context: Context): String {
    return when (settingLabel) {
        1 -> context.getString(com.kingfisheruav.uavbase.R.string.pSetTitleFlightControl)
        2 -> context.getString(com.kingfisheruav.uavbase.R.string.pSetTitleObstacleAvoidance)
        3 -> context.getString(com.kingfisheruav.uavbase.R.string.pSetTitleRC)
        4 -> context.getString(com.kingfisheruav.uavbase.R.string.pSetTitleGraphTransfer)
        5 -> context.getString(com.kingfisheruav.uavbase.R.string.pSetTitleBattery)
        6 -> context.getString(com.kingfisheruav.uavbase.R.string.pSetTitleGimbal)
        7 -> context.getString(com.kingfisheruav.uavbase.R.string.pSetTitleRTK)
        8 -> context.getString(com.kingfisheruav.uavbase.R.string.pSetTitleGeneral)
        101 -> context.getString(com.kingfisheruav.uavbase.R.string.pSetTitlePayload)
        else -> ""
    }
}

@Composable
fun ConfigOneColumn2(
    labelBox: @Composable () -> Unit,
    boxClick: () -> Unit = {},
    rightContent: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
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
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Color(android.graphics.Color.parseColor("#ff333333")))
    )
}

@Composable
fun ConfigOneColumn(
    label: String,
    boxClick: () -> Unit = {},
    hintMessage:String?=null,
    rightContent: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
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
            Text(
                text = "${label}",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White
            )
            rightContent()
        }


    }
    hintMessage?.let{
        Text(
            modifier = Modifier.padding(8.dp),
            text = hintMessage,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xff999999)
        )
    }
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Color(android.graphics.Color.parseColor("#ff333333")))
    )
}

///**
// * 判断获取负载的配置内容label
// */
//fun transWidgetLabel(item: PayloadWidget, locale: Locale?): String {
//    if (ConfigConstant.isChineseLanguage()) {
//        return item.widgetName
//    } else {
//        return when (item.widgetIndex) {
//            2 -> "Camera Sync"
//            3 -> "Lap Time"
//            4 -> "Rotation Angle"
//            5 -> "Flight Altitude"
//            6 -> "Diameter of ground"
//            else -> item.widgetName
//        }
//    }
//}

/**
 * 判断语言环境，
 */
fun transWidgetItemName(itemName: String): String {
    // 中文不处理
    if (ConfigConstant.isChineseLanguage()) {
        return itemName
    } else {
        // 英文替换 0926
        if ("旋转速度".equals(itemName)) {
            return "Rotation Speed"
        }
        if ("快速".equals(itemName)) {
            return "High"
        }
        if ("中速".equals(itemName)) {
            return "Medium"
        }
        if ("慢速".equals(itemName)) {
            return "Low"
        }
        if ("转动角度".equals(itemName)) {
            return "Rotation Angle"
        }
        if ("飞行高度".equals(itemName)) {
            return "Uav Altitude"
        }
        if ("单位(米)".equals(itemName)) {
            return "Unit(m)"
        }
        if ("地面直径".equals(itemName)) {
            return "Ground Diameter"
        }
        if ("机场模式".equals(itemName)) {
            return "Dock Mode"
        }
        if ("测试模式".equals(itemName)) {
            return "Test Mode"
        }
        if ("强制断电".equals(itemName)) {
            return "Force poweroff"
        }
        if ("是否告警拍照" == itemName) {
            return "Enable Alarm Snapshot"
        }
        if ("Enable AlertSnapshot" == itemName) {
            return "Enable Alarm Snapshot"
        }

        return itemName;
//        // 英文 替换处理
//        return itemName.replace("圈", "lap").replace("秒", "s")
//            .replace("单位", "Unit").replace("米", "m")
    }
}

/**
 * 负载配置页面
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingContentPsdk(showWindowSettings: Boolean, openWindowSettings: () -> Unit) {
    val payloadVm = PayloadInfoVmLocal.current
    val context = LocalContext.current

    val flyVm = FlyVmLocal.current

    val baseInfoVM = BaseInfoVmLocal.current
    val mainVm = MainVmLocal.current
//    val systemLanguage by mainVm.systemLanguage.observeAsState()
    // 负载列表
    val ch4Payload by baseInfoVM.ch4Payload
//    val payloadMap = baseInfoVM.payloadMap
//    val payloadList by payloadVm.payloadList.observeAsState(mutableListOf())
    // 当前psdk current配置
    val psdkCurrentType by payloadVm.psdkCurrentType.observeAsState()
    // 当前psdk payloadInfo
    var currentPayloadLocal by remember { mutableStateOf<PayloadDTO?>(null) }

    var payloadWidgetValueMap = remember { mutableStateMapOf<Int, String>() }

    val focusManager = LocalFocusManager.current

    // 甲烷浓度阈值
    var filterCh4Left by remember { mutableStateOf("") }
    val validPhotoThreshold = filterCh4Left.isBlank() || filterCh4Left.trim().toIntOrNull()?.let { it >= 0 } == true
    // 甲烷浓度过滤
    var filterCdValue by remember { mutableStateOf("") }
    // 甲烷样本值过滤
    var filterCh4Num by remember { mutableStateOf("") }

    var showFilterContent by remember { mutableStateOf(false) }
    val alarmPhotoThreshold by payloadVm.alarmPhotoThreshold.collectAsStateWithLifecycle()
    val sentPhotoFilter by payloadVm.sentAlarmPhotoFilter.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { payloadVm.refreshAlarmPhotoThreshold() }

    // 告警照片拍照间距（单位米）
    val methaneScanRange by payloadVm.methaneScanRange.observeAsState(30)
    // 当前psdk序列号版本号
    var psdkSerialNum by remember { mutableStateOf("") }
//    var psdkVersion by remember { mutableStateOf("") }

    val tooltipState = rememberTooltipState(isPersistent = true)

    val scope = rememberCoroutineScope()

    var debounceJob by remember { mutableStateOf<Job?>(null) }
    // 是否使用实际位置
    val enableUseRealPosition by payloadVm.methaneUseRealPosition.collectAsStateWithLifecycle()
    // 默认只配置第一个负载（如需要配置多个还需要调整逻辑)
    DisposableEffect(ch4Payload) {
        payloadVm.setMethaneScanRange(
            SharedPreferencesManager.getIntData(
                ConstantUtil.SHARED_METHANE_SCAN_RANGE,
                ConstantUtil.DEFAULT_DATA_BLOCK_RANGE
            )
        )
//        filterCdValue =
//            SharedPreferencesManager.getStringData(ConstantUtil.SHR_FILTER_RULE_CD_VALUE_KEY) ?: ""
//        filterCh4Num =
//            SharedPreferencesManager.getStringData(ConstantUtil.SHR_FILTER_RULE_CH4_SAMPLE_NUM_KEY)
//                ?: ""
        filterCh4Left =
            SharedPreferencesManager.getStringData(ConstantUtil.SHR_FILTER_RULE_CH4_VALUE_KEY) ?: ""

        // 加载配置中的是否使用实际位置
        payloadVm.setMethaneUseRealPosition(
            SharedPreferencesManager.getBooleanData(
                ConstantUtil.USE_REAL_POSITION_KEY,
                false
            )
        )

        if (ch4Payload != null) {
            currentPayloadLocal = ch4Payload
            val payloadIndexType = ch4Payload?.payloadIndexType
            KeyManager.getInstance()
                .listen(
                    KeyTools.createKey(
                        PayloadKey.KeyPayloadSerialNumber,
                        currentPayloadLocal?.componentIndexType!!
                    ), this
                ) { _, v1 ->
                    psdkSerialNum = if (v1 != null) {
                        v1
                    } else {
                        ""
                    }

                }
//            KeyManager.getInstance()
//                .listen(
//                    KeyTools.createKey(
//                        PayloadKey.KeyPayloadFirmwareVersion,
//                        currentPayloadLocal?.componentIndexType!!
//                    ), this
//                ) { _, v1 ->
//                    psdkVersion = if (v1 != null) {
//                        v1
//                    } else {
//                        ""
//                    }
//
//                }
            payloadVm.setPsdkCurrentType(payloadIndexType)
            // 触发获取配置请求
            payloadVm.payloadManager.get(payloadIndexType)
                ?.pullWidgetInfoFromPayload(object : CompletionCallback {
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

        onDispose {
            payloadVm.setPsdkCurrentType(null)
        }
    }
    // 是否有psdk配置
    val payloadWidgetInfo by payloadVm.payloadWidgetInfo.observeAsState()

    val payloadConfigWidgetList by payloadVm.payloadConfigWidgetList.observeAsState()

    val validStream by flyVm.validStream.observeAsState()

    var streamChoiceOpen by remember { mutableStateOf(false) }

    val defaultSelectComponentIndex by baseInfoVM.defaultSelectComponentIndex.observeAsState()


    LaunchedEffect(payloadConfigWidgetList) {
        AppLog.i("flypageSettingPsdk", "flypagesettingpsdk start")

        val widgetValueMap = mutableMapOf<Int, Int>()
        var isAllZero = true
        payloadConfigWidgetList?.forEach { it ->
            if (it.widgetValue != 0) {
                isAllZero = false
            }
            AppLog.i("flypageSettingPsdk", "flypagesettingpsdk ${it.widgetIndex} ${it.widgetValue}")
            widgetValueMap.put(it.widgetIndex, it.widgetValue)
        }
        if (isAllZero) {
            return@LaunchedEffect
        }
        for (entry in widgetValueMap) {
            run {
                payloadWidgetValueMap.put(entry.key, entry.value.toString())
            }
        }
        AppLog.i("flypageSettingPsdk", "flypagesettingpsdk end")


    }
    // 下拉列表打开状态
    var listOpenKey by remember { mutableStateOf<Int?>(null) }

    // 是否显示浮窗
    val showFloatingWindow by payloadVm.showFloatingWindow.observeAsState(false)
    val showParameters by payloadVm.showMethaneWindowSettings.collectAsStateWithLifecycle()
    val scan by payloadVm.showWindowScan.collectAsStateWithLifecycle()
    val sensitivity by payloadVm.showWindowSensitivity.collectAsStateWithLifecycle()
    if (showWindowSettings) {
        val rate by payloadVm.showFlowRate.collectAsStateWithLifecycle()
        Column {
            ConfigOneColumn(label = stringResource(AppR.string.window_show_rate),
                boxClick = { payloadVm.setShowFlowRate(!rate) }) {
                Switch(checked = rate, onCheckedChange = payloadVm::setShowFlowRate)
            }
            ConfigOneColumn(label = stringResource(AppR.string.methane_window_show_settings),
                boxClick = { payloadVm.setShowMethaneWindowSettings(!showParameters) }) {
                Switch(checked = showParameters, onCheckedChange = payloadVm::setShowMethaneWindowSettings)
            }
            if (showParameters) Column(Modifier.padding(start = 12.dp)) {
                ConfigOneColumn(label = stringResource(AppR.string.window_show_scan),
                    hintMessage = stringResource(AppR.string.window_scan_hint),
                    boxClick = { payloadVm.setShowWindowScan(!scan) }) {
                    Switch(checked = scan, onCheckedChange = payloadVm::setShowWindowScan)
                }
                ConfigOneColumn(label = stringResource(AppR.string.window_show_sensitivity),
                    boxClick = { payloadVm.setShowWindowSensitivity(!sensitivity) }) {
                    Switch(checked = sensitivity, onCheckedChange = payloadVm::setShowWindowSensitivity)
                }
            }
        }
        return
    }
//    if (payloadWidgetInfo == null) {
//        return
//    }

    // 输入文本任务
    var job: Job? = null
    Column() {
        val photoThresholdLabel = alarmPhotoThreshold?.let { threshold ->
            val label = when {
                ch4Payload?.isCamera != true -> AppR.string.alarm_photo_effective_threshold
                sentPhotoFilter?.value == threshold -> AppR.string.alarm_photo_threshold_sent
                else -> AppR.string.alarm_photo_threshold_pending
            }
            stringResource(label, threshold)
        } ?: stringResource(AppR.string.alarm_photo_threshold_unset)
        Text(photoThresholdLabel, color = Color.White, style = MaterialTheme.typography.labelLarge)
        if (showFilterContent) {
            if (!validPhotoThreshold) {
                Text(stringResource(AppR.string.alarm_photo_threshold_invalid), color = MaterialTheme.colorScheme.error)
            }
            ConfigOneColumn(label = stringResource(id = com.kingfisheruav.uavbase.R.string.pSetMethaneThreshold)) {
                // 输入数字
                Text("ppm.m", color = Color.White)
                Box(
                    modifier = Modifier
                        .size(80.dp, 34.dp)
                        .border(1.dp, Color(0xff7d7578), RoundedCornerShape(4.dp))
                        .padding(start = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicTextField(
                        value = filterCh4Left,
                        cursorBrush = SolidColor(Color.White),
                        textStyle = TextStyle.Default.copy(color = Color.White),
                        onValueChange = {
                            filterCh4Left = it
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        )
                    )
                }
            }
//            ConfigOneColumn(label = stringResource(id = com.kingfisheruav.uavbase.R.string.pSetCdThreshold)) {
//                // 输入数字
//                Box(
//                    modifier = Modifier
//                        .size(80.dp, 34.dp)
//                        .border(1.dp, Color(0xff7d7578), RoundedCornerShape(4.dp))
//                        .padding(start = 6.dp),
//                    contentAlignment = Alignment.Center
//                ) {
//                    BasicTextField(
//                        value = filterCdValue,
//                        cursorBrush = SolidColor(Color.White),
//                        textStyle = TextStyle.Default.copy(color = Color.White),
//                        onValueChange = {
//                            filterCdValue = it
//                        },
//                        singleLine = true,
//                        keyboardOptions = KeyboardOptions(
//                            keyboardType = KeyboardType.Number,
//                            imeAction = ImeAction.Done
//                        )
//                    )
//                }
//            }
//            ConfigOneColumn(label = stringResource(id = com.kingfisheruav.uavbase.R.string.pSetSampleSize)) {
//                // 输入数字
//                Box(
//                    modifier = Modifier
//                        .size(80.dp, 34.dp)
//                        .border(1.dp, Color(0xff7d7578), RoundedCornerShape(4.dp))
//                        .padding(start = 6.dp),
//                    contentAlignment = Alignment.Center
//                ) {
//                    BasicTextField(
//                        value = filterCh4Num,
//                        cursorBrush = SolidColor(Color.White),
//                        textStyle = TextStyle.Default.copy(color = Color.White),
//                        onValueChange = {
//                            filterCh4Num = it
//                        },
//                        singleLine = true,
//                        keyboardOptions = KeyboardOptions(
//                            keyboardType = KeyboardType.Number,
//                            imeAction = ImeAction.Done
//                        )
//                    )
//                }
//            }
        }
        Row() {
            if (showFilterContent) {
                Button(
                    enabled = validPhotoThreshold,
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(
                            android.graphics.Color.parseColor(
                                "#ff1e79fe"
                            )
                        )
                    ),

                    onClick = {
//                        SharedPreferencesManager.setStringData(
//                            ConstantUtil.SHR_FILTER_RULE_CD_VALUE_KEY,
//                            filterCdValue
//                        )
//                        SharedPreferencesManager.setStringData(
//                            ConstantUtil.SHR_FILTER_RULE_CH4_SAMPLE_NUM_KEY,
//                            filterCh4Num
//                        )
                        SharedPreferencesManager.setStringData(
                            ConstantUtil.SHR_FILTER_RULE_CH4_VALUE_KEY,
                            filterCh4Left.trim()
                        )
                        payloadVm.syncFilterToBasic()
                        baseInfoVM.syncCh4FilterToPayload(ch4Payload)
                        showFilterContent = false
                        // 处理本地历史数据，如果规则变更则重新计算甲烷历史数据告警记录
                        payloadVm.reComposeAlarmForMethane()
                    }) {
                    Text(stringResource(id = com.kingfisheruav.uavbase.R.string.commonSave))
                }
                Spacer(modifier = Modifier.width(10.dp))
                OutlinedButton(
                    shape = RoundedCornerShape(4.dp),
                    onClick = {
                        showFilterContent = false
//                        filterCdValue =
//                            SharedPreferencesManager.getStringData(ConstantUtil.SHR_FILTER_RULE_CD_VALUE_KEY)
//                                ?: ""
//                        filterCh4Num =
//                            SharedPreferencesManager.getStringData(ConstantUtil.SHR_FILTER_RULE_CH4_SAMPLE_NUM_KEY)
//                                ?: ""
                        filterCh4Left =
                            SharedPreferencesManager.getStringData(ConstantUtil.SHR_FILTER_RULE_CH4_VALUE_KEY)
                                ?: ""
                    }) {
                    Text(
                        text = stringResource(id = com.kingfisheruav.uavbase.R.string.commonCancel),
                        color = Color.White
                    )
                }
            } else {
                Button(
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(
                            android.graphics.Color.parseColor(
                                "#ff1e79fe"
                            )
                        )
                    ),
                    onClick = {
                        showFilterContent = true
                    }) {
                    Text(stringResource(id = com.kingfisheruav.uavbase.R.string.pSetMethaneFilterConfig))
                }
            }


        }

        ConfigOneColumn2(labelBox = {

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(id = com.kingfisheruav.uavbase.R.string.pSetMethanePositionType),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White
                )
                TooltipBox(
                    positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                    tooltip = {
                        PlainTooltip {
                            Text(stringResource(com.kingfisheruav.uavbase.R.string.pSetMethanePositionTypeDesc))
                        }
                    },
                    state = tooltipState
                ) {
                    Icon(
                        painterResource(com.kingfisheruav.uavbase.R.drawable.baseline_help_outline_24),
                        tint = Color.White,
                        contentDescription = "描述：实际位置",
                        modifier = Modifier.pointerInput(Unit) {
                            detectTapGestures(
                                onLongPress = {
                                    scope.launch {
                                        tooltipState.show()
                                    }
                                },
                                onTap = {
                                    scope.launch {
                                        if (tooltipState.isVisible) {
                                            tooltipState.dismiss()
                                        } else {
                                            tooltipState.show()
                                        }

                                    }
                                }
                            )

                        })
                }

            }
        }) {
            // 是否使用实际位置：默认false = 使用飞机位置， true = 飞机实际扫描位置
            Switch(
                modifier = Modifier.height(40.dp),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = Color(android.graphics.Color.parseColor("#ff19a0fd"))
                ),
                checked = enableUseRealPosition, onCheckedChange = {
                    payloadVm.setMethaneUseRealPosition(it)
                    SharedPreferencesManager.setBooleanData(ConstantUtil.USE_REAL_POSITION_KEY, it)
                })
        }

        // 20240929-此处修改为告警图块宽度配置：甲烷扫描范围
        if (AppLog.APP_IS_DEBUG) {
            val audible by payloadVm.methaneSoundVibrationEnabled.collectAsStateWithLifecycle()
            ConfigOneColumn(label = stringResource(com.kingfisheruav.uavbase.R.string.methane_alert_outputs)) {
                Switch(checked = audible, onCheckedChange = payloadVm::setMethaneSoundVibrationEnabled)
            }
        }
        ConfigOneColumn(label = stringResource(id = com.kingfisheruav.uavbase.R.string.pSetCh4ScanDiamter)) {
            // 配置甲烷告警拍照距离间隔
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(transWidgetItemName("单位(米)"), color = Color.White)
                // 输入数字
                OutlinedTextField(
                    modifier = Modifier.widthIn(100.dp, 150.dp),
                    value = methaneScanRange?.toString() ?: "",
                    onValueChange = {
                        try {
                            var newValue = it.toIntOrNull()
                            if (newValue != null && newValue > 50) {
                                newValue = 50
                            }
                            payloadVm.setMethaneScanRange(newValue)
                            job?.cancel()
                            job = scope.launch {
                                delay(1000)
                                if (methaneScanRange == null || methaneScanRange == 0) {
                                    SharedPreferencesManager.setIntData(
                                        ConstantUtil.SHARED_METHANE_SCAN_RANGE,
                                        ConstantUtil.DEFAULT_DATA_BLOCK_RANGE
                                    )
                                } else {
                                    SharedPreferencesManager.setIntData(
                                        ConstantUtil.SHARED_METHANE_SCAN_RANGE,
                                        methaneScanRange!!.toInt()
                                    )
                                }
//                                if (it.isNullOrBlank()) {
//                                    payloadVm.setMethaneScanRange(30)
//                                    SharedPreferencesManager.setIntData(
//                                        ConstantUtil.SHARED_METHANE_SCAN_RANGE,
//                                        30
//                                    )
//                                } else {
//                                    payloadVm.setMethaneScanRange(it.toInt())
//                                    SharedPreferencesManager.setIntData(
//                                        ConstantUtil.SHARED_METHANE_SCAN_RANGE,
//                                        it.toInt()
//                                    )
//                                }
                            }

                        } catch (e: Exception) {
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    maxLines = 1,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                )
            }
        }

        // 选择使用哪个负载拍摄告警照片
        if (validStream != null && validStream!!.size >= 3) {
            // 下拉列表
            ConfigOneColumn(label = stringResource(id = com.kingfisheruav.uavbase.R.string.pSetCh4AlarmTakePhotoPayload)) {
                ExposedDropdownMenuBox(
                    modifier = Modifier.widthIn(100.dp, 150.dp),
                    expanded = streamChoiceOpen,
                    onExpandedChange = { streamChoiceOpen = true }) {
                    TextField(
                        modifier = Modifier.menuAnchor(),
                        value = tranctPsdkName(
                            baseInfoVM.getPayloadName(
                                defaultSelectComponentIndex ?: baseInfoVM.getDefaultComponentIndex()
                            )
                        ),
                        readOnly = true,
                        onValueChange = {},
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = streamChoiceOpen)
                        },
                        colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )
                    ExposedDropdownMenu(
                        expanded = streamChoiceOpen,
                        onDismissRequest = { listOpenKey = null },
                    ) {
                        validStream!!.filter { it != ComponentIndexType.FPV }
                            .forEachIndexed { key, subItem ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            tranctPsdkName(
                                                baseInfoVM.getPayloadName(subItem)
                                            )
                                        )
                                    },
                                    onClick = {
                                        baseInfoVM.defineDefaultSelectComponentIndex(subItem)
                                        streamChoiceOpen = false
                                    },
                                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                                )
                            }
                    }
                }
            }
        }


        if (payloadWidgetInfo != null) {
            ConfigOneColumn(label = stringResource(id = com.kingfisheruav.uavbase.R.string.pSetDisplayRealtimeData)) {
                // 是否显示浮窗
                Switch(
                    modifier = Modifier.height(40.dp),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = Color(android.graphics.Color.parseColor("#ff19a0fd"))
                    ),
                    checked = showFloatingWindow, onCheckedChange = {
                        payloadVm.setShowFloatingWindow(it)
                        if (it) {
                            payloadVm.setFloatingWindowPayloadIndex(psdkCurrentType)
                            payloadVm.setFloatingWindowWidgetMsg(payloadWidgetInfo?.floatingWindowWidget?.hintMessage)
                            payloadVm.setFloatingWindowWidgetTitle(currentPayloadLocal?.productName)
                        }
                    })
            }

        }

        ConfigOneColumn(label = stringResource(AppR.string.methane_window_settings_title), boxClick = openWindowSettings) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(if (showParameters && (scan || sensitivity)) AppR.string.methane_window_settings_visible
                    else AppR.string.methane_window_settings_hidden), color = Color.LightGray,
                    style = MaterialTheme.typography.labelSmall)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Color.White)
            }
        }

        if (payloadWidgetInfo != null) {
            payloadConfigWidgetList?.forEach { item ->
                // 不显示系统类型
                if (item.widgetName.contains("System") || item.widgetName.contains("系统")) {
                    return@forEach
                }
                ConfigOneColumn(label = transWidgetItemName(item.widgetName), hintMessage =
                    renderWidgetHintMsg(item)) {
                    if (item.widgetType == WidgetType.SWITCH) {
                        // 是否显示浮窗:相机同步
                        Switch(
                            modifier = Modifier.height(40.dp),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Color(android.graphics.Color.parseColor("#ff19a0fd"))
                            ),
                            checked = payloadWidgetValueMap[item.widgetIndex]?.toIntOrNull() == 1,
                            onCheckedChange = {
                                payloadWidgetValueMap[item.widgetIndex] = if (it) "1" else "0"
                                payloadVm.setPayloadWidgetValue(item, if (it) 1 else 0)
                            })
                    } else if (item.widgetType == WidgetType.LIST) {
                        // 下拉列表
                        ExposedDropdownMenuBox(
                            modifier = Modifier.widthIn(100.dp, 150.dp),
                            expanded = listOpenKey == item.widgetIndex,
                            onExpandedChange = { listOpenKey = item.widgetIndex }) {
                            TextField(
                                modifier = Modifier.menuAnchor(),
                                value = transWidgetItemName(
                                    if (payloadWidgetValueMap.containsKey(item.widgetIndex)) {
                                        item.subItemsList[payloadWidgetValueMap.get(item.widgetIndex)!!.toInt()]?.subItemsName
                                            ?: ""
                                    } else {
                                        item.subItemsList[item.widgetValue]?.subItemsName ?: ""
                                    }
                                ),
//                                transWidgetItemName(
//                                    if (payloadWidgetValueMap.containsKey(item.widgetIndex)) {
//                                        item.subItemsList[payloadWidgetValueMap.get(item.widgetIndex)!!]?.subItemsName
//                                            ?: ""
//                                    } else {
//                                        item.subItemsList[item.widgetValue]?.subItemsName ?: ""
//                                    }, systemLanguage
//                                ),
                                readOnly = true,
                                onValueChange = {},
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = listOpenKey == item.widgetIndex)
                                },
                                colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                )
                            )
                            ExposedDropdownMenu(
                                expanded = listOpenKey == item.widgetIndex,
                                onDismissRequest = { listOpenKey = null },
                            ) {
                                item.subItemsList.forEachIndexed { key, subItem ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
//                                                subItem.subItemsName,
                                                transWidgetItemName(
                                                    subItem.subItemsName
                                                )
                                            )
                                        },
                                        onClick = {
                                            payloadWidgetValueMap.set(item.widgetIndex, key.toString())
                                            payloadVm.setPayloadWidgetValue(item, key)
                                            listOpenKey = null
                                        },
                                        contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                                    )
                                }
                            }
                        }


                    } else if (item.widgetType == WidgetType.INPUT && isPayloadDistanceName(item.widgetName)) {
                        val session = payloadVm.windowConnection.collectAsStateWithLifecycle().value
                        val name = item.widgetName
                        val index = item.widgetIndex
                        val port = session?.port
                        key(session, index, name) {
                            PayloadDistanceInput(
                                hint = transWidgetItemName(item.hintMessage),
                                reported = item.widgetValue,
                                readback = payloadWidgetInfo,
                                enabled = port != null && port == psdkCurrentType && port == ch4Payload?.payloadIndexType,
                                submit = { value ->
                                    val current = payloadVm.windowWidgets.value[port]?.configInterfaceWidgetList
                                        ?.firstOrNull { it.widgetIndex == index && it.widgetType == WidgetType.INPUT && it.widgetName == name }
                                    if (port != null && current != null && flyVm.showRightSidebar.value == true &&
                                        payloadVm.windowConnection.value == session && payloadVm.psdkCurrentType.value == port &&
                                        baseInfoVM.ch4Payload.value?.payloadIndexType == port) {
                                        payloadVm.setPayloadWidgetValue(current, value)
                                        true
                                    } else false
                                }
                            )
                        }
                    } else if (item.widgetType == WidgetType.INPUT) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                transWidgetItemName(item.hintMessage),
//                                transWidgetItemName(item.hintMessage, systemLanguage),
                                color = Color.White
                            )
                            // 输入数字
                            OutlinedTextField(
                                modifier = Modifier.widthIn(100.dp, 150.dp).onFocusChanged{
                                    if (!it.isFocused) {
                                        try {
                                            var toData = payloadWidgetValueMap[item.widgetIndex]?.toIntOrNull()
                                            if (toData == null) {

                                                toData = 0
                                            }
                                            payloadVm.setPayloadWidgetValue(item, toData)
                                            payloadWidgetValueMap[item.widgetIndex] = toData.toString()

                                        } catch (e: Exception) {
                                        }
                                    }
                                },
                                value = if (payloadWidgetValueMap.containsKey(item.widgetIndex))
                                    payloadWidgetValueMap[item.widgetIndex]!!
                                else item.widgetValue.toString(),
                                onValueChange = {
                                    payloadWidgetValueMap[item.widgetIndex] = it
                                    debounceJob?.cancel()
                                    debounceJob = scope.launch {
                                        delay(500)
                                        val toData = it.toIntOrNull()
                                        if (toData == null) {
                                            return@launch
                                        }
                                        payloadVm.setPayloadWidgetValue(item, toData)
                                    }


//                                    var setV = 0
//                                    try {
//                                        setV = it.toInt()
//                                    } catch (_: Exception) {
//                                    }
//                                    payloadWidgetValueMap.set(item.widgetIndex, setV)
//                                    payloadVm.setPayloadWidgetValue(item, setV)
                                },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                ),
                                maxLines = 1,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Done
                                ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    focusManager.clearFocus()
                                }
                            )
                            )
                        }

                    }
                }

            }

//        PayloadSendDataLabel {
//
//        }

            Column() {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(15.dp, 6.dp)
                ) {
                    Text(
                        stringResource(id = com.kingfisheruav.uavbase.R.string.commonAbout),
                        color = Color.White
                    )
                }
                var payloadTypeStr = when (currentPayloadLocal?.payloadBasicInfo?.payloadType) {
                    PayloadType.SKYPORT_1 -> "SkyPort1.0"
                    PayloadType.SKYPORT_2 -> "SkyPort2.0"
                    PayloadType.X_PORT -> "X-Port"
                    else -> stringResource(id = com.kingfisheruav.uavbase.R.string.pSetOtherPayload)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(15.dp, 6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(0.dp, 4.dp), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "PSDK${stringResource(id = com.kingfisheruav.uavbase.R.string.commonVersion)}",
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            "${ch4Payload?.payloadVersion}",
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(0.dp, 4.dp), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "PSDK${stringResource(id = com.kingfisheruav.uavbase.R.string.commonSerialNumber)}",
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            "${psdkSerialNum}",
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(0.dp, 4.dp), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "DJI ${payloadTypeStr}${stringResource(id = com.kingfisheruav.uavbase.R.string.commonVersion)}",
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            "${currentPayloadLocal?.payloadBasicInfo?.firmwareVersion}",
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(0.dp, 4.dp), horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "DJI ${payloadTypeStr}${stringResource(id = com.kingfisheruav.uavbase.R.string.commonSerialNumber)}",
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            "${currentPayloadLocal?.payloadBasicInfo?.serialNumber}",
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
//                Row(modifier = Modifier
//                    .fillMaxWidth()
//                    .padding(0.dp, 4.dp),horizontalArrangement = Arrangement.SpaceBetween) {
//                    Text("负载类型", color = Color.White, style = MaterialTheme.typography.bodySmall)
//                    Text(when(currentPayloadLocal?.payloadBasicInfo?.payloadType) {
//                        PayloadType.SKYPORT_1 -> "SkyPort1.0"
//                        PayloadType.SKYPORT_2 -> "SkyPort2.0"
//                        PayloadType.X_PORT -> "XPort"
//                        else -> "其他负载"
//                    }, color = Color.White, style = MaterialTheme.typography.bodySmall)
//                }
                }
            }
        }
    }


}


private fun isPayloadDistanceName(name: String) = when (name.trim().lowercase()) {
    "飞行高度", "地面直径", "uav altitude", "flight altitude", "ground diameter", "diameter of ground" -> true
    else -> false
}

@Composable
internal fun PayloadDistanceInput(
    hint: String, reported: Int, enabled: Boolean, readback: PayloadWidgetInfo? = null, submit: (Int) -> Boolean
) {
    val focusManager = LocalFocusManager.current
    val latestReported by rememberUpdatedState(reported)
    val latestSubmit by rememberUpdatedState(submit)
    var focused by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf<String?>(null) }
    var dirty by remember { mutableStateOf(false) }
    var lastSent by remember { mutableStateOf<Int?>(null) }

    // Until the next device report, a second edit must compare against the value just sent.
    LaunchedEffect(readback, reported) {
        lastSent = null
    }
    // A failed SDK write may never trigger a readback. Make the last reported value editable again.
    LaunchedEffect(lastSent) {
        if (lastSent != null) {
            delay(5_000)
            lastSent = null
        }
    }
    // A new readback may arrive between keystrokes. Only the user's edit schedules a write.
    LaunchedEffect(draft, focused, enabled) {
        val text = draft ?: return@LaunchedEffect
        if (enabled && dirty) {
            if (focused) delay(500)
            if (draft != text) return@LaunchedEffect
            val value = text.toIntOrNull()
            if (value != null && value != (lastSent ?: latestReported) && latestSubmit(value)) {
                lastSent = value
            }
            dirty = false
        }
        if (!focused || !enabled) {
            draft = null
            dirty = false
            if (!enabled || text.toIntOrNull() == null) lastSent = null
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(hint, color = Color.White)
        OutlinedTextField(
            modifier = Modifier.widthIn(100.dp, 150.dp).onFocusChanged { focused = it.isFocused },
            value = draft ?: (lastSent ?: reported).toString(),
            onValueChange = {
                draft = it
                dirty = true
            },
            enabled = enabled,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White
            ),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() })
        )
    }
}

fun renderWidgetHintMsg(widget: PayloadWidget):String? {
    if (widget.widgetName == "灵敏度" || widget.widgetName.lowercase() == "sensitivity") {
        return if(ConfigConstant.isChineseLanguage()) {
            "常规模式：过滤低浓度数值，减少环境干扰\n高灵敏模式：不过滤低浓度数值，可能出现少量误报";
        } else {
            "Normal Mode：Filter low concentration readings\nHigh Sensitivity Mode: No data filtered but with few false readings";
        }
    }
    return null
}
