package com.kingfisheruav.uavbase.utils

import com.kingfisheruav.uavbase.db.entity.WaypointRecordDO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WaylineRecordSessionTest {
    @Test
    fun `航线结束时沿用进入航线时的历史版本`() {
        val session = WaylineRecordSession()
        session.markEntered(
            WaypointRecordDO(
                versionKey = "version-start",
                waypointKey = "wayline-1",
                waypointName = "新建航点飞行航线1",
                waypointStatus = 0,
                startOrderId = 10
            )
        )

        val finishRecord = session.resolveFinishRecord(
            WaypointRecordDO(
                versionKey = "version-finish",
                waypointKey = "wayline-1",
                waypointName = "新建航点飞行航线1",
                waypointStatus = 1,
                endOrderId = 88
            )
        )

        assertEquals("version-start", finishRecord.versionKey)
        assertEquals("wayline-1", finishRecord.waypointKey)
        assertEquals("新建航点飞行航线1", finishRecord.waypointName)
        assertEquals(10, finishRecord.startOrderId)
        assertEquals(88, finishRecord.endOrderId)
        assertEquals(1, finishRecord.waypointStatus)
    }

    @Test
    fun `无负载航线同一次执行复用独立版本号`() {
        val session = WaylineRecordSession()

        val firstVersion = session.resolveVersionKey("wayline-1", 1720000000000L)
        val secondVersion = session.resolveVersionKey("wayline-1", 1720000005000L)

        assertEquals("wayline:1720000000000:wayline-1", firstVersion)
        assertEquals(firstVersion, secondVersion)
    }

    @Test
    fun `无负载航线结束后下一次执行重新生成独立版本号`() {
        val session = WaylineRecordSession()

        val firstVersion = session.resolveVersionKey("wayline-1", 1720000000000L)
        session.resolveFinishRecord(
            WaypointRecordDO(
                versionKey = firstVersion,
                waypointKey = "wayline-1",
                waypointStatus = 1
            )
        )

        val nextVersion = session.resolveVersionKey("wayline-1", 1720000010000L)

        assertEquals("wayline:1720000010000:wayline-1", nextVersion)
    }

    @Test
    fun `航线执行版本由航线会话生成`() {
        val session = WaylineRecordSession()

        val version = session.resolveVersionKey("wayline-1", 1720000000000L)

        assertEquals("wayline:1720000000000:wayline-1", version)
    }

    @Test
    fun `进入航线时优先使用当前历史版本并在结束前保持不变`() {
        val session = WaylineRecordSession()

        val startVersion = session.resolveVersionKey("wayline-1", 1720000000000L, "history-version")
        val finishVersion = session.resolveVersionKey("wayline-1", 1720000005000L, "later-history-version")

        assertEquals("history-version", startVersion)
        assertEquals("history-version", finishVersion)
    }

    @Test
    fun `航线结束时忽略后来出现的负载版本并沿用进入航线版本`() {
        val session = WaylineRecordSession()
        val startVersion = session.resolveVersionKey("wayline-1", 1720000000000L)
        session.markEntered(
            WaypointRecordDO(
                versionKey = startVersion,
                waypointKey = "wayline-1",
                waypointStatus = 0
            )
        )

        val finishVersion = session.resolveVersionKey("wayline-1", 1720000005000L)

        assertEquals(startVersion, finishVersion)
    }

    @Test
    fun `重复进入航线时只接受第一次开始记录`() {
        val session = WaylineRecordSession()
        val firstMarked = session.markEntered(
            WaypointRecordDO(
                versionKey = "version-start",
                waypointKey = "wayline-1",
                waypointStatus = 0,
                startOrderId = 10
            )
        )

        val secondMarked = session.markEntered(
            WaypointRecordDO(
                versionKey = "version-start",
                waypointKey = "wayline-1",
                waypointStatus = 0,
                startOrderId = 11
            )
        )

        val finishRecord = session.resolveFinishRecord(
            WaypointRecordDO(
                versionKey = "version-start",
                waypointKey = "wayline-1",
                waypointStatus = 1,
                endOrderId = 88
            )
        )

        assertTrue(firstMarked)
        assertFalse(secondMarked)
        assertEquals(10, finishRecord.startOrderId)
    }
}
