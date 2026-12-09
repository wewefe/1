package com.kingfisheruav.uavbase.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.kingfisheruav.uavbase.db.entity.PhotoGenerationReceipt

data class PhotoRangeAdjustment(val generated: Int, val completed: Int)

@Dao
interface PhotoGenerationDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(receipt: PhotoGenerationReceipt): Long

    @Query("SELECT * FROM photo_generation_receipt WHERE receipt_key = :key")
    suspend fun get(key: String): PhotoGenerationReceipt?

    @Query("""SELECT * FROM photo_generation_receipt WHERE origin_key = :origin AND payload_index = :port
        AND file_name = :name AND file_index IS :idx AND original_order = :sample""")
    suspend fun sameFile(origin: String, port: String, name: String, idx: String?, sample: String): List<PhotoGenerationReceipt>

    @Query("SELECT * FROM photo_generation_receipt WHERE origin_key = :binding")
    suspend fun forBinding(binding: String): List<PhotoGenerationReceipt>

    @Query("UPDATE photo_generation_receipt SET origin_key = :hardware, first_seen_ms = :firstSeen WHERE receipt_key = :key")
    suspend fun identify(key: String, hardware: String, firstSeen: Long)

    @Query("DELETE FROM photo_generation_receipt WHERE receipt_key = :key")
    suspend fun removeAlias(key: String)

    @Query("SELECT * FROM photo_generation_receipt WHERE status = 'pending' ORDER BY first_seen_ms")
    suspend fun pending(): List<PhotoGenerationReceipt>

    @Query("UPDATE photo_generation_receipt SET retry_count = retry_count + 1 WHERE receipt_key = :key AND status = 'pending' AND retry_count < 3 AND deadline_ms >= :now")
    suspend fun reserveRetry(key: String, now: Long): Int

    @Query("UPDATE photo_generation_receipt SET packet_version = :version WHERE receipt_key = :key AND packet_version IS NULL AND status = 'pending'")
    suspend fun fillVersion(key: String, version: String)

    @Query("UPDATE photo_generation_receipt SET status = 'local_only' WHERE receipt_key = :key AND status = 'pending'")
    suspend fun finishLocal(key: String): Int

    @Query("UPDATE photo_generation_receipt SET status = 'linked', retry_id = :id WHERE receipt_key = :key AND status = 'pending'")
    suspend fun link(key: String, id: Int): Int

    @Query("UPDATE photo_generation_receipt SET status = 'cancelled' WHERE status = 'pending'")
    suspend fun cancelPending()

    @Query("UPDATE photo_generation_receipt SET status = 'cancelled' WHERE receipt_key = :key AND status = 'pending'")
    suspend fun cancel(key: String)

    @Query("DELETE FROM photo_generation_receipt")
    suspend fun deleteAll()

    // Older rows have no payload hardware ID. Only link an unclaimed exact business identity.
    @Query("""SELECT m.id FROM message_retry m WHERE m.messageType = 'photo'
        AND m.dataId = :gateway AND m.payloadIndex = :port AND m.version = :version AND m.startOrderId = :sample
        AND instr(',' || m.fileNameList || ',', ',' || :name || ',') > 0
        AND NOT EXISTS (SELECT 1 FROM photo_generation_receipt r WHERE r.retry_id = m.id AND r.file_name = :name)
        LIMIT 2""")
    suspend fun legacyTasks(gateway: String, port: String, version: String, sample: String, name: String): List<Int>

    // Each receipt represents one file. Subtract just its contribution at the task date,
    // even for a legacy task containing several files. A deleted task stays deleted.
    @Query("""SELECT COALESCE(SUM(delta), 0) AS generated,
        COALESCE(SUM(CASE WHEN completed THEN delta ELSE 0 END), 0) AS completed
        FROM (SELECT
            (CASE WHEN r.first_seen_ms >= :start THEN 1 ELSE 0 END) -
            (CASE WHEN m.id IS NOT NULL AND (m.createTime IS NULL OR m.createTime >= :start) THEN 1 ELSE 0 END) AS delta,
            (m.media_upload_state = 'reported' OR m.handleState = 1) AS completed
            FROM photo_generation_receipt r LEFT JOIN message_retry m ON m.id = r.retry_id
            WHERE r.status IN ('pending', 'local_only') OR (r.status = 'linked' AND m.id IS NOT NULL))""")
    suspend fun rangeAdjustment(start: Long): PhotoRangeAdjustment
}
