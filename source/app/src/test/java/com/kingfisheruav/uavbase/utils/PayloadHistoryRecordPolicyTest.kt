package com.kingfisheruav.uavbase.utils

import com.kingfisheruav.uavbase.models.dto.Ch4PayloadJsonDTO
import com.kingfisheruav.uavbase.models.dto.MethaneAdjustRuleDTO
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PayloadHistoryRecordPolicyTest {
    private val session = PayloadHistoryRecordPolicy()

    private fun packet(vararg concentrations: Double) = Ch4PayloadJsonDTO(
        ch4 = concentrations.toMutableList(), cd = MutableList(concentrations.size) { 20 }
    )

    @Test fun groundRequiresAStrictlyHigherPeakAfterFiltering() {
        session.updateFlightState(false)
        val ground = session.capture("7")!!
        val rule = MethaneAdjustRuleDTO(validRangeLeft = 200)
        assertFalse(ground.acceptsPacketForHistory(packet(180.0, 180.0, 180.0), rule))
        assertFalse(ground.acceptsPacketForHistory(packet(200.0, 200.0, 200.0), rule))
        assertFalse(ground.acceptsPacketForHistory(packet(0.0, 230.0, 0.0), rule))
        assertTrue(ground.acceptsPacketForHistory(packet(201.0, 230.0, 240.0), rule))
        // Strong light may retain sub-threshold samples in the existing telemetry filter.
        val lightOverride = rule.copy(forceEffectCd = 10)
        assertFalse(ground.acceptsPacketForHistory(packet(180.0, 190.0, 200.0), lightOverride))
        assertTrue(ground.acceptsPacketForHistory(packet(180.0, 201.0, 190.0), lightOverride))
    }

    @Test fun groundUsesTheSavedThresholdIncludingExplicitZero() {
        session.updateFlightState(false)
        val ground = session.capture("7")!!
        val samples = packet(12.0, 14.0, 17.0)
        assertFalse(ground.acceptsPacketForHistory(samples, null))
        assertEquals(samples.ch4, samples.cleanCh4)
        assertFalse(ground.acceptsPacketForHistory(samples, MethaneAdjustRuleDTO()))
        assertFalse(ground.acceptsPacketForHistory(samples, MethaneAdjustRuleDTO(validRangeLeft = -1)))
        assertTrue(ground.acceptsPacketForHistory(samples, MethaneAdjustRuleDTO(validRangeLeft = 0)))
        assertFalse(ground.acceptsPacketForHistory(packet(0.0, 0.0, 0.0), MethaneAdjustRuleDTO(validRangeLeft = 0)))
        assertFalse(ground.acceptsPacketForHistory(samples, MethaneAdjustRuleDTO(validRangeLeft = 20)))
    }

    @Test fun flightAcceptsZeroAndDoesNotApplyGroundFiltering() {
        session.updateFlightState(true)
        val samples = packet(0.0, 0.0, 0.0)
        val flight = session.capture("7")!!
        assertTrue(flight.acceptsPacketForHistory(samples, MethaneAdjustRuleDTO(validRangeLeft = 500)))
        assertTrue(flight.acceptsPacketForHistory(samples, null))
        assertTrue(samples.cleanCh4.isEmpty())
    }

    @Test fun groundMediaKeepTheirSegmentWhenDataWereSkipped() {
        session.updateFlightState(false)
        val ground = session.capture("7")!!
        session.rememberMediaOrigin("wire", 2, ground)
        session.updateFlightState(true)
        session.rememberMediaOrigin("wire", 3, session.capture("7"))
        assertEquals(ground.staticVersion, session.staticMediaOrigin("wire", 2))
        assertNull(session.staticMediaOrigin("wire", 3))
        session.rememberMediaOrigin("wire", 2, session.capture("7"))
        assertNull(session.staticMediaOrigin("wire", 2))
    }

    @Test fun staticFlightStaticPacketsKeepTheirCapturedIdentity() {
        assertNull(session.capture("7"))
        session.updateFlightState(false)
        val before = session.capture("7")!!
        session.updateFlightState(false)
        assertEquals(before, session.capture("7"))
        session.updateFlightState(true)
        val flight = session.capture("7")!!
        session.updateFlightState(false)
        val after = session.capture("7")!!
        assertEquals(MethaneCaptureMode.STATIC, before.mode)
        assertEquals(MethaneCaptureMode.FLIGHT, flight.mode)
        assertNull(flight.staticVersion)
        assertNotEquals(before.staticVersion, after.staticVersion)
        assertEquals(after, session.capture("7"))
    }

    @Test fun reconnectAndPayloadRestartSeparateGroundSessions() {
        session.updateFlightState(false)
        val original = session.capture("7")
        val restarted = session.capture("8")
        assertNotEquals(original, restarted)
        session.updateFlightState(null)
        assertNull(session.capture("8"))
        session.updateFlightState(false)
        assertNotEquals(restarted, session.capture("8"))
    }

    @Test fun takeoffAndLandingBetweenPacketsStillCloseTheGroundSegment() {
        session.updateFlightState(false)
        val original = session.capture("7")
        session.updateFlightState(true)
        session.updateFlightState(false)
        assertNotEquals(original, session.capture("7"))
    }
}
