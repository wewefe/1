package com.kingfisheruav.uavbase.utils

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.test.core.app.ActivityScenario
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.db.entity.LocalMetharenHistoryDO
import com.kingfisheruav.uavbase.page.ch4HistoryListItem
import java.util.Date
import org.junit.Assert.assertTrue
import org.junit.Test

class MethaneHistoryListItemTest {
    @Test fun showsCaptureModeAndDurationInsideControllerPanel() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val expected = listOf(R.string.history_capture_static, R.string.history_capture_flight,
            R.string.history_capture_duration, R.string.ch4historyFlyTime).map { context.getString(it) }
        val history = LocalMetharenHistoryDO(createTime = Date(0), updateTime = Date(120000),
            totalNum = 121, alarmNum = 2, versionKey = "2026120447590022")
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    Column(Modifier.width(320.dp)) {
                        for (mode in MethaneCaptureMode.values()) {
                            ch4HistoryListItem(history.copy(captureMode = mode), emptyMap()) {}
                        }
                    }
                }
            }
            val deadline = SystemClock.uptimeMillis() + 5000
            var labels = emptyList<String>()
            while (SystemClock.uptimeMillis() < deadline) {
                instrumentation.waitForIdleSync()
                val root = instrumentation.uiAutomation.rootInActiveWindow
                labels = if (root == null) emptyList() else visibleText(root)
                if (expected.all { value -> labels.any { value in it } }) break
                SystemClock.sleep(100)
            }
            expected.forEach { value -> assertTrue("Missing $value in $labels", labels.any { value in it }) }
        }
    }

    private fun visibleText(node: AccessibilityNodeInfo): List<String> = buildList {
        if (node.isVisibleToUser) node.text?.toString()?.let(::add)
        for (index in 0 until node.childCount) node.getChild(index)?.let { addAll(visibleText(it)) }
    }
}
