package com.kingfisheruav.uavbase.page

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.utils.AppLog
import dji.sdk.keyvalue.key.FlightControllerKey
import dji.sdk.keyvalue.key.KeyTools
import dji.sdk.keyvalue.value.common.EmptyMsg
import dji.sdk.keyvalue.value.flightcontroller.FlightControlAuthorityChangeReason
import dji.sdk.keyvalue.value.flightcontroller.FlightCoordinateSystem
import dji.sdk.keyvalue.value.flightcontroller.RollPitchControlMode
import dji.sdk.keyvalue.value.flightcontroller.VerticalControlMode
import dji.sdk.keyvalue.value.flightcontroller.VirtualStickFlightControlParam
import dji.sdk.keyvalue.value.flightcontroller.YawControlMode
import dji.v5.common.callback.CommonCallbacks
import dji.v5.common.callback.CommonCallbacks.CompletionCallback
import dji.v5.common.error.IDJIError
import dji.v5.manager.KeyManager
import dji.v5.manager.aircraft.virtualstick.VirtualStickManager
import dji.v5.manager.aircraft.virtualstick.VirtualStickState
import dji.v5.manager.aircraft.virtualstick.VirtualStickStateListener
import kotlinx.coroutines.delay

/**
 * 飞行控制组件
 */
@Composable
fun FlighControlWidget() {
    var controlType by remember { mutableStateOf<String?>(null) }

    var virtualStickListener:VirtualStickStateListener? = null

    var isVirtualEnable by remember { mutableStateOf(false) }

    var isVirtualAdvanceEnable by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        VirtualStickManager.getInstance().enableVirtualStick(object: CompletionCallback{
            override fun onSuccess() {
                AppLog.i("virtualStickCutom", "enableVirtualStick success")
            }

            override fun onFailure(p0: IDJIError) {
                AppLog.i("virtualStickCutom", "enableVirtualStick error $p0")
            }
        })

        VirtualStickManager.getInstance().setVirtualStickAdvancedModeEnabled(true)

        virtualStickListener = object:VirtualStickStateListener{
            override fun onVirtualStickStateUpdate(stickState: VirtualStickState) {
                AppLog.i("virtualStickCutom", "onVirtualStickStateUpdate ${stickState.isVirtualStickEnable} ${stickState.isVirtualStickAdvancedModeEnabled}")

                isVirtualEnable = stickState.isVirtualStickEnable
                isVirtualAdvanceEnable = stickState.isVirtualStickAdvancedModeEnabled
            }

            override fun onChangeReasonUpdate(reason: FlightControlAuthorityChangeReason) {
                AppLog.i("virtualStickCutom", "onChangeReasonUpdate $reason")
            }
        }
        VirtualStickManager.getInstance().setVirtualStickStateListener(virtualStickListener)
        onDispose {
            VirtualStickManager.getInstance().removeVirtualStickStateListener(virtualStickListener)

            VirtualStickManager.getInstance().disableVirtualStick(object: CompletionCallback{
                override fun onSuccess() {
                    AppLog.i("virtualStickCutom", "disableVirtualStick success")
                }

                override fun onFailure(p0: IDJIError) {
                    AppLog.i("virtualStickCutom", "disableVirtualStick error $p0")
                }
            })
//            VirtualStickManager.getInstance().setVirtualStickAdvancedModeEnabled(false)
        }
    }

    LaunchedEffect(controlType) {
        if (controlType != null) {
            while (controlType != null) {
//                payloadVm.psdkGimbalControlAngle(gimbalControlType!!, currentPayload?.componentIndexType)
                handleFLightControl(controlType)
                delay(200)
            }
        }
    }

    Row(modifier = Modifier
        .zIndex(10f)
        .offset(y = 160.dp)
        .fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween){
        Box(modifier = Modifier.size(100.dp)
            .background(
                shape = RoundedCornerShape(4.dp),
                color = Color(android.graphics.Color.parseColor("#ff2d2d2d"))
            )
            .clip(
                RoundedCornerShape(4.dp)
            )) {
            Image(painter = painterResource(id = R.drawable.activate_control_mode_throttle_rudder),
                contentDescription = "起飞转向控制")

            Box(modifier = Modifier
                .size(30.dp)
                .align(Alignment.TopCenter)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onLongPress = {
                            controlType = "up"
                        },
                        onPress = {
                            controlType = "up"
                            if (this.tryAwaitRelease()) {
                                controlType = null
                            }
                        }
                    )
                }) {}

            Box(modifier = Modifier
                .size(30.dp)
                .align(Alignment.BottomCenter)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onLongPress = {
                            controlType = "down"
                        },
                        onPress = {
                            controlType = "down"
                            if (this.tryAwaitRelease()) {
                                controlType = null
                            }
                        }
                    )
                }) {}

            Box(modifier = Modifier
                .size(30.dp)
                .align(Alignment.CenterStart)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onLongPress = {
                            controlType = "turnLeft"
                        },
                        onPress = {
                            controlType = "turnLeft"
                            if (this.tryAwaitRelease()) {
                                controlType = null
                            }
                        }
                    )
                }) {}

            Box(modifier = Modifier
                .size(30.dp)
                .align(Alignment.CenterEnd)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onLongPress = {
                            controlType = "turnRight"
                        },
                        onPress = {
                            controlType = "turnRight"
                            if (this.tryAwaitRelease()) {
                                controlType = null
                            }
                        }
                    )
                }) {}
        }

        Box(modifier = Modifier.size(100.dp)
            .background(
                shape = RoundedCornerShape(4.dp),
                color = Color(android.graphics.Color.parseColor("#ff2d2d2d"))
            )
            .clip(
                RoundedCornerShape(4.dp)
            )) {
            Image(painter = painterResource(id = R.drawable.activate_control_mode_elevator_aileron),
                contentDescription = "前进后退控制")
            Box(modifier = Modifier
                .size(30.dp)
                .align(Alignment.TopCenter)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onLongPress = {
                            controlType = "forward"
                        },
                        onPress = {
                            controlType = "forward"
                            if (this.tryAwaitRelease()) {
                                controlType = null
                            }
                        }
                    )
                }) {}

            Box(modifier = Modifier
                .size(30.dp)
                .align(Alignment.BottomCenter)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onLongPress = {
                            controlType = "backup"
                        },
                        onPress = {
                            controlType = "backup"
                            if (this.tryAwaitRelease()) {
                                controlType = null
                            }
                        }
                    )
                }) {}

            Box(modifier = Modifier
                .size(30.dp)
                .align(Alignment.CenterStart)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onLongPress = {
                            controlType = "left"
                        },
                        onPress = {
                            controlType = "left"
                            if (this.tryAwaitRelease()) {
                                controlType = null
                            }
                        }
                    )
                }) {}

            Box(modifier = Modifier
                .size(30.dp)
                .align(Alignment.CenterEnd)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onLongPress = {
                            controlType = "right"
                        },
                        onPress = {
                            controlType = "right"
                            if (this.tryAwaitRelease()) {
                                controlType = null
                            }
                        }
                    )
                }) {}
        }
    }
}

