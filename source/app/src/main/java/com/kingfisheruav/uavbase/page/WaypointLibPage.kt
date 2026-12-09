package com.kingfisheruav.uavbase.page

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.toUpperCase
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.dji.wpmzsdk.common.utils.kml.data.MissionImportHeightMode
import com.kingfisheruav.uavbase.PayloadInfoVmLocal
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.WaypointMissionVmLocal
import com.kingfisheruav.uavbase.models.WaypointMissionVm
import com.kingfisheruav.uavbase.models.dto.WaylineDTO
import com.kingfisheruav.uavbase.navigations.NavControllerAmbient
import com.kingfisheruav.uavbase.utils.ConstantUtil
import com.kingfisheruav.uavbase.utils.RequestFactory
import com.kingfisheruav.uavbase.utils.waylineLibraryError
import dji.sdk.wpmz.value.mission.WaylineExecuteAltitudeMode
import dji.v5.ux.core.util.ViewUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun waypointLibView(waypointMissionVm: WaypointMissionVm = WaypointMissionVmLocal.current) {
    var initState by remember { mutableStateOf(false) }


    val waypointLibShow by waypointMissionVm.waypointLibShow.observeAsState(false)

    // 航线数据
    val cloudRows = remember { mutableStateListOf<WaylineDTO>() }
    // 滚动状态
    val listState = rememberLazyListState()

    // 航线库类型
    val waylineLibType by waypointMissionVm.waylineLibType.observeAsState("cache")

    var waylineLibSelectOpen by remember { mutableStateOf(false) }

    var pageNum by remember { mutableStateOf(1) }
    var cloudSearchQuery by remember { mutableStateOf("") }
    var previousWaylineLibType by remember { mutableStateOf<String?>(null) }

    // 列表查询对象
    val waylineReq = RequestFactory.waylineListReqInit()

    val payloadVm = PayloadInfoVmLocal.current

    if (!waypointLibShow) {
        return
    }

    val isLocal = waylineLibType == "cache"
    val pageSize = ConstantUtil.DEFAUT_PAGE_SIZE
    var localLimit by remember(waylineLibType) { mutableStateOf(pageSize) }
    val localRows = if (isLocal) {
        val rows by remember(waypointMissionVm, localLimit) {
            waypointMissionVm.observeLocalWaylines(localLimit + 1)
        }.collectAsState(initial = emptyList())
        rows
    } else emptyList()

    LaunchedEffect(waylineLibType, cloudSearchQuery) {
        initState = false
        pageNum = 1
        val typeChanged = previousWaylineLibType != waylineLibType
        previousWaylineLibType = waylineLibType
        cloudRows.clear()
        if (isLocal) return@LaunchedEffect
        if (!typeChanged) delay(600)
        waylineReq.pageNum = pageNum
        waylineReq.waylineLibType = waylineLibType
        val routeName = cloudSearchQuery.trim().takeIf { waylineLibType == "cloud" && it.isNotEmpty() }
        val result = waypointMissionVm.waylineDataSearch(waylineReq.build(), routeName)
        cloudRows.addAll(result)
        initState = true
    }

    LaunchedEffect(listState, waylineLibType, cloudSearchQuery) {
        if (isLocal) return@LaunchedEffect
        snapshotFlow { listState.firstVisibleItemIndex }
            .filter {
                initState && it > 1 && it > cloudRows.size - 11
            }
            .collect {
                pageNum++
                waylineReq.pageNum = pageNum
                waylineReq.waylineLibType = waylineLibType
                val routeName = cloudSearchQuery.trim().takeIf { it.isNotEmpty() }
                cloudRows.addAll(waypointMissionVm.waylineDataSearch(waylineReq.build(), routeName))
            }
    }
    DisposableEffect(Unit) {
        payloadVm.setCurrentPayload(null)
        onDispose {
//            waypointMissionVm.setWaypointLibShow(false)
            pageNum = 1
            cloudRows.clear()
        }
    }

    AnimatedVisibility(
        visible = waypointLibShow,
        enter = fadeIn() + slideInHorizontally(
            initialOffsetX = { it }
        ),
        exit = fadeOut() + slideOutHorizontally(
            targetOffsetX = { it }
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(320.dp)
                .background(Color.Black)
        ) {
            Column() {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(modifier = Modifier.width(30.dp)) {
                        if (waylineLibType == "cache") {
                            WaylineImportComponent(waypointMissionVm)

                        }
                    }
                    Row(modifier = Modifier.clickable {
                        waylineLibSelectOpen = !waylineLibSelectOpen
                    }) {


                        Text(when(waylineLibType){
                            "cloud" -> stringResource(id = R.string.wpTitleCloud)
                            "cache" -> stringResource(id = R.string.wpTitleLocal)
//                            "lib" -> "航线库"
//                            "libCollect" -> "航线库收藏"
                            else -> ""}, color = if(waylineLibSelectOpen) Color.Yellow else Color.White
                        )
                        Icon(
                            Icons.Filled.ArrowDropDown,
                            null,
                            Modifier.rotate(if (waylineLibSelectOpen) 180f else 0f),
                            tint = if(waylineLibSelectOpen) Color.Yellow else Color.White
                        )
                        DropdownMenu(
                            expanded = waylineLibSelectOpen,
                            onDismissRequest = { waylineLibSelectOpen = false },
                            modifier = Modifier.background(Color(android.graphics.Color.parseColor("#ff5b5b5b")))
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(id = R.string.wpTitleCloud), color = if (waylineLibType == "cloud") Color.Yellow else Color.White) },
                                onClick = {
                                    waypointMissionVm.setWaylineLibType("cloud")
                                    waylineLibSelectOpen = false
                                },
                                contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(id = R.string.wpTitleLocal), color = if (waylineLibType == "cache") Color.Yellow else Color.White) },
                                onClick = {
                                    waypointMissionVm.setWaylineLibType("cache")
                                    waylineLibSelectOpen = false
                                },
                                contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                            )
                        }
                    }

                    IconButton(onClick = {
                        waypointMissionVm.setWaypointLibShow(false)
                    }) {
                        Icon(Icons.Default.Close, contentDescription = "关闭", tint = Color.White)
                    }
                }
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color(android.graphics.Color.parseColor("#ff2a2a2a")))
                )
                if (waylineLibType == "cloud") {
                    BasicTextField(
                        value = cloudSearchQuery,
                        onValueChange = { cloudSearchQuery = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .height(32.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(android.graphics.Color.parseColor("#ff242424")))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                        decorationBox = { innerTextField ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.weight(1f)) {
                                    if (cloudSearchQuery.isBlank()) {
                                        Text(stringResource(R.string.waylineSearchHint), color = Color.Gray, fontSize = 13.sp)
                                    }
                                    innerTextField()
                                }
                                if (cloudSearchQuery.isNotBlank()) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "清除搜索内容",
                                        tint = Color.Gray,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable { cloudSearchQuery = "" }
                                    )
                                }
                            }
                        }
                    )
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(10.dp)
                    ,
                    state = listState,
                ) {
                    if (isLocal) {
                        items(minOf(localLimit, localRows.size)) { index ->
                            WaypointListItem(localRows[index], waypointMissionVm)
                        }
                        if (localRows.size > localLimit) {
                            item {
                                LaunchedEffect(localLimit) { localLimit += pageSize }
                            }
                        } else {
                            item { WaypointLoadMoreItem() }
                        }
                    } else {
                        items(cloudRows) { WaypointListItem(it, waypointMissionVm) }
                        if (cloudRows.size % 10 == 0) {
                            item { WaypointLoadMoreItem() }
                        }
                    }
                }
