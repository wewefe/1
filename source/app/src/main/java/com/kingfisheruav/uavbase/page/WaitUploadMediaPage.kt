package com.kingfisheruav.uavbase.page

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.kingfisheruav.uavbase.FlyMediaVmLocal
import com.kingfisheruav.uavbase.MainVmLocal
import com.kingfisheruav.uavbase.PayloadInfoVmLocal
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.db.entity.MessageRetryDO
import com.kingfisheruav.uavbase.models.DataSyncOverview
import com.kingfisheruav.uavbase.models.FlyMediaVm
import com.kingfisheruav.uavbase.models.MediaRangeCount
import com.kingfisheruav.uavbase.models.MediaSyncCount
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.ConfigConstant
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.v5.manager.datacenter.media.MediaFile
import dji.v5.ux.core.util.ViewUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


/**
 * 媒体上传同步按钮
 */
@Composable
fun MediaUploadButton() {
    val flyMediaVm = FlyMediaVmLocal.current

    val mainVm = MainVmLocal.current

    // 显示待上传消息框
    val showWaitUploadData by flyMediaVm.showWaitUploadData.observeAsState(false)

    val videoNum by flyMediaVm.videoNum.observeAsState(0)
    val photoNum by flyMediaVm.photoNum.observeAsState(0)
    val retryNum by flyMediaVm.retryNum.observeAsState(0)
    val videoSuccessNum by flyMediaVm.videoSuccessNum.observeAsState(0)
    val photoSuccessNum by flyMediaVm.photoSuccessNum.observeAsState(0)
    val retrySuccessNum by flyMediaVm.retrySuccessNum.observeAsState(0)
    val videoFailedNum by flyMediaVm.videoFailedNum.observeAsState(0)
    val photoFailedNum by flyMediaVm.photoFailedNum.observeAsState(0)
    val retryFailedNum by flyMediaVm.retryFailedNum.observeAsState(0)
    val dataSyncOverview by flyMediaVm.dataSyncOverview.observeAsState(DataSyncOverview())

    var showMessageClearConfirm by remember { mutableStateOf(false) }
    var showSyncControlMenu by remember { mutableStateOf(false) }
    var showPauseMediaSyncConfirm by remember { mutableStateOf(false) }
    var pauseMinutes by remember { mutableStateOf(60) }
    var selectedRangeDays by remember { mutableStateOf(1) }

    val context = LocalContext.current
    // 当前处理的文件对象
    val currentHandleProgress by flyMediaVm.currentHandleProgress.observeAsState(null)
    // 是否开始上传
    val enableSync by flyMediaVm.enableSyncData.observeAsState(false)
    val mediaSyncPaused by mainVm.mediaSyncPaused.collectAsState()
    val coroutineScope = CoroutineScope(Dispatchers.IO)

    val payloadVm = PayloadInfoVmLocal.current

    var job: Job? by remember { mutableStateOf(null) }
    // 触发上传的开关值
    LaunchedEffect(enableSync) {
        flyMediaVm.setCurrentHandleProgress(null)
        if (enableSync) {
            job = coroutineScope.launch {

                // 开始上传数据
                val waitUploadDataList = withContext(Dispatchers.IO) {
                    flyMediaVm.checkAndGetWaitSyncData()
                }

                var allMediaFiles:Map<ComponentIndexType,List<MediaFile>>? = null
                // 判断是否有媒体文件，如果有则拉取负载的全量文件列表
                if (waitUploadDataList.any{ it.messageType == "photo"}) {
                    // 增加判断是否有有效mop通道且是不可靠传输通道，如果有后面使用这个通道拉取照片；如果没有则向下执行；
                    // 拉取负载的媒体文件数据
                    allMediaFiles = withContext(Dispatchers.IO){
                        payloadVm.pullAllMediaWithComponentIndex()
                    }
                }


                // 开始循环上传
                var handleErrorNum = 0
                waitUploadDataList.forEach {
                    if (job?.isActive == true) {
                        handleSync(it,flyMediaVm,allMediaFiles) { handleState ->
                            // 处理后续数据逻辑
                            flyMediaVm.haseHandleNumAdd()
                            if (!handleState) {
                                flyMediaVm.errorHandleNumAdd()
                                handleErrorNum++
                            }
                        }
                    } else {
                        return@forEach
                    }
                }

                AppLog.d("waitUploadMediaPage", "errorHandlerNum ${handleErrorNum}")
                // 判断是否有上传失败
                if (handleErrorNum > 0) {
                    // 上传失败提醒
                    ViewUtil.showToast(context, context.getString(R.string.mediaUploadFailed))
                } else {
                    ViewUtil.showToast(context, context.getString(R.string.mediaUploadFinish))

                }
            }
        } else {
            job?.cancel()
            job = null
        }
    }

    LaunchedEffect(showWaitUploadData, selectedRangeDays) {
        while (showWaitUploadData) {
            flyMediaVm.refreshDataSyncOverview(selectedRangeDays)
            delay(1000L)
        }
    }

    if (showMessageClearConfirm) {
        AlertDialog(
            containerColor = Color(android.graphics.Color.parseColor("#ff1b1c20")),
            onDismissRequest = {  },
            shape = RoundedCornerShape(6.dp),
            title = { Text(stringResource(id = R.string.syncWaitConfirmTitle),color = Color.White) },
            text = { Text(stringResource(id = R.string.syncWaitConfirmContent),color = Color.White) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = Color(android.graphics.Color.parseColor("#ff1e79fe"))),
                    shape = RoundedCornerShape(4.dp),

                    onClick = {
                        // 执行确认操作
                        showMessageClearConfirm = false
                        flyMediaVm.clearMessageRetry()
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
                        showMessageClearConfirm = false
                    }
                ) {
                    Text(stringResource(id = R.string.commonCancel),color = Color.White)
                }
            }
        )
    }

    if (showPauseMediaSyncConfirm) {
        AlertDialog(
            containerColor = Color(android.graphics.Color.parseColor("#ff1b1c20")),
            onDismissRequest = { showPauseMediaSyncConfirm = false },
            shape = RoundedCornerShape(6.dp),
            title = { Text(stringResource(R.string.mediaSyncPauseTitle), color = Color.White) },
            text = {
                Column {
                    Text(stringResource(R.string.mediaSyncPauseContent), color = Color.White)
                    listOf(30, 60, 120).forEach { minutes ->
                        Text(
                            text = stringResource(R.string.mediaSyncPauseMinutes, minutes),
                            color = if (pauseMinutes == minutes) Color(0xff1e79fe) else Color.White,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                                .clickable { pauseMinutes = minutes }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = Color(android.graphics.Color.parseColor("#ff1e79fe"))),
                    shape = RoundedCornerShape(4.dp),
                    onClick = {
                        mainVm.pauseMediaSync(pauseMinutes * 60L * 1000L)
                        showPauseMediaSyncConfirm = false
                    }
                ) { Text(stringResource(R.string.commonConfirm), color = Color.White) }
            },
            dismissButton = {
                OutlinedButton(onClick = { showPauseMediaSyncConfirm = false }) {
                    Text(stringResource(R.string.commonCancel), color = Color.White)
                }
            }
        )
    }

    if (showSyncControlMenu) {
        AlertDialog(
            containerColor = Color(android.graphics.Color.parseColor("#ff1b1c20")),
            onDismissRequest = { showSyncControlMenu = false },
            shape = RoundedCornerShape(6.dp),
            title = {
                Text(
                    stringResource(if (mediaSyncPaused) R.string.mediaSyncResumeAction else R.string.mediaSyncPauseTitle),
                    color = Color.White
                )
            },
            text = {
                Text(
                    stringResource(if (mediaSyncPaused) R.string.mediaSyncResumeContent else R.string.mediaSyncPauseContent),
                    color = Color.White
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = Color(android.graphics.Color.parseColor("#ff1e79fe"))),
                    shape = RoundedCornerShape(4.dp),
                    onClick = {
                        showSyncControlMenu = false
                        if (mediaSyncPaused) {
                            mainVm.resumeMediaSync()
                        } else {
                            showPauseMediaSyncConfirm = true
                        }
                    }
                ) {
                    Text(
                        stringResource(if (mediaSyncPaused) R.string.mediaSyncResumeAction else R.string.mediaSyncPauseAction),
                        color = Color.White
                    )
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showSyncControlMenu = false }) {
                    Text(stringResource(R.string.commonCancel), color = Color.White)
                }
            }
        )
    }

    Box {
        FlightToolButton(stringResource(R.string.syncTitle), R.drawable.flight_ic_sync,
            active = showWaitUploadData || enableSync) { flyMediaVm.setShowWaitUploadData(true) }
        AnimatedVisibility(
            visible = showWaitUploadData,
            enter = fadeIn() + slideInVertically(),
            exit = fadeOut() + slideOutVertically(),
        ) {
            Popup(
                offset = IntOffset(x = 90, y = -24),
                onDismissRequest = {
                    flyMediaVm.setShowWaitUploadData(false)
                },
                properties = PopupProperties(
                    focusable = true,
                )
            ) {
                Box(
                    modifier = Modifier
                        .width(330.dp)
                        .height(260.dp)
                        .background(
                            color = Color(android.graphics.Color.parseColor("#131313")),
                            shape = RoundedCornerShape(corner = CornerSize(6.dp))
                        )

                        .graphicsLayer {
                            clip = true
                            shape = RoundedCornerShape(corner = CornerSize(6.dp))
                        }
                        .border(0.5.dp, Color.White, shape = RoundedCornerShape(6.dp))
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Column(modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(10.dp, 0.dp, 10.dp, 10.dp)) {

                            Row(modifier = Modifier
                                .fillMaxWidth()
                                .height(30.dp), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween) {
                                Box(modifier = Modifier.width(40.dp))
                                Text(
                                    stringResource(id = R.string.syncTitle), style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,color = Color.White, fontSize = 14.sp,
                                )

                                Row(modifier = Modifier.width(40.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    MediaSyncStatusIcon(
                                        paused = mediaSyncPaused,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable { showSyncControlMenu = true },
                                    )
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = null,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable { showMessageClearConfirm = true },
                                        tint = Color.White
                                    )
                                }

                            }

                            Text(
                                stringResource(id = R.string.syncCurrentPending),
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
                            )

                            SyncMediaRow(
                                title = stringResource(id = R.string.syncPhoto),
                                count = dataSyncOverview.current.photo
                            )
                            SyncMediaRow(
                                title = stringResource(id = R.string.syncVideo),
                                count = dataSyncOverview.current.video
                            )
                            SyncMqttRow(waitSend = dataSyncOverview.current.mqtt.waitSend)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(28.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SyncRangeChip(
                                    text = stringResource(id = R.string.syncRangeToday),
                                    selected = selectedRangeDays == 1,
                                    modifier = Modifier.weight(1f)
                                ) { selectedRangeDays = 1 }
                                SyncRangeChip(
                                    text = stringResource(id = R.string.syncRange3Days),
                                    selected = selectedRangeDays == 3,
                                    modifier = Modifier.weight(1f)
                                ) { selectedRangeDays = 3 }
                                SyncRangeChip(
                                    text = stringResource(id = R.string.syncRange7Days),
                                    selected = selectedRangeDays == 7,
                                    modifier = Modifier.weight(1f)
                                ) { selectedRangeDays = 7 }
                            }

                            Text(
                                stringResource(id = R.string.syncRangeStats),
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
                            )

                            SyncRangeMediaRow(
                                title = stringResource(id = R.string.syncPhoto),
                                count = dataSyncOverview.range.photo
                            )
                            SyncRangeMediaRow(
                                title = stringResource(id = R.string.syncVideo),
                                count = dataSyncOverview.range.video
                            )
                            SyncMqttRow(waitSend = dataSyncOverview.range.mqtt.waitSend)

//                            Text("${stringResource(id = R.string.syncVideo)}：$videoNum ${stringResource(id = R.string.syncUnitPCS)}，${stringResource(id = R.string.syncPhoto)}：$photoNum ${stringResource(id = R.string.syncUnitPCS)}，${stringResource(id = R.string.syncMsg)}：$retryNum ${stringResource(id = R.string.syncUnitbar)}",
//
//                                color = Color.White, style = MaterialTheme.typography.bodySmall, fontSize = 10.sp,)
//                            Spacer(modifier = Modifier.height(6.dp))
//                            if (enableSync || uploadProgress > 0) {
//                                Row(modifier = Modifier, verticalAlignment = Alignment.CenterVertically) {
//                                    Text("${stringResource(id = R.string.syncProgress)}：${uploadProgress}%", color = Color.White, style = MaterialTheme.typography.bodySmall,fontSize = 10.sp,)
//                                    if (errorHandleNum > 0) {
//                                        Text(",${stringResource(id = R.string.commonFailure)}", color = Color.White, style = MaterialTheme.typography.bodySmall,fontSize = 10.sp,)
//                                        Text("$errorHandleNum", color=Color.Red, style = MaterialTheme.typography.bodySmall,fontSize = 10.sp,)
//                                        Text(stringResource(id = R.string.syncUnitbar), color = Color.White, style = MaterialTheme.typography.bodySmall,fontSize = 10.sp,)
//                                    }
//                                }
//                            }

                            if (enableSync) {
                                Text("${stringResource(id = R.string.syncDetailedProgress)}：",style = MaterialTheme.typography.bodySmall,
                                    fontSize = 8.sp,color=Color.White)
                            }

                            if (enableSync && currentHandleProgress != null) {
                                Row(modifier = Modifier, verticalAlignment = Alignment.CenterVertically) {
                                    var messageTypeStr = "mqtt"
                                    var fName = ""
                                    var progress = 0L
                                    var progressTypeStr = stringResource(id = R.string.syncPulling)
                                    if (currentHandleProgress?.progressType == "push") {
                                        progressTypeStr = stringResource(id = R.string.syncUploading)
                                    } else if (currentHandleProgress?.progressType == "pullFailure") {
                                        progressTypeStr = stringResource(id = R.string.syncPullFailure)
                                    } else if (currentHandleProgress?.progressType == "pushFailure") {
                                        progressTypeStr = stringResource(id = R.string.syncPushFailure)
                                    } else if (currentHandleProgress?.progressType == "finish") {
                                        progressTypeStr = stringResource(id = R.string.commonFinish)
                                    }
                                    if (currentHandleProgress?.messageType == "video") {
                                        messageTypeStr = stringResource(id = R.string.syncVideo)
                                        fName = currentHandleProgress?.name ?: ""
                                    } else if (currentHandleProgress?.messageType == "photo") {
                                        messageTypeStr = stringResource(id = R.string.syncPhoto)
                                        fName = currentHandleProgress?.name ?: ""
                                    }
                                    if (currentHandleProgress?.fullSize?.toInt() == 0) {
                                        progress = 100L
                                    } else {
                                        progress = ((currentHandleProgress?.currentSize ?: 0L).toDouble() / currentHandleProgress!!.fullSize * 100).toLong()
                                    }

//                                    if (progress == 100L) {
//                                        progressTypeStr = stringResource(id = R.string.commonFinish)
//                                    }
                                    Text("$messageTypeStr:$fName  $progress% $progressTypeStr",style = MaterialTheme.typography.bodySmall,
                                        fontSize = 8.sp,color=Color.White)
                                }
                            }
                        }
                    }

                }


            }
        }
    }
}

