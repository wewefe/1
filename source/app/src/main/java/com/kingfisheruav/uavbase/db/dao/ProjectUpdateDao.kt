package com.kingfisheruav.uavbase.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.kingfisheruav.uavbase.db.entity.ProjectUpdateDO

@Dao
interface ProjectUpdateDao {
    /**
     * 保存工程版本数据
     */
    @Insert
    suspend fun saveVersion(projectUpdateDO: ProjectUpdateDO):Long

//    @Query("select * from message_retry where dataId = :dataId and handleState IN (:handleStates) order by id desc")
//    suspend fun waitHandleData(dataId:String, handleStates: List<Int>):List<MessageRetryDO>

    /**
     * 删除工程版本数据
     */
    @Query("DELETE FROM project_update where projectKey = :projectKey and projectVersion = :projectVersion")
    suspend fun deleteVersion(projectKey:String, projectVersion:String)

    @Query("Select * FROM project_update where projectKey = :projectKey and projectVersion = :projectVersion")
    suspend fun getVersion(projectKey:String, projectVersion:String):ProjectUpdateDO

//    @Query("UPDATE message_retry SET retryNum = retryNum + 1 WHERE id = :id")
//    suspend fun incrementRetryNum(id:Int?)
//
    @Query("DELETE FROM project_update where projectKey = :projectKey")
    suspend fun removeAllVersion(projectKey:String,)
//
//
    @Query("UPDATE project_update SET upload_progress = :uploadProgress WHERE id = :id")
    suspend fun updateProgress(id:Int, uploadProgress:String)
//
//
//    @Query("UPDATE message_retry SET fileNameList = :fileNameList WHERE id = :id")
//    suspend fun updateFileNameList(id:Int, fileNameList:String)
}