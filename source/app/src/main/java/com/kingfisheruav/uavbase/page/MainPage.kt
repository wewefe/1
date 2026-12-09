package com.kingfisheruav.uavbase.page

import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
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
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.kingfisheruav.uavbase.BaseInfoVmLocal
import com.kingfisheruav.uavbase.LocationVmLocal
import com.kingfisheruav.uavbase.MainVmLocal
import com.kingfisheruav.uavbase.PayloadInfoVmLocal
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.models.request.UserChangePwd
import com.kingfisheruav.uavbase.navigations.NavControllerAmbient
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.ConfigConstant
import com.kingfisheruav.uavbase.utils.ConstantUtil
import com.kingfisheruav.uavbase.utils.RetrofitClient
import com.kingfisheruav.uavbase.utils.resolveAircraftShortName
import dji.sdk.keyvalue.key.KeyTools
import dji.sdk.keyvalue.key.PayloadKey
import dji.sdk.keyvalue.key.RemoteControllerKey
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.sdk.keyvalue.value.common.EmptyMsg
import dji.sdk.keyvalue.value.common.MultiControlChannel
import dji.sdk.keyvalue.value.product.ProductType
import dji.sdk.keyvalue.value.remotecontroller.PairingState
import dji.sdk.keyvalue.value.remotecontroller.RcFirmwareType
import dji.sdk.keyvalue.value.remotecontroller.RemoteControllerType
import dji.v5.common.callback.CommonCallbacks.CompletionCallbackWithParam
import dji.v5.common.error.IDJIError
import dji.v5.manager.KeyManager
import dji.v5.ux.core.util.ViewUtil
import dji.v5.ux.util.SharedPreferencesManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun mainPage() {
//    val locationVm = LocationVmLocal.current
    //基础数据对象
    val baseInfoVM = BaseInfoVmLocal.current
//    val rcLocation by locationVm.rcLocation.observeAsState(initial = null)
    val context = LocalContext.current
    val mainVm = MainVmLocal.current;
    // msdk注册状态
    val registerStatus by baseInfoVM.registerStatus
    // 飞控连接状态
    val flightConnection by baseInfoVM.flightConnection
//    val sdkVersion by MsdkInfoVmLocal.current.sdkVersion.observeAsState(initial = "")
    val appVersion by mainVm.appVersion.observeAsState(initial = "")

    val productType by baseInfoVM.productType
    val deviceId = mainVm.resolveGatewaySn()
//    val mqttTestMsg by mainVm.mqttTestMsg.observeAsState(initial = "")
    val rcType by baseInfoVM.rcType

    val navController = NavControllerAmbient.current;
    val focusManager = LocalFocusManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val loginState by mainVm.loginState.observeAsState(initial = false)
    val mqttConnected by mainVm.mqttConnectState.collectAsState()
    val forceInFly by mainVm.forceInFly.observeAsState(initial = false)
    var showLoginDialog by remember { mutableStateOf(false) }

    val appNeedUpdate by mainVm.appNeedUpdate.observeAsState(initial = false)
    val payloadNeedUpdate by mainVm.payloadNeedUpdate.observeAsState(initial = false)
    val payloadInfoVm = PayloadInfoVmLocal.current


    // 是否有甲烷负载
    val payloadWithCh4 by baseInfoVM.ch4Payload

    // 遥控器固件类型
    var rcFirmwareType by remember { mutableStateOf<RcFirmwareType?>(null) }
    // 遥控器对频状态
    var pairingStatus by remember { mutableStateOf<PairingState?>(null) }

    // 当前psdk序列号版本号
    var psdkSerialNum by remember { mutableStateOf("") }
    val aircraftSn by mainVm.aircraftSn.collectAsState()
//    val psdkVersion by payloadInfoVm.psdkVersion.observeAsState()
    val simulateMethaneData by payloadInfoVm.simulateMethaneData.observeAsState(false)
    val rcSn = deviceId
    var scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        if (simulateMethaneData) {
            psdkSerialNum = "SN13579ZK"
        }

        mainVm.checkAppUpdate(context)
    }