/** 蓝色暂停键表示同步可用；灰色播放键表示媒体同步已暂停。 */
@Composable
private fun MediaSyncStatusIcon(paused: Boolean, modifier: Modifier = Modifier) {
    val color = if (paused) Color(0xffa6a6a6) else Color(0xff1e79fe)
    Canvas(modifier = modifier) {
        if (paused) {
            val triangle = Path().apply {
                moveTo(size.width * 0.28f, size.height * 0.16f)
                lineTo(size.width * 0.28f, size.height * 0.84f)
                lineTo(size.width * 0.84f, size.height * 0.5f)
                close()
            }
            drawPath(triangle, color)
        } else {
            val barWidth = size.width * 0.22f
            val top = size.height * 0.14f
            val barHeight = size.height * 0.72f
            drawRect(color, topLeft = Offset(size.width * 0.18f, top), size = androidx.compose.ui.geometry.Size(barWidth, barHeight))
            drawRect(color, topLeft = Offset(size.width * 0.60f, top), size = androidx.compose.ui.geometry.Size(barWidth, barHeight))
        }
    }
}

@Composable
private fun SyncRangeChip(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(22.dp)
            .background(
                color = if (selected) Color(android.graphics.Color.parseColor("#ff1e79fe")) else Color(android.graphics.Color.parseColor("#33222222")),
                shape = RoundedCornerShape(4.dp)
            )
            .border(
                width = 0.5.dp,
                color = if (selected) Color(android.graphics.Color.parseColor("#ff6fb2ff")) else Color(android.graphics.Color.parseColor("#ff555555")),
                shape = RoundedCornerShape(4.dp)
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Color.White, fontSize = 9.sp)
    }
}

