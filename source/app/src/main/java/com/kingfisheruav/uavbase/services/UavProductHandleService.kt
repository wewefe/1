package com.kingfisheruav.uavbase.services

import com.dji.wpmzsdk.common.data.Template
import com.dji.wpmzsdk.manager.WPMZManager
import com.google.gson.reflect.TypeToken
import com.kingfisheruav.uavbase.MainActivity
import com.kingfisheruav.uavbase.models.dto.DroneControlReturnDTO
import com.kingfisheruav.uavbase.models.dto.LivePushParamDTO
import com.kingfisheruav.uavbase.models.dto.MediaSyncStateDTO
import com.kingfisheruav.uavbase.models.dto.MethaneAdjustRuleDTO
import com.kingfisheruav.uavbase.models.dto.PayloadControlDTO
import com.kingfisheruav.uavbase.models.dto.UavCfgDTO
import com.kingfisheruav.uavbase.models.dto.UavProductDroneControl
import com.kingfisheruav.uavbase.models.dto.UavProductFlightTaskExecuteDTO
import com.kingfisheruav.uavbase.models.dto.UavProductFlyToDTO
import com.kingfisheruav.uavbase.models.dto.UavProductHoldControlDTO
import com.kingfisheruav.uavbase.models.dto.UavProductMqttPayload
import com.kingfisheruav.uavbase.models.dto.UavProductReplyMqtt
import com.kingfisheruav.uavbase.models.dto.WaylineDTO
//import com.kingfisheruav.uavbase.models.flow.FlightStateFlowModel
import com.kingfisheruav.uavbase.modules.GsonSingleton
import com.kingfisheruav.uavbase.repository.FlightRepository
import com.kingfisheruav.uavbase.repository.PayloadRepository
import com.kingfisheruav.uavbase.repository.WaylineRepository
import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.ConstantUtil
import dji.sdk.keyvalue.key.CameraKey
import dji.sdk.keyvalue.key.FlightControllerKey
import dji.sdk.keyvalue.key.GimbalKey
import dji.sdk.keyvalue.key.KeyTools
import com.kingfisheruav.uavbase.utils.currentWaylineBlockReason
import dji.sdk.keyvalue.value.camera.CameraMode
import dji.sdk.keyvalue.value.camera.CameraVideoStreamSourceType
import dji.sdk.keyvalue.value.common.CameraLensType
import dji.sdk.keyvalue.value.common.ComponentIndexType
import dji.sdk.keyvalue.value.common.EmptyMsg
import dji.sdk.keyvalue.value.flightcontroller.FlightCoordinateSystem
import dji.sdk.keyvalue.value.flightcontroller.GoHomeState
import dji.sdk.keyvalue.value.flightcontroller.RollPitchControlMode
import dji.sdk.keyvalue.value.flightcontroller.VerticalControlMode
import dji.sdk.keyvalue.value.flightcontroller.VirtualStickFlightControlParam
import dji.sdk.keyvalue.value.flightcontroller.YawControlMode
import dji.sdk.keyvalue.value.gimbal.GimbalResetType
import dji.sdk.keyvalue.value.gimbal.GimbalSpeedRotation
import dji.sdk.wpmz.value.mission.Wayline
import dji.sdk.wpmz.value.mission.WaylineActionGroup
import dji.sdk.wpmz.value.mission.WaylineAvoidInfo
import dji.sdk.wpmz.value.mission.WaylineCoordinateParam
import dji.sdk.wpmz.value.mission.WaylineExecuteWaypoint
import dji.sdk.wpmz.value.mission.WaylineExitOnRCLostAction
import dji.sdk.wpmz.value.mission.WaylineExitOnRCLostBehavior
import dji.sdk.wpmz.value.mission.WaylineFinishedAction
import dji.sdk.wpmz.value.mission.WaylineFlyToWaylineMode
import dji.sdk.wpmz.value.mission.WaylineLocationCoordinate2D
import dji.sdk.wpmz.value.mission.WaylineLocationCoordinate3D
import dji.sdk.wpmz.value.mission.WaylineMission
import dji.sdk.wpmz.value.mission.WaylineMissionConfig
import dji.sdk.wpmz.value.mission.WaylineTemplateWaypointInfo
import dji.sdk.wpmz.value.mission.WaylineWaypoint
import dji.sdk.wpmz.value.mission.WaylineWaypointPitchMode
import dji.sdk.wpmz.value.mission.WaylineWaypointTurnMode
import dji.v5.common.callback.CommonCallbacks
import dji.v5.common.callback.CommonCallbacks.CompletionCallback
import dji.v5.common.callback.CommonCallbacks.CompletionCallbackWithParam
import dji.v5.common.error.IDJIError
import dji.v5.manager.KeyManager
import dji.v5.manager.aircraft.virtualstick.VirtualStickManager
import dji.v5.manager.aircraft.waypoint3.WaypointMissionManager
import dji.v5.manager.datacenter.livestream.LiveStreamManager
import dji.v5.manager.datacenter.livestream.LiveStreamSettings
import dji.v5.manager.datacenter.livestream.LiveStreamStatus
import dji.v5.manager.datacenter.livestream.LiveStreamType
import dji.v5.manager.datacenter.livestream.StreamQuality
import dji.v5.manager.datacenter.livestream.VideoResolution
import dji.v5.manager.datacenter.livestream.settings.AgoraSettings
import dji.v5.manager.datacenter.livestream.settings.GB28181Settings
import dji.v5.manager.datacenter.livestream.settings.RtmpSettings
import dji.v5.ux.util.SharedPreferencesManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.eclipse.paho.client.mqttv3.MqttMessage
import java.io.File
import java.lang.reflect.Type
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 远程控制命令处理
 */
