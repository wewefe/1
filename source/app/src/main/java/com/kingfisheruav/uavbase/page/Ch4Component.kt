package com.kingfisheruav.uavbase.page

import android.content.res.Configuration
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.formatter.ValueFormatter
import com.github.mikephil.charting.interfaces.datasets.ILineDataSet
import com.kingfisheruav.uavbase.BaseInfoVmLocal
import com.kingfisheruav.uavbase.MainActivity
import com.kingfisheruav.uavbase.MainVmLocal
import com.kingfisheruav.uavbase.PayloadInfoVmLocal
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.db.entity.LocalMetharenDO
import com.kingfisheruav.uavbase.db.entity.LocalMetharenHistoryDO
import com.kingfisheruav.uavbase.db.entity.WaypointRecordDO
import com.kingfisheruav.uavbase.models.historyMetrics
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.MethaneCaptureMode
import com.kingfisheruav.uavbase.utils.MapUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun ch4ChartBox(dragHandle: Modifier) {
    val payloadInfoVm = PayloadInfoVmLocal.current
    val context = LocalContext.current
    val methaneHealth by payloadInfoVm.methaneHealth.collectAsStateWithLifecycle()

    // 图表数据
    val lineChartDataCh4 by payloadInfoVm.lineChartDataCh4.observeAsState(initial = emptyList());
    val lineChartDataCd by payloadInfoVm.lineChartDataCd.observeAsState(initial = emptyList());

    var lineChart by remember { mutableStateOf<LineChart?>(null) }
    val mainScope = MainScope()


    // 图标配置
    val lineChartKey = remember {mutableStateListOf<String>("ch4","cd")}

    LaunchedEffect(Unit) {
        // 数据有变化则重新生成Linedata
        lineChart = LineChart(context).apply {
            legend.isEnabled = false
            legend.textColor = android.graphics.Color.WHITE
            description = null
            xAxis.isEnabled = false

            axisRight.isEnabled = false
            axisLeft.textColor = MethanePanelSecondary.toArgb()
            axisLeft.gridColor = MethanePanelOutline.copy(alpha = 0.32f).toArgb()
            axisLeft.axisLineColor = MethanePanelOutline.toArgb()
            axisLeft.axisMinimum = 0f

            val lineDataList = mutableListOf<ILineDataSet>()
            lineChartKey.forEach {
                if (it == "ch4") {
                    lineDataList.add(LineDataSet(lineChartDataCh4, context.getString(R.string.charCh4)).apply{
                        color = MethaneConcentrationColor.toArgb()
                        valueTextSize = 0f
                        circleRadius = 1f
                        setCircleColor(android.graphics.Color.parseColor("#66ffffff"))
                        setDrawCircleHole(false)
                        lineWidth = 1f
                    })
                } else if (it == "cd") {
                    lineDataList.add( LineDataSet(lineChartDataCd, context.getString(R.string.charCd)).apply{
                        color = MethaneLightColor.toArgb()
                        valueTextSize = 0f
                        circleRadius = 1f
                        setCircleColor(android.graphics.Color.parseColor("#66ffffff"))
                        setDrawCircleHole(false)
                        lineWidth = 1f
                    })
                }
            }
            val lineData = LineData(lineDataList)
            data = lineData

            setPinchZoom(false)
            isDoubleTapToZoomEnabled = false
            invalidate()
        }
        snapshotFlow { lineChartKey.toList() }
            .collect { newList ->
                mainScope.launch {
                    if (lineChart != null) {
                        val lineDataList = mutableListOf<ILineDataSet>()
                        lineChartKey.forEach {
                            if (it == "ch4") {
                                lineDataList.add(LineDataSet(lineChartDataCh4, context.getString(R.string.charCh4)).apply{
                                    color = MethaneConcentrationColor.toArgb()
                                    valueTextSize = 0f
                                    circleRadius = 1f
                                    setCircleColor(android.graphics.Color.parseColor("#66ffffff"))
                                    setDrawCircleHole(false)
                                    lineWidth = 1f
                                })
                            } else if (it == "cd") {
                                lineDataList.add( LineDataSet(lineChartDataCd, context.getString(R.string.charCd)).apply{
                                    color = MethaneLightColor.toArgb()
                                    valueTextSize = 0f
                                    circleRadius = 1f
                                    setCircleColor(android.graphics.Color.parseColor("#66ffffff"))
                                    setDrawCircleHole(false)
                                    lineWidth = 1f
                                })
                            }
                        }
                        lineChart!!.data = LineData(lineDataList)

                        lineChart!!.invalidate()
                    }

                }

            }

    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().height(24.dp).then(dragHandle).padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(methaneHealth.message(context).ifEmpty { stringResource(R.string.flight_chart) }, color = Color.White, fontSize = 12.sp, maxLines = 1)
            Icon(painterResource(R.drawable.icon_drag_24), contentDescription = null,
                tint = Color.White, modifier = Modifier.size(16.dp))
        }
        Column(Modifier.fillMaxWidth().weight(1f)) {
            if (lineChart != null) {
                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                    ,
                    factory = {
                        lineChart!!
                    })
                Row(Modifier.padding(start = 26.dp, bottom = 2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable {
                        if (lineChartKey.contains("ch4")) {
                            lineChartKey.remove("ch4")
                        } else {
                            lineChartKey.add("ch4")
                        }
                    }) {
                        Box(modifier = Modifier.size(10.dp).background(MethaneConcentrationColor.copy(
                            alpha = if ("ch4" in lineChartKey) 1f else 0.2f))) {

                        }
                        Text(context.getString(R.string.charCh4), color = if(!lineChartKey.contains("ch4")) Color.White.copy(0.3f) else Color.White, fontSize = 12.sp)
                    }
                    Spacer(Modifier.width(20.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable {
                        if (lineChartKey.contains("cd")) {
                            lineChartKey.remove("cd")
                        } else {
                            lineChartKey.add("cd")
                        }
                    }){
                        Box(modifier = Modifier.size(10.dp).background(MethaneLightColor.copy(
                            alpha = if ("cd" in lineChartKey) 1f else 0.2f))) {
                        }
                        Text(context.getString(R.string.charCd), color = if(!lineChartKey.contains("cd")) Color.White.copy(0.3f) else Color.White, fontSize = 12.sp)
                    }
                }
            }
        }

    }

    LaunchedEffect(lineChartDataCh4, lineChartDataCd) {
        if (lineChart != null) {
            val lineDataList = mutableListOf<ILineDataSet>()
            lineChartKey.forEach {
                if (it == "ch4") {
                    lineDataList.add(LineDataSet(lineChartDataCh4, context.getString(R.string.charCh4)).apply{
                        color = MethaneConcentrationColor.toArgb()
                        valueTextSize = 0f
                        circleRadius = 1f
                        setCircleColor(android.graphics.Color.parseColor("#66ffffff"))
                        setDrawCircleHole(false)
                        lineWidth = 1f
                    })
                } else if (it == "cd") {
                    lineDataList.add( LineDataSet(lineChartDataCd, context.getString(R.string.charCd)).apply{
                        color = MethaneLightColor.toArgb()
                        valueTextSize = 0f
                        circleRadius = 1f
                        setCircleColor(android.graphics.Color.parseColor("#66ffffff"))
                        setDrawCircleHole(false)
                        lineWidth = 1f
                    })
                }
            }
            lineChart!!.data = LineData(lineDataList)

            lineChart!!.invalidate()
        }

    }