//    LaunchedEffect(rcType, rcFirmwareType) {
//        AppLog.i("testst", "testst $rcType, $rcFirmwareType")
//    }

    LaunchedEffect(payloadWithCh4, psdkSerialNum) {
        if (!payloadWithCh4?.payloadVersion.isNullOrBlank() && !psdkSerialNum.isNullOrBlank()) {
            mainVm.checkPayloadUpdate(
                ConstantUtil.PROJECT_KEY_CH4_V2,
                payloadWithCh4?.payloadVersion!!,
                psdkSerialNum,context
            )
        }
    }

    LaunchedEffect(payloadWithCh4) {
        if (payloadWithCh4 != null && payloadWithCh4?.componentIndexType != null) {
            KeyManager.getInstance()
                .listen(
                    KeyTools.createKey(
                        PayloadKey.KeyPayloadSerialNumber,
                        payloadWithCh4?.componentIndexType!!
                    ), this
                ) { _, v1 ->
                    psdkSerialNum = if (v1 != null) {
                        v1.trim('\u0000')
                    } else {
                        ""
                    }

                }
//            KeyManager.getInstance().listen(
//                KeyTools.createKey(
//                    PayloadKey.KeyPayloadFirmwareVersion,
//                    payloadWithCh4?.componentIndexType!!
//                ), this
//            ) { _, v1 ->
//                psdkVersion = if (v1 != null) {
//                    v1.trim('\u0000')
//                } else {
//                    ""
//                }
//
//            }
        }
    }

    DisposableEffect(registerStatus) {

        SharedPreferencesManager.getStringData(ConstantUtil.RC_FIRMWARE_TYPE_KEY)?.let{
            rcFirmwareType = RcFirmwareType.valueOf(it)
        }
        if (registerStatus) {
            scope.launch() {
                delay(1000)
                // 监听遥控器对频状态
                KeyManager.getInstance().listen(
                    KeyTools.createKey(RemoteControllerKey.KeyPairingStatus),
                    context
                ) { ov, nv ->
                    pairingStatus = nv
                }

                KeyManager.getInstance().listen(
                    KeyTools.createKey(RemoteControllerKey.KeyRcFirmwareInfo),
                    context
                ) { ov, nv ->
                    rcFirmwareType = nv?.curFirmwareType
                    SharedPreferencesManager.setStringData(ConstantUtil.RC_FIRMWARE_TYPE_KEY,
                        nv?.curFirmwareType.toString()
                    )
                }
            }

        }
        onDispose {
//            if (registerStatus) {
//                KeyManager.getInstance()
//                    .cancelListen(KeyTools.createKey(RemoteControllerKey.KeyPairingStatus), context)
//                KeyManager.getInstance()
//                    .cancelListen(KeyTools.createKey(RemoteControllerKey.KeyRcFirmwareInfo), context)
//            }

        }
    }

