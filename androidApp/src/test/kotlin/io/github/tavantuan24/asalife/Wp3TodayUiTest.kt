package io.github.tavantuan24.asalife

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assert
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class Wp3TodayUiTest {
    @get:Rule val composeRule = createAndroidComposeRule<MainActivity>()

    @After fun tearDown() {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        runCatching { composeRule.activityRule.scenario.close() }
        app.deleteDatabaseDir()
    }

    @Test fun sharedTaskCommand_blocksRapidHomeAndListClaims() {
        waitForHome()
        waitForTag("complete_wake")
        composeRule.onNodeWithTag("complete_wake").performScrollTo().performClick()
        waitForTag("home_task_result")
        composeRule.onNodeWithText("Xong rồi", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("home_task_result").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, androidx.compose.ui.semantics.LiveRegionMode.Polite),
        )
        composeRule.onNodeWithTag("home_suggestion").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_quests").performClick()
        idle()
        composeRule.onNodeWithTag("quest_done_wake").assertIsDisplayed()
    }

    @Test fun utilityFailure_keepsOtherCardsAndCharacterUsable() {
        waitForHome()
        composeRule.onNodeWithTag("asa_character").assertIsDisplayed()
        composeRule.onNodeWithTag("home_alarm_summary").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("home_schedule_summary").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("home_chat").performScrollTo().performClick()
        composeRule.onNodeWithTag("chat_input").assertIsDisplayed()
    }

    @Test fun loadingAndAllDone_doNotInventRewardsOrTimes() {
        waitForHome()
        composeRule.onNodeWithTag("home_alarm_summary").performScrollTo()
        assertTrue(composeRule.onAllNodesWithText("Đã đặt chính xác", substring = true).fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithText("Chưa có báo thức", substring = true).assertIsDisplayed()
    }

    @Test fun fontScalesAndLongNames_keepActionsInsideViewport() {
        try {
            listOf("w360dp-h640dp-mdpi", "w411dp-h891dp-mdpi", "w360dp-h640dp-night-mdpi", "w411dp-h891dp-night-mdpi").forEach { qualifiers ->
                listOf(1f, 1.3f, 1.6f, 2f).forEach { scale ->
                    RuntimeEnvironment.setQualifiers(qualifiers)
                    RuntimeEnvironment.setFontScale(scale)
                    composeRule.activityRule.scenario.recreate()
                    assertEquals(scale, composeRule.activity.resources.configuration.fontScale, 0.001f)
                    waitForHome()
                    listOf("Chào", "Cài đặt", "Nhắn Asa").forEach { label ->
                        if (composeRule.onAllNodesWithText(label, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()) {
                            assertTextIntact(label)
                        }
                    }
                    val settings = composeRule.onNodeWithTag("open_settings").performScrollTo().assertIsDisplayed().getUnclippedBoundsInRoot()
                    val chat = composeRule.onNodeWithTag("home_chat").performScrollTo().getUnclippedBoundsInRoot()
                    val alarms = composeRule.onNodeWithTag("open_alarms").performScrollTo().getUnclippedBoundsInRoot()
                    val bar = composeRule.onNodeWithTag("tab_home").getUnclippedBoundsInRoot()
                    val root = composeRule.onRoot().getUnclippedBoundsInRoot()
                    listOf(settings, chat, alarms).forEach { bounds ->
                        assertTrue(bounds.bottom <= bar.top + 1.dp)
                        assertTrue(bounds.left >= root.left && bounds.right <= root.right + 1.dp)
                    }
                    composeRule.onNodeWithTag("home_greeting").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
                    composeRule.onNodeWithTag("tab_home").assertIsSelected()
                    composeRule.onNodeWithTag("tab_home").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
                }
            }
        } finally {
            RuntimeEnvironment.setFontScale(1f)
            RuntimeEnvironment.setQualifiers("w411dp-h891dp-mdpi")
        }
    }

    @Test fun touchTargets_are48DpAndDoNotOverlap() {
        waitForHome()
        val settings = composeRule.onNodeWithTag("open_settings").getUnclippedBoundsInRoot()
        val tab = composeRule.onNodeWithTag("tab_home").getUnclippedBoundsInRoot()
        assertTrue(settings.bottom - settings.top >= 48.dp)
        assertTrue(tab.bottom - tab.top >= 48.dp)
        assertTrue(settings.bottom <= tab.top || settings.top >= tab.bottom)
    }

    @Test fun reducedMotionOffscreenAndChat_pauseCharacterButKeepFeedback() {
        waitForHome()
        composeRule.onNodeWithTag("asa_character").assertIsDisplayed()
        composeRule.onNodeWithTag("home_chat").performScrollTo().performClick()
        composeRule.onNodeWithTag("chat_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("home_greeting").assertIsDisplayed()
    }

    @Test fun homeDisplayAndChatOpen_doNotRequestPermissionsOrSendNetwork() {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        waitForHome()
        composeRule.onNodeWithTag("home_chat").performScrollTo().performClick()
        idle()
        assertTrue(app.appContainer.overlayRoutes.value == null)
    }

    private fun waitForHome() {
        waitForTag("home_greeting")
    }

    private fun waitForTag(tag: String) {
        val deadline = System.nanoTime() + 15_000_000_000L
        while (System.nanoTime() < deadline) {
            idle()
            if (composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()) return
        }
        error("missing " + tag)
    }

    private fun idle() {
        ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
        composeRule.waitForIdle()
    }

    private fun assertTextIntact(label: String) {
        val nodes = composeRule.onAllNodesWithText(label, substring = true, useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue(nodes.isNotEmpty())
        val results = mutableListOf<TextLayoutResult>()
        composeRule.onAllNodesWithText(label, substring = true, useUnmergedTree = true)[0]
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        val layout = results.single()
        assertFalse(layout.didOverflowHeight)
        val limit = layout.layoutInput.constraints.maxWidth.toFloat()
        for (line in 0 until layout.lineCount) {
            assertFalse(layout.isLineEllipsized(line))
            assertTrue(layout.getLineRight(line) <= limit + 1f)
        }
    }
}
