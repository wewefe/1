package com.kingfisheruav.uavbase.models.dto

data class HistoryRecordDTO(
    // historyId
    var historyId: Long,
    // historyName
    var createTimeShow: String,
    // 记录时间,单位分钟
    var rangeMinute:Int = 0,
    // 记录点数量
    var totalDatas: Int = 0,
    // 记录区域数量
    var dataVersion : Int = 0,
    // 告警数量
    var methaneAlarmNu:Int = 0,
    // 告警区域数量
    var methaneAlarmAreaNu:Int=0,

    // 最后更新事件
    var updateTime:String = "",
    // 最后位置经纬度
    var currentLocation:String = "",
    // dataId
    var dataId:String = "",
    // versionId
    var version:String = ""
)