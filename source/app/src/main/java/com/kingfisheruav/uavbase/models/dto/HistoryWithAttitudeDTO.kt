package com.kingfisheruav.uavbase.models.dto

import com.kingfisheruav.uavbase.models.dto.mqtt.SupplementedFrameMsgDTO

/**
 * 甲烷关联姿态数据对象
 */
data class HistoryWithAttitudeDTO(
    val ch4:Double,
    val attitude: SupplementedFrameMsgDTO
)
