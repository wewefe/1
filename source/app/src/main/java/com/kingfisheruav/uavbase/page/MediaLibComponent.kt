package com.kingfisheruav.uavbase.page

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import com.kingfisheruav.uavbase.BaseInfoVmLocal
import com.kingfisheruav.uavbase.MainVmLocal
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.models.FlyVm
import com.kingfisheruav.uavbase.models.dto.MediaFileGroupDTO
import com.kingfisheruav.uavbase.models.dto.PayloadDTO
import com.kingfisheruav.uavbase.utils.AppLog
import dji.sdk.keyvalue.value.camera.CameraStorageLocation
import dji.sdk.keyvalue.value.camera.MediaFileType
import dji.v5.common.callback.CommonCallbacks.CompletionCallback
import dji.v5.common.callback.CommonCallbacks.CompletionCallbackWithParam
import dji.v5.common.error.IDJIError
import dji.v5.manager.datacenter.camera.StreamInfo
import dji.v5.manager.datacenter.media.MediaFile
import dji.v5.manager.datacenter.media.MediaFileFilter
import dji.v5.manager.datacenter.media.MediaFileListDataSource
import dji.v5.manager.datacenter.media.MediaFileListState
import dji.v5.manager.datacenter.media.MediaFileListStateListener
import dji.v5.manager.datacenter.media.MediaManager
import dji.v5.manager.datacenter.media.PullMediaFileListParam
import dji.v5.manager.datacenter.media.VideoPlayState
import dji.v5.manager.datacenter.media.VideoPlayStateListener
import dji.v5.manager.interfaces.ICameraStreamManager
import dji.v5.manager.interfaces.IMediaManager.MediaFrameListener
import dji.v5.ux.core.util.ViewUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
fun mediaLibView(flyVm: FlyVm, currentMainPayload: PayloadDTO?) {
    val context = LocalContext.current

    val mainVm = MainVmLocal.current;


    val baseInfoVM = BaseInfoVmLocal.current
    // 相机类型
//    val payloadWithH20Type by mainVm.payloadWithH20Type.observeAsState(initial = null)

//    // 相机位置
//    val primaryComponentIndexType by flyVm.primaryComponentIndexType.observeAsState()

    // 是否开启媒体库
    val gridData = remember { mutableStateListOf<MediaFileGroupDTO>() }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState())

    // 媒体库筛选项，默认空
    var pullMediaFileListParam by remember { mutableStateOf<PullMediaFileListParam?>(null) }

    // 媒体文件列表状态监听器
    var mediaFileListStateListener: MediaFileListStateListener? = null

    // 媒体文件列表状态
    var mediaFileListStateListen by remember { mutableStateOf<MediaFileListState?>(null) }

    // 查看单个媒体文件数据
    var viewMediaFileGroup by remember { mutableStateOf<MediaFileGroupDTO?>(null) }

    // 是否拉取文件中
    var isLoadingMediaFromPayload by remember { mutableStateOf(false) }

    val existingDates = remember { mutableStateListOf<String>() }

    // 是否处于列表选择状态: view 查看状态   select 选择状态
    var mediaListState by remember { mutableStateOf("view") }
    // 已选择的媒体列表数据
    var selectedMediaList = remember { mutableStateListOf<MediaFileGroupDTO>() }

    val systemLanguage by mainVm.systemLanguage.observeAsState()


    LaunchedEffect(key1 = mediaFileListStateListen) {
        if (mediaFileListStateListen == MediaFileListState.UP_TO_DATE) {
            isLoadingMediaFromPayload = false
            // 获取数据
            existingDates.clear()
            gridData.clear()
            MediaManager.getInstance().mediaFileListData.data.forEach { oneFile ->
//                AppLog.i(
//                    "mediaLibComponent", "mediaFile ${oneFile.fileIndex} ${oneFile.fileType} " +
//                            "${oneFile.fileSize} ${oneFile.fileName} ${oneFile.date} ${oneFile.duration} ${oneFile.frameRate}" +
//                            "${oneFile.resolution} ${oneFile.photoRatio} ${oneFile.thumbNail}"
//                )
                // 日期格式
                var dateStr = "${oneFile.date.year}-${
                    String.format(Locale.US,
                        "%02d",
                        oneFile.date.month
                    )
                }-${String.format(Locale.US,"%02d", oneFile.date.day)}"
                var dateTimeStr = dateStr + " ${String.format(Locale.US,"%02d", oneFile.date.hour)}:${
                    String.format(Locale.US,
                        "%02d",
                        oneFile.date.minute
                    )
                }:${String.format(Locale.US,"%02d", oneFile.date.second)}"
                if (!existingDates.contains(dateStr)) {
                    // 定义当日最后时间数据
                    var currentDateTime  = (dateStr.replace("-","")+"235959").toLong()
                    gridData.add(MediaFileGroupDTO("date", null, dateStr, "",currentDateTime))
                    existingDates.add(dateStr)
                }

                var currentDateTime  = (dateTimeStr.replace("-","").replace(" ","").replace(":","")).toLong()

                if (MediaFileType.JPEG == oneFile.fileType || MediaFileType.DNG == oneFile.fileType) {
                    // 照片
                    gridData.add(MediaFileGroupDTO("photo", oneFile, dateStr, dateTimeStr,currentDateTime))
                } else {
                    // 视频
                    gridData.add(MediaFileGroupDTO("video", oneFile, dateStr, dateTimeStr,currentDateTime))
                }
            }
            gridData.sortWith(compareBy<MediaFileGroupDTO> {it.mediaTime}.reversed())
        }
    }

    // 筛选项变化时执行查询
    LaunchedEffect(pullMediaFileListParam) {
        isLoadingMediaFromPayload = true
        gridData.clear()
        if (pullMediaFileListParam == null) {
            isLoadingMediaFromPayload = false
            return@LaunchedEffect
        }
        // 拉取文件
        MediaManager.getInstance()
            .pullMediaFileListFromCamera(pullMediaFileListParam!!, object : CompletionCallback {
                override fun onSuccess() {
//                    isLoadingMediaFromPayload = false
                    // 拉取文件成功
//                    ViewUtil.showToast(context, "拉取媒体文件成功")
                }

                override fun onFailure(p0: IDJIError) {
                    // 拉取文件失败
//                    isLoadingMediaFromPayload = false
                    ViewUtil.showToast(context, context.getString(R.string.PullMediaFailure))
                }
            })
    }

    DisposableEffect(Unit) {
        if (currentMainPayload != null) {
            // 设置媒体库源
            MediaManager.getInstance().setMediaFileDataSource(
                MediaFileListDataSource.Builder()
                    .setIndexType(currentMainPayload.componentIndexType)
                    .setLocation(CameraStorageLocation.SDCARD).build()
            )

            MediaManager.getInstance().enable(object : CompletionCallback {
                override fun onSuccess() {
//                ViewUtil.showToast(context, "进入媒体管理模块")
                }

                override fun onFailure(p0: IDJIError) {
                    mainVm.setOpenMediaLib(false)
                    ViewUtil.showToast(context, context.getString(R.string.EntryMediaLibFailure))
                }
            })
            mediaFileListStateListener = object : MediaFileListStateListener {
                override fun onUpdate(mediaFileListState: MediaFileListState?) {
                    mediaFileListStateListen = mediaFileListState
                    AppLog.i("mediaLibComponent", "mediaFileListState $mediaFileListState")
                }

            }
            MediaManager.getInstance().addMediaFileListStateListener(mediaFileListStateListener)


            // 查询所有媒体文件
            pullMediaFileListParam =
                PullMediaFileListParam.Builder().filter(MediaFileFilter.ALL).build()

        }
        onDispose {
            if (currentMainPayload != null) {
                MediaManager.getInstance().setMediaFileDataSource(
                    MediaFileListDataSource.Builder()
                        .setIndexType(currentMainPayload.componentIndexType)
                        .setLocation(CameraStorageLocation.SDCARD).build()
                )
            }
            MediaManager.getInstance().removeAllVideoPlayStateListener()
            MediaManager.getInstance().removeAllMediaFileListStateListener()
            MediaManager.getInstance().stopPullMediaFileListFromCamera()
            MediaManager.getInstance().release()

            MediaManager.getInstance().disable(object : CompletionCallback {
                override fun onSuccess() {
                    mainVm.setOpenMediaLib(false)
                    ViewUtil.showToast(context, context.getString(R.string.ExitMediaLib))
                }

                override fun onFailure(p0: IDJIError) {
                    ViewUtil.showToast(context, context.getString(R.string.ExitMediaLibFailure))
                }
            })
            pullMediaFileListParam = null
        }
    }

