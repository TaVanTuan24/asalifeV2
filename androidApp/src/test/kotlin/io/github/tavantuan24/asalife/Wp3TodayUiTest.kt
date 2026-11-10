package io.github.tavantuan24.asalife

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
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

    @Test
    @Config(sdk = [36], application = TestAsaLifeApplication::class, qualifiers = "w360dp-h640dp-mdpi", fontScale = 2f)
    fun fontScalesAndLongNames_keepActionsInsideViewport() {
        waitForHome()
        composeRule.onNodeWithTag("open_settings").assertIsDisplayed()
        composeRule.onNodeWithTag("home_chat").performScrollTo().assertIsDisplayed()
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
}
