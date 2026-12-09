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
@Entity(tableName = "project_update")
@TypeConverters(FileUploadProgressConverters::class)
data class ProjectUpdateDO(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo("id")
    var id: Int? = null,

    var projectKey:String? = null, // 工程key
    var projectVersion:String? = null, // 工程版本号
    var packagePath: String?=null,// 工程版本-包路径（本地保存路径）
    var packageSize:Long=0,// 工程版本包大小
    var packageHandleType:Int=2,// 工程版本包处理方式：1直接发送，2zip解压按文件发送
    var handleState:Int = 0,// 处理状态：0未处理-默认状态，1已完成（下载并传递到负载）,2已下载（待传输到负载、或者传输中）
    @ColumnInfo(name = "upload_progress")
    var uploadProgress: MutableMap<String, Long>? = null, // 压缩包内的各文件发送进度记录：用于保存对象的字段   key 压缩包内的文件路径（相对）   value文件上传负载的offset
)

class FileUploadProgressConverters {
    @TypeConverter
    fun fromOffsetData(uploadProgress: MutableMap<String, Long>?): String? {
        try{
            return GsonSingleton.gson.toJson(uploadProgress)
        } catch (e:Exception) {
            CrashReport.postCatchedException(e)
            return null;
        }
    }

    @TypeConverter
    fun toOffsetData(uploadProgress: String?): MutableMap<String, Long>? {
        try{
            return GsonSingleton.gson.fromJson(uploadProgress, object : TypeToken<MutableMap<String, Long>>() {}.type)
        } catch (e:Exception) {
            CrashReport.postCatchedException(e)
            return null;
        }
    }
}
