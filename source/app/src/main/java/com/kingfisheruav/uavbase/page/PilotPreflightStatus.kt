package com.kingfisheruav.uavbase.page

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.utils.AppLog
import dji.sdk.keyvalue.key.FlightControllerKey
import dji.sdk.keyvalue.key.KeyTools
import dji.sdk.keyvalue.value.flightcontroller.FCMotorStartFailureError
import dji.v5.manager.KeyManager
import dji.v5.manager.diagnostic.DJIDeviceStatus
import dji.v5.manager.diagnostic.DJIDeviceStatusChangeListener
import dji.v5.manager.diagnostic.DeviceStatusManager
import dji.v5.manager.diagnostic.WarningLevel

internal data class PilotPreflightStatus(
    val connected: Boolean,
    val deviceStatus: DJIDeviceStatus? = null,
    val motorFailure: FCMotorStartFailureError? = null,
    val takeoffFailure: FCMotorStartFailureError? = null,
) {
    val summary = deviceStatus?.takeUnless { it == DJIDeviceStatus.UNKNOWN }
    val failure = listOfNotNull(takeoffFailure, motorFailure).firstOrNull {
        it != FCMotorStartFailureError.NONE && it != FCMotorStartFailureError.UNKNOWN
    }
    val blocked = !connected || failure != null || when (summary) {
        DJIDeviceStatus.CANT_TAKEOFF, DJIDeviceStatus.CANT_TAKEOFF_HMS,
        DJIDeviceStatus.CANT_TAKEOFF_NOVICE, DJIDeviceStatus.AIRCRAFT_DISCONNECT,
        DJIDeviceStatus.REMOTE_DISCONNECT -> true
        else -> false
    }
    val hasStartStatus = summary != null ||
        (motorFailure == FCMotorStartFailureError.NONE && takeoffFailure == FCMotorStartFailureError.NONE)
}

@Composable
internal fun rememberPilotPreflightStatus(connected: Boolean): PilotPreflightStatus = key(connected) {
    var summary by remember { mutableStateOf<DJIDeviceStatus?>(null) }
    var motor by remember { mutableStateOf<FCMotorStartFailureError?>(null) }
    var takeoff by remember { mutableStateOf<FCMotorStartFailureError?>(null) }
    if (connected) {
        DisposableEffect(Unit) {
            val keys = KeyManager.getInstance()
            val owner = Any()
            // Request the current values as well as changes when entering an already connected session.
            keys.listen(KeyTools.createKey(FlightControllerKey.KeyMotorStartFailureError), owner, true) { _, value -> motor = value }
            keys.listen(KeyTools.createKey(FlightControllerKey.KeyTakeoffFailureError), owner, true) { _, value -> takeoff = value }
            val diagnostics = DeviceStatusManager.getInstance()
            val listener = DJIDeviceStatusChangeListener { _, value -> summary = value }
            diagnostics.addDJIDeviceStatusChangeListener(listener)
            onDispose {
                diagnostics.removeDJIDeviceStatusChangeListener(listener)
                keys.cancelListen(owner)
            }
        }
    }
    LaunchedEffect(connected, summary, motor, takeoff) {
        AppLog.i("PilotPreflight", "connected=$connected deviceStatus=$summary motorFailure=$motor takeoffFailure=$takeoff")
    }
    PilotPreflightStatus(connected, summary, motor, takeoff)
}

@Composable
internal fun PilotPreflightStatus.label(): String = when {
    !connected -> stringResource(R.string.waylineErrNoUav)
    failure != null -> stringResource(R.string.wpcUnableTakeoff)
    else -> summary?.description()?.takeIf { it.isNotBlank() } ?: stringResource(R.string.flcTitle)
}

internal fun PilotPreflightStatus.labelColor(): Color = when {
    !connected -> Color.LightGray
    blocked || summary?.warningLevel() == WarningLevel.SERIOUS_WARNING -> Color(0xFFEF5350)
    summary?.warningLevel() == WarningLevel.WARNING -> Color(0xFFFFB74D)
    summary?.warningLevel() == WarningLevel.NORMAL -> Color(0xFF66BB6A)
    else -> Color.White
}

@Composable
internal fun PilotPreflightDetails(status: PilotPreflightStatus) {
    if (status.connected && status.failure != null) {
        Text(stringResource(R.string.flcReportedFailure, status.failure.name), style = textStyle, color = Color(0xFFB3261E))
    } else if (status.blocked) {
        Text(status.label(), style = textStyle, color = Color(0xFFB3261E))
    }
    if (status.connected && status.summary == null) {
        Text(stringResource(R.string.flcPilotChecklist), style = textStyle)
    }
}
