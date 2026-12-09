package com.kingfisheruav.uavbase.models.dto

import java.util.UUID

/**
 * 无人机控制-mqtt消息格式生成
 */
data class UavProductMqttPayload<T>(
    // reply消息使用
    val tid:String = UUID.randomUUID().toString(),
    // 监听service消息使用
    val bid:String = UUID.randomUUID().toString(),
    // 服务类型
    val method:String?=null,
    // 数据
    val data:T,
    // 时间戳
    val timestamp: Long = System.currentTimeMillis()
)



data class UavProductMqttReceivePayload(
    // reply消息使用
    val tid:String = UUID.randomUUID().toString(),
    // 监听service消息使用
    val bid:String = UUID.randomUUID().toString(),
    // 服务类型
    val method:String?=null,
    // 数据
    val data:String,
    // 时间戳
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * mqtt命令回复消息
 */
data class UavProductReplyMqtt(
    //响应状态
    var result:Int = 0,
    // 输出信息
    var output:Any? = null,
)
