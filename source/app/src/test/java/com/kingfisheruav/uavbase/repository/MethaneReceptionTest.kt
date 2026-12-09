package com.kingfisheruav.uavbase.repository

import com.kingfisheruav.uavbase.models.dto.Ch4PayloadJsonDTO
import org.junit.Assert.*
import org.junit.Test

class MethaneReceptionTest {
    @Test fun startupRetryDoesNotMoveFirstPacketDeadline() {
        val port = MethaneReception(100)
        assertFalse(port.takeRecoveryAttempt(6099, true))
        assertTrue(port.takeRecoveryAttempt(6100, true))
        assertFalse(port.takeRecoveryAttempt(6101, true))
        assertTrue(port.takeRecoveryAttempt(14100, true))
        assertFalse(port.takeRecoveryAttempt(30100, true))
        assertEquals(MethanePhase.CHECK_LINK, port.health(30100).phase)
        assertFalse(port.receivedBoth)
    }

    @Test fun controlPacketsKeepTransportAliveWithoutClaimingAValidSample() {
        val port = MethaneReception(0)
        for (now in 0L..35000L step 1000) {
            port.raw(now, 20)
            assertFalse(port.takeRecoveryAttempt(now, true))
        }
        assertEquals(MethanePhase.WAITING_FRAME, port.health(35000).phase)
        assertEquals(0L, port.validFrames)
        assertEquals(720L, port.rawBytes)
    }

    @Test fun independentlyArrivingChannelsAndStaleSamples() {
        val port = MethaneReception(0)
        port.sample(15, methane = true, light = false)
        assertEquals(MethanePhase.WAITING_LIGHT, port.health(15).phase)
        port.sample(1500, methane = false, light = true)
        assertTrue(port.receivedBoth)
        assertEquals(MethanePhase.LIVE, port.health(1500).phase)
        assertEquals(MethanePhase.WAITING_METHANE, port.health(5015).phase)
        assertEquals(MethaneHealth(MethanePhase.STALE, 5), port.health(6500))
    }

    @Test fun firstArrivalTimesAreIndependentOfDisplayFreshness() {
        val port = MethaneReception(0)
        port.sample(50, methane = true, light = false)
        port.sample(9000, methane = false, light = true)
        assertTrue(port.receivedBoth)
        assertEquals(50L, port.firstMethane)
        assertEquals(9000L, port.firstLight)
        assertEquals(MethanePhase.WAITING_METHANE, port.health(9000).phase)
    }

    @Test fun alternatingFramesKeepOnlyFreshReadingsAndDoNotSynthesizePairedRecords() {
        val gas = Ch4PayloadJsonDTO(ch4 = mutableListOf(0.0), cleanCh4 = mutableListOf(0.0))
        val light = Ch4PayloadJsonDTO(cd = mutableListOf(7), cleanCd = mutableListOf(7))
        val first = MethaneLiveFrame(1, null).next(gas, MethanePhase.WAITING_LIGHT)
        val both = first.next(light, MethanePhase.LIVE)
        assertEquals(0.0, both.concentration)
        assertEquals(7, both.light)
        assertTrue(both.record!!.ch4.isEmpty())
        assertNull(both.next(light, MethanePhase.WAITING_METHANE).concentration)
        assertNull(MethaneLiveFrame(2, null).next(light, MethanePhase.WAITING_METHANE).concentration)
    }

    @Test fun retryBudgetReplenishesOnlyAfterSustainedReception() {
        val port = MethaneReception(0)
        assertTrue(port.takeRecoveryAttempt(6000, true))
        assertTrue(port.takeRecoveryAttempt(14000, true))
        for (now in 15000L..74000L step 1000) {
            port.raw(now, 50)
            port.sample(now, true, true)
        }
        assertEquals(2, port.recoveryAttempts)
        port.raw(75000, 50)
        port.sample(75000, true, true)
        assertTrue(port.takeRecoveryAttempt(83000, true))
    }

    @Test fun rebindReplayIsSuppressedButEqualReadingsInNewPacketsAreAccepted() {
        val port = MethaneReception(0)
        assertTrue(port.acceptFrame("v1", "7", "same", 500))
        assertFalse(port.acceptFrame("v1", "7", "same", 700))
        assertTrue(port.acceptFrame("v1", "8", "same", 800))
        assertTrue(port.acceptFrame("v2", "7", "same", 900))
    }

    @Test fun fragmentsCannotCrossPortOrSubscriptionBoundaries() {
        val frames = mutableListOf<String>()
        val old = MethaneFrameBuffer()
        old.append("{\"ch4\":[", frames::add)
        val current = MethaneFrameBuffer()
        current.append("0]}", frames::add)
        assertTrue(frames.isEmpty())
        current.append("{\"ch4\":[0],", frames::add)
        current.append("\"cd\":[0]}{\"ch4\":[1]}", frames::add)
        assertEquals(listOf("{\"ch4\":[0],\"cd\":[0]}", "{\"ch4\":[1]}"), frames)
    }
}
