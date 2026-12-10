package com.kingfisheruav.uavbase.repository

import com.kingfisheruav.uavbase.models.dto.Ch4PayloadJsonDTO
import com.kingfisheruav.uavbase.models.dto.FlightTmpStateDTO
import java.util.NavigableMap
import java.util.Locale
import java.util.TreeMap
import kotlin.math.abs
import kotlin.math.roundToLong

/** All times used for matching are milliseconds on the receiver's monotonic clock. */
internal data class MethaneTiming(
    val period: Long, val latency: Long, val jitter: Long,
    val maxGap: Long, val maxAge: Long, val syncedDeviceClock: Boolean
) {
    fun sampleTime(end: Long, index: Int, count: Int): Long =
        end - ((count - 1 - index) * period.toDouble() / count).roundToLong()
}

internal fun validMethaneCoordinates(lat: Double?, lon: Double?): Boolean =
    lat != null && lon != null && lat in -90.0..90.0 && lon in -180.0..180.0 && (lat != 0.0 || lon != 0.0)

/** Positions and both attitude streams have independent timestamps. SDK callbacks may arrive out of order. */
internal class MethanePoseHistory {
    // A null position marks a lost fix, so interpolation cannot bridge the outage.
    private val positions = TreeMap<Long, FlightTmpStateDTO?>()
    private val aircraft = TreeMap<Long, FlightTmpStateDTO>()
    private val gimbal = TreeMap<Long, FlightTmpStateDTO>()
    private val supplementary = TreeMap<Long, FlightTmpStateDTO>()
    private var port: Int? = null
    private var boundAt = 0L
    @Volatile var generation = 0L
        private set

    @Synchronized fun bindGimbal(index: Int, now: Long): Long {
        port = index
        boundAt = now
        positions.clear()
        aircraft.clear()
        gimbal.clear()
        supplementary.clear()
        return ++generation
    }

    private fun add(stream: TreeMap<Long, in FlightTmpStateDTO>, pose: FlightTmpStateDTO) = put(stream, pose.recordTime, pose)

    private fun <T> put(stream: TreeMap<Long, T>, time: Long, observation: T) {
        if (time < boundAt) return
        stream[time] = observation
        stream.headMap(stream.lastKey() - RETENTION_MS).clear()
        while (stream.size > 200) stream.pollFirstEntry()
    }

    @Synchronized fun addPosition(pose: FlightTmpStateDTO, valid: Boolean) {
        if (validMethaneCoordinates(pose.lat, pose.lon)) add(supplementary, pose)
        if (valid && validMethaneCoordinates(pose.lat, pose.lon) && pose.alt.isFinite()) add(positions, pose)
        else invalidatePosition(pose.recordTime)
    }

    @Synchronized fun invalidatePosition(now: Long) {
        put(positions, now, null)
    }

    @Synchronized fun addAircraft(pose: FlightTmpStateDTO) {
        if (pose.yaw.isFinite() && pose.roll.isFinite() && pose.pitch.isFinite()) add(aircraft, pose)
    }

    @Synchronized fun addGimbal(revision: Long, pose: FlightTmpStateDTO) {
        if (generation != revision) return
        if (validMethaneCoordinates(pose.lat, pose.lon)) add(supplementary, pose)
        if (pose.gimbalYaw.isFinite() && pose.gimbalPitch.isFinite() && pose.gimbalRoll.isFinite()) add(gimbal, pose)
    }

    @Synchronized fun packetWindow(end: Long): List<FlightTmpStateDTO> =
        supplementary.subMap(end - 1000, false, end, true).values.toList()