//    val openMediaLib by mainVm.openMediaLib.observeAsState(initial = false);
    if (viewMediaFileGroup == null) {
        Box(
            modifier = Modifier
                .zIndex(100f)
                .fillMaxSize()
        ) {
            Scaffold(
                containerColor = Color(android.graphics.Color.parseColor("#ff000000")),
                modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
                topBar = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(41.dp)
                    ) {

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp)
                                .padding(8.dp, 0.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                if (mediaListState == "view") {
                                    Icon(
                                        Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.clickable {
                                            mainVm.setOpenMediaLib(false)
                                        }
                                    )
                                } else {
                                    Button(
                                        modifier = Modifier.height(30.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xff2179ff),
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(4.dp),
                                        contentPadding = PaddingValues(4.dp, 0.dp),
                                        onClick = {
                                            // 触发全选
                                            val filterGradData =
                                                gridData.filter { it.mediaType != "date" }
                                            if (selectedMediaList.size == filterGradData.size) {
                                                // 取消全选
                                                selectedMediaList.clear()
                                            } else {
                                                selectedMediaList.clear()
                                                selectedMediaList.addAll(filterGradData)
                                            }


                                        }) {
                                        Text(
                                            text = if (selectedMediaList.size == gridData.filter { it.mediaType != "date" }.size) context.getString(R.string.commonUnSelect) else context.getString(R.string.commonSelectAll),
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier.weight(2f),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${tranctPsdkName(baseInfoVM.getPayloadName(currentMainPayload?.componentIndexType))} ${context.getString(R.string.mediaLibAlbum)}",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                Button(
                                    modifier = Modifier.height(30.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (mediaListState == "view") Color(
                                            0xff2179ff
                                        ) else Color(0xff62656c),
                                        contentColor = Color.White,
                                    ),
                                    shape = RoundedCornerShape(4.dp),
                                    contentPadding = PaddingValues(0.dp),
                                    onClick = {
                                        // 点击选择触发图片选择按钮
                                        if (mediaListState == "view") {
                                            mediaListState = "select"
                                        } else {
                                            mediaListState = "view"
                                            selectedMediaList.clear()
                                        }

                                    }) {
                                    Text(
                                        text = if (mediaListState == "view") stringResource(id = R.string.commonSelect) else stringResource(id = R.string.commonCancel),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Spacer(
                            Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(Color(0xff2c3037))
                        )
                    }
                },
                bottomBar = {
                    if (mediaListState == "select" && selectedMediaList.size > 0) {
                        Row(
                            modifier = Modifier
                                .height(40.dp)
                                .fillMaxWidth()
                                .background(Color(0xdd62656d))
                        ) {
                            TextButton(
                                enabled = selectedMediaList.size > 0,
                                onClick = {

                                    gridData.removeAll(selectedMediaList)

                                    val waitRemoveList = mutableListOf<MediaFile>()
                                    selectedMediaList.forEach {
                                        it.mediaFile?.let { it1 -> waitRemoveList.add(it1) }
                                    }
                                    MediaManager.getInstance().deleteMediaFiles(
                                        waitRemoveList,
                                        object : CompletionCallback {
                                            override fun onSuccess() {
                                            }

                                            override fun onFailure(p0: IDJIError) {
                                            }
                                        })
                                    if (gridData.filter { it.mediaType == "date" }.size == gridData.size) {
                                        gridData.clear()
                                        mediaListState = "view"
                                    }
                                }) {
                                Row() {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "删除",
                                        tint = Color.White
                                    )
                                    Text(stringResource(id = R.string.commonDelete), color = Color.White)
                                }
                            }

                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            innerPadding
                                .calculateLeftPadding(
                                    LayoutDirection.Ltr
                                )
                                .plus(10.dp),
                            innerPadding
                                .calculateTopPadding()
                                .plus(10.dp),
                            innerPadding
                                .calculateRightPadding(LayoutDirection.Ltr)
                                .plus(10.dp),
                            0.dp
                        )
                ) {
                    LazyVerticalGrid(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(android.graphics.Color.parseColor("#ff000000"))),
                        columns = GridCells.Fixed(5),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(gridData, span = { itemData ->
                            if (itemData.mediaType == "date") {
                                GridItemSpan(maxLineSpan)
                            } else {
                                GridItemSpan(1)
                            }

                        }) { itemData ->
                            if (itemData.mediaType == "date") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(30.dp)
                                ) {
                                    Text("${itemData.mediaDate}", color = Color.White)
                                }
                            } else {
                                MediaListView(itemData, mediaListState, selectedMediaList, {
                                    viewMediaFileGroup = it
                                }, {
                                    // 选择列表项
                                    if (selectedMediaList.contains(it)) {
                                        selectedMediaList.remove(it)
                                    } else {
                                        selectedMediaList.add(it)
                                    }
                                })
                            }

                        }
                    }

                }
            }
            if (isLoadingMediaFromPayload) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .zIndex(120f)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.width(32.dp),
                        color = MaterialTheme.colorScheme.secondary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                }
            } else {
                if (gridData.size == 0) {
                    // 没有文件提醒
                    Box(modifier = Modifier
                        .align(Alignment.Center)
                        .zIndex(120f)
                        .clickable {
                            pullMediaFileListParam =
                                PullMediaFileListParam
                                    .Builder()
                                    .filter(MediaFileFilter.ALL)
                                    .build()
                        }) {
                        Column(
                            modifier = Modifier.width(100.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Image(
                                painterResource(id = R.drawable.ic_bg_folder),
                                contentDescription = "媒体库为空"
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            Text(stringResource(R.string.mediaLibEmpty), color = Color.White)
                            Text(stringResource(R.string.mediaLibClickRefresh), fontSize = 10.sp, color = Color.White)
                        }
                    }
                }
            }
        }
    } else {
        MediaPager(gridData, viewMediaFileGroup!!, {
            //关闭视图
            viewMediaFileGroup = null
        }, {
            gridData.remove(viewMediaFileGroup)
            MediaManager.getInstance().deleteMediaFiles(
                mutableListOf(viewMediaFileGroup!!.mediaFile!!),
                object : CompletionCallback {
                    override fun onSuccess() {
                    }

                    override fun onFailure(p0: IDJIError) {
                    }
                })
            viewMediaFileGroup = null
        }, { newData ->
            viewMediaFileGroup = newData
        })
//

    }
