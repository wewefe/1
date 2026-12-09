package com.kingfisheruav.uavbase.models

import org.junit.Assert.assertEquals
import org.junit.Test

class PayloadWindowTextTest {
    @Test fun toggleUpdatesTheSameSampleAndKeepsReadingsAndErrors() {
        val readings = "甲烷柱浓度=12.3 ppm.m, 光强=80\n距离=12.0m, 温度=18.0℃\nerr=3"
        val settings = "设置: 转动角度=90°,扫摆=Y\n灵敏度=高"
        val message = PayloadWindowText.fromReadings(readings, settings)
        assertEquals(readings, message.display(false))
        assertEquals("$readings\n$settings", message.display(true))
        assertEquals(readings, message.display(false))
    }

    @Test fun payloadHintsKeepFaultsAndRestoreTheOriginalTextInBothLanguages() {
        for (hint in listOf(
            "距离=8m\n设置：单圈时间=5s，扫摆=Y\n灵敏度=高，err=2",
            "Distance=8m\nSettings: Lap time=5s, swing=Y\nSensitivity=High, err=2"
        )) {
            val message = PayloadWindowText.fromPayloadHint(hint)
            assertEquals(hint.substringBefore('\n') + "\nerr=2", message.display(false))
            assertEquals(hint, message.display(true))
        }
    }

    @Test fun ordinaryDeviceHintsStayVisible() {
        val hint = "Waiting for settings from the payload\nerr=5"
        assertEquals(hint, PayloadWindowText.fromPayloadHint(hint).display(false))
    }
}
