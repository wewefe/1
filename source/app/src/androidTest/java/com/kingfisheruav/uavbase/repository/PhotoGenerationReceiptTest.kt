package com.kingfisheruav.uavbase.repository

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.kingfisheruav.uavbase.db.UavDatabase
import com.kingfisheruav.uavbase.db.MIGRATION_28_29
import com.kingfisheruav.uavbase.db.MIGRATION_29_30
import com.kingfisheruav.uavbase.db.MIGRATION_30_31
import com.kingfisheruav.uavbase.db.entity.LocalMetharenDO
import com.kingfisheruav.uavbase.db.entity.MessageRetryDO
import com.kingfisheruav.uavbase.db.entity.PhotoGenerationReceipt
import com.kingfisheruav.uavbase.services.PhotoReceiptStore
import com.kingfisheruav.uavbase.services.PayloadService
import com.kingfisheruav.uavbase.models.buildRangeSyncOverview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import java.util.Date
import java.util.UUID

class PhotoGenerationReceiptTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db = Room.inMemoryDatabaseBuilder(context, UavDatabase::class.java).build()
    private val store = PhotoReceiptStore(db)
    private val tasks = db.messageRetryDao()
    private val now = System.currentTimeMillis()
    private var wakes = 0
    private val reports = mutableListOf<String>()
    private val handler = PayloadPhotoAssociation(store, PayloadService(db), { true }, { _, _ -> null },
        { it.ch4 ?: 0f }, { wakes++ }, { _, msg -> reports.add(msg.orderId) }, {})

    @After fun close() = db.close()

    private fun photo(n: Int, order: Int, flight: Boolean = false, origin: String = "hardware:test"): PhotoGenerationReceipt {
        val file = PayloadPhotoFile.parse("newMediaFile,JW_20261209134158_${n}.jpg,${n + 10},$order")!!
        return PhotoGenerationReceipt(PhotoGenerationReceipt.key(origin, "PORT_1", file.name, file.index, file.order),
            origin, "PORT_1", file.name, file.index, file.order, "gw", "wire", "source", null,
            now, now + 3_000, flight)
    }

    private suspend fun sample(order: Int, value: Float, segment: String? = null) {
        db.payloadDao().save(LocalMetharenDO(dataId = "device", versionKey = segment ?: "wire",
            packetVersionKey = segment?.let { "wire" }, orderId = order, createTime = Date(now),
            ch4 = value, cd = 10f, sourceVersion = "source"))
    }

    private suspend fun accept(row: PhotoGenerationReceipt) {
        if (store.register(row, "binding:test")) handler.process(row)
    }

    private suspend fun generated(start: Long = 0): Int {
        val (rows, adjustment) = store.rangeOverview(start)
        return buildRangeSyncOverview(rows, adjustment).photo.generated
    }

    @Test fun fieldFramesAndNormalFlight() = runBlocking {
        for ((n, order) in listOf(6 to 3094, 7 to 3095)) {
            val row = photo(n, order)
            accept(row)
            accept(row)
            assertEquals("local_only", store.receipts.get(row.key)?.status)
        }
        assertEquals(2, generated())
        assertEquals(0, tasks.waitHandleMediaData(listOf(0, 2)).size)
        assertEquals(0, wakes)
        assertTrue(reports.isEmpty())
        sample(3096, 100f)
        accept(photo(8, 3096, true))
        assertEquals(3, generated())
        assertEquals(1, tasks.waitHandleMediaData(listOf(0, 2)).size)
        assertEquals(1, wakes)
        assertEquals(listOf("3096"), reports)
    }

    @Test fun staticHistoryAdjacentFlightAndCancelledWork() = runBlocking {
        sample(1, 50f, "static")
        val ground = photo(1, 1).copy(staticVersion = "static")
        accept(ground)
        assertEquals(listOf(ground.fileName), db.payloadDao().selectHistoryData("device", "static", "1")!!.sourceFile)
        assertTrue(tasks.waitHandleMediaData(listOf(0, 2)).isEmpty())
        sample(2, 0f)
        sample(3, 9f)
        val flight = photo(2, 2, true)
        accept(flight)
        accept(flight)
        assertEquals("3", tasks.waitHandleMediaData(listOf(0, 2)).single().startOrderId)
        assertEquals(listOf("3"), reports)
        val late = photo(4, 4, true)
        assertTrue(store.register(late, "binding:test"))
        val beforeClear = store.generation
        store.cancelPending()
        val buffered = photo(5, 5)
        assertFalse(store.register(buffered, "binding:test", beforeClear))
        assertEquals("cancelled", store.receipts.get(buffered.key)?.status)
        sample(4, 9f)
        handler.process(late)
        assertEquals(2, generated())
        assertEquals(listOf("3"), reports)
        assertFalse(store.register(late, "binding:test"))
    }

    @Test fun concurrentNoticesAndTaskDateBoundaries() = runBlocking {
        val row = photo(8, 11, true)
        val registered = coroutineScope {
            List(20) { async(Dispatchers.IO) { store.register(row, "binding:test") } }.awaitAll()
        }
        assertEquals(1, registered.count { it })
        val task = MessageRetryDO(dataId = "gw", messageType = "photo", fileNameList = row.fileName,
            handleState = 1, createTime = now + 2000)
        val linked = coroutineScope {
            List(20) { async(Dispatchers.IO) { store.associate(row.key, task) } }.awaitAll()
        }
        assertEquals(1, linked.count { it })
        assertEquals(1, generated())
        assertEquals(0, generated(now + 1))
        assertEquals(-1, store.receipts.rangeAdjustment(now + 1).completed)
        tasks.deleteOne(store.receipts.get(row.key)!!.retryId)
        assertEquals(0, generated())
        assertFalse(store.register(row, "binding:test"))
        val sequence = (0 until 20).map { photo(it, it) }
        for (next in sequence) assertTrue(store.register(next, "binding:test"))
        assertEquals(20, generated())
    }

    @Test fun legacyMultiFileAndBindingIdentity() = runBlocking {
        val row = photo(6, 3094)
        tasks.saveData(MessageRetryDO(dataId = "gw", messageType = "photo", version = "wire",
            payloadIndex = "PORT_1", startOrderId = "3094", fileNameList = "other.jpg,${row.fileName}", createTime = now - 10))
        assertFalse(store.register(row, "binding:test"))
        assertEquals(2, generated())
        assertEquals(1, generated(now))
        val other = photo(6, 3094, origin = "hardware:other")
        assertTrue(store.register(other, "binding:other"))
        val unknown = photo(9, 3097, origin = "binding:test")
        assertTrue(store.register(unknown, "binding:test"))
        assertFalse(store.register(photo(9, 3097), "binding:test"))
        assertNull(PayloadPhotoFile.parse("newMediaFile,camera.mp4,10,12"))
        assertNull(PayloadPhotoFile.parse("newMediaFile,camera.jpg,10"))
    }

    @Test fun lateVersionAndChangedSource() = runBlocking {
        val delayed = photo(12, 28, true).copy(version = null)
        store.register(delayed, "binding:test")
        var available = false
        val association = PayloadPhotoAssociation(store, PayloadService(db), { true }, { _, _ -> null },
            { it.ch4 ?: 0f }, { wakes++ }, { _, msg -> reports.add(msg.orderId) },
            wait = { sample(28, 3f); available = true }, missingVersion = { if (available) "wire" else null })
        association.process(delayed)
        assertEquals("wire", store.receipts.get(delayed.key)?.version)
        val replacement = photo(13, 28, true, "hardware:replacement")
        val disconnected = PayloadPhotoAssociation(store, PayloadService(db), { false }, { _, _ -> null },
            { it.ch4 ?: 0f }, { wakes++ }, { _, msg -> reports.add(msg.orderId) }, {})
        store.register(replacement, "binding:other")
        disconnected.process(replacement)
        assertEquals("local_only", store.receipts.get(replacement.key)?.status)
        assertEquals(2, generated())
        assertEquals(1, wakes)
        assertEquals(listOf("28"), reports)
    }

    @Test fun interruptedAssociationRollsBackAndCanRetry() = runBlocking {
        val row = photo(15, 30, true)
        store.register(row, "binding:test")
        val task = MessageRetryDO(dataId = "gw", messageType = "photo", handleState = 0, fileNameList = row.fileName)
        val failure = runCatching { store.associate(row.key, task) { error("history write interrupted") } }
        assertTrue(failure.isFailure)
        assertEquals("pending", store.receipts.get(row.key)?.status)
        assertTrue(tasks.waitHandleMediaData(listOf(0, 2)).isEmpty())
        assertTrue(store.associate(row.key, task))
        assertFalse(store.associate(row.key, task))
        assertEquals(1, generated())
    }

    @Test fun upgradePopulated28Through30ViaRoom() = runBlocking {
        for (version in listOf(28, 29, 30)) {
            val name = "photo-upgrade-${UUID.randomUUID()}"
            try {
                // Reconstruct the previous schema in a private fixture using only the
                // additive changes since version 28. Room validates the entire result.
                val schema = mutableListOf<String>()
                db.openHelper.writableDatabase.query("SELECT sql FROM sqlite_master WHERE sql IS NOT NULL AND type IN ('table','index') ORDER BY type DESC").use {
                    while (it.moveToNext()) schema.add(it.getString(0))
                }
                context.openOrCreateDatabase(name, 0, null).use { fixture ->
                    for (sql in schema) {
                        if (listOf("sqlite_sequence", "android_metadata", "room_master_table").any { it in sql }) continue
                        if (version < 30 && "photo_generation_receipt" in sql) continue
                        if (version == 28 && "index_methare_history_info_data_id_order_id" in sql) continue
                        val old = if (version == 28) sql.replace(", `capture_mode` TEXT", "").replace(", `packet_version_key` TEXT", "") else sql
                        fixture.execSQL(old.replace(", `alarm_sample_index` INTEGER", "").replace(", `alarm_position_source` TEXT", ""))
                    }
                    fixture.execSQL("INSERT INTO message_retry(dataId, messageType, handleState, retryNum, fileNameList) VALUES ('gw','photo',1,0,'old.jpg')")
                    fixture.execSQL("INSERT INTO methare_history_info(data_id,version_key,order_id,create_time,is_alarm) VALUES ('device','pre-upgrade',7,1000,1)")
                    fixture.version = version
                }
                val migrated = Room.databaseBuilder(context, UavDatabase::class.java, name)
                    .addMigrations(MIGRATION_28_29, MIGRATION_29_30, MIGRATION_30_31).build()
                try {
                    val original = migrated.payloadDao().selectHistoryData("device", "pre-upgrade", "7")!!
                    assertNull(original.alarmSampleIndex)
                    assertNull(original.alarmPositionSource)
                    assertEquals("old.jpg", migrated.messageRetryDao().syncOverviewData(0).single().fileNameList)
                    assertTrue(migrated.photoGenerationDao().pending().isEmpty())
                    assertEquals(0, migrated.photoGenerationDao().rangeAdjustment(0).generated)
                } finally { migrated.close() }
            } finally { context.deleteDatabase(name) }
        }
    }
}
