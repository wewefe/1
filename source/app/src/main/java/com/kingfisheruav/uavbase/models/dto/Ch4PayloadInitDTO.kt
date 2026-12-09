package com.kingfisheruav.uavbase.models.dto

import com.kingfisheruav.uavbase.modules.GsonSingleton

/**
 * 甲烷负载初始化消息-数据对象
 */
data class Ch4PayloadInitDTO(
    // 云台序列号
    var gimbalSerialNum:String? = null,
    // 平台数据标识
    var dataId:String? = null,
    // 云台序列号-初始化时间
    var createAt:Long,
    // 操作类型
    var method:String = "ch4PayloadInit"
) {
    override fun toString(): String {
        return GsonSingleton.gson.toJson(this);
    }
}
