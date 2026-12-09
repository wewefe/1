package com.kingfisheruav.uavbase.models.dto

import dji.sdk.keyvalue.value.flightcontroller.WindDirection

/**
 * 临时保存的飞行数据类
 */
data class FlightTmpStateDTO(
    var recordTime:Long, // 记录时间戳，单位毫秒
    var lon:Double = 0.0, // 经度
    var lat:Double = 0.0,// 纬度
    var alt:Double = 0.0,//相对高度
    var takeOffLon:Double = 0.0,//起飞点经度
    var takeOffLat:Double = 0.0,//起飞点纬度
    var takeOffAlt:Double = 0.0,//起飞点海拔高度
    var rtkTakeOffAlt:Double = 0.0,// rtk起飞高度(大疆隐藏的sdk)
    var rtkTakeOffAltEGM96:Double = 0.0,// rtk起飞高度(大疆隐藏的sdk)
    var yaw:Double = 0.0,// 偏航角度
    var roll:Double =0.0,// 横滚值
    var pitch:Double = 0.0,//俯仰值
    var velocityX:Double = 0.0,// 飞行器在x方向速度，北东地坐标
    var velocityY:Double = 0.0,// 飞行器在y方向速度，北东地坐标
    var velocityZ:Double = 0.0,// 飞行器在z方向速度，北东地坐标
    var gimbalYaw:Double = 0.0,// 偏航角度
    var gimbalRoll:Double =0.0,// 横滚值
    var gimbalPitch:Double = 0.0,//俯仰值
    var gimbalHeadingYaw:Double = 0.0,//相对于机头朝向的偏航值
) {
    /**
     * 唯一位置标识
     */
    fun uniqPosition(): String{
        return "$lon,$lat,$alt"
    }
}

/**
 * 无人机飞行信息数据类， 替代FlightSta
 */
data class UavInfoDTO(
    var version:String, //版本号：飞行器连接后自增
    var orderId:Int = 1, // 数据索引值：自增
    var lon:Double = 0.0, // 经度
    var lat:Double = 0.0,// 纬度
    var alt:Double = 0.0,//相对高度
    var havePositionInfo:Boolean = false,// 是否有经纬度数据
    var takeOffLon:Double = 0.0,//起飞点经度
    var takeOffLat:Double = 0.0,//起飞点纬度
    var takeOffAlt:Double = 0.0,//起飞点海拔高度
    var rtkTakeOffAlt:Double = 0.0,// rtk起飞高度(大疆隐藏的sdk)
    var rtkTakeOffAltEGM96:Double = 0.0,// rtk起飞高度(大疆隐藏的sdk)

    // 无人机姿态
    var yaw:Double = 0.0,// 偏航角度
    var roll:Double =0.0,// 横滚值
    var pitch:Double = 0.0,//俯仰值
    var velocityX:Double = 0.0,// 飞行器在x方向速度，北东地坐标
    var velocityY:Double = 0.0,// 飞行器在y方向速度，北东地坐标
    var velocityZ:Double = 0.0,// 飞行器在z方向速度，北东地坐标

    // 云台姿态
    var gimbalYaw:Double = 0.0,// 偏航角度
    var gimbalRoll:Double =0.0,// 横滚值
    var gimbalPitch:Double = 0.0,//俯仰值
    var gimbalHeadingYaw:Double = 0.0,//相对于机头朝向的偏航值

    // gps状态
    var gpsCount:Int = 0,//gps卫星数量
    var gpsState:Boolean = false,//gps是否可以工作

    // rtk状态
    var rtkState:String = "working", // 状态：disabled模块关闭，disConnected模块未与飞控系统连接，error模块未正常工作,working正常工作中；
    var rtkCount:Int = 0,//rtk卫星数量
    var rtkPositionStatus:Boolean = false,//rtk定位状态是否正常

    // 遥控器电池
    var rcBatteryPercent:Int = 100, //遥控器电池剩余百分比
    var rcSecondBatteryPercent:Int = 100, //备用电池剩余百分比

    // 无人机连接状态
    var uavConnection:Boolean = false,

    // 图传状态（AirLinkKey）
    var airLinkConnection:Boolean = false,
    var airLinkType:String = "",
    var airLinkSignalQuality:Int = 0,
    var airLinkDynamicDataRate:Double = 0.0,
    var airLinkFrequencyBand:String = "",
    var airLinkChannelSelectionMode:String = "",
    var airLinkBandwidth:String = "",
    var airLinkFrequencyPoint:Int = 0,
    var airLinkWlmLinkQualityLevel:String = "",

    // 无人机电池电池索引0左电池，1右电池
    var batteryLeftConnection:Boolean = false,// 连接状态
    var batteryLeftPercent:Int = 0,// 电池剩余电量百分比
    var batteryLeftVoltage:Int = 0,// 电池电压：mV

    var batteryRightConnection:Boolean = false,// 连接状态
    var batteryRightPercent:Int = 0,// 电池剩余电量百分比
    var batteryRightVoltage:Int = 0,// 电池电压：mV

    var uavState: String = "",// 飞行器状态
    var uavWarningState:String = "none",//飞行器告警状态

    // 相机直播状态
    var cIsLiveStreaming:Boolean = false, //是否直播中
    var cIsRecording:Boolean = false,// 是否录像中
    var cVideoIndex:String = "89-0-0",//直播的相机索引
    var cVideoQuality:Int = 0,// 直播的视频质量
    var cVideoType:String = "default",//直播的相机镜头

    var controlState:Boolean = false,// 是否获得飞机控制权
    var controlStateChangeReason:String?=null,// 控制权变化原因

    // 增加数据20250401 风速:单位m/s,需要把大疆的数据从dm/s 转换为m/s
    var windSpeed:Double? = 0.0,
    var windDirection:Int? = WindDirection.WINDLESS.value(),// 风向：默认无风
    // 整体替换
    var payloadList:MutableMap<String, FlightPayloadDTO> = mutableMapOf(),// 负载信息

) {
    companion object {
        fun convertRtkState(state:String):String {
            return if (state == "disabled" || state == "disConnected" || state == "error") {
                state
            } else {
                "working"
            }
        }
    }
}

