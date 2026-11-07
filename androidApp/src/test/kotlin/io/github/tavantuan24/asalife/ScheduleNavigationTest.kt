package io.github.tavantuan24.asalife

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.fixtures.CompleteProfileApplication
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
@Config(sdk = [36], application = CompleteProfileApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class ScheduleNavigationTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @After
    fun tearDown() {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        runCatching { composeRule.activityRule.scenario.close() }
        app.deleteDatabaseDir()
    }

    @Test
    fun homeTab_opensTheWeeklySchedule() {
        waitForTag("tab_schedule")
        composeRule.onNodeWithTag("tab_schedule").performClick()
        waitForTag("schedule_empty")
        waitForTag("schedule_grid")
        composeRule.onNodeWithTag("schedule_root").assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_empty").assertIsDisplayed()
    }

    @Test
    @Config(
        sdk = [36],
        application = CompleteProfileApplication::class,
        qualifiers = "w411dp-h1400dp-xxhdpi",
        fontScale = 1.6f,
    )
    fun largeText_usesTheAgendaInsteadOfTheGrid() {
        waitForTag("tab_schedule")
        composeRule.onNodeWithTag("tab_schedule").performClick()
        waitForTag("schedule_agenda")
        composeRule.onNodeWithTag("schedule_agenda").assertIsDisplayed()
    }

    private fun waitForTag(tag: String) {
        val deadline = System.nanoTime() + 15_000_000_000L
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            if (composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()) return
        }
        error("Missing tag $tag")
    }
}
