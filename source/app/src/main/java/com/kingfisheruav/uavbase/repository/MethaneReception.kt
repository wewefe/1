package com.kingfisheruav.uavbase.repository

import android.content.Context
import dji.v5.manager.aircraft.payload.PayloadIndexType
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.models.dto.Ch4PayloadJsonDTO

internal enum class MethanePhase(val label: Int) {
    WAITING_PAYLOAD(R.string.methane_wait_payload),
    WAITING_DATA(R.string.methane_wait_data),
    WAITING_FRAME(R.string.methane_wait_frame),
    WAITING_LIGHT(R.string.methane_wait_light),
    WAITING_METHANE(R.string.methane_wait_concentration),
    STALE(R.string.methane_data_stale),
    CHECK_LINK(R.string.methane_check_link),
    INCOMPATIBLE(R.string.methane_incompatible),
    LIVE(0)
}

internal data class MethaneHealth(val phase: MethanePhase, val ageSeconds: Long = 0) {
    fun message(context: Context): String = when (phase) {
        MethanePhase.LIVE -> ""
        MethanePhase.STALE -> context.getString(phase.label, ageSeconds)
        else -> context.getString(phase.label)
    }
}

internal data class MethaneLiveFrame(
    val generation: Long,
    val record: Ch4PayloadJsonDTO?,
    val concentration: Double? = null,
    val light: Int? = null,
    val port: PayloadIndexType? = null
) {
    fun next(sample: Ch4PayloadJsonDTO, phase: MethanePhase) = copy(
        record = sample,
        concentration = sample.cleanCh4.maxOrNull() ?: concentration.takeIf { sample.ch4.isEmpty() && phase == MethanePhase.LIVE },
        light = sample.cleanCd.maxOrNull() ?: light.takeIf { sample.cd.isEmpty() && phase == MethanePhase.LIVE }
    )
}

/** One port, one Pilot session. Times are elapsedRealtime, including the first sample at t=0. */
internal class MethaneReception(val startedAt: Long) {
    var rawCount = 0L
        private set
    var rawBytes = 0L
        private set
    var validFrames = 0L
        private set
    var parseErrors = 0L
    var completeFrames = 0L
    var controlFrames = 0L
    var invalidIdentity = 0L
    var emptySamples = 0L
    var recoveryAttempts = 0
        private set
    var firstMethane: Long? = null
        private set
    var firstLight: Long? = null
        private set
    val receivedBoth get() = firstMethane != null && firstLight != null
    private var lastRaw: Long? = null
    private val recentFrames = LinkedHashMap<Pair<String, String>, Pair<Long, String>>()

    fun acceptFrame(version: String?, order: String?, json: String, now: Long): Boolean {
        if (version.isNullOrBlank() || order?.toLongOrNull() == null) return true
        val key = version to order
        val prior = recentFrames[key]
        if (prior != null && now - prior.first < 4_000 && prior.second == json) return false
        recentFrames[key] = now to json
        if (recentFrames.size > 16) recentFrames.remove(recentFrames.keys.first())
        return true
    }
    private var lastMethane: Long? = null
    private var lastLight: Long? = null
    private var firstStable: Long? = null
    private var lastAttempt: Long? = null

    fun raw(now: Long, bytes: Int) {
        rawCount++
        rawBytes += bytes
        lastRaw = now
    }

    fun sample(now: Long, methane: Boolean, light: Boolean) {
        if (!methane && !light) return
        if (health(now).phase != MethanePhase.LIVE) firstStable = null
        if (methane) {
            if (firstMethane == null) firstMethane = now
            lastMethane = now
        }
        if (light) {
            if (firstLight == null) firstLight = now
            lastLight = now
        }
        validFrames++
        if (health(now).phase == MethanePhase.LIVE) {
            val stable = firstStable ?: now.also { firstStable = it }
            if (now - stable >= 60_000) {
                recoveryAttempts = 0
                lastAttempt = null
            }
        }
    }

    fun health(now: Long): MethaneHealth {
        val latest = listOfNotNull(lastMethane, lastLight).maxOrNull()
        if (latest != null && now - latest >= 5_000)
            return MethaneHealth(MethanePhase.STALE, (now - latest) / 1_000)
        val phase = when {
            latest == null && now - startedAt >= 30_000 && now - (lastRaw ?: startedAt) >= 8_000 -> MethanePhase.CHECK_LINK
            latest == null && lastRaw != null -> MethanePhase.WAITING_FRAME
            latest == null -> MethanePhase.WAITING_DATA
            lastMethane?.let { now - it < 5_000 } != true -> MethanePhase.WAITING_METHANE
            lastLight?.let { now - it < 5_000 } != true -> MethanePhase.WAITING_LIGHT
            else -> MethanePhase.LIVE
        }
        return MethaneHealth(phase)
    }

    fun takeRecoveryAttempt(now: Long, enabled: Boolean): Boolean {
        val since = maxOf(lastRaw ?: startedAt, lastAttempt ?: startedAt)
        val wait = if (enabled && lastRaw == null && lastAttempt == null) 6_000 else 8_000
        val limit = if (enabled) 2 else 1
        if (recoveryAttempts >= limit || now - since < wait) return false
        lastAttempt = now
        recoveryAttempts++
        return true
    }
}

/** The payload wire format uses flat JSON records. Keep fragments local to one subscription. */
internal class MethaneFrameBuffer {
    private val partial = StringBuilder()

    private var firstFragmentAt = 0L
    var frameSpanMs = 0L
        private set

    fun reset() = partial.clear()

    fun append(chunk: String, consume: (String) -> Unit) = append(chunk, 0L, consume)

    fun append(chunk: String, receivedAt: Long, consume: (String) -> Unit) {
        for (c in chunk) {
            if (c == '{') {
                partial.clear()
                firstFragmentAt = receivedAt
            }
            if (partial.isEmpty() && c != '{') continue
            partial.append(c)
            if (c == '}') {
                val frame = partial.toString()
                partial.clear()
                frameSpanMs = (receivedAt - firstFragmentAt).coerceAtLeast(0)
                consume(frame)
            } else if (partial.length >= 65536) {
                partial.clear()
            }
        }
    }
}
