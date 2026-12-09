package com.kingfisheruav.uavbase.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class PilotActivityTrackerTest {
    @Test
    fun `默认返回首页类名`() {
        val tracker = PilotActivityTracker("com.kingfisheruav.uavbase.MainActivity")

        assertEquals("com.kingfisheruav.uavbase.MainActivity", tracker.currentActivityClassName)
    }

    @Test
    fun `页面恢复时更新当前类名`() {
        val tracker = PilotActivityTracker("com.kingfisheruav.uavbase.MainActivity")

        tracker.markActivityResumed("com.kingfisheruav.uavbase.SettingsActivity")

        assertEquals("com.kingfisheruav.uavbase.SettingsActivity", tracker.currentActivityClassName)
    }

    @Test
    fun `空类名恢复为默认首页`() {
        val tracker = PilotActivityTracker("com.kingfisheruav.uavbase.MainActivity")

        tracker.markActivityResumed("")

        assertEquals("com.kingfisheruav.uavbase.MainActivity", tracker.currentActivityClassName)
    }
}
