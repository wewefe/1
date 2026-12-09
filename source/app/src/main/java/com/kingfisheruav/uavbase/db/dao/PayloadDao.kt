package com.kingfisheruav.uavbase.db.dao

import kotlinx.coroutines.flow.Flow
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.kingfisheruav.uavbase.db.entity.LocalMetharenDO
import com.kingfisheruav.uavbase.db.entity.LocalMetharenHistoryDO

@Dao
interface PayloadDao {

    @Query("SELECT * FROM methare_history WHERE data_id = :dataId ORDER BY update_time DESC, history_id DESC LIMIT :limit")
    fun observeHistory(dataId: String, limit: Int): Flow<List<LocalMetharenHistoryDO>>

    @Query("""
        SELECT * FROM methare_history_info WHERE data_id = :dataId AND order_id = :orderId
          AND (version_key = :versionKey OR packet_version_key = :versionKey)
        GROUP BY version_key ORDER BY MIN(history_info_id) LIMIT 2
    """)
    suspend fun mediaHistoryCandidates(dataId: String, versionKey: String, orderId: String): List<LocalMetharenDO>


    @Query("""
        SELECT * FROM methare_history_info WHERE data_id = :dataId AND order_id = :orderId
          AND source_version = :sourceVersion
        GROUP BY version_key ORDER BY MIN(history_info_id) LIMIT 2
    """)
    suspend fun sourceMediaCandidates(dataId: String, sourceVersion: String, orderId: String): List<LocalMetharenDO>

    @Insert
    suspend fun save(localMetharenDO: LocalMetharenDO);


    @Insert
    suspend fun saveHistory(localMetharenHistoryDO: LocalMetharenHistoryDO)

    @Query("""
        UPDATE methare_history SET
            last_order_id = CASE
                WHEN update_time IS NULL OR :time > update_time THEN :orderId
                WHEN :time = update_time THEN MAX(COALESCE(last_order_id, :orderId), :orderId)
                ELSE last_order_id END,
            create_time = MIN(COALESCE(create_time, :time), :time),
            update_time = MAX(COALESCE(update_time, :time), :time),
            alarm_num = COALESCE(alarm_num, 0) + :alarmIncrement,
            total_num = COALESCE(total_num, 0) + 1
        WHERE history_id = :historyId
    """)
    suspend fun appendHistorySample(historyId: Long, orderId: Int, time: Long, alarmIncrement: Int)

    @Query("""
        update methare_history set picture_num= :pictureNum where history_id = :historyId
    """)
    suspend fun updateHistoryPictureNum(historyId:Long, pictureNum:Int)

    @Query("""
        update methare_history set sensitivity_level= :sensitivityLevel,sensitivity_detail=:sensitivityDetail where history_id = :historyId
    """)
    suspend fun updateSensitivity(historyId:Long, sensitivityLevel:Int, sensitivityDetail:String)

    @Query("""
        select * from methare_history where (:dataId is null or data_id = :dataId)
            and (:versionKey is null or version_key = :versionKey)
            limit 1
            """)
    suspend fun selectHistory(dataId:String?, versionKey:String?): LocalMetharenHistoryDO?

    @Query("""
        update methare_history_info set source_file= :fileList,payload_index=:payloadIndex where history_info_id = :historyInfoId
    """)
    suspend fun updateHistoryData(historyInfoId:Long,fileList:String?, payloadIndex:String)

    @Query("""
        select * from methare_history_info where (:dataId is null or data_id = :dataId)
            and (:versionKey is null or version_key = :versionKey)
            and (:orderId is null or order_id = :orderId)
            limit 1
    """)
    suspend fun selectHistoryData(dataId:String?, versionKey:String?, orderId:String?): LocalMetharenDO?

    @Query("""
        select * from methare_history where (:dataId is null or data_id = :dataId)
            order by update_time desc limit :limit offset :offset
            """)
    suspend fun historyList(dataId:String?, limit:Int = 0, offset:Int = 20): List<LocalMetharenHistoryDO>

    @Query("""
        select * from methare_history_info where (:dataId is null or data_id = :dataId)
            and version_key = :versionKey
            and (:isAlarm is null or is_alarm = :isAlarm)
            order by order_id asc limit :limit offset :offset
            """)
    suspend fun historyInfoList(dataId:String?, versionKey:String, isAlarm:Boolean?, limit:Int = 0, offset:Int = 20): List<LocalMetharenDO>

    // 清除全部历史
    @Query("""
        DELETE from methare_history
    """)
    suspend fun cleanHistory()
    // 清除全部历史明细
    @Query("""
        DELETE from methare_history_info
    """)
    suspend fun cleanHistoryInfo()
    // 清除单条历史
    @Query("""
        DELETE from methare_history where (:dataId is null or data_id = :dataId) and version_key = :versionKey
    """)
    suspend fun deleteHistory(dataId:String?, versionKey:String)
    // 清除单条历史明细
    @Query("""
        DELETE from methare_history_info where (:dataId is null or data_id = :dataId) and version_key = :versionKey
    """)
    suspend fun deleteHistoryInfo(dataId:String?, versionKey:String)
    // 更新单条历史明细的告警状态
    @Query("""
        update methare_history_info set is_alarm = :isAlarm where history_info_id = :historyInfoId
    """)
    suspend fun updateHistoryInfoAlarm(historyInfoId:Long,isAlarm: Boolean)

    @Query("""
        update methare_history set alarm_num = :alarmNum where history_id = :historyId
    """)
    suspend fun updateHistoryAlarm(historyId:Long,alarmNum: Int)

}