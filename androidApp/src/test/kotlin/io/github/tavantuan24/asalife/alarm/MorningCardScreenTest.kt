package io.github.tavantuan24.asalife.alarm

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class MorningCardScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var unlocks = 0
    private var laters = 0

    private fun show(state: MorningCardState) {
        composeRule.activity.setContent {
            AsaV2Theme(darkTheme = false) {
                MorningCardScreen(state, onUnlock = { unlocks += 1 }, onLater = { laters += 1 })
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun showsHeadingBubbleChips_andButtonsCallBack() {
        show(MorningCardState(MorningHello.MORNING, 30, 1, 4, 480))
        composeRule.onNodeWithTag("morning_card").assertIsDisplayed()
        composeRule.onNodeWithText("Chào buổi sáng!").assertIsDisplayed()
        composeRule.onNodeWithText("Dậy đúng giờ rồi, +30 xu nè. Hôm nay mình có 4 việc nhỏ, lịch đầu tiên lúc 08:00.").assertIsDisplayed()
        composeRule.onNodeWithText("Việc nhỏ 1/4").assertIsDisplayed()
        composeRule.onNodeWithText("Lịch 08:00").assertIsDisplayed()
        composeRule.onNodeWithTag("morning_unlock").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("morning_later").assertIsDisplayed().performClick()
        assertEquals(1, unlocks)
        assertEquals(1, laters)
    }

    @Test
    fun emptyParts_hideBubbleTextAndChips() {
        show(MorningCardState(MorningHello.EVENING))
        composeRule.onNodeWithText("Tối rồi nè!").assertIsDisplayed()
        assertTrue(composeRule.onAllNodes(hasText("Việc nhỏ", substring = true)).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodes(hasText("Lịch ", substring = true)).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodes(hasTestTag("morning_bubble")).fetchSemanticsNodes().isEmpty())
    }

    // Mockup 2B is "Asa lớn": she fills the middle instead of staying at the sprite's own size.
    @Test
    fun asa_isLarge() {
        show(MorningCardState(MorningHello.MORNING, 30, 1, 4, 480))
        val height = composeRule.onNodeWithTag("morning_asa", useUnmergedTree = true).fetchSemanticsNode().size.height
        val dp = height / composeRule.activity.resources.displayMetrics.density
        assertTrue(dp >= 280f, "Asa is only $dp dp tall")
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-mdpi", fontScale = 2f)
    fun largeFont_buttonsVisible() {
        show(MorningCardState(MorningHello.MORNING, 30, 1, 4, 480))
        composeRule.onNodeWithTag("morning_unlock").assertIsDisplayed()
        composeRule.onNodeWithTag("morning_later").assertIsDisplayed()
    }
}
