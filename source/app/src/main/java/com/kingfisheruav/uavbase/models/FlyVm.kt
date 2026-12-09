package com.kingfisheruav.uavbase.models

import android.view.Surface
import android.view.TextureView
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kingfisheruav.uavbase.models.dto.PayloadDTO
import com.kingfisheruav.uavbase.models.dto.ReportPayloadCameraTypeDTO
import com.kingfisheruav.uavbase.repository.StreamRepository
import com.kingfisheruav.uavbase.repository.PayloadRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import android.content.Context
import com.kingfisheruav.uavbase.services.MqttManager
import com.kingfisheruav.uavbase.services.MsdkRepository
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.LogUtil
import com.kingfisheruav.uavbase.utils.monitorPrimaryPreview
import dagger.hilt.android.lifecycle.HiltViewModel
import dji.open.pilot.client.manager.remotecontrol.RemoteControlManager
import dji.sampleV5.modulecommon.models.LiveStreamVM
import dji.sdk.keyvalue.key.CameraKey
import dji.sdk.keyvalue.key.KeyTools
import dji.sdk.keyvalue.value.camera.CameraType
import dji.sdk.keyvalue.value.camera.CameraVideoStreamSourceType
import dji.sdk.keyvalue.value.common.CameraLensType
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.v5.common.callback.CommonCallbacks.CompletionCallback
import dji.v5.common.error.IDJIError
import dji.v5.manager.KeyManager
import dji.v5.manager.datacenter.MediaDataCenter
import dji.v5.manager.datacenter.media.MediaManager
import dji.v5.manager.interfaces.ICameraStreamManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 飞行控制界面数据对象
 */
