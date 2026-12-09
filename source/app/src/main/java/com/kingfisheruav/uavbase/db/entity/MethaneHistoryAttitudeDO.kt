package com.kingfisheruav.uavbase.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.google.gson.reflect.TypeToken
import com.kingfisheruav.uavbase.models.dto.mqtt.SupplementedFrameMsgDTO
import com.kingfisheruav.uavbase.modules.GsonSingleton
import com.tencent.bugly.crashreport.CrashReport
import java.util.Date

@Entity(tableName = "methane_history_attitude",
    indices = [
        Index(value = ["version_key", "order_id"], unique = true)
    ]
    )
@TypeConverters(AttitudesDataConverter::class)
data class MethaneHistoryAttitudeDO(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo("history_attitude_id")
    val historyAttitudeId: Long?=null,

    @ColumnInfo("data_id")
    val dataId:String,

    @ColumnInfo("version_key")
    val versionKey:String,

    @ColumnInfo("order_id")
    val orderId:Int,

    @ColumnInfo("create_time")
    val createTime:Date,

    @ColumnInfo("record_time")
    val recordTime:Long,

    /**
     * 姿态数据
     */
    val attitudes: List<SupplementedFrameMsgDTO>?=null,

    /**
     * 原始Psdk中的数据版本号
     */
    @ColumnInfo("source_version")
    var sourceVersion:String?=null,
)

class AttitudesDataConverter {
    @TypeConverter
    fun fromAttitudes(data: List<SupplementedFrameMsgDTO>?): String? {
        try {
            return GsonSingleton.gson.toJson(data)
        } catch (e:Exception) {
            CrashReport.postCatchedException(e)
            return null;
        }
    }

    @TypeConverter
    fun toAttitude(data: String?): List<SupplementedFrameMsgDTO>? {
        try {
            return GsonSingleton.gson.fromJson(data, object : TypeToken<List<SupplementedFrameMsgDTO>>() {}.type)
        } catch (e:Exception) {
            CrashReport.postCatchedException(e)
            return null;
        }
    }
}
