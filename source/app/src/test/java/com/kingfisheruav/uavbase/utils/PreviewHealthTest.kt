package com.kingfisheruav.uavbase.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PreviewHealthTest {
    @Test fun firstPacketAndFirstFrameHaveSeparateDeadlines() {
        val health = PreviewHealth(10_000)
        assertNull(health.fault(14_999, 0))
        assertEquals(PreviewFault.NO_PACKETS, health.fault(15_000, 9_999))
        assertEquals(PreviewFault.NO_FRAMES, health.fault(15_000, 14_990))
        health.frame(15_010)
        assertNull(health.fault(20_009, 19_000))
        assertEquals(PreviewFault.NO_PACKETS, health.fault(20_010, 15_000))
    }

    @Test fun isolatedFramesDoNotRestoreTheRetryBudget() {
        val health = PreviewHealth(1000)
        health.retry(6000)
        assertNull(health.fault(10_999, 0))
        health.retry(11_000)
        health.frame(12_000)
        health.frame(16_000)
        assertEquals(2, health.attempts)
        health.frame(16_040)
        health.frame(16_080)
        assertEquals(0, health.attempts)
    }
}
