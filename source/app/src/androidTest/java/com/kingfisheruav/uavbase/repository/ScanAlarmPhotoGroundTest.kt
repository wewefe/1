package com.kingfisheruav.uavbase.repository

import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.kingfisheruav.uavbase.MainActivity
import dji.sdk.keyvalue.key.FlightControllerKey
import dji.sdk.keyvalue.key.KeyTools
import dji.sdk.keyvalue.value.payload.WidgetType
import dji.v5.common.callback.CommonCallbacks
import dji.v5.common.error.IDJIError
import dji.v5.manager.KeyManager
import dji.v5.manager.aircraft.payload.PayloadCenter
import dji.v5.manager.aircraft.payload.PayloadIndexType
import dji.v5.manager.aircraft.payload.listener.PayloadWidgetInfoListener
import dji.v5.manager.aircraft.payload.widget.PayloadWidget
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/** Opt-in ground fixture for the BL-CH4 400 on PORT_1. Uses the same commands as the project UI. */
class ScanAlarmPhotoGroundTest {
    private data class Reading(val scan: PayloadWidget, val photo: PayloadWidget, val scanning: Int, val takingPhotos: Int, val sequence: Long)

    @Test
    fun preservePhotoSwitchThroughScanCycles() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(args.getString("ch4GroundFixture") == "BL-CH4-400")
        val rounds = (args.getString("rounds") ?: "3").toInt().also { require(it in 1..10) }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File(context.cacheDir, "scan-photo-ground-${android.os.Process.myPid()}.tsv")
        fun trace(text: String) = synchronized(file) {
            file.appendText("${System.currentTimeMillis()}\t${SystemClock.elapsedRealtime()}\t$text\n")
        }
        fun grounded() = KeyManager.getInstance().getValue(KeyTools.createKey(FlightControllerKey.KeyIsFlying)) == false
        val port = PayloadIndexType.PORT_1
        trace("Starting ground session")
        ActivityScenario.launch(MainActivity::class.java).use { activity ->
            val deadline = SystemClock.elapsedRealtime() + 120_000
            while (!grounded() && SystemClock.elapsedRealtime() < deadline) SystemClock.sleep(250)
            check(grounded()) { "Ground confirmation unavailable" }
            val manager = requireNotNull(PayloadCenter.getInstance().payloadManager[port])
            val last = AtomicReference<Reading?>()
            val sequence = AtomicLong()
            var lastReported = ""
            val listener = PayloadWidgetInfoListener { info ->
                val config = info.configInterfaceWidgetList.orEmpty()
                val scan = info.mainInterfaceWidgetList.orEmpty().singleOrNull { it.widgetName == "启动" && it.widgetType == WidgetType.SWITCH }
                val photo = config.singleOrNull { it.widgetName == "开启告警拍照" && it.widgetType == WidgetType.SWITCH }
                // This fixture reports a configured, positive rotation angle. A definitions-only list has zeros.
                val ready = config.any { it.widgetName == "转动角度" && it.widgetValue > 0 }
                synchronized(last) {
                    val number = sequence.incrementAndGet()
                    val reading = if (ready && scan != null && photo != null) Reading(scan, photo, scan.widgetValue, photo.widgetValue, number) else null
                    val report = "scan=${scan?.widgetValue} photo=${photo?.widgetValue} complete=$ready"
                    if (lastReported != report) {
                        trace("SDK $report")
                        lastReported = report
                    }
                    last.set(reading)
                }
            }
            fun pull() = manager.pullWidgetInfoFromPayload(object : CommonCallbacks.CompletionCallback {
                override fun onSuccess() = trace("PULL success")
                override fun onFailure(error: IDJIError) = trace("PULL failure ${error.errorCode()}")
            })
            fun awaitState(scanning: Int? = null, photo: Int? = null, timeout: Long = 24_000, after: Long = -1): Reading {
                val start = SystemClock.elapsedRealtime()
                var nextPull = start + 2_500
                var stableSince = 0L
                var previous: Pair<Int, Int>? = null
                while (SystemClock.elapsedRealtime() - start < timeout) {
                    val now = SystemClock.elapsedRealtime()
                    val r = last.get()
                    val values = r?.let { it.scanning to it.takingPhotos }
                    if (previous != values) stableSince = now
                    previous = values
                    if (r != null && r.sequence > after && (scanning == null || r.scanning == scanning) &&
                        (photo == null || r.takingPhotos == photo) && now - stableSince >= 400) return r
                    if (now >= nextPull) {
                        pull()
                        nextPull = now + 8_000
                    }
                    SystemClock.sleep(100)
                }
                error("No confirmed scan=$scanning photo=$photo, last=$lastReported")
            }
            fun send(r: Reading, photo: Boolean, value: Int) {
                check(grounded()) { "Aircraft ground state changed" }
                activity.onActivity {
                    it.payloadInfoVm.setPsdkCurrentType(port)
                    trace("COMMAND ${if (photo) "photo" else "scan"}=$value")
                    if (photo) it.payloadInfoVm.setPayloadWidgetValue(r.photo, value)
                    else it.payloadInfoVm.payloadButtonClick(r.scan, value == 1)
                }
            }
            manager.addPayloadWidgetInfoListener(listener)
            trace("Ground confirmed and PORT_1 listener registered")
            var initial: Reading? = null
            try {
                pull()
                val first = awaitState(timeout = 120_000)
                check(first.scanning == 0) { "Stop the active scan before running the fixture" }
                initial = first
                trace("BASELINE scan=${first.scanning} photo=${first.takingPhotos}")
                for (photo in 0..1) {
                    val idle = awaitState(0)
                    if (idle.takingPhotos != photo) send(idle, true, photo)
                    awaitState(0, photo)
                    repeat(rounds) { round ->
                        trace("START round=${round + 1} photo=$photo")
                        send(awaitState(0, photo), false, 1)
                        awaitState(1, photo)
                        val start = SystemClock.elapsedRealtime()
                        SystemClock.sleep(15_000)
                        val beforePull = sequence.get()
                        pull()
                        val running = awaitState(1, photo, after = beforePull)
                        trace("HELD round=${round + 1} scan=1 photo=$photo ms=${SystemClock.elapsedRealtime() - start}")
                        send(running, false, 0)
                        awaitState(0, photo)
                        trace("PASS round=${round + 1} scan=0 photo=$photo")
                    }
                }
                send(awaitState(0, 1), false, 1)
                for (v in listOf(0, 1, 0)) {
                    send(awaitState(1), true, v)
                    awaitState(1, v)
                    trace("MANUAL scan=1 photo=$v")
                }
                send(awaitState(1, 0), false, 0)
                assertEquals(0, awaitState(0, 0).takingPhotos)
            } finally {
                try {
                    if (initial != null && grounded()) {
                        var r = awaitState()
                        if (r.scanning == 1) {
                            send(r, false, 0)
                            r = awaitState(0)
                        }
                        if (r.takingPhotos != initial.takingPhotos) send(r, true, initial.takingPhotos)
                        awaitState(0, initial.takingPhotos)
                        trace("RESTORED scan=0 photo=${initial.takingPhotos}")
                    }
                } finally {
                    manager.removePayloadWidgetInfoListener(listener)
                }
            }
        }
    }
}