//    LaunchedEffect(Unit) {
//        mainScope.launch {
//            lineChart = LineChart(context).apply {
//                val dataSetCh4 = LineDataSet(lineChartDataCh4, context.getString(R.string.charCh4)).apply{
//                    color = android.graphics.Color.parseColor("#f46d53")
//                    valueTextSize = 0f
//                    circleRadius = 1f
//                    setCircleColor(android.graphics.Color.parseColor("#66ffffff"))
//                    setDrawCircleHole(false)
//                    lineWidth = 1f
//                }
//
//                val dataSetCd = LineDataSet(lineChartDataCd, context.getString(R.string.charCd)).apply{
//                    color = android.graphics.Color.parseColor("#62d9ab")
//                    valueTextSize = 0f
//                    circleRadius = 1f
//                    setCircleColor(android.graphics.Color.parseColor("#66ffffff"))
//                    setDrawCircleHole(false)
//                    lineWidth = 1f
//                }
//                legend.textColor = android.graphics.Color.WHITE
//                description = null
//                xAxis.isEnabled = false
//
//                axisRight.isEnabled = false
//                axisLeft.textColor = android.graphics.Color.WHITE
//                axisLeft.axisMinimum = 0f
//                val lineData = LineData(dataSetCh4, dataSetCd)
//                data = lineData
//
//                setPinchZoom(false)
//                isDoubleTapToZoomEnabled = false
//                invalidate()
//            }
//        }
//    }
}