/**
 * 飞行数据类
 */
data class FlightStateDTO(
    var version:String, //版本号：飞行器连接后自增
    var orderId:Int = 1, // 数据索引值：自增
    var lon:Double = 0.0, // 经度
    var lat:Double = 0.0,// 纬度
    var alt:Double = 0.0,//相对高度

    var havePositionInfo:Boolean = false,// 是否有经纬度数据

    var takeOffLon:Double = 0.0,//起飞点经度
    var takeOffLat:Double = 0.0,//起飞点纬度
    var takeOffAlt:Double = 0.0,//起飞点海拔高度
    var rtkTakeOffAlt:Double = 0.0,// rtk起飞高度(大疆隐藏的sdk)
    var rtkTakeOffAltEGM96:Double = 0.0,// rtk起飞高度(大疆隐藏的sdk)
    var uavAttr:UavAttrDTO = UavAttrDTO(),// 飞行姿态数据
    var gimbalAttr:GimbalAttrDTO = GimbalAttrDTO(),// 云台姿态数据
    var gpsState: GpsStateDTO = GpsStateDTO(), // gps状态数据
    var rtkState:RtkStateDTO = RtkStateDTO(), //RTK状态
    var rcBatteryState: RcBatteryStateDTO = RcBatteryStateDTO(),// 遥控器电池信息
    var uavBatteryState: List<UavBatteryStateDTO> = mutableListOf(UavBatteryStateDTO(0), UavBatteryStateDTO(1)),// 飞行器电池数据
    var uavState: String = "",// 飞行器状态
    var uavWarningState:String = "none",//飞行器告警状态
    var payloadList:MutableMap<String, FlightPayloadDTO> = mutableMapOf(),// 负载信息
    var cameraState: CameraStateDTO = CameraStateDTO(),//相机状态,直播状态等
    var controlState:Boolean = false,// 是否获得飞机控制权
    var controlStateChangeReason:String?=null,// 控制权变化原因

    // 增加数据20250401 风速:单位m/s,需要把大疆的数据从dm/s 转换为m/s
    var windSpeed:Double? = 0.0,
    var windDirection:Int? = WindDirection.WINDLESS.value(),// 风向：默认无风
)

