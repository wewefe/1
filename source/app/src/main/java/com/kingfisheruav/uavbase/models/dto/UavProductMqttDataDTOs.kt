package com.kingfisheruav.uavbase.models.dto

/**
 * mqtt数据对象
 *
 */



/**
 * 航线飞行数据
 */
data class UavProductFlightTaskExecuteDTO(
    val waypointId: String,
    val recoverPointId:Int?,
    val recoverAction:String? = "current",  // current当前航点、next下一个航点, uavLocation飞行器地址开始
)

/**
 * 获得控制权数据对象
 */
data class UavProductHoldControlDTO(
    val distanceLimitEnabled:Boolean?, // 是否限远
    val distanceLimit:Int?,// 限远距离
    val heightLimit:Int?// 限高距离
)

/**
 * 获得飞行到点的数据对象
 */
data class UavProductFlyToDTO(
    val lat:Double?,
    val lon:Double?,
    val relativeAlt:Double?, // 相对起飞点高度
    val maxSpeed:Double?,
)


/**
 * 飞行控制数据对象
 */
data class UavProductDroneControl(
    val seq:Int?,
    val x:Double?,
    val y:Double?,
    val h:Double?,
    val w:Double?,
)

/**
 * 负载控制数据对象
 */
data class PayloadControlDTO(
    val payloadIndex:String?,
    // 云台控制
    val pitchSpeed:Double?,
    val yawSpeed:Double?,

    // 云台重置
    val resetMode:Int?,

    // 镜头切换
    val cameraLens:Int?,

    // 变焦
    val zoom:Double?,
    // 相机模式
    val mode:Int?,
)


/**
 * 直播参数
 */
data class LivePushParamDTO(
    val urlType:Int?,
    val url:String?,
    val payloadIndex:String,
    val videoQuality:Int?,
)
