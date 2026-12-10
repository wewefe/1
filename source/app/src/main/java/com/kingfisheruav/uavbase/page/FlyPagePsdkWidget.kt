package com.kingfisheruav.uavbase.page

import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import com.kingfisheruav.uavbase.repository.MethanePhase
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import com.kingfisheruav.uavbase.models.MethaneFlowRate
import com.kingfisheruav.uavbase.repository.MethaneHealth
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.window.PopupProperties
import androidx.hilt.navigation.compose.hiltViewModel
import com.kingfisheruav.uavbase.BaseInfoVmLocal
import com.kingfisheruav.uavbase.FlyVmLocal
import com.kingfisheruav.uavbase.MainVmLocal
import androidx.compose.ui.text.style.TextOverflow
import com.kingfisheruav.uavbase.PayloadInfoVmLocal
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.models.FlyVm
import com.kingfisheruav.uavbase.models.dto.PayloadDTO
import com.kingfisheruav.uavbase.utils.AppLog
import dji.sdk.keyvalue.key.CameraKey
import dji.sdk.keyvalue.key.GimbalKey
import dji.sdk.keyvalue.key.KeyTools
import dji.sdk.keyvalue.value.camera.LaserMeasureInformation
import dji.sdk.keyvalue.value.camera.LaserMeasureState
import dji.sdk.keyvalue.value.common.Attitude
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.sdk.keyvalue.value.gimbal.GimbalResetType
import dji.sdk.keyvalue.value.payload.WidgetType
import dji.sdk.keyvalue.value.product.ProductType
import dji.sdk.keyvalue.value.remotecontroller.RemoteControllerType
import dji.v5.common.callback.CommonCallbacks
import dji.v5.common.callback.CommonCallbacks.CompletionCallback
import dji.v5.common.callback.CommonCallbacks.KeyListener
import dji.v5.common.error.IDJIError
import dji.v5.manager.KeyManager
import dji.v5.manager.aircraft.payload.PayloadCenter
import dji.v5.manager.aircraft.payload.PayloadIndexType
import dji.v5.ux.core.util.ViewUtil
import dji.v5.ux.util.SharedPreferencesManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.ceil