/**
 * 处理飞行命令
 */
fun  handleFLightControl(control:String?) {
    when(control) {
        "up" -> handleFlightUp()
        "down" -> handleFlightDown()
        "turnLeft" -> handleFlightLeft()
        "turnRight" -> handleFlightRight()
        "forward" -> handleFlightForward()
        "backup" -> handleFlightBackup()
        "left" -> handleFlightToLeft()
        "right" -> handleFlightToRight()
        else -> {}
    }
}
fun handleFlightForward() {
    // 如果左转
    var controlParam = VirtualStickFlightControlParam()
    controlParam.rollPitchCoordinateSystem = FlightCoordinateSystem.BODY
    controlParam.rollPitchControlMode = RollPitchControlMode.VELOCITY
    controlParam.roll = 10.0
    controlParam.pitch = 0.0
    controlParam.verticalControlMode = VerticalControlMode.VELOCITY
    controlParam.verticalThrottle = 0.0
    controlParam.yawControlMode = YawControlMode.ANGULAR_VELOCITY
    controlParam.yaw = 0.0
    VirtualStickManager.getInstance().sendVirtualStickAdvancedParam(
        controlParam
    )
}
fun handleFlightBackup() {
    // 如果左转
    var controlParam = VirtualStickFlightControlParam()
    controlParam.rollPitchCoordinateSystem = FlightCoordinateSystem.BODY
    controlParam.rollPitchControlMode = RollPitchControlMode.VELOCITY
    controlParam.roll = -10.0
    controlParam.pitch = 0.0
    controlParam.verticalControlMode = VerticalControlMode.VELOCITY
    controlParam.verticalThrottle = 0.0
    controlParam.yawControlMode = YawControlMode.ANGULAR_VELOCITY
    controlParam.yaw = 0.0
    VirtualStickManager.getInstance().sendVirtualStickAdvancedParam(
        controlParam
    )
}
fun handleFlightToLeft() {
    // 如果左转
    var controlParam = VirtualStickFlightControlParam()
    controlParam.rollPitchCoordinateSystem = FlightCoordinateSystem.BODY
    controlParam.rollPitchControlMode = RollPitchControlMode.VELOCITY
    controlParam.roll = 0.0
    controlParam.pitch = -10.0
    controlParam.verticalControlMode = VerticalControlMode.VELOCITY
    controlParam.verticalThrottle = 0.0
    controlParam.yawControlMode = YawControlMode.ANGULAR_VELOCITY
    controlParam.yaw = 0.0
    VirtualStickManager.getInstance().sendVirtualStickAdvancedParam(
        controlParam
    )
}
fun handleFlightToRight() {
    // 如果左转
    var controlParam = VirtualStickFlightControlParam()
    controlParam.rollPitchCoordinateSystem = FlightCoordinateSystem.BODY
    controlParam.rollPitchControlMode = RollPitchControlMode.VELOCITY
    controlParam.roll = 0.0
    controlParam.pitch = 10.0
    controlParam.verticalControlMode = VerticalControlMode.VELOCITY
    controlParam.verticalThrottle = 0.0
    controlParam.yawControlMode = YawControlMode.ANGULAR_VELOCITY
    controlParam.yaw = 0.0
    VirtualStickManager.getInstance().sendVirtualStickAdvancedParam(
        controlParam
    )
}



