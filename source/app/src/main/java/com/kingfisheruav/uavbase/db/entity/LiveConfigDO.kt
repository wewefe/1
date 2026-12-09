package com.kingfisheruav.uavbase.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "live_configs")
data class LiveConfigDO(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo("config_id")
    val configId: Int?,
    @ColumnInfo("data_id")
    val dataId:String?,

    @ColumnInfo("live_type")
    val liveType:String?,
    @ColumnInfo("rtmp_addr")
    val rtmpAddr:String?,

    @ColumnInfo("gb_server_ip")
    val gbServerIp:String?,
    @ColumnInfo("gb_server_port")
    val gbServerPort:Int?,
    @ColumnInfo("gb_server_id")
    val gbServerId:String?,
    @ColumnInfo("gb_agent_id")
    val gbAgentId:String?,
    @ColumnInfo("gb_channel")
    val gbChannel:String?,
    @ColumnInfo("gb_local_port")
    val gbLocalPort:Int?,
    @ColumnInfo("gb_password")
    val gbPassword:String?,


    @ColumnInfo("rtsp_username")
    val rtspUsername:String?,
    @ColumnInfo("rtsp_password")
    val rtspPassword:String?,
    @ColumnInfo("rtsp_port")
    val rtspPort:Int?,

    @ColumnInfo("agora_channel_id")
    val agoraChannelID:String?,
    @ColumnInfo("agora_token")
    val agoraToken:String?,
    @ColumnInfo("agora_uid")
    val agoraUid:String?,
)