package com.kingfisheruav.uavbase.utils

import com.kingfisheruav.uavbase.models.dto.Ch4PayloadJsonDTO
import com.kingfisheruav.uavbase.models.dto.MethaneAdjustRuleDTO
import java.util.UUID

enum class MethaneCaptureMode { STATIC, FLIGHT }

data class MethaneHistoryCapture(val mode: MethaneCaptureMode, val staticVersion: String? = null) {
    internal fun acceptsPacketForHistory(packet: Ch4PayloadJsonDTO, ruleAtReceipt: MethaneAdjustRuleDTO?): Boolean {
        if (mode == MethaneCaptureMode.FLIGHT) return true

        // Ground telemetry and history use the same filtered samples, even with no threshold configured.
        val rule = ruleAtReceipt ?: MethaneAdjustRuleDTO()
        rule.cleanSamples(packet)
        return acceptsFilteredPacket(packet, rule)
    }

    internal fun acceptsFilteredPacket(packet: Ch4PayloadJsonDTO, rule: MethaneAdjustRuleDTO): Boolean {
        if (mode == MethaneCaptureMode.FLIGHT) return true
        val threshold = rule.validRangeLeft ?: return false
        return threshold >= 0 && packet.cleanCh4.any { it.isFinite() && it > threshold }
    }
}

/** Snapshot the confirmed flight state before a packet is dispatched to background workers. */
class PayloadHistoryRecordPolicy {
    private var flying: Boolean? = null
    private var staticSource: String? = null
    private var staticCapture: MethaneHistoryCapture? = null

    // Photo callbacks and their retries can arrive after takeoff. Scope recent ground packet IDs
    // to the actual segment even when that packet has no database row.
    private val staticMediaOrigins = object : LinkedHashMap<Pair<String, Int>, String>() {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Pair<String, Int>, String>?): Boolean = size > 128
    }

    @Synchronized
    fun rememberMediaOrigin(packetVersion: String, order: Int, capture: MethaneHistoryCapture?) {
        val key = packetVersion to order
        val staticVersion = capture?.staticVersion
        if (staticVersion == null) staticMediaOrigins.remove(key) else staticMediaOrigins[key] = staticVersion
    }

    @Synchronized
    fun staticMediaOrigin(packetVersion: String, order: Int): String? = staticMediaOrigins[packetVersion to order]

    @Synchronized
    fun updateFlightState(value: Boolean?) {
        if (value != flying) {
            endStaticSession()
            flying = value
        }
    }

    @Synchronized
    fun endStaticSession() {
        staticSource = null
        staticCapture = null
    }

    @Synchronized
    fun capture(sourceVersion: String): MethaneHistoryCapture? {
        when (flying) {
            null -> return null
            true -> return MethaneHistoryCapture(MethaneCaptureMode.FLIGHT)
            false -> {
                if (staticCapture == null || staticSource != sourceVersion) {
                    val id = UUID.randomUUID().leastSignificantBits.toULong().toString(36)
                    staticCapture = MethaneHistoryCapture(MethaneCaptureMode.STATIC, "S$id")
                    staticSource = sourceVersion
                }
                return staticCapture
            }
        }
    }
}