//
//    if (viewMediaFileGroup != null) {
//        MediaFileView(viewMediaFileGroup!!, {
//            //关闭视图
//            viewMediaFileGroup = null
//        })
//    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaPager(
    gridData: MutableList<MediaFileGroupDTO>,
    viewMediaFileGroup: MediaFileGroupDTO,
    closeView: () -> Unit,
    deleteFile: () -> Unit,
    changeNewData: (viewMediaFileGroup: MediaFileGroupDTO) -> Unit
) {

    // 过滤掉日期
    val filteredGridData = gridData.filter { it.mediaType != "date" }
    val pagerState = rememberPagerState(
        initialPage = filteredGridData.indexOf(viewMediaFileGroup),
        pageCount = { filteredGridData.size })

    LaunchedEffect(pagerState) {
        // Collect from the a snapshotFlow reading the currentPage
        snapshotFlow { pagerState.currentPage }.collect { page ->
            changeNewData(filteredGridData[page])
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(110f)
    ) {
        HorizontalPager(state = pagerState) { page ->
            MediaFileView(filteredGridData[page], closeView, deleteFile)
        }
    }
}

/**
 * 媒体查看窗口
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaFileView(
    viewMediaFileGroup: MediaFileGroupDTO,
    closeView: () -> Unit,
    deleteFile: () -> Unit
) {
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState())

    var imageBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    // 视频是否正在播放
    var videoIsPlaying by remember { mutableStateOf(false) }
    // 视频暂停
    var videoIsPause by remember { mutableStateOf(false) }

    // 当前播放位置
    var videoPlayPostion by remember { mutableStateOf<Long?>(null) }

    // 总时长
    var videoTotalDuration = viewMediaFileGroup.mediaFile?.duration?.let { it / 1000 }
    // 视频视图
    val textureView = remember { TextureView(context) }
    // 视频播放状态监听器
    var videoPlayStateListener: VideoPlayStateListener? = null
    DisposableEffect(Unit) {
        GlobalScope.launch(
            Dispatchers.IO
        ) {
            if (imageBitmap == null) {
                viewMediaFileGroup.mediaFile?.pullPreviewFromCamera(object :
                    CompletionCallbackWithParam<Bitmap> {
                    override fun onSuccess(p0: Bitmap?) {
                        p0?.let {
                            imageBitmap = it.asImageBitmap()
                        }
                    }

                    override fun onFailure(p0: IDJIError) {
                    }

                })
            }
        }
        // 如果是视频执行监听
        if (viewMediaFileGroup.mediaType == "video") {
            videoPlayStateListener = VideoPlayStateListener {
                it?.let {
//                    AppLog.i("videoState", "videoState ${viewMediaFileGroup.mediaFile?.duration} ${it.state} ${it.playingPosition} ${it.totalDuration}")
                    videoPlayPostion = it.playingPosition.toLong()

                    if (it.state == VideoPlayState.PAUSED) {
                        videoIsPause = true
                    } else {
                        videoIsPause = false
                    }
                    if (it.state == VideoPlayState.PLAYING && videoPlayPostion == videoTotalDuration) {
                        // 表示视频播放完了
                        videoIsPlaying = false
                        videoPlayPostion = 0
                    }
//                    if (VideoPlayState.IDLE == it.state || VideoPlayState.ENDED == it.state || VideoPlayState.STOPPED == it.state) {
//                        videoIsPlaying = false
//                    }
                }
            }
            MediaManager.getInstance().addVideoPlayStateListener(videoPlayStateListener!!)
        }
        onDispose {
            // 释放视频监听
            if (videoPlayStateListener != null) {
                MediaManager.getInstance().stopVideo(object : CompletionCallback {
                    override fun onSuccess() {
                    }

                    override fun onFailure(p0: IDJIError) {
                    }

                })
                MediaManager.getInstance().removeVideoPlayStateListener(videoPlayStateListener!!)
            }
            videoPlayPostion = 0
        }
    }
    LaunchedEffect(videoIsPause) {
        if (videoIsPause) {
            MediaManager.getInstance().pauseVideo(object : CompletionCallback {
                override fun onSuccess() {
                }

                override fun onFailure(p0: IDJIError) {
                }

            })
        } else {
            MediaManager.getInstance().resumeVideo(object : CompletionCallback {
                override fun onSuccess() {
                }

                override fun onFailure(p0: IDJIError) {
                }

            })
        }
    }
    LaunchedEffect(videoIsPlaying) {
        if (videoIsPlaying) {
            // 视频开始播放
            MediaManager.getInstance().playVideoToSurface(viewMediaFileGroup.mediaFile,
                Surface(textureView.surfaceTexture),
                textureView.width,
                textureView.height,
                ICameraStreamManager.ScaleType.CENTER_INSIDE,
                object : MediaFrameListener {
                    override fun onReceiveStream(
                        data: ByteArray?,
                        offset: Int,
                        length: Int,
                        info: StreamInfo
                    ) {
                    }

                    override fun onError(error: IDJIError) {
                    }
                })
        } else {
        }
    }

    AnimatedVisibility(
        modifier = Modifier
            .zIndex(110f),
        visible = viewMediaFileGroup != null,
        enter = fadeIn() + slideInHorizontally(
            initialOffsetX = { it }
        ),
        exit = fadeOut() + slideOutHorizontally(
            targetOffsetX = { it }
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(110f)
        ) {
//            Box(modifier = Modifier.fillMaxSize().background(Color.Black).border(1.dp, Color.Yellow) ){
            Scaffold(
                modifier = Modifier
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                topBar = {

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(41.dp)
                    ) {

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp)
                                .padding(8.dp, 0.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.clickable {
                                        closeView()
                                    }
                                )
                            }
                            Box(
                                modifier = Modifier.weight(2f),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${viewMediaFileGroup?.mediaDateTime}  ${viewMediaFileGroup?.mediaFile?.fileName}",
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    fontSize = 12.sp
                                )
                            }
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                IconButton(onClick = {
                                    // 删除单个媒体文件
                                    deleteFile()

                                }) {
                                    Icon(
                                        Icons.Default.Delete,
                                        tint = Color.White,
                                        contentDescription = "删除单个媒体文件"
                                    )
                                }
                            }
                        }
                        Spacer(
                            Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(Color(0xff2c3037))
                        )
                    }
                },
                bottomBar = {
                    if (videoIsPlaying) {
                        Row(
                            modifier = Modifier.padding(20.dp, 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            videoPlayPostion?.let {
                                val houre = it / 3600
                                val minute = it % 3600 / 60
                                val second = it % 60
                                val houreShow = if (houre > 0) "${houre}:" else ""
                                val minuteShow =
                                    if (minute > 0) "${
                                        String.format(Locale.US,
                                            "%02d",
                                            minute
                                        )
                                    }:" else "00:"
                                val secondShow =
                                    if (second > 0) String.format(Locale.US,"%02d", second) else "00"
                                Text("${houreShow}${minuteShow}${secondShow}", color = Color.White)
                            } ?: Text("--:--")
                            Box(modifier = Modifier.weight(1f)) {
                                Slider(
                                    colors = SliderDefaults.colors(
                                        thumbColor = Color(android.graphics.Color.parseColor("#ffffffff")),
                                        activeTrackColor = Color(android.graphics.Color.parseColor("#ffffffff")),
                                        inactiveTrackColor = Color(
                                            android.graphics.Color.parseColor(
                                                "#ff3e3e3e"
                                            )
                                        ),
                                    ),
                                    value = videoPlayPostion?.toFloat() ?: 0f,
//                                        steps = 1,
                                    valueRange = 0f..videoTotalDuration!!.toFloat(),
                                    onValueChange = {
                                        videoPlayPostion = it.toLong()
                                        MediaManager.getInstance()
                                            .seekVideo(videoPlayPostion!!.toInt(),
                                                object : CompletionCallback {
                                                    override fun onSuccess() {
                                                    }

                                                    override fun onFailure(p0: IDJIError) {
                                                    }

                                                })

                                    }
                                )
                            }
                            videoTotalDuration?.let {
                                val houre = it / 3600
                                val minute = it % 3600 / 60
                                val second = it % 60
                                val houreShow = if (houre > 0) "${houre}:" else ""
                                val minuteShow =
                                    if (minute > 0) "${
                                        String.format(Locale.US,
                                            "%02d",
                                            minute
                                        )
                                    }:" else "00:"
                                val secondShow =
                                    if (second > 0) String.format(Locale.US,"%02d", second) else "00"
                                Text("${houreShow}${minuteShow}${secondShow}", color = Color.White)
                            } ?: Text("--:--")

                        }
                    }

                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                        .padding(
                            innerPadding.calculateLeftPadding(LayoutDirection.Ltr),
                            innerPadding.calculateTopPadding(),
                            innerPadding.calculateRightPadding(LayoutDirection.Ltr), 0.dp
                        )
                        .padding(0.dp)
                ) {
                    imageBitmap?.let {
                        // 显示预览图片
                        Image(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black),
                            bitmap = it,
//                                contentScale = ContentScale.Crop,
                            contentDescription = viewMediaFileGroup.mediaFile?.fileName
                        )
                    } ?: Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black), contentAlignment = Alignment.Center
                    ) {
                        if (viewMediaFileGroup.mediaType == "video") {
                            Image(
                                modifier = Modifier.size(64.dp),
                                painter = painterResource(id = R.drawable.ic_bg_video),
                                contentDescription = "视频背景"
                            )
                        } else {
                            Image(
                                modifier = Modifier.size(64.dp),
                                painter = painterResource(id = R.drawable.ic_bg_photo),
                                contentDescription = "视频背景"
                            )
                        }
                    }

                    //照片/视频类型
                    //W广角
                    //
                    //Z是变焦
                    //
                    //T是红外
                    //
                    //以上三个很清晰
                    //
                    //
                    //
                    //S是截屏图，也就是图传看到的实际图像，所以S后缀的媒体文件可以是以上任意类型。
                    //
                    //
                    //
                    //V是可见光。在部分机型的遥控器界面中，保存的媒体文件类型会是可见光这个选项。
                    //
                    //正常情况广角和变焦是两个独立工作的相机，可以同时保存这两种格式。
                    //
                    //V是由一个独立相机虚拟出来wide和zoom两个相机，V下的wide和zoom无法同时工作，只能保存一路图像，所以就用相同的后缀V(visible)。
                    viewMediaFileGroup.mediaFile?.fileName?.let {
                        var imageLenType = if (it.contains("_W.")) {
                            // 广角 WIDE
                            "WIDE"
                        } else if (it.contains("_Z.")) {
                            // 变焦图像 ZOOM
                            "ZOOM"
                        } else if (it.contains("_T.")) {
                            // 红外图像 THERMAL
                            "THERMAL"
                        } else if (it.contains("_S.")) {
                            // 实际屏幕图像SCREEN
                            "SCREEN"
                        } else if (it.contains("_V.")) {
                            // 可见光VISIBLE
                            "VISIBLE"
                        } else {
                            "UNKNOW"
                        }

                        Text(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(-8.dp, 10.dp),
                            text = imageLenType,
                            color = Color.White,
                            fontSize = 10.sp
                        )
                    }

                    // 视频播放按钮
                    if (viewMediaFileGroup.mediaType == "video") {
                        if (!videoIsPlaying) {
                            viewMediaFileGroup.mediaFile?.let {
                                val houre = it.duration / 1000 / 3600
                                val minute = it.duration / 1000 % 3600 / 60
                                val second = it.duration / 1000 % 60
                                val houreShow = if (houre > 0) "${houre}:" else ""
                                val minuteShow =
                                    if (minute > 0) "${
                                        String.format(Locale.US,
                                            "%02d",
                                            minute
                                        )
                                    }:" else "00:"
                                val secondShow =
                                    if (second > 0) String.format(Locale.US,"%02d", second) else "00"
                                Text(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .offset(8.dp, 10.dp),
                                    text = "${houreShow}${minuteShow}${secondShow}",
                                    color = Color.White,
                                    fontSize = 12.sp
                                )
                            }

                            IconButton(modifier = Modifier.align(Alignment.Center),
                                onClick = {
                                    //开始播放视频
                                    videoIsPlaying = true
                                }) {
                                Image(
                                    painterResource(id = R.drawable.ic_video_play_btn),
                                    contentDescription = "视频播放"
                                )
                            }
                        } else {


                            AndroidView(
                                modifier = Modifier
                                    .fillMaxSize(),
                                factory = { ctx ->
                                    textureView
                                }
                            )
                            IconButton(modifier = Modifier.align(Alignment.Center),
                                onClick = {
                                    //开始播放视频
                                    videoIsPause = !videoIsPause
                                }) {
                                if (videoIsPause) {
                                    Image(
                                        painterResource(id = R.drawable.ic_video_play_btn),
                                        contentDescription = "视频播放"
                                    )
                                } else {
                                    Icon(
                                        modifier = Modifier.size(64.dp),
                                        painter = painterResource(id = R.drawable.uav_ic_wayline_pause),
                                        contentDescription = "视频播放",
                                        tint = Color.White
                                    )
                                }
                            }
                            // 视频播放进度展示
                        }

                    } else {

                    }
                }
            }
        }
    }
//    }
}


/**
 * 媒体文件列表项
 */
@Composable
fun MediaListView(
    itemData: MediaFileGroupDTO,
    mediaListState: String,
    selectedMediaList: MutableList<MediaFileGroupDTO>,
    viewMedia: (mediaData: MediaFileGroupDTO) -> Unit,
    selectMedia: (mediaData: MediaFileGroupDTO) -> Unit
) {
    var imageBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
//    val imagePainter = coil.compose.rememberAsyncImagePainter(model = , imageLoader = )
    LaunchedEffect(Unit) {
        GlobalScope.launch(
            Dispatchers.IO
        ) {
            imageBitmap = itemData.mediaFile?.thumbNail?.asImageBitmap()
            if (imageBitmap == null) {
                itemData.mediaFile?.pullThumbnailFromCamera(object :
                    CompletionCallbackWithParam<Bitmap> {
                    override fun onSuccess(p0: Bitmap?) {
                        p0?.let {
                            imageBitmap = it.asImageBitmap()
                        }
                    }

                    override fun onFailure(p0: IDJIError) {
                    }

                })
            }
        }
    }
    Box(modifier = Modifier
        .height(140.dp)
        .width(160.dp)
        .background(Color(0xff1c1d21))
        .padding(2.dp)
        .clickable {
            if (mediaListState == "view") {
                viewMedia(itemData)
            } else {
                selectMedia(itemData)
            }

        }

    ) {
        imageBitmap?.let {
            Image(
                modifier = Modifier.fillMaxSize(), bitmap = it,
                contentScale = ContentScale.Crop,
                contentDescription = itemData.mediaFile?.fileName
            )
        } ?: Box(modifier = Modifier.align(Alignment.Center)) {
            if (itemData.mediaType == "video") {
                Image(
                    modifier = Modifier.size(16.dp),
                    painter = painterResource(id = R.drawable.ic_bg_video),
                    contentDescription = "视频背景"
                )
            } else {
                Image(
                    modifier = Modifier.size(16.dp),
                    painter = painterResource(id = R.drawable.ic_bg_photo),
                    contentDescription = "视频背景"
                )
            }
        }


        Box(
            modifier = Modifier
                .height(20.dp)
                .fillMaxWidth()
                .align(Alignment.BottomStart)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(0.1f),
                            Color.Black.copy(0.1f),
                            Color.Black.copy(0.2f)
                        ),

                        )
                )
                .padding(start = 4.dp)
        ) {
            // 如果是video显示时间
            if (itemData.mediaType == "video") {
                itemData.mediaFile?.let {
                    val houre = it.duration / 1000 / 3600
                    val minute = it.duration / 1000 % 3600 / 60
                    val second = it.duration / 1000 % 60
                    val houreShow = if (houre > 0) "${houre}:" else ""
                    val minuteShow =
                        if (minute > 0) "${String.format(Locale.US,"%02d", minute)}:" else "00:"
                    val secondShow =
                        if (second > 0) "${String.format(Locale.US,"%02d", second)}" else "00"
                    Text(
                        modifier = Modifier.align(Alignment.CenterStart),
                        text = "${houreShow}${minuteShow}${secondShow}",
                        color = Color.White,
                        fontSize = 10.sp
                    )
                }
            } else {
                // 如果是照片显示照片图标，显示是广角还是zoom等
                Icon(
                    modifier = Modifier.align(Alignment.CenterStart),
                    painter = painterResource(id = R.drawable.ic_photo_mode_continuous),
                    contentDescription = "图片标识",
                    tint = Color.White
                )
            }
        }

        if (mediaListState == "select") {
            // 判断是否显示单选按钮
            RadioButton(
                colors = RadioButtonDefaults.colors(
                    unselectedColor = Color.White,
                    selectedColor = Color(0xff1e79fe)
                ),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clickable {
                        if (mediaListState == "view") {
                            viewMedia(itemData)
                        } else {
                            selectMedia(itemData)
                        }
                    },
                selected = selectedMediaList.contains(itemData), onClick = null
            )

        }


    }
}