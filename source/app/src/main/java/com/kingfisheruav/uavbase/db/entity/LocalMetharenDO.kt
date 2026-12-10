package com.kingfisheruav.uavbase.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.Date

@Entity(tableName = "methare_history_info", indices = [Index(value = ["data_id", "order_id"])])
data class LocalMetharenDO(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo("history_info_id")
    val historyInfoId: Long?=null,

    @ColumnInfo("data_id")
    val dataId:String,

    @ColumnInfo("version_key")
    val versionKey:String,

    @ColumnInfo("order_id")
    val orderId:Int,

    @ColumnInfo("create_time")
    val createTime:Date,

    @ColumnInfo("is_alarm")
    var isAlarm: Boolean = false,

    @ColumnInfo("lat")
    var lat:Double?=null,

    @ColumnInfo("lon")
    var lon:Double?=null,

    @ColumnInfo("alt")
    var alt:Double?=null,

    @ColumnInfo("gps_alt")
    var gpsAlt:Double?=null,

    @ColumnInfo("yaw")
    var yaw:Double?=null,

    @ColumnInfo("gimbal_yaw")
    var gimbalYaw:Double?=null,

    @ColumnInfo("pitch")
    var pitch:Double?=null,

    @ColumnInfo("roll")
    var roll:Double?=null,

    @ColumnInfo("ned_x")
    var nedX:Double?=null,
    @ColumnInfo("ned_y")
    var nedY:Double?=null,
    @ColumnInfo("ned_z")
    var nedZ:Double?=null,


    @ColumnInfo("dc")
    var dc:Int?=null,
    // 错误码
    @ColumnInfo("err")
    var err:Int?=null,
    // snr值
    @ColumnInfo("snr")
    var snr:Int?=null,
    // 温度值
    @ColumnInfo("temp")
    var temp:Int?=null,
    // VER
    @ColumnInfo("ver")
    var ver:Int?=null,

    @ColumnInfo("ch4")
    var ch4: Float?=null,

    @ColumnInfo("cd")
    var cd:Float?=null,

    @ColumnInfo("source_base")
    var sourceBase:String?=null,

    @ColumnInfo("source_ch4")
    var sourceCh4: List<Float>?=null,

    @ColumnInfo("source_cd")
    var sourceCd:List<Float>?=null,

    @ColumnInfo("source_file")
    var sourceFile: List<String>?=null,

    @ColumnInfo("source_attitude")
    var sourceAttitude:String?=null,

    @ColumnInfo("uav_yaw")
    var uavYaw: Float?=null,

    @ColumnInfo("uav_pitch")
    var uavPitch: Float?=null,

    @ColumnInfo("uav_roll")
    var uavRoll: Float?=null,
    @ColumnInfo("gimbal_yaw_2")
    var gimbalYaw2: Float?=null,

    @ColumnInfo("gimbal_pitch")
    var gimbalPitch: Float?=null,

    @ColumnInfo("gimbal_roll")
    var gimbalRoll: Float?=null,

    /**
     * 下面两个字段不同数据库取，需要实时计算
     */
    @ColumnInfo("real_lat")
    var realLat:Double? =null,
    @ColumnInfo("real_lon")
    var realLon:Double? = null,
    /**
     * 原始Psdk中的数据版本号
     */
    @ColumnInfo("source_version")
    var sourceVersion:String?=null,

    /**
     * 负载照片来源（componentTypeIndex）
     */
    @ColumnInfo("payload_index")
    var payloadIndex:String?=null,

    /**
     * 增加字段 20250401 风速:默认0.0,m/s  风向:默认无风
     */
    @ColumnInfo("wind_speed")
    var windSpeed:Double? = 0.0,
    @ColumnInfo("wind_direction")
    var windDirection:Int? = 0,

    /**
     * 负载是否在扫摆； 1是， 0 否
     */
    @ColumnInfo("swing")
    var swing:Int? =0,

    // 灵敏度等级：0高，1中，2低
    @ColumnInfo("sensitivity_level")
    var sensitivityLevel:Int?=null,

    // Original packet version used by media callbacks for a locally segmented static record.
    @ColumnInfo("packet_version_key")
    val packetVersionKey: String? = null,

    @ColumnInfo("alarm_sample_index")
    val alarmSampleIndex: Int? = null,
    @ColumnInfo("alarm_position_source")
    val alarmPositionSource: String? = null,

)