//                }
            }
        }
    }
}

fun copyUriToFile(context: Context, uri: Uri): File {
    var fileName = "tmpWaylineFile.kmz"
    uri?.path?.let{
        val pathAr = it.split("/")
        fileName = pathAr.get(pathAr.size-1)
    }
    val inputStream: InputStream? = context.contentResolver.openInputStream(uri)
    val tempFile = File(context.cacheDir, fileName)

    inputStream?.use { input ->
        FileOutputStream(tempFile).use { output ->
            input.copyTo(output)
        }
    }

    return tempFile
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WaylineImportComponent(waypointMissionVm: WaypointMissionVm = WaypointMissionVmLocal.current) {
    // 是否显示航线导入弹窗
    var openWaylineImport by remember { mutableStateOf(false) }

    val keyboardController = LocalSoftwareKeyboardController.current

    val context = LocalContext.current;
    val coroutineScope = rememberCoroutineScope()

    // 显示航线操作选项（仅支持导入）
    var showWaylineOptionMenu by remember { mutableStateOf(false) }

    Icon(Icons.Default.Add, "航线导入", modifier = Modifier.clickable {
        showWaylineOptionMenu = true
    }, tint = Color.White)
    AnimatedVisibility(visible = showWaylineOptionMenu) {
        Popup(
                                    offset = IntOffset(x = 0, y = 60),
            properties = PopupProperties(
                focusable = true
            ),
            onDismissRequest = {
                showWaylineOptionMenu = false
            }
        ) {
            Column(modifier = Modifier.width(120.dp).background(Color.Black.copy(0.9f),shape = RoundedCornerShape(4.dp))) {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp).clickable {
                    openWaylineImport = true
                    showWaylineOptionMenu = false
                }, verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.icon_import_outline), contentDescription = "import", tint = Color.White,
                        modifier = Modifier.size(16.dp))
                    Text(context.getString(R.string.wpImportRoute), color = Color.White,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(6.dp))
                }

            }
        }
    }

    if (openWaylineImport) {

        var waylineName by remember { mutableStateOf("") };

        var waylineFile by remember { mutableStateOf<File?>(null) }

        var needChoiceHighMode by remember{ mutableStateOf(false) }

        var waylineHighMode by remember { mutableStateOf<MissionImportHeightMode?>(null) }

        var highModeChoiceOpen by remember { mutableStateOf(false) }
        var readingHeightMode by remember { mutableStateOf(false) }


        val launcher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.GetContent()
        ) { uri: Uri? ->
            uri?.let {
                val selected = copyUriToFile(context, it)
                waylineFile = selected
                if (waylineName.isBlank()) {
                    uri.path?.let{
                        val pathAr = it.split("/")
                        waylineName = pathAr.get(pathAr.size-1)
                    }
                }
                readingHeightMode = true
                waylineHighMode = null
                needChoiceHighMode = false
                coroutineScope.launch {
                    try {
                        val highMode = withContext(Dispatchers.IO) { waypointMissionVm.parseHighMode(selected) }
                        waylineHighMode = when(highMode) {
                            WaylineExecuteAltitudeMode.WGS84 -> MissionImportHeightMode.WGS84
                            WaylineExecuteAltitudeMode.RELATIVE_TO_START_POINT -> MissionImportHeightMode.RELATIVE
                            else -> null
                        }
                        needChoiceHighMode = waylineHighMode == null
                    } catch (e: UnsatisfiedLinkError) {
                        waylineFile = null
                        selected.delete()
                        ViewUtil.showToast(context, context.waylineLibraryError(e))
                    } finally {
                        readingHeightMode = false
                    }
                }
            }

        }

        // 显示导入弹窗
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
                    enabled = !readingHeightMode,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(android.graphics.Color.parseColor("#ff1e79fe"))),
                    shape = RoundedCornerShape(4.dp),
                    onClick = {
                        coroutineScope.launch(Dispatchers.IO) {
                            // 检查航线名称、航线文件
                            if (waylineName.isBlank()) {
                                ViewUtil.showToast(context, context.getString(R.string.wpWarnWaylineName))
                                return@launch
                            }
                            if (waylineFile == null || waylineFile?.exists() != true) {
                                ViewUtil.showToast(context, context.getString(R.string.wpWarnWaylineFile))
                                return@launch
                            }
                            if (needChoiceHighMode && waylineHighMode == null) {
                                ViewUtil.showToast(context, context.getString(R.string.wpWarnWaylineHighMode))
                                return@launch
                            }
                            // 验证保存航线数据
                            val result = withContext(Dispatchers.IO){
                                waypointMissionVm.checkAndSaveWayline(waylineFile!!, waylineName, waylineHighMode)
                            }
                            if (!result.isSuccess) {
                                ViewUtil.showToast(context, result.errorMsg)
                                return@launch
                            }
                            // 后续操作（展示航线信息等）
                            ViewUtil.showToast(context, context.getString(R.string.wpWaylineImportSuccess))
                            // 显示航线
                            waypointMissionVm.setOrCleanWaypointId(result.data)
                            waylineFile = null
                            waylineName = ""
                            openWaylineImport = false
                        }

                    }) {
                    Text(text = stringResource(id = R.string.commonConfirm))
                }
            },
            dismissButton = {
                OutlinedButton(
                    shape = RoundedCornerShape(4.dp),
                    onClick = {
                        openWaylineImport = false
                    }) {
                    Text(text = stringResource(id = R.string.commonCancel),color = Color.White)
                }
            },
            title = { Text(text = stringResource(id = R.string.wpWaylineImportTitle), color = Color.White) },
            text = {
                Column {
                    ConfigOneColumn(label = stringResource(id = R.string.wpWaylineImportWaylineName)) {
                        BasicTextField(
                            modifier = Modifier
                                .fillMaxWidth(0.8f)
                                .height(32.dp)
                                .border(1.dp, Color.White, shape = RoundedCornerShape(4.dp))
                                .padding(4.dp, 8.dp),
                            value = waylineName,
                            onValueChange = {
                                waylineName = it
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Done
                            ),
                            textStyle = TextStyle.Default.copy(color = Color.White),
                            cursorBrush = SolidColor(Color.White)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    ConfigOneColumn(label = stringResource(id = R.string.wpWaylineFile)) {
                        Column(modifier = Modifier.fillMaxWidth(0.8f),
                            horizontalAlignment = Alignment.End
                            ) {
                            Button(
                                enabled = !readingHeightMode,
                                modifier = Modifier
                                    .padding(0.dp)
                                    .height(32.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(android.graphics.Color.parseColor("#ff1e79fe"))),
                                shape = RoundedCornerShape(4.dp),
                                contentPadding = PaddingValues(6.dp),
                                onClick = {
                                    launcher.launch("*/*")
                                }) {
                                Text(stringResource(id = R.string.wpWaylineImportWaylineChoice))
                            }
                            waylineFile?.path?.let{
                                val pathAr = it.split("/")
                                val fileName = pathAr.get(pathAr.size-1)
                                Text(fileName)
                            }
                        }

                    }
                    // 导入时显示高度模式

                    if (needChoiceHighMode) {
                        ConfigOneColumn(label = stringResource(id = R.string.wpHighMode)) {
                            Box(modifier = Modifier.fillMaxWidth(0.8f), contentAlignment = Alignment.CenterEnd) {
                                ExposedDropdownMenuBox(
                                    modifier = Modifier.border(1.dp, Color.White, shape = RoundedCornerShape(4.dp)),
                                    expanded = highModeChoiceOpen,
                                    onExpandedChange = { highModeChoiceOpen = it }) {


                                    BasicTextField( modifier = Modifier
                                        .menuAnchor()
                                        .height(28.dp)
                                        .padding(6.dp)
                                        .align(Alignment.CenterEnd),
                                        readOnly = true,
                                        value = waypointMissionVm.highModeToLabel(waylineHighMode), onValueChange = {},
                                        textStyle = TextStyle.Default.copy(color = Color.White)
                                    )
                                    Icon(
                                        Icons.Filled.ArrowDropDown,
                                        null,
                                        Modifier
                                            .rotate(if (highModeChoiceOpen) 180f else 0f)
                                            .align(Alignment.CenterEnd),
                                        tint = Color.White
                                    )

                                    MaterialTheme (colorScheme = lightColorScheme(
//                            surface = Color(0xee141414))
                                        surface = Color.Transparent),

                                        ){
                                        ExposedDropdownMenu(
                                            modifier = Modifier
                                                .border(
                                                    1.dp,
                                                    Color.White,
                                                    shape = RoundedCornerShape(4.dp)
                                                )
                                                .background(Color(0xee141414)),
                                            expanded = highModeChoiceOpen,
                                            onDismissRequest = { highModeChoiceOpen = false },
                                        ) {
                                            DropdownMenuItem(

                                                colors = MenuDefaults.itemColors().copy(
                                                    textColor = Color(0xffd5d5d5),
                                                ),
                                                text = { Text(MissionImportHeightMode.RELATIVE.name) },
                                                onClick = {
                                                    waylineHighMode = MissionImportHeightMode.RELATIVE
                                                    highModeChoiceOpen = false
                                                },
                                                contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                                            )
                                            DropdownMenuItem(
                                                colors = MenuDefaults.itemColors().copy(
                                                    textColor = Color(0xffd5d5d5),
                                                ),
                                                text = { Text(waypointMissionVm.highModeToLabel(MissionImportHeightMode.EGM96)) },
                                                onClick = {
                                                    waylineHighMode = MissionImportHeightMode.EGM96
                                                    highModeChoiceOpen = false
                                                },
                                                contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                                            )
                                            DropdownMenuItem(
                                                colors = MenuDefaults.itemColors().copy(
                                                    textColor = Color(0xffd5d5d5),
                                                ),
                                                text = { Text(MissionImportHeightMode.WGS84.name) },
                                                onClick = {
                                                    waylineHighMode = MissionImportHeightMode.WGS84
                                                    highModeChoiceOpen = false
                                                },
                                                contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                                            )

                                        }
                                    }
                                }
                            }
                        }
                    } else if (waylineFile != null) {
                        ConfigOneColumn(label = stringResource(id = R.string.wpHighMode)) {
                            val waylineHighModeStr = when(waylineHighMode) {
                                MissionImportHeightMode.RELATIVE -> "RET"
                                MissionImportHeightMode.WGS84 -> "ASL"
                                else -> ""
                            }
                            Text(waylineHighModeStr,
                                color = Color.White.copy(alpha = 0.8f))
                        }
                    }

                }
            }
        )
    }
}

