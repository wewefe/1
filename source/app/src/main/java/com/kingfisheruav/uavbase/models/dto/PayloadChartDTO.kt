package com.kingfisheruav.uavbase.models.dto

data class PayloadChartDTO(
    // 主键
    val key: Float,
    // 值
    val data: Float,
    // 分类
    val category: String,
    )