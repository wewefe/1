package com.kingfisheruav.uavbase.repository

import com.kingfisheruav.uavbase.utils.AppLog
import com.kingfisheruav.uavbase.utils.LogUtil
import com.kingfisheruav.uavbase.models.dto.Ch4PayloadJsonDTO
import dji.v5.manager.aircraft.payload.listener.PayloadBasicInfoListener
import dji.v5.manager.aircraft.payload.listener.PayloadDataListener
import dji.v5.manager.interfaces.IPayloadManager
import io.mockk.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MethaneSubscriptionsTest {
    @Before fun mockAndroidLogs() {
        mockkStatic(android.util.Log::class)
        every { android.util.Log.d(any(), any()) } returns 0
        mockkObject(AppLog, LogUtil)
        every { AppLog.i(any(), any()) } just Runs
        every { LogUtil.recordLog(any()) } just Runs
    }

    @After fun releaseMocks() {
        unmockkObject(AppLog, LogUtil)
        unmockkStatic(android.util.Log::class)
    }

    @Test fun localRetryDropsQueuedOldDataAndPreservesTheSecondPort() = runTest {
        val target = mockk<IPayloadManager>(relaxed = true)
        val second = mockk<IPayloadManager>(relaxed = true)
        val data = mutableListOf<PayloadDataListener>()
        val info = mutableListOf<PayloadBasicInfoListener>()
        every { target.addPayloadDataListener(capture(data)) } just Runs
        every { target.addPayloadBasicInfoListener(capture(info)) } just Runs
        var connected = true
        var elapsedMs = 9000L
        val received = mutableListOf<Byte>()
        val subscriptions = MethaneSubscriptions(this, StandardTestDispatcher(testScheduler), 1,
            { connected }, { _, _, _ -> }, { _, bytes -> received.add(bytes.single()) },
            { mapOf(1 to target, 2 to second) },
            { elapsedMs })
        subscriptions.discover()
        subscriptions.discover()
        val first = subscriptions[1]!!
        first.online = true
        data.single().onDataFromPayloadUpdate(byteArrayOf(1))
        subscriptions.rebind(first, legacy = false)
        verify(exactly = 1) { target.removePayloadDataListener(data.first()) }
        verify(exactly = 1) { target.removePayloadBasicInfoListener(info.first()) }
        verify(exactly = 0) { second.removePayloadBasicInfoListener(any()) }
        verify(exactly = 1) { second.addPayloadDataListener(any()) }
        assertSame(first.reception, subscriptions[1]!!.reception)
        assertTrue(subscriptions[1]!!.online)
        data.last().onDataFromPayloadUpdate(byteArrayOf(2))
        elapsedMs += 500
        runCurrent()
        assertEquals(9000L, subscriptions[1]!!.receivedAt)
        assertEquals(listOf(2.toByte()), received)
        connected = false
        data.last().onDataFromPayloadUpdate(byteArrayOf(3))
        runCurrent()
        assertEquals(1, received.size)
        subscriptions.close()
        verify(exactly = 0) { target.clearAllPayloadBasicInfoListener() }
    }

    @Test fun backToBackMountChangesResetLocationIdentityOnTheSamePort() = runTest {
        val manager = mockk<IPayloadManager>(relaxed = true)
        val subscriptions = MethaneSubscriptions(this, StandardTestDispatcher(testScheduler), 1,
            { true }, { _, _, _ -> }, { _, _ -> }, { mapOf(1 to manager) }, { 0L })
        subscriptions.discover()
        val port = subscriptions[1]!!
        val model = "model" to "fw"
        port.updatePositionIdentity(model, "a")
        val first = port.positionBinding
        port.updatePositionIdentity(model, "a")
        assertEquals(first, port.positionBinding)
        port.updatePositionIdentity(null, null)
        assertNull(port.positionModel)
        port.updatePositionIdentity(model, "a")
        assertEquals(first + 2, port.positionBinding)
        port.updatePositionIdentity(model, "b")
        assertEquals(first + 3, port.positionBinding)
        assertEquals(model, port.positionModel)
        subscriptions.close()
    }

    @Test fun partialRegistrationRollsBackAndReplacementUsesItsOwnManager() = runTest {
        val old = mockk<IPayloadManager>(relaxed = true)
        val next = mockk<IPayloadManager>(relaxed = true)
        val info = slot<PayloadBasicInfoListener>()
        every { old.addPayloadBasicInfoListener(capture(info)) } just Runs
        every { old.addPayloadDataListener(any()) } throws IllegalStateException("unavailable")
        var current = old
        val subscriptions = MethaneSubscriptions(this, StandardTestDispatcher(testScheduler), 1,
            { true }, { _, _, _ -> }, { _, _ -> },
            { mapOf(1 to current) }, { 0 })
        subscriptions.discover()
        assertNull(subscriptions[1])
        verify(exactly = 1) { old.removePayloadBasicInfoListener(info.captured) }
        current = next
        subscriptions.discover()
        assertSame(next, subscriptions[1]!!.manager)
        subscriptions.close()
        verify(exactly = 1) { next.removePayloadDataListener(any()) }
    }

    @Test fun failedRebindRetainsTheOriginalRetryBudgetAndOnlineObservation() = runTest {
        val manager = mockk<IPayloadManager>(relaxed = true)
        val subscriptions = MethaneSubscriptions(this, StandardTestDispatcher(testScheduler), 1,
            { true }, { _, _, _ -> }, { _, _ -> }, { mapOf(1 to manager) }, { 0L })
        subscriptions.discover()
        val original = subscriptions[1]!!
        original.online = true
        assertTrue(original.reception.takeRecoveryAttempt(6000, true))
        every { manager.addPayloadDataListener(any()) } throws IllegalStateException("registration failed")
        subscriptions.rebind(original, legacy = false)
        assertNull(subscriptions[1])
        every { manager.addPayloadDataListener(any()) } just Runs
        subscriptions.discover()
        val restored = subscriptions[1]!!
        assertSame(original.reception, restored.reception)
        assertEquals(1, restored.reception.recoveryAttempts)
        assertTrue(restored.online)
        subscriptions.close()
    }

    @Test fun missingScanReadbackStaysUnknownWithoutChangingTheSerializedPacketDefault() {
        val missing = requireNotNull(Ch4PayloadJsonDTO.parseFromJson("""{"base":"v1,7","ch4":[0],"cd":[0]}"""))
        assertNull(missing.copy().reportedScan)
        assertEquals(0, missing.sw)
        assertFalse(missing.formatToJson().contains("reportedScan"))
        for (state in listOf(0, 1, 3)) {
            val sample = Ch4PayloadJsonDTO.parseFromJson("""{"base":"v1,7","ch4":[0],"cd":[0],"sw":$state}""")
            assertEquals(state.takeIf { it in 0..1 }, requireNotNull(sample).copy().reportedScan)
        }
    }

    @Test fun displayAcceptsSingleChannelWhileHistoryRequiresPairs() {
        every { AppLog.d(any(), any()) } just Runs
        val partial = """{"base":"v1,7","ch4":[0.0],"cd":[]}"""
        assertNull(Ch4PayloadJsonDTO.parseFromJson(partial))
        val display = requireNotNull(Ch4PayloadJsonDTO.parseFromJson(partial, allowSingleChannel = true))
        assertEquals(listOf(0.0), display.ch4)
        assertTrue(display.cd.isEmpty())
        val unequal = """{"base":"v1,8","ch4":[0.0,1.0],"cd":[7]}"""
        assertNull(Ch4PayloadJsonDTO.parseFromJson(unequal, allowSingleChannel = true))
    }

    @Test fun silentManagerCanUseLiveKeyWithoutMixingOrReplayingPackets() = runTest {
        val manager = mockk<IPayloadManager>(relaxed = true)
        val data = mutableListOf<PayloadDataListener>()
        every { manager.addPayloadDataListener(capture(data)) } just Runs
        val received = mutableListOf<Byte>()
        val subscriptions = MethaneSubscriptions(this, StandardTestDispatcher(testScheduler), 1,
            { true }, { _, _, _ -> }, { _, bytes -> received.add(bytes.single()) },
            { mapOf(1 to manager) }, { testScheduler.currentTime })
        subscriptions.discover()
        val keys = mutableListOf<PayloadDataListener>()
        var cancelled = 0
        fun attach() = subscriptions.observeSilentPorts(1, { _, key -> keys.add(key) }, { cancelled++ })
        attach()
        attach()
        keys.single().onDataFromPayloadUpdate(byteArrayOf(1))
        data.single().onDataFromPayloadUpdate(byteArrayOf(1))
        runCurrent()
        assertEquals(listOf(1.toByte()), received)
        subscriptions.rebind(subscriptions[1]!!, legacy = false)
        attach()
        assertEquals(1, cancelled)
        keys.first().onDataFromPayloadUpdate(byteArrayOf(9))
        data.last().onDataFromPayloadUpdate(byteArrayOf(2))
        keys.last().onDataFromPayloadUpdate(byteArrayOf(2))
        runCurrent()
        assertEquals(listOf(1.toByte(), 2.toByte()), received)
        subscriptions.close()
        keys.last().onDataFromPayloadUpdate(byteArrayOf(3))
        runCurrent()
        assertEquals(2, received.size)
        assertEquals(2, cancelled)
    }
}
