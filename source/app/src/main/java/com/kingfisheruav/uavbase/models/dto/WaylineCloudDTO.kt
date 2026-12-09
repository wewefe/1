package com.kingfisheruav.uavbase.models.dto

data class WaylineCloudDTO(
    // 航线id
    var waylineId: String,
    // 航线名称
    var name: String,
    var favorited:Boolean = false,
    var objectKey: String,
    var createTime: String,
    var updateTime: String,
    var waylineHighMode:String?=null,
)