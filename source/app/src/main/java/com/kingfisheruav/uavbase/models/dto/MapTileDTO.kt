package com.kingfisheruav.uavbase.models.dto

import dji.v5.ux.mapkit.core.models.DJILatLng
import dji.v5.ux.mapkit.core.models.annotations.DJIPolygon
import dji.v5.ux.mapkit.core.models.annotations.DJIText

/**
 * 地图图块对象
 */
data class MapTileDTO(
    var lat:Double, // 纬度
    var lng:Double,// 经度
    var ch4:Float,// 甲烷浓度
    var li:Float,// 光强
    var ch4List:MutableList<Float>,// 甲烷全部数据
    var liList:MutableList<Float>,//光强全部数据

    var markerCenter:String?=null,
    var marker:DJIPolygon?=null,// 大疆地图图块
    var text:DJIText?=null,// 大疆文字对象

    var polygonList:MutableList<DJILatLng>?= null,// 大疆位置结合
)
