package com.kingfisheruav.uavbase.page

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.models.FlyVm
import com.kingfisheruav.uavbase.models.PreviewNotice
import com.kingfisheruav.uavbase.models.PreviewPolicy
import com.kingfisheruav.uavbase.utils.VideoProblem
import dji.sdk.keyvalue.value.common.ComponentIndexType
import kotlinx.coroutines.launch
import java.io.IOException

@Composable
internal fun BoxScope.ManagedPreviewOverlay(vm: FlyVm, camera: ComponentIndexType?, name: String?,
                                           primarySlot: Boolean, showSourceLabel: Boolean = true, details: () -> Unit) {
    val product by vm.previewProduct.collectAsStateWithLifecycle()
    if (!PreviewPolicy.supports(product)) return
    val policy by vm.previewDiagnostics.policy.collectAsStateWithLifecycle()
    val notices by vm.previewNotices.collectAsStateWithLifecycle()
    val session by vm.previewSession.collectAsStateWithLifecycle()
    val port = ComponentIndexType.PORT_1

    if (showSourceLabel && (primarySlot || policy.enhanced) && (camera == port || camera == ComponentIndexType.FPV || camera == null)) {
        val label = when (camera) {
            null -> stringResource(R.string.preview_diagnostics)
            ComponentIndexType.FPV -> "FPV"
            else -> name?.takeIf { it.isNotBlank() } ?: stringResource(R.string.preview_payload)
        }
        Text(label, color = Color.White, fontSize = 12.sp,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 4.dp)
                .background(Color.Black.copy(alpha = .65f))
                .then(if (primarySlot) Modifier.clickable(onClick = details) else Modifier).padding(4.dp))
    }
    if (policy.enhanced) {
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            if (primarySlot && session == 0L) {
                Text(stringResource(R.string.preview_wait_link), color = Color.White,
                    modifier = Modifier.background(Color.Black.copy(alpha = .75f)).padding(4.dp))
            }
            if (primarySlot && camera != port) {
                notices[port]?.takeIf { it.problem == VideoProblem.MISSING_SOURCE }?.let {
                    RecoveryAction(vm, port, it, true, details)
                }
            }
            if (camera != null) notices[camera]?.let {
                RecoveryAction(vm, camera, it, primarySlot, details)
            }
        }
    }
}

@Composable
private fun RecoveryAction(vm: FlyVm, camera: ComponentIndexType, notice: PreviewNotice,
                           primary: Boolean, details: () -> Unit) {
    val cameraLabel = if (camera == ComponentIndexType.FPV) "FPV" else stringResource(R.string.preview_payload)
    val message = when (notice.problem) {
        VideoProblem.MISSING_SOURCE -> stringResource(R.string.preview_find_source)
        VideoProblem.STREAM_DISABLED -> stringResource(
            if (primary && camera == ComponentIndexType.PORT_1) R.string.preview_enable_pilot else R.string.preview_enable_local,
            cameraLabel)
        VideoProblem.NO_PACKETS -> stringResource(R.string.preview_receive_retry, cameraLabel)
        VideoProblem.NO_FRAMES -> stringResource(R.string.preview_render_retry, cameraLabel)
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.background(Color.Black.copy(alpha = .82f))) {
        Text(message, color = Color.White, fontSize = 12.sp,
            modifier = Modifier.clickable { vm.retryPreview(camera, allowPilotSwitch = primary && camera == ComponentIndexType.PORT_1 &&
                notice.problem == VideoProblem.STREAM_DISABLED) }.padding(6.dp))
        if (notice.needsOperator) Text(stringResource(R.string.preview_diagnostics), color = Color.White,
            fontSize = 12.sp, modifier = Modifier.clickable(onClick = details).padding(4.dp))
    }
}

@Composable
internal fun PreviewReport(vm: FlyVm, close: () -> Unit) {
    val diagnostics = vm.previewDiagnostics
    val policy by diagnostics.policy.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val report = remember { diagnostics.summary() }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) scope.launch {
            try {
                diagnostics.export(uri)
                Toast.makeText(context, R.string.preview_saved, Toast.LENGTH_SHORT).show()
            } catch (_: IOException) {
                Toast.makeText(context, R.string.preview_save_failed, Toast.LENGTH_SHORT).show()
            } catch (_: SecurityException) {
                Toast.makeText(context, R.string.preview_save_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }
    AlertDialog(onDismissRequest = close, title = { Text(stringResource(R.string.preview_diagnostics)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                PolicySwitch(R.string.preview_enhanced, policy.enhanced) { diagnostics.configure(policy.copy(enhanced = it)) }
                PolicySwitch(R.string.preview_automatic, policy.automatic, enabled = policy.enhanced) { diagnostics.configure(policy.copy(automatic = it)) }
                PolicySwitch(R.string.preview_replay, policy.pilotReplay) { diagnostics.configure(policy.copy(pilotReplay = it)) }
                Text(report, fontSize = 11.sp)
            }
        }, confirmButton = {
            TextButton(onClick = { export.launch("preview-diagnostics.txt") }) { Text(stringResource(R.string.preview_export)) }
        }, dismissButton = {
            TextButton(onClick = close) { Text(stringResource(android.R.string.ok)) }
        })
}

@Composable
private fun PolicySwitch(label: Int, value: Boolean, enabled: Boolean = true, change: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), modifier = Modifier.weight(1f))
        Switch(checked = value, onCheckedChange = change, enabled = enabled)
    }
}