@Composable
private fun SyncMediaRow(title: String, count: MediaSyncCount) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            color = Color.White,
            style = MaterialTheme.typography.bodySmall,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(48.dp)
        )
        SyncStateText(
            label = stringResource(id = R.string.syncWaitPull),
            value = count.waitPull,
            color = Color(android.graphics.Color.parseColor("#ffffcc33")),
            modifier = Modifier.weight(1f)
        )
        SyncStateText(
            label = stringResource(id = R.string.syncCached),
            value = count.cachedWaitUpload,
            color = Color(android.graphics.Color.parseColor("#ff55ccff")),
            modifier = Modifier.weight(1f)
        )
        SyncStateText(
            label = stringResource(id = R.string.syncCompleted),
            value = count.uploadedSuccess,
            color = Color.Green,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SyncRangeMediaRow(title: String, count: MediaRangeCount) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            color = Color.White,
            style = MaterialTheme.typography.bodySmall,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(48.dp)
        )
        SyncStateText(
            label = stringResource(id = R.string.syncGenerated),
            value = count.generated,
            color = Color(android.graphics.Color.parseColor("#ffffcc33")),
            modifier = Modifier.weight(1f)
        )
        SyncStateText(
            label = stringResource(id = R.string.syncCompleted),
            value = count.completed,
            color = Color.Green,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SyncMqttRow(waitSend: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            stringResource(id = R.string.syncMsg),
            color = Color.White,
            style = MaterialTheme.typography.bodySmall,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            "${stringResource(id = R.string.syncMqttWaitSend)} $waitSend",
            color = Color.White,
            style = MaterialTheme.typography.bodySmall,
            fontSize = 9.sp
        )
    }
}