//    val coroutineScope = rememberCoroutineScope()


    // 显示告警消息
    Scaffold(
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 54.dp).imePadding()
            )
        },

        ) {
        Column(
            Modifier.fillMaxSize().background(PreparationBackground).imePadding()
                .pointerInput(focusManager) { detectTapGestures { focusManager.clearFocus() } }
        ) {
            PreparationHeader(connection = {
                MqttConnectionStatus(mqttConnected, loginState) { mainVm.refreshMqttClient() }
            }, settings = {
                if (!loginState) BasicSettingComponent()
            })
            val showPairing = registerStatus &&
                (productType == ProductType.UNRECOGNIZED || productType == ProductType.UNKNOWN)
            Row(
                Modifier.weight(1f).fillMaxWidth().padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(Modifier.weight(1.18f).fillMaxHeight().preparationPanel()) {
                    PreparationPanelHeader(R.drawable.ic_uav_sn, stringResource(R.string.preparation_aircraft)) {
                        val status = when {
                            flightConnection -> R.string.flcConnected
                            pairingStatus == PairingState.PAIRING -> R.string.preparation_pairing
                            showPairing -> R.string.preparation_waiting_pair
                            else -> R.string.preparation_waiting_connection
                        }
                        PreparationStatus(stringResource(status), if (flightConnection) PreparationConnected else PreparationMuted)
                    }
                    val aircraftImage = when {
                        rcType == RemoteControllerType.DJI_RC_PLUS_2 && productType == ProductType.DJI_MATRICE_400 -> R.drawable.img_device_home_m400
                        rcType == RemoteControllerType.DJI_RC_PLUS_2 -> R.drawable.img_device_home_m4d
                        productType == ProductType.DJI_MAVIC_3_ENTERPRISE_SERIES || rcType == RemoteControllerType.DJI_RC_PRO -> R.drawable.img_device_home_m3d
                        !mainVm.mainPayloadType.value.isNullOrBlank() -> R.drawable.m350_rtk_h20t_sm
                        else -> R.drawable.m350_rtk_no_payload_sm
                    }
                    AircraftPortrait(aircraftImage, resolveAircraftShortName(productType, rcType, rcFirmwareType),
                        if (flightConnection) aircraftSn else "", Modifier.weight(1f)) {
                        if (showPairing) {
                            MainPageActionButton(
                                stringResource(if (pairingStatus == PairingState.PAIRING) R.string.rcStoPairing else R.string.rcRequestPairing),
                                Modifier.padding(start = 12.dp, bottom = 5.dp)
                            ) {
                                if (pairingStatus == null || pairingStatus == PairingState.UNKNOWN || pairingStatus == PairingState.UNPAIRED) {
                                    // 未对频
                                    KeyManager
                                        .getInstance()
                                        .performAction(KeyTools.createKey(
                                            RemoteControllerKey.KeyRequestPairing
                                        ),
                                            object :
                                                CompletionCallbackWithParam<EmptyMsg> {
                                                override fun onSuccess(p0: EmptyMsg?) {
                                                    ViewUtil.showToast(
                                                        context,
                                                        context.getString(R.string.rcRequestPairing)
                                                    )
                                                }

                                                override fun onFailure(p0: IDJIError) {
                                                    ViewUtil.showToast(
                                                        context,
                                                        context.getString(R.string.rcRequestPairingFailure)
                                                    )
                                                }
                                            })
                                } else if (pairingStatus == PairingState.PAIRING) {
                                    // 对频中
                                    KeyManager
                                        .getInstance()
                                        .performAction(KeyTools.createKey(
                                            RemoteControllerKey.KeyStopPairing
                                        ),
                                            object :
                                                CompletionCallbackWithParam<EmptyMsg> {
                                                override fun onSuccess(p0: EmptyMsg?) {
                                                    ViewUtil.showToast(
                                                        context,
                                                        context.getString(R.string.rcStoPairing)
                                                    )
                                                }

                                                override fun onFailure(p0: IDJIError) {
                                                    ViewUtil.showToast(
                                                        context,
                                                        context.getString(R.string.rcStoPairingFailure)
                                                    )
                                                }
                                            })
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = PreparationBorder)
                    payloadBox(rcSn)
                }
                Column(Modifier.weight(1f).fillMaxHeight().preparationPanel()) {
                    PreparationPanelHeader(R.drawable.ic_mqtt_connected, stringResource(R.string.preparation_binding)) {
                        val bindingColor = if (loginState) PreparationConnected else FlightOrange
                        PreparationStatus(
                            stringResource(if (loginState) R.string.mainPageDeviceBoundShort else R.string.mainPageDeviceNotBoundShort),
                            bindingColor, textColor = bindingColor
                        )
                    }
                    userInfoBox(snackbarHostState)
                }
            }
            PreparationFooter(appVersion, appNeedUpdate, payloadNeedUpdate, registerStatus,
                openUpdates = {
                    focusManager.clearFocus()
                    navController.navigate(it)
                }) {
                focusManager.clearFocus()
                if (loginState || forceInFly) navController.navigate("flyPage") else showLoginDialog = true
            }
        }
    }
    if (showLoginDialog) {
        AlertDialog(
            containerColor = Color(android.graphics.Color.parseColor("#ff1b1c20")),
            onDismissRequest = { },
            title = {
                Text(
                    stringResource(id = R.string.mainPageEntryFlightConfirm),
                    color = Color.White
                )
            },
            text = {
                Text(
                    stringResource(id = R.string.mainPageEntryFlightConfirmContent),
                    color = Color(0xff207aff)
                )
            },
            confirmButton = {
                OutlinedButton(
                    shape = RoundedCornerShape(2.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(android.graphics.Color.parseColor("#ff1e79fe")),
                        contentColor = Color.White
                    ),

                    onClick = {
                        // 执行确认操作
                        showLoginDialog = false
                        mainVm.forceInFly.value = true
                        navController.navigate("flyPage");
                    }
                ) {
                    Text(stringResource(id = R.string.mainPageEntryFlightInput))
                }
            },
            dismissButton = {

                OutlinedButton(
                    shape = RoundedCornerShape(2.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent, contentColor = Color.White
                    ),
                    onClick = {
                        // 关闭弹窗
                        showLoginDialog = false
                        mainVm.forceInFly.value = false
                    }
                ) {
                    Text(stringResource(id = R.string.mainPageEntryFlightReturnLogin))
                }
            }
        )
    }
}



@Composable
fun payloadBox(rcSn: String) {
    val mainVm = MainVmLocal.current
    val baseInfoVM = BaseInfoVmLocal.current
    val remoteChannelTag by mainVm.remoteChannelTag.observeAsState(null)
    val productType by baseInfoVM.productType

    DisposableEffect(Unit) {
        val channelTag = KeyManager.getInstance().getValue(KeyTools.createKey(RemoteControllerKey.KeyMultiControlChannel))
        if (channelTag != null) {
            mainVm.remoteChannelTag.value = channelTag
        }
        onDispose {
        }
    }

    val slots = remember(productType) {
        if (productType == ProductType.DJI_MATRICE_400)
            listOf(ComponentIndexType.PORT_1, ComponentIndexType.PORT_2, ComponentIndexType.PORT_3, ComponentIndexType.PORT_4)
        else listOf(ComponentIndexType.LEFT_OR_MAIN, ComponentIndexType.RIGHT, ComponentIndexType.UP, ComponentIndexType.UP_TYPE_C)
    }
    val payloads = slots.mapNotNull { baseInfoVM.payloadMap[it] }.filter { it.isConnected && it.isReady }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(painterResource(R.drawable.ic_rc_sn), null, Modifier.size(22.dp), tint = PreparationMuted)
        Column(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
            Text(stringResource(R.string.mainPageRc), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.preparation_channel, if (remoteChannelTag == MultiControlChannel.CHANNEL_B) "B" else "A"),
                color = PreparationMuted, fontSize = 12.sp)
            if (rcSn.isNotBlank()) Text("SN  $rcSn", color = PreparationMuted, fontSize = 10.sp)
        }
        Spacer(Modifier.height(30.dp).width(1.dp).background(PreparationBorder))
        Icon(painterResource(R.drawable.flight_ic_psdk), null, Modifier.size(21.dp), tint = PreparationMuted)
        Column(Modifier.weight(1.2f)) {
            Text(stringResource(R.string.preparation_payload), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (payloads.isEmpty()) Text(stringResource(R.string.preparation_waiting_connection), color = PreparationMuted, fontSize = 12.sp)
                payloads.forEach { payload ->
                    Column {
                        Text(payload.productName, color = PreparationMuted, fontSize = 12.sp)
                        Text(stringResource(mainVm.getPayloadIndexName(payload.componentIndexType ?: ComponentIndexType.LEFT_OR_MAIN)),
                            color = PreparationMuted, fontSize = 10.sp)
                    }
                }
            }
        }
    }
}


