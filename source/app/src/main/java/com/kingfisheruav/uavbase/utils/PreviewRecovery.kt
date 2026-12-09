package com.kingfisheruav.uavbase.utils

internal enum class VideoProblem { MISSING_SOURCE, STREAM_DISABLED, NO_PACKETS, NO_FRAMES }
internal enum class PreviewAction { REFRESH, ENABLE, RESUBSCRIBE, KEY_FRAME, REBIND }

/** One camera in one video session. A Surface replacement only restarts the observation window. */
internal class PreviewRecovery(private var observingSince: Long) {
    var problem: VideoProblem? = null
        private set
    var incidentAt = -1L
        private set
    var attempts = 0
        private set
    private var lastAction = -1L
    private var lastFrame = -1L
    private var stableSince = -1L
    private var consecutiveFrames = 0
    private var lastActionType: PreviewAction? = null
    private var awaitingSource = false

    fun frameAge(now: Long) = if (lastFrame >= 0) now - lastFrame else -1L

    fun newWindow(now: Long) {
        observingSince = now
        lastFrame = -1
        stableSince = -1
        consecutiveFrames = 0
    }

    fun frame(now: Long) {
        if (lastFrame < 0 || now - lastFrame >= 1000) {
            consecutiveFrames = 0
            stableSince = now
        }
        lastFrame = now
        consecutiveFrames++
        if (consecutiveFrames >= 3) {
            problem = null
            incidentAt = -1
            lastActionType = null
            awaitingSource = false
            if (now - stableSince >= 60_000) attempts = 0
        }
    }

    fun observe(now: Long, lastPacket: Long, sourceProblem: VideoProblem?): VideoProblem? {
        if (awaitingSource && sourceProblem != VideoProblem.MISSING_SOURCE) {
            // A genuinely rediscovered source can deliver video again, even after a long outage.
            awaitingSource = false
            attempts = 0
            problem = null
            incidentAt = -1
            lastActionType = null
            newWindow(now)
        }
        val since = maxOf(lastFrame, observingSince)
        val delay = if (sourceProblem != null) 1500 else 5000
        if (now - since < delay) return problem
        stableSince = -1
        consecutiveFrames = 0
        if (incidentAt < 0) incidentAt = since
        val next = sourceProblem ?: if (lastPacket >= observingSince && lastPacket > 0 && now - lastPacket < 5000)
            VideoProblem.NO_FRAMES else VideoProblem.NO_PACKETS
        if (problem != next) lastActionType = null
        problem = next
        if (next == VideoProblem.MISSING_SOURCE) awaitingSource = true
        return problem
    }

    fun recentFrame(now: Long) = lastFrame >= 0 && now - lastFrame < 1000

    fun ready(now: Long, manual: Boolean): Boolean {
        val quietInterval = when (problem) {
            VideoProblem.MISSING_SOURCE, VideoProblem.STREAM_DISABLED -> 1500
            VideoProblem.NO_PACKETS, VideoProblem.NO_FRAMES -> 5000
            null -> return false
        }
        return now - maxOf(lastFrame, observingSince) >= quietInterval && (lastAction < 0 || now - lastAction >= 3000) &&
            (manual || (attempts < 2 && now - incidentAt < 15_000 &&
                !(problem == VideoProblem.MISSING_SOURCE && lastActionType == PreviewAction.REFRESH)))
    }

    fun action(): PreviewAction? = when (problem) {
        VideoProblem.MISSING_SOURCE -> PreviewAction.REFRESH
        VideoProblem.STREAM_DISABLED -> PreviewAction.ENABLE
        VideoProblem.NO_PACKETS -> PreviewAction.RESUBSCRIBE
        VideoProblem.NO_FRAMES -> if (lastActionType == null) PreviewAction.KEY_FRAME else PreviewAction.REBIND
        null -> null
    }

    fun triedPublicSubscription() = lastActionType == PreviewAction.RESUBSCRIBE

    fun acted(now: Long, manual: Boolean, action: PreviewAction) {
        lastAction = now
        lastActionType = action
        if (!manual) attempts++
    }

    fun needsOperator(now: Long) = problem != null && now - incidentAt >= 15_000
}

/** All camera indices share the SDK key-frame request interval. */
internal class KeyFrameLimiter {
    private var lastRequest = -1L
    @Synchronized fun acquire(now: Long): Boolean {
        if (lastRequest >= 0 && now - lastRequest < 3000) return false
        lastRequest = now
        return true
    }
}
