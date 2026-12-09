package com.kingfisheruav.uavbase.repository

import com.kingfisheruav.uavbase.models.dto.Ch4PayloadJsonDTO
import com.kingfisheruav.uavbase.models.dto.MethaneAdjustRuleDTO
import org.junit.Assert.*
import org.junit.Test

class AlarmPhotoPolicyTest {
    private val initialization = AlarmSnapshotInitialization<Int>().apply { bind(1) }
    private val session = initialization.connection.value!!
    private val photos = initialization.photos.apply {
        setThreshold(200)
        readSwitch(session.generation, 1)
    }

    private fun packet(vararg values: Double, order: Int = 1) = Ch4PayloadJsonDTO(
        base = "device-v1,$order", ch4 = values.toMutableList(), cd = MutableList(values.size) { 10 }
    ).initialize()
    private fun equal(order: Int = 1) = packet(200.0, 200.0, 200.0, order = order)

    @Test fun exactlyThreeInclusiveSamplesCanShootEvenWhenSharedFilterZerosThem() {
        val p = equal()
        MethaneAdjustRuleDTO(validRangeLeft = 200).cleanSamples(p)
        assertEquals(listOf(0.0, 0.0, 0.0), p.cleanCh4)
        assertNotNull(photos.candidate(p))
        assertNotNull(photos.candidate(packet(199.9, 201.0, 200.0, 202.0)))
        assertNull(photos.candidate(packet(199.999, 199.999, 199.999)))
        assertNull(photos.candidate(packet(200.0, 200.0, 199.999)))
    }

    @Test fun malformedMeasurementsAndReplayCannotAuthorizeShutter() {
        assertNull(photos.candidate(packet(Double.NaN, 210.0, Double.POSITIVE_INFINITY)))
        assertNull(photos.candidate(equal().apply { cd.removeAt(0) }))
        assertNull(photos.candidate(equal().apply { err = 1 }))
        assertNull(photos.candidate(equal().apply { rt = 1 }))
        assertNull(photos.candidate(equal().apply { baseList.clear() }))
        assertNull(photos.candidate(equal().apply { cd[1] = -1 }))
    }

    @Test fun manualSwitchHasImmediatePriorityAndUsesFreshReadback() {
        val waiting = photos.candidate(equal())!!
        assertTrue(photos.reserve(waiting))
        photos.requestSwitch(session.generation, 0)
        photos.readSwitch(session.generation, 1)
        assertNull(photos.candidate(equal(2)))
        assertFalse(photos.submit(waiting) { fail("shutter after off") })
        photos.readSwitch(session.generation, 0)
        photos.requestSwitch(session.generation, 1)
        assertNull(photos.candidate(equal(2)))
        photos.readSwitch(session.generation, 1)
        assertFalse(photos.submit(waiting) { fail("replayed pre-enable packet") })
        assertNotNull(photos.candidate(equal(2)))
    }

    @Test fun delayedModeSwitchRejectsThresholdChangesAndReconnects() {
        val original = photos.candidate(equal())!!
        assertTrue(photos.reserve(original))
        photos.setThreshold(300)
        photos.setThreshold(200)
        assertFalse(photos.submit(original) { fail("old threshold revision") })
        initialization.disconnect(1)
        initialization.bind(1)
        photos.readSwitch(session.generation, 1)
        assertNull(photos.candidate(equal()))
        photos.readSwitch(initialization.connection.value!!.generation, 1)
        assertNotNull(photos.candidate(equal()))
        assertFalse(photos.submit(original) { fail("old connection") })
    }

    @Test fun repeatedScanStartsDoNotChangePhotoAndDuplicatePacketsShootOnce() {
        repeat(2) { initialization.explicitCommand(1); initialization.bind(1) }
        val first = photos.candidate(equal())!!
        val second = photos.candidate(equal(2))!!
        assertTrue(photos.reserve(first))
        assertFalse(photos.reserve(second))
        var shutters = 0
        assertTrue(photos.submit(first) { shutters++ })
        assertFalse(photos.submit(first) { fail("duplicate mode completion") })
        photos.finish(first)
        assertFalse(photos.reserve(photos.candidate(equal())!!))
        assertTrue(photos.reserve(second))
        assertFalse(photos.finish(first))
        assertTrue(photos.submit(second) { shutters++ })
        assertEquals(2, shutters)
    }

    @Test fun onlyConfirmedSwitchForCurrentSessionCanArm() {
        val first = photos.requestSwitch(session.generation, 0)
        photos.requestSwitch(session.generation, 1)
        photos.switchFailed(first)
        photos.readSwitch(session.generation, 0)
        assertNull(photos.candidate(equal()))
        photos.readSwitch(session.generation, 1)
        assertNotNull(photos.candidate(equal()))
        photos.readSwitch(session.generation, null)
        assertNull(photos.candidate(equal()))
    }

    @Test fun usesHigherValidLimitAndSuspendsWithoutEitherLimit() {
        assertEquals(200, AlarmPhotoPolicy.effectiveThreshold(100, 200))
        assertEquals(300, AlarmPhotoPolicy.effectiveThreshold(300, 200))
        assertEquals(100, AlarmPhotoPolicy.effectiveThreshold(100, null))
        assertEquals(200, AlarmPhotoPolicy.effectiveThreshold(null, 200))
        assertNull(AlarmPhotoPolicy.effectiveThreshold(-1, null))
        photos.setThreshold(null)
        assertNull(photos.candidate(equal()))
    }

    @Test fun cameraPayloadDefaultWaitsForCurrentFilterAndStillYieldsToScan() {
        var writes = 0
        fun observe() = initialization.observe(session, false, 0, requireSentFilter = true) { writes++ }
        val stale = photos.filterFor(session.generation)!!
        photos.setThreshold(300)
        photos.setThreshold(200)
        photos.filterSent(stale)
        observe()
        assertEquals(0, writes)
        photos.filterSent(photos.filterFor(session.generation)!!)
        observe()
        observe()
        assertEquals(1, writes)
        initialization.disconnect(1)
        initialization.bind(1)
        val next = initialization.connection.value!!
        photos.filterSent(stale)
        assertNull(photos.sentFilter.value)
        initialization.explicitCommand(1)
        photos.filterSent(photos.filterFor(next.generation)!!)
        initialization.observe(next, false, 0, requireSentFilter = true) { writes++ }
        assertEquals(1, writes)
    }

    @Test fun manualCameraEnableWaitsForDeliveryAndANewerOffCancelsIt() {
        var writes = 0
        val filter = photos.filterFor(session.generation)!!
        val enable = photos.requestSwitch(session.generation, 1)!!
        photos.enableAfterFilter(enable) { writes++ }
        assertEquals(0, writes)
        photos.requestSwitch(session.generation, 0)
        photos.filterSent(filter)
        assertEquals(0, writes)

        photos.setThreshold(null)
        val nextEnable = photos.requestSwitch(session.generation, 1)!!
        photos.enableAfterFilter(nextEnable) { writes++ }
        photos.setThreshold(100)
        photos.filterSent(filter)
        assertEquals(0, writes)
        val current = photos.filterFor(session.generation)!!
        repeat(2) { photos.filterSent(current) }
        assertEquals(1, writes)
    }
}