@Composable
private fun SyncStateText(
    label: String,
    value: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Text(label, color = Color.White, fontSize = 8.sp)
        Text(" $value", color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

/**
 * 处理文件上传
 */
fun handleSync(messageRetryDO: MessageRetryDO, flyMediaVm:FlyMediaVm, allMediaFiles:Map<ComponentIndexType,List<MediaFile>>?, postProcess:(handleState:Boolean) -> Unit) {
   AppLog.d("messageRetryDO", messageRetryDO.toString())
//    Thread.sleep(2000)
    // 判断类型，执行后续逻辑
    if (messageRetryDO.messageType == "mqtt") {
        // mqtt 执行重发
//        postProcess(handleMqttSync(messageRetryDO,flyMediaVm))
    } else if (messageRetryDO.messageType == "video" || messageRetryDO.messageType == "photo") {
        // 处理媒体文件上传
        postProcess(handleMediaSync(messageRetryDO,flyMediaVm, allMediaFiles))
    }
}

fun handleMqttSync(messageRetryDO: MessageRetryDO,flyMediaVm:FlyMediaVm):Boolean {
    return flyMediaVm.handleMqttMessageRetry(messageRetryDO)
}

fun handleMediaSync(messageRetryDO: MessageRetryDO,flyMediaVm:FlyMediaVm,allMediaFiles:Map<ComponentIndexType,List<MediaFile>>?):Boolean {
    return flyMediaVm.handleMediaUploadV2(messageRetryDO,allMediaFiles)
}

