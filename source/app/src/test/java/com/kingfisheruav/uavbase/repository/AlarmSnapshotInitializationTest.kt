package com.kingfisheruav.uavbase.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

class AlarmSnapshotInitializationTest {
    private val init = AlarmSnapshotInitialization<Int>()
    private val writes = AtomicInteger()

    private fun bind(port: Int = 1): AlarmSnapshotInitialization.Connection<Int> {
        init.bind(port)
        return requireNotNull(init.connection.value)
    }

    private fun read(session: AlarmSnapshotInitialization.Connection<Int>, photo: Int?, scanning: Boolean = false) {
        init.observe(session, scanning, photo) { writes.incrementAndGet() }
    }

    @Test
    fun repeatedIdentificationAndScanningPreserveBothInitialStates() {
        for (initial in 0..1) {
            init.clear()
            writes.set(0)
            val session = bind()
            read(session, null)
            read(session, -1)
            read(session, initial)
            repeat(10) {
                assertEquals(session, bind())
                read(session, 0, scanning = true)
                read(session, 0)
            }
            assertEquals(1 - initial, writes.get())
        }
    }

    @Test
    fun userCommandOrActiveScanConsumesPendingDefault() {
        init.explicitCommand(1)
        read(bind(), 0)
        init.clear()
        val first = bind()
        init.explicitCommand(1)
        read(first, 0)
        init.disconnect(1)
        val next = bind()
        read(next, null, scanning = true)
        read(next, 0)
        assertEquals(0, writes.get())
    }

    @Test
    fun onlyCurrentPortAndGenerationCanInitialize() {
        val old = bind()
        init.disconnect(1)
        val next = bind()
        assertNotEquals(old, next)
        init.explicitCommand(2)
        init.explicitObservation(old)
        read(old, 0)
        assertEquals(0, writes.get())
        read(next, 0)
        read(bind(2), 0)
        assertEquals(1, writes.get())
    }

    @Test
    fun activeScanOrEnabledPhotoInEarlySnapshotWinsOverDelayedZero() {
        val session = bind()
        init.explicitObservation(session)
        read(session, 0)
        assertEquals(0, writes.get())
    }

    @Test
    fun concurrentSnapshotsCanSubmitOnlyOneRequestEvenWithoutSuccessCallback() {
        val session = bind()
        val gate = CountDownLatch(1)
        val workers = List(12) { thread { gate.await(); read(session, 0) } }
        gate.countDown()
        workers.forEach { it.join() }
        assertEquals(1, writes.get())
    }

    @Test
    fun scanStartStopAndManualPhotoChangesPreserveLastConfirmedValue() {
        val session = bind()
        var photo = 1
        fun snapshot(scanning: Boolean) = init.observe(session, scanning, photo) {
            writes.incrementAndGet()
            photo = 1
        }
        snapshot(false)
        for (initial in 0..1) {
            init.explicitCommand(1)
            photo = initial
            repeat(10) {
                init.explicitCommand(1)
                snapshot(true)
                snapshot(false)
                assertEquals(initial, photo)
            }
        }
        for (requested in listOf(0, 1, 0)) {
            init.explicitCommand(1)
            photo = requested
            snapshot(true)
            assertEquals(requested, photo)
        }
        assertEquals(0, writes.get())
    }
}
