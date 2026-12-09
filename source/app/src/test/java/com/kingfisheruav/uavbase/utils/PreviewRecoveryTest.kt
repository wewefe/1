package com.kingfisheruav.uavbase.utils

import org.junit.Assert.*
import org.junit.Test

class PreviewRecoveryTest {
    @Test fun missingAndDisabledDebounceIndependentlyOfPacketTimeout() {
        for ((cause, action) in listOf(VideoProblem.MISSING_SOURCE to PreviewAction.REFRESH,
            VideoProblem.STREAM_DISABLED to PreviewAction.ENABLE)) {
            val state = PreviewRecovery(1000)
            assertNull(state.observe(2499, 0, cause))
            assertEquals(cause, state.observe(2500, 0, cause))
            assertEquals(action, state.action())
        }
    }

    @Test fun freshPacketsLeadToKeyFrameThenSurfaceRebind() {
        val state = PreviewRecovery(1000)
        assertNull(state.observe(5999, 5700, null))
        assertEquals(VideoProblem.NO_FRAMES, state.observe(6000, 5900, null))
        assertEquals(PreviewAction.KEY_FRAME, state.action())
        state.acted(6000, false, PreviewAction.KEY_FRAME)
        assertFalse(state.ready(8999, false))
        assertTrue(state.ready(9000, false))
        assertEquals(PreviewAction.REBIND, state.action())
    }

    @Test fun oldSessionAndStalePacketsLeadToPublicSubscriptionFirst() {
        val state = PreviewRecovery(1000)
        assertEquals(VideoProblem.NO_PACKETS, state.observe(6000, 999, null))
        assertEquals(VideoProblem.NO_PACKETS, state.observe(6300, 1300, null))
        assertEquals(PreviewAction.RESUBSCRIBE, state.action())
        assertFalse(state.triedPublicSubscription())
        state.acted(6300, false, PreviewAction.RESUBSCRIBE)
        assertTrue(state.triedPublicSubscription())
        assertEquals(VideoProblem.NO_FRAMES, state.observe(6800, 6700, null))
        assertFalse(state.triedPublicSubscription())
        assertEquals(PreviewAction.KEY_FRAME, state.action())
    }

    @Test fun manualRetriesWorkBeyondTheAutoBudgetAndShareItsCooldown() {
        val state = PreviewRecovery(0)
        state.observe(5000, 0, null)
        state.acted(5000, false, PreviewAction.RESUBSCRIBE)
        state.acted(8000, false, PreviewAction.RESUBSCRIBE)
        assertFalse(state.ready(11000, false))
        assertTrue(state.ready(11000, true))
        state.acted(11000, true, PreviewAction.RESUBSCRIBE)
        assertFalse(state.ready(11001, true))
        assertEquals(2, state.attempts)
        assertFalse(state.needsOperator(14999))
        assertTrue(state.needsOperator(15000))
        assertTrue(state.ready(15000, true))
    }

    @Test fun noAutomaticActionAfterDeadlineEvenWithSpareBudget() {
        val state = PreviewRecovery(0)
        state.observe(5000, 0, null)
        assertTrue(state.ready(14999, false))
        assertFalse(state.ready(15000, false))
        assertTrue(state.ready(15000, true))
    }

    @Test fun surfaceRecreationRestartsObservationWithoutRefillingBudget() {
        val state = PreviewRecovery(0)
        state.observe(5000, 0, null)
        state.acted(5000, false, PreviewAction.RESUBSCRIBE)
        state.newWindow(5100)
        state.observe(8100, 5000, null)
        assertFalse(state.ready(8100, true))
        assertEquals(VideoProblem.NO_PACKETS, state.observe(10100, 5000, null))
        assertTrue(state.ready(10100, false))
        assertEquals(1, state.attempts)
        assertEquals(0L, state.incidentAt)
    }

    @Test fun threeFramesClearFaultButOnlySixtySecondsOfContinuousFramesRefillBudget() {
        val state = PreviewRecovery(0)
        state.observe(5000, 0, null)
        state.acted(5000, false, PreviewAction.RESUBSCRIBE)
        state.frame(6000)
        state.frame(8000)
        state.frame(8100)
        assertNotNull(state.problem)
        assertFalse(state.ready(8150, false))
        state.frame(8200)
        assertNull(state.problem)
        assertEquals(1, state.attempts)
        for (time in 8300L..67900L step 100) {
            state.frame(time)
            // Camera callbacks may report it disabled while actual frames are still rendering.
            assertNull(state.observe(time, 0, VideoProblem.STREAM_DISABLED))
        }
        assertEquals(1, state.attempts)
        state.frame(68000)
        assertEquals(0, state.attempts)
    }

    @Test fun rediscoveryAfterLongOutageStartsOneNewObservationWindow() {
        val state = PreviewRecovery(0)
        state.observe(1500, 0, VideoProblem.MISSING_SOURCE)
        state.acted(1500, false, PreviewAction.REFRESH)
        assertFalse(state.ready(4500, false))
        assertTrue(state.ready(4500, true))
        assertTrue(state.needsOperator(30000))
        assertNull(state.observe(30000, 0, VideoProblem.STREAM_DISABLED))
        assertEquals(VideoProblem.STREAM_DISABLED, state.observe(31500, 0, VideoProblem.STREAM_DISABLED))
        assertEquals(30000L, state.incidentAt)
        assertTrue(state.ready(31500, false))
        state.acted(31500, false, PreviewAction.ENABLE)
        state.observe(32000, 0, VideoProblem.STREAM_DISABLED)
        assertEquals(1, state.attempts)
        assertFalse(state.ready(32000, false))
    }

    @Test fun channelBudgetsAreSeparateAndSdkKeyFrameThrottleIsShared() {
        val first = PreviewRecovery(0)
        val second = PreviewRecovery(0)
        val sdk = KeyFrameLimiter()
        first.observe(5000, 5000, null)
        second.observe(5000, 4999, null)
        assertTrue(sdk.acquire(5000))
        first.acted(5000, false, PreviewAction.KEY_FRAME)
        assertFalse(sdk.acquire(7999))
        assertTrue(sdk.acquire(8000))
        assertEquals(0, second.attempts)
        assertEquals(PreviewAction.KEY_FRAME, second.action())
    }
}
