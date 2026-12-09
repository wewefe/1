package com.kingfisheruav.uavbase.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.kingfisheruav.uavbase.db.entity.LiveConfigDO

@Dao
interface LiveConfigDao {

    @Insert
    suspend fun saveLiveConfig(liveConfigDO: LiveConfigDO);

    @Query("DELETE FROM live_configs where data_id = :dataId")
    suspend fun deleteLiveConfigByDataId(dataId:String);

    @Query("DELETE FROM live_configs")
    suspend fun deleteLiveConfig();

    @Query("SELECT * FROM live_configs where data_id = :dataId")
    suspend fun selectLiveConfig(dataId:String):LiveConfigDO?;
}