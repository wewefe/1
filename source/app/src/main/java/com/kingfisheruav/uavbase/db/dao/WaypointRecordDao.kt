package com.kingfisheruav.uavbase.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.kingfisheruav.uavbase.db.entity.WaypointRecordDO

@Dao
interface WaypointRecordDao {
    /**
     * 保存关联关系
     */
    @Insert
    suspend fun save(waypointRecord: WaypointRecordDO);

    /**
     * 查询关联关系
     */
    @Query("""
        select * from waypoint_record where (:waypointKey is null or waypointKey = :waypointKey)
            and (:versionKey is null or versionKey = :versionKey)
            and (:waypointStatus is null or waypointStatus = :waypointStatus)
            limit 1
            """)
    suspend fun queryData(versionKey:String?, waypointKey:String?, waypointStatus: Int?): WaypointRecordDO?

    /**
     * 按照version list 查询列表数据
     */
    @Query("""
        select * from waypoint_record where versionKey IN (:versionKeys)
    """)
    suspend fun queryListWithVersion(versionKeys:List<String>):List<WaypointRecordDO>;

    /**
     * 更新关系数据（航线执行状态）
     */
    @Query("""
        update waypoint_record set waypointStatus= :waypointStatus,updateAt=:updateAt,endOrderId=:endOrderId
        where waypointRecordId = :waypointRecordId
    """)
    suspend fun updateStatus(waypointRecordId:Long,waypointStatus:Int,endOrderId:Int,updateAt: Long)
}