package io.github.tavantuan24.asalife

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollTo
import io.github.tavantuan24.asalife.feature.alarm.AlarmEditScreen
import io.github.tavantuan24.asalife.feature.alarm.AlarmRingingScreen
import io.github.tavantuan24.asalife.feature.alarm.AlarmsScreen
import io.github.tavantuan24.asalife.feature.alarm.AlarmsUiState
import io.github.tavantuan24.asalife.feature.alarm.AlarmStatusSheet
import io.github.tavantuan24.asalife.feature.alarm.ExactAlarmConsentScreen
import io.github.tavantuan24.asalife.feature.alarm.FullScreenIntentConsentScreen
import io.github.tavantuan24.asalife.feature.alarm.RingingUiState
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import io.github.tavantuan24.asalife.fixtures.Wp3Compact
import io.github.tavantuan24.asalife.fixtures.Wp3Viewport
import io.github.tavantuan24.asalife.fixtures.Wp3Wide
import io.github.tavantuan24.asalife.fixtures.captureWp4
import io.github.tavantuan24.asalife.fixtures.revealWp4
import io.github.tavantuan24.asalife.fixtures.wp4AlarmInvalid
import io.github.tavantuan24.asalife.fixtures.wp4AlarmNumeric
import io.github.tavantuan24.asalife.fixtures.wp4AlarmsEmpty
import io.github.tavantuan24.asalife.fixtures.wp4AlarmsLimited
import io.github.tavantuan24.asalife.fixtures.wp9AlarmsSilent
import io.github.tavantuan24.asalife.fixtures.wp4AlarmsReady
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w360dp-h640dp-mdpi")
class Wp4AlarmGoldenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun listEmptyReadyAndLimited_360And411_lightDark_100And200() {
        bothSizesThemes { viewport, dark, scale ->
            list(viewport, dark, scale, "alarms_ready", wp4AlarmsReady(), "add_alarm")
            if (scale >= 2f) {
                list(viewport, dark, scale, "alarms_empty", wp4AlarmsEmpty(), "add_alarm")
                list(viewport, dark, scale, "alarms_limited", wp4AlarmsLimited(), "add_alarm")
                composeRule.captureWp4(viewport, dark, scale, "alarm_status_sheet", "top", "alarm_battery_action") {
                    AlarmStatusSheet(wp4AlarmsLimited().permissions, {}, {}, {}, {}, {}, Modifier.fillMaxSize())
                }
            }
            list(viewport, dark, scale, "alarms_silent", wp9AlarmsSilent(), "alarm_silent_fix")
        }
    }

    @Test
    fun plannerSectionBarOverAlarmList_360And411_lightDark_100And200() {
        // The real Planner shows the Lịch trình / Báo thức switch above the list; capture it with the bar.
        bothSizesThemes { viewport, dark, scale ->
            composeRule.captureWp4(
                viewport, dark, scale, "planner_alarms", "top", "add_alarm",
                operationalTags = listOf("planner_schedule", "planner_alarms", "add_alarm"),
            ) {
                io.github.tavantuan24.asalife.app.PlannerHost(
                    section = io.github.tavantuan24.asalife.app.PlannerSection.Alarms,
                    onSectionChange = {},
                    schedule = {},
                    alarms = { AlarmsScreen(wp4AlarmsReady(), {}, { _, _ -> }, {}, {}, {}, {}, {}, modifier = Modifier.fillMaxSize()) },
                )
            }
        }
    }

    @Test
    fun editorDialNumericAndFailure_360And411_lightDark_100And200() {
        bothSizesThemes { viewport, dark, scale ->
            editor(viewport, dark, scale, "alarm_numeric", wp4AlarmNumeric(), "save_alarm", click = "alarm_time_numeric_mode")
            if (scale < 2f) {
                editor(viewport, dark, scale, "alarm_wheel", wp4AlarmNumeric(), "alarm_time_wheel", click = "alarm_time_dial_mode", semanticClick = true)
            }
        }
        bothSizesThemes(scale200Only = true) { viewport, dark, scale ->
            editor(viewport, dark, scale, "alarm_invalid", wp4AlarmInvalid(), "alarm_save_error", click = "alarm_time_numeric_mode")
        }
        listOf(Wp3Compact to false, Wp3Wide to true).forEach { (viewport, dark) ->
            editor(viewport, dark, 2f, "alarm_save_error", wp4AlarmInvalid().copy(message = "save_failed"), "alarm_save_error")
            editor(viewport, dark, 2f, "alarm_delete_confirm", wp4AlarmNumeric().copy(creating = false, deleteConfirmationOpen = true), "confirm_delete_alarm")
        }
    }

    @Test
    fun exactAndFullScreenConsent_360And411_lightDark_100And200() {
        bothSizesThemes { viewport, dark, scale ->
            composeRule.captureWp4(viewport, dark, scale, "exact_consent", "top", "consent_decline") {
                ExactAlarmConsentScreen({}, {}, {}, Modifier.fillMaxSize())
            }
            if (scale >= 2f) {
                composeRule.captureWp4(viewport, dark, scale, "exact_consent_silent", "top", "consent_decline") {
                    ExactAlarmConsentScreen({}, {}, {}, Modifier.fillMaxSize(), notificationsEnabled = false)
                }
            }
            if (scale >= 2f) {
                composeRule.captureWp4(viewport, dark, scale, "fullscreen_consent", "top", "fullscreen_decline") {
                    FullScreenIntentConsentScreen({}, {}, {}, Modifier.fillMaxSize())
                }
            }
        }
    }

    @Test
    fun ringingAndEnded_360And411_lightDark_100And200() {
        bothSizesThemes { viewport, dark, scale ->
            ring(viewport, dark, scale, "ringing", RingingUiState("wp4-ring", "07:00", "Dậy đi học", 1, true, false), "dismiss_alarm")
            // With room, Asa herself is the stop; at 200% the compact row takes over.
            ring(viewport, dark, scale, "ringing_challenge", RingingUiState("wp4-ring", "07:00", "Dậy đi học", 1, true, false, challengeTaps = 3), "challenge_stop")
            if (scale >= 2f) {
                ring(viewport, dark, scale, "ringing_midnight", RingingUiState("wp4-ring", "00:00", "Dậy đi học", 1, true, false), "dismiss_alarm")
                ring(viewport, dark, scale, "ringing_locked", RingingUiState(null, "07:00", "Báo thức", 1, true, false), "dismiss_alarm")
            }
        }
        listOf(Wp3Compact to false, Wp3Wide to true).forEach { (viewport, dark) ->
            ring(viewport, dark, 2f, "ringing_ended", RingingUiState(null, "", "", 0, false, true), "ringing_close")
        }
    }

    @Test
    fun shortLandscapeImeAndSystemFont_200_lightAndDark() {
        val landscape = Wp3Viewport(640, 360)
        listOf(false, true).forEach { dark ->
            ring(
                landscape, dark, 2f, "ringing_landscape",
                RingingUiState("wp4-ring", "23:59", "Dậy đi học", 1, true, false),
                "dismiss_alarm", showBar = false,
                operationalTags = listOf("dismiss_alarm", "snooze_alarm"),
            )
            editor(
                Wp3Compact, dark, 2f, "alarm_numeric_ime", wp4AlarmNumeric(), "save_alarm",
                ime = true, click = "alarm_time_numeric_mode",
                operationalTags = listOf("save_alarm"),
            )
            editor(
                Wp3Wide, dark, 2f, "alarm_numeric_ime", wp4AlarmNumeric(), "save_alarm",
                ime = true, click = "alarm_time_numeric_mode",
                operationalTags = listOf("save_alarm"),
            )
            // 360 and 411: the schedule editor must keep Lưu above the keyboard on both widths.
            listOf(Wp3Compact, Wp3Wide).forEach { viewport ->
                composeRule.captureWp4(
                    viewport, dark, 2f, "schedule_editor_ime", "top", "schedule_save",
                    ime = true, useSystemFont = false, operationalTags = listOf("schedule_save"),
                ) {
                    io.github.tavantuan24.asalife.feature.schedule.ScheduleScreen(
                        state = io.github.tavantuan24.asalife.fixtures.wp4EditorError().copy(editor = io.github.tavantuan24.asalife.fixtures.wp4EditorError().editor?.copy(error = null)),
                        onBack = {}, onBeginAdd = { _, _, _ -> }, onBeginEdit = {}, onEdit = {}, onDismissEditor = {}, onSaveEditor = {}, onDelete = {},
                        onOpenAi = {}, onCloseAi = {}, onPhrase = {}, onInterpret = {}, onEditPreview = { _, _ -> }, onCancelPreview = {}, onConfirmPreview = {},
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            composeRule.captureWp4(Wp3Compact, dark, 2f, "system_font_editor", "top", "schedule_save", useSystemFont = true) {
                io.github.tavantuan24.asalife.feature.schedule.ScheduleScreen(
                    state = io.github.tavantuan24.asalife.fixtures.wp4EditorError().copy(editor = io.github.tavantuan24.asalife.fixtures.wp4EditorError().editor?.copy(error = null)),
                    onBack = {}, onBeginAdd = { _, _, _ -> }, onBeginEdit = {}, onEdit = {}, onDismissEditor = {}, onSaveEditor = {}, onDelete = {},
                    onOpenAi = {}, onCloseAi = {}, onPhrase = {}, onInterpret = {}, onEditPreview = { _, _ -> }, onCancelPreview = {}, onConfirmPreview = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
            ring(Wp3Compact, dark, 2f, "system_font_ringing", RingingUiState("wp4-ring", "07:00", "Dậy đi học", 1, true, false), "dismiss_alarm", showBar = false, systemFont = true)
        }
    }

    private fun list(viewport: Wp3Viewport, dark: Boolean, scale: Float, specimen: String, state: AlarmsUiState, scroll: String, click: String? = null) {
        composeRule.captureWp4(
            viewport, dark, scale, specimen, "top", scroll,
            beforeCapture = click?.let { tag ->
                {
                    composeRule.revealWp4(tag)
                    composeRule.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
                }
            },
        ) {
            AlarmsScreen(state, {}, { _, _ -> }, {}, {}, {}, {}, {}, modifier = Modifier.fillMaxSize())
        }
    }

    private fun editor(
        viewport: Wp3Viewport,
        dark: Boolean,
        scale: Float,
        specimen: String,
        state: AlarmsUiState,
        scroll: String,
        click: String? = null,
        ime: Boolean = false,
        semanticClick: Boolean = false,
        operationalTags: List<String> = emptyList(),
    ) {
        composeRule.captureWp4(
            viewport, dark, scale, specimen, "top", scroll, ime = ime, operationalTags = operationalTags,
            beforeCapture = click?.let { tag ->
                {
                    runCatching { composeRule.onNodeWithTag(tag).performScrollTo() }
                    // A touch leaves a wall-clock RippleDrawable fading under the capture; a semantic click does not.
                    if (semanticClick) {
                        composeRule.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
                    } else {
                        composeRule.onNodeWithTag(tag).performClick()
                    }
                }
            },
        ) {
            AlarmEditScreen(state, {}, {}, {}, {}, {}, Modifier.fillMaxSize())
            if (state.deleteConfirmationOpen) {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = {},
                    title = { androidx.compose.material3.Text("Xóa báo thức") },
                    confirmButton = {
                        androidx.compose.material3.TextButton(onClick = {}, modifier = Modifier.testTag("cancel_delete_alarm")) {
                            androidx.compose.material3.Text("Hủy")
                        }
                    },
                    dismissButton = {
                        androidx.compose.material3.TextButton(onClick = {}, modifier = Modifier.testTag("confirm_delete_alarm")) {
                            androidx.compose.material3.Text("Xóa báo thức")
                        }
                    },
                )
            }
        }
    }

    private fun ring(
        viewport: Wp3Viewport,
        dark: Boolean,
        scale: Float,
        specimen: String,
        state: RingingUiState,
        scroll: String,
        showBar: Boolean = false,
        systemFont: Boolean = false,
        operationalTags: List<String> = emptyList(),
    ) {
        composeRule.captureWp4(
            viewport, dark, scale, specimen, "top", scroll,
            showBar = showBar, useSystemFont = systemFont, operationalTags = operationalTags,
        ) {
            AlarmRingingScreen(state, {}, {}, {}, Modifier.fillMaxSize())
        }
    }

    private fun bothSizesThemes(scale200Only: Boolean = false, block: (Wp3Viewport, Boolean, Float) -> Unit) {
        val scales = if (scale200Only) listOf(2f) else listOf(1f, 2f)
        listOf(Wp3Compact, Wp3Wide).forEach { viewport ->
            listOf(false, true).forEach { dark ->
                scales.forEach { scale -> block(viewport, dark, scale) }
            }
        }
    }
}
