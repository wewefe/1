package com.kingfisheruav.uavbase.utils

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.platform.app.InstrumentationRegistry
import com.kingfisheruav.uavbase.db.MIGRATION_28_29
import com.kingfisheruav.uavbase.db.UavDatabase
import com.kingfisheruav.uavbase.models.dto.MethaneAdjustRuleDTO
import com.kingfisheruav.uavbase.models.dto.Ch4PayloadJsonDTO
import com.kingfisheruav.uavbase.repository.MethaneAlarmPosition
import com.kingfisheruav.uavbase.services.PayloadService
import dji.v5.ux.util.SharedPreferencesManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class MethaneHistoryCaptureTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun storeIndependentSegmentsAndResolveDelayedMedia() = runBlocking {
        SharedPreferencesManager.init(context)
        val db = Room.inMemoryDatabaseBuilder(context, UavDatabase::class.java).build()
        try {
            val service = PayloadService(db)
            val state = PayloadHistoryRecordPolicy()
            suspend fun save(serial: Int, time: Long, alarm: Boolean = false): String {
                val capture = state.capture("payload-7")!!
                val packet = Ch4PayloadJsonDTO(
                    base = "wire-7,$serial", recordTimestamp = time, ch4 = mutableListOf(0.0),
                    cd = mutableListOf(10), sourceVersion = "payload-7"
                ).initialize()
                val sample = service.parseToLocalMethaneV2(packet, capture.staticVersion)
                sample.isAlarm = alarm
                service.savePayloadDataToDB(sample, capture.mode)
                return sample.versionKey
            }
            state.updateFlightState(false)
            val before = save(2, 2000, true)
            assertEquals(before, save(1, 1000))
            state.updateFlightState(true)
            val flight = save(3, 3000)
            assertEquals("wire-7", flight)
            state.updateFlightState(false)
            val after = save(4, 4000)
            val list = service.observeHistory(50).first()
            assertEquals(listOf(after, flight, before), list.map { it.versionKey })
            assertEquals(listOf(MethaneCaptureMode.STATIC, MethaneCaptureMode.FLIGHT, MethaneCaptureMode.STATIC), list.map { it.captureMode })
            assertEquals(listOf(1, 1, 2), list.map { it.totalNum })
            assertEquals(1, list.last().alarmNum)
            assertEquals(1000L, list.last().createTime!!.time)
            assertEquals(2000L, list.last().updateTime!!.time)
            assertEquals(before, service.getMediaHistoryData("wire-7", "2")!!.versionKey)
            assertEquals(flight, service.getMediaHistoryData("wire-7", "3")!!.versionKey)
            assertEquals(flight, service.getMediaHistoryData("rotated-after-landing", "3", "payload-7")!!.versionKey)
            val photoRow = service.getMediaHistoryData("wire-7", "2")!!
            service.updateHistoryData(photoRow, listOf("static.jpg"), "LEFT_OR_MAIN")
            assertEquals(listOf("static.jpg"), service.getHistoryData("device", before, "2")!!.sourceFile)
            assertEquals(1, service.observeHistory(50).first().last().pictureNum)
            assertTrue(service.getHistoryData("device", flight, "3")!!.sourceFile.isNullOrEmpty())
            assertNull(service.getHistoryData("device", before, "3"))
            assertEquals(listOf(1, 2), service.historyInfoList("device", before, null, 1, 50).map { it.orderId })
            // The same wire identifier in two local segments cannot identify a photo unambiguously.
            save(2, 5000)
            assertNull(service.getMediaHistoryData("wire-7", "2"))
        } finally {
            db.close()
        }
    }

    @Test fun onlyAboveThresholdPacketsCreateAndExtendStaticHistory() = runBlocking {
        SharedPreferencesManager.init(context)
        val db = Room.inMemoryDatabaseBuilder(context, UavDatabase::class.java).build()
        try {
            val service = PayloadService(db)
            val state = PayloadHistoryRecordPolicy()
            var order = 0
            suspend fun receive(value: Double, threshold: Int?) {
                order++
                val capture = state.capture("source") ?: return
                val packet = Ch4PayloadJsonDTO(
                    base = "wire,$order", recordTimestamp = order * 1000L, sourceVersion = "source",
                    ch4 = MutableList(3) { value }, cd = MutableList(3) { 20 }
                ).initialize()
                val rule = MethaneAdjustRuleDTO(validRangeLeft = threshold)
                if (capture.acceptsPacketForHistory(packet, rule)) {
                    val sample = service.parseToLocalMethaneV2(packet, capture.staticVersion)
                    sample.isAlarm = capture.mode == MethaneCaptureMode.STATIC
                    service.savePayloadDataToDB(sample, capture.mode)
                }
            }
            state.updateFlightState(false)
            receive(260.0, null)
            receive(180.0, 200)
            receive(200.0, 200)
            assertTrue(service.observeHistory(10).first().isEmpty())
            receive(230.0, 200)
            receive(190.0, 200)
            receive(260.0, 200)
            val ground = service.observeHistory(10).first().single()
            assertEquals(2, ground.totalNum)
            assertEquals(2, ground.alarmNum)
            assertEquals(4000L, ground.createTime!!.time)
            assertEquals(listOf(4, 6), service.historyInfoList("device", ground.versionKey!!, null, 1, 10).map { it.orderId })
            assertNull(service.getHistoryData("device", ground.versionKey, "5"))
            state.updateFlightState(true)
            receive(0.0, 200)
            receive(150.0, null)
            state.updateFlightState(false)
            receive(260.0, 300)
            assertEquals(2, service.observeHistory(10).first().size)
            receive(310.0, 300)
            val rows = service.observeHistory(10).first()
            assertEquals(listOf(1, 2, 2), rows.map { it.totalNum })
            assertEquals(listOf(MethaneCaptureMode.STATIC, MethaneCaptureMode.FLIGHT, MethaneCaptureMode.STATIC), rows.map { it.captureMode })
            assertEquals(listOf(7, 8), service.historyInfoList("device", "wire", null, 1, 10).map { it.orderId })
        } finally {
            db.close()
        }
    }

    @Test fun alarmCoordinatesAndOriginalSampleIndexSurviveWireAndHistoryRoundTrips() = runBlocking {
        SharedPreferencesManager.init(context)
        val db = Room.inMemoryDatabaseBuilder(context, UavDatabase::class.java).build()
        try {
            val service = PayloadService(db)
            for ((order, point) in listOf("113,22", "0,0").withIndex()) {
                val packet = Ch4PayloadJsonDTO(base = "wire,$order,$point,50",
                    attitude = "10,0,0,15,-75,0", ch4 = mutableListOf(5.0, 230.0, 240.0, 250.0, 5.0),
                    cd = MutableList(5) { 20 }, recordTimestamp = 1000L, isAlarm = true).initialize()
                MethaneAlarmPosition.fromPacket(packet, 1).applyTo(packet)
                val wire = Ch4PayloadJsonDTO.parseFromJson(packet.formatToJson())!!
                assertEquals(packet.baseList, wire.baseList)
                assertEquals(packet.attitudeList, wire.attitudeList)
                assertEquals(wire.attitudeList[3], wire.baseList[6].toDouble(), 0.0)
                assertEquals(wire.attitudeList[4], wire.baseList[11].toDouble(), 0.0)
                service.savePayloadDataToDB(service.parseToLocalMethaneV2(packet), MethaneCaptureMode.FLIGHT)
                val saved = service.getHistoryData("device", "wire", order.toString())!!
                assertEquals(250f, saved.ch4)
                assertEquals(true, saved.isAlarm)
                assertEquals(packet.mapLon, saved.lon)
                assertEquals(packet.mapLat, saved.lat)
                val restored = service.transToDTO(saved)
                MethaneAdjustRuleDTO(validRangeLeft = 300).cleanSamples(restored)
                assertEquals(1, restored.alarmSampleIndex)
                assertEquals(packet.alarmPositionSource, restored.alarmPositionSource)
                assertEquals(packet.mapLon, restored.mapLon)
                assertEquals(packet.mapLat, restored.mapLat)
                assertEquals(packet.attitudeList, restored.attitudeList)
            }
        } finally { db.close() }
    }

    @Test fun migrationOnlyLabelsDocumentedFlights() {
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {}
                    override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, old: Int, new: Int) {}
                }).build()
        )
        try {
            val db = helper.writableDatabase
            db.execSQL("CREATE TABLE methare_history(version_key TEXT, create_time INTEGER, update_time INTEGER)")
            db.execSQL("CREATE TABLE methare_history_info(data_id TEXT, order_id INTEGER)")
            db.execSQL("CREATE TABLE waypoint_record(versionKey TEXT, waypointStatus INTEGER, createAt INTEGER, updateAt INTEGER)")
            db.execSQL("INSERT INTO methare_history VALUES ('known', 10, 20), ('unproven', 8, 30), ('manual', 10, 20)")
            db.execSQL("INSERT INTO waypoint_record VALUES ('known', 1, 9, 22), ('unproven', 1, 9, 22)")
            MIGRATION_28_29.migrate(db)
            db.query("SELECT capture_mode FROM methare_history ORDER BY version_key").use {
                assertEquals(3, it.count)
                assertTrue(it.moveToFirst())
                assertEquals("FLIGHT", it.getString(0))
                assertTrue(it.moveToNext())
                assertTrue(it.isNull(0))
                assertTrue(it.moveToNext())
                assertTrue(it.isNull(0))
            }
        } finally {
            helper.close()
        }
    }
}
