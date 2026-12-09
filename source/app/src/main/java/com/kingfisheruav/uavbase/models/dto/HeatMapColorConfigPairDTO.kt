package com.kingfisheruav.uavbase.models.dto

data class HeatMapColorConfigPairDTO(
    val data:Int, // 热力图数值
    val color:String, // 热力图数值对应的颜色，hex值，不包含透明度
    val dataStr:String,// 热力图数值的字符串
)