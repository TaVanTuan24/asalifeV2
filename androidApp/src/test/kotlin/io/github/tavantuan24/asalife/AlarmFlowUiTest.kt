package io.github.tavantuan24.asalife

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import java.util.Locale
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.TimeUnit
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class, qualifiers = "w411dp-h1400dp-xxhdpi")
class AlarmFlowUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
    }

    @After
    fun tearDown() {
        runCatching { composeRule.activityRule.scenario.close() }
        ApplicationProvider.getApplicationContext<TestAsaLifeApplication>().deleteDatabaseDir()
    }

    @Test
    fun createAndDelete_updatesTheList() {
        openAlarmsFromHome()
        composeRule.onNodeWithText("Chưa có báo thức. Đặt một giờ để bắt đầu ngày cùng Asa.").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("Đã đặt chính xác").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("add_alarm").performClick()
        composeRule.onNodeWithTag("save_alarm").performClick()
        composeRule.onNodeWithTag("consent_decline").performClick()
        composeRule.onNodeWithTag("save_alarm").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("alarm_empty").fetchSemanticsNodes().isEmpty() &&
                composeRule.onAllNodesWithTag("add_alarm").fetchSemanticsNodes().isNotEmpty()
        }
        // The next-alarm card shows 07:00 too; only the row opens the editor.
        composeRule.onNode(hasText("07:00") and hasClickAction()).performClick()
        composeRule.onNodeWithTag("delete_alarm").performClick()
        composeRule.onNodeWithTag("confirm_delete_alarm").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Chưa có báo thức. Đặt một giờ để bắt đầu ngày cùng Asa.").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun exactConsent_allowsDeclineAndBack_andNeverClaimsAnExactSchedule() {
        openAlarmsFromHome()
        composeRule.onNodeWithTag("alarm_status_toggle").performScrollTo().performClick()
        composeRule.onNodeWithTag("open_exact_consent").performScrollTo().performClick()
        composeRule.onNodeWithTag("consent_allow").assertIsDisplayed()
        composeRule.onNodeWithTag("consent_decline").assertIsDisplayed()
        composeRule.onNodeWithTag("consent_back").assertIsDisplayed()
        composeRule.onNodeWithTag("consent_back").performClick()
        assertEquals(true, composeRule.onAllNodesWithTag("add_alarm").fetchSemanticsNodes().isNotEmpty())
        assertEquals(true, composeRule.onAllNodesWithTag("alarm_status").fetchSemanticsNodes().isNotEmpty())
        composeRule.onNodeWithTag("alarm_status_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("open_exact_consent").performClick()
        composeRule.onNodeWithTag("consent_decline").performClick()
        assertEquals(0, composeRule.onAllNodesWithText("Đã đặt chính xác").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("alarm_status_toggle").performScrollTo().performClick()
        composeRule.onNodeWithTag("open_exact_consent").performScrollTo().performClick()
        composeRule.onNodeWithTag("consent_allow").performClick()
        assertEquals(0, composeRule.onAllNodesWithText("Đã đặt chính xác").fetchSemanticsNodes().size)
        assertEquals(true, composeRule.onAllNodesWithTag("consent_decline").fetchSemanticsNodes().isNotEmpty())
    }

    private fun openAlarmsFromHome() {
        val deadline = System.nanoTime() + 15_000_000_000L
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            try {
                composeRule.waitForIdle()
            } catch (_: androidx.test.espresso.AppNotIdleException) {
            }
            if (composeRule.onAllNodesWithTag("open_settings").fetchSemanticsNodes().isNotEmpty()) {
                val opened = runCatching {
                    composeRule.onNodeWithTag("tab_schedule").performClick()
                    composeRule.waitForIdle()
                    composeRule.onNodeWithTag("planner_alarms").performClick()
                }.isSuccess
                if (opened) return
            }
        }
        error("Home menu was not shown")
    }
}