    @Synchronized fun match(index: Int, time: Long, timing: MethaneTiming,
                            since: Long = 0L, receivedAt: Long = Long.MAX_VALUE): FlightTmpStateDTO? {
        val start = maxOf(since, boundAt)
        if (port != index || time !in start..receivedAt) return null
        val position = at(positions.subMap(start, true, receivedAt, true), time, timing) ?: return null
        val orientation = at(aircraft.subMap(start, true, receivedAt, true), time, timing) ?: return null
        val camera = at(gimbal.subMap(start, true, receivedAt, true), time, timing) ?: return null
        return position.copy(yaw = orientation.yaw, pitch = orientation.pitch, roll = orientation.roll,
            gimbalYaw = camera.gimbalYaw, gimbalPitch = camera.gimbalPitch, gimbalRoll = camera.gimbalRoll)
    }

    private fun at(stream: NavigableMap<Long, out FlightTmpStateDTO?>, time: Long, timing: MethaneTiming): FlightTmpStateDTO? {
        val previous = stream.floorEntry(time)
        if (previous != null && (previous.key == time || previous.value == null)) return previous.value
        val a = previous?.value
        val b = stream.ceilingEntry(time)?.value
        if (a == null || b == null) {
            return (a ?: b)?.takeIf { abs(it.recordTime - time) <= timing.maxAge }
        }
        val gap = b.recordTime - a.recordTime
        if (gap > timing.maxGap) return null
        val fraction = (time - a.recordTime).toDouble() / gap
        fun linear(x: Double, y: Double) = x + fraction * (y - x)
        fun arc(x: Double, y: Double): Double {
            val delta = Math.IEEEremainder(y - x, 360.0)
            return Math.IEEEremainder(x + fraction * delta, 360.0)
        }
        return a.copy(recordTime = time, lon = arc(a.lon, b.lon), lat = linear(a.lat, b.lat),
            alt = linear(a.alt, b.alt), yaw = arc(a.yaw, b.yaw), pitch = linear(a.pitch, b.pitch),
            roll = arc(a.roll, b.roll), velocityX = linear(a.velocityX, b.velocityX),
            velocityY = linear(a.velocityY, b.velocityY), velocityZ = linear(a.velocityZ, b.velocityZ),
            gimbalYaw = arc(a.gimbalYaw, b.gimbalYaw), gimbalPitch = linear(a.gimbalPitch, b.gimbalPitch),
            gimbalRoll = arc(a.gimbalRoll, b.gimbalRoll))
    }

    companion object { const val RETENTION_MS = 10_000L }
}

internal data class MethaneAlarmPosition(
    val sampleIndex: Int, val source: String, private val base: List<String>, private val angles: List<Double>
) {
    fun applyTo(record: Ch4PayloadJsonDTO) {
        while (record.baseList.size < 16) record.baseList.add("0")
        for (i in 2..15) record.baseList[i] = base[i]
        record.base = record.baseList.joinToString(",")
        record.attitudeList = angles.toMutableList()
        record.attitude = angles.takeIf { it.isNotEmpty() }?.joinToString(",")
        record.alarmSampleIndex = sampleIndex
        record.alarmPositionSource = source
        record.mapLat = base[3].toDoubleOrNull().takeUnless { source == Ch4PayloadJsonDTO.UNAVAILABLE_POSITION }
        record.mapLon = base[2].toDoubleOrNull().takeUnless { source == Ch4PayloadJsonDTO.UNAVAILABLE_POSITION }
    }

    companion object {
        fun fromPacket(record: Ch4PayloadJsonDTO, index: Int): MethaneAlarmPosition {
            val valid = validMethaneCoordinates(record.getLat()?.toDoubleOrNull(), record.getLon()?.toDoubleOrNull())
            val base = List(16) { i ->
                record.baseList.getOrNull(i)?.takeIf { it.toDoubleOrNull()?.isFinite() == true } ?: "0"
            }.toMutableList()
            if (!valid) {
                base[2] = "0"
                base[3] = "0"
            }
            val angles = record.attitudeList.takeIf { it.size == 6 && it.all(Double::isFinite) }.orEmpty()
            if (angles.isNotEmpty()) {
                base[5] = angles[0].toString()
                base[6] = angles[3].toString()
                base[11] = angles[4].toString()
                base[12] = angles[5].toString()
            }
            return MethaneAlarmPosition(index, if (valid) "packet" else Ch4PayloadJsonDTO.UNAVAILABLE_POSITION, base, angles.toList())
        }

        fun fromPose(record: Ch4PayloadJsonDTO, index: Int, pose: FlightTmpStateDTO, source: String): MethaneAlarmPosition {
            val base = fromPacket(record, index).base.toMutableList()
            fun format(value: Double, precision: Int = 2) = String.format(Locale.US, "%.${precision}f", value)
            base[2] = format(pose.lon, 6)
            base[3] = format(pose.lat, 6)
            base[4] = format(pose.alt)
            base[5] = format(pose.yaw)
            base[6] = format(pose.gimbalYaw)
            base[7] = format(pose.takeOffAlt + pose.alt)
            base[8] = base[7]
            base[11] = format(pose.gimbalPitch)
            base[12] = format(pose.gimbalRoll)
            base[13] = format(pose.velocityX)
            base[14] = format(pose.velocityY)
            base[15] = format(pose.velocityZ)
            return MethaneAlarmPosition(index, source, base,
                listOf(pose.yaw, pose.pitch, pose.roll, pose.gimbalYaw, pose.gimbalPitch, pose.gimbalRoll))
        }
    }
}

