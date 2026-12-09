package com.kingfisheruav.uavbase.models.dto

/**
 * 负载消息-Channel处理对象
 */
data class PayloadChannelMsgDTO(
    val msgType:String,// 消息类型：见静态变量
    var msgContent:Any,
    var retryNum:Int = 0// 重试次数
) {
    companion object {
        // 负载消息类型-负载媒体数据
        const val PAYLOAD_MSG_TYPE_MEDIA = "payloadMedia"
        // 负载消息类型-负载媒体上传
        const val PAYLOAD_MSG_TYPE_MEDIA_UPLOAD = "payloadMediaUpload"
    }
}

/**
 * 负载媒体数据msgContent
 */
data class PayloadMediaMsgContentDTO(
    val fileName:String,// 负载拍照的文件名
    val orderId:String, // 负载拍照时关联的orderId
    var version:String?, // 负载拍照时的版本号（app关联的版本号）
    val recordTime:Long,// 负载拍照回传时间
    var dataId:String = "",// 负载拍照时的dataId
    val sourceVersion: String? = null,
    val historyVersion: String? = null, // Keep the adjacent-sample photo retry within the original segment.
    val receiptKey: String? = null
)