@HiltViewModel
class FlyVm @Inject constructor(
    @ApplicationContext context: Context,
    private val previewPayloads: PayloadRepository,
    private val msdkRepository: MsdkRepository,
    private val mqttManager: MqttManager,
    private val streamRepository: StreamRepository
):ViewModel() {
    private val _systemMsg = MutableLiveData<String>("设备未连接")
    val systemMsg : LiveData<String>
        get() = _systemMsg

    fun setSystemMsg(message: String) {
        _systemMsg.value = message;
    }
    // 主视频组件
//    val primarySurfaceView = MutableLiveData<SurfaceView>()
    private val _primaryComponentIndexType = MutableLiveData<ComponentIndexType>()
    val primaryComponentIndexType : LiveData<ComponentIndexType>
        get() = _primaryComponentIndexType


    fun clearPrimaryComponentIndexType() {
        viewModelScope.launch {
            _primaryComponentIndexType.value = ComponentIndexType.FPV;
        }
    }

    fun setPrimaryComponentIndexType(data: ComponentIndexType) {
        viewModelScope.launch {
            _primaryComponentIndexType.value = data;
//            liveStreamVM.setCameraIndex(data) //放到视图中触发
        }
    }


    // 次视频组件
//    val secondSurfaceView =  MutableLiveData<SurfaceView>()
    private val _secondComponentIndexType = MutableLiveData<ComponentIndexType>()
    val secondComponentIndexType : LiveData<ComponentIndexType>
        get() = _secondComponentIndexType

    fun setSecondComponentIndexType(data: ComponentIndexType) {
        viewModelScope.launch {
            _secondComponentIndexType.value = data;
        }
    }

    // 第二视频组件-镜头类型
    private val _secondLensType = MutableLiveData<CameraLensType>(CameraLensType.CAMERA_LENS_DEFAULT);
    val secondLensType : LiveData<CameraLensType>
        get() = _secondLensType

    fun setSecondLensType(data: CameraLensType) {
        viewModelScope.launch {
            _secondLensType.value = data;
        }
    }
    // 第一视频组件-镜头类型
    private val _primaryLensType = MutableLiveData<CameraLensType>(CameraLensType.CAMERA_LENS_DEFAULT);
    val primaryLensType : LiveData<CameraLensType>
        get() = _primaryLensType

    fun setPrimaryLensType(data: CameraLensType) {
        viewModelScope.launch {
            _primaryLensType.value = data;
        }
    }
    private val _mainLensType =  MutableLiveData<CameraLensType>(CameraLensType.CAMERA_LENS_DEFAULT);
    val mainLensType : LiveData<CameraLensType>
        get() = _mainLensType

    fun setMainLensType(data: CameraLensType) {
        viewModelScope.launch {
            _mainLensType.value = data;
        }
    }



    // 显示设置边栏
    val showRightSidebar = MutableLiveData<Boolean>();

    /**
     * 1 无人机前置摄像头全屏
     * 2 地图全屏
     * 3 第二摄像头全屏
     */
    private val _fullScreenType = MutableLiveData<Int>(1)
    val fullScreenType : LiveData<Int>
        get() = _fullScreenType

    fun setFullScreenType(type: Int) {
        viewModelScope.launch {
            _fullScreenType.value = type;
        }
    }


    /**
     * 是否显示第二个视频图块
     */
    private val _secondFpvVisible = MutableLiveData<Boolean>(false)
    val secondFpvVisible : LiveData<Boolean>
        get() = _secondFpvVisible

    fun setSecondFpvVisible(state: Boolean) {
        viewModelScope.launch {
            _secondFpvVisible.value = state;
        }
    }

    // 视频显示组件
    // 所有可用视频流数组
    private val _validStreams = MutableLiveData<List<ComponentIndexType>?>()
    val validStream: LiveData<List<ComponentIndexType>?>
        get() = _validStreams
    private var userSelection: List<ComponentIndexType>? = null
    fun setValidSteams(streams:List<ComponentIndexType>?) {
        AppLog.d("FlyVm", "setValidSteams $streams")
        viewModelScope.launch {
            val prioritizedStreams = streams
                ?.filter { it != ComponentIndexType.UNKNOWN }
                ?.distinct()
                ?.sortedBy(::cameraDisplayPriority)
                .orEmpty()
            _validStreams.value = prioritizedStreams

            // 首次进入以及相机列表变化时，负载相机优先作为主画面；
            // 辅助影像/FPV 作为副画面。用户手动切换后的顺序由 switchSurface 保持。
            val preferred = userSelection
            val selection = (preferred.orEmpty().filter(prioritizedStreams::contains) + prioritizedStreams)
                .distinct().take(minOf(preferred?.size ?: 2, 2))
            setSelectStreams(selection, userInitiated = false)
        }

    }

    private fun cameraDisplayPriority(index: ComponentIndexType): Int {
        return when (index) {
            ComponentIndexType.VISION_ASSIST -> 1
            ComponentIndexType.FPV -> 2
            else -> 0
        }
    }
    // 选择显示的视频流（最多两个）
    private val _selectStreams = MutableLiveData<List<ComponentIndexType>?>()
    val selectStreams: LiveData<List<ComponentIndexType>?>
        get() = _selectStreams
    fun setSelectStreams(streams:List<ComponentIndexType>?, userInitiated: Boolean = true) {
        AppLog.d("FlyVm", "setSelectStreams $streams")

        if (userInitiated) {
            userSelection = streams.orEmpty().toList()
        }
        _selectStreams.value = streams

        checkAndDefineIndex(streams)
    }

    /**
     * 定义主窗口/第二窗口的视频位置索引
     */
    fun checkAndDefineIndex(selectStreams:List<ComponentIndexType>?) {
        // 展示视频流数据变化
        val firstStream = selectStreams?.getOrNull(0)
        val secondStream = selectStreams?.getOrNull(1)
        val oldPrimaryStream = primaryComponentIndexType.value
        val oldSecondStream = secondComponentIndexType.value
        if (firstStream != null) {
            if (primaryComponentIndexType.value != firstStream) {
                primaryComponentIndexType.value?.let{
                    KeyManager.getInstance().cancelListen(KeyTools.createKey(CameraKey.KeyCameraVideoStreamSource,
                        primaryComponentIndexType.value!!), this)
                }

                val res = KeyManager.getInstance()
                    .getValue(KeyTools.createCameraKey(CameraKey.KeyCameraType, firstStream, null))
                KeyManager.getInstance().listen(KeyTools.createKey(CameraKey.KeyCameraVideoStreamSource, firstStream)
                    ,this) {
                        p0,p1 ->
                    val cameraLensType = transCameraLensType(p1)
                    setPrimaryLensType(cameraLensType)
                    if (firstStream == ComponentIndexType.FPV || firstStream == ComponentIndexType.LEFT_OR_MAIN) {
                        setMainLensType(cameraLensType)
                        if (res != null) {
                            reportPayloadCameraType(firstStream, res, cameraLensType)
                        }
                    }
                }
            }
            setPrimaryComponentIndexType(firstStream)
            if (oldPrimaryStream != firstStream) {
                rebindPrimarySurface(firstStream)
            }
        } else {
            if (primaryComponentIndexType.value != null) {
                // 清除视频流/监听器等
                KeyManager.getInstance().cancelListen(KeyTools.createKey(CameraKey.KeyCameraVideoStreamSource,
                    primaryComponentIndexType.value!!), this)
            }
            clearPrimaryComponentIndexType()
        }
        if (secondStream != null) {
            if (secondComponentIndexType.value != secondStream) {
                // 清除原来视频流/监听器，切换新的负载视频流
                secondComponentIndexType.value?.let{
                    KeyManager.getInstance().cancelListen(KeyTools.createKey(CameraKey.KeyCameraVideoStreamSource,
                        secondComponentIndexType.value!!), this)
                }

                var res = KeyManager.getInstance()
                    .getValue(KeyTools.createCameraKey(CameraKey.KeyCameraType, secondStream, null))
                if (res == null) {
                    res = CameraType.PAYLOAD
                }

                KeyManager.getInstance().listen(KeyTools.createKey(CameraKey.KeyCameraVideoStreamSource,
                    secondStream),this) {
                        p0,p1 ->
                    AppLog.i("flypage", "KeyCameraVideoStreamSource second $p1")

                    val cameraLensType = transCameraLensType(p1)
                    setSecondLensType(cameraLensType)
                    setMainLensType(cameraLensType)
                    reportPayloadCameraType(secondStream, res, cameraLensType)
                }
            }
            setSecondFpvVisible(true)
            setSecondComponentIndexType(secondStream)
            if (oldSecondStream != secondStream) {
                rebindSecondSurface(secondStream)
            }
        } else {
            if (secondComponentIndexType.value != null) {
                // 清除视频流/监听器等
                KeyManager.getInstance().cancelListen(KeyTools.createKey(CameraKey.KeyCameraVideoStreamSource,
                    secondComponentIndexType.value!!), this)
            }
            setSecondFpvVisible(false)
            unbindSecondSurface()
        }
    }

    private fun transCameraLensType(it: CameraVideoStreamSourceType?): CameraLensType {
        return when (it) {
            CameraVideoStreamSourceType.WIDE_CAMERA -> CameraLensType.CAMERA_LENS_WIDE
            CameraVideoStreamSourceType.ZOOM_CAMERA -> CameraLensType.CAMERA_LENS_ZOOM
            CameraVideoStreamSourceType.NDVI_CAMERA -> CameraLensType.CAMERA_LENS_MS_NDVI
//           CameraVideoStreamSourceType.INFRARED_CAMERA -> CameraLensType.CAMERA_LENS_MS_NDVI

            CameraVideoStreamSourceType.INFRARED_CAMERA -> CameraLensType.CAMERA_LENS_THERMAL
            CameraVideoStreamSourceType.MS_G_CAMERA -> CameraLensType.CAMERA_LENS_MS_G
            CameraVideoStreamSourceType.MS_R_CAMERA -> CameraLensType.CAMERA_LENS_MS_R
            CameraVideoStreamSourceType.MS_RE_CAMERA -> CameraLensType.CAMERA_LENS_MS_RE
            CameraVideoStreamSourceType.MS_NIR_CAMERA -> CameraLensType.CAMERA_LENS_MS_NIR
            CameraVideoStreamSourceType.RGB_CAMERA -> CameraLensType.CAMERA_LENS_RGB
            else -> CameraLensType.CAMERA_LENS_DEFAULT
        }
    }

    /**
     * 是否显示状态面板
     */
    private val _showStatusPanel = MutableLiveData<Boolean>(false)
    val showStatusPanel : LiveData<Boolean>
        get() = _showStatusPanel

    fun setShowStatusPanel(state: Boolean) {
        viewModelScope.launch {
            _showStatusPanel.value = state;
        }
    }

    /**
     * 上报mqtt，相机数据
     */
    fun reportPayloadCameraType(componentIndexType: ComponentIndexType,
                                cameraType: CameraType, cameraLensType: CameraLensType) {
        val reportData = ReportPayloadCameraTypeDTO(componentIndexType.name, cameraType.name,
            cameraLensType.name)
        mqttManager.pubPayloadCameraMsg(reportData)
    }


    /**
     * 是否显示飞控组件
     */
    private val _showFlightControll = MutableLiveData(false)
    val showFlightControll : LiveData<Boolean>
        get() = _showFlightControll

    fun setShowFlightControll(data: Boolean) {
        _showFlightControll.value = data
    }


    /**
     * 界面图像放大比例（值范围：1 , 2 , 4）
     */
    private val _viewZoom = MutableLiveData<Int>(null)
    val viewZoom : LiveData<Int>
        get() = _viewZoom

    fun setViewZoom(zoom:Int) {
        _viewZoom.postValue(zoom)
    }

//    val streamSizeMap: StateFlow<Map<ComponentIndexType, VideoSize>> = liveStreamRepository.streamSizeIndexMap
//        .stateIn(
//            scope = viewModelScope,
//            started = SharingStarted.WhileSubscribed(5000),
//            initialValue = emptyMap()
//        )
//
//
    internal val previewDiagnostics = PreviewIncidentLog(context)

    init {
        // 预览的主动补读只更新页面的相机列表。
        viewModelScope.launch(Dispatchers.IO) {
            combine(streamRepository.availableCameras, streamRepository.previewCameras,
                streamRepository.productType, previewDiagnostics.policy) { available, preview, product, policy ->
                if (policy.enhanced && PreviewPolicy.supports(product)) preview else available
            }.distinctUntilChanged().collect {
                setValidSteams(it)
            }
        }
    }

    /**
     * 主/副视频窗口播放视频任务
     */
    private var primaryJob: Job? = null
    private var secondJob: Job? = null


    fun startPrimaryCameraPlay(cameraComponentIndexType: ComponentIndexType,surface: Surface,
                               liveStreamVM: LiveStreamVM,cameraView: TextureView?, scaleType:ICameraStreamManager.ScaleType) {
        primaryJob?.cancel() // 取消之前未完成的任务
        primaryJob = viewModelScope.launch {
            delay(500) // 延迟 300ms 防抖
            AppLog.d("FlyVM", "startPrimaryCameraPlay   $cameraComponentIndexType $surface")
            liveStreamVM.setCameraIndex(cameraComponentIndexType)
            startCameraPlay(cameraComponentIndexType, surface,cameraView, scaleType)
        }
    }

    fun startSecondCameraPlay(cameraComponentIndexType: ComponentIndexType,surface: Surface,
                               liveStreamVM: LiveStreamVM, cameraView: TextureView?, scaleType:ICameraStreamManager.ScaleType) {
        secondJob?.cancel() // 取消之前未完成的任务
        secondJob = viewModelScope.launch {
            delay(500) // 延迟 300ms 防抖
            AppLog.d("FlyVM", "startSecondCameraPlay   $cameraComponentIndexType $surface")

            liveStreamVM.setCameraIndex(cameraComponentIndexType)
            startCameraPlay(cameraComponentIndexType, surface, cameraView, scaleType)
        }
    }

    fun startCameraPlay(cameraComponentIndexType: ComponentIndexType,surface: Surface,size:Pair<Int, Int>, scaleType:ICameraStreamManager.ScaleType) {
        AppLog.d("FlyVM", "startCameraPlay   $cameraComponentIndexType $surface ${size} $scaleType")
        LogUtil.recordLog("preview_bind camera=$cameraComponentIndexType surface=${System.identityHashCode(surface)} width=${size.first} height=${size.second}")
        previewOutputs.put(cameraComponentIndexType, surface, size, scaleType)
    }

    /**
     * 开始视频播放（开始之前判断是否在播放，如果在播放则执行stop，后在再执行启动）
     */
    fun startCameraPlay(cameraComponentIndexType: ComponentIndexType,
                        surface: Surface,cameraView: TextureView?, scaleType:ICameraStreamManager.ScaleType) {
        AppLog.d("FlyVM", "startCameraPlay   $cameraComponentIndexType $surface ${cameraView?.width} " +
                "${cameraView?.height}")
//        MediaDataCenter.getInstance().cameraStreamManager.enableStream(cameraComponentIndexType, true)
        // 使用原始的大疆播放视频sdk
        startCameraPlay(
            cameraComponentIndexType, surface,
            Pair(cameraView?.width ?: 1920, cameraView?.height ?: 1080), scaleType
        )

//        viewModelScope.launch(Dispatchers.IO){
////            if (cameraComponentIndexType != ComponentIndexType.FPV) {
////                return@launch
////            }
////            if (cameraComponentIndexType == ComponentIndexType.FPV) {
////                MediaDataCenter.getInstance().cameraStreamManager.putCameraStreamSurface(
////                    cameraComponentIndexType,
////                    Surface(surfaceTexture), 1920,
////                    1080, ICameraStreamManager.ScaleType.CENTER_CROP
////                )
////                return@launch
////            }
//
////            repeat(3) {
//                // 开始播放前，先使用大疆的播放一下，延迟2秒
//                liveStreamRepository.startStream(cameraComponentIndexType,surfaceTexture)
////            }
//
//        }
    }



    /**
     * 停止视频播放
     */
    fun stopCameraPlay(surface:Surface){
        AppLog.d("FlyVM", "stopCameraPlay $surface")
        LogUtil.recordLog("preview_unbind surface=${System.identityHashCode(surface)}")

        previewOutputs.remove(surface)
    }
//    fun stopCameraPlay(cameraComponentIndexType: ComponentIndexType) {
//        MediaDataCenter.getInstance().cameraStreamManager.removeCameraStreamSurface()
//
////        viewModelScope.launch(Dispatchers.IO) {
////            liveStreamRepository.stopPlay(cameraComponentIndexType)
////        }
//    }

    /**
     * 播放视频切换(切换后，会自动执行播放逻辑)
     */
    fun switchSurface(firstComponentIndexType: ComponentIndexType, firstSurface: Surface,
                         secondComponentIndexType: ComponentIndexType, secondSurface: Surface) {
        AppLog.d("FlyVM", "switchSurface $firstComponentIndexType $secondComponentIndexType")

//        viewModelScope.launch(Dispatchers.IO) {
//            liveStreamRepository.switchPlay(firstComponentIndexType, firstSurface, secondComponentIndexType,
//                secondSurface)
//        }
//        viewModelScope.launch(Dispatchers.IO) {
//            // 停止播放
//            liveStreamRepository.stopPlay(firstComponentIndexType)
//            liveStreamRepository.startStream(secondComponentIndexType, firstSurface)
//        }
//        viewModelScope.launch(Dispatchers.IO) {
//            liveStreamRepository.stopPlay(secondComponentIndexType)
//            // 播放
//            liveStreamRepository.startStream(firstComponentIndexType, secondSurface)
//        }
        //执行切换
        setPrimaryComponentIndexType(secondComponentIndexType)
        setSecondComponentIndexType(firstComponentIndexType)
        userSelection = listOf(secondComponentIndexType, firstComponentIndexType)
        _selectStreams.value = listOf(secondComponentIndexType, firstComponentIndexType)
    }


    // 主视频surface
    internal val previewProduct get() = streamRepository.productType
    internal val previewSession get() = streamRepository.videoSession
    private val previewOutputs = PreviewOutputs(streamRepository, viewModelScope, previewDiagnostics,
        { primaryComponentIndexType.value }, { userSelection?.firstOrNull() }, {
            val info = previewPayloads.payloadMap.value[ComponentIndexType.PORT_1]?.payloadBasicInfo
            info?.takeIf { it.isConnected }?.payloadProductName
        })
    internal val previewNotices get() = previewOutputs.notices
    internal val previewFaults get() = previewOutputs.faults
    fun previewFrame(surface: Surface) = previewOutputs.frame(surface)
    fun retryPreview(index: ComponentIndexType, allowPilotSwitch: Boolean = false) = previewOutputs.retry(index, allowPilotSwitch)

    private var primarySurface: Surface? = null
    // 副视频surface
    private var secondSurface: Surface? = null
    // 主视频尺寸
    private var primarySize:Pair<Int, Int>? =null
    // 副视频尺寸
    private var secondSize:Pair<Int, Int>? =null

    suspend fun monitorPrimaryStream(index: ComponentIndexType, showWaiting: (Boolean) -> Unit) {
        if (index == ComponentIndexType.UNKNOWN || index == ComponentIndexType.FPV ||
            index == ComponentIndexType.VISION_ASSIST) return

        monitorPrimaryPreview(streamRepository.primaryStreamConflicts(index), showWaiting) {
            val enabled = streamRepository.streamEnabled.value
            if (primaryComponentIndexType.value == index && primarySurface?.isValid == true &&
                msdkRepository.pilotConnected.value && enabled[index] != true) {
                LogUtil.recordLog("preview_request_pilot_camera camera=$index enabled=$enabled")
                try {
                    if (index == ComponentIndexType.PORT_1 && enabled[ComponentIndexType.FPV] == true &&
                        enabled[ComponentIndexType.VISION_ASSIST] != true) {
                        MediaDataCenter.getInstance().cameraStreamManager.enableStream(index, true)
                    }
                    RemoteControlManager.getInstance().switchToPrimaryCameraView(index, object : CompletionCallback {
                        override fun onSuccess() {
                            LogUtil.recordLog("preview_pilot_camera_selected camera=$index")
                        }

                        override fun onFailure(error: IDJIError) {
                            LogUtil.recordLog("preview_pilot_camera_rejected camera=$index error=${error.errorCode()}")
                        }
                    })
                } catch (e: RuntimeException) {
                    AppLog.w("FlyVm", "Pilot camera switch failed for $index: ${e.message}")
                    LogUtil.recordLog("preview_request_failed camera=$index error=${e.javaClass.simpleName}")
                }
            }
        }
    }

    fun bindPrimarySurface(index: ComponentIndexType, surface: Surface, size: Pair<Int, Int>) {
        AppLog.i("FlyVm", "bindPrimarySurface $index, $surface, $size")

        if (primarySurface !== surface) primarySurface?.let(::stopCameraPlay)
        primarySurface = surface
        primarySize = size
        startCameraPlay(index, surface, size, if(_fullScreenType.value == 1) ICameraStreamManager.ScaleType.CENTER_INSIDE else ICameraStreamManager.ScaleType
                .CENTER_CROP)
    }

    fun unbindPrimarySurface(expected: Surface? = null){
        if (expected != null && expected !== primarySurface) return
        AppLog.i("FlyVm", "unbindPrimarySurface $primarySurface")

        primarySurface?.let{
            // 停止视频
            stopCameraPlay(it)
        }
        primarySurface = null
        primarySize = null
    }

    fun bindSecondSurface(index: ComponentIndexType, surface: Surface, size: Pair<Int, Int>) {
        AppLog.i("FlyVm", "bindSecondSurface $index, $surface, $size")
        if (secondSurface !== surface) secondSurface?.let(::stopCameraPlay)
        secondSurface = surface
        secondSize = size
        startCameraPlay(index, surface, size, ICameraStreamManager.ScaleType
            .CENTER_CROP)
    }

    fun unbindSecondSurface(expected: Surface? = null){
        if (expected != null && expected !== secondSurface) return
        AppLog.i("FlyVm", "unbindSecondSurface $secondSurface")

        secondSurface?.let{
            // 停止视频
            stopCameraPlay(it)
        }
        secondSurface = null
        secondSize = null
    }

    private fun rebindPrimarySurface(index: ComponentIndexType) {
        val surface = primarySurface ?: return
        val size = primarySize ?: return
        AppLog.i("FlyVm", "rebindPrimarySurface $index, $surface, $size")
        stopCameraPlay(surface)
        startCameraPlay(
            index,
            surface,
            size,
            if(_fullScreenType.value == 1) ICameraStreamManager.ScaleType.CENTER_INSIDE
            else ICameraStreamManager.ScaleType.CENTER_CROP
        )
    }

    private fun rebindSecondSurface(index: ComponentIndexType) {
        val surface = secondSurface ?: return
        val size = secondSize ?: return
        AppLog.i("FlyVm", "rebindSecondSurface $index, $surface, $size")
        stopCameraPlay(surface)
        startCameraPlay(index, surface, size, ICameraStreamManager.ScaleType.CENTER_CROP)
    }

    /**
     * 切换主副surface
     */
    fun switchSurface() {
        // 切换主副surface
        val primaryIndex = primaryComponentIndexType.value
        val secondIndex = secondComponentIndexType.value
        val primarySurface = primarySurface
        val secondSurface = secondSurface
        AppLog.d("FlyVM", "switchSurface $primaryIndex $secondIndex $primarySurface $secondSurface")
        if (primaryIndex == null || secondIndex == null || primarySurface == null || secondSurface == null
            || primarySize == null || secondSize == null) {
            return
        }
        //执行切换
        setPrimaryComponentIndexType(secondIndex)
        setSecondComponentIndexType(primaryIndex)
        userSelection = listOf(secondIndex, primaryIndex)
        _selectStreams.value = listOf(secondIndex, primaryIndex)
        // 停止直播，切换surface
        stopCameraPlay(primarySurface)
        startCameraPlay(secondIndex, primarySurface, primarySize!!,
            if(_fullScreenType.value == 1) ICameraStreamManager.ScaleType.CENTER_INSIDE else ICameraStreamManager.ScaleType
            .CENTER_CROP)
        stopCameraPlay(secondSurface)
        startCameraPlay(primaryIndex, secondSurface, secondSize!!, ICameraStreamManager.ScaleType
            .CENTER_CROP)
    }

    fun cameraPlayPause() = previewOutputs.pause()

    fun cameraPlayResume() = previewOutputs.resume()

    override fun onCleared() {
        previewOutputs.pause()
        super.onCleared()
    }
}
