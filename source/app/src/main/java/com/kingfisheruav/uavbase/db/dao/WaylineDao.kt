package com.kingfisheruav.uavbase.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.kingfisheruav.uavbase.db.entity.WaylineDO
import kotlinx.coroutines.flow.Flow

@Dao
interface WaylineDao {

    @Insert
    suspend fun saveWayline(waylineDO: WaylineDO);

    @Update
    suspend fun updateWayline(waylineDO: WaylineDO)

    @Query("select * from waylines where id = :id")
    suspend fun getWayline(id:Int): WaylineDO?

    @Query("select * from waylines where wayline_id = :waylineId")
    suspend fun getWayline(waylineId:String): WaylineDO?

    @Query("delete from waylines where wayline_id = :waylineId")
    suspend fun deleteWayline(waylineId: String)



    @Query("select * from waylines order by id desc limit :pageSize offset :page*:pageSize")
    suspend fun waylineList(page:Int, pageSize:Int): List<WaylineDO>

    @Query("select * from waylines order by id desc limit :limit")
    fun observeLocalWaylines(limit: Int): Flow<List<WaylineDO>>


    @Query("select count(wayline_id) from waylines where waylineName LIKE :waylineName || '%'")
    suspend fun countWaylineName(waylineName:String):Int

    @Query("select count(wayline_id) from waylines where waylineName = :waylineName and wayline_id != :waylineId")
    suspend fun countWaylineName(waylineName:String, waylineId: String):Int
}
