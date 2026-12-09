package com.kingfisheruav.uavbase.utils

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.TextureView
import android.view.View

/** Observes rendered frames without adding a DJI decoder or frame listener. */
class PreviewDiagnostics(private val view: TextureView) : Runnable {
    private val handler = Handler(Looper.getMainLooper())
    private val id = System.identityHashCode(view)
    private var lastFrame = 0L
    private var sampleStart = 0L
    private var nextCheck = 0L
    private var frames = 0
    private var stalled = false

    fun start(surfaceId: Int, width: Int, height: Int) {
        stop()
        reset(SystemClock.uptimeMillis())
        LogUtil.recordLog("preview_available view=$id surface=$surfaceId width=$width height=$height")
        schedule()
    }

    fun frameRendered() {
        val now = SystemClock.uptimeMillis()
        if (stalled) {
            LogUtil.recordLog("preview_resumed view=$id gap_ms=${now - lastFrame}")
            stalled = false
        }
        lastFrame = now
        frames++
    }

    fun stop() {
        handler.removeCallbacks(this)
        if (sampleStart != 0L) LogUtil.recordLog("preview_destroyed view=$id")
        sampleStart = 0L
    }

    override fun run() {
        val now = SystemClock.uptimeMillis()
        val mainDelay = now - nextCheck
        if (mainDelay >= 1000) LogUtil.recordLog("preview_main_delay view=$id delay_ms=$mainDelay")
        if (!view.isShown || view.windowVisibility != View.VISIBLE) {
            reset(now)
        } else {
            val gap = now - lastFrame
            if (!stalled && gap >= 5000) {
                LogUtil.recordLog("preview_no_frames view=$id gap_ms=$gap main_delay_ms=$mainDelay")
                stalled = true
            }
            val interval = now - sampleStart
            if (interval >= 15000) {
                val runtime = Runtime.getRuntime()
                val heapKb = (runtime.totalMemory() - runtime.freeMemory()) / 1024
                LogUtil.recordLog("preview_sample view=$id frames=$frames interval_ms=$interval last_frame_age_ms=$gap java_heap_kb=$heapKb")
                sampleStart = now
                frames = 0
            }
        }
        schedule()
    }

    private fun reset(now: Long) {
        lastFrame = now
        sampleStart = now
        frames = 0
        stalled = false
    }

    private fun schedule() {
        nextCheck = SystemClock.uptimeMillis() + 1000
        handler.postAtTime(this, nextCheck)
    }
}
