package com.kingfisheruav.uavbase.models.request

import com.kingfisheruav.uavbase.db.entity.MessageRetryDO
import com.kingfisheruav.uavbase.utils.Md5Utils
import com.kingfisheruav.uavbase.utils.RequestFactory
import dji.v5.manager.datacenter.media.MediaFile

/**
 * 上传媒体对象form表单字段
 */
data class MediaSyncRequest private constructor(
    var dataId: String,
    var dataVersion:String?=null,
    var startOrderId:String? = null,
    var mediaName:String,
    var mediaType:String,
    var mediaSize:Long,


    var endOrderId:String? = null,
    var startLat:Double?=null,
    var startLon:Double?=null,
    var endLat:Double?=null,
    var endLon:Double?=null,

    var recordStartTime:String?=null,
    var recordEndTime:String?=null,
    var recordingStartTime:Int?=null,
    var recordingEndTime:Int?=null,
    var fileOffset:Long = 0,
    override val deviceId: String,
    override var requestToken: String,
    override val userToken: String,
):BaseLoggedRequest{
    init {
        require(userToken.isNotBlank()){ "用户未登录"}
    }
    companion object{
        fun init(mdata: MessageRetryDO, mfile: MediaFile, offset:Long = 0):MediaSyncRequest {
            val mediaSyncRequest =  MediaSyncRequest(mdata.dataId,mdata.version, mdata.startOrderId,mfile.fileName,
                mdata.messageType, mfile.fileSize, mdata.endOrderId, mdata.startLat?.toDoubleOrNull(),
                mdata.startLon?.toDoubleOrNull(), mdata.endLat?.toDoubleOrNull(),
                mdata.endLon?.toDoubleOrNull(), RequestFactory.formatDate(mdata.recordStartTime),
                RequestFactory.formatDate(mdata.recordEndTime), mdata.recordingStartTime, mdata.recordingEndTime,
                offset,
                deviceId = RequestFactory.deviceId?:"",
                requestToken = "", userToken = RequestFactory.userLoginDO?.userToken ?: "")
            Md5Utils.generateRequestToken(mediaSyncRequest)
            return mediaSyncRequest
        }

        fun init(mdata: MessageRetryDO, fileName: String, fileSize:Long, offset:Long = 0):MediaSyncRequest {
            val mediaSyncRequest =  MediaSyncRequest(mdata.dataId,mdata.version, mdata.startOrderId,fileName,
                mdata.messageType, fileSize, mdata.endOrderId, mdata.startLat?.toDoubleOrNull(),
                mdata.startLon?.toDoubleOrNull(), mdata.endLat?.toDoubleOrNull(),
                mdata.endLon?.toDoubleOrNull(), RequestFactory.formatDate(mdata.recordStartTime),
                RequestFactory.formatDate(mdata.recordEndTime), mdata.recordingStartTime, mdata.recordingEndTime,
                offset,
                deviceId = RequestFactory.deviceId?:"",
                requestToken = "", userToken = RequestFactory.userLoginDO?.userToken ?: "")
            Md5Utils.generateRequestToken(mediaSyncRequest)
            return mediaSyncRequest
        }
    }
}
