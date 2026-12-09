package com.kingfisheruav.uavbase.services

import androidx.room.withTransaction
import com.kingfisheruav.uavbase.BuildConfig
import com.kingfisheruav.uavbase.db.dao.PhotoRangeAdjustment
import com.kingfisheruav.uavbase.db.UavDatabase
import com.kingfisheruav.uavbase.db.entity.MessageRetryDO
import com.kingfisheruav.uavbase.db.entity.PhotoGenerationReceipt
import javax.inject.Inject
import javax.inject.Singleton
import java.util.concurrent.atomic.AtomicLong

@Singleton
class PhotoReceiptStore @Inject constructor(private val db: UavDatabase) {
    val receipts get() = db.photoGenerationDao()
    private val clearEpoch = AtomicLong()
    val generation get() = clearEpoch.get()

    suspend fun rangeOverview(start: Long) = db.withTransaction {
        val adjustment = if (BuildConfig.PHOTO_GENERATION_RECEIPTS) receipts.rangeAdjustment(start) else PhotoRangeAdjustment(0, 0)
        db.messageRetryDao().syncOverviewData(start) to adjustment
    }

    suspend fun cancelPending() {
        clearEpoch.incrementAndGet()
        receipts.cancelPending()
    }

    /** Only the first delivery starts association. A temporary identity survives serial discovery. */
    suspend fun register(row: PhotoGenerationReceipt, binding: String, receivedGeneration: Long = generation): Boolean = db.withTransaction {
        if (binding != row.origin) identifyBinding(binding, row.origin)
        val existing = receipts.sameFile(row.origin, row.port, row.fileName, row.fileIndex, row.order)
        if (existing.isNotEmpty() || receipts.insert(row) == -1L) return@withTransaction false
        if (receivedGeneration != generation) {
            receipts.cancel(row.key)
            return@withTransaction false
        }
        val legacy = if (!row.gateway.isNullOrBlank() && !row.version.isNullOrBlank()) {
            receipts.legacyTasks(row.gateway, row.port, row.version, row.order, row.fileName)
        } else emptyList()
        when (legacy.size) {
            0 -> true
            1 -> { receipts.link(row.key, legacy.single()); false }
            else -> { receipts.cancel(row.key); false }
        }
    }

    private suspend fun identifyBinding(binding: String, hardware: String) {
        for (temporary in receipts.forBinding(binding)) {
            val known = receipts.sameFile(hardware, temporary.port, temporary.fileName, temporary.fileIndex, temporary.order).singleOrNull()
            if (known == null) {
                receipts.identify(temporary.key, hardware, temporary.receivedAt)
                continue
            }
            // Keep an existing task or terminal decision. A worker holding the removed
            // key will fail its transactional pending check before doing business work.
            val keepTemporary = temporary.retryId != null && known.retryId == null ||
                temporary.status != "pending" && known.status == "pending"
            val (keep, drop) = if (keepTemporary) temporary to known else known to temporary
            receipts.removeAlias(drop.key)
            receipts.identify(keep.key, hardware, minOf(temporary.receivedAt, known.receivedAt))
        }
    }

    /** Run local history writes in the same transaction as the task/receipt transition. */
    suspend fun associate(
        key: String, task: MessageRetryDO?,
        eligible: suspend () -> Boolean = { true },
        writeHistory: suspend () -> Unit = {}
    ): Boolean = db.withTransaction {
        val receipt = receipts.get(key) ?: return@withTransaction false
        if (receipt.status != "pending") return@withTransaction false
        if (!eligible()) {
            receipts.finishLocal(key)
            return@withTransaction false
        }
        if (task == null) {
            receipts.finishLocal(key)
        } else {
            val id = db.messageRetryDao().saveData(task).toInt()
            receipts.link(key, id)
        }
        writeHistory()
        true
    }
}
