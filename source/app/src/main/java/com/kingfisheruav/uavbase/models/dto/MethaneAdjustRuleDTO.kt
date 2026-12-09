package com.kingfisheruav.uavbase.models.dto

import com.google.gson.annotations.SerializedName

/**
 * 甲烷过滤规则
 */
data class MethaneAdjustRuleDTO(
    // 有效值范围：左边界不包含
    @SerializedName("ll") val validRangeLeft:Int? = null,
    // 有效值范围：右边界不包含
    @SerializedName("lr") val validRangeRight:Int? = null,
    // 数据频率：单条数据需要满足的数据数量
    @SerializedName("hz") val limitHz:Int? = null,
    // 最低生效的光强值
    @SerializedName("cdf") val filterCd:Int? = null,
    // 强制生效的光强值
    @SerializedName("cdi") val forceEffectCd:Int? = null,
) {
    fun cleanSamples(payloadCh4Record: Ch4PayloadJsonDTO) {
        val finalCh4List = mutableListOf<Double>()
        val finalCdList = mutableListOf<Int>()
        val ch4List = payloadCh4Record.ch4
        val cdList = payloadCh4Record.cd
        var compareNum = 0
        var forceEffectNum = 0

        ch4List.forEachIndexed { index, ch4Value ->
            val cdValue = cdList.getOrNull(index)
            if (cdValue == null) {
                return@forEachIndexed
            }
            if (forceEffectCd != null && cdValue >= forceEffectCd) {
                finalCh4List.add(ch4Value)
                finalCdList.add(cdValue)
                forceEffectNum++
            } else {
                if (validRangeLeft != null && validRangeLeft >= ch4Value) {
                    finalCh4List.add(0.0)
                    finalCdList.add(cdValue)
                    return@forEachIndexed
                } else if (validRangeRight != null && validRangeRight <= ch4Value) {
                    finalCh4List.add(0.0)
                    finalCdList.add(cdValue)
                    return@forEachIndexed
                }

                finalCh4List.add(ch4Value)
                finalCdList.add(cdValue)
            }
            if (ch4Value > 0) {
                compareNum++
            }
        } // 当前逻辑处理完成后，原数据的size不变

        if (forceEffectNum.toDouble() / finalCdList.size > 0.6) {
            finalCh4List.forEachIndexed { index, finalCh4Value ->
                val ch4Value = ch4List[index]
                if (finalCh4Value <= 0 && ch4Value > 0) {
                    finalCh4List[index] = ch4Value
                    compareNum++
                }
            }
        }

        if (compareNum < 3) {
            finalCh4List.forEachIndexed { index, finalCh4Value ->
                if (finalCh4Value > 0) {
                    finalCh4List[index] = 0.0
                }
            }
        }

        payloadCh4Record.cleanCh4 = finalCh4List
        payloadCh4Record.cleanCd = finalCdList
    }
}
