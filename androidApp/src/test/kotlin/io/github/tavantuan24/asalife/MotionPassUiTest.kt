package io.github.tavantuan24.asalife

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import io.github.tavantuan24.asalife.app.components.animatedCount
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MotionPassUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun shown(): Long =
        composeRule.onNodeWithTag("count").fetchSemanticsNode().config[SemanticsProperties.Text].first().text.toLong()

    @Test
    fun coins_countUpToTheNewTotal_andStartAtTheFirstValue() {
        var coins by mutableLongStateOf(100L)
        composeRule.setContent { Text(animatedCount(coins).toString(), Modifier.testTag("count")) }
        composeRule.waitForIdle()
        // The first value is shown at once, not counted up from zero.
        assertEquals(100L, shown())
        composeRule.mainClock.autoAdvance = false
        composeRule.runOnIdle { coins = 130L }
        composeRule.waitForIdle()
        // The count starts on the next frame; 200ms later it is partway.
        val samples = (1..12).map {
            composeRule.mainClock.advanceTimeBy(50)
            shown()
        }
        val midway = samples.firstOrNull { it in 101L..129L } ?: samples.last()
        assertTrue(midway in 101L..129L, "a reward is seen counting, got $samples")
        composeRule.mainClock.advanceTimeBy(1_000)
        assertEquals(130L, shown())
    }
}
