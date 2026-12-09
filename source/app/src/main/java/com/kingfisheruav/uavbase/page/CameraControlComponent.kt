package com.kingfisheruav.uavbase.page

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.zIndex
import com.kingfisheruav.uavbase.MainVmLocal
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.models.dto.PayloadDTO
import com.kingfisheruav.uavbase.utils.AppLog
import dji.sdk.keyvalue.key.DJIActionKeyInfo
import dji.sdk.keyvalue.key.CameraKey
import dji.sdk.keyvalue.key.KeyTools
import dji.sdk.keyvalue.value.camera.CameraMode
import dji.sdk.keyvalue.value.camera.CameraStorageLocation
import dji.sdk.keyvalue.value.camera.SDCardLoadState
import dji.sdk.keyvalue.value.common.CameraLensType
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.sdk.keyvalue.value.common.EmptyMsg
import dji.v5.common.callback.CommonCallbacks.CompletionCallback
import dji.v5.common.callback.CommonCallbacks.CompletionCallbackWithParam
import dji.v5.common.error.IDJIError
import dji.v5.manager.KeyManager
import dji.v5.ux.core.util.ViewUtil
import kotlinx.coroutines.launch
import java.util.Locale

private const val SHOW_CAMERA_SETTINGS = false

/**
 * 相机控制组件
 */