/** One physical methane connection and pose source. Retried frames reuse the first observation. */
internal class MethaneAlarmLocator(private val sessionStart: Long = 0L) {
    private val recent = LinkedHashMap<Pair<String, Int>, MethaneAlarmPosition>()
    private var lastVersion: String? = null
    private var lastOrder: Int? = null
    private var lastArrival = 0L

    fun locate(record: Ch4PayloadJsonDTO, lowerLimit: Int?, port: Int?, poses: MethanePoseHistory,
               timing: MethaneTiming?, arrival: Long, wallTime: Long, frameSpan: Long, batched: Boolean): MethaneAlarmPosition? {
        val version = record.sourceVersion?.takeIf { it.isNotBlank() } ?: record.getVersion().orEmpty()
        val order = record.getOrderId()?.toIntOrNull()
        val key = order?.takeIf { it >= 0 && version.isNotBlank() }?.let { version to it }
        val contiguous = version == lastVersion && order != null && order.toLong() == lastOrder?.toLong()?.plus(1)
        val interval = arrival - lastArrival
        if (record.rt != 1) {
            lastVersion = version
            lastOrder = order
            lastArrival = arrival
        }
        val index = record.cleanCh4.indexOfFirst { it.isFinite() && it > 0 && (lowerLimit == null || it > lowerLimit) }
        if (index < 0) return null
        if (record.rt == 1) return recent[key] ?: MethaneAlarmPosition.fromPacket(record, index)
        var result = MethaneAlarmPosition.fromPacket(record, index)
        if (timing != null && port != null && key != null && !batched && frameSpan in 0..timing.jitter) {
            val delay = record.deviceFrameTime?.let { wallTime - it }
            val end = when {
                timing.syncedDeviceClock && delay != null && delay in 0..MethanePoseHistory.RETENTION_MS &&
                    abs(delay - timing.latency) <= timing.jitter ->
                    arrival - delay
                !timing.syncedDeviceClock && contiguous &&
                    abs(interval - timing.period) <= timing.jitter -> arrival - timing.latency
                else -> null
            }
            val pose = end?.let { poses.match(port, timing.sampleTime(it, index, record.ch4.size), timing, sessionStart, arrival) }
            if (pose != null) result = MethaneAlarmPosition.fromPose(record, index, pose,
                if (timing.syncedDeviceClock) "device_time" else "estimated_time")
        }
        if (key != null && !recent.containsKey(key)) {
            recent[key] = result
            if (recent.size > 200) recent.remove(recent.keys.first())
        }
        return result
    }
}
