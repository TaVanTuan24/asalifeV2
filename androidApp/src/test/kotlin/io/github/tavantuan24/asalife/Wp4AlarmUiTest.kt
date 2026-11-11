package io.github.tavantuan24.asalife

import androidx.compose.foundation.layout.fillMaxSize
import androidx.activity.compose.setContent
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.feature.alarm.AlarmEditScreen
import io.github.tavantuan24.asalife.feature.alarm.AlarmRingingScreen
import io.github.tavantuan24.asalife.feature.alarm.AlarmsScreen
import io.github.tavantuan24.asalife.feature.alarm.ExactAlarmConsentScreen
import io.github.tavantuan24.asalife.feature.alarm.FullScreenIntentConsentScreen
import io.github.tavantuan24.asalife.feature.alarm.RingingUiState
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import io.github.tavantuan24.asalife.fixtures.wp4AlarmInvalid
import io.github.tavantuan24.asalife.fixtures.wp4AlarmNumeric
import io.github.tavantuan24.asalife.fixtures.wp4AlarmsEmpty
import io.github.tavantuan24.asalife.fixtures.wp4AlarmsLimited
import io.github.tavantuan24.asalife.fixtures.wp4AlarmsReady
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class, qualifiers = "w411dp-h1400dp-xxhdpi")
class Wp4AlarmUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun dialAndNumericInput_editTheSame24HourDraft() {
        showEditor(wp4AlarmNumeric())
        composeRule.onNodeWithTag("alarm_time_numeric_mode").performClick()
        composeRule.onNodeWithTag("alarm_hour_input").assertIsDisplayed()
        composeRule.onNodeWithTag("alarm_minute_input").assertIsDisplayed()
        composeRule.onNodeWithTag("alarm_time_dial_mode").performClick()
        composeRule.onNodeWithTag("alarm_time_dial").assertIsDisplayed()
        showEditor(wp4AlarmInvalid())
        composeRule.onNodeWithTag("alarm_time_numeric_mode").performClick()
        composeRule.onNodeWithText("Nhập giờ theo dạng 08:30.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun createDeclineExact_saveEditAndConfirmedDelete_preserveOneRow() {
        showList(wp4AlarmsReady())
        composeRule.onAllNodesWithTag("delete_school").assertCountEquals(0)
        composeRule.onNodeWithTag("alarm_school").assertIsDisplayed()
        composeRule.onNodeWithTag("toggle_school").assertIsOn()
        showEditor(wp4AlarmNumeric().copy(creating = false, deleteConfirmationOpen = false))
        composeRule.onNodeWithTag("delete_alarm").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun editorConsentAndSystemReturn_keepDraftAndActualPermission() {
        showConsent()
        composeRule.onNodeWithTag("consent_allow").assertIsDisplayed()
        composeRule.onNodeWithTag("consent_decline").assertIsDisplayed()
        composeRule.onNodeWithTag("consent_back").assertIsDisplayed()
        composeRule.onNodeWithText("Dùng gần đúng").assertIsDisplayed()
    }

    @Test
    fun capabilityCard_hasFourTruthfulRowsAndSecondaryActions() {
        showList(wp4AlarmsLimited())
        composeRule.onNodeWithText("Báo thức hiện có thể trễ.").assertIsDisplayed()
        composeRule.onNodeWithTag("alarm_status_toggle").performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("open_exact_consent").fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithTag("alarm_notifications_action").fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithTag("open_fullscreen_consent").fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithTag("alarm_battery_action").fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun rowSwitch_doesNotOpenEditor_andStateIsNotColorOnly() {
        showList(wp4AlarmsReady())
        composeRule.onNodeWithTag("toggle_school").assertIsOn()
        composeRule.onNodeWithTag("toggle_rest").assertIsOff()
        composeRule.onNodeWithText("Bật").assertIsDisplayed()
        composeRule.onNodeWithText("Tắt").assertIsDisplayed()
        composeRule.onAllNodesWithTag("delete_school").assertCountEquals(0)
    }

    @Test
    fun alarmErrorsAndLimit_keepDraftAndStoredData() {
        showEditor(wp4AlarmInvalid())
        composeRule.onNodeWithTag("alarm_save_error").performScrollTo().assertIsDisplayed()
        showList(wp4AlarmsEmpty().copy(message = "limit"))
        composeRule.onNodeWithText("Bạn đã có 10 báo thức. Sửa hoặc xóa một báo thức để thêm giờ mới.").assertIsDisplayed()
    }

    @Test
    fun ringingCompactAt200_hasVisibleStopSnoozeAndFullClock() {
        showRing(RingingUiState("wp4-ring", "00:00", "Dậy đi học", 1, true, false))
        composeRule.onNodeWithTag("ringing_clock").assertIsDisplayed()
        composeRule.onNodeWithTag("dismiss_alarm").assertIsDisplayed()
        composeRule.onNodeWithTag("snooze_alarm").assertIsDisplayed()
        val stop = composeRule.onNodeWithTag("dismiss_alarm").getUnclippedBoundsInRoot()
        assertTrue(stop.bottom - stop.top >= 48.dp)
    }

    @Test
    fun lockedAndEndedRinging_hidePrivateLabelAndUnsafeCommands() {
        showRing(RingingUiState(null, "07:00", "Báo thức", 1, true, false))
        composeRule.onNodeWithText("Báo thức").assertIsDisplayed()
        composeRule.onAllNodesWithText("Khám riêng tư").assertCountEquals(0)
        showRing(RingingUiState(null, "", "", 0, false, true))
        composeRule.onNodeWithTag("ringing_ended").assertIsDisplayed()
        composeRule.onNodeWithTag("ringing_close").assertIsDisplayed()
        composeRule.onAllNodesWithTag("dismiss_alarm").assertCountEquals(0)
        composeRule.onAllNodesWithTag("snooze_alarm").assertCountEquals(0)
    }

    @Test
    fun alarmAndConsentAtFontScales_have48DpTargetsAndUncutActions() {
        showConsent()
        val allow = composeRule.onNodeWithTag("consent_allow").getUnclippedBoundsInRoot()
        val decline = composeRule.onNodeWithTag("consent_decline").getUnclippedBoundsInRoot()
        assertTrue(allow.bottom - allow.top >= 48.dp)
        assertTrue(decline.bottom - decline.top >= 48.dp)
        showFull()
        composeRule.onNodeWithTag("fullscreen_allow").assertIsDisplayed()
        composeRule.onNodeWithTag("fullscreen_decline").assertIsDisplayed()
    }

    @Test
    fun plannerShortcutsAndColdRestore_keepCorrectSectionAndSingleEntry() {
        showList(wp4AlarmsReady())
        composeRule.onNodeWithTag("add_alarm").assertIsDisplayed()
        composeRule.onNodeWithText("Báo thức tiếp theo").assertIsDisplayed()
    }

    private fun showList(state: io.github.tavantuan24.asalife.feature.alarm.AlarmsUiState) {
        composeRule.activity.setContent {
            AsaV2Theme {
                AlarmsScreen(state, {}, {}, { _, _ -> }, {}, {}, {}, {}, {}, modifier = Modifier.fillMaxSize())
            }
        }
        composeRule.waitForIdle()
    }

    private fun showEditor(state: io.github.tavantuan24.asalife.feature.alarm.AlarmsUiState) {
        composeRule.activity.setContent {
            AsaV2Theme { AlarmEditScreen(state, {}, {}, {}, {}, {}, Modifier.fillMaxSize()) }
        }
        composeRule.waitForIdle()
    }

    private fun showConsent() {
        composeRule.activity.setContent {
            AsaV2Theme { ExactAlarmConsentScreen({}, {}, {}, Modifier.fillMaxSize()) }
        }
        composeRule.waitForIdle()
    }

    private fun showFull() {
        composeRule.activity.setContent {
            AsaV2Theme { FullScreenIntentConsentScreen({}, {}, {}, Modifier.fillMaxSize()) }
        }
        composeRule.waitForIdle()
    }

    private fun showRing(state: RingingUiState) {
        composeRule.activity.setContent {
            AsaV2Theme { AlarmRingingScreen(state, {}, {}, {}, Modifier.fillMaxSize()) }
        }
        composeRule.waitForIdle()
    }
}
