package com.kingfisheruav.uavbase.models

import android.content.res.Resources
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.db.entity.LocalMetharenDO
import com.kingfisheruav.uavbase.models.dto.Ch4PayloadJsonDTO
import dji.sdk.keyvalue.value.flightcontroller.WindDirection

internal fun LocalMetharenDO.historyFlowRate(): MethaneFlowRate {
    val base = sourceBase?.takeIf { it.isNotBlank() }?.split(',')?.toMutableList()
        ?: MutableList(16) { "" }.apply {
            this[2] = lon?.toString().orEmpty()
            this[3] = lat?.toString().orEmpty()
            this[13] = nedX?.toString().orEmpty()
            this[14] = nedY?.toString().orEmpty()
        }
    return estimateMethaneFlowRate(Ch4PayloadJsonDTO(
        baseList = base,
        ch4 = sourceCh4.orEmpty().mapTo(mutableListOf()) { it.toDouble() },
        windSpeed = windSpeed
    ))
}

internal data class HistoryMethaneMetrics(
    val windSpeed: String,
    val windDirection: String,
    val flowRateGph: String
)

internal fun LocalMetharenDO.historyMetrics(resources: Resources): HistoryMethaneMetrics {
    val directionLabel = when (windDirection) {
        WindDirection.WINDLESS.value() -> R.string.history_wind_calm
        WindDirection.NORTH.value() -> R.string.history_wind_n
        WindDirection.NORTH_EAST.value() -> R.string.history_wind_ne
        WindDirection.EAST.value() -> R.string.history_wind_e
        WindDirection.SOUTH_EAST.value() -> R.string.history_wind_se
        WindDirection.SOUTH.value() -> R.string.history_wind_s
        WindDirection.SOUTH_WEST.value() -> R.string.history_wind_sw
        WindDirection.WEST.value() -> R.string.history_wind_w
        WindDirection.NORTH_WEST.value() -> R.string.history_wind_nw
        else -> null
    }
    val estimate = historyFlowRate() as? MethaneFlowRate.Estimate
    return HistoryMethaneMetrics(
        windSpeed = windSpeed?.takeIf { it.isFinite() && it >= 0 }
            ?.let { resources.getString(R.string.flow_rate_number, it) } ?: "—",
        windDirection = directionLabel?.let { resources.getString(it) } ?: "—",
        flowRateGph = estimate?.let { resources.getString(R.string.flow_rate_number, it.gramsPerHour) } ?: "—"
    )
}