@Composable
fun CameraControlComponent(mainComponentIndex: ComponentIndexType, cameraLensType: CameraLensType,
                           mainPayload: PayloadDTO?
                           ) {
    val mainVm = MainVmLocal.current

    val context = LocalContext.current
    // 是否开启媒体库
    val openMediaLib by mainVm.openMediaLib.observeAsState(initial = false);
    var cameraMode by remember { mutableStateOf<CameraMode?>(null) }
    var storageReady by remember { mutableStateOf(false) }
    var isShootingPhoto by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }
    var recordingTime by remember { mutableIntStateOf(0) }
    var shutter by remember { mutableStateOf(CameraShutterState()) }
    val scope = rememberCoroutineScope()
    val keys = KeyManager.getInstance()

    DisposableEffect(mainComponentIndex) {
        val owner = Any()
        keys.listen(KeyTools.createKey(CameraKey.KeyCameraMode, mainComponentIndex), owner, true) { _, mode ->
            scope.launch {
                if (mode != cameraMode && shutter.pending == null) shutter = CameraShutterState()
                cameraMode = mode
            }
        }
        keys.listen(KeyTools.createKey(CameraKey.KeyCameraStorageInfos, mainComponentIndex), owner, true) { _, info ->
            scope.launch { storageReady = info?.currentCameraStorageInfo?.storageState == SDCardLoadState.INSERTED }
        }
        keys.listen(KeyTools.createKey(CameraKey.KeyIsShootingPhoto, mainComponentIndex), owner, true) { _, shooting ->
            scope.launch { isShootingPhoto = shooting == true }
        }
        keys.listen(KeyTools.createKey(CameraKey.KeyIsRecording, mainComponentIndex), owner, true) { _, recording ->
            scope.launch {
                if (isRecording != (recording == true)) shutter = shutter.copy(selected = null)
                isRecording = recording == true
            }
        }
        keys.listen(KeyTools.createKey(CameraKey.KeyRecordingTime, mainComponentIndex), owner, true) { _, time ->
            scope.launch { recordingTime = time ?: 0 }
        }
        onDispose { keys.cancelListen(owner) }
    }

    fun runCommand(command: ShutterCommand) {
        fun failed(error: IDJIError) {
            scope.launch {
                shutter = shutter.complete(false)
                AppLog.e("CameraControlComponent", "$command: " + error.description())
                ViewUtil.showToast(context, error.description())
            }
        }

        if (command == ShutterCommand.PHOTO_MODE || command == ShutterCommand.VIDEO_MODE) {
            val mode = if (command == ShutterCommand.PHOTO_MODE) CameraMode.PHOTO_NORMAL else CameraMode.VIDEO_NORMAL
            keys.setValue(KeyTools.createKey(CameraKey.KeyCameraMode, mainComponentIndex), mode,
                object : CompletionCallback {
                    override fun onSuccess() {
                        scope.launch {
                            cameraMode = mode
                            shutter = shutter.complete(true)
                        }
                    }
                    override fun onFailure(error: IDJIError) = failed(error)
                })
            return
        }

        val action: DJIActionKeyInfo<EmptyMsg, EmptyMsg> = when (command) {
            ShutterCommand.TAKE_PHOTO -> CameraKey.KeyStartShootPhoto
            ShutterCommand.START_RECORDING -> CameraKey.KeyStartRecord
            ShutterCommand.STOP_RECORDING -> CameraKey.KeyStopRecord
            else -> error("Unexpected capture command: $command")
        }
        keys.performAction(KeyTools.createKey(action, mainComponentIndex),
            object : CompletionCallbackWithParam<EmptyMsg> {
                override fun onSuccess(result: EmptyMsg?) {
                    scope.launch {
                        if (command == ShutterCommand.START_RECORDING) isRecording = true
                        if (command == ShutterCommand.STOP_RECORDING) isRecording = false
                        shutter = shutter.complete(true)
                    }
                }
                override fun onFailure(error: IDJIError) = failed(error)
            })
    }

    fun modeReady(tool: CameraTool) = when (tool) {
        CameraTool.PHOTO -> if (isRecording) mainVm.checkIsH20(mainPayload) else cameraMode?.isPhotoMode == true
        CameraTool.VIDEO -> isRecording || cameraMode?.isVideoMode == true
    }

    fun canPress(tool: CameraTool, showingShutter: Boolean): Boolean {
        if (shutter.pending != null) return false
        if (tool == CameraTool.VIDEO && isRecording) return true
        if (isShootingPhoto || (isRecording && !mainVm.checkIsH20(mainPayload))) return false
        return !showingShutter || storageReady || (tool == CameraTool.PHOTO && isRecording)
    }

    fun press(tool: CameraTool, showingShutter: Boolean) {
        val next = shutter.press(tool, showingShutter, modeReady(tool), isRecording, canPress(tool, showingShutter))
        if (next == shutter) return
        shutter = next
        next.pending?.let(::runCommand)
    }

    val photoShutter = shutter.selected == CameraTool.PHOTO &&
            (modeReady(CameraTool.PHOTO) || shutter.pending == ShutterCommand.PHOTO_MODE)
    val stopShutter = isRecording
    val videoShutter = stopShutter || (shutter.selected == CameraTool.VIDEO &&
            (modeReady(CameraTool.VIDEO) || shutter.pending == ShutterCommand.VIDEO_MODE))
    Column(horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(FlightControlGap)) {
        FlightToolButton(stringResource(if (photoShutter) R.string.flight_shutter else R.string.flight_photo),
            when {
                !photoShutter -> R.drawable.flight_ic_photo
                !storageReady && !isRecording -> R.drawable.ic_fpv_camera_shot_32_nosdcard
                else -> R.drawable.ic_fpv_camera_shot_32_normal
            },
            enabled = canPress(CameraTool.PHOTO, photoShutter),
            originalIconColors = photoShutter
        ) { press(CameraTool.PHOTO, photoShutter) }

        val recordLabel = if (stopShutter) {
            val elapsed = if (recordingTime >= 3600)
                String.format(Locale.US, "%d:%02d:%02d", recordingTime / 3600, recordingTime / 60 % 60, recordingTime % 60)
            else String.format(Locale.US, "%02d:%02d", recordingTime / 60, recordingTime % 60)
            stringResource(R.string.flight_stop_recording) + " " + elapsed
        } else stringResource(if (videoShutter) R.string.flight_start_recording else R.string.flight_record)
        FlightToolButton(recordLabel, when {
            stopShutter -> R.drawable.ic_fpv_camera_vedio_stop_32_normal
            !videoShutter -> R.drawable.flight_ic_record
            !storageReady -> R.drawable.ic_fpv_camera_vedio_32_nosdcard
            else -> R.drawable.ic_fpv_camera_vedio_32_normal
        }, enabled = canPress(CameraTool.VIDEO, videoShutter), originalIconColors = videoShutter) {
            if (stopShutter == isRecording) press(CameraTool.VIDEO, videoShutter)
        }
        if (storageReady) {
            FlightToolButton(stringResource(R.string.flight_media), R.drawable.flight_ic_media,
                active = openMediaLib) { mainVm.setOpenMediaLib(true) }
        }
        if (SHOW_CAMERA_SETTINGS) {
            CameraSettingsMenu(mainComponentIndex)
        }
    }
}

