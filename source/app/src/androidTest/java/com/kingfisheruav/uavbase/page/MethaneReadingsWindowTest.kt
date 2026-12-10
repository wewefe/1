package com.kingfisheruav.uavbase.page

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.kingfisheruav.uavbase.MainActivity
import com.kingfisheruav.uavbase.R
import com.kingfisheruav.uavbase.models.MethaneFlowRate
import com.kingfisheruav.uavbase.models.dto.Ch4PayloadJsonDTO
import com.kingfisheruav.uavbase.repository.MethaneLiveFrame
import com.kingfisheruav.uavbase.repository.MethanePhase
import org.junit.Rule
import org.junit.Test

class MethaneReadingsWindowTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun longReadingsAndOptionalRowsRemainReachableWithLargeText() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val sections = mutableStateOf(MethaneWindowSections(true, true, true))
        val flow = mutableStateOf<MethaneFlowRate>(MethaneFlowRate.Estimate(10.23, 0.5))
        val sample = Ch4PayloadJsonDTO(dc = 432, temp = 24.5, err = 3)
        val frame = mutableStateOf<MethaneLiveFrame?>(MethaneLiveFrame(1, sample, 1234567.89, 123456789))
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.5f)) {
                        Column(Modifier.size(176.dp, 160.dp).verticalScroll(rememberScrollState())) {
                            MethaneReadings(frame.value, MethanePhase.LIVE)
                            if (sections.value.rate) FlowRateRow(flow.value)
                            if (sections.value.scan || sections.value.sensitivity) {
                                MethaneParameterRows(sections.value, 0, "90°", "medium", 0)
                            }
                        }
                    }
                }
            }
            fun visible(text: String) = compose.onNodeWithText(text, substring = true).performScrollTo().assertIsDisplayed()
            for (text in listOf("1234567.89", "123456789", "ppm·m", "43.2 m", "24.5 ℃", "err=3", "10.23 g/h",
                context.getString(R.string.flow_rate_low_wind, 0.5), context.getString(R.string.window_scan_off),
                "90°", "medium", context.getString(R.string.window_sensitivity_high))) visible(text)
            compose.runOnIdle {
                sections.value = MethaneWindowSections(rate = true, sensitivity = true)
                flow.value = MethaneFlowRate.Unavailable.STALE
            }
            compose.onNodeWithText("90°", substring = true).assertDoesNotExist()
            compose.onNodeWithText("medium", substring = true).assertDoesNotExist()
            visible("N/A")
            visible(context.getString(R.string.flow_rate_stale))
            visible(context.getString(R.string.window_sensitivity_high))
            compose.runOnIdle { sections.value = MethaneWindowSections() }
            compose.onNodeWithText("N/A").assertDoesNotExist()
            compose.onNodeWithText(context.getString(R.string.psdkSenSitivity), substring = true).assertDoesNotExist()
            visible("err=3")
            compose.runOnIdle { frame.value = null }
            compose.onAllNodesWithText("—").assertCountEquals(2)
            compose.onNodeWithText("1234567.89").assertDoesNotExist()
        }
    }
}
