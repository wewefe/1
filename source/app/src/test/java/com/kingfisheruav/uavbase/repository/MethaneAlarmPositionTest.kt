package com.kingfisheruav.uavbase.repository

import com.kingfisheruav.uavbase.models.dto.Ch4PayloadJsonDTO
import com.kingfisheruav.uavbase.models.dto.FlightTmpStateDTO
import com.kingfisheruav.uavbase.models.dto.MethaneAdjustRuleDTO
import org.junit.Assert.*
import org.junit.Test

class MethaneAlarmPositionTest {
    private val poses = MethanePoseHistory()
    private val epoch = poses.bindGimbal(1, 8000)
    private val timing = MethaneTiming(1000, 30, 80, 250, 100, false)
    private val locator = MethaneAlarmLocator()
    private val values = listOf(5.0, 230.0, 240.0, 250.0, 5.0)

    private fun packet(order: Int, samples: List<Double> = values) = Ch4PayloadJsonDTO(
        base = "v,$order,113,22,100", ch4 = samples.toMutableList(),
        cd = MutableList(samples.size) { 30 }
    ).initialize().also { MethaneAdjustRuleDTO(validRangeLeft = 200).cleanSamples(it) }

    private fun pose(time: Long, lon: Double, yaw: Double) {
        val state = FlightTmpStateDTO(time, lon, 22.0, 100.0, yaw = yaw, gimbalYaw = yaw, gimbalPitch = -65.0)
        poses.addPosition(state, true)
        poses.addAircraft(state)
        poses.addGimbal(epoch, state)
    }

    private fun locate(record: Ch4PayloadJsonDTO, arrival: Long, config: MethaneTiming? = timing,
                       span: Long = 0, batched: Boolean = false) =
        locator.locate(record, 200, 1, poses, config, arrival, 111_000, span, batched)

    @Test fun positionsFirstSurvivingSampleUsingTimeAndTheSamePoseForAllFields() {
        // Five metres/second east at latitude 22. The last sample is three metres past the alarm.
        val degreesPerMetre = 1.0 / (111_320 * kotlin.math.cos(Math.toRadians(22.0)))
        val firstAlarmLon = 114.0
        pose(9300, firstAlarmLon - 0.5 * degreesPerMetre, 359.0)
        pose(9500, firstAlarmLon + 0.5 * degreesPerMetre, 1.0)
        pose(10_000, firstAlarmLon + 3 * degreesPerMetre, 5.0)
        locate(packet(1), 9030)
        val record = packet(2)
        val fix = locate(record, 10_030)!!
        fix.applyTo(record)
        assertEquals(1, record.alarmSampleIndex)
        assertEquals("estimated_time", record.alarmPositionSource)
        assertEquals(9400L, timing.sampleTime(10_000, 1, 5))
        assertEquals(firstAlarmLon, record.mapLon!!, 0.000001)
        assertEquals(record.mapLon, record.getLon()?.toDouble())
        assertEquals(0.0, record.attitudeList[3], 0.000001)
        assertEquals(-65.0, record.baseList[11].toDouble(), 0.000001)
        assertEquals(250.0, record.cleanCh4.max(), 0.0)
        assertEquals(values, record.ch4)
        assertEquals(poses.packetWindow(10_030), poses.packetWindow(10_031))
    }

    @Test fun equalBelowOrInsufficientSamplesDoNotCreateALocation() {
        for (samples in listOf(listOf(200.0, 200.0, 200.0), listOf(0.0, 0.0, 0.0), listOf(210.0, 220.0))) {
            assertNull(locate(packet(1, samples), 10_000))
        }
    }

    @Test fun unknownModelOrUnreliableArrivalUsesWireCoordinatesAndReplayReusesFirstFix() {
        pose(9400, 115.0, 42.0)
        val first = packet(1)
        assertEquals("packet", locate(first, 9030, null)!!.source)
        val next = packet(2)
        val fix = locate(next, 10_030)!!
        val replay = packet(2).also { it.rt = 1 }
        locate(replay, 20_000)!!.applyTo(replay)
        assertEquals(fix, locate(replay, 21_000))
        assertEquals("115.000000", replay.getLon())
        assertEquals("packet", locate(packet(3), 11_030, batched = true)!!.source)
        assertEquals("packet", locate(packet(4), 12_030, span = 1000)!!.source)
        val invalid = packet(5).apply { baseList[3] = "NaN" }
        locate(invalid, 13_030, null)!!.applyTo(invalid)
        assertEquals("unavailable", invalid.alarmPositionSource)
        assertNull(invalid.mapLat)
        assertEquals("0", invalid.getLon())
    }

    @Test fun delayedProcessingCannotUseLaterCallbacksOrAPreviousBinding() {
        pose(9390, 115.0, 0.0)
        pose(9510, 116.0, 0.0)
        assertEquals(115.0, poses.match(1, 9400, timing, 9000, 9450)!!.lon, 0.0)
        assertNull(poses.match(1, 9400, timing, 9450, 10_030))
        assertNull(poses.match(1, 9500, timing, 9450, 9505))
    }

    @Test fun fragmentDurationUsesSdkArrivalAndOverlappingWindowsAreIndependent() {
        val buffer = MethaneFrameBuffer()
        val durations = mutableListOf<Long>()
        buffer.append("{", 9000) { fail() }
        buffer.append("}{}", 9500) { durations.add(buffer.frameSpanMs) }
        assertEquals(listOf(500L, 0L), durations)
        pose(9000, 112.0, 0.0)
        pose(9700, 113.0, 0.0)
        pose(10_100, 114.0, 0.0)
        assertEquals(listOf(9000L, 9700L), poses.packetWindow(9800).map { it.recordTime })
        assertEquals(listOf(9700L, 10_100L), poses.packetWindow(10_250).map { it.recordTime })
    }

    @Test fun staleGpsCannotBeRenewedByGimbalCallbacksAndOldMountCannotSupplyPose() {
        pose(9400, 115.0, 15.0)
        assertNotNull(poses.match(1, 9450, timing))
        poses.addGimbal(epoch, FlightTmpStateDTO(9700, 115.0, 22.0))
        assertNull(poses.match(1, 9700, timing))
        poses.invalidatePosition(9500)
        assertNull(poses.match(1, 9500, timing))
        pose(9550, 116.0, 12.0)
        assertNull(poses.match(1, 9525, timing))
        assertNotNull(poses.match(1, 9400, timing, 8000, 9450))
        poses.bindGimbal(2, 10_000)
        poses.addGimbal(epoch, FlightTmpStateDTO(10_005, 115.0, 22.0))
        assertTrue(poses.packetWindow(10_010).isEmpty())
        assertNull(poses.match(1, 9400, timing))
    }

    @Test fun deviceTimestampMustBeUsableInTheClockDomainOfTheCallback() {
        pose(9400, 115.0, 0.0)
        val config = timing.copy(syncedDeviceClock = true)
        val record = packet(1).also { it.deviceFrameTime = 110_970 }
        assertEquals("device_time", locate(record, 10_030, config)!!.source)
        assertEquals("packet", locate(record, 10_030, config, batched = true)!!.source)
        record.deviceFrameTime = 2000
        assertEquals("packet", locate(record, 10_030, config)!!.source)
    }
}
