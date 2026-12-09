package com.kingfisheruav.uavbase.utils

import com.kingfisheruav.uavbase.models.dto.Ch4PayloadJsonDTO
import com.kingfisheruav.uavbase.models.dto.MethaneAdjustRuleDTO
import org.junit.Assert.assertEquals
import org.junit.Test

class MethanePacketFilterTest {
    @Test fun preservesSampleOrderAndLightAtBothConcentrationLimits() {
        val record = Ch4PayloadJsonDTO(ch4 = mutableListOf(10.0, 11.0, 12.0, 13.0, 14.0), cd = mutableListOf(7, 8, 9, 10, 11))
        MethaneAdjustRuleDTO(validRangeLeft = 10, validRangeRight = 14).cleanSamples(record)
        assertEquals(listOf(0.0, 11.0, 12.0, 13.0, 0.0), record.cleanCh4)
        assertEquals(record.cd, record.cleanCd)
    }

    @Test fun suppressesPositiveMethaneWhenOnlyTwoSamplesQualify() {
        val record = Ch4PayloadJsonDTO(ch4 = mutableListOf(1.0, 3.0, 4.0), cd = mutableListOf(17, 18, 19))
        MethaneAdjustRuleDTO(validRangeLeft = 2).cleanSamples(record)
        assertEquals(listOf(0.0, 0.0, 0.0), record.cleanCh4)
        assertEquals(record.cd, record.cleanCd)
    }

    @Test fun restoresTheOtherSamplesOnlyAboveSixtyPercentForcedLight() {
        val record = Ch4PayloadJsonDTO(ch4 = mutableListOf(1.0, 2.0, 3.0, 4.0, 5.0), cd = mutableListOf(20, 20, 20, 10, 10))
        val rule = MethaneAdjustRuleDTO(validRangeLeft = 10, forceEffectCd = 20)
        rule.cleanSamples(record)
        assertEquals(listOf(1.0, 2.0, 3.0, 0.0, 0.0), record.cleanCh4)
        record.cd[3] = 20
        rule.cleanSamples(record)
        assertEquals(record.ch4, record.cleanCh4)
    }
}