@Composable
internal fun PsdkButton() {
    val payloadVm = PayloadInfoVmLocal.current
    val mainVm = MainVmLocal.current
    val baseInfoVm = BaseInfoVmLocal.current

    val flyVm = FlyVmLocal.current

    // 当前psdk current配置
    val psdkCurrentType by payloadVm.psdkCurrentType.observeAsState()
    // 当前psdk payloadInfo
    val currentPayload by payloadVm.currentPayload.observeAsState()

    // 负载列表
    val ch4Payload = baseInfoVm.ch4Payload.value ?: return
    val popupType by payloadVm.popupType.observeAsState()

    // 当前主视角负载设备
    var currentMainPayload by remember { mutableStateOf<PayloadDTO?>(null)}

    // 主云台的角度数据
    val mainGimbalAttitude = remember {mutableStateMapOf<String, Double>()}

    val primaryComponentIndexType by flyVm.primaryComponentIndexType.observeAsState(
        initial = ComponentIndexType.FPV
    );

//    DisposableEffect(Unit) {
//        // 订阅负载组件的widget信息
//        for (payloadMapOne in payloadMap.values) {
//            // 监听widget
//            PayloadCenter.getInstance().payloadManager.get(payloadMapOne.payloadIndexType)?.let{
//                it.addPayloadWidgetInfoListener { payloadWidgetInfo ->
//                    // 获得负载对应的组件，展示三方组件时使用；
//                    payloadVm.setPayloadWidgetInfoMap(payloadMapOne.payloadIndexType, payloadWidgetInfo)
//                }
//            }
//        }
//
//        onDispose {
//            for (payloadMapOne in payloadMap.values) {
//                // 监听widget
//                PayloadCenter.getInstance().payloadManager.get(payloadMapOne.payloadIndexType)?.let{
//                    it.clearAllPayloadWidgetInfoListener()
//                }
//            }
//        }
//    }

    LaunchedEffect(ch4Payload) {
        val bound = payloadVm.floatingWindowPayloadIndex.value
        if (bound == null || bound == ch4Payload.payloadIndexType) {
            payloadVm.setFloatingWindowWidgetTitle(ch4Payload.productName ?: "")
        }
    }

    LaunchedEffect(primaryComponentIndexType) {
        currentMainPayload = baseInfoVm.payloadMap.get(primaryComponentIndexType)
    }

    // 主云台角度变更
    LaunchedEffect(mainGimbalAttitude.toMap()) {

//        AppLog.i("mainGimbal", "mainGimbal ${mainGimbalAttitude.toMap()}")
        var pitch = mainGimbalAttitude.get("pitch");
        var yaw = mainGimbalAttitude.get("relativeYaw");
        var roll = mainGimbalAttitude.get("roll");
        var distance = mainGimbalAttitude.get("distance")

        // 是否修正角度
        val correctState = SharedPreferencesManager.getBooleanData("methane_correction_state", false)
        val correctAutoState = SharedPreferencesManager.getBooleanData("methane_correction_auto_state", false)

        // 读取修正度数
        val yawCorrection = SharedPreferencesManager.getStringData("methane_correction_yaw")?.toDoubleOrNull()

        val pitchCorrection = SharedPreferencesManager.getStringData("methane_correction_pitch")?.toDoubleOrNull()

//        AppLog.i("gimbalAdjust", "source gimbalNow pitch $pitch yaw $yaw roll $roll")

        if (pitch != null && yaw != null && roll != null && correctState) {
            if (correctState) {
                if (correctAutoState) {
                    //根据距离自动调节
                    yaw = computeDistanceYaw(yaw,pitch, distance?: 0.0)
                    pitch = computeDistancePitch(yaw,pitch, distance ?: 0.0)
                } else {
                    if (yawCorrection != null) {
                        yaw = yaw + yawCorrection
                    }
                    if (pitchCorrection != null) {
                        pitch = pitch + pitchCorrection
                    }
                }
            }
            payloadVm.rotateByAngle(ch4Payload.componentIndexType, pitch
                , yaw, roll)
        }


    }

    DisposableEffect(currentMainPayload, ch4Payload) {
        if (currentMainPayload != null) {
            // 监听负载的最大俯仰角度、旋转角度等
            KeyManager.getInstance().listen(KeyTools.createKey(GimbalKey.KeyGimbalAttitude, currentMainPayload?.componentIndexType!!),
                this
            ) { p0, p1 ->
                if (p1 != null) {
                    mainGimbalAttitude.putAll(mapOf("pitch" to p1.pitch, "roll" to p1.roll, "yaw" to p1.yaw))
                }
            }
            KeyManager.getInstance().listen(KeyTools.createKey(GimbalKey.KeyYawRelativeToAircraftHeading, currentMainPayload?.componentIndexType!!),
                this
            ) { p0, p1 ->
                if (p1 != null) {
                    mainGimbalAttitude.put("relativeYaw",p1)
                }
            }
            if (mainVm.checkIsH20(currentMainPayload!!)) {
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
                                                mainGimbalAttitude.put("distance", p1.distance)

                                            } else {
                                                mainGimbalAttitude.put("distance", 0.0)

                                            }
                                        }
                                    })
                            }

                            override fun onFailure(p0: IDJIError) {
                                AppLog.e("KeyLaserMeasureEnabled setValue true", "set failure $p0")
                            }

                        })
                } else {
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
                                    mainGimbalAttitude.put("distance", p1.distance)

                                } else {
                                    mainGimbalAttitude.put("distance", 0.0)

                                }
                            }
                        })
                }
            }
        }

        onDispose {
            KeyManager.getInstance().cancelListen(this)
        }
    }
    val port = ch4Payload.payloadIndexType
    val selected = psdkCurrentType == port && currentPayload != null
    Box {
        FlightToolButton("PSDK", R.drawable.flight_ic_psdk, active = selected) {
            if (selected) {
                payloadVm.setPsdkCurrentType(null)
                payloadVm.setCurrentPayload(null)
            } else {
                PayloadCenter.getInstance().payloadManager.get(port)
                    ?.pullWidgetInfoFromPayload(object : CompletionCallback {
                        override fun onFailure(p0: IDJIError) {
                            AppLog.i("pullWidgetInfoFromPayload", "pullWidgetInfoFromPayload failure")
                        }

                        override fun onSuccess() {
                            AppLog.i("pullWidgetInfoFromPayload", "pullWidgetInfoFromPayload success")
                        }
                    })
                payloadVm.setPsdkCurrentType(port)
                payloadVm.setCurrentPayload(ch4Payload)
            }
        }
        if (psdkCurrentType != null && currentPayload != null) {
            payloadWidget(psdkCurrentType!!, currentPayload!!)
        }
        if (popupType != null) payloadPopupWindow()
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun payloadPopupWindow() {
    val payloadVm = PayloadInfoVmLocal.current
    val popupType by payloadVm.popupType.observeAsState()
    // 当前psdk current配置
    val psdkCurrentType by payloadVm.psdkCurrentType.observeAsState()
    val popupWindowPayloadWidget by payloadVm.popupWindowPayloadWidget.observeAsState()
    val context = LocalContext.current

    // 当前点击的方向按钮
    var gimbalControlType by remember { mutableStateOf<String?>(null) }

    // 当前俯仰角度
    var gimbalPitchAngle by remember { mutableStateOf(0f) }

    // 当前psdk payloadInfo
    val currentPayload by payloadVm.currentPayload.observeAsState()

    // 组件值
    val widgetValueMap = payloadVm.widgetValueMap
//    // 当前Range类型的值 响应对象
//    var rangeCurrentValue by remember { mutableStateOf(0) }

    // 执行任务（用于延迟执行）
    var job:Job? = null

    val scope = rememberCoroutineScope()

    var sliderIsBusy by remember { mutableStateOf(false)}

//    LaunchedEffect(popupWindowPayloadWidget) {
//        // 组件变化后修改当前值
//        if (popupWindowPayloadWidget?.widgetType == WidgetType.RANGE) {
//            popupWindowPayloadWidget?.widgetValue?.let{
//                rangeCurrentValue = it
//            }
//        } else {
//            rangeCurrentValue = 0
//        }
//
//    }

    LaunchedEffect(widgetValueMap.getOrDefault(popupWindowPayloadWidget?.widgetIndex.toString(), null)) {
        if (sliderIsBusy) {
            sliderIsBusy = false
        }
    }

    LaunchedEffect(gimbalControlType) {
        if (gimbalControlType != null) {
            while (gimbalControlType != null) {
//                payloadVm.psdkGimbalControlAngle(gimbalControlType!!, currentPayload?.componentIndexType)
                payloadVm.psdkGimbalControl(gimbalControlType!!, currentPayload?.componentIndexType)
                delay(200)
            }
        }


    }

    DisposableEffect(Unit) {
        // 监听当前负载俯仰的角度
        if (currentPayload != null) {
            // 监听负载的最大俯仰角度、旋转角度等
            KeyManager.getInstance().listen(KeyTools.createKey(GimbalKey.KeyGimbalAttitude, currentPayload?.componentIndexType!!), this, object: KeyListener<Attitude> {
                override fun onValueChange(p0: Attitude?, p1: Attitude?) {
                    if (p1 != null) {
                        gimbalPitchAngle = ceil(p1.pitch?.toFloat() ?: 0f)
                    }
                }
            })
        }

        onDispose {
            // 释放负载俯仰角度的监听
            if (currentPayload != null) {
                KeyManager.getInstance()
                    .cancelListen(KeyTools.createKey(GimbalKey.KeyGimbalAttitude, currentPayload?.componentIndexType!!), this)
            }

            sliderIsBusy = false
        }
    }

    if (popupType == "gimbal") {
        // 云台控制
        Popup(
            offset = IntOffset(-860, -520),
            onDismissRequest = {
                payloadVm.setPopupType(null)
                payloadVm.setPopupWindowPayloadWidget(null)
            },
            properties = PopupProperties(
                focusable = true
            ),
        ) {
            Column(
                modifier =
                Modifier
                    .width(220.dp)
                    .height(250.dp)
                    .graphicsLayer {
                        clip = true
                        shape = RoundedCornerShape(corner = CornerSize(6.dp))
                    },
            ) {
                Row(modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(Color(android.graphics.Color.parseColor("#ef151515")))) {
                    Column(modifier = Modifier
                        .fillMaxHeight()
                        .width(38.dp)) {
                        Box(modifier = Modifier
                            .fillMaxWidth()
                            .height(20.dp)
                            .offset(y = 28.dp)) {
                            Text("${gimbalPitchAngle.toInt()}°", color = Color.White, fontSize = 12.sp, modifier = Modifier.align(Alignment.BottomCenter))
                        }
                        Box(modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()) {

                            Slider(
                                value = gimbalPitchAngle,
                                onValueChange = {},
                                valueRange = -115f..115f,
                                colors = SliderDefaults.colors(
                                    thumbColor = Color.Yellow,
                                    activeTrackColor = Color(android.graphics.Color.parseColor("#ff383838")),
                                    inactiveTrackColor = Color(android.graphics.Color.parseColor("#ff383838")),
                                ),
                                thumb = {
                                        Image(painter = painterResource(id = R.drawable.fpv_hsi_pitch_guide_gimbal_1),
                                            contentDescription = null,modifier = Modifier
                                                .size(12.dp, 7.dp)
                                                .rotate(90f))
//                                                .offset(x = 4.dp, y = (-4).dp))
                                },
                                modifier = Modifier
                                    .height(36.dp)
                                    .requiredWidth(140.dp)
                                    .align(Alignment.CenterEnd)
                                    .graphicsLayer {
                                        rotationZ = 270f
                                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                                    })

                            Canvas(modifier = Modifier
                                .height(140.dp)
                                .align(Alignment.Center)) {
                                val height = size.height
                                val startY = height / 2+10
                                val interval = height / 10

                                drawLine(
                                    color = Color.White.copy(alpha = 0.4f),
                                    start = Offset(-4f, startY),
                                    end = Offset(14f, startY),
                                    strokeWidth = 4f,
                                )

                                drawLine(
                                    color = Color.White.copy(alpha = 0.4f),
                                    start = Offset(-4f, startY-interval),
                                    end = Offset(6f, startY-interval),
                                    strokeWidth = 4f,
                                )

                                drawLine(
                                    color = Color.White.copy(alpha = 0.4f),
                                    start = Offset(-4f, startY+interval*1.8f-3),
                                    end = Offset(6f, startY+interval*1.8f-3),
                                    strokeWidth = 4f,
                                )

                                drawLine(
                                    color = Color.White.copy(alpha = 0.4f),
                                    start = Offset(-4f, startY+interval*3.5f-5),
                                    end = Offset(6f, startY+interval*3.5f-5),
                                    strokeWidth = 4f,
                                )
                            }
                        }


                    }
                    Box(modifier = Modifier.weight(1f)) {
                        Box(modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp)) {
                            Image(painter = painterResource(id = R.drawable.psdk_yuntai_control_panel_bg),
                                contentDescription = null,modifier = Modifier
                                    .fillMaxSize()
                                    .align(Alignment.Center))

                            Image(painter = painterResource(id = if(gimbalControlType == "up") R.drawable.psdk_yuntai_control_up_active else R.drawable.psdk_yuntai_control_up),
                                contentDescription = null,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .offset(y = 20.dp)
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
                                    .offset(y = (-20).dp)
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
                                    .offset(x = 20.dp)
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
                                    .offset(x = (-20).dp)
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
                }
                Spacer(modifier = Modifier.height(1.dp))
                Row(modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .background(Color(android.graphics.Color.parseColor("#ef151515"))),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                    IconButton(onClick = {
                        payloadVm.resetGimbal(GimbalResetType.PITCH_YAW, currentPayload?.componentIndexType)
                        // 消息提醒
                        ViewUtil.showToast(
                            context,
                            context.getString(R.string.pPayloadGimbalBackCenter),
                            Toast.LENGTH_SHORT
                        )
                    }) {
                        Image(painter = painterResource(id = R.drawable.ic_actionbar_menu_gimbal_middle_normal_24), contentDescription = null)
                    }

                    IconButton(onClick = {
                        payloadVm.resetGimbal(GimbalResetType.PITCH_UP_OR_DOWN_WITH_YAW_CENTER,currentPayload?.componentIndexType)
                        // 消息提醒
                        ViewUtil.showToast(
                            context,
                            context.getString(R.string.pPayloadGimbalDown),
                            Toast.LENGTH_SHORT
                        )
                    }) {
                        Image(painter = painterResource(id = R.drawable.ic_actionbar_menu_gimbal_middledown_normal_24), contentDescription = null)
                    }
                    IconButton(onClick = {
                        payloadVm.resetGimbal(GimbalResetType.ONLY_YAW,currentPayload?.componentIndexType)
                        // 消息提醒
                        ViewUtil.showToast(
                            context,
                            context.getString(R.string.pPayloadGimbalYawCenter),
                            Toast.LENGTH_SHORT
                        )
                    }) {
                        Image(painter = painterResource(id = R.drawable.ic_actionbar_menu_gimbal_specialmiddle_normal_24), contentDescription = null)
                    }
                    IconButton(onClick = {
                        payloadVm.resetGimbal(GimbalResetType.PITCH_UP_OR_DOWN,currentPayload?.componentIndexType)
                        // 消息提醒
                        ViewUtil.showToast(
                            context,
                            context.getString(R.string.pPayloadGimbalPitchDown),
                            Toast.LENGTH_SHORT
                        )
                    }) {
                        Image(painter = painterResource(id = R.drawable.ic_actionbar_menu_gimbal_down_normal_24), contentDescription = null)
                    }
                }

            }

        }
    } else {
        // 其他组件控制
        if (popupWindowPayloadWidget?.widgetType == WidgetType.RANGE) {
            // 云台控制
            Popup(
                offset = IntOffset(-400, -520),
                onDismissRequest = {
                    payloadVm.setPopupType(null)
                    payloadVm.setPopupWindowPayloadWidget(null)
                },
                properties = PopupProperties(
                    focusable = true
                ),
            ) {
                Column(modifier = Modifier
                    .width(36.dp)
                    .height(260.dp)
                    .graphicsLayer {
                        clip = true
                        shape = RoundedCornerShape(corner = CornerSize(6.dp))
                    }

                ) {
                    Box(modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .background(Color(android.graphics.Color.parseColor("#ef151515")))
                    ) {
                        IconButton(onClick = {
                            var currentValue = widgetValueMap.getOrDefault(popupWindowPayloadWidget?.widgetIndex.toString(),"0").toInt()
                            currentValue+=1
                            if (currentValue > 100) {
                                currentValue = 100
                            } else if (currentValue < 1) {
                                currentValue = 1
                            }
                            widgetValueMap.put(popupWindowPayloadWidget?.widgetIndex.toString(), currentValue.toString())
                            job?.cancel()
                            job = scope.launch(Dispatchers.IO) {
                                delay(500)
                                popupWindowPayloadWidget?.let{
                                    payloadVm.setPayloadWidgetValue(it, currentValue)
                                }
                            }

                        }) {
                            Image(painter = painterResource(id = R.drawable.ic_icon_add), contentDescription = null)
                        }
                    }
                    Spacer(modifier = Modifier.height(1.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .background(Color(android.graphics.Color.parseColor("#ef151515")))
                        ,
                    ) {
                        Slider(
                            onValueChangeFinished = {
                                val setValue = widgetValueMap.getOrDefault(popupWindowPayloadWidget?.widgetIndex
                                    .toString(), "0")
                                    .toInt()
                                popupWindowPayloadWidget?.let{
                                    payloadVm.setPayloadWidgetValue(it, setValue)
                                }
//                                job?.cancel()
//                                job = scope.launch(Dispatchers.IO) {
//                                    delay(1000)
//                                    withContext(Dispatchers.Main) {
//                                        sliderIsBusy = true
//                                    }
//                                    popupWindowPayloadWidget?.let{
//                                        payloadVm.setPayloadWidgetValue(it, setValue)
//                                    }
//
//                                    scope.launch(Dispatchers.IO) {
//                                        delay(3000L)
//                                        scope.launch(Dispatchers.Main) {
//                                            sliderIsBusy = false
//                                        }
//                                    }
//
//
//                                }
                            },
                            value = widgetValueMap.getOrDefault(popupWindowPayloadWidget?.widgetIndex.toString(),"0").toFloat(),
                            onValueChange = {sliderValue ->

                                widgetValueMap.put(popupWindowPayloadWidget?.widgetIndex.toString(), sliderValue.toInt().toString())

                            },

                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = Color.White,
                                inactiveTrackColor = Color(android.graphics.Color.parseColor("#ff2f2f2f")),
                            ),
                            valueRange = 1f..100f,
                            modifier = Modifier
                                .height(36.dp)
                                .requiredWidth(180.dp)
                                .align(Alignment.CenterStart)
                                .graphicsLayer {
                                    rotationZ = 270f
                                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                                }
                        )
                    }
                    Spacer(modifier = Modifier.height(1.dp))
                    Box(modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .background(Color(android.graphics.Color.parseColor("#ef151515")))
                    ) {
                        IconButton(onClick = {
                            var currentValue = widgetValueMap.getOrDefault(popupWindowPayloadWidget?.widgetIndex.toString(),"0").toInt()
                            currentValue-=1
                            if (currentValue > 100) {
                                currentValue = 100
                            } else if (currentValue < 1) {
                                currentValue = 1
                            }
                            widgetValueMap.put(popupWindowPayloadWidget?.widgetIndex.toString(), currentValue.toString())
                            job?.cancel()
                            job = scope.launch(Dispatchers.IO) {
                                delay(500)
                                popupWindowPayloadWidget?.let{
                                    payloadVm.setPayloadWidgetValue(it, currentValue)
                                }
                            }
                        }) {
                            Image(painter = painterResource(id = R.drawable.ic_icon_sub), contentDescription = null)
                        }
                    }
                }
            }
        }
    }
}

/**
 * 转换psdk名称语言
 */
fun tranctPsdkName(itemName:String):String {
    return itemName;
//    if (locale?.language == Locale.SIMPLIFIED_CHINESE.language) {
//        // 英文
//        return when(itemName) {
//            "BL-CH4" -> "甲烷检测仪"
//
//            else -> itemName
//        }
//    } else {
//        // 英文
//        return when(itemName) {
//            "甲烷检测仪" -> "BL-CH4"
//
//            else -> itemName
//        }
//    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun payloadWidget(psdkCurrentType: PayloadIndexType, currentPayload: PayloadDTO) {
    val payloadVm = PayloadInfoVmLocal.current

    val mainVm = MainVmLocal.current

    val baseVm = BaseInfoVmLocal.current

    // 按钮最后click时间
    var lastClickTime by remember { mutableStateOf(0L) }

    // 组件值
    val widgetValueMap = payloadVm.widgetValueMap

    val systemLanguage by mainVm.systemLanguage.observeAsState()
    // 是否有psdk配置
    val payloadWidgetInfo by payloadVm.payloadWidgetInfo.observeAsState()

    if (payloadWidgetInfo == null) {
        return
    }
    // 是否显示浮窗
    val showFloatingWindow by payloadVm.showFloatingWindow.observeAsState(false)
    // 当前psdk current配置
    // 当前显示的负载浮窗widget
    val payloadMainWidgetList by payloadVm.payloadMainWidgetList.observeAsState()

    val popupType by payloadVm.popupType.observeAsState()

    val popupWindowPayloadWidget by payloadVm.popupWindowPayloadWidget.observeAsState()

    val productType by baseVm.productType
    val rcType  by baseVm.rcType
    var showGimbalCtrl by remember { mutableStateOf(true) }

//    // 用于执行频率控制
//    var lastMainWidgetReceiveTime by remember {mutableStateOf(0L)}
//    var lastMainWidgetExecTime by remember {mutableStateOf(0L)}
//    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(productType, rcType) {
        if (rcType == RemoteControllerType.DJI_RC_PLUS_2 || rcType == RemoteControllerType.DJI_RC_PRO) {
            if (productType == ProductType.UNKNOWN || productType == ProductType.DJI_MAVIC_3_ENTERPRISE_SERIES
                || productType == ProductType.DJI_MATRICE_4D_SERIES || productType == ProductType.DJI_MATRICE_4_SERIES
                || productType == ProductType.NOT_SUPPORTED_10
            ) {
                showGimbalCtrl = false
            } else {
                showGimbalCtrl = true
            }
        } else {
            showGimbalCtrl = true;
        }
    }

    LaunchedEffect(payloadMainWidgetList) {
//        // 定义接收时间
//        lastMainWidgetReceiveTime = System.currentTimeMillis()
//        coroutineScope.launch(Dispatchers.IO) {
//            delay(1000L)
//            // 如果延迟1秒后，判断当前时间和lastMainWidgetReceiveTime相差没有超过1秒，则认为收到新数据了，不向下进行
//            val now = System.currentTimeMillis()
//            if (now - lastMainWidgetExecTime < 10000L && now - lastMainWidgetReceiveTime < 1000L) {
//                return@launch
//            }
//            coroutineScope.launch(Dispatchers.Main) {
//                lastMainWidgetExecTime = now
                AppLog.d("FlyPagePsdkWidget", "receivepayloadMainWidgetList $payloadMainWidgetList")
                // 执行数据变更
                payloadMainWidgetList?.forEach {
                    if (it.widgetType == WidgetType.RANGE && it.widgetValue == 0) {
                            return@forEach
                    }
                    widgetValueMap.put(it.widgetIndex.toString(), it.widgetValue.toString())
                }
//            }
//        }

    }

    Popup(
        offset = IntOffset(-300, -520),
        properties = PopupProperties(
            focusable = false
        ),
//                onDismissRequest = {
//                    payloadInfoVm.setShowCh4Info(false)
//                }
    ) {
        Column(
            modifier = Modifier
                .width(80.dp)
                .graphicsLayer {
                    clip = true
                    shape = RoundedCornerShape(corner = CornerSize(6.dp))
                },

            verticalArrangement = Arrangement.Bottom
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .background(Color(android.graphics.Color.parseColor("#fe2f2f2f")))
                    .padding(4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    currentPayload.productName, color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee()
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .verticalScroll(rememberScrollState()),

                ) {
                Column(
                    modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(Color(android.graphics.Color.parseColor("#ef151515")))
                        .padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (payloadWidgetInfo?.floatingWindowWidget?.isEnabled == true) {
                        IconButton(onClick = {
                            if (!showFloatingWindow) {
                                payloadVm.setFloatingWindowPayloadIndex(psdkCurrentType)
                                payloadVm.setFloatingWindowWidgetMsg(payloadWidgetInfo?.floatingWindowWidget?.hintMessage)
//                                if (currentPayload.componentIndexType == baseVm.ch4Payload.value?.componentIndexType) {
//                                    baseVm.ch4Payload.value?.productName?.let{
//                                        payloadVm.setFloatingWindowWidgetTitleKey(it)
//                                    } ?: payloadVm.setFloatingWindowWidgetTitleKey(currentPayload.componentIndexType.name)
//                                }
                                payloadVm.setFloatingWindowWidgetTitle(currentPayload.productName)

//                                if (currentPayload.productName.contains("甲烷") || currentPayload.productName.contains("CH4")) {
//                                    payloadVm.setFloatingWindowWidgetTitleKey(R.string.mainPageProductNameCh4)
//                                }
//                                payloadVm.setFloatingWindowWidgetTitle(tranctPsdkName(currentPayload.productName,systemLanguage))
                            } else {
                                payloadVm.setFloatingWindowPayloadIndex(null)
                                payloadVm.setFloatingWindowWidgetMsg(null)
                                payloadVm.setFloatingWindowWidgetTitle(null)

                            }
                            payloadVm.setShowFloatingWindow(!showFloatingWindow)
                        }) {
                            Image(
                                painter = painterResource(
                                    id =
                                    if (showFloatingWindow) {
                                        R.drawable.psdk_panel_highlight
                                    } else {
                                        R.drawable.psdk_panel_normal
                                    }
                                ),
                                contentDescription = "floating信息",
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                    if (showGimbalCtrl) {
                        Spacer(modifier = Modifier.height(6.dp))
                        IconButton(onClick = {
                            // 调整云台
                            if (popupType == "gimbal") {
                                payloadVm.setPopupType(null)
                                payloadVm.setPopupWindowPayloadWidget(null)
                            } else {
                                payloadVm.setPopupType("gimbal")
                                payloadVm.setPopupWindowPayloadWidget(null)
                            }

                        }) {
                            Image(
                                painter = painterResource(
                                    id =
                                        if (popupType == "gimbal") R.drawable.psdk_yuntai_control_highlight else R.drawable.psdk_yuntai_control_normal
                                ),
                                contentDescription = "gimbal调整", modifier = Modifier.size(30.dp)
                            )
                        }
                    }


                    payloadMainWidgetList?.forEach { item ->
                        Spacer(modifier = Modifier.height(6.dp))
                        IconButton(onClick = {
                            // 一秒内禁止重复点击
                            val now = System.currentTimeMillis()
                            if (now - lastClickTime < 500) { // 1 秒
                                return@IconButton
                            }
                            lastClickTime = now
                            if (popupType == "custom" && popupWindowPayloadWidget?.widgetIndex == item.widgetIndex) {
                                payloadVm.setPopupType(null)
                                payloadVm.setPopupWindowPayloadWidget(null)
//                                payloadVm.payloadButtonClick(item, false)
                            } else {
                                payloadVm.setPopupType("custom")
                                payloadVm.setPopupWindowPayloadWidget(item)
//                                payloadVm.payloadButtonClick(item, true)
                            }
                            if (item.widgetType == WidgetType.SWITCH) {
                                widgetValueMap[item.widgetIndex.toString()] = if(item.widgetValue == 1) "0" else "1"
                            }
                            payloadVm.payloadButtonClick(item, item.widgetValue != 1)

                        },modifier = Modifier.size(50.dp)) {
//                            val bitmap =
//                                if (popupType == "custom" && popupWindowPayloadWidget?.widgetIndex == item.widgetIndex) {
//                                    BitmapFactory.decodeFile(item.iconFilePath.selectedIconPath)
//                                } else {
//                                    BitmapFactory.decodeFile(item.iconFilePath.unSelectedIconPath)
//                                }
                            val widgetValue = widgetValueMap[item.widgetIndex.toString()]?.toIntOrNull()

                            AppLog.i("payloadWidgetInfo", "widgetIndex   ${item.widgetIndex} widgetValue: $widgetValue")
                            val bitmap = if (widgetValue == 1) {
                                BitmapFactory.decodeFile(item.iconFilePath.selectedIconPath)
                            } else {
                                BitmapFactory.decodeFile(item.iconFilePath.unSelectedIconPath)
                            }
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = item.widgetName,
                                modifier = Modifier.size(30.dp)
                            )
                            if (item.widgetType == WidgetType.RANGE) {

                                Text("${widgetValueMap.getOrDefault(item.widgetIndex.toString(), "0").toInt()}", color = Color.White, fontSize = 10.sp,
                                    modifier = Modifier.offset(y = 20.dp))
                            }
                        }

                    }
                }
            }


        }

    }
}

@Composable
internal fun floatingWindowBox(dragHandle: Modifier, methanePort: PayloadIndexType?, sections: MethaneWindowSections) {
    val payloadVm = PayloadInfoVmLocal.current
    val mainVm = MainVmLocal.current
    val baseInfoVM = BaseInfoVmLocal.current

    val systemLanguage by mainVm.systemLanguage.observeAsState()
    val payloadWithCh4 by baseInfoVM.ch4Payload
    val floatingWindowWidgetTitle by payloadVm.floatingWindowWidgetTitle.observeAsState()

    val scrollState = rememberScrollState()

    LaunchedEffect(payloadWithCh4) {
        // 触发请求
        if (payloadWithCh4 != null) {
            payloadVm.setPsdkCurrentType(payloadWithCh4!!.payloadIndexType)
            PayloadCenter.getInstance().payloadManager.get(payloadWithCh4!!.payloadIndexType)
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

    }

    LaunchedEffect(systemLanguage) {
        payloadVm.setFloatingWindowWidgetTitle(floatingWindowWidgetTitle?.let { tranctPsdkName(it) })
    }


    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .then(dragHandle)
                .padding(horizontal = 6.dp),
        ) {
            Box(
                modifier = Modifier
                    .height(24.dp)
                    .weight(1f), contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    floatingWindowWidgetTitle.orEmpty(),
                    color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }

            Box(modifier = Modifier.size(24.dp)) {
                IconButton(onClick = {
                    payloadVm.setShowFloatingWindow(false)
                    payloadVm.setFloatingWindowPayloadIndex(null)
                    payloadVm.setFloatingWindowWidgetMsg(null)
                    payloadVm.setFloatingWindowWidgetTitle(null)
                }) {
                    Icon(Icons.Default.Close, contentDescription = null, tint = Color.White)
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(4.dp)
                .verticalScroll(scrollState)
        ) {
            if (methanePort == null) {
                val bound by payloadVm.floatingWindowPayloadIndex.observeAsState()
                val message by payloadVm.floatingWindowWidgetMsg.observeAsState()
                val widgets by payloadVm.windowWidgets.collectAsStateWithLifecycle()
                val hint = if (bound != null) widgets[bound]?.floatingWindowWidget?.hintMessage else message?.display(true)
                Text(hint.orEmpty().ifBlank { stringResource(R.string.floatWindowsMsgIsEmpty) },
                    color = Color.White, fontSize = 10.sp, lineHeight = 20.sp)
            } else {
                val live by payloadVm.methaneLiveFrame.collectAsStateWithLifecycle()
                val health by payloadVm.methaneHealth.collectAsStateWithLifecycle()
                val frame = live.takeIf { it.port == methanePort }
                val phase = if (frame != null || live.port == null) health else MethaneHealth(MethanePhase.WAITING_DATA)
                val status = phase.message(LocalContext.current)
                val partial = phase.phase == MethanePhase.WAITING_LIGHT || phase.phase == MethanePhase.WAITING_METHANE
                val current = frame?.takeIf { status.isEmpty() || partial }
                Column(Modifier.fillMaxWidth()) {
                    if (status.isNotEmpty()) Text(status, color = Color.White, fontSize = 10.sp, lineHeight = 16.sp)
                    if (floatingWindowWidgetTitle.equals("BL-CH4 400", ignoreCase = true)) {
                        MethaneReadings(current, phase.phase)
                    } else if (current != null) {
                        val text = payloadVm.methaneReadingText(current.record, current.concentration, current.light)
                        Text(text, color = Color.White, fontSize = 10.sp, lineHeight = 16.sp)
                    }
                    if (sections.rate) key(methanePort, frame?.generation) {
                        val reading = when {
                            phase.phase == MethanePhase.STALE -> MethaneFlowRate.Unavailable.STALE
                            current == null -> MethaneFlowRate.Unavailable.WAITING
                            else -> remember(payloadVm, current.generation) { payloadVm.windowFlowRate(current.generation) }
                                .collectAsStateWithLifecycle(initialValue = MethaneFlowRate.Unavailable.WAITING).value
                        }
                        FlowRateRow(reading)
                    }
                    if (sections.scan || sections.sensitivity) {
                        val connection by payloadVm.windowConnection.collectAsStateWithLifecycle()
                        val snapshot by payloadVm.windowParameters.collectAsStateWithLifecycle()
                        val params = snapshot?.takeIf { it.connection == connection && it.connection.port == methanePort &&
                            it.frameGeneration == frame?.generation && phase.phase != MethanePhase.STALE }
                        MethaneParameterRows(sections, current?.record?.reportedScan ?: params?.scan,
                            params?.angle, params?.speed, params?.sensitivity ?: current?.record?.sl)
                    }
                }
            }
        }

    }
}

fun computeDistanceYaw(yaw:Double,pitch:Double, distance:Double):Double {
    var correctValue = 0.0
    if (distance <= 10) {
        correctValue =  -4.2
    } else if (distance <= 30) {
        correctValue =  -4.7
    } else if (distance <= 50) {
        correctValue =  -2.2
    } else if(distance <= 80) {
        correctValue =  -3.0
    }
    return yaw + correctValue
}

fun computeDistancePitch(yaw:Double, pitch:Double, distance:Double):Double {
    var correctValue = 0.0
    if (distance <= 10) {
        correctValue =  -0.4
    } else if (distance <= 30) {
        correctValue =  -0.3
    } else if (distance <= 50) {
        correctValue =  -0.2
    } else if(distance <= 80){
        correctValue =  -0.1
    }
    return pitch + correctValue
}
