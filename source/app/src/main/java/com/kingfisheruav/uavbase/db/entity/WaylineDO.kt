package com.kingfisheruav.uavbase.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 航线本地对象
 */
@Entity(tableName = "waylines")
data class WaylineDO(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo("id")
    val id: Int? = null,

    @ColumnInfo("wayline_id")
    val waylineID: String,

    var waylineName: String,
    // 航线类型:point/waypoint 航点航线  mapping2d:建图航拍 mapping3d:倾斜摄影 mappingStrip:航带飞行
    val waylineType:String = "point",

    val uavType:String = "M300 RTK",

    val payloadType:String?,

    // 文件标识
    val objectKey: String?,

    // 创建时间
    val createTime: String?,
    var updateTime: String?,
    val favorited:Boolean = false,

    // 本地文件路径
    val localFile:String? = null,

    // 高度模式:WGS84 RELATIVE
    var waylineHighMode:String?="",

    // 航线来源：1.创建航线 2.导入航线
    @ColumnInfo("wayline_source")
    var waylineSource:Int? = 1,

)
