package com.kingfisheruav.uavbase.models.dto

import java.io.File

/**
 * 甲烷导出列表
 */
data class MethaneAlarmExportDTO(
    var serial:String,
    var datetime:String,
    var ch4:Double,
    var cd:Double,
    var alt:Double,
    var height:Double,
    var location:String,
    var wind:String,
    var image:File?,
)
