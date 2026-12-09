package com.kingfisheruav.uavbase.repository

import android.content.Context
import android.util.Log
import com.dji.industry.pilot.missionflight.library.MissionImportParams
import com.dji.wpmzsdk.common.data.KMZInfo
import com.dji.wpmzsdk.common.utils.kml.KMLCreateMissionUtil
import com.dji.wpmzsdk.common.utils.kml.KMLFileParseInfo
import com.dji.wpmzsdk.common.utils.kml.KMLUtil
import com.dji.wpmzsdk.common.utils.kml.converter.WaylineConverter
import com.dji.wpmzsdk.common.utils.kml.data.MissionImportHeightMode
import com.dji.wpmzsdk.common.utils.kml.data.MissionType
import com.dji.wpmzsdk.common.utils.kml.model.WaypointMissionModel
import com.dji.wpmzsdk.manager.WPMZManager
import com.kingfisheruav.uavbase.db.entity.WaypointRecordDO
import com.kingfisheruav.uavbase.models.dto.MissionStateDTO
import com.kingfisheruav.uavbase.models.dto.WaylineDTO
import com.kingfisheruav.uavbase.models.dto.parseKmzInfo
import com.kingfisheruav.uavbase.services.UavProductHandleService
import com.kingfisheruav.uavbase.services.WaylineService
import com.kingfisheruav.uavbase.services.WaypointRecordService
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.ConstantUtil
import com.kingfisheruav.uavbase.utils.LogUtil
import com.kingfisheruav.uavbase.utils.WaylineAttempt
import com.kingfisheruav.uavbase.utils.waylineDetails
import com.kingfisheruav.uavbase.utils.WaylineRecordSession
import com.tencent.bugly.crashreport.CrashReport
import dagger.hilt.android.qualifiers.ApplicationContext
import dji.sdk.wpmz.jni.JNIWPMZManager
import dji.v5.common.error.IDJIError
import dji.v5.common.utils.GpsUtils
import dji.v5.manager.aircraft.waypoint3.WaylineExecutingInfoListener
import dji.v5.manager.aircraft.waypoint3.WaypointMissionExecuteStateListener
import dji.v5.manager.aircraft.waypoint3.WaypointMissionManager
import dji.v5.manager.aircraft.waypoint3.model.WaylineExecutingInfo
import dji.v5.manager.aircraft.waypoint3.model.WaypointMissionExecuteState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import com.kingfisheruav.uavbase.utils.pilotTemplateType
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import javax.inject.Inject
import javax.inject.Singleton
import javax.xml.namespace.NamespaceContext
import java.util.zip.ZipFile

/**
 * 航线仓库
 */
