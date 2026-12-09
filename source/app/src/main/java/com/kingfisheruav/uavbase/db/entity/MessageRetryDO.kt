package com.kingfisheruav.uavbase.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.google.gson.reflect.TypeToken
import com.kingfisheruav.uavbase.modules.GsonSingleton
import com.tencent.bugly.crashreport.CrashReport

/**
 * 消息重试机制消息对象，包含媒体文件、mqtt消息
 */
@Entity(tableName = "message_retry")
@TypeConverters(OffsetDataConverters::class)
data class MessageRetryDO(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo("id")
    var id: Int? = null,

    var dataId:String,
    var version:String? =null,
    var messageType:String = "video",// video 视频   photo 照片  mqtt mqtt推送消息

    var startOrderId:String?=null,// 视频开始、拍照时的匹配的OrderId
    var startLat:String? = null,// 开始纬度
    var startLon:String? = null,// 开始经度
    var recordStartTime:Long? = null,// 视频开始时间：设备上时间
    var recordingStartTime:Int? = 0,// 匹配的视频记录时间值
    var endOrderId:String?=null,// 视频结束时匹配的记录orderId
    var endLat:String?=null,// 结束纬度
    var endLon:String?=null,// 结束经度
    var recordingEndTime:Int? = 0,// 匹配的视频记录时间值
    var recordEndTime:Long? = null,// 视频结束时间：设备上时间
    var fileIndexList:String? = null,// 媒体文件的索引：通过索引去媒体库拉取文件
    var mqttType:String?=null,// mqtt消息类型：data监测消息同步
    var mqttMessage:String ? = null,// mqtt消息数据保存字段
    var nextRetryTime:Long?=null,// 下次重试时间()
    var retryNum:Int=0,// 重试次数
    @ColumnInfo(name = "mqtt_topic")
    var mqttTopic:String?=null,// mqtt重试topic

    var handleState:Int = 0,// 处理状态：0未处理-默认状态，1已同步到服务端，2同步失败，进入重试机制,3 未完成生成数据，暂不处理

    @ColumnInfo(name = "offset_data")
    var offsetData: MutableMap<String, Long>? = null, // 用于保存对象的字段   key 文件名   value文件上传offset

    var fileNameList:String?=null,// 媒体文件的文件名： 如果索引为空则使用这个去匹配获取文件；

    var finishFileIndexList:String?=null,// 已上传完成的文件索引值，逗号分隔

    // 拍照负载位置
    var payloadIndex:String?= "LEFT_OR_MAIN",

    // 创建时间(毫秒)
    var createTime:Long? = System.currentTimeMillis(),

    @ColumnInfo(name = "media_pull_state")
    var mediaPullState:String? = null,

    @ColumnInfo(name = "media_upload_state")
    var mediaUploadState:String? = null,

    @ColumnInfo(name = "local_file_path")
    var localFilePath:String? = null,

    @ColumnInfo(name = "cloud_object_key")
    var cloudObjectKey:String? = null
) {
    companion object {
        const val MEDIA_PULL_WAIT = "wait_pull"
        const val MEDIA_PULL_PULLING = "pulling"
        const val MEDIA_PULL_PULLED = "pulled"
        const val MEDIA_PULL_FAILED = "pull_failed"

        const val MEDIA_UPLOAD_WAIT = "wait_upload"
        const val MEDIA_UPLOAD_UPLOADING = "uploading"
        const val MEDIA_UPLOAD_UPLOADED = "uploaded"
        const val MEDIA_UPLOAD_FAILED = "upload_failed"
        const val MEDIA_UPLOAD_REPORTED = "reported"
    }
}

data class MessageRetryOverviewDO(
    var messageType: String = "",
    var fileIndexList: String? = null,
    var fileNameList: String? = null,
    var finishFileIndexList: String? = null,
    var handleState: Int = 0,
    @ColumnInfo(name = "media_pull_state")
    var mediaPullState: String? = null,
    @ColumnInfo(name = "media_upload_state")
    var mediaUploadState: String? = null,
    @ColumnInfo(name = "local_file_path")
    var localFilePath: String? = null
)

class OffsetDataConverters {
    @TypeConverter
    fun fromOffsetData(offsetData: MutableMap<String, Long>?): String? {
        try {
            return GsonSingleton.gson.toJson(offsetData)
        } catch (e:Exception) {
            CrashReport.postCatchedException(e)
            return null;
        }
    }

    @TypeConverter
    fun toOffsetData(offsetData: String?): MutableMap<String, Long>? {
        try {
            return GsonSingleton.gson.fromJson(offsetData, object : TypeToken<MutableMap<String, Long>>() {}.type)
        } catch (e:Exception) {
            CrashReport.postCatchedException(e)
            return null;
        }
    }
}