@Composable
fun ch4HistoryBox() {
    val scope = rememberCoroutineScope()
    val payloadInfoVm = PayloadInfoVmLocal.current
    val mainVm = MainVmLocal.current;
    val context = LocalContext.current

    var baseInfoVm = BaseInfoVmLocal.current;
    // 分批数据数量
    val onePageSize = 50

    var panelVisible by remember { mutableStateOf(true) }
    var offsetX by remember { mutableStateOf(0.dp) }
    val animatedOffsetX by animateDpAsState(targetValue = offsetX,animationSpec = tween(
        durationMillis = 300, // 动画持续时间
        easing = LinearOutSlowInEasing // 缓动函数
    ))

    // 默认取所有数据，分页按20000取
    val historyDataPageSize = 20000
    // 是否数据已到底
    var dataHasNotMore by remember { mutableStateOf(false) }
    // 是否在请求接口中
    val apiRequesting by payloadInfoVm.apiRequesting.observeAsState(initial = false);
    // 请求进度
    val apiRequestProcess by payloadInfoVm.apiRequestProcess.observeAsState(initial = 0f);
    // 是否数据已到底
    var dataHasNotMoreHistory by remember { mutableStateOf(false) }

    val showCh4History by payloadInfoVm.showCh4History.observeAsState(initial = false);

    // 数据分页
    var historyRecordPage by remember { mutableIntStateOf(1) }
    // 滚动状态
    val listState = rememberLazyListState()
    // 历史数据
    var dataList by remember { mutableStateOf(listOf<LocalMetharenHistoryDO>()) }

    // 历史数据关联的航线数据
    var waypointRecordMap = remember { mutableStateMapOf<String, List<WaypointRecordDO>>() }

    // 历史数据详情-历史数据对象
    var currentHistory by remember { mutableStateOf<LocalMetharenHistoryDO?>(null) }
    var currentHistoryDataAllList by remember { mutableStateOf(listOf<LocalMetharenDO>()) }
    // 历史数据详情-数据列表
    var currentHistoryDataList by remember { mutableStateOf(listOf<LocalMetharenDO>()) }
    // 详细数据分页
    var historyRecordDataPage by remember { mutableIntStateOf(1) }
    // 数据详情展示方式列表  list表格， chart图表
    var historyDataShowType by remember { mutableStateOf("list") }

    var historyDataType by remember { mutableStateOf("all") }
    // 是否导出中状态
    val historyExportStatus by payloadInfoVm.historyExportStatus.observeAsState(initial = false);
    // 导出进度
    val historyExportProgress by payloadInfoVm.historyExportProgress.observeAsState(initial = 0);

    // 是否显示清除全部历史数据的提醒
    var showCleanAllHistoryRemind by remember { mutableStateOf(false) }
    // 是否是实际位置
    val methaneUseRealPosition by payloadInfoVm.methaneUseRealPosition.collectAsStateWithLifecycle()
    // 显示导出选项，选择导出类型
    var showExportSelectView by remember { mutableStateOf(false) }

    var openDocumentTreeType by remember { mutableStateOf<Int?>(null) }
    val openDocumentTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.let {
            if (openDocumentTreeType == 1) {
                // 将Uri传递给ViewModel
                scope.launch(Dispatchers.IO) {
                    payloadInfoVm.exportHistory(it, context as MainActivity)
                    openDocumentTreeType = null
                }

            }
        }
    }
    LaunchedEffect(dataList) {
        if (dataList.isNotEmpty() && payloadInfoVm.remindTaskVersion.value?.isNotBlank() == true) {
            dataList.forEach {
                if (it.versionKey == payloadInfoVm.remindTaskVersion.value) {
                    currentHistory = it
                    payloadInfoVm.setRemindTaskVersion(null)
                }
            }
        }
    }
    fun exportData(currentHistory:LocalMetharenHistoryDO, currentHistoryDataList:List<LocalMetharenDO>,exportType:String) {
        payloadInfoVm.exportHistory = currentHistory
        payloadInfoVm.exportHistoryDataList = currentHistoryDataList
        payloadInfoVm.exportType = exportType
        openDocumentTreeType = 1
        openDocumentTreeLauncher.launch(null)
    }

    /**
     * 处理历史记录关联的航线数据
     */
    fun handleWaypointRecord(historyList: List<LocalMetharenHistoryDO>) {
        if (historyList.isEmpty()) {
            return;
        }

        scope.launch(Dispatchers.IO) {
            val versionKeys = mutableListOf<String>();
            historyList.forEach {
                if (it.versionKey.isNullOrBlank()) {
                    return@forEach
                }
                versionKeys.add(it.versionKey)
            }
            val result = baseInfoVm.waypointRecordList(versionKeys)
            waypointRecordMap.putAll(result.groupBy { it.versionKey })
        }

    }

    LaunchedEffect(listState) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo }.filter{

            val totalItems = listState.layoutInfo.totalItemsCount
            val lastVisibleItemIndex = it.lastOrNull()?.index ?: -1
            totalItems > 0 && lastVisibleItemIndex >= totalItems - 10
        }.distinctUntilChanged()
            .debounce(300)
            .collectLatest{
            AppLog.i("listState", "distinct aaa ${it.size}")
                if (currentHistory != null) {
                    // 加载详细数据
                    if (dataHasNotMoreHistory) {
                        return@collectLatest
                    }
                    // 开始请求
                    payloadInfoVm.startApiRequesting()
                    // 加载更多航线数据
                    historyRecordDataPage += 1
                    val newDataList =
                        payloadInfoVm.loadMoreHistoryInfoLocal(currentHistory!!.versionKey!!, historyDataType == "alarm", historyRecordDataPage, historyDataPageSize)
                    currentHistoryDataList = currentHistoryDataList + payloadInfoVm.adjustDbData(newDataList)
                    if (newDataList.size != historyDataPageSize) {
                        dataHasNotMoreHistory = true
                    }
                    payloadInfoVm.delayStopApiRequesting()
                } else {
                    if (!dataHasNotMore && dataList.size >= historyRecordPage * onePageSize) {
                        historyRecordPage += 1
                    }
                }
        }
    }
    LaunchedEffect(key1 = currentHistory) {
        if (currentHistory != null) {
            // 定义是查看历史状态
            currentHistoryDataAllList = payloadInfoVm.adjustDbData(payloadInfoVm.loadMoreHistoryInfoLocal(
                currentHistory!!.versionKey!!,
                historyDataType == "alarm",
                historyRecordDataPage,
                historyDataPageSize
            ))
            MapUtils.clearMapAddMarker()
            MapUtils.clearDrawTilesMap()
//            MapUtils.drawTilesMap.clear()
            payloadInfoVm.drawHistoryToMapHandle(currentHistory!!,currentHistoryDataAllList.toList(), context)
//            drawHistoryToMap(currentHistory!!,currentHistoryDataAllList, context, payloadInfoVm)
            launch{
                mainVm.mapDataStatus.value = 2
                mainVm.mapDataObj = currentHistory
                mainVm.clearMapData()
                mainVm.addMapData(currentHistoryDataAllList)
//                mainVm.mapDataList.clear()
//                mainVm.mapDataList.addAll(currentHistoryDataAllList)
//                payloadInfoVm.drawTilesMap.clear()
            }
        } else {
            currentHistoryDataAllList = mutableListOf()
            historyDataShowType = "list"
            historyDataType = "all"
            historyRecordDataPage = 1
            currentHistoryDataList = mutableListOf()
            listState.scrollToItem(scrollOffset = 0, index = 0)
            MapUtils.clearMapAddMarker()

            launch{
                mainVm.mapDataStatus.value = 1
                mainVm.mapDataObj = null
                mainVm.clearMapData()
//                mainVm.mapDataList.clear()
                MapUtils.clearDrawTilesMap()
//                MapUtils.drawTilesMap.clear()
            }
        }
    }

    LaunchedEffect(currentHistory,historyDataType) {
        if (currentHistory != null) {
            scope.launch {
                payloadInfoVm.startApiRequesting()
                // 加载历史数据详情的初始化数据，第一页
                historyRecordDataPage = 1
                currentHistoryDataList =
                    payloadInfoVm.adjustDbData(payloadInfoVm.loadMoreHistoryInfoLocal(
                        currentHistory!!.versionKey!!,
                        historyDataType == "alarm",
                        historyRecordDataPage,
                        historyDataPageSize
                    ))
                if (currentHistoryDataList.size != historyDataPageSize) {
                    dataHasNotMoreHistory = true
                }
                payloadInfoVm.delayStopApiRequesting()


            }
            scope.launch {
                listState.scrollToItem(scrollOffset = 0, index = 0)
            }
        } else {
            historyDataShowType = "list"
            historyDataType = "all"
            historyRecordDataPage = 1
            currentHistoryDataList = mutableListOf()
            listState.scrollToItem(scrollOffset = 0, index = 0)

        }
    }

    LaunchedEffect(showCh4History, panelVisible, currentHistory == null, historyRecordPage) {
        if (showCh4History != true || !panelVisible || currentHistory != null) return@LaunchedEffect
        val limit = historyRecordPage * onePageSize
        var waypointVersions: List<String?>? = null
        payloadInfoVm.observeLocalHistory(limit + 1).collect { rows ->
            dataList = rows.take(limit)
            dataHasNotMore = rows.size <= limit
            val flightRows = dataList.filter { it.captureMode != MethaneCaptureMode.STATIC }
            val versions = flightRows.map { it.versionKey }
            if (versions != waypointVersions) {
                handleWaypointRecord(flightRows)
                waypointVersions = versions
            }
        }
    }
    val timeFormatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
    if (historyExportStatus == true) {
        AlertDialog(
            containerColor = Color(android.graphics.Color.parseColor("#ff1b1c20")),
            onDismissRequest = { },
            title = {
                Text(
                    when(payloadInfoVm.exportType){
                        "sourceDataCsv" -> "Source Data Csv"
                        "sourceData" -> "Source Data"
                        "exportPdf" -> "Export Excel"
                        "exportWord" -> "Export Word "
                        else -> "History Data "
                    }+stringResource(id = R.string.ch4historyInfoExportTitle),
                    color = Color.White
                )
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween){
                        Text(stringResource(id = R.string.appUpdateProgress), color = Color(0xffeeeeee))

                        Text(stringResource(id = R.string.commonCancel), color = Color(0xff2196F3), fontSize = 10.sp,modifier = Modifier.clickable{
                            scope.launch(Dispatchers.IO) {
                                payloadInfoVm.cancelExporting()
                            }
                        })
                    }
                    Text("${historyExportProgress}%", color = Color(0xffeeeeee))
                    LinearProgressIndicator(
                        progress = { historyExportProgress.toFloat()/100 },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = Color.Green,
                        trackColor = Color.Black,
                    )
                }
            },
            confirmButton = {
            },
            dismissButton = {
            }
        )
    }

    AnimatedVisibility(
        visible = showCh4History,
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
                .offset(x = animatedOffsetX)
                .background(Color(android.graphics.Color.parseColor("#ef151515")))
        ) {
            Image(
                painterResource(if(panelVisible) R.drawable.mission_ic_edit_panel_collapse_btn else R.drawable.mission_ic_edit_panel_expand_btn),
                contentDescription = "关闭隐藏", modifier = Modifier.align(Alignment.CenterStart).offset(x = -16.dp).clip(shape = RectangleShape).clickable {
                    if (panelVisible) {
                        panelVisible = false
                        offsetX = 320.dp
                    } else {
                        panelVisible = true
                        offsetX = 0.dp
                    }
                })
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(modifier = Modifier) {
                        if (currentHistory != null) {
                            IconButton(onClick = {
                                currentHistory = null
                                currentHistoryDataList = listOf()
                                dataHasNotMoreHistory = false
                                scope.launch {
                                    listState.scrollToItem(scrollOffset = 0, index = 0)
                                }
                            }) {
                                Icon(
                                    Icons.Default.KeyboardArrowLeft,
                                    contentDescription = "返回",
                                    tint = Color.White,
                                    modifier = Modifier
                                        .offset(x = (-14).dp)
                                        .size(30.dp)
                                )
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Text(
                            if (currentHistory != null) currentHistory?.createTime?.let {
                                timeFormatter.format(
                                    it
                                )
                            } + context.getString(R.string.ch4historyInfoTitle) else context.getString(R.string.ch4historyTitle),
                            color = Color.White,
                            style = MaterialTheme.typography.headlineSmall.copy(fontSize = if (currentHistory != null) 12.sp else 14.sp)
                        )
                        // 清除全部历史数据
                        Icon(painter = painterResource(R.drawable.ic_clean_btn),
                            tint = Color(0x66ff0000),contentDescription = "清除全部历史数据",
                            modifier = Modifier
                                .size(20.dp).clickable {
                                    // 显示清除全部数据的提醒
                                    showCleanAllHistoryRemind = true
                                })
                        if (showCleanAllHistoryRemind) {
                            AlertDialog(
                                containerColor = Color(android.graphics.Color.parseColor("#ff1b1c20")),
                                onDismissRequest = { showCleanAllHistoryRemind = false},
                                title = {
                                    Text(
                                        if(currentHistory != null) context.getString(R.string.clearCurrentHistory) else context.getString(R.string.clearAllHistory),
                                        color = Color.White
                                    )
                                },
                                text = {

                                },
                                confirmButton = {
                                    OutlinedButton(
                                        shape = RoundedCornerShape(4.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0x33ff0000),
                                            contentColor = Color.White
                                        ),
                                        onClick = {
                                           // 执行清理操作
                                            scope.launch(Dispatchers.IO) {
                                                payloadInfoVm.cleanHistory(currentHistory)
                                                scope.launch{
                                                    if (currentHistory != null) {
                                                        currentHistory = null
                                                        currentHistoryDataList = listOf()
                                                        dataHasNotMoreHistory = false

                                                        historyRecordPage = 1
                                                        dataList = listOf()
                                                        listState.scrollToItem(scrollOffset = 0, index = 0)
                                                    } else {
                                                        historyRecordPage = 1
                                                        currentHistory = null
                                                        dataList = listOf()
                                                    }

                                                }
                                            }
                                            showCleanAllHistoryRemind = false
                                        }
                                    ) {
                                        Text(text = stringResource(id = R.string.commonConfirm), color = Color.White)
                                    }
                                },
                                dismissButton = {
                                    OutlinedButton(
                                        shape = RoundedCornerShape(4.dp),
                                        onClick = {
                                            showCleanAllHistoryRemind = false
                                        }) {
                                        Text(text = stringResource(id = R.string.commonCancel), color = Color.White)
                                    }
                                }
                            )
                        }

                    }

                    IconButton(onClick = {
                        payloadInfoVm.setShowCh4History(false)
                    }) {
                        Icon(
                            Icons.Default.Close, contentDescription = "关闭", tint = Color.White,
                        )
                    }
                }
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color(android.graphics.Color.parseColor("#ff2a2a2a")))
                )
                if (apiRequesting) {
                    LinearProgressIndicator(
                        progress = apiRequestProcess,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp),
                        color = Color.Green.copy(alpha = 0.8f),
                        trackColor = Color.White.copy(alpha = 0.2f)
                    )
                } else {
                    Spacer(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                    )
                }
                if(currentHistory != null) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween){
                        Column(modifier = Modifier
                            .weight(1f)
                            .clickable {
                                historyDataShowType = "list"
                            }, horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                stringResource(id = R.string.ch4historyInfoList),color = Color.White,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp))
                            Spacer(modifier = Modifier.height(2.dp))
                            Spacer(modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(
                                    if (historyDataShowType == "list") Color.White else Color.White.copy(
                                        alpha = 0.22f
                                    )
                                ))
                        }
                        Column(modifier = Modifier
                            .weight(1f)
                            .clickable {
                                historyDataShowType = "chart"
                            },horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(stringResource(id = R.string.ch4historyInfoChart),color = Color.White,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp))
                            Spacer(modifier = Modifier.height(2.dp))
                            Spacer(modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(
                                    if (historyDataShowType == "chart") Color.White else Color.White.copy(
                                        alpha = 0.2f
                                    )
                                ))
                        }
                    }
                    if (historyDataShowType == "list") {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.Center) {
                                Text(
                                    stringResource(id = R.string.charCh4), color = Color.White,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                )
                            }
                            Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.Center) {

                                Text(
                                    stringResource(id = R.string.charCd), color = Color.White,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                )
                            }
                            Row(modifier = Modifier.weight(1.5f), horizontalArrangement = Arrangement.Center) {
                                Text(
                                    stringResource(id = R.string.ch4historyInfoTime), color = Color.White,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                )
                            }
                            Row(modifier = Modifier.weight(2f), horizontalArrangement = Arrangement.Center) {
                                Text(
                                    stringResource(id = R.string.ch4historyInfoPosition), color = Color.White,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }

                if (currentHistory != null) {
                    if (historyDataShowType == "list") {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(4.dp),
                            state = listState,
                        ) {
                            items(currentHistoryDataList) {
                                ch4HistoryDataListItem(it,methaneUseRealPosition)
                            }
                            if (dataHasNotMoreHistory) {
                                item {
                                    listNoMore()
                                }
                            }
                        }
                    } else {
                        Box(modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()) {
                            ch4HistoryChartData(currentHistory!!, currentHistoryDataAllList)
                        }
                    }
                    Row(modifier = Modifier
                        .height(36.dp)
                        .fillMaxWidth()
                        .background(Color(0xaa2a2a2a)),
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(4.dp, 0.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                            Row(modifier = Modifier
                                .fillMaxHeight()
                                .clickable {
                                    // 定义搜索全部数据
                                    historyDataType = "all"
                                }, verticalAlignment = Alignment.CenterVertically) {
                                Text("${context.getString(R.string.ch4historyInfoRecordNum)}:${currentHistory!!.totalNum ?: 0}",
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp)
                                )
                                if (historyDataType == "all") {
                                    Icon(imageVector = Icons.Default.Check, contentDescription = "",
                                        tint = Color.White, modifier = Modifier.size(10.dp))
                                }
                            }

                            Row(modifier = Modifier
                                .fillMaxHeight()
                                .clickable {
                                    // 定义搜索告警数据
                                    historyDataType = "alarm"
                                }, verticalAlignment = Alignment.CenterVertically) {
                                Text("${context.getString(R.string.ch4historyInfoAlarm)}:",
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp))
                                Text("${currentHistory!!.alarmNum ?: 0}",
                                    color = if (currentHistory!!.alarmNum != null && currentHistory!!.alarmNum!! > 0) Color.Red else Color.White,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp))
                                if (historyDataType == "alarm") {
                                    Icon(imageVector = Icons.Default.Check, contentDescription = "",
                                        tint = Color.White, modifier = Modifier.size(10.dp))
                                }
                            }

                           Row(modifier = Modifier.fillMaxHeight(), verticalAlignment = Alignment.CenterVertically){
                               Text("${context.getString(R.string.ch4historyInfoPhoto)}:${currentHistory!!.pictureNum ?: 0}",
                                   color = Color.White,
                                   style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp)
                               )
                           }
                        }
                        Row(modifier = Modifier
                            .width(30.dp)
                            .fillMaxHeight()
                            .clickable {
                                // 显示导出选项
                                showExportSelectView = true
//                                payloadInfoVm.exportCh4Data(
//                                    currentHistory!!,
//                                    currentHistoryDataList,
//                                    context
//                                )
                            }, verticalAlignment = Alignment.CenterVertically) {
                            Icon(painter = painterResource(id = R.drawable.baseline_download_for_offline_24),
                                contentDescription = "导出", tint = Color.White, modifier = Modifier.size(30.dp))
                            AnimatedVisibility(visible = showExportSelectView) {
                                Popup(
//                                    offset = IntOffset(x = -110, y = 100),
                                    properties = PopupProperties(
                                        focusable = true
                                    ),
                                    onDismissRequest = {
                                        showExportSelectView = false
                                    }
                                ) {
                                    Column(modifier = Modifier.width(120.dp).background(Color.Black.copy(0.9f),shape = RoundedCornerShape(4.dp))) {
                                        Text(stringResource(R.string.ch4historyExportSource), color = Color(0xff2c98e9),
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(6.dp).clickable {
                                                exportData(
                                                    currentHistory!!,
                                                    currentHistoryDataList,
                                                    "sourceData"
                                                )
                                            })
                                        HorizontalDivider()
                                        Text(stringResource(R.string.ch4historyExportPdf), color = Color(0xff2c98e9),
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(6.dp).clickable {
                                                exportData(
                                                    currentHistory!!,
                                                    currentHistoryDataList,
                                                    "exportPdf"
                                                )
                                            }
                                            )
                                        HorizontalDivider()
                                        Text(stringResource(R.string.ch4historyExportWord), color = Color(0xff2c98e9),
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(6.dp).clickable {
                                                exportData(
                                                    currentHistory!!,
                                                    currentHistoryDataList,
                                                    "exportWord"
                                                )
                                            }
                                        )
                                        HorizontalDivider()
                                        Text(stringResource(R.string.ch4historyExportSourceCsv), color = Color(0xff2c98e9),
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(6.dp).clickable {
                                                exportData(
                                                    currentHistory!!,
                                                    currentHistoryDataList,
                                                    "sourceDataCsv"
                                                )
                                            })
                                        HorizontalDivider()
                                        Text(stringResource(R.string.ch4historyExportScanPoint), color = Color(0xff2c98e9),
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(6.dp).clickable {
                                                exportData(
                                                    currentHistory!!,
                                                    currentHistoryDataList,
                                                    "scanPoint"
                                                )
                                            })
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(4.dp),
                        state = listState,
                    ) {
                        items(dataList, key = { it.historyId!! }) {
                            ch4HistoryListItem(it, waypointRecordMap) { historyRecordDTO ->
                                currentHistory = historyRecordDTO
                            }
                        }
                        if (dataHasNotMore) {
                            item {
                                listNoMore()
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 历史记录图表
 */
//@Preview(showBackground = true, backgroundColor = 0xff000000)
@Composable
fun ch4HistoryChartData(currentHistory:LocalMetharenHistoryDO, currentHistoryDataList:List<LocalMetharenDO>) {
    val context = LocalContext.current


    // 图表数据
    var lineChartDataCh4 =  remember { mutableStateListOf<Entry>()}
    var lineChartDataCd =  remember { mutableStateListOf<Entry>()}

    var lineChart by remember { mutableStateOf<LineChart?>(null) }
    val mainScope = MainScope()

    var tmpTimestamp: Long = 0L
    // 图标显示的数据key
    val lineChartKey = remember {mutableStateListOf<String>("ch4","cd")}


    Column(modifier = Modifier
        .fillMaxSize()) {
        if (lineChart != null) {
            AndroidView(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.5f),
                factory = {
                    lineChart!!
                })
            Row(Modifier.padding(start = 26.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable {
                    if (lineChartKey.contains("ch4")) {
                        lineChartKey.remove("ch4")
                    } else {
                        lineChartKey.add("ch4")
                    }
                }) {
                    Box(modifier = Modifier.size(10.dp).background(if(!lineChartKey.contains("ch4")) Color(0x33f46d53) else Color(0xfff46d53))) {

                    }
                    Text(context.getString(R.string.charCh4), color = if(!lineChartKey.contains("ch4")) Color.White.copy(0.3f) else Color.White, fontSize = 12.sp)
                }
                Spacer(Modifier.width(20.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable {
                    if (lineChartKey.contains("cd")) {
                        lineChartKey.remove("cd")
                    } else {
                        lineChartKey.add("cd")
                    }
                }){
                    Box(modifier = Modifier.size(10.dp).background(if(!lineChartKey.contains("cd")) Color(0x3362d9ab) else Color(0xff62d9ab))) {
                    }
                    Text(context.getString(R.string.charCd), color = if(!lineChartKey.contains("cd")) Color.White.copy(0.3f) else Color.White, fontSize = 12.sp)
                }
            }
        }
    }


    LaunchedEffect(Unit) {
        mainScope.launch {
            lineChart = LineChart(context).apply {
                val dataSetCh4 = LineDataSet(lineChartDataCh4, context.getString(R.string.charCh4)).apply{
                    color = android.graphics.Color.parseColor("#f46d53")
                    valueTextSize = 0f
                    circleRadius = 1f
                    setCircleColor(android.graphics.Color.parseColor("#66ffffff"))
                    setDrawCircleHole(false)
                    setDrawCircles(false)
                    lineWidth = 1f
                }

                val dataSetCd = LineDataSet(lineChartDataCd, context.getString(R.string.charCd)).apply{
                    color = android.graphics.Color.parseColor("#62d9ab")
                    valueTextSize = 0f
                    circleRadius = 1f
                    setCircleColor(android.graphics.Color.parseColor("#66ffffff"))
                    setDrawCircleHole(false)
                    setDrawCircles(false)
                    lineWidth = 1f
                }
                legend.isEnabled = false
                legend.textColor = android.graphics.Color.WHITE
                description = null
                xAxis.isEnabled = true
                xAxis.position = XAxis.XAxisPosition.BOTTOM
                xAxis.setDrawGridLines(false)
                xAxis.textColor = android.graphics.Color.WHITE
                xAxis.valueFormatter = object:ValueFormatter() {
                    private val dateFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                    override fun getFormattedValue(value: Float): String {
                        return dateFormat.format(Date((value.toLong()+tmpTimestamp) * 1000))
                    }
                }
                xAxis.setLabelCount(6, true)

                axisRight.isEnabled = false
                axisLeft.textColor = android.graphics.Color.WHITE
                axisLeft.axisMinimum = 0f
                val lineData = LineData(dataSetCh4, dataSetCd)
                data = lineData

                setPinchZoom(false)
                isDoubleTapToZoomEnabled = false
                invalidate()
            }
        }

        mainScope.launch {
            if (currentHistoryDataList.size > 0) {
                var xIndex = 0f
                // 取第一个值做相对时间戳
                currentHistoryDataList.forEach {
                    if (xIndex == 0f) {
                        tmpTimestamp = it.createTime.time/1000
                    }
                    if (it.ch4 != null && it.cd != null) {
                        AppLog.i("timeshow", "oneTimeshow ${it.createTime} ${it.createTime.time}  ${it.createTime.time/1000}  ${(it.createTime.time/1000).toFloat()}")
                        lineChartDataCh4.add(
                            Entry((it.createTime.time/1000 - tmpTimestamp).toFloat(), it.ch4!!, it.createTime.time)
                        )
                        lineChartDataCd.add(
                            Entry((it.createTime.time/1000 - tmpTimestamp).toFloat(), it.cd!!, it.createTime.time)
                        )
                        xIndex+=1
                    }
                }
            }
//            payloadInfoVm.delayStopApiRequesting()
        }

        snapshotFlow { lineChartKey.toList() }
            .collect { newList ->
                mainScope.launch {
                    if (lineChart != null) {
                        val lineDataList = mutableListOf<ILineDataSet>()
                        lineChartKey.forEach {
                            if (it == "ch4") {
                                lineDataList.add(LineDataSet(lineChartDataCh4.toList(), context.getString(R.string.charCh4)).apply{
                                    color = android.graphics.Color.parseColor("#f46d53")
                                    valueTextSize = 0f
                                    circleRadius = 1f
                                    setCircleColor(android.graphics.Color.parseColor("#66ffffff"))
                                    setDrawCircleHole(false)
                                    setDrawCircles(false)
                                    lineWidth = 1.5f
                                })
                            } else if (it == "cd") {
                                lineDataList.add( LineDataSet(lineChartDataCd.toList(), context.getString(R.string.charCd)).apply{
                                    color = android.graphics.Color.parseColor("#62d9ab")
                                    valueTextSize = 0f
                                    circleRadius = 1f
                                    setCircleColor(android.graphics.Color.parseColor("#66ffffff"))
                                    setDrawCircleHole(false)
                                    setDrawCircles(false)
                                    lineWidth = 1.5f
                                })
                            }
                        }
                        lineChart!!.data = LineData(lineDataList)

                        lineChart!!.invalidate()
                    }

                }

            }

        snapshotFlow{lineChartDataCh4.toList()}.distinctUntilChanged().collectLatest {
            if (lineChart == null) {
                return@collectLatest
            }
            val dataSetCh4 = LineDataSet(lineChartDataCh4.toList(), context.getString(R.string.charCh4)).apply{
                color = android.graphics.Color.parseColor("#f46d53")
                valueTextSize = 0f
                circleRadius = 1f
                setCircleColor(android.graphics.Color.parseColor("#66ffffff"))
                setDrawCircleHole(false)
                setDrawCircles(false)
                lineWidth = 1.5f
            }

            val dataSetCd = LineDataSet(lineChartDataCd.toList(), context.getString(R.string.charCd)).apply{
                color = android.graphics.Color.parseColor("#62d9ab")
                valueTextSize = 0f
                circleRadius = 1f
                setCircleColor(android.graphics.Color.parseColor("#66ffffff"))
                setDrawCircleHole(false)
                setDrawCircles(false)
                lineWidth = 1.5f
            }
            lineChart!!.data = LineData(dataSetCh4, dataSetCd)

            lineChart!!.invalidate()
        }
    }

}

@Preview(showBackground = true, backgroundColor = 0xff000000,
    uiMode= Configuration.UI_MODE_NIGHT_YES,
    locale = "en")
@Composable
fun listNoMore() {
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

@Preview
@Composable
fun ch4HistoryDataListItemPreview() {
    ch4HistoryDataListItem(
        LocalMetharenDO(null,
        "","",1, Date(),
            ch4 = 1999.0f, cd = 12f
        ),false)
}


@Composable
fun ch4HistoryDataListItem(item: LocalMetharenDO,methaneUseRealPosition:Boolean) {
    val resources = LocalContext.current.resources
    val metrics = remember(item, LocalConfiguration.current) { item.historyMetrics(resources) }

    val timeFormatterTime = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    val contentColor = Color(android.graphics.Color.parseColor("#ff8d8d8d"))

    val positionFormat = DecimalFormat("#.######")
    val latitude = if (methaneUseRealPosition) item.realLat else item.lat
    val longitude = if (methaneUseRealPosition) item.realLon else item.lon
    val positionText = if (latitude != null && longitude != null)
        "${positionFormat.format(latitude)},${positionFormat.format(longitude)}" else "—"

    Surface(
        modifier =
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(Color(android.graphics.Color.parseColor("#aa1a1a1a")))
            .padding(8.dp)
            .clickable {

            },
        color = Color.Transparent
    ) {
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.Center) {
                    Text(item.ch4?.let { DecimalFormat("#.##").format(it) } ?: "—",color = if(item.ch4 != null && item.ch4!! > 0) Color.Red else contentColor,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                    )
                }
                Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.Center) {
                    Text(item.cd?.let { DecimalFormat("#.##").format(it) } ?: "—",color = contentColor,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                    )
                }

                Row(modifier = Modifier.weight(1.5f), horizontalArrangement = Arrangement.Center) {
                    if (item.sourceFile?.isNotEmpty() == true) {
                        Icon(painterResource(id = R.drawable.baseline_photo_24), contentDescription = null, tint = Color.White,
                            modifier = Modifier
                                .size(10.dp)
                                .align(Alignment.CenterVertically))
                    }
                    Text(
                        timeFormatterTime.format(item.createTime), color = contentColor,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                    )
                }
                Row(modifier = Modifier.weight(2.5f), horizontalArrangement = Arrangement.Center) {
                    Text(
                        positionText, color = contentColor,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                    )
                }
            }
            Text(
                text = stringResource(R.string.history_methane_metrics, metrics.windSpeed, metrics.windDirection, metrics.flowRateGph),
                color = contentColor,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp)
            )
        }
    }
    Spacer(modifier = Modifier.height(4.dp))
}

@Composable
fun ch4HistoryListItem(
    item: LocalMetharenHistoryDO, waypointRecordMap:Map<String, List<WaypointRecordDO>>,setCurrentHistory: (LocalMetharenHistoryDO) -> Unit
) {
    val context = LocalContext.current
    val timeFormatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())

    val timeFormatterTime = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    val contentColor = Color(android.graphics.Color.parseColor("#ff8d8d8d"))

    val flyTime = (item.updateTime!!.time - item.createTime!!.time)/1000
    Surface(
        modifier =
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(Color(android.graphics.Color.parseColor("#ef151515")))
            .padding(8.dp)
            .clickable {

            },
        color = Color.Transparent
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .weight(7f)
                    .heightIn(56.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    item.captureMode?.let { mode ->
                        val ground = mode == MethaneCaptureMode.STATIC
                        Text(
                            text = stringResource(if (ground) R.string.history_capture_static else R.string.history_capture_flight),
                            color = if (ground) Color(0xFF03DAC5) else Color(0xFF2C98E9),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            modifier = Modifier
                                .background(if (ground) Color(0xFF10342F) else Color(0xFF102B3E), RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                    }
                    Text(
                        "${item.createTime?.let { timeFormatter.format(it) } ?: item.createTime.toString()} ~ ${item.updateTime?.let { timeFormatterTime.format(it) } ?: item.updateTime.toString()}",
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (waypointRecordMap.containsKey(item.versionKey)) {
                    var waypointNames = mutableListOf<String>()
                    waypointRecordMap.get(item.versionKey)?.forEach {
                        if (!it.waypointName.isNullOrBlank() && !waypointNames.contains(it.waypointName)) {
                            waypointNames.add(it.waypointName!!)
                        }
                    }
                    Text("${context.getString(R.string.ch4historyWaypoint)}：${waypointNames.joinToString(",")}",
                        color = contentColor,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 10.sp
                    ))
                }
                Spacer(modifier = Modifier.height(2.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(
//                        modifier = Modifier.fillMaxWidth(0.4f)
                    ) {
                        Text(
                            "${context.getString(if (item.captureMode == MethaneCaptureMode.STATIC) R.string.history_capture_duration else R.string.ch4historyFlyTime)}：${if (flyTime >= 60) (flyTime / 60).toString() + context.getString(R.string.ch4historyMinute) else flyTime.toString() + context.getString(R.string.ch4historySecond)}",
                            color = contentColor,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 10.sp
                            )
                        )
                    }
                    Row(
//                        modifier = Modifier.fillMaxWidth(0.5f)
                    ) {
                        Text(
                            "${context.getString(R.string.ch4historyDataVersion)}：${item.versionKey}",
                            color = contentColor,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 10.sp
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(
//                        modifier = Modifier.fillMaxWidth(0.4f)
                    ) {
                        Text(
                            "${context.getString(R.string.ch4historyRecordNum)}：",
                            color = contentColor,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 10.sp
                            ),
                        )
                        Text(
                            "${item.totalNum}",
                            color = contentColor,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 10.sp
                            ),
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Row(
//                        modifier = Modifier.fillMaxWidth(0.4f)
                    ) {
                        Text(
                            "${context.getString(R.string.ch4historyAlarmNum)}：",
                            color = contentColor,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 10.sp
                            ),
                        )
                        Text(
                            "${item.alarmNum}",
                            color = if (item.alarmNum!! > 0) Color.Red else contentColor,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 10.sp
                            ),
                        )
                    }
                }
//                Row() {
//                    Text(
//                        "记录数量：${item.totalNum}",
//                        color = contentColor,
//                        style = MaterialTheme.typography.bodySmall.copy(
//                            fontSize = 10.sp
//                        ),
//                        modifier = Modifier.fillMaxWidth(0.4f)
//                    )
//                    Spacer(modifier = Modifier.width(4.dp))
////                    Text(
////                        "记录区域：${item.dataVersion}",
////                        color = contentColor,
////                        style = MaterialTheme.typography.bodySmall.copy(
////                            fontSize = 10.sp
////                        )
////                    )
//                }
//                Spacer(modifier = Modifier.height(2.dp))
//                Row() {
//                    Row(
//                        modifier = Modifier.fillMaxWidth(0.4f)
//                    ) {
//                        Text(
//                            "告警记录：",
//                            color = contentColor,
//                            style = MaterialTheme.typography.bodySmall.copy(
//                                fontSize = 10.sp
//                            ),
//                        )
//                        Text(
//                            "${item.alarmNum}",
//                            color = if (item.alarmNum!! > 0) Color.Red else contentColor,
//                            style = MaterialTheme.typography.bodySmall.copy(
//                                fontSize = 10.sp
//                            ),
//                        )
//                    }
//
////                    Spacer(modifier = Modifier.width(4.dp))
////                    Row() {
////                        Text(
////                            "告警区域：",
////                            color = contentColor,
////                            style = MaterialTheme.typography.bodySmall.copy(
////                                fontSize = 10.sp
////                            )
////                        )
////                        Text(
////                            "${item.methaneAlarmAreaNu}",
////                            color = if (item.methaneAlarmAreaNu > 0) Color.Red else contentColor,
////                            style = MaterialTheme.typography.bodySmall.copy(
////                                fontSize = 10.sp
////                            )
////                        )
////                    }
//
//                }
            }
            Box(
                modifier = Modifier
                    .weight(1.2f)
                    .height(56.dp)
                    .clickable {
                        // 进入历史数据详情列表
                        setCurrentHistory(item)
                    },
            ) {
                Icon(
                    Icons.Default.KeyboardArrowRight, contentDescription = "进入详情",
                    tint = Color.White, modifier = Modifier.align(Alignment.Center)
                )
            }
        }
    }
    Spacer(modifier = Modifier
        .fillMaxWidth()
        .height(0.2.dp)
        .background(Color.White.copy(alpha = 0.8f)))
    Spacer(modifier = Modifier.height(4.dp))
}
