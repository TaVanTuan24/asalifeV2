package io.github.tavantuan24.asalife

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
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
        composeRule.wp4IdleUntil("alarm_empty")
        composeRule.onNodeWithTag("alarm_empty").assertIsDisplayed()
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
            composeRule.onAllNodesWithTag("alarm_empty").fetchSemanticsNodes().isNotEmpty()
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
        // The sheet sat over the list, so the open status section is still open.
        composeRule.onNodeWithTag("alarm_status_toggle").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "expanded"),
        )
        composeRule.onNodeWithTag("open_exact_consent").performScrollTo().performClick()
        composeRule.onNodeWithTag("consent_decline").performClick()
        assertEquals(0, composeRule.onAllNodesWithText("Đã đặt chính xác").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("open_exact_consent").performScrollTo().performClick()
        composeRule.onNodeWithTag("consent_allow").performClick()
        assertEquals(0, composeRule.onAllNodesWithText("Đã đặt chính xác").fetchSemanticsNodes().size)
        assertEquals(true, composeRule.onAllNodesWithTag("consent_decline").fetchSemanticsNodes().isNotEmpty())
    }

    /** The shared helper retries only "app not idle" and waits for the alarm list itself. */
    private fun openAlarmsFromHome() = composeRule.wp4OpenAlarms()
}
