package com.kingfisheruav.uavbase.models.dto

import androidx.room.Ignore
import com.kingfisheruav.uavbase.db.entity.MessageRetryDO

data class MessageRetryDTO(
    val messageRetryDO: MessageRetryDO,

    // 执行拍照的负载
    val payloadDTO: PayloadDTO? = null,

    @Ignore
    var fileIndexListAr:MutableList<String>? = mutableListOf(),

    @Ignore
    var fileNameList:String? = null
)