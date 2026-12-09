package com.kingfisheruav.uavbase.models

import com.kingfisheruav.uavbase.db.entity.LocalMetharenDO
import com.kingfisheruav.uavbase.models.dto.Ch4PayloadJsonDTO
import java.util.Date
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MethaneFlowRateTest {
    private fun sample(wind: Double? = 5.0, north: String = "-4", east: String = "0") =
        Ch4PayloadJsonDTO(ch4 = mutableListOf(10.0, 10000.0, 50.0), windSpeed = wind).apply {
            baseList = MutableList(16) { "0" }
            baseList[2] = "113.9"
            baseList[3] = "22.5"
            baseList[13] = north
            baseList[14] = east
            baseList[15] = "30"
            recordTimestamp = 100_000L
        }

    @Test fun documentExamplesUsePeakHorizontalSpeedAndConvertToGrams() {
        val standard = estimateMethaneFlowRate(sample()) as MethaneFlowRate.Estimate
        assertEquals(33009.233, standard.gramsPerHour, 1e-8)
        val lowWind = estimateMethaneFlowRate(sample(0.5, "0", "4")) as MethaneFlowRate.Estimate
        assertEquals(330.09233, lowWind.gramsPerHour, 1e-8)
        assertEquals(0.5, lowWind.windSpeed, 0.0)
        val diagonal = estimateMethaneFlowRate(sample(1.0, "3", "-4")) as MethaneFlowRate.Estimate
        assertEquals(1650.46165, diagonal.gramsPerHour, 1e-8)
    }

    @Test fun historicalEstimateUsesRecordedRawInputsIndependentOfDisplayAndAge() {
        val live = sample()
        val history = LocalMetharenDO(
            dataId = "device", versionKey = "v", orderId = 1, createTime = Date(0),
            sourceBase = live.baseList.joinToString(","), sourceCh4 = live.ch4.map { it.toFloat() },
            windSpeed = live.windSpeed, windDirection = null, ch4 = 0f
        )
        assertEquals(estimateMethaneFlowRate(live), history.historyFlowRate())
        val legacy = history.copy(sourceBase = null, lat = 22.5, lon = 113.9, nedX = -4.0, nedY = 0.0)
        assertEquals(history.historyFlowRate(), legacy.historyFlowRate())
        assertEquals(MethaneFlowRate.Unavailable.WIND, legacy.copy(windSpeed = null).historyFlowRate())
        assertEquals(MethaneFlowRate.Unavailable.GROUND_SPEED, legacy.copy(nedX = null).historyFlowRate())
        assertEquals(MethaneFlowRate.Unavailable.GPS, legacy.copy(lat = null).historyFlowRate())
        assertEquals(MethaneFlowRate.Unavailable.CONCENTRATION, history.copy(sourceCh4 = null, ch4 = 100f).historyFlowRate())
    }

    @Test fun invalidInputsHaveSpecificReasons() {
        for (wind in listOf(null, 0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            assertEquals(MethaneFlowRate.Unavailable.WIND, estimateMethaneFlowRate(sample(wind)))
        }
        for (speed in listOf("", "0", "NaN", "Infinity")) {
            assertEquals(MethaneFlowRate.Unavailable.GROUND_SPEED, estimateMethaneFlowRate(sample(north = speed)))
        }
        val record = sample()
        record.ch4.clear()
        assertEquals(MethaneFlowRate.Unavailable.CONCENTRATION, estimateMethaneFlowRate(record))
        record.ch4.add(0.99)
        assertEquals(MethaneFlowRate.Unavailable.BELOW_THRESHOLD, estimateMethaneFlowRate(record))
        record.ch4.add(1.0)
        assertEquals(0.0033009233, (estimateMethaneFlowRate(record) as MethaneFlowRate.Estimate).gramsPerHour / 1000, 1e-12)
        record.baseList[2] = "0"
        record.baseList[3] = "0"
        assertEquals(MethaneFlowRate.Unavailable.GPS, estimateMethaneFlowRate(record))
        assertEquals(MethaneFlowRate.Unavailable.OVERFLOW, estimateMethaneFlowRate(sample(wind = Double.MAX_VALUE)))
    }

    @Test fun liveReadingExpiresAndRecoversOnTheNextSample() = runTest {
        val samples = MutableStateFlow<Ch4PayloadJsonDTO?>(null)
        val readings = mutableListOf<MethaneFlowRate>()
        backgroundScope.launch { samples.liveFlowRates { 100_000L + currentTime }.toList(readings) }
        runCurrent()
        assertEquals(MethaneFlowRate.Unavailable.WAITING, readings.last())
        samples.value = sample()
        runCurrent()
        advanceTimeBy(4000)
        samples.value = sample().apply { rt = 1 }
        runCurrent()
        assertEquals(2, readings.size)
        advanceTimeBy(1000)
        runCurrent()
        assertEquals(MethaneFlowRate.Unavailable.STALE, readings.last())
        samples.value = sample().apply { recordTimestamp = 105_000L }
        runCurrent()
        assertEquals(estimateMethaneFlowRate(sample()), readings.last())
        samples.value = sample().apply { recordTimestamp = 0L }
        runCurrent()
        assertEquals(MethaneFlowRate.Unavailable.TIME, readings.last())
    }
}
