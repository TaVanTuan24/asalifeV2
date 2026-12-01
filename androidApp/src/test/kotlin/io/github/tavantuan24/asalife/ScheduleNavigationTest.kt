package io.github.tavantuan24.asalife

import android.provider.Settings
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday
import kotlin.test.assertTrue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.fixtures.CompleteProfileApplication
import io.github.tavantuan24.asalife.fixtures.PausedCharacterMotion
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Rule
import org.junit.Test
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

    /** Outer rule: scale is 0 before MainActivity composes the character. */
    @get:Rule(order = -100)
    val pausedMotion = PausedCharacterMotion()

    @After
    fun tearDown() {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        runCatching { composeRule.activityRule.scenario.close() }
        app.deleteDatabaseDir()
    }

    @Test
    fun homeShortcut_opensScheduleInsideTheLabelledPlannerTab() {
        waitForTag("open_settings")
        composeRule.onNodeWithTag("tab_schedule").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_home").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_quests").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_corner").assertIsDisplayed()
        composeRule.wp4OpenSchedule()
        waitForTag("schedule_grid")
        composeRule.onNodeWithTag("schedule_root").assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_grid_header_MONDAY").assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_grid_header_SUNDAY").assertIsDisplayed()
        composeRule.onAllNodesWithTag("schedule_previous_week").assertCountEquals(0)
        composeRule.onAllNodesWithTag("schedule_next_week").assertCountEquals(0)
        composeRule.onNodeWithTag("tab_schedule").assertIsDisplayed()
        composeRule.onNodeWithTag("planner_schedule").assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_add").assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_back").performClick()
        waitForTag("open_settings")
        composeRule.onNodeWithTag("tab_home").assertIsDisplayed()
    }

    @Test fun back_closesTheScheduleEditorAndStaysInPlanner() {
        check(
            Settings.Global.getFloat(
                composeRule.activity.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
            ) == 0f,
        ) { "character motion was left running" }
        waitForTag("open_settings")
        composeRule.wp4OpenSchedule()
        waitForTag("schedule_grid")
        composeRule.onNodeWithTag("schedule_add").performClick()
        waitForTag("schedule_editor_title")
        composeRule.onAllNodesWithTag("planner_schedule").assertCountEquals(0)
        composeRule.onAllNodesWithTag("planner_alarms").assertCountEquals(0)
        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        composeRule.waitForIdle()
        ShadowLooper.idleMainLooper()
        waitForTag("schedule_grid")
        composeRule.onAllNodesWithTag("schedule_editor_title").assertCountEquals(0)
        composeRule.onNodeWithTag("planner_schedule").assertIsDisplayed()
        composeRule.onAllNodesWithTag("open_settings").assertCountEquals(0)
        composeRule.onNodeWithTag("tab_home").performClick()
        waitForTag("open_settings")
        composeRule.onNodeWithTag("tab_schedule").performClick()
        waitForTag("schedule_grid")
    }

    @Test
    @Config(
        sdk = [36],
        application = CompleteProfileApplication::class,
        qualifiers = "w411dp-h1400dp-xxhdpi",
        fontScale = 1.6f,
    )
    fun largeText_keepsGridAndActionsAccessible() {
        waitForTag("open_settings")
        composeRule.wp4OpenSchedule()
        waitForTag("schedule_grid")
        composeRule.onNodeWithTag("schedule_grid_header_FRIDAY").assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_add").assertIsDisplayed()
    }

    @Test
    fun narrowWeekGrid_headerAndBodyStayAligned() {
        waitForTag("open_settings")
        composeRule.wp4OpenSchedule()
        waitForTag("schedule_grid")
        assertDaysAligned("at rest")
        val before = composeRule.onNodeWithTag("schedule_grid_day_MONDAY").getUnclippedBoundsInRoot().left
        // 360dp leaves under 48dp per day, so the days scroll sideways; header and body move together.
        composeRule.onNodeWithTag("schedule_grid_days").performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        val after = composeRule.onNodeWithTag("schedule_grid_day_MONDAY").getUnclippedBoundsInRoot().left
        assertTrue(after < before - 1.dp, "days did not scroll: $before -> $after")
        assertDaysAligned("scrolled")
        composeRule.onNodeWithTag("schedule_grid_header_SUNDAY").assertIsDisplayed()
    }

    private fun assertDaysAligned(label: String) {
        ScheduleWeekday.entries.forEach { day ->
            val head = composeRule.onNodeWithTag("schedule_grid_header_" + day.name).getUnclippedBoundsInRoot()
            val body = composeRule.onNodeWithTag("schedule_grid_day_" + day.name).getUnclippedBoundsInRoot()
            assertTrue((head.left - body.left).value in -1f..1f && (head.right - body.right).value in -1f..1f, "$day misaligned $label: $head / $body")
            assertTrue(body.right - body.left >= 47.dp, "$day narrower than a target $label: $body")
        }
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
