package com.kingfisheruav.uavbase.utils

internal enum class PreviewFault { NO_PACKETS, NO_FRAMES, CHECK_PILOT }

/** One foreground binding. All times use elapsedRealtime. */
internal class PreviewHealth(private var since: Long) {
    private var lastFrame = -1L
    private var consecutiveFrames = 0
    var attempts = 0
        private set

    fun frame(now: Long) {
        consecutiveFrames = if (lastFrame >= 0 && now - lastFrame < 1000) consecutiveFrames + 1 else 1
        lastFrame = now
        if (consecutiveFrames >= 3) attempts = 0
    }

    fun fault(now: Long, lastPacket: Long): PreviewFault? {
        if (now - maxOf(since, lastFrame) < 5000L) return null
        return if (lastPacket < since || now - lastPacket >= 5000L) PreviewFault.NO_PACKETS else PreviewFault.NO_FRAMES
    }

    fun retry(now: Long) {
        attempts++
        since = now
        consecutiveFrames = 0
    }
}
