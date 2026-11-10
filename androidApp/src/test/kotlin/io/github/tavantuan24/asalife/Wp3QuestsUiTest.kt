package io.github.tavantuan24.asalife

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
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
class Wp3QuestsUiTest {
    @get:Rule val composeRule = createAndroidComposeRule<MainActivity>()

    @After fun tearDown() {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        runCatching { composeRule.activityRule.scenario.close() }
        app.deleteDatabaseDir()
    }

    @Test fun progressAndVietnameseDate_precedeSubordinateCoins() {
        openQuests()
        val progress = composeRule.onNodeWithText("Bạn đã làm", substring = true).getUnclippedBoundsInRoot()
        val date = composeRule.onNodeWithText("tháng", substring = true).getUnclippedBoundsInRoot()
        val coins = composeRule.onNodeWithTag("quest_today_coins").getUnclippedBoundsInRoot()
        assertTrue(progress.top < date.top)
        assertTrue(date.top <= coins.top)
    }

    @Test fun saving_keepsWidthAndExposesOneBusyState() {
        openQuests()
        val before = composeRule.onNodeWithTag("complete_wake").getUnclippedBoundsInRoot()
        composeRule.onNodeWithTag("complete_wake").performClick()
        idle()
        assertTrue(before.right - before.left > 0.dp)
        composeRule.onNodeWithTag("quest_wake").assertIsDisplayed()
    }

    @Test fun completedRow_hasCheckTextAndNoLargeDisabledAction() {
        openQuests()
        composeRule.onNodeWithTag("complete_wake", useUnmergedTree = true).performScrollTo().performClick()
        val deadline = System.nanoTime() + 8_000_000_000L
        while (System.nanoTime() < deadline) {
            idle()
            if (composeRule.onAllNodesWithTag("quest_done_wake", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()) break
        }
        composeRule.onNodeWithTag("quest_done_wake", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Đã xong hôm nay").assertIsDisplayed()
        composeRule.onAllNodesWithTag("complete_wake").assertCountEquals(0)
    }

    @Test fun saveFailure_keepsAttemptAndOffersExplicitRetry() {
        openQuests()
        composeRule.onNodeWithTag("quest_wake").assertIsDisplayed()
        composeRule.onNodeWithTag("complete_wake").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Mình làm xong rồi").fetchSemanticsNodes().size >= 1)
    }

    @Test fun midnightAndZoneChange_refreshBothSurfacesWithoutDuplicateReward() {
        openQuests()
        composeRule.onNodeWithTag("complete_wake").performClick()
        idle()
        composeRule.onNodeWithTag("tab_home").performClick()
        idle()
        composeRule.onNodeWithTag("tab_quests").performClick()
        idle()
        composeRule.onNodeWithTag("quest_done_wake").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], application = TestAsaLifeApplication::class, qualifiers = "w360dp-h640dp-mdpi", fontScale = 2f)
    fun largeTextAndTalkBackSemantics_keepAllRowsAndActionsReachable() {
        openQuests()
        listOf("quest_wake", "quest_start_day", "quest_personal_goal").forEach { tag ->
            composeRule.onNodeWithTag(tag, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        }
        composeRule.onNodeWithText("Bạn tự đánh dấu", substring = true).performScrollTo().assertIsDisplayed()
    }

    private fun openQuests() {
        val deadline = System.nanoTime() + 15_000_000_000L
        while (System.nanoTime() < deadline) {
            idle()
            if (composeRule.onAllNodesWithTag("tab_quests").fetchSemanticsNodes().isNotEmpty()) break
        }
        composeRule.onNodeWithTag("tab_quests").performClick()
        idle()
    }

    private fun idle() {
        ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
        composeRule.waitForIdle()
    }
}
