package com.kingfisheruav.uavbase.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.kingfisheruav.uavbase.utils.MethaneCaptureMode
import java.util.Date


/**
 * 飞行记录-汇总数据表
 */
@Entity(tableName = "methare_history")
data class LocalMetharenHistoryDO(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo("history_id")
    val historyId: Long?=null,

    @ColumnInfo("data_id")
    val dataId:String?=null,

    @ColumnInfo("version_key")
    val versionKey:String?=null,

    @ColumnInfo("last_order_id")
    var lastOrderId:Int?=null,

    @ColumnInfo("create_time")
    val createTime:Date?=null,

    @ColumnInfo("update_time")
    var updateTime:Date?=null,

    // 记录点数量
    @ColumnInfo("total_num")
    var totalNum: Int? = null,
//    // 记录区域数量
//    var areaDatas : Int = 0,
    // 告警数量
    @ColumnInfo("alarm_num")
    var alarmNum:Int?=null,

    // 关联照片数量
    @ColumnInfo("picture_num")
    var pictureNum:Int?=null,
//    // 告警区域数量
//    var methaneAlarmAreaNu:Int=0,

    @ColumnInfo("source_version")
    var sourceVersion:String?=null,

    // 灵敏度等级：0高，1中，2低
    @ColumnInfo("sensitivity_level")
    val sensitivityLevel:Int?=null,

    /**
     * 灵敏度详情：可以提取过滤规则
     */
    @ColumnInfo("sensitivity_detail")
    val sensitivityDetail:String?=null,

    @ColumnInfo("capture_mode")
    val captureMode: MethaneCaptureMode? = null
)