@Composable
private fun CameraSettingsMenu(mainComponentIndex: ComponentIndexType) {
    val context = LocalContext.current
    var enableCameraConfig by remember { mutableStateOf(false) }
    var confirmFormatSDCard by remember { mutableStateOf(false) }

    if (confirmFormatSDCard) {
        AlertDialog(
            containerColor = Color(android.graphics.Color.parseColor("#ff1b1c20")),
            onDismissRequest = {  },
            shape = RoundedCornerShape(6.dp),
            title = { Text(stringResource(id = R.string.ccConfirmFormatSD),color = Color.White) },
            text = { Text(stringResource(id = R.string.ccConfirmFormatSDContent),color = Color.White) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = Color(android.graphics.Color.parseColor("#ff1e79fe"))),
                    shape = RoundedCornerShape(4.dp),

                    onClick = {
                        // 执行确认操作
// 执行格式化
                        KeyManager.getInstance()
                            .performAction(KeyTools.createKey(CameraKey.KeyFormatStorage, mainComponentIndex), CameraStorageLocation.SDCARD, object:CompletionCallbackWithParam<EmptyMsg>{
                                override fun onSuccess(p0: EmptyMsg?) {
                                    ViewUtil.showToast(context, "SD Card Formatted")
                                    AppLog.i("CameraControlComponent", "KeyFormatStorage success")
                                }

                                override fun onFailure(p0: IDJIError) {
                                    ViewUtil.showToast(context, "SD Card Formatted Failed")
                                    AppLog.i("CameraControlComponent", "KeyFormatStorage failure ${p0.errorCode()}")
                                }

                            })
                        confirmFormatSDCard = false
                    }
                ) {
                    Text(stringResource(id = R.string.commonConfirm),color = Color.White)
                }
            },
            dismissButton = {
                OutlinedButton(
                    shape = RoundedCornerShape(4.dp),
                    onClick = {
                        // 关闭弹窗
                        confirmFormatSDCard = false
                    }
                ) {
                    Text(stringResource(id = R.string.commonCancel),color = Color.White)
                }
            }
        )
    }

    Box {
        FlightToolButton(stringResource(R.string.flight_camera_config), R.drawable.camera_controll_exposure_mode_p,
            active = enableCameraConfig) { enableCameraConfig = !enableCameraConfig }
        androidx.compose.animation.AnimatedVisibility(
            visible = enableCameraConfig,
            enter = fadeIn() + slideInVertically(),
            exit = fadeOut() + slideOutVertically(),
        ) {
            Popup(
                offset = IntOffset(x= -600, y = -60),
                onDismissRequest = {
                    enableCameraConfig = false
                },
                properties = PopupProperties(
                    focusable = true
                ),
            ) {
                Column(modifier = Modifier
                    .zIndex(3f)
                    .width(220.dp)
                    .height(300.dp)
                    .clip(RoundedCornerShape(4.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp)
                            .background(Color(0xff1f1c1d)),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.MoreVert, contentDescription = null,
                            tint = Color.White, modifier = Modifier.rotate(90f))
                    }
                    Column(modifier = Modifier
                        .weight(1f)
                        .background(color = Color.Black.copy(alpha = 0.9f))) {
                        ConfigOneColumn(label = stringResource(id = R.string.ccFormatSDCard), boxClick = {
                            confirmFormatSDCard = true
                        }) {
                        }
                    }
                }

            }
        }
    }
}
