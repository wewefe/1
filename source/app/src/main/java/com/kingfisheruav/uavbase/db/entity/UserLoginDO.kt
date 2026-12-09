package com.kingfisheruav.uavbase.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.Date


@Entity(tableName = "user_logins")
data class UserLoginDO(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo("login_id")
    val loginId: Int?,
    @ColumnInfo("username")
    val username: String?,
    @ColumnInfo("data_id")
    val dataId: String?,
    @ColumnInfo("name")
    val name: String?,
    @ColumnInfo("play_type")
    val playType: Int?,
    @ColumnInfo("type")
    val type: Int?,
    @ColumnInfo("third_sn")
    val thirdSn: String?,
    @ColumnInfo("rc_sn")
    val rcSn: String?,
    @ColumnInfo("uav_sn")
    val uavSn: String?,
    @ColumnInfo("user_token")
    val userToken: String?,
    @ColumnInfo("create_time")
    val createTime: Date?,
    var wsAddrEnc:String? = "",
    var rtmpAddrEnc:String? = "",
    var mqttBkEnc:String? = "",
    var mqttUnEnc:String? = "",
    var mqttPdEnc:String? = "",
    @ColumnInfo("en_name")
    val enName: String?,
    @ColumnInfo("live_addr_enc")
    var liveAddrEnc:String? = "",
)