fun handleFlightLeft() {
    // 如果左转
    var controlParam = VirtualStickFlightControlParam()
    controlParam.rollPitchCoordinateSystem = FlightCoordinateSystem.BODY
    controlParam.yawControlMode = YawControlMode.ANGULAR_VELOCITY
    controlParam.yaw = -10.0
    controlParam.verticalControlMode = VerticalControlMode.VELOCITY
    controlParam.verticalThrottle = 0.0
    controlParam.roll = 0.0
    controlParam.pitch = 0.0
    VirtualStickManager.getInstance().sendVirtualStickAdvancedParam(
        controlParam
    )
}

fun handleFlightRight() {
    // 如果右转
    var controlParam = VirtualStickFlightControlParam()
    controlParam.rollPitchCoordinateSystem = FlightCoordinateSystem.BODY
    controlParam.yawControlMode = YawControlMode.ANGULAR_VELOCITY
    controlParam.yaw = 10.0
    controlParam.verticalControlMode = VerticalControlMode.VELOCITY
    controlParam.verticalThrottle = 0.0
    controlParam.roll = 0.0
    controlParam.pitch = 0.0
    VirtualStickManager.getInstance().sendVirtualStickAdvancedParam(
        controlParam
    )
}


fun handleFlightDown() {
    // 获取飞行器位置
    val location = KeyManager.getInstance().getValue(KeyTools.createKey(FlightControllerKey.KeyAircraftLocation3D))
    if (location?.altitude != null && location?.altitude!! > 3.0) {
        // 如果起飞则上升
        var controlParam = VirtualStickFlightControlParam()
        controlParam.verticalControlMode = VerticalControlMode.VELOCITY
        controlParam.verticalThrottle = -10.0
        controlParam.yawControlMode = YawControlMode.ANGULAR_VELOCITY
        controlParam.yaw = 0.0
        controlParam.roll = 0.0
        controlParam.pitch = 0.0
        VirtualStickManager.getInstance().sendVirtualStickAdvancedParam(
            controlParam
        )
    } else if (location?.altitude == 3.0){
        // 启动降落
        KeyManager.getInstance()
            .performAction(KeyTools.createKey(FlightControllerKey.KeyStartAutoLanding),
                object : CommonCallbacks.CompletionCallbackWithParam<EmptyMsg> {
                    override fun onSuccess(p0: EmptyMsg?) {
                        AppLog.i("FlightControllerKey", "KeyStartAutoLanding success")
                    }

                    override fun onFailure(p0: IDJIError) {
                        AppLog.i("FlightControllerKey", "KeyStartAutoLanding failure $p0")

                    }

                })
    } else if (location?.altitude != null && location?.altitude!! <= 1.0) {
        // 启动强制降落
        KeyManager.getInstance()
            .performAction(KeyTools.createKey(FlightControllerKey.KeyConfirmLanding),
                object : CommonCallbacks.CompletionCallbackWithParam<EmptyMsg> {
                    override fun onSuccess(p0: EmptyMsg?) {
                        AppLog.i("FlightControllerKey", "KeyConfirmLanding success")
                    }

                    override fun onFailure(p0: IDJIError) {
                        AppLog.i("FlightControllerKey", "KeyConfirmLanding failure $p0")

                    }

                })
    }

}

// 向上
fun handleFlightUp() {
    // 是否飞行状态，不是则起飞
    val isFlying = KeyManager.getInstance().getValue(KeyTools.createKey(FlightControllerKey.KeyIsFlying))
    if (isFlying != true) {
        // 起飞
        KeyManager.getInstance()
            .performAction(KeyTools.createKey(FlightControllerKey.KeyStartTakeoff),
                object : CommonCallbacks.CompletionCallbackWithParam<EmptyMsg> {
                    override fun onSuccess(p0: EmptyMsg?) {
                    }

                    override fun onFailure(p0: IDJIError) {
                    }

                })
    } else {
        // 如果起飞则上升
        var controlParam = VirtualStickFlightControlParam()
        controlParam.verticalControlMode = VerticalControlMode.VELOCITY
        controlParam.verticalThrottle = 10.0
        controlParam.yawControlMode = YawControlMode.ANGULAR_VELOCITY
        controlParam.yaw = 0.0
        controlParam.roll = 0.0
        controlParam.pitch = 0.0
        VirtualStickManager.getInstance().sendVirtualStickAdvancedParam(
            controlParam
        )

    }

}