@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@OptIn(ExperimentalComposeUiApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MqttConnectionStatus(
    isConnected: Boolean,
    isDeviceBound: Boolean,
    onRetryConnect: () -> Unit
) {
    var showTooltip by remember { mutableStateOf(false) }
    val statusColor = if (isConnected) {
        Color(android.graphics.Color.parseColor("#ff35d07f"))
    } else {
        Color(android.graphics.Color.parseColor("#ffff5a5f"))
    }
    val mqttStatusText = if (isConnected) {
        stringResource(id = R.string.mainPageMqttConnected)
    } else {
        stringResource(id = R.string.mainPageMqttDisconnected)
    }
    val bindStatusText = if (isDeviceBound) {
        stringResource(id = R.string.mainPageDeviceBoundShort)
    } else {
        stringResource(id = R.string.mainPageDeviceNotBoundShort)
    }
    val bindStatusLabel = stringResource(id = R.string.mainPageDeviceBindStatusLabel)
    Box {
        PreparationStatus(mqttStatusText, statusColor,
            Modifier.clickable { showTooltip = !showTooltip }.padding(horizontal = 4.dp, vertical = 8.dp))
        if (showTooltip) {
            Popup(
                alignment = Alignment.TopStart,
                offset = androidx.compose.ui.unit.IntOffset(0, 28),
                onDismissRequest = { showTooltip = false },
                properties = PopupProperties(focusable = true)
            ) {
                Column(
                    modifier = Modifier
                        .background(
                            Color(android.graphics.Color.parseColor("#ee202329")),
                            RoundedCornerShape(4.dp)
                        )
                        .border(
                            1.dp,
                            Color(android.graphics.Color.parseColor("#ff3a3f4a")),
                            RoundedCornerShape(4.dp)
                        )
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = mqttStatusText,
                        color = Color.White,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "$bindStatusLabel$bindStatusText",
                        color = PreparationMuted,
                        fontSize = 10.sp,
                        lineHeight = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
fun TopSnText(
    value: String,
    prefix: String? = null
) {
    if (value.isBlank()) return
    Row(
        modifier = Modifier
            .height(24.dp)
            .background(
                Color(android.graphics.Color.parseColor("#ff22252b")),
                RoundedCornerShape(4.dp)
            )
            .border(
                1.dp,
                Color(android.graphics.Color.parseColor("#ff343842")),
                RoundedCornerShape(4.dp)
            )
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        prefix?.let {
            Text(
                text = "$it:",
                color = Color(android.graphics.Color.parseColor("#ff9ba3b0")),
                fontSize = 9.sp,
                lineHeight = 12.sp
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        Text(
            text = value,
            color = Color(android.graphics.Color.parseColor("#ffe8edf4")),
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun BoundInfoRow(
    label: String,
    value: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Color(android.graphics.Color.parseColor("#ff22252b")),
                RoundedCornerShape(6.dp)
            )
            .border(
                1.dp,
                Color(android.graphics.Color.parseColor("#ff343842")),
                RoundedCornerShape(6.dp)
            )
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        Text(
            text = label,
            color = Color(android.graphics.Color.parseColor("#ff9ba3b0")),
            fontSize = 11.sp,
            lineHeight = 14.sp
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = value.ifBlank { "-" },
            color = Color.White,
            fontSize = 16.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun DeviceSnRow(
    iconResId: Int,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .background(
                Color(android.graphics.Color.parseColor("#ff22252b")),
                RoundedCornerShape(6.dp)
            )
            .border(
                1.dp,
                Color(android.graphics.Color.parseColor("#ff343842")),
                RoundedCornerShape(6.dp)
            )
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(id = iconResId),
            contentDescription = label,
            tint = Color(android.graphics.Color.parseColor("#ff1e79fe")),
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = "$label:",
            color = Color(android.graphics.Color.parseColor("#ff9ba3b0")),
            fontSize = 12.sp,
            lineHeight = 16.sp
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value.ifBlank { "-" },
            color = Color.White,
            fontSize = 14.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun DeviceSnInfoBox(
    rcSn: String,
    uavSn: String,
    showUavSn: Boolean
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        DeviceSnRow(
            iconResId = R.drawable.ic_rc_sn,
            label = stringResource(id = R.string.mainPageRcSnLabel),
            value = rcSn
        )
        if (showUavSn && uavSn.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            DeviceSnRow(
                iconResId = R.drawable.ic_uav_sn,
                label = stringResource(id = R.string.mainPageUavSnLabel),
                value = uavSn
            )
        }
    }
}


@Composable
fun userInfoBox(
    snackbarHostState: SnackbarHostState
) {
    val context = LocalContext.current
    val mainVm = MainVmLocal.current;
    val systemLanguage by mainVm.systemLanguage.observeAsState()

//    val liveVm: LiveStreamVM = viewModel()

    val loginState by mainVm.loginState.observeAsState(initial = false)
    val userInfo by mainVm.userInfo.observeAsState(initial = null)
    val bindConfirmRequest by mainVm.deviceBindConfirmRequest.observeAsState(initial = null)
    val focusManager = LocalFocusManager.current
    val deviceBindMessage by mainVm.deviceBindMessage.observeAsState(initial = null)
    var errorMsg by remember { mutableStateOf("") };
    val myScope = CoroutineScope(Dispatchers.Main);
    val scope = rememberCoroutineScope();

    LaunchedEffect(Unit) {
        scope.launch {
            val latestSn = withContext(Dispatchers.IO) {
                mainVm.resolveGatewaySn(true)
            }
            mainVm.loadLocalDeviceBinding(latestSn)
        }

    }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        if (loginState) {
            // 设备绑定后界面
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                val organizationName =
                    if (systemLanguage?.language == Locale.SIMPLIFIED_CHINESE.language) {
                        userInfo?.name
                    } else {
                        userInfo?.enName
                    }
                BoundInfoRow(
                    label = stringResource(id = R.string.mainPageBoundOrganizationName),
                    value = organizationName ?: ""
                )
                Spacer(modifier = Modifier.height(10.dp))
                BoundInfoRow(
                    label = stringResource(id = R.string.mainPageBoundDeviceOrganizationName),
                    value = userInfo?.uavSn ?: ""
                )
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    MainPageActionButton(stringResource(R.string.mainPageClearDeviceBinding)) {
                        myScope.launch { mainVm.unbindDeviceKeepMqtt() }
                    }
                }
            }
        } else {
            var organizationId by remember { mutableStateOf("") };
            var deviceBindCode by remember { mutableStateOf("") };
            var deviceName by remember { mutableStateOf("") };

            LaunchedEffect(Unit) {
                organizationId =
                    SharedPreferencesManager.getStringData(ConstantUtil.SPM_DEVICE_BIND_ORG_ID_KEY) ?: ""
                deviceBindCode =
                    SharedPreferencesManager.getStringData(ConstantUtil.SPM_DEVICE_BIND_CODE_KEY) ?: ""
                mainVm.resolveGatewaySn(true)
                deviceName = ""
            }
            Column(
                Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.SpaceAround
            ) {
                PreparationField(stringResource(R.string.mainPageOrganizationId), organizationId, ImeAction.Next) { organizationId = it }
                PreparationField(stringResource(R.string.mainPageDeviceBindCode), deviceBindCode, ImeAction.Done) { deviceBindCode = it }
                PreparationField(stringResource(R.string.mainPageDeviceName), deviceName, ImeAction.Done) { deviceName = it }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                MainPageActionButton(stringResource(R.string.mainPageDeviceBindButton), Modifier.weight(1f)) {
                    focusManager.clearFocus()
                    myScope.launch {
                        val gatewaySn = mainVm.resolveGatewaySn()
                        val bindResult = mainVm.requestDeviceBindOrganizationInfo(
                            organizationId.trim(),
                            deviceBindCode.trim(),
                            deviceName.trim(),
                            gatewaySn
                        )
                        if (bindResult.isSuccess) {
                            errorMsg = context.getString(R.string.mainPageDeviceBindOrganizationQuerySent)
                        } else {
                            errorMsg = bindResult.errorMsg.ifBlank {
                                context.getString(R.string.mainPageDeviceBindMqttNotReady)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                MainPageActionButton(stringResource(R.string.mainPageDeviceBindQueryButton), Modifier.weight(1f)) {
                    focusManager.clearFocus()
                    myScope.launch {
                        val gatewaySn = mainVm.resolveGatewaySn()
                        val queryResult = mainVm.requestDeviceBindingInfo(gatewaySn)
                        errorMsg = if (queryResult.isSuccess) {
                            context.getString(R.string.mainPageDeviceBindQuerySent)
                        } else {
                            queryResult.errorMsg.ifBlank {
                                context.getString(R.string.mainPageDeviceBindMqttNotReady)
                            }
                        }
                    }
                }
            }

        }
        bindConfirmRequest?.let { confirmRequest ->
            AlertDialog(
                onDismissRequest = {
                    mainVm.cancelPendingDeviceBind()
                },
                shape = RoundedCornerShape(6.dp),
                containerColor = Color(android.graphics.Color.parseColor("#ff1f2228")),
                titleContentColor = Color.White,
                textContentColor = Color(android.graphics.Color.parseColor("#ffb7bec9")),
                tonalElevation = 0.dp,
                title = {
                    Text(
                        text = stringResource(id = R.string.mainPageDeviceBindConfirmTitle),
                        fontSize = 18.sp,
                        lineHeight = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Column {
                        Text(
                            text = stringResource(id = R.string.mainPageBoundOrganizationName),
                            color = Color(android.graphics.Color.parseColor("#ff8f97a3")),
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = confirmRequest.organizationName ?: confirmRequest.organizationId,
                            color = Color(android.graphics.Color.parseColor("#ffe8edf4")),
                            fontSize = 16.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                },
                confirmButton = {
                    Button(
                        modifier = Modifier
                            .height(36.dp)
                            .width(86.dp),
                        shape = RoundedCornerShape(4.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(android.graphics.Color.parseColor("#ff1e79fe")),
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(0.dp),
                        onClick = {
                            myScope.launch {
                                val bindResult = mainVm.confirmDeviceBindToOrganization()
                                errorMsg = if (bindResult.isSuccess) {
                                    context.getString(R.string.mainPageDeviceBindRequestSent)
                                } else {
                                    bindResult.errorMsg.ifBlank {
                                        context.getString(R.string.mainPageDeviceBindMqttNotReady)
                                    }
                                }
                            }
                        }
                    ) {
                        Text(
                            text = stringResource(id = R.string.mainPageDeviceBindConfirmYes),
                            fontSize = 14.sp
                        )
                    }
                },
                dismissButton = {
                    OutlinedButton(
                        modifier = Modifier
                            .height(36.dp)
                            .width(86.dp),
                        shape = RoundedCornerShape(4.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = Color(android.graphics.Color.parseColor("#ff1e79fe"))
                        ),
                        contentPadding = PaddingValues(0.dp),
                        onClick = {
                            mainVm.cancelPendingDeviceBind()
                        }
                    ) {
                        Text(
                            text = stringResource(id = R.string.mainPageDeviceBindConfirmNo),
                            fontSize = 14.sp
                        )
                    }
                }
            )
        }
        LaunchedEffect(deviceBindMessage) {
            deviceBindMessage?.let {
                if (it.isNotBlank()) {
                    errorMsg = it
                }
                mainVm.clearDeviceBindMessage()
            }
        }
        LaunchedEffect(errorMsg) {
            if (errorMsg.isNotBlank()) {
                snackbarHostState.showSnackbar(
                    message = errorMsg,
                    withDismissAction = true,
                    duration = SnackbarDuration.Short
                );
                errorMsg = ""
            }
        }
    }
}

fun handleLoginError(errorMsg: String):String {
    if (ConfigConstant.isChineseLanguage()) {
        if(errorMsg.contains("Login failed")) {
            return "登录失败，请稍后重试"
        } else {
            return "用户名、密码错误"
        }
    } else {
        return errorMsg
    }
}

///**
// * 处理登录
// */
//suspend fun handleLogin(username:String, password:String, setErrorMsg: (String) -> Unit){
//    AppLog.i("handleLogin", "u $username p $password")
//
//    if (username.isBlank() || password.isBlank()) {
//        setErrorMsg("请输入用户名、密码");
//        return
//    }
//
//
//    var response =  withContext(Dispatchers.IO) {
//        try {
//            val response = RetrofitClient.authService.login(UserLogin(username, password))
//            response
//        } catch (e: Exception) {
//            // 处理异常情况
//            ApiCommonResponse(false, null, errorMsg = if (e.message == null) "发生异常" else e.message!!)
//        }
//    }
//    AppLog.i("login", "login resposne $response")
//    if (!response.isSuccess) {
//        setErrorMsg(response.errorMsg)
//        return;
//    }
//
//
//    // 异步登录
//}

//修改密码
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun changePwdDialog(setErrorMsg: (String) -> Unit, setShowUserDialog: (Boolean) -> Unit) {

    val mainVm = MainVmLocal.current;

    var oldPwd by remember { mutableStateOf("") };
    var newPwd by remember { mutableStateOf("") };
    var confirmPwd by remember { mutableStateOf("") };
    val keyboardController = LocalSoftwareKeyboardController.current
    val userInfo by mainVm.userInfo.observeAsState(initial = null)
    val deviceId by mainVm.deviceId.observeAsState(initial = "sn0001")
    val myScope = CoroutineScope(Dispatchers.Main);

    AlertDialog(
        modifier = Modifier.pointerInput(Unit) {
            detectTapGestures {
                keyboardController?.hide()
            }
        },
        shape = RoundedCornerShape(6.dp),
        containerColor = Color(android.graphics.Color.parseColor("#ff1b1c20")),
        onDismissRequest = {},
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(
                        android.graphics.Color.parseColor(
                            "#ff1e79fe"
                        )
                    )
                ),
                shape = RoundedCornerShape(4.dp),
                onClick = {
                    myScope.launch {
                        val changeResult = mainVm.getAuthService().changePwd(
                            UserChangePwd.createInstance(
                                oldPwd,
                                newPwd,
                                confirmPwd,
                                userInfo?.userToken ?: "",
                                deviceId
                            )
                        )
                        if (changeResult.isSuccess) {
                            SharedPreferencesManager.setStringData(
                                ConstantUtil.SHARED_LOGIN_USERPWD,
                                newPwd
                            )

                            // 修改成功，退出登录
                            setErrorMsg("密码修改成功，请重新登录")
                            setShowUserDialog(false)
                            mainVm.setUserInfo(null)
                            mainVm.loginState.value = false;
                            mainVm.getAuthService().userLogout();
                        } else {
                            // 修改失败，提醒错误
                            setErrorMsg(changeResult.errorMsg);
                        }
                    }

                }) {
                Text(text = stringResource(id = R.string.commonConfirm))
            }
        },
        dismissButton = {
            OutlinedButton(
                shape = RoundedCornerShape(4.dp),
                onClick = {
                    setShowUserDialog(false)
                }) {
                Text(text = stringResource(id = R.string.commonCancel), color = Color.White)
            }
        },
        title = {
            Text(
                text = stringResource(id = R.string.mainPageChangePwd),
                color = Color.White
            )
        },
        text = {
            Column {
                OutlinedTextField(
                    shape = RoundedCornerShape(4.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedPlaceholderColor = Color.White,
                        unfocusedBorderColor = Color(android.graphics.Color.parseColor("#ff515257"))
                    ),
                    textStyle = TextStyle.Default.copy(color = Color.White),
                    value = oldPwd, onValueChange = { oldPwd = it },
                    label = { Text(text = stringResource(id = R.string.mainPageChangePwdSource)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next
                    )

                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    shape = RoundedCornerShape(4.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = Color(android.graphics.Color.parseColor("#ff515257")),
                        unfocusedPlaceholderColor = Color.White
                    ),
                    textStyle = TextStyle.Default.copy(color = Color.White),
                    value = newPwd,
                    onValueChange = { newPwd = it },
                    label = { Text(text = stringResource(id = R.string.mainPageChangePwdNew)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Next
                    ),
                    singleLine = true,
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    shape = RoundedCornerShape(4.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedPlaceholderColor = Color.White,
                        unfocusedBorderColor = Color(android.graphics.Color.parseColor("#ff515257"))
                    ),
                    textStyle = TextStyle.Default.copy(color = Color.White),
                    value = confirmPwd,
                    onValueChange = { confirmPwd = it },
                    label = { Text(text = stringResource(id = R.string.mainPageChangePwdConfirm)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    singleLine = true,
                )
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BasicSettingComponent() {

    val context = LocalContext.current
    val mainVm = MainVmLocal.current
    var showBasicSettingWindow by remember { mutableStateOf(false) }

    val myScope = CoroutineScope(Dispatchers.Main);
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    var serverAddr by remember { mutableStateOf<String?>(null) };

    // 地图类型
    var serverType by remember { mutableStateOf<String?>(null) };
    var serverTypeMenuOptn by remember { mutableStateOf(false) }

    // Bootstrap/server-selection address. App-update APIs use the MQTT cloud endpoint.
    val mainServerAddr = context.getString(R.string.service_base_url)

    Box(
    ) {
        IconButton(onClick = { showBasicSettingWindow = true }, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.Settings, stringResource(R.string.MainPageBasicConfig), tint = Color.White)
        }

        if (showBasicSettingWindow) {
            DisposableEffect(Unit) {
                val savedServerType = SharedPreferencesManager.getStringData(ConstantUtil.SPM_BASIC_SERVER_TYPE_KEY)
                if (savedServerType == ConfigConstant.SERVER_TYPE_HK || ConfigConstant.serviceBaseUrl == ConstantUtil.SERVER_ADDR_HK) {
                    serverType = ConfigConstant.SERVER_TYPE_HK
                    serverAddr = ConstantUtil.SERVER_ADDR_HK
                } else {
                    serverType = ConfigConstant.SERVER_TYPE_MAIN
                    serverAddr = mainServerAddr
                }
                onDispose {
                    serverAddr = ""
                }
            }

            AlertDialog(
                modifier = Modifier.pointerInput(Unit) {
                    detectTapGestures {
                        myScope.launch {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                        }

                    }
                },
                shape = RoundedCornerShape(6.dp),
                containerColor = Color(android.graphics.Color.parseColor("#ff1b1c20")),
                onDismissRequest = {
                    showBasicSettingWindow = false
                },
                confirmButton = {
                    Button(
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(
                                android.graphics.Color.parseColor(
                                    "#ff1e79fe"
                                )
                            )
                        ),
                        shape = RoundedCornerShape(4.dp),
                        onClick = {
                            myScope.launch {
                                ConfigConstant.applyServerConfig(
                                    context,
                                    serverType ?: ConfigConstant.SERVER_TYPE_MAIN,
                                    serverAddr
                                )
                                showBasicSettingWindow = false
                                RetrofitClient.updateRetrofit()
                                mainVm.refreshMqttClient()
                                ViewUtil.showToast(
                                    context,
                                    context.getString(R.string.MainPageServerAddrUpdated)
                                )
                            }

                        }) {
                        Text(text = context.getString(R.string.commonConfirm))
                    }
                },
                dismissButton = {
                    OutlinedButton(
                        shape = RoundedCornerShape(4.dp),
                        onClick = {
                            showBasicSettingWindow = false
                        }) {
                        Text(text = context.getString(R.string.commonCancel), color = Color.White)
                    }
                },
                title = {
                    Text(
                        text = context.getString(R.string.MainPageBasicConfig),
                        color = Color.White
                    )
                },
                text = {
                    Column() {


                        ConfigOneColumn(label = "${context.getString(R.string.MainPageServerChoice)}：") {

                            Box(modifier = Modifier.fillMaxWidth(0.8f)) {
                                ExposedDropdownMenuBox(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(
                                            1.dp,
                                            Color(0xff7d7578),
                                            shape = RoundedCornerShape(4.dp)
                                        ),
                                    expanded = serverTypeMenuOptn,
                                    onExpandedChange = { serverTypeMenuOptn = it }) {


                                    BasicTextField(
                                        modifier = Modifier
                                            .menuAnchor()
                                            .fillMaxWidth()
                                            .height(28.dp)
                                            .padding(6.dp)
                                            .align(Alignment.CenterEnd),
                                        readOnly = true,
                                        value = when (serverType) {
                                            ConfigConstant.SERVER_TYPE_HK -> context.getString(R.string.ServerTypeHk)
                                            else -> context.getString(R.string.ServerTypeMain)
                                        }, onValueChange = {},
                                        textStyle = TextStyle.Default.copy(color = Color.White)
                                    )
                                    Icon(
                                        Icons.Filled.ArrowDropDown,
                                        null,
                                        Modifier
                                            .rotate(if (serverTypeMenuOptn) 180f else 0f)
                                            .align(Alignment.CenterEnd),
                                        tint = Color.White
                                    )

                                    MaterialTheme(
                                        colorScheme = lightColorScheme(
                                            surface = Color.Transparent
                                        ),

                                        ) {
                                        ExposedDropdownMenu(
                                            modifier = Modifier
                                                .border(
                                                    1.dp,
                                                    Color.White,
                                                    shape = RoundedCornerShape(4.dp)
                                                )
                                                .background(Color(0xee141414)),
                                            expanded = serverTypeMenuOptn,
                                            onDismissRequest = { serverTypeMenuOptn = false },
                                        ) {
                                            DropdownMenuItem(

                                                colors = MenuDefaults.itemColors().copy(
                                                    textColor = Color(0xffd5d5d5),
                                                ),
                                                text = { Text(context.getString(R.string.ServerTypeMain)) },
                                                onClick = {
                                                    serverType = ConfigConstant.SERVER_TYPE_MAIN
                                                    serverTypeMenuOptn = false
                                                    serverAddr = mainServerAddr
                                                },
                                                contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                                            )
                                            DropdownMenuItem(
                                                colors = MenuDefaults.itemColors().copy(
                                                    textColor = Color(0xffd5d5d5),
                                                ),
                                                text = { Text(context.getString(R.string.ServerTypeHk)) },
                                                onClick = {
                                                    serverType = ConfigConstant.SERVER_TYPE_HK
                                                    serverTypeMenuOptn = false
                                                    serverAddr = ConstantUtil.SERVER_ADDR_HK
                                                },
                                                contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                                            )
                                        }
                                    }


                                }
                            }
                        }
                    }

                }
            )
        }
    }
}
