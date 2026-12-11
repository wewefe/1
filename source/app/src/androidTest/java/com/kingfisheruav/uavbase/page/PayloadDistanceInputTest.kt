package com.kingfisheruav.uavbase.page

import android.content.Intent
import androidx.activity.compose.setContent
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.kingfisheruav.uavbase.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PayloadDistanceInputTest {
    @get:Rule val compose = createEmptyComposeRule()

    private fun launchHost(): ActivityScenario<MainActivity> = ActivityScenario.launch(
        Intent(InstrumentationRegistry.getInstrumentation().targetContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )

    @Test fun onlyChangedIntegersAreSentOnceAcrossDebounceAndBlur() {
        val reported = mutableIntStateOf(50)
        val writes = mutableListOf<Int>()
        launchHost().use { activity ->
            activity.onActivity { host ->
                host.setContent {
                    PayloadDistanceInput("m", reported.intValue, true) { writes.add(it) }
                }
            }
            val field = compose.onNode(hasSetTextAction())
            field.assertTextContains("50").performClick()
            compose.mainClock.autoAdvance = false
            fun advance(ms: Long) = compose.mainClock.advanceTimeBy(ms)
            fun edit(text: String) {
                field.performTextReplacement(text)
                advance(32)
            }
            fun done() {
                field.performImeAction()
                advance(64)
            }
            edit("60")
            edit("50")
            advance(550)
            assertEquals(emptyList<Int>(), writes)
            edit("60")
            advance(550)
            field.assertTextContains("60")
            done()
            field.assertTextContains("60").performClick()
            // Reverse an already sent edit before the device echoes it.
            edit("50")
            done()
            advance(550)
            assertEquals(listOf(60, 50), writes)

            for (invalid in listOf("", "2.5", "2147483648")) {
                field.performClick()
                edit(invalid)
                advance(550)
                reported.intValue = 51
                advance(32)
                done()
                field.assertTextContains("51")
            }
            field.performClick()
            edit("0")
            done()
            advance(550)
            assertEquals(listOf(60, 50, 0), writes)
            advance(5_100)
            field.assertTextContains("51")
        }
    }

    @Test fun pageExitAndSamePortReconnectDiscardPendingEdits() {
        val generation = mutableIntStateOf(1)
        val open = mutableStateOf(true)
        val writes = mutableListOf<Int>()
        launchHost().use { activity ->
            activity.onActivity { host ->
                host.setContent {
                    if (open.value) key(generation.intValue) {
                        PayloadDistanceInput("m", 45, true) { writes.add(it) }
                    }
                }
            }
            val field = compose.onNode(hasSetTextAction())
            field.performClick()
            compose.mainClock.autoAdvance = false
            field.performTextReplacement("55")
            compose.mainClock.advanceTimeBy(32)
            generation.intValue++
            compose.mainClock.advanceTimeBy(600)
            field.assertTextContains("45").performClick()
            field.performTextReplacement("70")
            compose.mainClock.advanceTimeBy(32)
            open.value = false
            compose.mainClock.advanceTimeBy(600)
            open.value = true
            compose.mainClock.advanceTimeBy(64)
            field.assertTextContains("45")
            assertEquals(emptyList<Int>(), writes)
        }
    }
}
