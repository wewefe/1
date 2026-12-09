package com.kingfisheruav.uavbase.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.kingfisheruav.uavbase.db.entity.MessageRetryDO
import com.kingfisheruav.uavbase.db.entity.MessageRetryOverviewDO

@Dao
interface MessageRetryDao {
    @Insert
    suspend fun saveData(messageRetryDO: MessageRetryDO):Long

    @Query("select * from message_retry where (:dataId IS NULL or dataId = :dataId or dataId = '') and handleState IN (:handleStates) order by id desc")
    suspend fun waitHandleData(dataId:String, handleStates: List<Int>):List<MessageRetryDO>

    @Query("select * from message_retry where handleState IN (:handleStates) order by id desc")
    suspend fun waitHandleAllData(handleStates: List<Int>):List<MessageRetryDO>

    @Query("select * from message_retry where messageType IN ('photo', 'video') and dataId != '' and handleState IN (:handleStates) order by id desc")
    suspend fun waitHandleMediaData(handleStates: List<Int>):List<MessageRetryDO>

    @Query("select * from message_retry where messageType = 'mqtt' and (:dataId IS NULL or dataId = :dataId or dataId" +
            " = " +
            "'') and" +
            " " +
            "handleState IN (:handleStates) order by id desc")
    suspend fun waitHandleMqttData(dataId:String, handleStates: List<Int>):List<MessageRetryDO>

    @Query("select * from message_retry where messageType = 'mqtt' and handleState IN (:handleStates) order by id desc")
    suspend fun waitHandleAllMqttData(handleStates: List<Int>):List<MessageRetryDO>

    @Query("select messageType, fileIndexList, fileNameList, finishFileIndexList, handleState, media_pull_state, media_upload_state, local_file_path from message_retry where createTime IS NULL or createTime >= :startTime order by id desc")
    suspend fun syncOverviewData(startTime: Long): List<MessageRetryOverviewDO>

    @Query("DELETE FROM message_retry where id = :id")
    suspend fun deleteOne(id:Int?)

    @Query("UPDATE message_retry SET retryNum = retryNum + 1 WHERE id = :id")
    suspend fun incrementRetryNum(id:Int?)

    @Query("DELETE FROM message_retry")
    suspend fun deleteAll()

    @Query("select * from message_retry where (messageType IN ('photo', 'video') and COALESCE(media_upload_state, '') != 'reported') or (messageType = 'mqtt' and handleState IN (0, 2))")
    suspend fun pendingSyncDataForClear(): List<MessageRetryDO>

    @Query("DELETE FROM message_retry where (messageType IN ('photo', 'video') and COALESCE(media_upload_state, '') != 'reported') or (messageType = 'mqtt' and handleState IN (0, 2))")
    suspend fun deletePendingSyncData(): Int


    @Query("UPDATE message_retry SET offset_data = :offsetData WHERE id = :id")
    suspend fun updateOffset(id:Int, offsetData:String)

    @Query("UPDATE message_retry SET finishFileIndexList = :finishFileIndexList WHERE id = :id")
    suspend fun updateFinishFileIndex(id:Int, finishFileIndexList:String)


    @Query("UPDATE message_retry SET fileNameList = :fileNameList WHERE id = :id")
    suspend fun updateFileNameList(id:Int, fileNameList:String)

    @Query("UPDATE message_retry SET fileIndexList = :fileIndexList, fileNameList = :fileNameList, handleState = :handleState WHERE id = :id")
    suspend fun updateGeneratedMedia(id:Int, fileIndexList:String?, fileNameList:String?, handleState:Int)

    @Query("UPDATE message_retry SET media_pull_state = :pullState, local_file_path = :localFilePath WHERE id = :id")
    suspend fun updateMediaPullState(id:Int, pullState:String?, localFilePath:String?)

    @Query("UPDATE message_retry SET media_upload_state = :uploadState, cloud_object_key = :cloudObjectKey WHERE id = :id")
    suspend fun updateMediaUploadState(id:Int, uploadState:String?, cloudObjectKey:String?)

    @Query("UPDATE message_retry SET handleState = :handleState WHERE id = :id")
    suspend fun updateHandleState(id:Int, handleState:Int)
}
