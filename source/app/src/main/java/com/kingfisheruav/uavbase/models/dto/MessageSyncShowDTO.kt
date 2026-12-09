package com.kingfisheruav.uavbase.models.dto

data class MessageSyncShowDTO(
    var messageType:String,
    var name:String,
    var fullSize:Long,
    var currentSize:Long,
    var progressType:String,// pull从遥控器拉取， push上传服务器
)