@Singleton
class UavProductHandleService @Inject constructor(private val mqttManager: MqttManager,
    private val flightRepository: FlightRepository,
    private val payloadRepository: PayloadRepository
){
    companion object {
        /**
         * 航线控制
         */
        //method 航线执行
        val METHOD_FLIGHTTASK_EXECUTE = "flighttask_execute"

        // method 航线暂停
        val METHOD_FLIGHTTASK_PAUSE = "flighttask_pause"
        // method 航线恢复
        val METHOD_FLIGHTTASK_RECOVERY = "flighttask_recovery"
        // method 航线取消
        val METHOD_FLIGHTTASK_UNDO = "flighttask_undo"
        // method 一键返航
        val METHOD_RETURN_HOME = "return_home"
        // method 取消返航
        val METHOD_RETURN_HOME_CANCEL = "return_home_cancel"

        // method 航线状态同步
        val METHOD_FLIGHTTASK_PROGRESS = "flighttask_progress"


        /**
         * 飞行控制
         */
        //method 无人机起飞
        val METHOD_TAKEOFF = "takeoff"
        // method 无人机降落
        val METHOD_LANDING = "landing"
        // method 飞向指定地点
        val METHOD_FLY_TO_POINT = "fly_to_point"
        // method 终止飞向指定地点
        val METHOD_FLY_TO_POINT_STOP = "fly_to_point_stop"
        // method 获得飞行控制权
        val METHOD_HOLD_CONTROL = "hold_control"
        // method 释放飞行控制权
        val METHOD_FREE_CONTROL = "free_control"
        // 查看飞行器配置参数（限高、限远）
        val METHOD_PULL_UAV_CFG = "pull_uav_cfg"
        // method 飞行控制
        val METHOD_DRONE_CONTROL = "drone_control"
        //method 停止无人机起飞
        val METHOD_TAKEOFF_STOP = "takeoff_stop"
        // method 停止无人机降落
        val METHOD_LANDING_STOP = "landing_stop"
        // method 确认降落
        val METHOD_LANDING_CONFIRM = "landing_confirm"
        // method 飞行状态同步
        val METHOD_FLIGHT_STATUS = "flight_status"


        /**
         * 负载控制
         */
        // 云台控制
        val METHOD_GIMBAL_CONTROL = "gimbal_control"
        // 云台重置
        var METHOD_GIMBAL_RESET = "gimbal_reset"
        // 镜头切换
        var METHOD_CAMERA_LENS_SWITCH = "camera_lens_switch"
        // 变焦
        var METHOD_CAMERA_ZOOM = "camera_zoom"
        // 开始拍照
        var METHOD_CAMERA_TAKE_PHOTO = "camera_take_photo"
        // 开始录像
        var METHOD_CAMERA_RECORDING_START = "camera_recording_start"
        // 停止录像
        var METHOD_CAMERA_RECORDING_STOP = "camera_recording_stop"
        // 切换相机模式
        var METHOD_CAMERA_CHANGE_MODE = "camera_change_mode"

        // 直播控制
        // 开始直播
        var METHOD_LIVE_START_PUSH = "live_start_push"
        // 停止直播
        var METHOD_LIVE_STOP_PUSH = "live_stop_push"
        // 设置直播清晰度
        var METHOD_LIVE_SET_QUALITY = "live_set_quality"
        // 设置直播相机
        var METHOD_LIVE_SET_CAMERA = "live_set_camera"
    }

    @Inject
    lateinit var waylineRepository: WaylineRepository;

//    lateinit var flightStateFlowModel: FlightStateFlowModel;
//
//    lateinit var payloadRepository: PayloadRepository

    // 创建一个 SupervisorJob 作为作用域的父作业
    private var job = SupervisorJob()

    // 创建一个 CoroutineScope 与 Dispatchers.IO 和 job 结合
    private var ioScope = CoroutineScope(Dispatchers.IO + job)

    private val TAG = this::class.simpleName

    lateinit var mainActivity: MainActivity


    fun initScope() {
        job = SupervisorJob()
        ioScope = CoroutineScope(Dispatchers.IO + job)
    }

    fun destroy() {
        ioScope.cancel()
    }

    /**
     * 媒体文件
     */
    // 请求媒体文件同步状态数据
    val METHOD_ASK_MEDIA_STATE = "ask_media_state"
    // 开始同步媒体文件
    val METHOD_START_MEDIA_SYNC = "start_media_sync"
    // 停止同步媒体文件
    val METHOD_STOP_MEDIA_SYNC = "stop_media_sync"


    /**
     * 过滤规则同步
     */
    val METHOD_SYNC_FILTER = "sync_filter_rule";
    /**
     * 处理mqtt消息入口：topic判断 method判断，进入其他处理方法中
     */
    fun handleMqttMessage(topic: String, message: MqttMessage) {
        val parseData = GsonSingleton.gson.fromJson(message.payload.toString(Charsets.UTF_8), UavProductMqttPayload::class.java);

        val method = parseData?.method
        try {
            when(method) {
                METHOD_SYNC_FILTER -> handleFilterRule(message)
                // 航线飞行
                METHOD_FLIGHTTASK_EXECUTE -> {
                    handleFlighttaskExecute(message)
                }
                METHOD_FLIGHTTASK_PAUSE -> handleFlighttaskPause(parseData)

                METHOD_FLIGHTTASK_RECOVERY -> handleFlighttaskRecovery(parseData)

                METHOD_FLIGHTTASK_UNDO -> handleFlighttaskUndo(message)

                METHOD_RETURN_HOME -> handleReturnHome(parseData)

                METHOD_RETURN_HOME_CANCEL -> handleReturnHomeCancel(parseData)

                // 无人机控制
                METHOD_TAKEOFF -> handleUavTakeOff(parseData)
                METHOD_LANDING -> handleUavLanding(parseData)
                METHOD_FLY_TO_POINT -> handleUavFlyToPoint(message)
                METHOD_FLY_TO_POINT_STOP -> handleUavFlyToPointStop(parseData)
                METHOD_HOLD_CONTROL -> handleUavHoldControl(message)
                METHOD_FREE_CONTROL -> handleUavFreeControl(parseData)
                METHOD_PULL_UAV_CFG -> handleUavPullCfg(parseData)
                METHOD_DRONE_CONTROL -> handleUavDroneControl(message)
                METHOD_TAKEOFF_STOP -> handleUavTakeOffStop(parseData)
                METHOD_LANDING_STOP -> handleUavLandingStop(parseData)
                METHOD_LANDING_CONFIRM -> handleUavLandingConfirm(parseData)

                // 负载控制
                METHOD_GIMBAL_CONTROL -> handleGimbalControl(message)
                METHOD_GIMBAL_RESET -> handleGimbalReset(message)
                METHOD_CAMERA_LENS_SWITCH -> handleCameraLensSwitch(message)
                METHOD_CAMERA_ZOOM -> handleCameraZoom(message)
                METHOD_CAMERA_TAKE_PHOTO -> handleCameraTakePhoto(message)
                METHOD_CAMERA_RECORDING_START -> handleCameraRecordingStart(message)
                METHOD_CAMERA_RECORDING_STOP -> handleCameraRecordingStop(message)
                METHOD_CAMERA_CHANGE_MODE -> handleCameraChangeMode(message)

                // 直播控制
                METHOD_LIVE_START_PUSH -> handleLiveStartPush(message)
                METHOD_LIVE_STOP_PUSH -> handleLiveStopPush(parseData)
                METHOD_LIVE_SET_QUALITY -> handleLiveSetQuality(message)
                METHOD_LIVE_SET_CAMERA -> handleLiveSetCamera(message)

                // 媒体文件
                METHOD_ASK_MEDIA_STATE -> handleAskMedisState(parseData)
                METHOD_START_MEDIA_SYNC -> handleStartMediaSync(parseData)
                METHOD_STOP_MEDIA_SYNC -> handleStopMediaSync(parseData)
                else -> {
                    AppLog.w(TAG, "no compare method $parseData")
                }
            }
        } catch (e:Exception) {
            syncExecuteReply(parseData.method!!, 500, "无效命令", parseData.tid)

            AppLog.e(TAG, "handleMqttMessage error", e)
        }

//        val type: Type = object : TypeToken<UavProductMqttPayload<WaylineDTO>>() {}.type
//
//        val parseData2:UavProductMqttPayload<WaylineDTO> = GsonSingleton.gson.fromJson(message.payload.toString(Charsets.UTF_8), type);
//
//        AppLog.i(TAG, "parseJSon2 $parseData2")
    }

    private fun syncExecuteReply(method:String,resultCode:Int, msg:String?=null,tId:String,output:Any?=null) {
        var outputObj:Any? = null

        val outData = mutableMapOf<String, Any>()
        if (msg != null) {
            outData.put("msg", msg)
        }
        if (outData.isNotEmpty()) {
            outputObj = outData
        }
        if (output != null) {
            outputObj = output
        }
        ioScope.launch {
            mqttManager.serviceReply(UavProductReplyMqtt(result = resultCode, outputObj),
                method,tId = tId)
        }
    }

    /**
     * 处理航线飞行
     */
    private fun handleFlighttaskExecute(message: MqttMessage) {
        val type: Type = object : TypeToken<UavProductMqttPayload<UavProductFlightTaskExecuteDTO>>() {}.type

        val parseData:UavProductMqttPayload<UavProductFlightTaskExecuteDTO> = GsonSingleton.gson.fromJson(message.payload.toString(Charsets.UTF_8), type);
        val recoverPointId = parseData.data.recoverPointId
        val execWaypointId = parseData.data.waypointId
        currentWaylineBlockReason(null)?.let {
            syncExecuteReply(parseData.method!!, 500, mainActivity.getString(it), parseData.tid)
            return
        }
        val recoverAction = parseData.data.recoverAction
        // 初始化航线进度对象数据
        var currentMissionState = flightRepository.missionState.value
//        flightStateFlowModel.missionStateDTO.status = null
//        flightStateFlowModel.missionStateDTO.progress = 0
//        flightStateFlowModel.missionStateDTO.skipPointNum = 0
//        flightStateFlowModel.missionStateDTO.pointId = null
        if (execWaypointId.isBlank()) {
            AppLog.i(TAG, "handleFlighttaskExecute failure waypointId is null or blank")
            // 发送执行结果消息
            syncExecuteReply(parseData.method!!, 502, "航线ID为空", parseData.tid)
            return;
        }


        // 判断如果当前有航线正在执行，不允许执行
        if (currentMissionState.status == "in_progress" || currentMissionState.status == "paused") {
            syncExecuteReply(parseData.method!!, 503, "已有航线在执行", parseData.tid)
            return
        }

        currentMissionState = flightRepository.updateMissionState {
            copy(
                status = null,
                progress = 0,
                skipPointNum = 0,
                pointId = null
            )
        }
        // 拉取航线数据
        ioScope.launch {
            // 验证是否在智能返航或降落中
            val goHomeStatus = KeyManager.getInstance().getValue(KeyTools.createKey(FlightControllerKey.KeyGoHomeStatus))
            if (GoHomeState.RETURNING_TO_HOME == goHomeStatus) {
                syncExecuteReply(parseData.method!!, 500, "飞行器返航中", parseData.tid)
                return@launch
            }
            if (GoHomeState.LANDING == goHomeStatus) {
                syncExecuteReply(parseData.method!!, 500, "飞行器降落中", parseData.tid)
                return@launch
            }
            val waypointDTO = withContext(Dispatchers.IO){
                waylineRepository.cloudSetWaypoint(WaylineDTO(waylineID = execWaypointId, "云航线执行",))
            }
            if (waypointDTO == null || waypointDTO.localFile.isNullOrBlank()) {
                syncExecuteReply(parseData.method!!, 500, "航线文件获取失败", parseData.tid)
                return@launch
            }
            AppLog.i(TAG, "start push")
            val plannedDrone = waypointDTO.kmzInfo?.waylineMissionConfigParseInfo?.config?.droneInfo
            currentWaylineBlockReason(plannedDrone)?.let {
                syncExecuteReply(parseData.method!!, 500, mainActivity.getString(it), parseData.tid)
                return@launch
            }
            // 重新计算航点的航线文件
            var reBuildWayline:String? = null
            // 处理航线文件，如果有起始点航点。则过滤掉前面的所有航线数据
            if (recoverPointId != null) {
                // 重新定义航线的起止点索引
                val firstPoint = if(recoverAction == "next" || recoverAction == "uavLocation") recoverPointId+1 else recoverPointId
                currentMissionState = flightRepository.updateMissionState {
                    copy(
                        skipPointNum = firstPoint,
                    )
                }
//                flightStateFlowModel.missionStateDTO.skipPointNum = firstPoint
                if (firstPoint > 0) {

                    // 创建文件
                    var waylineDir =
                        File(mainActivity.applicationContext.getExternalFilesDir(null), "cloudWayline")
                    if (!waylineDir.exists()) {
                        waylineDir.mkdirs()
                    }
                    val tmpFile =  File(waylineDir, execWaypointId + ".kmz")
                    // 获得航线配置数据
                    val missionObj = waypointDTO.kmzInfo?.waylineMissionParseInfo?.mission
                    // 获得航线解析信息数据
                    val configObj = waypointDTO.kmzInfo?.waylineMissionConfigParseInfo?.config
                    // 航线对象
                    var waylineObj:Wayline? = null
                    waypointDTO.kmzInfo?.waylineWaylinesParseInfo?.waylines?.get(0)?.let{ wl ->
                        waylineObj = Wayline(wl.waylineId, wl.templateId, wl.distance, wl.duration,
                            wl.autoFlightSpeed, wl.mode,wl.coordinateMode, wl.waylineStartActions, mutableListOf<WaylineExecuteWaypoint>(),
                            mutableListOf<WaylineActionGroup>(),wl.agricultureWorkMode,
                            false, wl.localMapId
                        )


                        var uavLocationPoint: WaylineExecuteWaypoint? = null
                        if (recoverAction == "uavLocation") {
                            // 飞行器当前位置为航点开始航线，获得飞行器当前位置
                            val isFlying = KeyManager.getInstance().getValue(KeyTools.createKey(FlightControllerKey.KeyIsFlying))
                            if (isFlying != true) {
                                syncExecuteReply(parseData.method!!, 500, "无人机需要处于飞行状态", parseData.tid)
                                return@launch
                            }
                            // 验证是否在智能返航或降落中
                            val goHomeStatus = KeyManager.getInstance().getValue(KeyTools.createKey(FlightControllerKey.KeyGoHomeStatus))
                            if (GoHomeState.RETURNING_TO_HOME == goHomeStatus) {
                                syncExecuteReply(parseData.method!!, 500, "飞行器返航中", parseData.tid)
                                return@launch
                            }
                            if (GoHomeState.LANDING == goHomeStatus) {
                                syncExecuteReply(parseData.method!!, 500, "飞行器降落中", parseData.tid)
                                return@launch
                            }
                            // 获得无人机当前位置
                            val currentLocation = KeyManager.getInstance().getValue(KeyTools.createKey(FlightControllerKey.KeyAircraftLocation3D))
                            if (currentLocation == null) {
                                syncExecuteReply(parseData.method!!, 500, "无人机位置异常", parseData.tid)
                                return@launch
                            }
                            val prePoint = wl.waypoints.getOrNull(recoverPointId)
                            if (prePoint == null) {
                                syncExecuteReply(parseData.method!!, 500, "无效航点编号", parseData.tid)
                                return@launch
                            }
                            // 组合航点数据
                            uavLocationPoint = WaylineExecuteWaypoint(0,
                                WaylineLocationCoordinate2D(currentLocation.latitude, currentLocation.longitude),
                                prePoint.executeHeight, prePoint.yawParam, prePoint.gimbalHeadingParam, prePoint.turnParam, prePoint.speed,
                                prePoint.useStraightLine, prePoint.isRisky, prePoint.waypointWorkType
                            )
                        }
                        if (uavLocationPoint != null) {
                            waylineObj!!.waypoints.add(uavLocationPoint)
                            currentMissionState = flightRepository.updateMissionState {
                                copy(
                                    skipPointNum = firstPoint-1,
                                )
                            }
//                            flightStateFlowModel.missionStateDTO.skipPointNum = firstPoint-1
                        }

                        // 循环处理航点
                        wl.waypoints.forEach {
                            if (it.waypointIndex < firstPoint ) {
                                return@forEach
                            }
                            waylineObj!!.waypoints.add(WaylineExecuteWaypoint(
                                it.waypointIndex-firstPoint+(if(uavLocationPoint != null) 1 else 0), it.location,
                                it.executeHeight, it.yawParam, it.gimbalHeadingParam, it.turnParam, it.speed,
                                it.useStraightLine, it.isRisky, it.waypointWorkType
                            ))
                        }
                        // 循环处理航点动作
                        var groupId = 0
                        wl.actionGroups.forEach {
                            if (it.startIndex < firstPoint) {
                                return@forEach
                            }
                            waylineObj!!.actionGroups.add(
                                WaylineActionGroup(groupId++,
                                    it.startIndex-firstPoint+(if(uavLocationPoint != null) 1 else 0),
                                    it.endIndex-firstPoint+(if(uavLocationPoint != null) 1 else 0),
                                    it.trigger, it.nodeLists, it.actions)
                            )
                        }
                    }
                    WPMZManager.getInstance().generateKMZFile(tmpFile.absolutePath,
                        missionObj,
                        configObj,
                        waylineObj
                    )
                    reBuildWayline = tmpFile.absolutePath
                }

            }

            // 上传航线
            var pushState:Boolean? = null
            var pushErrorCode:String? = null

            runBlocking {
                val deferred = CompletableDeferred<Boolean>()
                WaypointMissionManager.getInstance().pushKMZFileToAircraft(reBuildWayline ?: waypointDTO.localFile, object:
                    CommonCallbacks.CompletionCallbackWithProgress<Double> {
                    override fun onProgressUpdate(p0: Double?) {
                        //进度不跟踪
                    }

                    override fun onSuccess() {
                        pushState = true
                        deferred.complete(true)
                        // 表示上传航线成功
                        if (reBuildWayline != null) {
                            File(reBuildWayline).delete()
                        }
                    }

                    override fun onFailure(p0: IDJIError) {
                        pushState = false
                        pushErrorCode = p0.errorCode()
                        deferred.complete(false)
                        if (reBuildWayline != null) {
                            File(reBuildWayline).delete()
                        }
                    }
                })
                deferred.await()
            }
            AppLog.i(TAG, "finish push $pushState $pushErrorCode")
            if (pushState != true) {
                syncExecuteReply(parseData.method!!, 500, "航线上传无人机失败：$pushErrorCode", parseData.tid)
                return@launch
            }
            // 执行航线
            currentWaylineBlockReason(plannedDrone)?.let {
                syncExecuteReply(parseData.method!!, 500, mainActivity.getString(it), parseData.tid)
                return@launch
            }
            WaypointMissionManager.getInstance().startMission(waypointDTO.waylineID+".kmz", object:
                CommonCallbacks.CompletionCallback {
                override fun onSuccess() {
                    syncExecuteReply(parseData.method!!, 0, "航线开始执行", parseData.tid)
                    AppLog.i(TAG, "startMission success")
                }

                override fun onFailure(p0: IDJIError) {
                    syncExecuteReply(parseData.method!!, 500, "执行航线失败：${p0.errorCode()}", parseData.tid)
                    AppLog.e(TAG, "startMission error ${p0.description()}")
                }

            })
        }
    }

    private fun handleFlighttaskPause(parseData: UavProductMqttPayload<*>) {
        ioScope.launch {
            WaypointMissionManager
                .getInstance()
                .pauseMission(object : CommonCallbacks.CompletionCallback {
                    override fun onSuccess() {
                        syncExecuteReply(parseData.method!!, 0, "航线已暂停", parseData.tid)
                        AppLog.i(TAG, "pauseMission success")
                    }

                    override fun onFailure(p0: IDJIError) {
                        syncExecuteReply(parseData.method!!, 500, "航线暂停失败:${p0.errorCode()}", parseData.tid)
                        AppLog.e(TAG, "pauseMission failure $p0")
                    }
                })
        }
    }


    private fun handleFlighttaskRecovery(parseData: UavProductMqttPayload<*>) {
        ioScope.launch {
            // 验证是否在智能返航或降落中
            val goHomeStatus = KeyManager.getInstance().getValue(KeyTools.createKey(FlightControllerKey.KeyGoHomeStatus))
            if (GoHomeState.RETURNING_TO_HOME == goHomeStatus) {
                syncExecuteReply(parseData.method!!, 500, "飞行器返航中", parseData.tid)
                return@launch
            }
            if (GoHomeState.LANDING == goHomeStatus) {
                syncExecuteReply(parseData.method!!, 500, "飞行器降落中", parseData.tid)
                return@launch
            }

            WaypointMissionManager
                .getInstance()
                .resumeMission( object : CommonCallbacks.CompletionCallback {
                    override fun onSuccess() {
                        syncExecuteReply(parseData.method!!, 0, "航线已恢复", parseData.tid)
                        AppLog.i(TAG, "resumeMission success")
                    }

                    override fun onFailure(p0: IDJIError) {
                        syncExecuteReply(parseData.method!!, 500, "航线恢复失败:${p0.errorCode()}", parseData.tid)
                        AppLog.e(TAG, "resumeMission failure $p0")
                    }
                })
        }
    }

    private fun handleFlighttaskUndo(message: MqttMessage) {
        val type: Type = object : TypeToken<UavProductMqttPayload<UavProductFlightTaskExecuteDTO>>() {}.type

        val parseData:UavProductMqttPayload<UavProductFlightTaskExecuteDTO> = GsonSingleton.gson.fromJson(message.payload.toString(Charsets.UTF_8), type);
        val waypointDTO = parseData.data
        if (waypointDTO.waypointId.isBlank()) {
            AppLog.i(TAG, "handleFlighttaskExecute failure waypointId is null or blank")
            // 发送执行结果消息
            syncExecuteReply(parseData.method!!, 502, "航线ID为空", parseData.tid)
            return;
        }
        val execWaylineFileName = mainActivity.waypointMissionVm.waylineExecutingInfo.value?.missionFileName
        if (execWaylineFileName.isNullOrBlank()) {
            syncExecuteReply(parseData.method!!, 500, "没有找到执行的航线", parseData.tid)
            return;
        }

        ioScope.launch {
            WaypointMissionManager
                .getInstance()
                .stopMission(execWaylineFileName,object: CommonCallbacks.CompletionCallback {
                    override fun onSuccess() {
                        syncExecuteReply(parseData.method!!, 0, "航线已取消", parseData.tid)
                        waylineRepository.clearWaypoint()
                        AppLog.i(TAG, "stopMission success")
                    }

                    override fun onFailure(p0: IDJIError) {
                        syncExecuteReply(parseData.method!!, 500, "航线取消失败:${p0.errorCode()}", parseData.tid)
                        AppLog.e(TAG, "stopMission failure $p0")
                    }
                })
        }
    }

    private fun handleReturnHome(payloadData: UavProductMqttPayload<*>) {
        ioScope.launch {
            KeyManager.getInstance().performAction(KeyTools.createKey(FlightControllerKey.KeyStartGoHome), object: CompletionCallbackWithParam<EmptyMsg>{
                override fun onSuccess(p0: EmptyMsg?) {
                    syncExecuteReply(payloadData.method!!, 0, "开始返航", payloadData.tid)
                    AppLog.i(TAG, "startGoHome success")
                    // 识别当前是否有执行中航线，如果有则清空界面数据
                    waylineRepository.clearWaypoint()
                }

                override fun onFailure(p0: IDJIError) {
                    syncExecuteReply(payloadData.method!!, 500, "一键返航失败", payloadData.tid)
                    AppLog.e(TAG, "startGoHome failure $p0")
                }

            })
        }
    }

    private fun handleReturnHomeCancel(payloadData: UavProductMqttPayload<*>) {
        ioScope.launch {
            KeyManager.getInstance().performAction(KeyTools.createKey(FlightControllerKey.KeyStopGoHome), object: CompletionCallbackWithParam<EmptyMsg>{
                override fun onSuccess(p0: EmptyMsg?) {
                    syncExecuteReply(payloadData.method!!, 0, "暂停返航", payloadData.tid)
                    AppLog.i(TAG, "startGoHome success")
                }

                override fun onFailure(p0: IDJIError) {
                    syncExecuteReply(payloadData.method!!, 500, "停止返航失败", payloadData.tid)
                    AppLog.e(TAG, "startGoHome failure $p0")
                }

            })
        }
    }

    /**
     * 发送触发状态数据
     */
    fun syncDataState(stateDTO: Any, methodStr:String) {
        ioScope.launch {
            mqttManager.syncDataState(stateDTO, methodStr = methodStr)
        }
    }

    private fun handleUavTakeOff(parseData: UavProductMqttPayload<*>) {
        // 验证是否在智能返航或降落中
        val goHomeStatus = KeyManager.getInstance().getValue(KeyTools.createKey(FlightControllerKey.KeyIsFlying))
        if (true == goHomeStatus) {
            syncExecuteReply(parseData.method!!, 500, "飞行器已在飞行中", parseData.tid)
            return
        }

        KeyManager.getInstance().performAction(KeyTools.createKey(FlightControllerKey.KeyStartTakeoff), object:CompletionCallbackWithParam<EmptyMsg>{
            override fun onSuccess(p0: EmptyMsg?) {
                syncExecuteReply(parseData.method!!, 0, "开始起飞", parseData.tid)

                AppLog.i(TAG, "startTakeOff success")
            }

            override fun onFailure(p0: IDJIError) {
                syncExecuteReply(parseData.method!!, 500, "起飞失败：${p0.errorCode()}", parseData.tid)
                AppLog.i(TAG, "startTakeOff failuer")
            }
        })
    }

    private fun handleUavTakeOffStop(parseData: UavProductMqttPayload<*>) {
        KeyManager.getInstance().performAction(KeyTools.createKey(FlightControllerKey.KeyStopTakeoff), object:CompletionCallbackWithParam<EmptyMsg>{
            override fun onSuccess(p0: EmptyMsg?) {
                syncExecuteReply(parseData.method!!, 0, "停止起飞", parseData.tid)
                AppLog.i(TAG, "stopTakeOff success")
            }

            override fun onFailure(p0: IDJIError) {
                syncExecuteReply(parseData.method!!, 500, "停止起飞失败：${p0.errorCode()}", parseData.tid)
                AppLog.i(TAG, "stopTakeOff failuer")
            }
        })
    }



    private fun handleUavLanding(parseData: UavProductMqttPayload<*>) {
        // 验证是否在智能返航或降落中
        val goHomeStatus = KeyManager.getInstance().getValue(KeyTools.createKey(FlightControllerKey.KeyIsFlying))
        if (false == goHomeStatus) {
            syncExecuteReply(parseData.method!!, 500, "飞行器已降落", parseData.tid)
            return
        }
        KeyManager.getInstance().performAction(KeyTools.createKey(FlightControllerKey.KeyStartAutoLanding), object:CompletionCallbackWithParam<EmptyMsg>{
            override fun onSuccess(p0: EmptyMsg?) {
                syncExecuteReply(parseData.method!!, 0, "开始降落", parseData.tid)
                AppLog.i(TAG, "StartAutoLanding success")
            }

            override fun onFailure(p0: IDJIError) {
                syncExecuteReply(parseData.method!!, 500, "降落失败：${p0.errorCode()}", parseData.tid)
                AppLog.i(TAG, "StartAutoLanding failuer")
            }
        })
    }

    private fun handleUavLandingStop(parseData: UavProductMqttPayload<*>) {
        KeyManager.getInstance().performAction(KeyTools.createKey(FlightControllerKey.KeyStopAutoLanding), object:CompletionCallbackWithParam<EmptyMsg>{
            override fun onSuccess(p0: EmptyMsg?) {
                syncExecuteReply(parseData.method!!, 0, "停止降落", parseData.tid)
                AppLog.i(TAG, "StopAutoLanding success")
            }

            override fun onFailure(p0: IDJIError) {
                syncExecuteReply(parseData.method!!, 500, "停止降落失败：${p0.errorCode()}", parseData.tid)
                AppLog.i(TAG, "StopAutoLanding failuer")
            }
        })
    }

    private fun handleUavLandingConfirm(parseData: UavProductMqttPayload<*>) {
        KeyManager.getInstance().performAction(KeyTools.createKey(FlightControllerKey.KeyConfirmLanding), object:CompletionCallbackWithParam<EmptyMsg>{
            override fun onSuccess(p0: EmptyMsg?) {
                syncExecuteReply(parseData.method!!, 0, "确认降落", parseData.tid)
                AppLog.i(TAG, "KeyConfirmLanding success")
            }

            override fun onFailure(p0: IDJIError) {
                syncExecuteReply(parseData.method!!, 500, "确认降落失败：${p0.errorCode()}", parseData.tid)
                AppLog.i(TAG, "KeyConfirmLanding failuer")
            }
        })
    }

    private fun handleUavFlyToPoint(message: MqttMessage) {
        val type: Type = object : TypeToken<UavProductMqttPayload<UavProductFlyToDTO>>() {}.type

        val parseData:UavProductMqttPayload<UavProductFlyToDTO> = GsonSingleton.gson.fromJson(message.payload.toString(Charsets.UTF_8), type);

        // 使用航线功能实现
        ioScope.launch {
            var currentMission = flightRepository.missionState.value
            // 获得飞机当前位置信息,确定飞机出于飞行状态才可以进行飞行
            val isFlying = KeyManager.getInstance().getValue(KeyTools.createKey(FlightControllerKey.KeyIsFlying))
            if (isFlying != true) {
                syncExecuteReply(parseData.method!!, 500, "无人机需要处于飞行状态", parseData.tid)
                return@launch
            }
            // 验证是否在智能返航或降落中
            val goHomeStatus = KeyManager.getInstance().getValue(KeyTools.createKey(FlightControllerKey.KeyGoHomeStatus))
            if (GoHomeState.RETURNING_TO_HOME == goHomeStatus) {
                syncExecuteReply(parseData.method!!, 500, "飞行器返航中", parseData.tid)
                return@launch
            }
            if (GoHomeState.LANDING == goHomeStatus) {
                syncExecuteReply(parseData.method!!, 500, "飞行器降落中", parseData.tid)
                return@launch
            }
            // 获得无人机当前位置
            val currentLocation = KeyManager.getInstance().getValue(KeyTools.createKey(FlightControllerKey.KeyAircraftLocation3D))
            if (currentLocation == null) {
                syncExecuteReply(parseData.method!!, 500, "无人机位置异常", parseData.tid)
                return@launch
            }
            // 获得飞行器类型信息
            val waylineMission = WaylineMission()
            val waylineMissionConfig = WaylineMissionConfig(WaylineFlyToWaylineMode.SAFELY,
                WaylineFinishedAction.NO_ACTION, WaylineExitOnRCLostBehavior.GO_ON, WaylineExitOnRCLostAction.HOVER,
                parseData.data.maxSpeed, parseData.data.relativeAlt ?: 20.0, false,
                WaylineLocationCoordinate3D(), false,
                0.0,false,
                0.0, // takeOffPositionYaw (SDK default)
                WaylineLocationCoordinate3D(), false,
                null,
                mutableListOf(),
                0.0,false,
                WaylineAvoidInfo(),false, false, null,false
            )
            val template = Template()
            template.templateId = 0
            template.coordinateParam = WaylineCoordinateParam.fromJson("{\"coordinateMode\":0," +
                    "\"altitudeMode\":1,\"globalShootHeight\":0.0,\"isGlobalShootHeightSet\":false," +
                    "\"surfaceFollowParam\":{},\"isSurfaceFollowParamSet\":false,\"positioningType\":0," +
                    "\"isWaylinePositioningTypeSet\":false}")
            template.transitionalSpeed = parseData.data.maxSpeed
            template.useGlobalTransitionalSpeed = true
            template.autoFlightSpeed = parseData.data.maxSpeed
            template.waypointInfo = WaylineTemplateWaypointInfo(null, false,
                null, false, WaylineWaypointTurnMode.TO_POINT_AND_STOP_WITH_DISCONTINUITY_CURVATURE,true,
                true,
                null,false,null,false,
                mutableListOf(WaylineWaypoint(
                    0, WaylineLocationCoordinate2D(currentLocation.latitude, currentLocation.longitude),
                    parseData.data.relativeAlt,false,
                    parseData.data.relativeAlt,
                    null,false,true,
                    null,false,true,
                    null,false,true,
                    parseData.data.maxSpeed,true,true,
                    0.0,false,false
                ),WaylineWaypoint(
                    1, WaylineLocationCoordinate2D(parseData.data.lat, parseData.data.lon),parseData.data.relativeAlt,false,
                    parseData.data.relativeAlt,
                    null,false,true,
                    null,false,true,
                    null,false,true,
                    parseData.data.maxSpeed,true,true,
                    0.0,false,false
                ),),null,
                WaylineWaypointPitchMode.MANUALLY,false,null
            )
            template.payloadParam = mutableListOf()
            // 航线临时名称
            val tmpWaylineId = UUID.randomUUID().toString()
            var waylineDir =
                File(mainActivity.applicationContext.getExternalFilesDir(null), "wayline")
            if (!waylineDir.exists()) {
                waylineDir.mkdirs()
            }
            val tmpWaylineFile = File(waylineDir, "$tmpWaylineId.kmz")
            // 生成航线文件
            WPMZManager.getInstance().generateKMZFile(tmpWaylineFile.absolutePath, waylineMission, waylineMissionConfig, template)
            // 保存临时执行航线id
            var kmzInfo = WPMZManager.getInstance().getKMZInfo(tmpWaylineFile.absolutePath)
            if (kmzInfo.waylineWaylinesParseInfo.error.value.value() != 0) {
                syncExecuteReply(parseData.method!!, 500, "任务航线错误", parseData.tid)
                return@launch
            }
            val toSetWaylineDTO = WaylineDTO(tmpWaylineId, "指点飞行航线",
                localFile = tmpWaylineFile.absolutePath, waylinePointNum =  1, kmzInfo = kmzInfo)
            // 判断如果当前有执行航线，则停止
            // 执行前终止前一个航线
            if (currentMission.waylineId != null) {
                WaypointMissionManager.getInstance().stopMission("${currentMission.waylineId}.kmz",object:CompletionCallback{
                    override fun onSuccess() {
                        AppLog.i(TAG, "stopmission success ${currentMission.waylineId}.kmz")
                    }

                    override fun onFailure(p0: IDJIError) {
                        AppLog.i(TAG, "stopmission failure ${currentMission.waylineId}.kmz")
                    }

                })
            }

            waylineRepository.setWaypointId(tmpWaylineId)

            waylineRepository.setWaypointObj(toSetWaylineDTO)
            // 上传航线
            var pushState:Boolean? = null
            var pushErrorCode:String? = null

            runBlocking {
                val deferred = CompletableDeferred<Boolean>()
                WaypointMissionManager.getInstance().pushKMZFileToAircraft(tmpWaylineFile.absolutePath, object:
                    CommonCallbacks.CompletionCallbackWithProgress<Double> {
                    override fun onProgressUpdate(p0: Double?) {
                        //进度不跟踪
                    }

                    override fun onSuccess() {
                        pushState = true
                        deferred.complete(true)
                        // 表示上传航线成功
                        tmpWaylineFile.delete()
                    }

                    override fun onFailure(p0: IDJIError) {
                        pushState = false
                        pushErrorCode = p0.errorCode()
                        deferred.complete(false)
                        tmpWaylineFile.delete()
                    }
                })
                deferred.await()
            }
            AppLog.i(TAG, "finish push $pushState $pushErrorCode")
            if (pushState != true) {
                syncExecuteReply(parseData.method!!, 500, "航线上传无人机失败：$pushErrorCode", parseData.tid)
                return@launch
            }

            // 执行航线
            WaypointMissionManager.getInstance().startMission(tmpWaylineId+".kmz", object:
                CommonCallbacks.CompletionCallback {
                override fun onSuccess() {
                    syncExecuteReply(parseData.method!!, 0, "航线开始执行", parseData.tid)
                    AppLog.i(TAG, "startMission success")
                }

                override fun onFailure(p0: IDJIError) {
                    syncExecuteReply(parseData.method!!, 500, "执行航线失败：${p0.errorCode()}", parseData.tid)
                    AppLog.e(TAG, "startMission error ${p0.description()}")
                }
            })
        }
    }

    private fun handleUavFlyToPointStop(parseData: UavProductMqttPayload<*>) {
        var currentMission = flightRepository.missionState.value

        // 取消航线
        if (mainActivity.waypointMissionVm.loadWaypointDTO?.waylineName != "指点飞行航线" || currentMission.waylineId == null) {
            // 没有待取消的指点飞行任务
            syncExecuteReply(parseData.method!!, 500, "没有待取消的指点飞行任务", parseData.tid)
            return
        }
        // 停止航线
        ioScope.launch {
            WaypointMissionManager
                .getInstance()
                .stopMission(currentMission.waylineId+".kmz",object: CommonCallbacks.CompletionCallback {
                    override fun onSuccess() {
                        syncExecuteReply(parseData.method!!, 0, "任务已取消", parseData.tid)
                        waylineRepository.clearWaypoint()
                        AppLog.i(TAG, "handleUavFlyToPointStop success")
                    }

                    override fun onFailure(p0: IDJIError) {
                        syncExecuteReply(parseData.method!!, 500, "任务取消失败:${p0.errorCode()}", parseData.tid)
                        AppLog.e(TAG, "handleUavFlyToPointStop failure $p0")
                    }
                })
        }
    }

    private fun handleUavDroneControl(message: MqttMessage) {
        val type: Type = object : TypeToken<UavProductMqttPayload<UavProductDroneControl>>() {}.type
        val parseData:UavProductMqttPayload<UavProductDroneControl> = GsonSingleton.gson.fromJson(message.payload.toString(Charsets.UTF_8), type);
        val controlData = parseData.data
        // 执行虚拟摇杆命令
        val controlParam = VirtualStickFlightControlParam(controlData.y, controlData.x,controlData.w, controlData.h,VerticalControlMode.VELOCITY,
            RollPitchControlMode.VELOCITY,YawControlMode.ANGULAR_VELOCITY, FlightCoordinateSystem.BODY)
        VirtualStickManager.getInstance().sendVirtualStickAdvancedParam(controlParam)
        // 返回响应数据
        syncExecuteReply(parseData.method!!, 0, "", parseData.tid, DroneControlReturnDTO(seq = controlData.seq))
    }

    private fun handleUavHoldControl(message: MqttMessage) {
        val type: Type = object : TypeToken<UavProductMqttPayload<UavProductHoldControlDTO>>() {}.type
        val parseData:UavProductMqttPayload<UavProductHoldControlDTO?> = GsonSingleton.gson.fromJson(message.payload.toString(Charsets.UTF_8), type);
        ioScope.launch {
            val limitCfg = parseData.data
            // 判断是否设置限高、限远
            if (limitCfg?.heightLimit != null) {
                val setResult = withContext(Dispatchers.IO) {
                    val deferred = CompletableDeferred<Boolean>()
                    KeyManager.getInstance().setValue(KeyTools.createKey(FlightControllerKey.KeyHeightLimit), limitCfg.heightLimit,object:CompletionCallback{
                        override fun onSuccess() {
                            AppLog.i(TAG, "setValue heightlimit success ${limitCfg.heightLimit}")
                            deferred.complete(true)
                        }

                        override fun onFailure(p0: IDJIError) {
                            AppLog.i(TAG, "setValue heightlimit failure ${limitCfg.heightLimit} ${p0.errorCode()}")
                            syncExecuteReply(parseData.method!!, 500, "设置限高失败：${p0.errorCode()}", parseData.tid)
                            deferred.complete(false)
                        }

                    })
                    return@withContext deferred.await()
                }
                if (!setResult) {
                    return@launch
                }

            }
            if (limitCfg?.distanceLimitEnabled != null) {
                val setResult = withContext(Dispatchers.IO) {
                    val deferred = CompletableDeferred<Boolean>()
                    KeyManager.getInstance().setValue(KeyTools.createKey(FlightControllerKey.KeyDistanceLimitEnabled), limitCfg.distanceLimitEnabled,object:CompletionCallback{
                        override fun onSuccess() {
                            AppLog.i(TAG, "setValue KeyDistanceLimitEnabled success ${limitCfg.distanceLimitEnabled}")
                            deferred.complete(true)
                        }

                        override fun onFailure(p0: IDJIError) {
                            AppLog.i(TAG, "setValue KeyDistanceLimitEnabled failure ${limitCfg.distanceLimitEnabled} ${p0.errorCode()}")
                            syncExecuteReply(parseData.method!!, 500, "设置限远状态失败：${p0.errorCode()}", parseData.tid)
                            deferred.complete(false)
                        }

                    })
                    return@withContext deferred.await()
                }
                if (!setResult) {
                    return@launch
                }

                if (limitCfg.distanceLimitEnabled) {
                    if (limitCfg?.distanceLimit == null) {
                        syncExecuteReply(parseData.method!!, 500, "请设置限远值", parseData.tid)
                        return@launch
                    }
                    val setResult = withContext(Dispatchers.IO) {
                        val deferred = CompletableDeferred<Boolean>()
                        KeyManager.getInstance().setValue(KeyTools.createKey(FlightControllerKey.KeyDistanceLimit), limitCfg.distanceLimit,object:CompletionCallback{
                            override fun onSuccess() {
                                AppLog.i(TAG, "setValue KeyDistanceLimit success ${limitCfg.distanceLimit}")
                                deferred.complete(true)
                            }

                            override fun onFailure(p0: IDJIError) {
                                AppLog.i(TAG, "setValue KeyDistanceLimit failure ${limitCfg.distanceLimit} ${p0.errorCode()}")
                                syncExecuteReply(parseData.method!!, 500, "设置限远失败：${p0.errorCode()}", parseData.tid)
                                deferred.complete(false)
                            }

                        })
                        return@withContext deferred.await()
                    }
                    if (!setResult) {
                        return@launch
                    }
                }
            }
            // 设置虚拟摇杆开启+高级控制开启
            VirtualStickManager.getInstance().enableVirtualStick(object:CompletionCallback{
                override fun onSuccess() {
                    AppLog.i(TAG, "setValue enableVirtualStick success")
                    VirtualStickManager.getInstance().setVirtualStickAdvancedModeEnabled(true)
                    syncExecuteReply(parseData.method!!, 0, "", parseData.tid)

                }

                override fun onFailure(p0: IDJIError) {
                    AppLog.i(TAG, "setValue enableVirtualStick failure ${p0.errorCode()}")
                    syncExecuteReply(parseData.method!!, 500, "获取控制权限失败：${p0.errorCode()}", parseData.tid)
                }
            })
        }
    }

    private fun handleUavFreeControl(parseData: UavProductMqttPayload<*>) {
        ioScope.launch {
            // 设置虚拟摇杆开启+高级控制开启
            VirtualStickManager.getInstance().disableVirtualStick(object:CompletionCallback{
                override fun onSuccess() {
                    AppLog.i(TAG, "setValue disableVirtualStick success")
                    VirtualStickManager.getInstance().setVirtualStickAdvancedModeEnabled(true)
                    syncExecuteReply(parseData.method!!, 0, "", parseData.tid)
                }

                override fun onFailure(p0: IDJIError) {
                    AppLog.i(TAG, "setValue disableVirtualStick failure ${p0.errorCode()}")
                    syncExecuteReply(parseData.method!!, 500, "释放控制权限失败：${p0.errorCode()}", parseData.tid)
                }
            })
        }
    }

    private fun handleUavPullCfg(parseData: UavProductMqttPayload<*>) {
        ioScope.launch {

            val heightLimitResult = KeyManager.getInstance().getValue(KeyTools.createKey(FlightControllerKey.KeyHeightLimit))
            val heightLimitRange = KeyManager.getInstance().getValue(KeyTools.createKey(FlightControllerKey.KeyHeightLimitRange))
            val distanceLimitEnabled = KeyManager.getInstance().getValue(KeyTools.createKey(FlightControllerKey.KeyDistanceLimitEnabled))
            val distanceLimitRange = KeyManager.getInstance().getValue(KeyTools.createKey(FlightControllerKey.KeyDistanceLimitRange))
            val distanceLimit = KeyManager.getInstance().getValue(KeyTools.createKey(FlightControllerKey.KeyDistanceLimit))

            val uavCfgDTO = UavCfgDTO(heightLimit = heightLimitResult,
                heightLimitRange = heightLimitRange?.let{ "${heightLimitRange.min},${heightLimitRange.max}"},
                distanceLimitEnabled = distanceLimitEnabled,
                distanceLimitRange = distanceLimitRange?.let{ "${distanceLimitRange.min},${distanceLimitRange.max}"},
                distanceLimit = distanceLimit
                )
            syncExecuteReply(parseData.method!!, 0, "", parseData.tid, uavCfgDTO)
        }
    }

    private fun parseGimbalIndex(payloadIndex:String?):ComponentIndexType? {
        val indexKey = payloadIndex?.split("-")?.getOrNull(2)

        return when(indexKey) {
            "0" -> ComponentIndexType.LEFT_OR_MAIN
            "1" -> ComponentIndexType.RIGHT
            "2" -> ComponentIndexType.UP
            "7" -> ComponentIndexType.FPV
            else -> null
        }
    }

    private fun handleGimbalControl(message: MqttMessage) {
        val type: Type = object : TypeToken<UavProductMqttPayload<PayloadControlDTO>>() {}.type
        val parseData:UavProductMqttPayload<PayloadControlDTO?> = GsonSingleton.gson.fromJson(message.payload.toString(Charsets.UTF_8), type);

        // 识别负载位置
        val gimbalIndex = parseGimbalIndex(parseData.data?.payloadIndex)
        if (gimbalIndex == null) {
            syncExecuteReply(parseData.method!!, 500, "无效负载", parseData.tid)
            return
        }

        val gimbalSpeedRotation = GimbalSpeedRotation()

        parseData.data?.pitchSpeed?.let{
            gimbalSpeedRotation.pitch = it
        }
        parseData.data?.yawSpeed?.let{
            gimbalSpeedRotation.yaw = it
        }
        KeyManager.getInstance()
            .performAction(KeyTools.createKey(GimbalKey.KeyRotateBySpeed, gimbalIndex), gimbalSpeedRotation, object :
                CompletionCallbackWithParam<EmptyMsg> {
                override fun onSuccess(p0: EmptyMsg?) {
                    syncExecuteReply(parseData.method!!, 0, null, parseData.tid)
                    AppLog.i(TAG, "KeyRotateBySpeed success")
                }

                override fun onFailure(p0: IDJIError) {
                    syncExecuteReply(parseData.method!!, 500, "云台控制失败：${p0.errorCode()}", parseData.tid)
                    AppLog.i(TAG, "KeyRotateBySpeed failure ${p0.errorCode()}")
                }
            })

    }

    private fun handleGimbalReset(message: MqttMessage) {
        val type: Type = object : TypeToken<UavProductMqttPayload<PayloadControlDTO>>() {}.type
        val parseData:UavProductMqttPayload<PayloadControlDTO?> = GsonSingleton.gson.fromJson(message.payload.toString(Charsets.UTF_8), type);

        // 识别负载位置
        val gimbalIndex = parseGimbalIndex(parseData.data?.payloadIndex)
        if (gimbalIndex == null) {
            syncExecuteReply(parseData.method!!, 500, "无效负载", parseData.tid)
            return
        }
        var gimbalResetType = when(parseData.data?.resetMode) {
            0 -> GimbalResetType.PITCH_YAW
            1 -> GimbalResetType.PITCH_UP_OR_DOWN_WITH_YAW_CENTER
            2 -> GimbalResetType.ONLY_YAW
            3 -> GimbalResetType.PITCH_UP_OR_DOWN
            else -> null
        }
        if (gimbalResetType == null) {
            syncExecuteReply(parseData.method!!, 500, "无效重置命令", parseData.tid)
            return
        }


        KeyManager.getInstance()
            .performAction(KeyTools.createKey(GimbalKey.KeyGimbalReset, gimbalIndex), gimbalResetType, object :
                CompletionCallbackWithParam<EmptyMsg> {
                override fun onSuccess(p0: EmptyMsg?) {
                    syncExecuteReply(parseData.method!!, 0, null, parseData.tid)
                    AppLog.i(TAG, "KeyGimbalReset success")
                }

                override fun onFailure(p0: IDJIError) {
                    syncExecuteReply(parseData.method!!, 500, "云台重置失败：${p0.errorCode()}", parseData.tid)
                    AppLog.i(TAG, "KeyGimbalReset failure ${p0.errorCode()}")
                }
            })
    }

    private fun handleCameraLensSwitch(message: MqttMessage) {
        val type: Type = object : TypeToken<UavProductMqttPayload<PayloadControlDTO>>() {}.type
        val parseData:UavProductMqttPayload<PayloadControlDTO?> = GsonSingleton.gson.fromJson(message.payload.toString(Charsets.UTF_8), type);

        // 识别负载位置
        val gimbalIndex = parseGimbalIndex(parseData.data?.payloadIndex)
        if (gimbalIndex == null) {
            syncExecuteReply(parseData.method!!, 500, "无效负载", parseData.tid)
            return
        }
        val sourceType = parseData.data?.cameraLens?.let { CameraVideoStreamSourceType.find(it) }
        if (sourceType == null) {
            syncExecuteReply(parseData.method!!, 500, "无效镜头类型", parseData.tid)
            return
        }
        KeyManager.getInstance()
            .setValue(KeyTools.createKey(CameraKey.KeyCameraVideoStreamSource, gimbalIndex), sourceType, object :
                CompletionCallback {
                override fun onSuccess() {
                    syncExecuteReply(parseData.method!!, 0, null, parseData.tid)
                    AppLog.i(TAG, "KeyCameraVideoStreamSource success")
                }

                override fun onFailure(p0: IDJIError) {
                    syncExecuteReply(parseData.method!!, 500, "切换镜头失败：${p0.errorCode()}", parseData.tid)
                    AppLog.i(TAG, "KeyCameraVideoStreamSource failure ${p0.errorCode()}")
                }

            })

    }

    private fun handleCameraZoom(message: MqttMessage) {
        val type: Type = object : TypeToken<UavProductMqttPayload<PayloadControlDTO>>() {}.type
        val parseData:UavProductMqttPayload<PayloadControlDTO?> = GsonSingleton.gson.fromJson(message.payload.toString(Charsets.UTF_8), type);

        // 识别负载位置
        val gimbalIndex = parseGimbalIndex(parseData.data?.payloadIndex)
        if (gimbalIndex == null) {
            syncExecuteReply(parseData.method!!, 500, "无效负载", parseData.tid)
            return
        }
        val sourceType = parseData.data?.cameraLens?.let {
            val lensTypeIndex =
            when(it) {
                0 -> 65534
                1 -> 1
                2 -> 0
                3 -> 2
                else -> null
            }
            lensTypeIndex?.let{CameraLensType.find(it)}
        }
        if (sourceType == null) {
            syncExecuteReply(parseData.method!!, 500, "无效镜头类型", parseData.tid)
            return
        }
        val zoom = parseData.data.zoom
        if (zoom == null) {
            syncExecuteReply(parseData.method!!, 500, "无效变焦倍数", parseData.tid)
            return
        }
        KeyManager.getInstance()
            .setValue(KeyTools.createCameraKey(CameraKey.KeyCameraZoomRatios, gimbalIndex, sourceType), zoom, object :
                CompletionCallback {
                override fun onSuccess() {
                    syncExecuteReply(parseData.method!!, 0, null, parseData.tid)
                    AppLog.i(TAG, "KeyCameraZoomRatios success")
                }

                override fun onFailure(p0: IDJIError) {
                    syncExecuteReply(parseData.method!!, 500, "变焦失败：${p0.errorCode()}", parseData.tid)
                    AppLog.i(TAG, "KeyCameraZoomRatios failure ${p0.errorCode()}")
                }

            })

    }

    private fun handleCameraTakePhoto(message: MqttMessage) {
        val type: Type = object : TypeToken<UavProductMqttPayload<PayloadControlDTO>>() {}.type
        val parseData:UavProductMqttPayload<PayloadControlDTO?> = GsonSingleton.gson.fromJson(message.payload.toString(Charsets.UTF_8), type);

        // 识别负载位置
        val gimbalIndex = parseGimbalIndex(parseData.data?.payloadIndex)
        if (gimbalIndex == null) {
            syncExecuteReply(parseData.method!!, 500, "无效负载", parseData.tid)
            return
        }
        KeyManager.getInstance()
            .performAction(KeyTools.createKey(CameraKey.KeyStartShootPhoto, gimbalIndex), object :
                CompletionCallbackWithParam<EmptyMsg> {
                override fun onSuccess(p0: EmptyMsg?) {
                    syncExecuteReply(parseData.method!!, 0, null, parseData.tid)
                    AppLog.i(TAG, "KeyStartShootPhoto success")
                }

                override fun onFailure(p0: IDJIError) {
                    syncExecuteReply(parseData.method!!, 500, "开始拍照失败：${p0.errorCode()}", parseData.tid)
                    AppLog.i(TAG, "KeyStartShootPhoto failure ${p0.errorCode()}")
                }
            })

    }
    private fun handleCameraRecordingStart(message: MqttMessage) {
        val type: Type = object : TypeToken<UavProductMqttPayload<PayloadControlDTO>>() {}.type
        val parseData:UavProductMqttPayload<PayloadControlDTO?> = GsonSingleton.gson.fromJson(message.payload.toString(Charsets.UTF_8), type);

        // 识别负载位置
        val gimbalIndex = parseGimbalIndex(parseData.data?.payloadIndex)
        if (gimbalIndex == null) {
            syncExecuteReply(parseData.method!!, 500, "无效负载", parseData.tid)
            return
        }
        KeyManager.getInstance()
            .performAction(KeyTools.createKey(CameraKey.KeyStartRecord, gimbalIndex), object :
                CompletionCallbackWithParam<EmptyMsg> {
                override fun onSuccess(p0: EmptyMsg?) {
                    syncExecuteReply(parseData.method!!, 0, null, parseData.tid)
                    AppLog.i(TAG, "KeyStartRecord success")
                }

                override fun onFailure(p0: IDJIError) {
                    syncExecuteReply(parseData.method!!, 500, "开始录像失败：${p0.errorCode()}", parseData.tid)
                    AppLog.i(TAG, "KeyStartRecord failure ${p0.errorCode()}")
                }
            })

    }

    private fun handleCameraRecordingStop(message: MqttMessage) {
        val type: Type = object : TypeToken<UavProductMqttPayload<PayloadControlDTO>>() {}.type
        val parseData:UavProductMqttPayload<PayloadControlDTO?> = GsonSingleton.gson.fromJson(message.payload.toString(Charsets.UTF_8), type);

        // 识别负载位置
        val gimbalIndex = parseGimbalIndex(parseData.data?.payloadIndex)
        if (gimbalIndex == null) {
            syncExecuteReply(parseData.method!!, 500, "无效负载", parseData.tid)
            return
        }

        KeyManager.getInstance()
            .performAction(KeyTools.createKey(CameraKey.KeyStopRecord, gimbalIndex), object :
                CompletionCallbackWithParam<EmptyMsg> {
                override fun onSuccess(p0: EmptyMsg?) {
                    syncExecuteReply(parseData.method!!, 0, null, parseData.tid)
                    AppLog.i(TAG, "KeyStartRecord success")
                }

                override fun onFailure(p0: IDJIError) {
                    syncExecuteReply(parseData.method!!, 500, "停止录像失败：${p0.errorCode()}", parseData.tid)
                    AppLog.i(TAG, "KeyStartRecord failure ${p0.errorCode()}")
                }
            })
    }

    private fun handleCameraChangeMode(message: MqttMessage) {
        val type: Type = object : TypeToken<UavProductMqttPayload<PayloadControlDTO>>() {}.type
        val parseData:UavProductMqttPayload<PayloadControlDTO?> = GsonSingleton.gson.fromJson(message.payload.toString(Charsets.UTF_8), type);

        // 识别负载位置
        val gimbalIndex = parseGimbalIndex(parseData.data?.payloadIndex)
        if (gimbalIndex == null) {
            syncExecuteReply(parseData.method!!, 500, "无效负载", parseData.tid)
            return
        }

        val cameraMode = when(parseData.data?.mode) {
            0 -> CameraMode.PHOTO_NORMAL
            1 -> CameraMode.VIDEO_NORMAL
            else -> null
        }
        if (cameraMode == null) {
            syncExecuteReply(parseData.method!!, 500, "无效相机模式", parseData.tid)
            return
        }
        KeyManager.getInstance()
            .setValue(KeyTools.createKey(CameraKey.KeyCameraMode, gimbalIndex), cameraMode, object :
                CompletionCallback {
                override fun onSuccess() {
                    syncExecuteReply(parseData.method!!, 0, null, parseData.tid)
                    AppLog.i(TAG, "KeyCameraMode success")
                }

                override fun onFailure(p0: IDJIError) {
                    syncExecuteReply(parseData.method!!, 500, "切换相机模式失败：${p0.errorCode()}", parseData.tid)
                    AppLog.i(TAG, "KeyCameraMode failure ${p0.errorCode()}")
                }

            })
    }

    private fun handleLiveStartPush(message: MqttMessage) {
        val type: Type = object : TypeToken<UavProductMqttPayload<LivePushParamDTO>>() {}.type
        val parseData:UavProductMqttPayload<LivePushParamDTO?> = GsonSingleton.gson.fromJson(message.payload.toString(Charsets.UTF_8), type);

        // 识别负载位置
        val gimbalIndex = parseGimbalIndex(parseData.data?.payloadIndex)


        // 设置直播参数
        var liveStreamSettings:LiveStreamSettings? = null
        if (parseData.data?.url != null) {
            when (parseData.data?.urlType) {
                0 -> {
                    // 声网
                    // GB28181
                    val keyValuePairs = parseData.data.url.split("&")

                    // 创建一个空的可变 map
                    val resultMap = mutableMapOf<String, String>()

                    // 将每个键值对放入 map 中
                    for (pair in keyValuePairs) {
                        val (key, value) = pair.split("=")
                        resultMap[key] = value
                    }
                    val agoraConfig = AgoraSettings.Builder()
                        .setChannelId(resultMap.get("channel"))
                        .setToken(resultMap.get("token"))
                        .setUid(resultMap.get("uid"))
                        .setEnableSafety(false)
                        .build()
                    liveStreamSettings = LiveStreamSettings.Builder()
                        .setLiveStreamType(LiveStreamType.AGORA)
                        .setAgoraSettings(agoraConfig)
                        .build()
                }

                1 -> {
                    // rtmp
                    liveStreamSettings = LiveStreamSettings.Builder()
                        .setLiveStreamType(LiveStreamType.RTMP)
                        .setRtmpSettings(
                            RtmpSettings.Builder()
                                .setUrl(parseData.data.url)
                                .build()
                        )
                        .build()
                }

                3 -> {
                    // GB28181
                    val keyValuePairs = parseData.data.url.split("&")

                    // 创建一个空的可变 map
                    val resultMap = mutableMapOf<String, String>()

                    // 将每个键值对放入 map 中
                    for (pair in keyValuePairs) {
                        val (key, value) = pair.split("=")
                        resultMap[key] = value
                    }
                    val gb28181Config = GB28181Settings.Builder()
                        .setServerIP(resultMap.get("serverIP"))
                        .setServerPort(resultMap.get("serverPort")?.toInt() ?: 0)
                        .setServerID(resultMap.get("serverID"))
                        .setAgentID(resultMap.get("agentID"))
                        .setChannel(resultMap.get("channel"))
                        .setLocalPort(resultMap.get("localPort")?.toInt() ?: 0)
                        .setPassword(resultMap.get("agentPassword"))
                        .build()
                    liveStreamSettings = LiveStreamSettings.Builder()
                        .setLiveStreamType(LiveStreamType.GB28181)
                        .setGB28181Settings(gb28181Config)
                        .build()
                }

                4 -> {
                    // WebRTC
                }

                else -> {}
            }
        }
        var streamQuality = when(parseData.data?.videoQuality) {
            0 -> StreamQuality.SD
            1 -> StreamQuality.SD
            2 -> StreamQuality.HD
            3 -> StreamQuality.FULL_HD
            else -> null
        }
        if (liveStreamSettings != null) {
            LiveStreamManager.getInstance().liveStreamSettings = liveStreamSettings
        }
        // 设置相机索引
        if (gimbalIndex != null) {
            LiveStreamManager.getInstance().cameraIndex = gimbalIndex
        }

        // 设置直播质量
        if (streamQuality != null) {
            LiveStreamManager.getInstance().liveStreamQuality = streamQuality
        }

        // 开始直播
        ioScope.launch {
            if(mainActivity.liveStreamVm.startPushStream(gimbalIndex!!)) {
                syncExecuteReply(parseData.method!!, 0, null, parseData.tid)
//                mainActivity.liveStreamVm.syncStreamingStart()
                AppLog.i(TAG, "startstream success")
            } else {
                syncExecuteReply(parseData.method!!, 500, "开启直播失败：", parseData.tid)
                AppLog.i(TAG, "startstream failure")
            }
        }
//
//        mainActivity.liveStreamVm.startCameraStream(object:CompletionCallback{
//            override fun onSuccess() {
//                syncExecuteReply(parseData.method!!, 0, null, parseData.tid)
//                mainActivity.liveStreamVm.syncStreamingStart()
//
//                AppLog.i(TAG, "startstream success")
//            }
//
//            override fun onFailure(p0: IDJIError) {
//                syncExecuteReply(parseData.method!!, 500, "开启直播失败：${p0.errorCode()}", parseData.tid)
//                AppLog.i(TAG, "startstream failure ${p0.errorCode()}")
//            }
//
//        })
    }


    private fun handleLiveStopPush(parseData: UavProductMqttPayload<*>) {
        ioScope.launch {
            val uavInfo= flightRepository.uavInfo.value
            mainActivity.liveStreamVm.currentCameraIndex.value?.let{
                if(mainActivity.liveStreamVm.stopPushStream(it)) {
                    syncExecuteReply(parseData.method!!, 0, null, parseData.tid)
                    flightRepository.updateUavInfo {
                        copy(
                            cIsLiveStreaming = false
                        )
                    }
//                    flightStateFlowModel.flightStateDTO.cameraState.isLiveStreaming = false
                    mainActivity.liveStreamVm.curLiveStreanmStatus.postValue(
                        LiveStreamStatus(0,0,0,0,0,false,
                            VideoResolution(0,0)
                        )
                    )
                    mainActivity.liveStreamVm.syncStreamingStop()
                    AppLog.i(TAG, "stopStream success")
                } else {
                    syncExecuteReply(parseData.method!!, 500, "停止直播失败", parseData.tid)
                    AppLog.i(TAG, "stopStream failure")
                }
            }

        }
//        // 停止直播
//        mainActivity.liveStreamVm.stopCameraStream(object:CompletionCallback{
//            override fun onSuccess() {
//                syncExecuteReply(parseData.method!!, 0, null, parseData.tid)
//                flightStateFlowModel.flightStateDTO.cameraState.isLiveStreaming = false
//                mainActivity.liveStreamVm.curLiveStreanmStatus.postValue(
//                    LiveStreamStatus(0,0,0,0,0,false,
//                        VideoResolution(0,0)
//                    )
//                )
//                mainActivity.liveStreamVm.syncStreamingStop()
//                AppLog.i(TAG, "stopStream success")
//            }
//
//            override fun onFailure(p0: IDJIError) {
//                syncExecuteReply(parseData.method!!, 500, "停止直播失败：${p0.errorCode()}", parseData.tid)
//                AppLog.i(TAG, "stopStream failure ${p0.errorCode()}")
//            }
//
//        })
    }

    private fun handleLiveSetQuality(message: MqttMessage) {
        val type: Type = object : TypeToken<UavProductMqttPayload<LivePushParamDTO>>() {}.type
        val parseData:UavProductMqttPayload<LivePushParamDTO?> = GsonSingleton.gson.fromJson(message.payload.toString(Charsets.UTF_8), type);

        var streamQuality = when(parseData.data?.videoQuality) {
            0 -> StreamQuality.SD
            1 -> StreamQuality.SD
            2 -> StreamQuality.HD
            3 -> StreamQuality.FULL_HD
            else -> StreamQuality.SD
        }
        // 设置直播质量
        LiveStreamManager.getInstance().liveStreamQuality = streamQuality
        syncExecuteReply(parseData.method!!, 0, null, parseData.tid)

    }

    private fun handleLiveSetCamera(message: MqttMessage) {
        val type: Type = object : TypeToken<UavProductMqttPayload<LivePushParamDTO>>() {}.type
        val parseData:UavProductMqttPayload<LivePushParamDTO?> = GsonSingleton.gson.fromJson(message.payload.toString(Charsets.UTF_8), type);

        // 识别负载位置
        val gimbalIndex = parseGimbalIndex(parseData.data?.payloadIndex)
        if (gimbalIndex == null) {
            syncExecuteReply(parseData.method!!, 500, "无效负载", parseData.tid)
            return
        }

        // 设置直播质量
        LiveStreamManager.getInstance().cameraIndex = gimbalIndex

    }

    private fun handleAskMedisState(parseData: UavProductMqttPayload<*>) {
        // 查询待同步媒体数据
        // 判断是否处于飞行界面，如果不是飞行界面提示进入
        val navDestination = mainActivity.mainVm.navDestination.value
        if (navDestination != "flyPage") {
            syncExecuteReply(parseData.method!!, 500, "请进入飞行界面", parseData.tid)
            return
        }
        // 查询同步数据
        ioScope.launch{
            AppLog.i("testststst", "testioscope")
            async {
                mainActivity.flyMediaVm.checkAndGetWaitSyncData()
            }.await()
            mainActivity.flyMediaVm.videoNum.value
            val videoNum = mainActivity.flyMediaVm.videoNum.value ?: 0
            val photoNum = mainActivity.flyMediaVm.photoNum.value ?: 0
            val retryNum = mainActivity.flyMediaVm.retryNum.value ?: 0
            val resultData = MediaSyncStateDTO(videoNum > 0 || photoNum > 0 || retryNum >0 ,videoNum, photoNum, retryNum)
            syncExecuteReply(parseData.method!!, 0, "", parseData.tid, resultData)
        }

    }

    private fun handleStartMediaSync(parseData: UavProductMqttPayload<*>) {
        // 开始同步媒体数据
        val navDestination = mainActivity.mainVm.navDestination.value
        if (navDestination != "flyPage") {
            syncExecuteReply(parseData.method!!, 500, "请进入飞行界面", parseData.tid)
            return
        }
        if (mainActivity.flyMediaVm.enableSyncData.value == true) {
            syncExecuteReply(parseData.method!!, 500, "媒体数据正在同步", parseData.tid)
            return
        }
        mainActivity.flyMediaVm.setEnableSyncData(true)
        syncExecuteReply(parseData.method!!, 0, "媒体数据正在同步", parseData.tid)
    }

    private fun handleStopMediaSync(parseData: UavProductMqttPayload<*>) {
        // 停止同步媒体数据
// 开始同步媒体数据
        val navDestination = mainActivity.mainVm.navDestination.value
        if (navDestination != "flyPage") {
            syncExecuteReply(parseData.method!!, 500, "请进入飞行界面", parseData.tid)
            return
        }
        if (mainActivity.flyMediaVm.enableSyncData.value == false) {
            syncExecuteReply(parseData.method!!, 500, "媒体数据停止同步", parseData.tid)
            return
        }
        mainActivity.flyMediaVm.setEnableSyncData(false)
        syncExecuteReply(parseData.method!!, 0, "媒体数据停止同步", parseData.tid)
    }


    private fun handleFilterRule(message:MqttMessage) {
        val type: Type = object : TypeToken<UavProductMqttPayload<MethaneAdjustRuleDTO>>() {}.type

        val parseData:UavProductMqttPayload<MethaneAdjustRuleDTO> = GsonSingleton.gson.fromJson(message.payload.toString(Charsets.UTF_8), type);
        val filterData = parseData.data

//        val filterCdValue = SharedPreferencesManager.getStringData(ConstantUtil.SHR_FILTER_RULE_CD_VALUE_KEY)
//        val filterCh4Num = SharedPreferencesManager.getStringData(ConstantUtil.SHR_FILTER_RULE_CH4_SAMPLE_NUM_KEY)
        val filterCh4Left = SharedPreferencesManager.getStringData(ConstantUtil.SHR_FILTER_RULE_CH4_VALUE_KEY)

//        if (filterData.filterCd != null) {
//            SharedPreferencesManager.setStringData(ConstantUtil.SHR_FILTER_RULE_CD_VALUE_KEY, filterData.filterCd.toString())
//        } else {
//            SharedPreferencesManager.removeKey(ConstantUtil.SHR_FILTER_RULE_CD_VALUE_KEY)
//        }
//        if (filterData.limitHz != null) {
//            SharedPreferencesManager.setStringData(ConstantUtil.SHR_FILTER_RULE_CH4_SAMPLE_NUM_KEY, filterData.limitHz.toString())
//        } else {
//            SharedPreferencesManager.removeKey(ConstantUtil.SHR_FILTER_RULE_CH4_SAMPLE_NUM_KEY)
//        }

        if (filterData.validRangeLeft != null) {
            SharedPreferencesManager.setStringData(ConstantUtil.SHR_FILTER_RULE_CH4_VALUE_KEY, filterData.validRangeLeft.toString())
        } else {
            SharedPreferencesManager.removeKey(ConstantUtil.SHR_FILTER_RULE_CH4_VALUE_KEY)
        }

        val ruleDTO = MethaneAdjustRuleDTO(validRangeLeft=filterData.validRangeLeft)
        payloadRepository.setMethaneAdjustRule(ruleDTO)


        // 判断如果数据有修改则 处理本地历史数据，如果规则变更则重新计算甲烷历史数据告警记录
        if (filterCh4Left != filterData.validRangeLeft?.toString()) {
            payloadRepository.ch4Payload()?.let(payloadRepository::syncCh4FilterToPayload)
            mainActivity.getPayloadVm().reComposeAlarmForMethane()
        }

    }
}
