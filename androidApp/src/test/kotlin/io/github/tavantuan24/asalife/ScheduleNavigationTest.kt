package io.github.tavantuan24.asalife

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.IdlingPolicies
import io.github.tavantuan24.asalife.fixtures.CompleteProfileApplication
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = CompleteProfileApplication::class, qualifiers = "w360dp-h800dp-xxhdpi")
class ScheduleNavigationTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    /**
     * Compose confirms idle twice inside Espresso's master budget. The first
     * pass can spend the default minute, so the second pass never runs.
     * Restore the default afterwards; a longer budget makes ShadowLooper.idle
     * drain for minutes in later tests.
     */
    @get:Rule(order = 0)
    val idleBudget = object : TestWatcher() {
        override fun starting(description: Description) {
            IdlingPolicies.setMasterPolicyTimeout(3, TimeUnit.MINUTES)
        }

        override fun finished(description: Description) {
            IdlingPolicies.setMasterPolicyTimeout(60, TimeUnit.SECONDS)
        }
    }

    @After
    fun tearDown() {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        runCatching { composeRule.activityRule.scenario.close() }
        app.deleteDatabaseDir()
    }

    @Test
    fun homeShortcut_opensScheduleInsideTheLabelledPlannerTab() {
        waitForTag("home_greeting")
        composeRule.onNodeWithTag("tab_schedule").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_home").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_quests").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_corner").assertIsDisplayed()
        composeRule.wp4OpenSchedule()
        waitForTag("schedule_day_list")
        waitForTag("schedule_empty")
        composeRule.onNodeWithTag("schedule_root").assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_day_MONDAY").assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_day_SUNDAY").assertIsDisplayed()
        composeRule.onAllNodesWithTag("schedule_previous_week").assertCountEquals(0)
        composeRule.onAllNodesWithTag("schedule_next_week").assertCountEquals(0)
        composeRule.onNodeWithTag("tab_schedule").assertIsDisplayed()
        composeRule.onNodeWithTag("planner_schedule").assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_add").performClick()
        waitForTag("schedule_add_methods")
        composeRule.onAllNodesWithTag("schedule_phrase_method").assertCountEquals(0)
        composeRule.onNodeWithTag("schedule_manual").assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_ai_cancel").performClick()
        composeRule.waitForIdle()
        ShadowLooper.idleMainLooper()
        composeRule.onAllNodesWithTag("schedule_add_methods").assertCountEquals(0)
        composeRule.onNodeWithTag("schedule_back").performClick()
        waitForTag("home_greeting")
        composeRule.onNodeWithTag("tab_home").assertIsDisplayed()
    }

    @Test fun back_closesTheScheduleSheetAndStaysInPlanner() {
        val policy = IdlingPolicies.getMasterIdlingPolicy()
        check(policy.idleTimeoutUnit.toMillis(policy.idleTimeout) >= 180_000L) {
            "master idle budget was " + policy.idleTimeout + " " + policy.idleTimeoutUnit
        }
        waitForTag("home_greeting")
        composeRule.wp4OpenSchedule()
        waitForTag("schedule_day_list")
        composeRule.onNodeWithTag("schedule_add").performClick()
        waitForTag("schedule_add_methods")
        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        composeRule.waitForIdle()
        ShadowLooper.idleMainLooper()
        composeRule.onAllNodesWithTag("schedule_add_methods").assertCountEquals(0)
        composeRule.onNodeWithTag("schedule_day_list").assertIsDisplayed()
        composeRule.onNodeWithTag("planner_schedule").assertIsDisplayed()
        composeRule.onAllNodesWithTag("home_greeting").assertCountEquals(0)
        composeRule.onNodeWithTag("tab_home").performClick()
        waitForTag("home_greeting")
        composeRule.onNodeWithTag("tab_schedule").performClick()
        waitForTag("schedule_day_list")
        composeRule.onAllNodesWithTag("schedule_add_methods").assertCountEquals(0)
    }

    @Test
    @Config(
        sdk = [36],
        application = CompleteProfileApplication::class,
        qualifiers = "w411dp-h1400dp-xxhdpi",
        fontScale = 1.6f,
    )
    fun largeText_keepsExplicitDayAndWeekListsAccessible() {
        waitForTag("home_greeting")
        composeRule.wp4OpenSchedule()
        waitForTag("schedule_day_list")
        composeRule.onNodeWithTag("schedule_view_day").assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_view_week").performClick()
        waitForTag("schedule_week_list")
        composeRule.onNodeWithTag("schedule_view_day").performClick()
        waitForTag("schedule_day_list")
        composeRule.onAllNodesWithTag("schedule_grid").assertCountEquals(0)
        composeRule.onAllNodesWithTag("schedule_ai").assertCountEquals(0)
        composeRule.onNodeWithTag("schedule_add").assertIsDisplayed()
    }

    private fun waitForTag(tag: String) {
        val deadline = System.nanoTime() + 15_000_000_000L
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            try {
                composeRule.waitForIdle()
            } catch (_: androidx.test.espresso.AppNotIdleException) {
            }
            if (composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()) return
        }
        val route = composeRule.activity.navController?.currentDestination?.route
        error("Missing tag $tag (route=$route)")
    }
}
