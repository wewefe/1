package com.kingfisheruav.uavbase.models.dto

import dji.v5.manager.datacenter.media.MediaFile

/**
 * 媒体库分组
 */
data class MediaFileGroupDTO(
    var mediaType:String?,// 对象类型，date:显示的分隔日期， photo:照片， video:视频
    var mediaFile:MediaFile?,
    var mediaDate:String?,// 媒体文件的创建日期 yyyy-MM-dd
    var mediaDateTime:String?,// 媒体文件创建日期时间yyyy-MM-dd HH:mm:ss

    var mediaTime:Long? // 媒体文件的定义时间  yyyyMMddHHmmss
)
