package com.kingfisheruav.uavbase.models.dto

data class MqttVideoRecordStateDTO(
    // 甲烷记录版本号
    val version:String = "",
    // 记录序列号
    val orderBy:Int = 0,
    // 视频录像状态值：0默认值，1开始录像，2停止录像
    val state:Int,
    // 操作的时间戳，精确到毫秒。数字长度13位
    val timeV:Long
)