@Composable
fun WaypointListItem(item: WaylineDTO, waypointMissionVm: WaypointMissionVm = WaypointMissionVmLocal.current) {
    val contentColor = Color(android.graphics.Color.parseColor("#ff8d8d8d"))
    val navController = NavControllerAmbient.current;

    // 当前选中的航线id
    val waypointId by waypointMissionVm.waypointId.collectAsState()

    val waylineLibType by waypointMissionVm.waylineLibType.observeAsState("cloud")
    var reviewOpen by remember(item.waylineID) { mutableStateOf(false) }
    val localKmz = item.localFile?.takeIf { it.endsWith(".kmz", ignoreCase = true) }
    if (reviewOpen && localKmz != null) {
        WaylineFileReview(storedFile = File(localKmz), name = item.waylineName, onClose = { reviewOpen = false })
    }

    var isCloudWaylineCached by remember(item.waylineID) { mutableStateOf(false) }
    LaunchedEffect(item.waylineID, waylineLibType) {
        isCloudWaylineCached = waylineLibType == "cloud" && waypointMissionVm.isCloudWaylineCached(item.waylineID)
    }

    val coroutineScope = rememberCoroutineScope()

    val context = LocalContext.current


    Surface(
        modifier =
        if (waypointId == item.waylineID) {
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(Color(android.graphics.Color.parseColor("#ff1a1a1a")))
                .border(1.dp, Color.White)
                .padding(8.dp)
                .clickable {
                    waypointMissionVm.setOrCleanWaypointId(item)
                }
        } else {
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(Color(android.graphics.Color.parseColor("#ff1a1a1a")))
                .padding(8.dp)
                .clickable {
                    waypointMissionVm.setOrCleanWaypointId(item)
                }
        }
        ,
        color = Color(android.graphics.Color.parseColor("#ff1a1a1a"))
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.weight(6f),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.uav_ic_air_line),
                        contentDescription = "航点航线",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = item.waylineName, color = Color.White)
                }
                if (waylineLibType == "cache" && localKmz != null) {
                    TextButton(onClick = { reviewOpen = true }) { Text(stringResource(R.string.wpReviewFile)) }
                }
                Spacer(modifier = Modifier.height(8.dp))

                if (waylineLibType == "cloud" || waylineLibType == "cache") {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row() {
                        Row(modifier = Modifier.weight(1f)) {
                            Icon(
                                painter = painterResource(id = dji.v5.ux.R.drawable.uxsdk_ic_setting_drone_active),
                                contentDescription = "drone",
                                tint = contentColor,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (item.uavType.isNotBlank()) item.uavType else "--",
                                color = contentColor,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 10.sp
                                )
                            )
                        }
                        Row(modifier = Modifier.weight(1f)) {
                            Icon(
                                painter = painterResource(id = dji.v5.ux.R.drawable.uxsdk_ic_setting_camera_active),
                                contentDescription = "drone",
                                tint = contentColor,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (item.payloadType !== null && item.payloadType!!.isNotBlank()) item.payloadType!! else "--",
                                color = contentColor,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 10.sp
                                )
                            )
                        }
                        Row(modifier = Modifier.weight(1f)) {
                            Icon(
                                painter = painterResource(id = R.drawable.high_mode_icon),
                                contentDescription = "highMode",
                                tint = contentColor,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if(item.waylineHighMode == MissionImportHeightMode.RELATIVE.name) "ALT" else "ASL",
                                color = contentColor,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 10.sp
                                )
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row() {
                            Text("更新时间:",color = contentColor,style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 10.sp
                            ))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = item.updateTime?.replace("T"," ") ?: "",
                                color = contentColor,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 10.sp
                                )
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row() {
                            Icon(
                                painter = painterResource(id = R.drawable.uav_ic_wayline_uav),
                                contentDescription = "uav",
                                tint = contentColor,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "--",
                                color = contentColor,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 10.sp
                                )
                            )
                        }
                        Row() {
                            Icon(
                                painter = painterResource(id = R.drawable.uav_ic_wayline_distance),
                                contentDescription = "distance",
                                tint = contentColor,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${item.waylineDistance} m",
                                color = contentColor,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 10.sp
                                )
                            )
                        }

                        Row() {
                            Icon(
                                painter = painterResource(id = R.drawable.uav_ic_wayline_clock),
                                contentDescription = "clock",
                                tint = contentColor,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            var timeMinute = item.waylineExecTime / 60;
                            var timeSecond = item.waylineExecTime % 60;
                            Text(
                                text = (if (timeMinute > 0) "$timeMinute m" else "") + "$timeSecond s",
                                color = contentColor,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 10.sp
                                )
                            )
                        }

                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row() {
                        Row(modifier = Modifier.weight(1f)) {
                            Icon(
                                painter = painterResource(id = dji.v5.ux.R.drawable.uxsdk_ic_setting_drone_active),
                                contentDescription = "drone",
                                tint = contentColor,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (item.uavType.isNotBlank()) item.uavType else "--",
                                color = contentColor,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 10.sp
                                )
                            )
                        }
                        Row(modifier = Modifier.weight(1f)) {
                            Icon(
                                painter = painterResource(id = dji.v5.ux.R.drawable.uxsdk_ic_setting_camera_active),
                                contentDescription = "drone",
                                tint = contentColor,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (item.payloadType !== null && item.payloadType!!.isNotBlank()) item.payloadType!! else "--",
                                color = contentColor,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 10.sp
                                )
                            )
                        }
                    }
                }
            }


                Column(
                    modifier = Modifier
                        .weight(1.2f)
                        .height(68.dp),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
//                    if (waypointId == item.waylineID) {
                        if (waylineLibType == "cloud") {
                            Box(modifier = Modifier
                                .size(42.dp, 30.dp)
                                .clickable {
                                    coroutineScope.launch {
                                        if (isCloudWaylineCached) {
                                            if (waypointMissionVm.clearCloudWaylineCache(item.waylineID)) {
                                                isCloudWaylineCached = false
                                                ViewUtil.showToast(context, "已清除本地缓存")
                                            } else {
                                                ViewUtil.showToast(context, "清除本地缓存失败")
                                            }
                                        } else {
                                            val saveResult = waypointMissionVm.waylineSaveLocal(item)
                                            if (saveResult.isSuccess) {
                                                isCloudWaylineCached = true
                                                ViewUtil.showToast(context, context.getString(R.string.WaylineSaved))
                                            } else {
                                                ViewUtil.showToast(context, saveResult.errorMsg)
                                            }
                                        }
                                    }
                                }){
                                if (isCloudWaylineCached) {
                                    Icon(
                                        modifier = Modifier.size(16.dp),
                                        painter = painterResource(id = R.drawable.ic_cloud_wayline_clear),
                                        contentDescription = "清除本地缓存",
                                        tint = Color.White
                                    )
                                } else {
                                    Icon(
                                        modifier = Modifier.size(14.dp),
                                        painter = painterResource(id = R.drawable.ic_file_download),
                                        contentDescription = "下载到本地",
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                        if (waylineLibType != "cloud") {
                            var waitDeleteId by remember(item.waylineID) { mutableStateOf<String?>(null) }
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .background(if (waitDeleteId == item.waylineID) Color.Red else Color.Transparent)
                                    .padding(8.dp)
                                    .clickable {
                                        if (waitDeleteId == item.waylineID) {
                                            waitDeleteId = null
                                            waypointMissionVm.deleteLocalWayline(item.waylineID)
                                        } else {
                                            waitDeleteId = item.waylineID
                                        }
                                    },
                            ) {
                                Icon(
                                    modifier = Modifier.size(14.dp),
                                    imageVector = Icons.Outlined.Delete, contentDescription = "删除",
                                    tint = Color.White
                                )
                            }
                        }
//                    }








                }


        }

    }
    Spacer(modifier = Modifier.height(4.dp))
}

@Composable
fun WaypointLoadMoreItem() {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp),
        color = Color.Transparent
    ) {
        Text(
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
            text = stringResource(id = R.string.commonNoMore),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
            color = Color(android.graphics.Color.parseColor("#bbcccccc"))
        )
    }
}

