package com.kingfisheruav.uavbase.models

import androidx.annotation.StringRes
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.models.dto.Ch4PayloadJsonDTO
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.transformLatest
import kotlin.math.hypot

internal sealed interface MethaneFlowRate {
    data class Estimate(val gramsPerHour: Double, val windSpeed: Double) : MethaneFlowRate

    enum class Unavailable(@StringRes val message: Int) : MethaneFlowRate {
        WAITING(R.string.flow_rate_waiting),
        STALE(R.string.flow_rate_stale),
        TIME(R.string.flow_rate_time_invalid),
        GPS(R.string.flow_rate_gps_invalid),
        CONCENTRATION(R.string.flow_rate_concentration_invalid),
        BELOW_THRESHOLD(R.string.flow_rate_below_threshold),
        GROUND_SPEED(R.string.flow_rate_ground_speed_invalid),
        WIND(R.string.flow_rate_wind_invalid),
        OVERFLOW(R.string.flow_rate_out_of_range)
    }
}

private const val SAMPLE_LIFETIME_MS = 5_000L

// V4.8 treats each one-second record as an independent point with background subtraction off.
internal fun estimateMethaneFlowRate(record: Ch4PayloadJsonDTO): MethaneFlowRate {
    val latitude = record.getLat()?.toDoubleOrNull()
    val longitude = record.getLon()?.toDoubleOrNull()
    if (latitude == null || latitude !in -90.0..90.0 || longitude == null ||
        longitude !in -180.0..180.0 || (latitude == 0.0 && longitude == 0.0)
    ) return MethaneFlowRate.Unavailable.GPS

    val concentration = record.ch4.asSequence().filter { it.isFinite() }.maxOrNull()
    if (concentration == null || concentration <= 0) return MethaneFlowRate.Unavailable.CONCENTRATION
    if (concentration < 1.0) return MethaneFlowRate.Unavailable.BELOW_THRESHOLD

    val north = record.baseList.getOrNull(13)?.toDoubleOrNull()
    val east = record.baseList.getOrNull(14)?.toDoubleOrNull()
    if (north == null || east == null) return MethaneFlowRate.Unavailable.GROUND_SPEED
    val groundSpeed = hypot(north, east)
    if (!groundSpeed.isFinite() || groundSpeed <= 0) return MethaneFlowRate.Unavailable.GROUND_SPEED
    val wind = record.windSpeed
    if (wind == null || !wind.isFinite() || wind <= 0) return MethaneFlowRate.Unavailable.WIND

    val kgPerHour = 0.000033009233 * concentration * groundSpeed * wind * wind
    val gramsPerHour = kgPerHour * 1000
    if (!gramsPerHour.isFinite()) return MethaneFlowRate.Unavailable.OVERFLOW
    return MethaneFlowRate.Estimate(gramsPerHour, wind)
}

@OptIn(ExperimentalCoroutinesApi::class)
internal fun Flow<Ch4PayloadJsonDTO?>.liveFlowRates(now: () -> Long = System::currentTimeMillis): Flow<MethaneFlowRate> =
    filter { it?.rt != 1 }.transformLatest { record ->
        val timestamp = record?.recordTimestamp
        val age = now() - (timestamp ?: 0L)
        when {
            record == null -> emit(MethaneFlowRate.Unavailable.WAITING)
            timestamp == null || timestamp <= 0 || age < 0 -> emit(MethaneFlowRate.Unavailable.TIME)
            age >= SAMPLE_LIFETIME_MS -> emit(MethaneFlowRate.Unavailable.STALE)
            else -> {
                emit(estimateMethaneFlowRate(record))
                delay(SAMPLE_LIFETIME_MS - age)
                emit(MethaneFlowRate.Unavailable.STALE)
            }
        }
    }
