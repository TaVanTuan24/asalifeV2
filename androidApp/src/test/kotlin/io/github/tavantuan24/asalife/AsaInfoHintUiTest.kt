package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.components.AsaInfoHint
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The (!) button hides helper text until tapped; TalkBack reads it without a tap. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = RenderHostApplication::class)
class AsaInfoHintUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun setContent(content: @Composable () -> Unit) {
        composeRule.activity.setContent {
            AsaTheme(darkTheme = false) { Surface(Modifier.fillMaxSize()) { Box { content() } } }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun tap_showsBubbleText() {
        val text = "Tắt để dùng hình 2D nhẹ hơn."
        setContent { AsaInfoHint(text) }
        assertTrue(composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithContentDescription(text).assertHasClickAction().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(text).assertIsDisplayed()
    }

    @Test
    fun focus_doesNotOpenBubble() {
        // When a goal editor closes, focus can land on a nearby (!); that must not pop its bubble.
        val text = "Đánh dấu khi bạn đã thức dậy."
        setContent { AsaInfoHint(text) }
        composeRule.onNodeWithContentDescription(text).requestFocus()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun touchTarget_isAtLeast48dp() {
        setContent { AsaInfoHint("x") }
        composeRule.onNodeWithContentDescription("x").assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
    }
}
