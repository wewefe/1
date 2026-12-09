package com.kingfisheruav.uavbase.models

import android.app.Application
import android.database.sqlite.SQLiteException
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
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
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.models.dto.WaylineDTO
import com.kingfisheruav.uavbase.models.dto.parseKmzInfo
import com.kingfisheruav.uavbase.models.request.WaylineListRequest
import com.kingfisheruav.uavbase.models.response.ApiCommonResponse
import com.kingfisheruav.uavbase.repository.WaylineRepository
import com.kingfisheruav.uavbase.services.WaylineService
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.waylineLibraryError
import dagger.hilt.android.lifecycle.HiltViewModel
import dji.sdk.wpmz.jni.JNIWPMZManager
import dji.sdk.wpmz.value.mission.WaylineExecuteAltitudeMode
import dji.v5.manager.aircraft.waypoint3.model.WaylineExecutingInfo
import dji.v5.manager.aircraft.waypoint3.model.WaypointMissionExecuteState
import dji.v5.ux.core.util.ViewUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.ObjectInput
import java.security.SecureRandom
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import javax.inject.Inject

/**
 * 航线库（关联用户）
 */
@HiltViewModel
class WaypointMissionVm @Inject constructor(private val waylineService: WaylineService,
                                            private val application:Application,
        private val waylineRepository: WaylineRepository
    ):AndroidViewModel(application) {

    lateinit var baseInfoVM: BaseInfoVM


    init {
        viewModelScope.launch(Dispatchers.IO) {
            waylineRepository.waylineExecutingInfo.collect { executingInfo ->
                setWaylineExecutingInfo(executingInfo)
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            waylineRepository.waypointMissionExecuteState.collect { executeState ->
                setWaypointMissionExecuteState(executeState)
            }
        }

        viewModelScope.launch(Dispatchers.IO) {
            waylineRepository.waypointExecStatus.collect { execStatus ->
                setWaypointExecStatus(execStatus)
            }
        }
    }

    /**
     * 是否显示航线库
     */
    private val _waypointLibShow = MutableLiveData<Boolean>(false)
    val waypointLibShow : LiveData<Boolean>
        get() = _waypointLibShow
    fun setWaypointLibShow(data: Boolean) {
        _waypointLibShow.value = data;
    }

    /**
     * 航线库类型
     */
    private val _waylineLibType = MutableLiveData<String>("cache")
    val waylineLibType : LiveData<String>
        get() = _waylineLibType
    fun setWaylineLibType(data: String) {
        _waylineLibType.value = data;
    }

    /**
     * 航线id
     */
    @OptIn(FlowPreview::class)
    val waypointId = waylineRepository.waypointId.debounce(500).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    // 航线对象
    @OptIn(FlowPreview::class)
    val waypointObj = waylineRepository.waypointObj.debounce(500).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )
//    private val _waypointId = MutableLiveData<String?>(null)
//    val waypointId : LiveData<String?>
//        get() = _waypointId
//    fun setWaypointId(data: String?) {
//        viewModelScope.launch {
//            _waypointId.value = data;
//            if(data == null) {
//                setWaypointExecStatus(0)
//            }
//        }
//
//    }

//    /**
//     * 自定义航线对象（id关联的对象）
//     */
//    private val _waypointObj = MutableLiveData<WaylineDTO?>(null)
//    val waypointObj : LiveData<WaylineDTO?>
//        get() = _waypointObj
//    fun setWaypointObj(data: WaylineDTO?) {
//        loadWaypointDTO = data
//        viewModelScope.launch {
//            _waypointObj.value = data;
//            if (data != null) {
//
//            }
//        }
//    }

    var loadWaypointDTO: WaylineDTO? =null
//    /**
//     * 加载航线文件的航线对象
//     */
//    private val _loadWaypointObj = MutableLiveData<WaylineDTO?>(null)
//    val loadWaypointObj : LiveData<WaylineDTO?>
//        get() = _loadWaypointObj
//    fun setLoadWaypointObj(data: WaylineDTO?) {
//        _loadWaypointObj.value = data;
//    }

    private val _waypointMissionExecuteState = MutableLiveData<WaypointMissionExecuteState ?>(null)
    val waypointMissionExecuteState : LiveData<WaypointMissionExecuteState?>
        get() = _waypointMissionExecuteState
    fun setWaypointMissionExecuteState(data: WaypointMissionExecuteState ?) {
        viewModelScope.launch {
            _waypointMissionExecuteState.value = data;
        }
    }

    /**
     * 当前执行的航线信息（包含航线文件名，航线id-默认0，当前航点索引等）
     */
    private val _waylineExecutingInfo = MutableLiveData<WaylineExecutingInfo?>(null)
    val waylineExecutingInfo : LiveData<WaylineExecutingInfo?>
        get() = _waylineExecutingInfo
    fun setWaylineExecutingInfo(data: WaylineExecutingInfo?) {
        viewModelScope.launch {
            _waylineExecutingInfo.value = data;
        }
    }


    /**
     * 航线执行状态: 0未执行， 2待执行，3待上传， 1执行中
     */
    private val _waypointExecStatus = MutableLiveData<Int?>(null)
    val waypointExecStatus : LiveData<Int?>
        get() = _waypointExecStatus
    fun setWaypointExecStatus(data: Int?) {
        viewModelScope.launch {
            _waypointExecStatus.value = data;
        }
    }

    /**
     * 航线编辑：航线数据变化监听值；累加值
     */
    private val _waypointEditChangeState = MutableLiveData(0)
    val waypointEditChangeState : LiveData<Int>
        get() = _waypointEditChangeState
    fun changeWaypointEditChangeState() {
        viewModelScope.launch {
            _waypointEditChangeState.value = _waypointEditChangeState.value?.plus(1);
        }
    }




    fun setOrCleanWaypointId(waypoint: WaylineDTO?) {
        if (waypoint == null || waypoint.waylineID == waypointId.value) {
            waylineRepository.setWaypointId(null)
            waylineRepository.setWaypointObj(null)

        } else {
            waylineRepository.setWaypointId(waypoint.waylineID)
            // 判断加载航线文件（从本地还是云端，如果从云端则加载到本地保存数据库），解析航线信息（航点、距离、时间等）写入waypointobj
            waylineRepository.setWaypointObj(waypoint)
            CoroutineScope(Dispatchers.IO).launch {
                val waypointResult = waylineRepository.checkLoadWayline(waypoint!!)
                if (waypointResult == null) {
                    ViewUtil.showToast(
                        application.applicationContext,
                        application.applicationContext.getString(R.string.GetWaylineFailure),
                        Toast.LENGTH_SHORT
                    )
                }
            }
        }
    }

//    fun cleanWaypointId() {
//        waylineRepository.setWaypointId(null)
//        setWaypointObj(null)
//    }

//    suspend fun cloudSetWaypoint(waypoint: WaylineDTO?):WaylineDTO? {
//            setWaypointId(waypoint?.waylineID)
//            // 判断加载航线文件（从本地还是云端，如果从云端则加载到本地保存数据库），解析航线信息（航点、距离、时间等）写入waypointobj
//        return checkLoadWayline(waypoint!!)
//    }


    /**
     * 检索航线数据
     */
    suspend fun waylineDataSearch(
        waylineListRequest: WaylineListRequest,
        routeName: String? = null
    ): List<WaylineDTO> {
        when(waylineListRequest.waylineLibType) {
            "cloud" -> {
                return waylineCloudDataSearch(waylineListRequest, routeName)
            }
            "cache" -> {
                // 查询本地缓存航线
                return waylineCahceData(waylineListRequest)
            }
            else -> {
                return mutableListOf()
            }
        }
    }

    /**
     * 航线云端数据
     */
    suspend fun waylineCloudDataSearch(
        waylineListRequest: WaylineListRequest,
        routeName: String? = null
    ): List<WaylineDTO> {
        // 请求云端获得数据
        val res = waylineService.waylineList(waylineListRequest, routeName)
        if (res.isSuccess) {
            return res.data!!
        }
        return mutableListOf()
    }

    /**
     * 历史航线数据(曾经查看过的航线数据:缓存航线数据)
     */
    suspend fun waylineCahceData(waylineListRequest: WaylineListRequest): List<WaylineDTO> {
        // 查询本地保存的航线数据
        val res = waylineService.waylineLocalList(waylineListRequest)
        if (res.isSuccess) {
            return res.data!!
        }
        return mutableListOf()
    }


    fun observeLocalWaylines(limit: Int) = waylineService.observeLocalWaylines(limit)

    fun deleteLocalWayline(waylineId: String) {
        viewModelScope.launch {
            try {
                waylineService.waylineLocalDelete(waylineId)
                if (waylineRepository.waypointId.value == waylineId) {
                    setOrCleanWaypointId(null)
                }
            } catch (error: SQLiteException) {
                AppLog.w("WaypointMissionVm", "Local wayline deletion failed: ${error.message}")
                ViewUtil.showToast(application, application.getString(R.string.WaylineDeleteFailure), Toast.LENGTH_SHORT)
            }
        }
    }

    /**
     * 航线保存到本地
     */
    suspend fun waylineSaveLocal(waylineDTO:WaylineDTO):ApiCommonResponse<String> {
        var waylineDir =
            File(application.applicationContext.getExternalFilesDir(null), "wayline")
        if (!waylineDir.exists()) {
            waylineDir.mkdirs()
        }
        // 判断是否已保存到本地
        var dbWaylineDTO = waylineService.waylineInDB(waylineDTO.waylineID)
        if (dbWaylineDTO?.localFile?.let { File(it).isFile && File(it).length() > 0L } == true) {
            return ApiCommonResponse(true, "航线已保存到本地")
        }
        if (dbWaylineDTO != null) {
            // The database entry outlived its file; it must not be treated as a valid cache.
            waylineService.waylineLocalDelete(waylineDTO.waylineID)
        }
        val surfix = if(waylineDTO.objectKey?.lowercase()?.endsWith(".kmz") == true) "kmz" else "kml"

        // 航线在本地的绝对路径
        var waylineLocalFile = waylineService.getWaylineFile(
            waylineDTO.waylineID,
            File(waylineDir, waylineDTO.waylineID + ".${surfix}")
        )
        if (waylineLocalFile == null) {
            return ApiCommonResponse(false, "", "下载航线失败")
        }
        waylineDTO.localFile = waylineLocalFile
        waylineService.waylineSaveDB(waylineDTO)

        return ApiCommonResponse(true, "航线已保存到本地")
    }

    /** A cloud route is cached only when its file still exists on this remote controller. */
    suspend fun isCloudWaylineCached(waylineId: String): Boolean {
        val cachedWayline = waylineService.waylineInDB(waylineId) ?: return false
        return cachedWayline.localFile?.let { File(it).isFile && File(it).length() > 0L } == true
    }

    /** Clears the downloaded cloud-route file and its local cache record. */
    suspend fun clearCloudWaylineCache(waylineId: String): Boolean {
        val cachedWayline = waylineService.waylineInDB(waylineId) ?: return true
        val cacheFile = cachedWayline.localFile?.takeIf { it.isNotBlank() }?.let(::File)
        if (cacheFile?.exists() == true && !cacheFile.delete()) {
            return false
        }
        return waylineService.waylineLocalDelete(waylineId).isSuccess
    }

    suspend fun getWaylineInfo(waypointId:String):WaylineDTO? {
        var waylineDTO: WaylineDTO? = waylineService.waylineInDB(waypointId) ?: return null
        if (waylineDTO?.localFile.isNullOrBlank()) {
            return null
        }
        val waypointResult = waylineRepository.parseKmzKml(waylineDTO?.localFile!!, waypointId, File(application.applicationContext.getExternalFilesDir(null), "wayline"), waylineDTO)
        if(waypointResult == null) {
            ViewUtil.showToast(
                application.applicationContext,
                application.applicationContext.getString(R.string.waylineFormatError),
                Toast.LENGTH_SHORT
            )
        }
        parseKmzInfo(waylineDTO)
        return waylineDTO
    }

//    suspend fun checkLoadWayline(waypoint:WaylineDTO):WaylineDTO? {
//        var waylineDTO = waylineService.waylineInDB(waypoint.waylineID)
//
//        var waylineLocalFile: String? = null
//        // 如果有直接加载航线文件
//        if (waylineDTO != null) {
//            // 从数据库对象中获得文件路径
//            waylineLocalFile = waylineDTO.localFile
//            // 判断文件路径是否存在，不存在则将waylineLocalFile=null，并清除db数据
//        }
//
//        var waylineDir =
//            File(application.applicationContext.getExternalFilesDir(null), "wayline")
//        // 如果没有请求服务端下载后，再保存到数据库、保存航线文件、加载航线
//        if (waylineLocalFile == null || !File(waylineLocalFile).exists()) {
//            if (waylineDTO == null) {
//                waylineDTO = waypoint.copy()
//            }
//
//            if (!waylineDir.exists()) {
//                waylineDir.mkdirs()
//            }
//            val surfix = if(waylineDTO.objectKey?.lowercase()?.endsWith(".kmz") == true) "kmz" else "kml"
//            waylineLocalFile = waylineService.getWaylineFile(
//                waypoint.waylineID,
//                File(waylineDir, waypoint.waylineID + ".${surfix}")
//            )
//
//            // 定义本地文件路径
//            waylineDTO?.localFile = waylineLocalFile
//        }
//
//        // 判断航线获取失败
//        if (waylineLocalFile == null) {
//            viewModelScope.launch {
//                waylineRepository.setWaypointId(null)
//                waylineRepository.setWaypointObj(null)
////                setLoadWaypointObj(null)
//                ViewUtil.showToast(
//                    application.applicationContext,
//                    application.applicationContext.getString(R.string.GetWaylineFailure),
//                    Toast.LENGTH_SHORT
//                )
//            }
//            return null
//        }
//
//        parseKmzKml(waylineLocalFile, waypoint.waylineID, waylineDir, waylineDTO)
//
//        parseKmzInfo(waylineDTO)
//
//
//
//        viewModelScope.launch {
//            waylineRepository.setWaypointObj(waylineDTO)
////            setLoadWaypointObj(waylineDTO)
//        }
//        return waylineDTO
//    }

//    /**
//     * 解析kmz kml文件
//     */
//    fun parseKmzKml(waylineFilePath:String, waylineId:String,workDir:File,waylineDTO:WaylineDTO? =null): KMZInfo?{
//        var kmzInfo = WPMZManager.getInstance().getKMZInfo(waylineFilePath)
//        if (kmzInfo.waylineWaylinesParseInfo.error.value.value() != 0) {
//            var waitDeleteFile:File? = null
//            var waitParseWithKmlFilePath = waylineFilePath
//            if (waylineFilePath.lowercase().endsWith(".kmz")) {
//                // 解压此文件，判断目录中是否包含kml文件，如果包含则按kml文件解析
//                ZipInputStream(FileInputStream(File(waylineFilePath))).use{ zis ->
//                    var zipEntry: ZipEntry?
//                    while (zis.nextEntry.also { zipEntry = it } != null) {
//                        zipEntry?.let { entry ->
//                            if (entry.name.endsWith("kml")) {
//                                // 保存这个kml,并后续使用此文件解析
//                                val outFile = File(workDir, waylineId+"_unzip.kml")
//                                waitDeleteFile = outFile
//                                FileOutputStream(outFile).use{ fos ->
//                                    zis.copyTo(fos)
//                                }
//                                waitParseWithKmlFilePath = outFile.absolutePath
//                            }
//                            AppLog.i("ziptest", "zipentry $entry $entry.name")
//                            zis.closeEntry()
//                        }
//                    }
//                }
//            }
//
//            val transKmzFile = File(workDir, waylineId + "_trans.kmz")
//            var transKmlResult = false
//
//            val missionImportParams = MissionImportParams()
//            missionImportParams.heightMode = when(waylineDTO?.waylineHighMode) {
//                "relative" -> MissionImportHeightMode.RELATIVE
//                "wgs84" -> MissionImportHeightMode.WGS84
//                "egm96" -> MissionImportHeightMode.EGM96
//                else -> MissionImportHeightMode.WGS84
//            }
//            missionImportParams.fileType = KMLFileParseInfo.KMLFileType.ORIGINAL
//            missionImportParams.missionType = MissionType.Waypoint
//            try {
//                val missionObj =
//                    KMLCreateMissionUtil().createMission(missionImportParams, waitParseWithKmlFilePath) as WaypointMissionModel
//
//                val transformData = WaylineConverter().generateKMLWayline(missionObj)
//                transKmlResult = JNIWPMZManager.generateKMZFile(
//                    KMLUtil.VERSION,
//                    transformData.getMission(),
//                    transformData.getMissionConfig(),
//                    transformData.getTemplates(),
//                    transformData.getWayline(),
//                    transformData.getExecuteMissionConfig(),
//                    ArrayList<String>(),
//                    ArrayList<String>(),
//                    transKmzFile.absolutePath
//                )
//                var kmzInfo2:KMZInfo? = null;
//                if (transKmlResult) {
//                    kmzInfo2 = WPMZManager.getInstance().getKMZInfo(transKmzFile.absolutePath)
//                    waylineDTO?.kmzInfo = kmzInfo2
//                    waylineDTO?.localFile = transKmzFile.absolutePath
//                }
////                AppLog.i("transResult", "transeResult $transKmlResult ${waylineLocalFile} ${transKmzFile.absolutePath} ${kmzInfo2}")
////                WPMZManager.getInstance().generateKMZFile(transKmzFile.absolutePath, transformData.mission, transformData.missionConfig, transformData.templates.get(0))
//            } catch (e: Exception) {
//                e.printStackTrace()
//            }
//            try {
//                if (waitDeleteFile?.exists() == true) {
//                    waitDeleteFile?.delete()
//                }
//            } catch (e:Exception) {
//
//            }
//
//
//
////            val transeResult = WPMZManager.getInstance().transKMLtoKMZ(waylineLocalFile, transKmzFile.absolutePath, HeightMode.RELATIVE)
//            if (!transKmlResult) {
//                // 尝试获取高度模式
//                viewModelScope.launch {
//                    waylineRepository.setWaypointId(null)
//                    waylineRepository.setWaypointObj(null)
////                setLoadWaypointObj(null)
//                    ViewUtil.showToast(
//                        application.applicationContext,
//                        application.applicationContext.getString(R.string.waylineFormatError),
//                        Toast.LENGTH_SHORT
//                    )
//                }
//                return null
//            }
//        } else {
//            waylineDTO?.kmzInfo = kmzInfo
//        }
//        return kmzInfo
//    }

    fun highModeToLabel(highMode:MissionImportHeightMode?):String {
        return when(highMode) {
            MissionImportHeightMode.RELATIVE -> "relative"
            MissionImportHeightMode.WGS84 -> "wgs84"
            MissionImportHeightMode.EGM96 -> "egm96"
            else -> ""
        }
    }

    fun highModeToTag(highMode:MissionImportHeightMode?):String {
        return when(highMode) {
            MissionImportHeightMode.RELATIVE -> "relative"
            MissionImportHeightMode.WGS84 -> "wgs84"
            MissionImportHeightMode.EGM96 -> "egm96"
            else -> ""
        }
    }

    /**
     * 验证是否需要选择高度模式
     */
//    suspend fun checkNeedHighMode(waylineFile:File):Boolean {
//        var kmzInfo = WPMZManager.getInstance().getKMZInfo(waylineFile.absolutePath)
//        return kmzInfo.waylineWaylinesParseInfo.error.value.value() != 0
//    }

    /**
     * 解析出高度模式
     */
    suspend fun parseHighMode(waylineFile:File):  WaylineExecuteAltitudeMode?{
        val kmzInfo = WPMZManager.getInstance().getKMZInfo(waylineFile.absolutePath)
        return kmzInfo.waylineWaylinesParseInfo?.waylines?.getOrNull(0)?.mode
    }

    /**
     * 检查航线（先通过kmz解析，不通过使用解压kml方式解析，如果都不通过返回错误，如果通过则保存航线数据库）
     */
    suspend fun checkAndSaveWayline(waylineFile:File, waylineName:String, waylineHighMode:MissionImportHeightMode?):ApiCommonResponse<WaylineDTO> {
        var waylineDir =
            File(application.applicationContext.cacheDir, "wayline")
        if (!waylineDir.exists()) {
            waylineDir.mkdirs()
        }
        // 生成一个新的航线id
        val uniqWaylineId = "${UUID.randomUUID()}${SecureRandom().nextInt(100)}";

        // 定义高度模式（只能是WGS84  Relative）
        val waylineHighModeName = when(waylineHighMode) {
            MissionImportHeightMode.RELATIVE -> MissionImportHeightMode.RELATIVE.name
            MissionImportHeightMode.WGS84 -> MissionImportHeightMode.WGS84.name
            MissionImportHeightMode.EGM96 -> MissionImportHeightMode.WGS84.name
            else -> MissionImportHeightMode.RELATIVE.name
        }

        val waylineDTO = WaylineDTO(
            waylineID = uniqWaylineId,
            waylineName = waylineName,
            waylineHighMode = waylineHighModeName,
            uavType = baseInfoVM.productType.value?.name ?: "",
            waylineImportHighMode = waylineHighMode ?: MissionImportHeightMode.RELATIVE,
        )
        waylineDTO.waylineType = waylineRepository.parseWaylineType(waylineFile.absolutePath)
        // 解析航线类型（kmz内部的模板kml文件内的类型，）
        val kmzInfo = try {
            waylineRepository.parseKmzKml(waylineFile.absolutePath, uniqWaylineId, waylineDir, waylineDTO)
        } catch (e: UnsatisfiedLinkError) {
            return ApiCommonResponse(false, errorMsg = application.waylineLibraryError(e))
        }
        if (kmzInfo == null || waylineDTO.waylineParseTempFile == null) {
            // 解析失败
            return ApiCommonResponse(false, errorMsg = "航线格式错误")
        }

        // 获取航线内容，如果有飞机类型则使用
        val kmzInfoDroneType = kmzInfo.waylineMissionConfigParseInfo.config.droneInfo.droneType.name
        if (kmzInfoDroneType.isNotBlank()) {
            waylineDTO.uavType = kmzInfoDroneType
        }
        // 把文件保存到本地扩展目录
        var waylineExtenDir =
            File(application.applicationContext.getExternalFilesDir(null), "wayline")
        if (!waylineExtenDir.exists()) {
            waylineExtenDir.mkdirs()
        }
        var suffix = if(waylineDTO.waylineParseTempFile!!.absolutePath.lowercase().endsWith("kml")) "kml" else "kmz"


        val targetWaylineFile = File(waylineExtenDir, uniqWaylineId + ".${suffix}")

        try {
            FileInputStream(waylineDTO.waylineParseTempFile!!).use { inputStream ->
                FileOutputStream(targetWaylineFile).use { outputStream ->
                    val buffer = ByteArray(1024)
                    var length: Int
                    while (inputStream.read(buffer).also { length = it } > 0) {
                        outputStream.write(buffer, 0, length)
                    }
                }
            }
            // 删除原文件
            waylineFile.delete()

//            val transFileWaitDelete = File(waylineDir, uniqWaylineId + "_trans.kmz")
//            if (transFileWaitDelete.exists()) {
//                transFileWaitDelete.delete()
//            }

        } catch (e:IOException) {
            return ApiCommonResponse(false, errorMsg = "航线保存失败")
        } finally {
            waylineDTO.waylineParseTempFile!!.delete()
        }
        // 解析成功则把文件相关数据保存到数据库
        waylineDTO.localFile = targetWaylineFile.absolutePath
        // 查询航线名称重复数量
        val countResult = waylineService.countWaylineName(waylineName);
        if (countResult > 0) {
            waylineDTO.waylineName += "(${countResult})"
        }
        // 航线导入
        waylineDTO.waylineSource = 2
        waylineService.waylineSaveDB(waylineDTO)
        return ApiCommonResponse(true, message = "航线已导入", data = waylineDTO)
    }

    /**
     * 保存绘制的航线数据
     */
    suspend fun saveWaylineFromDraw(waylineDTO:WaylineDTO):ApiCommonResponse<WaylineDTO> {
        // 查询航线是否存在，如果存在则更新
        val sourceWayline = waylineService.waylineInDB(waylineDTO.waylineID)
        // 查询航线名称重复数量
        val countResult = waylineService.countWaylineName(waylineDTO.waylineName, waylineDTO.waylineID);
        if (countResult > 0) {
            waylineDTO.waylineName += "(${countResult})"
        }
        if (sourceWayline != null) {
            sourceWayline.waylineName = waylineDTO.waylineName
            sourceWayline.waylineHighMode = waylineDTO.waylineHighMode
            sourceWayline.updateTime = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
            // 定义更新的字段
            waylineService.waylineUpdateDB(waylineDTO.waylineID,waylineDTO.waylineName, waylineDTO.waylineHighMode)
        } else {
            waylineService.waylineSaveDB(waylineDTO)
        }

        return ApiCommonResponse(true, message = "航线已导入", data = waylineDTO)
    }
}
