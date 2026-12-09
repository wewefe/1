package com.kingfisheruav.uavbase.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "photo_generation_receipt", indices = [
    Index(value = ["first_seen_ms"], name = "idx_photo_receipt_time"),
    Index(value = ["retry_id"], name = "idx_photo_receipt_task"),
    Index(value = ["origin_key", "file_name"], name = "idx_photo_receipt_source")
])
data class PhotoGenerationReceipt(
    @PrimaryKey @ColumnInfo(name = "receipt_key") val key: String,
    @ColumnInfo(name = "origin_key") val origin: String,
    @ColumnInfo(name = "payload_index") val port: String,
    @ColumnInfo(name = "file_name") val fileName: String,
    @ColumnInfo(name = "file_index") val fileIndex: String?,
    @ColumnInfo(name = "original_order") val order: String,
    @ColumnInfo(name = "gateway_at_receipt") val gateway: String?,
    @ColumnInfo(name = "packet_version") val version: String?,
    @ColumnInfo(name = "source_version") val sourceVersion: String?,
    @ColumnInfo(name = "static_history_version") val staticVersion: String?,
    @ColumnInfo(name = "first_seen_ms") val receivedAt: Long,
    @ColumnInfo(name = "deadline_ms") val deadline: Long,
    @ColumnInfo(name = "flying_at_receipt") val flyingAtReceipt: Boolean,
    @ColumnInfo(name = "retry_count") val retries: Int = 0,
    val status: String = "pending",
    @ColumnInfo(name = "retry_id") val retryId: Int? = null
) {
    companion object {
        fun key(origin: String, port: String, name: String, index: String?, order: String) =
            listOf(origin, port, name, index, order).joinToString("") { it?.let { s -> "${s.length}:$s" } ?: "-:" }
    }
}
