package com.kingfisheruav.uavbase.utils

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PrimaryPreviewRecoveryTest {
    @Test
    fun sustainedConflictRetriesTwiceAndAllowsAnotherRecoveryAfterTheStreamReturns() = runTest {
        val states = MutableStateFlow(true to 0)
        val waiting = mutableListOf<Boolean>()
        var requests = 0
        val monitor = launch {
            monitorPrimaryPreview(states.map { it.first }, { waiting.add(it) }) { requests++ }
        }
        advanceTimeBy(2_000)
        assertEquals(1, requests)
        states.value = true to 1 // SDK update for a different camera
        advanceTimeBy(30_000)
        assertEquals(2, requests)
        assertEquals(listOf(true), waiting)
        states.value = false to 1
        runCurrent()
        assertEquals(listOf(true, false), waiting)
        states.value = true to 1
        advanceTimeBy(2_000)
        assertEquals(3, requests)
        monitor.cancelAndJoin()
        advanceTimeBy(5_000)
        assertEquals(3, requests)
        assertEquals(listOf(true, false, true, false), waiting)
    }

    @Test
    fun transientDisableMissingStatusAndAssistOffNeverRequestVideo() = runTest {
        val disabled = MutableStateFlow(true)
        var requests = 0
        val monitor = launch {
            monitorPrimaryPreview(disabled, { error("unexpected status") }) { requests++ }
        }
        advanceTimeBy(1_000)
        disabled.value = false
        advanceTimeBy(5_000)
        assertEquals(0, requests)
        monitor.cancelAndJoin()
    }

    @Test
    fun recoveryRequiresAnExplicitlyDisabledPrimaryAndEnabledAssist() {
        for (primary in listOf(true, false, null)) {
            for (assist in listOf(true, false, null)) {
                assertEquals(primary == false && assist == true, primaryStreamBlocked(primary, assist))
            }
        }
    }

    @Test
    fun discoveredM400PayloadCanBeMissingFromTheEnabledMapWhileFpvIsLive() {
        for (primary in listOf(null, false)) {
            assertEquals(true, primaryStreamBlocked(primary, null, fpvEnabled = true, hasM400Payload = true))
            assertEquals(false, primaryStreamBlocked(primary, null, fpvEnabled = true, hasM400Payload = false))
            assertEquals(false, primaryStreamBlocked(primary, null, fpvEnabled = false, hasM400Payload = true))
        }
        assertEquals(false, primaryStreamBlocked(true, null, fpvEnabled = true, hasM400Payload = true))
    }
}