@OptIn(FlowPreview::class)
@Singleton
class WaylineRepository@Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val payloadRepository: PayloadRepository,
    private val flightRepository: FlightRepository,
    private val waylineService: WaylineService,
    private val waypointRecordService: WaypointRecordService,
    private val uavProductHandleService: dagger.Lazy<UavProductHandleService>
)  {
    companion object {
        private const val TAG = "WaylineRepository"
    }

    // 监听器holder(监听飞控上线状态)
    private val baseHolder = Any()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val waylineRecordSession = WaylineRecordSession()

    /**
     * 航线id
     */
    private val _waypointId = MutableStateFlow<String?>(null)
    val waypointId: StateFlow<String?> = _waypointId.asStateFlow()

    /**
     * 航线对象
     */
    private val _waypointObj = MutableStateFlow<WaylineDTO?>(null)
    val waypointObj: StateFlow<WaylineDTO?> = _waypointObj.asStateFlow()

    /**
     * 航线执行状态
     */
    private val _waypointMissionExecuteState = MutableStateFlow<WaypointMissionExecuteState?>(null)
    val waypointMissionExecuteState: StateFlow<WaypointMissionExecuteState?> = _waypointMissionExecuteState.asStateFlow()

    /**
     * 航线执行信息
     */
    private val _waylineExecutingInfo = MutableStateFlow<WaylineExecutingInfo?>(null)
    val waylineExecutingInfo: StateFlow<WaylineExecutingInfo?> = _waylineExecutingInfo.asStateFlow()

    /**
     * 航线执行状态 0未执行， 2待执行，3待上传， 1执行中
     */
    private val _waypointExecStatus = MutableStateFlow<Int?>(null)
    val waypointExecStatus: StateFlow<Int?> = _waypointExecStatus.asStateFlow()


    init {
        scope.launch {
            // 监听飞机连接状态
            flightRepository.flightControllerConnection.debounce(1000).collect {
                if (it) {
                    // 启动负载相关的监听
                    startWaylineListener()
                } else {
                    // 停止监听负载在线状态
                    stopWaylineListener()
                }
            }
        }
    }

    fun startWaylineListener() {
        // 航线监听器
        WaypointMissionManager.getInstance().addWaypointMissionExecuteStateListener(object: WaypointMissionExecuteStateListener {
            override fun onMissionStateUpdate(missionState: WaypointMissionExecuteState?) {
                val attempt = WaylineAttempt.active
                LogUtil.recordLog("WaypointMissionExecuteState: $missionState contextAttemptId=${attempt?.id}")
                if (missionState == WaypointMissionExecuteState.DISCONNECTED ||
                    (missionState == WaypointMissionExecuteState.FINISHED && attempt?.startRequested == true)) {
                    attempt?.finished("sdk_$missionState")
                }

                if (missionState == WaypointMissionExecuteState.ENTER_WAYLINE) {
                    flightRepository.updateMissionState {
                        copy(
                            progress = 0
                        )
                    }
//                    ConstantUtil.latestFlightState.missionStateDTO.progress = 0;
                }
                val sourceMissionState = flightRepository.missionState.value
                // 0728发现逻辑：
                // 监听航线执行状态
                AppLog.d(TAG, "flightStateFlowModel onMissionStateUpdate ${sourceMissionState} $missionState")
                missionState?.let { recordWaypointWithRecord(it,sourceMissionState) };

                if (sourceMissionState.waylineId != null) {
                    // 判断记录航线和飞行记录的关系到数据表，并发送mqtt消息
                    var stateStr:String? = null
                    // 航线id存在，开始监听状态
                    when(missionState) {
                        WaypointMissionExecuteState.EXECUTING -> stateStr = "in_progress"
                        WaypointMissionExecuteState.INTERRUPTED -> stateStr = "paused"
                        WaypointMissionExecuteState.RECOVERING -> stateStr = "in_progress"
                        WaypointMissionExecuteState.FINISHED -> stateStr = "ok"
                        else -> stateStr = null
                    }

                    if (stateStr == "in_progress" && sourceMissionState.status != "in_progress") {
                        sourceMissionState.status = "in_progress"
                        uavProductHandleService.get().syncDataState(sourceMissionState.copy(), UavProductHandleService.METHOD_FLIGHTTASK_PROGRESS)
                    }
                    var newMissionStatus = stateStr
                    var newWaylineId = sourceMissionState.waylineId
//                    ConstantUtil.latestFlightState.missionStateDTO.status = stateStr
                    if (stateStr == "ok") {
//                    if (flightStateFlowModel.missionStateDTO.status != stateStr) {
                        // 发送航线消息
//                        flightStateFlowModel.missionStateDTO.status = stateStr
                        // 发送数据
                        if (sourceMissionState.progress != 100) {
                            newMissionStatus = "canceled"
//                            ConstantUtil.latestFlightState.missionStateDTO.status = "canceled"
//                            flightStateFlowModel.missionStateDTO.progress = 100
                        }
                        uavProductHandleService.get().syncDataState(sourceMissionState.copy(
                            status = newMissionStatus,
                        ), UavProductHandleService.METHOD_FLIGHTTASK_PROGRESS)
//                        ConstantUtil.latestFlightState.missionStateDTO.waylineId = null
                        newWaylineId = null
                        // 判断当前的航线名称是否是指点飞行，如果是则清除航线信息
//                            if (waypointMissionVm.loadWaypointDTO?.waylineName == "指点飞行航线") {
                        clearWaypoint()
//                        waypointMissionVm?.cleanWaypointId()
//                            }
                    }
                    flightRepository.updateMissionState {
                        copy(
                            status = newMissionStatus,
                            waylineId = newWaylineId
                        )
                    }
                }
//                // 原航线信息展示逻辑
//                val waypointMissionExecuteState = waypointMissionVm?.waypointMissionExecuteState?.value
//                val waylineExecutingInfo = waypointMissionVm?.waylineExecutingInfo?.value

                _waypointMissionExecuteState.value = missionState
//                waypointMissionVm?.setWaypointMissionExecuteState(missionState)
                if (WaypointMissionExecuteState.EXECUTING == missionState ||
                    WaypointMissionExecuteState.INTERRUPTED == missionState ||
                    WaypointMissionExecuteState.RECOVERING == missionState
                ) {
                    _waypointExecStatus.value = 1
//                    waypointMissionVm?.setWaypointExecStatus(1)
//                    waypointMissionVm?.setWaypointLibShow(false)

//                    // 执行航线暂停
//
//                    // 获得当前执行的航线信息，并展示
//                    if (WaypointMissionExecuteState.INTERRUPTED == missionState
//                        && waylineExecutingInfo == null) {
//                        // 恢复暂停航线
//                        WaypointMissionManager
//                            .getInstance()
//                            .resumeMission(object : CommonCallbacks.CompletionCallback {
//                                override fun onSuccess() {
//                                    WaypointMissionManager
//                                        .getInstance()
//                                        .pauseMission(object : CommonCallbacks.CompletionCallback {
//                                            override fun onSuccess() {
//                                            }
//                                            override fun onFailure(p0: IDJIError) {
//                                            }
//                                        })
//                                }
//                                override fun onFailure(p0: IDJIError) {
//                                }
//                            })
//                    }
                } else if (WaypointMissionExecuteState.FINISHED == missionState ) {
                    _waypointExecStatus.value = 0
//                    waypointMissionVm?.setWaypointExecStatus(0)
                }
                // 原航线信息展示逻辑
            }
        })

        // 航线进度监听器
        WaypointMissionManager.getInstance().addWaylineExecutingInfoListener(object: WaylineExecutingInfoListener {
            override fun onWaylineExecutingInfoUpdate(excutingWaylineInfo: WaylineExecutingInfo?) {
                val name = excutingWaylineInfo?.missionFileName
                val attempt = WaylineAttempt.active?.takeIf { it.startRequested && it.missionName == name?.removeSuffix(".kmz") }
                LogUtil.recordLog("WaylineExecutingInfoListener: attemptId=${attempt?.id} " +
                    "missionFileName=$name waylineId=${excutingWaylineInfo?.waylineID} waypointIndex=${excutingWaylineInfo?.currentWaypointIndex}")
                // 原航线进度监听逻辑
                _waylineExecutingInfo.value = excutingWaylineInfo
//                waypointMissionVm?.setWaylineExecutingInfo(excutingWaylineInfo)
                // 原航线进度监听逻辑end
                // 航线执行信息
                AppLog.d(TAG, "WaylineExecutingInfoListener ${excutingWaylineInfo?.waylineID} ${excutingWaylineInfo?.missionFileName} ${excutingWaylineInfo?.currentWaypointIndex}")
                var currentMissionState = flightRepository.missionState.value
                excutingWaylineInfo?.let{
                    if (it.missionFileName.isNullOrBlank()) {
                        return@let
                    }
                    scope.launch(Dispatchers.IO){
                        val currentWaylineId = it?.missionFileName!!
                        if (currentMissionState.waylineId != currentWaylineId && currentMissionState.status != "ok") {
                            currentMissionState = flightRepository.updateMissionState {
                                copy(
                                    waylineId = currentWaylineId,
                                    progress = 0
                                )
                            }
//                            ConstantUtil.latestFlightState.missionStateDTO.waylineId = currentWaylineId
//                            ConstantUtil.latestFlightState.missionStateDTO.progress = 0
                            if (_waypointObj.value != null && _waypointObj.value?.waylineID == currentWaylineId) {
//                            if (waypointMissionVm?.loadWaypointDTO == null || waypointMissionVm?.loadWaypointDTO?.waylineID != currentWaylineId) {
                                async {
                                    cloudSetWaypoint(WaylineDTO(waylineID = currentWaylineId, "云航线执行",))
                                }.await()
                            }

                        }

                        var currentRealPointId = it.currentWaypointIndex + currentMissionState.skipPointNum
                        currentMissionState = flightRepository.updateMissionState {
                            copy(
                                pointId = currentRealPointId,
                            )
                        }
//                        ConstantUtil.latestFlightState.missionStateDTO.pointId = currentRealPointId
                        flightRepository.setFlightInfo("Points", (currentRealPointId+1).toString())
//                        app.payloadInfoVm.addFlightInfo("Points", (currentRealPointId+1).toString())
                        var progressVal:Int? = null
                        _waypointObj.value?.let{ waylineDTO ->
                            progressVal =
                                (currentRealPointId+ 1) * 100 / waylineDTO.waylinePointNum
                        }
//                        waypointMissionVm?.loadWaypointDTO?.let { waylineDTO ->
//                            progressVal =
//                                (currentRealPointId+ 1) * 100 / waylineDTO.waylinePointNum
////                            flightStateFlowModel.missionStateDTO.progress = (it.currentWaypointIndex+1)*100 / waylineDTO.waylinePointNum                        }
//                        }
                        // 发送数据

                        if(progressVal != null && progressVal!! > currentMissionState.progress) {
//                            ConstantUtil.latestFlightState.missionStateDTO.progress = progressVal!!
                            currentMissionState = flightRepository.updateMissionState {
                                copy(
                                    progress = progressVal!!
                                )
                            }
                            // 发送数据
                            if (currentMissionState.status == "in_progress" && progressVal != 100 ) {
                                uavProductHandleService.get().syncDataState(currentMissionState.copy(), UavProductHandleService.METHOD_FLIGHTTASK_PROGRESS)
                            }
                        }
                    }
                }
            }

            override fun onWaylineExecutingInterruptReasonUpdate(error: IDJIError?) {
                LogUtil.recordLog("wayline_interrupt contextAttemptId=${WaylineAttempt.active?.id} ${error?.waylineDetails()}")

            }
        })
    }

    fun stopWaylineListener() {
        WaylineAttempt.active?.finished("disconnected")
        WaypointMissionManager.getInstance().clearAllWaypointMissionExecuteStateListener()
        WaypointMissionManager.getInstance().clearAllWaylineExecutingInfoListener()
        waylineRecordSession.clear()
    }


    /**
     * 航线状态变化，记录飞行数据和航线的关联关系数据
     * @param missionState 航线状态
     * @param missionStateDTO 航线进度对象
     */
    fun recordWaypointWithRecord(missionState:WaypointMissionExecuteState, missionStateDTO: MissionStateDTO?){
        AppLog.d(TAG, "recordWaypointWithRecord handle start $missionState, $missionStateDTO ${_waypointObj.value}")
        if (missionState != WaypointMissionExecuteState.ENTER_WAYLINE
            && missionState != WaypointMissionExecuteState.FINISHED) {
            return
        }
        // 获得航线数据
        val waypointObj = _waypointObj.value ?: return

        val waypointId = waypointObj.waylineID
        val payloadRecord = payloadRepository.ch4PayloadRecord.value
        val payloadVersionKey = payloadRecord?.getVersion()
        val orderId = payloadRecord?.getOrderId()?.toIntOrNull()

        // 进入航线时快照一次当前历史版本；没有负载历史时才使用独立版本。
        val nowMillis = System.currentTimeMillis()
        val versionKey = waylineRecordSession.resolveVersionKey(
            waypointId,
            nowMillis,
            payloadVersionKey
        )
        LogUtil.recordLog("recordWaypointWithRecord resolved state=$missionState version=$versionKey waypoint=$waypointId")

        // 航线名称
        var waypointName:String? = waypointObj.waylineName
        scope.launch(Dispatchers.IO) {

            // 获得航线id 航线名称等
            try {
                // 进入航线执行：初始化状态
                val waypointRecordDO = WaypointRecordDO(versionKey = versionKey, waypointKey = waypointId,
                    waypointStatus = 0, waypointName = waypointName)
                AppLog.d(TAG, "recordWaypointWithRecord handle checkmissionstate $missionState $waypointRecordDO")
                when(missionState) {
                    WaypointMissionExecuteState.ENTER_WAYLINE -> {
                        waypointRecordDO.startOrderId = orderId
                        if (!waylineRecordSession.markEntered(waypointRecordDO.copy())) {
                            AppLog.d(TAG, "recordWaypointWithRecord skip duplicate enter $waypointRecordDO")
                            return@launch
                        }
                        AppLog.d(TAG, "recordWaypointWithRecord init $waypointRecordDO")
                        waypointRecordService.init(waypointRecordDO);
                    }
                    WaypointMissionExecuteState.FINISHED -> {
                        waypointRecordDO.waypointStatus = if((missionStateDTO?.progress ?: 0) >= 100) 1 else 2
                        waypointRecordDO.endOrderId = orderId
                        // 航线结束，更新航线状态（中止  /结束）
                        val finishRecord = waylineRecordSession.resolveFinishRecord(waypointRecordDO)
                        AppLog.d(TAG, "recordWaypointWithRecord updateStatus $finishRecord")
                        waypointRecordService.updateStatus(finishRecord)
                    }
                    else -> {
                        AppLog.d(TAG, "recordWaypointWithRecord no handler $waypointRecordDO")
                    }
                }
            } catch (e:Exception) {
                CrashReport.postCatchedException(e);
            }
        }

    }

    fun setWaypointId(id:String?){
        _waypointId.value = id
    }
    fun setWaypointObj(obj: WaylineDTO?) {
        WaylineAttempt.active?.takeIf { it.missionName != obj?.waylineID }?.finished("selection_changed")
        _waypointObj.value = obj
    }

    fun clearWaypoint() {
        setWaypointId(null)
        setWaypointObj(null)
    }

    suspend fun cloudSetWaypoint(waypoint: WaylineDTO?):WaylineDTO? {
        setWaypointId(waypoint?.waylineID)
//        setWaypointId(waypoint?.waylineID)
        // 判断加载航线文件（从本地还是云端，如果从云端则加载到本地保存数据库），解析航线信息（航点、距离、时间等）写入waypointobj
        return checkLoadWayline(waypoint!!)
    }

    suspend fun checkLoadWayline(waypoint:WaylineDTO):WaylineDTO? {
        var waylineDTO = waylineService.waylineInDB(waypoint.waylineID)

        var waylineLocalFile: String? = null
        // 如果有直接加载航线文件
        if (waylineDTO != null) {
            // 从数据库对象中获得文件路径
            waylineLocalFile = waylineDTO.localFile
            // 判断文件路径是否存在，不存在则将waylineLocalFile=null，并清除db数据
        }

        var waylineDir =
            File(context.getExternalFilesDir(null), "wayline")
        // 如果没有请求服务端下载后，再保存到数据库、保存航线文件、加载航线
        if (waylineLocalFile == null || !File(waylineLocalFile).exists()) {
            if (waylineDTO == null) {
                waylineDTO = waypoint.copy()
            }

            if (!waylineDir.exists()) {
                waylineDir.mkdirs()
            }
            val surfix = if(waylineDTO.objectKey?.lowercase()?.endsWith(".kmz") == true) "kmz" else "kml"
            waylineLocalFile = waylineService.getWaylineFile(
                waypoint.waylineID,
                File(waylineDir, waypoint.waylineID + ".${surfix}")
            )

            // 定义本地文件路径
            waylineDTO?.localFile = waylineLocalFile
        }

        // 判断航线获取失败
        if (waylineLocalFile == null) {
            setWaypointId(null)
            setWaypointObj(null)
//            scope.launch {
//                setWaypointId(null)
//                setWaypointObj(null)
////                setLoadWaypointObj(null)
//                ViewUtil.showToast(
//                    application.applicationContext,
//                    application.applicationContext.getString(R.string.GetWaylineFailure),
//                    Toast.LENGTH_SHORT
//                )
//            }
            return null
        }

        if (parseKmzKml(waylineLocalFile, waypoint.waylineID, waylineDir, waylineDTO) == null) {
            setWaypointId(null)
            setWaypointObj(null)
            return null
        }

        parseKmzInfo(waylineDTO)


        setWaypointObj(waylineDTO)
//        viewModelScope.launch {
//            setWaypointObj(waylineDTO)
////            setLoadWaypointObj(waylineDTO)
//        }
        return waylineDTO
    }

    fun waitForFileReady(filePath:String, timeOut: Long = 3000, stableCount: Int = 3):Boolean {
        val start = System.currentTimeMillis()
        var stableTimes = 0
        var lastSize = -1L
        val file = File(filePath)
        while ( System.currentTimeMillis() - start < timeOut) {
            if (file.exists()) {
                val size = file.length()
                if (size > 0 && size == lastSize) {
                    stableTimes++
                    if (stableTimes >= stableCount) {
                        return true
                    }
                } else {
                    stableTimes = 0
                    lastSize = size
                }
            }
            Thread.sleep(100)
        }
        return false
    }

    /**
     * 解析航线的飞行类型(kml文件都是waypoint, kmz读取template.kml获得templateType来定义)
     *
     * @return  waypoint：航点飞行
     * mapping2d：建图航拍
     * mapping3d：倾斜摄影
     * mappingStrip：航带飞行
     */
    fun parseWaylineType(waylineFilePath: String, fallback: String = "waypoint"): String {
        if (!waylineFilePath.endsWith(".kmz", ignoreCase = true)) return "waypoint"
        return try {
            pilotTemplateType(File(waylineFilePath)) ?: fallback
        } catch (e: Exception) {
            AppLog.e(TAG, "Cannot read wayline template type", e)
            fallback
        }
    }

    /**
     * 解析kmz kml文件
     */
    fun parseKmzKml(waylineFilePath:String, waylineId:String,workDir:File,waylineDTO:WaylineDTO? =null): KMZInfo?{
        var kmzInfo = WPMZManager.getInstance().getKMZInfo(waylineFilePath)
        if (kmzInfo.waylineWaylinesParseInfo.error.value.value() != 0) {
            var waitDeleteFile:File? = null
            var waitParseWithKmlFilePath = waylineFilePath
            if (waylineFilePath.lowercase().endsWith(".kmz")) {
                // Reinterpreting a failed Pilot execution file as generic KML loses mission semantics.
                try {
                    if (ZipFile(waylineFilePath).use { it.getEntry("wpmz/waylines.wpml") != null }) return null
                } catch (e: java.io.IOException) {
                    return null
                }
                // 解压此文件，判断目录中是否包含kml文件，如果包含则按kml文件解析
                ZipInputStream(FileInputStream(File(waylineFilePath))).use{ zis ->
                    var zipEntry: ZipEntry?
                    while (zis.nextEntry.also { zipEntry = it } != null) {
                        zipEntry?.let { entry ->
                            if (entry.name.endsWith("kml")) {
                                // 保存这个kml,并后续使用此文件解析
                                val outFile = File(workDir, waylineId+"_unzip.kml")
                                waitDeleteFile = outFile
                                FileOutputStream(outFile).use{ fos ->
                                    zis.copyTo(fos)
                                }
                                waitParseWithKmlFilePath = outFile.absolutePath
                            }
                            AppLog.i("ziptest", "zipentry $entry $entry.name")
                            zis.closeEntry()
                        }
                    }
                }
            }

            val transKmzFile = File(workDir, waylineId + "_trans.kmz")
            var transKmlResult = false

            var needTransToWgs84 = false
            val missionImportParams = MissionImportParams()
            missionImportParams.heightMode = waylineDTO?.waylineImportHighMode?.let{
                when(it) {
                    MissionImportHeightMode.WGS84 -> MissionImportHeightMode.WGS84
                    MissionImportHeightMode.EGM96 -> {
                        needTransToWgs84 = true
                        MissionImportHeightMode.WGS84
                    }
                    else -> MissionImportHeightMode.RELATIVE
                }
            } ?: when(waylineDTO?.waylineHighMode) {
                MissionImportHeightMode.WGS84.name -> MissionImportHeightMode.WGS84
                else -> MissionImportHeightMode.RELATIVE
            }
            missionImportParams.fileType = KMLFileParseInfo.KMLFileType.ORIGINAL
            missionImportParams.missionType = MissionType.Waypoint
            try {
                val missionObj =
                    KMLCreateMissionUtil().createMission(missionImportParams, waitParseWithKmlFilePath) as WaypointMissionModel
                if (missionObj.waypoints != null) {
                    missionObj.waypoints.forEach{ onePoint ->
                        if (needTransToWgs84) {
                            val wgs84Alt = GpsUtils.wgs84Altitude(onePoint.altitude.toDouble(),
                                onePoint.latitude, onePoint.longitude).toFloat()
                            onePoint.altitude = wgs84Alt
                            onePoint.wgs84Altitude = wgs84Alt
                        } else if (missionImportParams.heightMode == MissionImportHeightMode.RELATIVE) {
                            onePoint.wgs84Altitude = onePoint.altitude
                        }

                    }
                }
                val transformData = WaylineConverter().generateKMLWayline(missionObj)
                transKmlResult = JNIWPMZManager.generateKMZFile(
                    KMLUtil.VERSION,
                    transformData.getMission(),
                    transformData.getMissionConfig(),
                    transformData.getTemplates(),
                    transformData.getWayline(),
                    transformData.getExecuteMissionConfig(),
                    ArrayList<String>(),
                    ArrayList<String>(),
                    transKmzFile.absolutePath
                )
                var kmzInfo2:KMZInfo? = null;
                if (transKmlResult && waitForFileReady(transKmzFile.absolutePath)) {
                    kmzInfo2 = WPMZManager.getInstance().getKMZInfo(transKmzFile.absolutePath)
                    waylineDTO?.kmzInfo = kmzInfo2
                    waylineDTO?.localFile = transKmzFile.absolutePath
                    waylineDTO?.waylineParseTempFile = transKmzFile

                }
//                AppLog.i("transResult", "transeResult $transKmlResult ${waylineLocalFile} ${transKmzFile.absolutePath} ${kmzInfo2}")
//                WPMZManager.getInstance().generateKMZFile(transKmzFile.absolutePath, transformData.mission, transformData.missionConfig, transformData.templates.get(0))
            } catch (e: Exception) {
                e.printStackTrace()
            }
            try {
                if (waitDeleteFile?.exists() == true) {
                    waitDeleteFile?.delete()
                }
            } catch (e:Exception) {

            }



//            val transeResult = WPMZManager.getInstance().transKMLtoKMZ(waylineLocalFile, transKmzFile.absolutePath, HeightMode.RELATIVE)
            if (!transKmlResult) {
                setWaypointObj(null)
                setWaypointId(null)
//                // 尝试获取高度模式
//                viewModelScope.launch {
//                    setWaypointId(null)
//                    setWaypointObj(null)
////                setLoadWaypointObj(null)
//                    ViewUtil.showToast(
//                        application.applicationContext,
//                        application.applicationContext.getString(R.string.waylineFormatError),
//                        Toast.LENGTH_SHORT
//                    )
//                }
                return null
            }
        } else {
            if (waylineDTO != null && waylineFilePath.endsWith(".kmz", ignoreCase = true)) {
                // Older database rows may still contain the generic "point" type.
                waylineDTO.waylineType = parseWaylineType(waylineFilePath, waylineDTO.waylineType)
            }
            waylineDTO?.kmzInfo = kmzInfo
            waylineDTO?.waylineParseTempFile = File(waylineFilePath)
        }
        return waylineDTO?.kmzInfo
    }
}
