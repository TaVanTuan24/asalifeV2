package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import io.github.tavantuan24.asalife.domain.overlay.BubbleQuickAction
import io.github.tavantuan24.asalife.domain.overlay.BubbleQuickActions
import io.github.tavantuan24.asalife.feature.overlay.QuickActionsPanel
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import java.util.Locale
import kotlin.test.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w411dp-h1400dp-xxhdpi")
class QuickActionsUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
    }

    @Test
    fun panel_hasTheFiveActionsInDecisionOrder() {
        val clicks = mutableListOf<BubbleQuickAction>()
        composeRule.activity.setContent {
            AsaTheme {
                QuickActionsPanel(onAction = { clicks += it })
            }
        }
        composeRule.waitForIdle()
        val tags = listOf("quick_open", "quick_quests", "quick_alarms", "quick_hide", "quick_stop")
        tags.forEach { composeRule.onNodeWithTag(it).assertIsDisplayed() }
        composeRule.onNodeWithTag("quick_open").performClick()
        composeRule.onNodeWithTag("quick_quests").performClick()
        composeRule.onNodeWithTag("quick_alarms").performClick()
        composeRule.onNodeWithTag("quick_hide").performClick()
        composeRule.onNodeWithTag("quick_stop").performClick()
        assertEquals(BubbleQuickActions.order, clicks)
    }
}
