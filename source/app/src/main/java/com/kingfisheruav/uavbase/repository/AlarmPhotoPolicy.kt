package com.kingfisheruav.uavbase.repository

import com.kingfisheruav.uavbase.models.dto.Ch4PayloadJsonDTO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Only governs automatic shutters. Samples are evaluated before the shared display/history filter. */
internal class AlarmPhotoPolicy {
    data class Candidate(val generation: Long, val revision: Long, val version: String, val order: Int)
    data class SwitchCommand(val generation: Long, val sequence: Long, val enabled: Boolean)
    data class Filter(val generation: Long, val revision: Long, val value: Int)

    private var generation: Long? = null
    private var revision = 0L
    private var commandSequence = 0L
    private var enabled = false
    private var awaiting: SwitchCommand? = null
    private var deferredEnable: (() -> Unit)? = null
    private val effective = MutableStateFlow<Int?>(null)
    val threshold = effective.asStateFlow()
    private var filterRevision = 0L
    private val delivered = MutableStateFlow<Filter?>(null)
    val sentFilter = delivered.asStateFlow()
    private val lastOrderByVersion = mutableMapOf<String, Int>()
    private var pending: Candidate? = null
    private var shutterSubmitted = false

    @Synchronized
    fun connect(newGeneration: Long?) {
        if (generation == newGeneration) return
        generation = newGeneration
        revision++
        enabled = false
        awaiting = null
        deferredEnable = null
        delivered.value = null
        pending = null
        lastOrderByVersion.clear()
    }

    @Synchronized
    fun setThreshold(value: Int?) {
        if (effective.value != value) {
            revision++
            filterRevision++
            delivered.value = null
            effective.value = value
        }
    }

    @Synchronized
    fun filterFor(session: Long): Filter? {
        if (session != generation) return null
        return effective.value?.let { Filter(session, filterRevision, it) }
    }

    /** SDK transport confirmation only. This client has no firmware application acknowledgement. */
    @Synchronized
    fun filterSent(filter: Filter) {
        if (filterFor(filter.generation) != filter) return
        delivered.value = filter
        val enable = deferredEnable
        deferredEnable = null
        enable?.invoke()
    }

    @Synchronized
    fun enableAfterFilter(command: SwitchCommand, enable: () -> Unit) {
        if (command.generation != generation || command.sequence != commandSequence) return
        val expected = filterFor(command.generation)
        if (expected != null && delivered.value == expected) enable() else deferredEnable = enable
    }

    @Synchronized
    fun withSentFilter(session: Long, action: () -> Unit) {
        val expected = filterFor(session) ?: return
        if (delivered.value == expected) action()
    }

    @Synchronized
    fun requestSwitch(session: Long, value: Int): SwitchCommand? {
        if (session != generation || value !in 0..1) return null
        revision++
        deferredEnable = null
        enabled = false
        return SwitchCommand(session, ++commandSequence, value == 1).also { awaiting = it }
    }

    @Synchronized
    fun switchFailed(command: SwitchCommand?) {
        if (command != null && command == awaiting) awaiting = null
        // Wait for a fresh hardware readback before authorizing a shutter.
    }

    @Synchronized
    fun readSwitch(session: Long, value: Int?) {
        if (session != generation) return
        if (awaiting != null) {
            if (value !in 0..1 || awaiting?.enabled != (value == 1)) return
            awaiting = null
        }
        val isOn = value == 1
        if (enabled != isOn) revision++
        enabled = isOn
    }

    @Synchronized
    fun candidate(packet: Ch4PayloadJsonDTO): Candidate? {
        val session = generation ?: return null
        val limit = effective.value ?: return null
        if (!enabled || packet.rt == 1 || (packet.err ?: 0) != 0) return null
        val version = packet.getVersion()?.takeIf { it.isNotBlank() } ?: return null
        val order = packet.getOrderId()?.toIntOrNull()?.takeIf { it >= 0 } ?: return null
        if (packet.ch4.size != packet.cd.size) return null
        var count = 0
        for ((i, concentration) in packet.ch4.withIndex()) {
            if (packet.cd[i] >= 0 && concentration.isFinite() && concentration >= limit) {
                if (++count == 3) return Candidate(session, revision, version, order)
            }
        }
        return null
    }

    private fun current(candidate: Candidate) =
        enabled && candidate.generation == generation && candidate.revision == revision

    @Synchronized
    fun reserve(candidate: Candidate): Boolean {
        if (!current(candidate) || pending != null) return false
        val lastOrder = lastOrderByVersion[candidate.version]
        if (lastOrder != null && candidate.order <= lastOrder) return false
        lastOrderByVersion[candidate.version] = candidate.order
        pending = candidate
        shutterSubmitted = false
        return true
    }

    /** Recheck and submit under the same lock as switch changes, including after a camera mode change. */
    @Synchronized
    fun submit(candidate: Candidate, action: () -> Unit): Boolean {
        if (pending != candidate || shutterSubmitted || !current(candidate)) return false
        shutterSubmitted = true
        action()
        return true
    }

    @Synchronized
    fun finish(candidate: Candidate, onCompletion: () -> Unit = {}): Boolean {
        if (pending != candidate) return false
        pending = null
        onCompletion()
        return true
    }

    companion object {
        fun effectiveThreshold(configured: Int?, sensitivityFloor: Int?): Int? =
            maxOf(configured ?: -1, sensitivityFloor ?: -1).takeIf { it >= 0 }
    }
}