/**
 * 飞行器姿态数据
 */
data class UavAttrDTO(
    var yaw:Double = 0.0,// 偏航角度
    var roll:Double =0.0,// 横滚值
    var pitch:Double = 0.0,//俯仰值
    var velocityX:Double = 0.0,// 飞行器在x方向速度，北东地坐标
    var velocityY:Double = 0.0,// 飞行器在y方向速度，北东地坐标
    var velocityZ:Double = 0.0,// 飞行器在z方向速度，北东地坐标
)

/**
 * 云台负载姿态数据
 */
data class GimbalAttrDTO(
    var yaw:Double = 0.0,// 偏航角度
    var roll:Double =0.0,// 横滚值
    var pitch:Double = 0.0,//俯仰值
    var headingYaw:Double = 0.0,//相对于机头朝向的偏航值
)

/**
 * gps状态
 */
data class GpsStateDTO(
    var count:Int = 0,//gps卫星数量
    var state:Boolean = false,//gps是否可以工作
)

/**
 * 遥控器电池状态
 */
data class RcBatteryStateDTO (
    var batteryPercent:Int = 100, //遥控器电池剩余百分比
    var secondBatteryPercent:Int = 100 //备用电池剩余百分比
)

/**
 * 飞行器电池状态
 */
data class UavBatteryStateDTO (
    var index:Int = 0, // 电池索引0左电池，1右电池
    var connection:Boolean = false,// 连接状态
    var batteryPercent:Int = 0,// 电池剩余电量百分比
    var voltage:Int = 0,// 电池电压：mV
)

/**
 * 负载列表对象
 */
data class FlightPayloadDTO(
    var index:String = "",//负载的索引，格式{type-subtype-gimbalindex}
    var type:String = "camera",//负载类型camera相机，psdk三方负载
    var videoLens:MutableList<String> = mutableListOf(),//负载支持的镜头类型如果是相机，返回相机支持的镜头列表[wide, zoom，infrared等]
    var videoQuality:List<Int> = mutableListOf(0,1,2,3),//负载支持的视频质量视频质量选择项：{"0":"自动","1":"流畅","2":"高清","3":"超清"}
)

/**
 * 相机状态
 */
data class CameraStateDTO(
    var isLiveStreaming:Boolean = false, //是否直播中
    var isRecording:Boolean = false,// 是否录像中
    var videoIndex:String = "89-0-0",//直播的相机索引
    var videoQuality:Int = 0,// 直播的视频质量
    var videoType:String = "default",//直播的相机镜头
)

/**
 * rtk状态
 */
data class RtkStateDTO(
    var state:String = "working", // 状态：disabled模块关闭，disConnected模块未与飞控系统连接，error模块未正常工作,working正常工作中；
    var count:Int = 0,//rtk卫星数量
    var positionStatus:Boolean = false,//rtk定位状态是否正常
) {
    fun checkSetState(state:String) {
        if (state == "disabled" || state == "disConnected" || state == "error") {
            this.state = state
        } else {
            this.state = "working"
        }
    }
}

/**
 * 航线状态监听数据对象
 */
data class MissionStateDTO(
    var waylineId:String?=null,// 航线id
    var status:String?=null,//航线执行状态
    var progress:Int=0,//航线执行进度
    var pointId:Int?=null,// 航线航点索引id，从0 开始；
    var skipPointNum:Int =0
)

/**
 * 无人机参数（限高限远）配置
 */
data class UavCfgDTO(
    var heightLimit:Int?=null,
    var heightLimitRange:String?=null,
    var distanceLimitEnabled:Boolean?=null,
    var distanceLimitRange:String?=null,
    var distanceLimit:Int?=null
)

/**
 * 飞行控制返回值
 */
data class DroneControlReturnDTO(
    var seq:Int?=null
)


/**
 * 飞行状态数据对象
 */
data class FlightStatusDTO(
    var status:String,// 飞行状态：waitConfirmLanding-等待确认降落
)


/**
 * 媒体数据同步状态数据对象
 */
data class MediaSyncStateDTO(
    var syncState:Boolean = false,
    var videoNum:Int?=null,
    var photoNum:Int?=null,
    var msgNum:Int?=null
)
