package com.kingfisheruav.uavbase.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.kingfisheruav.uavbase.db.entity.LocalMetharenDO
import com.kingfisheruav.uavbase.db.entity.MessageRetryDO
import com.kingfisheruav.uavbase.db.entity.MethaneHistoryAttitudeDO

@Dao
interface MethaneHistoryAttitudeDao {

    @Insert
    suspend fun saveData(methaneHistoryAttitudeDO: MethaneHistoryAttitudeDO):Long

    @Query("""
        select * from methane_history_attitude where (:dataId is null or data_id = :dataId)
            and version_key = :versionKey
            order by order_id asc limit :limit offset :offset
            """)
    suspend fun attitudeList(dataId:String?, versionKey:String, limit:Int = 0, offset:Int = 20): List<MethaneHistoryAttitudeDO>

}