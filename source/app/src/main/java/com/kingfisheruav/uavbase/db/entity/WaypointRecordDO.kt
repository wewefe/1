package com.kingfisheruav.uavbase.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 航线-飞行记录关联关系表
 *
 */
@Entity(tableName = "waypoint_record")
data class WaypointRecordDO(
    // 关系表主键
    @PrimaryKey(autoGenerate = true)
    val waypointRecordId: Long?=null,

    /**
     * 飞行记录-汇总数据表-主键  LocalMetharenHistoryDO.historyId
     */
    val historyId: Long?=null,
    /**
     * 飞行记录-汇总数据表-版本号 LocalMetharenHistoryDO.versionKey
     */
    val versionKey:String,

    /**
     * 本地航线主键 WaylineDO.id
     */
    val waypointId:Int? = null,

    /**
     * 航线唯一id WaylineDO.waylineID
     */
    val waypointKey: String,

    /**
     * 航线名称 WaylineDO.waylineName
     */
    var waypointName: String?= null,

    /**
     * 航线执行状态：1 完成， 2 中止， 0初始化
     */
    var waypointStatus:Int,

    /**
     * 航线开始时关联的orderId   LocalMetharenDO.orderId
     */
    var startOrderId:Int? = null,

    /**
     * 航线结束时关联的orderId, waypointStatus状态变化时，1/2对应的结束orderId
     *
     * LocalMetharenDO.orderId
     */
    var endOrderId:Int? =null,

    /**
     * 关联关系创建时间，
     */
    var createAt:Long?=null,

    /**
     * 关联关系更新时间
     */
    var updateAt:Long?=null,

    )