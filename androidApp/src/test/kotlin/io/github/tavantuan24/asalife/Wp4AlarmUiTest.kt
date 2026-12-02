package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.app.Planner
import io.github.tavantuan24.asalife.feature.alarm.AlarmRingingScreen
import io.github.tavantuan24.asalife.feature.alarm.RingingUiState
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class, qualifiers = "w411dp-h1400dp-xxhdpi")
class Wp4AlarmUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @After
    fun tearDown() {
        RuntimeEnvironment.setFontScale(1f)
        RuntimeEnvironment.setQualifiers("w411dp-h1400dp-xxhdpi")
        runCatching { composeRule.activityRule.scenario.close() }
        ApplicationProvider.getApplicationContext<TestAsaLifeApplication>().deleteDatabaseDir()
    }

    @Test
    fun dialAndNumericInput_editTheSame24HourDraft() {
        composeRule.wp4OpenAlarms()
        composeRule.wp4WaitEnabled("add_alarm")
        composeRule.onNodeWithTag("add_alarm").performClick()
        composeRule.wp4IdleUntil("save_alarm")
        composeRule.onNodeWithTag("alarm_time_numeric_mode").performClick()
        composeRule.onNodeWithTag("alarm_hour_input").assertIsDisplayed()
        composeRule.onNodeWithTag("alarm_minute_input").assertIsDisplayed()
        composeRule.onNodeWithTag("alarm_hour_input").performTextReplacement("24")
        composeRule.onNodeWithTag("alarm_minute_input").performTextReplacement("6")
        composeRule.onNodeWithTag("save_alarm").performClick()
        composeRule.wp4IdleUntil("alarm_save_error")
        composeRule.wp4Live("alarm_save_error")
        assertEquals(0, composeRule.wp4Alarms().size)
        composeRule.onNodeWithTag("alarm_time_dial_mode").performClick()
        composeRule.onNodeWithTag("alarm_time_wheel").assertIsDisplayed()
        composeRule.onNodeWithTag("alarm_time_numeric_mode").performClick()
        composeRule.onNodeWithTag("alarm_hour_input").performTextReplacement("07")
        composeRule.onNodeWithTag("alarm_minute_input").performTextReplacement("00")
        composeRule.onNodeWithTag("save_alarm").performClick()
        composeRule.wp4IdleUntil("consent_decline")
        assertEquals(0, composeRule.wp4Alarms().size)
    }

    @Test
    fun wheelTap_appliesTheHourAtOnce_withoutAConfirmStep() {
        composeRule.wp4OpenAlarms()
        composeRule.wp4WaitEnabled("add_alarm")
        composeRule.onNodeWithTag("add_alarm").performClick()
        composeRule.wp4IdleUntil("save_alarm")
        composeRule.onNodeWithTag("alarm_time_dial_mode").performClick()
        composeRule.onNodeWithTag("alarm_wheel_hour_8").performClick()
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("alarm_time_dial_confirm").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("alarm_time_numeric_mode").performClick()
        composeRule.onNodeWithTag("alarm_hour_input").assertTextContains("08")
        composeRule.onNodeWithTag("alarm_minute_input").assertTextContains("00")
    }

    @Test
    fun createDeclineExact_saveEditAndConfirmedDelete_preserveOneRow() {
        composeRule.wp4OpenAlarms()
        composeRule.wp4WaitEnabled("add_alarm")
        composeRule.onNodeWithTag("add_alarm").performClick()
        composeRule.wp4IdleUntil("save_alarm")
        composeRule.onNodeWithTag("alarm_label").performTextReplacement("Dậy đi học")
        composeRule.onNodeWithTag("alarm_asa_wake_up").performScrollTo().assertIsOff().performClick()
        composeRule.onNodeWithTag("alarm_weather_city").performScrollTo().performTextReplacement("Đà Nẵng")
        composeRule.onNodeWithTag("save_alarm").performClick()
        composeRule.wp4IdleUntil("consent_decline")
        composeRule.onNodeWithTag("consent_decline").performClick()
        composeRule.wp4IdleUntil("save_alarm")
        composeRule.onNodeWithText("Dậy đi học").assertIsDisplayed()
        composeRule.onNodeWithTag("save_alarm").performClick()
        composeRule.wp4IdleUntil("add_alarm")
        val stored = composeRule.wp4Alarms().single()
        assertEquals("Dậy đi học", stored.label)
        assertTrue(stored.asaWakeUp)
        assertEquals("Đà Nẵng", stored.weatherCity)
        // The list row arrives through Room's flow, which waitForIdle does not track.
        composeRule.waitUntil(10_000) { composeRule.onAllNodesWithTag("alarm_" + stored.id).fetchSemanticsNodes().isNotEmpty() }
        composeRule.onNodeWithTag("alarm_" + stored.id).performClick()
        composeRule.wp4IdleUntil("save_alarm")
        composeRule.onNodeWithTag("alarm_asa_wake_up").performScrollTo().assertIsOn().performClick()
        composeRule.onNodeWithTag("alarm_label").performScrollTo().performTextReplacement("Đã sửa")
        composeRule.onNodeWithTag("save_alarm").performClick()
        composeRule.wp4IdleUntil("add_alarm")
        val edited = composeRule.wp4Alarms().single()
        assertEquals(stored.id, edited.id)
        assertEquals("Đã sửa", edited.label)
        assertFalse(edited.asaWakeUp)
        composeRule.onNodeWithTag("alarm_" + edited.id).performClick()
        composeRule.onNodeWithTag("delete_alarm").performClick()
        composeRule.onNodeWithTag("confirm_delete_alarm").performClick()
        composeRule.wp4IdleUntil("alarm_empty")
        assertEquals(0, composeRule.wp4Alarms().size)
    }

    @Test
    fun editorConsentAndSystemReturn_keepDraftAndActualPermission() {
        composeRule.wp4OpenAlarms()
        composeRule.wp4WaitEnabled("add_alarm")
        composeRule.onNodeWithTag("add_alarm").performClick()
        composeRule.wp4IdleUntil("alarm_label")
        composeRule.onNodeWithTag("alarm_label").performTextReplacement("Nháp")
        composeRule.onNodeWithTag("save_alarm").performClick()
        composeRule.wp4IdleUntil("consent_allow")
        composeRule.onNodeWithTag("consent_back").performClick()
        composeRule.wp4IdleUntil("alarm_label")
        composeRule.onNodeWithText("Nháp").assertIsDisplayed()
        assertEquals(0, composeRule.wp4Alarms().size)
        composeRule.onNodeWithTag("save_alarm").performClick()
        composeRule.wp4IdleUntil("consent_decline")
        composeRule.onNodeWithTag("consent_decline").performClick()
        composeRule.wp4IdleUntil("alarm_label")
        assertEquals(0, composeRule.wp4Alarms().size)
        composeRule.activityRule.scenario.recreate()
        composeRule.wp4IdleUntil("alarm_label")
        composeRule.onNodeWithText("Nháp").assertIsDisplayed()
        assertEquals(0, composeRule.wp4Alarms().size)
        assertEquals(0, composeRule.onAllNodesWithTag("consent_allow").fetchSemanticsNodes().size)
    }

    @Test
    fun capabilityCard_hasFourTruthfulRowsAndSecondaryActions() {
        composeRule.wp4OpenAlarms()
        assertEquals(0, composeRule.onAllNodesWithTag("consent_allow").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("alarm_status_toggle").performClick()
        composeRule.waitForIdle()
        listOf("open_exact_consent", "alarm_notifications_action", "open_fullscreen_consent", "alarm_battery_action").forEach {
            composeRule.onNodeWithTag(it).assertIsDisplayed()
        }
        composeRule.onNodeWithTag("open_exact_consent").performClick()
        composeRule.wp4IdleUntil("consent_decline")
        composeRule.onNodeWithTag("consent_back").performClick()
        composeRule.wp4IdleUntil("add_alarm")
        assertEquals(0, composeRule.wp4Alarms().size)
    }

    @Test
    fun rowSwitch_doesNotOpenEditor_andStateIsNotColorOnly() {
        composeRule.wp4OpenAlarms()
        composeRule.wp4WaitEnabled("add_alarm")
        composeRule.onNodeWithTag("add_alarm").performClick()
        composeRule.wp4IdleUntil("save_alarm")
        composeRule.onNodeWithTag("save_alarm").performClick()
        composeRule.wp4IdleUntil("consent_decline")
        composeRule.onNodeWithTag("consent_decline").performClick()
        composeRule.onNodeWithTag("save_alarm").performClick()
        composeRule.wp4IdleUntil("add_alarm")
        val id = composeRule.wp4Alarms().single().id
        composeRule.onNodeWithTag("toggle_" + id).assertIsOn()
        composeRule.onNodeWithText("Bật").assertIsDisplayed()
        composeRule.wp4Complete("toggle_" + id)
        composeRule.wp4NoOverlap(listOf("alarm_" + id, "toggle_" + id))
        composeRule.wp4Complete("add_alarm")
        val toggle = composeRule.onNodeWithTag("toggle_" + id).getUnclippedBoundsInRoot()
        val add = composeRule.onNodeWithTag("add_alarm").getUnclippedBoundsInRoot()
        assertFalse(toggle.bottom > add.top && add.bottom > toggle.top && toggle.right > add.left && add.right > toggle.left)
        composeRule.onNodeWithTag("toggle_" + id).performClick()
        composeRule.wp4IdleUntilOff("toggle_" + id)
        composeRule.onNodeWithTag("toggle_" + id).assertIsOff()
        composeRule.onNodeWithText("Tắt").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("save_alarm").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("delete_" + id).fetchSemanticsNodes().size)
        assertEquals(false, composeRule.wp4Alarms().single().enabled)
    }

    @Test
    fun alarmErrorsAndLimit_keepDraftAndStoredData() {
        composeRule.wp4OpenAlarms()
        composeRule.wp4WaitEnabled("add_alarm")
        composeRule.onNodeWithTag("add_alarm").performClick()
        composeRule.wp4IdleUntil("save_alarm")
        composeRule.onNodeWithTag("alarm_time_numeric_mode").performClick()
        composeRule.onNodeWithTag("alarm_label").performTextReplacement("Giữ")
        composeRule.onNodeWithTag("alarm_hour_input").performTextReplacement("24")
        composeRule.onNodeWithTag("save_alarm").performClick()
        composeRule.wp4IdleUntil("alarm_save_error")
        composeRule.wp4Live("alarm_save_error")
        composeRule.onNodeWithText("Giữ").assertIsDisplayed()
        assertEquals(0, composeRule.wp4Alarms().size)
        composeRule.onNodeWithTag("time_back").performClick()
        composeRule.wp4IdleUntil("alarm_discard")
        composeRule.onNodeWithTag("alarm_discard").performClick()
        composeRule.wp4IdleUntil("add_alarm")
        composeRule.wp4SeedAlarms(10)
        composeRule.activityRule.scenario.recreate()
        composeRule.wp4OpenAlarms()
        assertEquals(10, composeRule.wp4Alarms().size)
        composeRule.onNodeWithText("Bạn đã có 10 báo thức. Sửa hoặc xóa một báo thức để thêm giờ mới.").assertIsDisplayed()
        composeRule.onNodeWithTag("add_alarm").assertIsNotEnabled()
        assertEquals(0, composeRule.onAllNodesWithTag("save_alarm").fetchSemanticsNodes().size)
        assertEquals(10, composeRule.wp4Alarms().size)
    }

    @Test
    fun ringingCompactAt200_hasVisibleStopSnoozeAndFullClock() {
        listOf("w360dp-h640dp-mdpi" to "dismiss_alarm", "w411dp-h891dp-mdpi" to "dismiss_alarm", "w640dp-h360dp-land-mdpi" to "dismiss_alarm").forEach { (qualifiers, _) ->
            RuntimeEnvironment.setQualifiers(qualifiers)
            RuntimeEnvironment.setFontScale(2f)
            showRing(RingingUiState("wp4-ring", "00:00", "Dậy đi học", 1, true, false))
            composeRule.onNodeWithTag("ringing_clock").assertIsDisplayed()
            composeRule.wp4Complete("dismiss_alarm", minHeight = 48.dp)
            composeRule.wp4Complete("snooze_alarm", minHeight = 48.dp)
        }
    }

    @Test
    fun lockedAndEndedRinging_hidePrivateLabelAndUnsafeCommands() {
        showRing(RingingUiState(null, "07:00", "Báo thức", 1, true, false))
        composeRule.onNodeWithText("Báo thức").assertIsDisplayed()
        composeRule.onAllNodesWithText("Khám riêng tư").assertCountEquals(0)
        showRing(RingingUiState(null, "", "", 0, false, true))
        composeRule.onNodeWithTag("ringing_ended").assertIsDisplayed()
        composeRule.wp4Complete("ringing_close")
        composeRule.onAllNodesWithTag("dismiss_alarm").assertCountEquals(0)
        composeRule.onAllNodesWithTag("snooze_alarm").assertCountEquals(0)
    }

    @Test
    fun alarmAndConsentAtFontScales_have48DpTargetsAndUncutActions() {
        listOf(360, 411).forEach { width ->
            listOf(1f, 1.3f, 1.6f, 2f).forEach { scale ->
                RuntimeEnvironment.setQualifiers("w" + width + "dp-h800dp-mdpi")
                RuntimeEnvironment.setFontScale(scale)
                composeRule.activityRule.scenario.recreate()
                composeRule.wp4OpenAlarms()
                // Closing the sheet keeps the status section as it was, so open it only when it is closed.
                val toggle = composeRule.onNodeWithTag("alarm_status_toggle")
                if (toggle.fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription) != "expanded") toggle.performClick()
                composeRule.onNodeWithTag("open_exact_consent").performClick()
                composeRule.wp4IdleUntil("consent_allow")
                composeRule.wp4Complete("consent_allow")
                composeRule.wp4Complete("consent_decline")
                composeRule.wp4Complete("consent_back", minWidth = 48.dp)
            }
        }
    }

    @Test
    fun plannerShortcutsAndColdRestore_keepCorrectSectionAndSingleEntry() {
        runBlocking {
            val database = composeRule.wp4App().ownedContainer.database
            val id = database.profileDao().findProfile()!!.id
            database.settingsDao().setPlannerSection(id, "Alarms")
            database.settingsDao().setScheduleView(id, "Week")
        }
        composeRule.wp4OpenPlannerFromTab()
        composeRule.wp4IdleUntil("planner_alarms")
        composeRule.onNodeWithTag("planner_alarms").assertIsSelected()
        composeRule.wp4IdleUntil("add_alarm")
        composeRule.onNodeWithTag("tab_home").performClick()
        composeRule.wp4OpenSchedule()
        composeRule.onNodeWithTag("planner_schedule").assertIsSelected()
        composeRule.wp4IdleUntil("schedule_grid")
        assertEquals(1, composeRule.wp4Routes<Planner>())
        composeRule.activityRule.scenario.recreate()
        composeRule.wp4IdleUntil("schedule_root")
        composeRule.onNodeWithTag("planner_schedule").assertIsSelected()
        composeRule.wp4IdleUntil("schedule_grid")
        assertEquals(1, composeRule.wp4Routes<Planner>())
    }

    @Test
    fun challengeRinging_needsThreeTapsOnAsa_andHasNoOneTapStop() {
        var stopped = 0
        composeRule.activity.setContent {
            io.github.tavantuan24.asalife.app.theme.AsaV2Theme {
                AlarmRingingScreen(RingingUiState("wp4-ring", "06:30", "Dậy đi học", 0, true, false, challengeTaps = 3), { stopped += 1 }, {}, {}, Modifier.fillMaxSize())
            }
        }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("dismiss_alarm").assertCountEquals(0)
        composeRule.onNodeWithTag("challenge_stop").assertContentDescriptionEquals("Chạm vào Asa · còn 3 lần").performClick()
        composeRule.onNodeWithTag("challenge_stop").performClick()
        composeRule.onNodeWithTag("challenge_stop").assertContentDescriptionEquals("Chạm vào Asa · còn 1 lần")
        assertEquals(0, stopped)
        composeRule.onNodeWithTag("challenge_stop").performClick()
        assertEquals(1, stopped)
        composeRule.wp4Complete("snooze_alarm", minHeight = 48.dp)
    }

    @Test
    fun operationalLabels_haveNoOverflow_inPlannerAndIme() {
        listOf(
            "w360dp-h640dp-mdpi" to 0,
            "w411dp-h891dp-mdpi" to 0,
            "w411dp-h891dp-mdpi" to 280,
            "w640dp-h360dp-land-mdpi" to 0,
        ).forEach { (qualifiers, imePx) ->
            RuntimeEnvironment.setQualifiers(qualifiers)
            RuntimeEnvironment.setFontScale(2f)
            composeRule.activityRule.scenario.recreate()
            composeRule.wp4OpenAlarms()
            listOf("planner_schedule", "planner_alarms", "add_alarm").forEach { composeRule.wp4Operational(it) }
            composeRule.wp4NoOverlap(listOf("planner_schedule", "planner_alarms"))
            composeRule.wp4Reveal("alarm_status_toggle")
            composeRule.wp4Operational("alarm_status_toggle")
            composeRule.onNodeWithTag("alarm_status_toggle").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("alarm_status_toggle").assert(
                SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "expanded"),
            )
            composeRule.wp4Reveal("open_fullscreen_consent")
            composeRule.wp4Operational("open_fullscreen_consent")
            composeRule.onNodeWithTag("open_fullscreen_consent").performClick()
            composeRule.wp4IdleUntil("fullscreen_allow")
            listOf("fullscreen_allow", "fullscreen_decline").forEach { composeRule.wp4Operational(it) }
            composeRule.wp4NoOverlap(listOf("fullscreen_allow", "fullscreen_decline"))
            composeRule.onNodeWithTag("fullscreen_decline").performClick()
            composeRule.wp4Reveal("add_alarm")
            composeRule.wp4IdleUntil("add_alarm")
            composeRule.onNodeWithTag("add_alarm").performClick()
            composeRule.wp4IdleUntil("save_alarm")
            if (imePx > 0) composeRule.wp4ShowIme(imePx)
            listOf("save_alarm", "time_back").forEach { composeRule.wp4Operational(it) }
            listOf("alarm_time_dial_mode", "alarm_time_numeric_mode", "alarm_weekday_preset").forEach {
                composeRule.wp4Operational(it)
            }
            ScheduleWeekday.entries.forEach { day ->
                composeRule.wp4Operational("alarm_weekday_" + day.name)
            }
            // 200% text opens the picker in numeric mode; both fields are real, labelled controls.
            listOf("alarm_hour_input", "alarm_minute_input").forEach { composeRule.wp4Operational(it) }
            composeRule.wp4NoOverlap(listOf("save_alarm", "time_back"))
            if (imePx > 0) {
                composeRule.wp4AboveIme("save_alarm", imePx)
                composeRule.wp4AboveIme("time_back", imePx)
                composeRule.wp4ShowIme(0)
            }
            // performClick scrolls the nested short-screen scaffold and never reaches save.
            composeRule.onNodeWithTag("save_alarm").performSemanticsAction(SemanticsActions.OnClick)
            composeRule.wp4IdleUntil("consent_decline")
            listOf("consent_allow", "consent_decline").forEach { composeRule.wp4Operational(it) }
            composeRule.wp4NoOverlap(listOf("consent_allow", "consent_decline"))
            showRing(RingingUiState("wp4-ring", "00:00", "Dậy đi học", 1, true, false))
            listOf("dismiss_alarm", "snooze_alarm").forEach { composeRule.wp4Operational(it) }
            composeRule.wp4NoOverlap(listOf("dismiss_alarm", "snooze_alarm"))
        }
    }

    private fun showRing(state: RingingUiState) {
        composeRule.activity.setContent {
            io.github.tavantuan24.asalife.app.theme.AsaV2Theme {
                AlarmRingingScreen(state, {}, {}, {}, Modifier.fillMaxSize())
            }
        }
        composeRule.waitForIdle()
    }
}
