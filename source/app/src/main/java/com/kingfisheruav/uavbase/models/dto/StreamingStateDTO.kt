package com.kingfisheruav.uavbase.models.dto

/**
 * 直播状态对象
 */
data class StreamingStateDTO(
    val isStreaming:Boolean,// 直播状态：true开始直播，false停止直播
    val deviceId:String?=null,// 设备id对应旧的dataId
    val version:String?=null,// 飞行记录版本号
    val orderId:String?=null, // 飞行记录数据索引
    val lat:String?=null,// 开始、结束直播时的纬度
    val lon:String?=null,//开始、结束直播时的进度
    val optime:Long?=null// 操作的时间
)
