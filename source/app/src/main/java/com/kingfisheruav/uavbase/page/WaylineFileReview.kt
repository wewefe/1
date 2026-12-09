package com.kingfisheruav.uavbase.page

import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.kingfisheruav.uavbase.BaseInfoVmLocal
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.WaypointMissionVmLocal
import com.kingfisheruav.uavbase.utils.LogUtil
import com.kingfisheruav.uavbase.utils.PilotWaylineFile
import com.kingfisheruav.uavbase.utils.inspectPilotWayline
import com.kingfisheruav.uavbase.utils.waylineBlockReason
import com.kingfisheruav.uavbase.utils.waylineLibraryError
import com.dji.wpmzsdk.common.utils.kml.data.MissionImportHeightMode
import dji.sdk.wpmz.value.mission.WaylineDroneType
import dji.sdk.keyvalue.value.camera.CameraType
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.sdk.keyvalue.value.product.ProductType
import dji.sdk.wpmz.value.mission.WaylineExecuteAltitudeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun WaylineFileReview(uri: Uri? = null, storedFile: File? = null, name: String? = null, onClose: () -> Unit) {
    val context = LocalContext.current
    val vm = WaypointMissionVmLocal.current
    val aircraft = BaseInfoVmLocal.current
    val scope = rememberCoroutineScope()
    var review by remember(uri, storedFile) { mutableStateOf<PilotWaylineFile?>(null) }
    var source by remember(uri, storedFile) { mutableStateOf<File?>(null) }
    var displayName by remember(uri, storedFile) { mutableStateOf(name.orEmpty()) }
    var error by remember(uri, storedFile) { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var saved by remember(uri, storedFile) { mutableStateOf(false) }

    LaunchedEffect(uri, storedFile) {
        var temp: File? = null
        try {
            val (file, title, result) = withContext(Dispatchers.IO) {
                val selected = storedFile ?: File.createTempFile("pilot-review-", ".kmz", context.cacheDir).also {
                    temp = it
                    requireNotNull(context.contentResolver.openInputStream(requireNotNull(uri))).use { input ->
                        it.outputStream().use { out -> input.copyTo(out) }
                    }
                }
                val filename = name ?: uri?.let {
                    context.contentResolver.query(it, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) cursor.getString(0) else null
                    }
                } ?: selected.name
                Triple(selected, filename, inspectPilotWayline(selected))
            }
            source = file
            displayName = title
            review = result
            LogUtil.recordLog("wayline_file_review sha256=${result.sha256} type=${result.templateType} waylines=${result.info.waylineWaylinesParseInfo.waylines.size}")
            awaitCancellation()
        } catch (e: CancellationException) {
            throw e
        } catch (e: UnsatisfiedLinkError) {
            error = context.waylineLibraryError(e)
        } catch (e: Exception) {
            error = context.getString(R.string.wpReadFileFailure)
        } finally {
            temp?.delete()
        }
    }

    AlertDialog(
        onDismissRequest = { if (!saving) onClose() },
        title = { Text(displayName.ifBlank { stringResource(R.string.wpGroundReview) }) },
        text = {
            val file = review
            LazyColumn(Modifier.fillMaxWidth()) {
                item { Text(stringResource(R.string.wpReviewOnly)) }
                if (file != null) {
                    val lines = file.info.waylineWaylinesParseInfo.waylines
                    val drone = file.info.waylineMissionConfigParseInfo?.config?.droneInfo
                    val model = when (drone?.droneType) {
                        WaylineDroneType.EA230 -> when (drone.droneSubType) {
                            0 -> "Matrice 4D"
                            1 -> "Matrice 4TD"
                            else -> "Matrice 4D series"
                        }
                        else -> drone?.droneType?.name ?: "—"
                    }
                    item { Text(stringResource(R.string.wpReviewSummary, model, file.templateType ?: "WPML", lines.size, lines.sumOf { it.waypoints.size })) }
                    val camera = aircraft.payloadMap[ComponentIndexType.LEFT_OR_MAIN]?.cameraType
                    if (aircraft.flightConnection.value) {
                        val connectedModel = when (aircraft.productType.value) {
                            ProductType.DJI_MATRICE_4D_SERIES -> when (camera) {
                                CameraType.M4D -> "Matrice 4D"
                                CameraType.M4TD -> "Matrice 4TD"
                                else -> "Matrice 4D series"
                            }
                            else -> aircraft.productType.value.name
                        }
                        item { Text(stringResource(R.string.wpConnectedAircraft, connectedModel)) }
                        val payloads = aircraft.payloadMap.values.filter { it.isConnected && !it.isCamera }
                            .map { it.productName }.filter { it.isNotBlank() }.distinct()
                        if (payloads.isNotEmpty()) item { Text(stringResource(R.string.wpAttachedPayload, payloads.joinToString())) }
                    }
                    val reason = waylineBlockReason(aircraft.flightConnection.value, aircraft.productType.value, drone, camera)
                    if (reason != null) item { Text(stringResource(reason)) }
                    if (!aircraft.flightConnection.value && Build.MODEL.equals("DJI RC PLUS 2", ignoreCase = true)) {
                        item { Text(stringResource(R.string.wpPlus2MiniReview)) }
                    }
                    lines.forEach { line ->
                        item {
                            val heightMode = when (line.mode) {
                                WaylineExecuteAltitudeMode.RELATIVE_TO_START_POINT -> stringResource(R.string.wpRelativeToTakeoff)
                                else -> line.mode?.name ?: "—"
                            }
                            Text(stringResource(R.string.wpReviewLeg, line.waylineId, heightMode))
                        }
                        items(line.waypoints) { point ->
                            Text(stringResource(R.string.wpReviewPoint, point.waypointIndex, point.location.latitude, point.location.longitude, point.executeHeight))
                        }
                    }
                    item { Text(stringResource(R.string.wpReviewHash, file.sha256)) }
                } else if (error == null) {
                    item { Text(stringResource(R.string.wpReadingFile)) }
                }
                error?.let { item { Text(it) } }
                if (saved) item { Text(stringResource(R.string.wpWaylineImportSuccess)) }
            }
        },
        confirmButton = {
            TextButton(enabled = !saving, onClick = onClose) { Text(stringResource(R.string.commonClose)) }
        },
        dismissButton = {
            if (uri != null && review != null && !saved) {
                TextButton(enabled = !saving, onClick = {
                    val file = source ?: return@TextButton
                    saving = true
                    scope.launch {
                        try {
                            val result = withContext(Dispatchers.IO) {
                                val copy = File.createTempFile("pilot-import-", ".kmz", context.cacheDir)
                                try {
                                    file.copyTo(copy, overwrite = true)
                                    val mode = review?.info?.waylineWaylinesParseInfo?.waylines?.firstOrNull()?.mode
                                    vm.checkAndSaveWayline(copy, displayName, when (mode) {
                                        WaylineExecuteAltitudeMode.WGS84 -> MissionImportHeightMode.WGS84
                                        WaylineExecuteAltitudeMode.RELATIVE_TO_START_POINT -> MissionImportHeightMode.RELATIVE
                                        else -> null
                                    })
                                } finally {
                                    copy.delete()
                                }
                            }
                            saved = result.isSuccess
                            error = if (saved) null else result.errorMsg
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            error = context.getString(R.string.wpReadFileFailure)
                        } finally {
                            saving = false
                        }
                    }
                }) { Text(stringResource(R.string.wpImportRoute)) }
            }
        }
    )
}
