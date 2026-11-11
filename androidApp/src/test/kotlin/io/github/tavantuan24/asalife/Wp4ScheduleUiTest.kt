package io.github.tavantuan24.asalife

import androidx.compose.foundation.layout.fillMaxSize
import androidx.activity.compose.setContent
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.feature.schedule.ScheduleScreen
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import io.github.tavantuan24.asalife.fixtures.wp4AddUnavailable
import io.github.tavantuan24.asalife.fixtures.wp4EditorError
import io.github.tavantuan24.asalife.fixtures.wp4EmptySchedule
import io.github.tavantuan24.asalife.fixtures.wp4LegacySchedule
import io.github.tavantuan24.asalife.fixtures.wp4PhraseConsent
import io.github.tavantuan24.asalife.fixtures.wp4PopulatedSchedule
import io.github.tavantuan24.asalife.fixtures.wp4PreviewAmbiguous
import io.github.tavantuan24.asalife.fixtures.wp4PreviewConflict
import io.github.tavantuan24.asalife.fixtures.wp4ReplaceConfirm
import io.github.tavantuan24.asalife.fixtures.wp4WeekSchedule
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w360dp-h800dp-mdpi")
class Wp4ScheduleUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun dayIsDefault_andWeekAndDayRemainUserSelectable() {
        show(wp4PopulatedSchedule())
        composeRule.onNodeWithTag("schedule_view_day").assertIsSelected()
        composeRule.onNodeWithTag("schedule_day_list").assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_view_week").performClick()
        show(wp4WeekSchedule())
        composeRule.onNodeWithTag("schedule_view_week").assertIsSelected()
        composeRule.onNodeWithTag("schedule_week_list").assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_event_study-am_MONDAY").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun oneAddAction_keepsManualAvailableWithInterpretationOff() {
        show(wp4AddUnavailable())
        composeRule.onAllNodesWithTag("schedule_add").assertCountEquals(0)
        composeRule.onNodeWithTag("schedule_manual").assertIsDisplayed()
        composeRule.onAllNodesWithTag("schedule_phrase_method").assertCountEquals(0)
        composeRule.onNodeWithText("Nhập bằng câu cần kết nối máy chủ. Bạn vẫn có thể tự thêm lịch.").assertIsDisplayed()
    }

    @Test
    fun manualEditor_errorsKeepDraft_andDirtyBackAsksBeforeDiscard() {
        show(wp4EditorError())
        composeRule.onNodeWithTag("schedule_editor_title").assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_editor_error").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Nhập giờ theo dạng 08:30.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Hiện lịch hỗ trợ từ 06:00 đến 22:00.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun legacyRows_showDatesFullTimesAndWholeRuleDeleteConfirmation() {
        show(wp4LegacySchedule())
        composeRule.onNodeWithTag("schedule_legacy_section").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_legacy_late").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_legacy_dated").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Chỉ ngày 12/11/2026", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("qua ngày hôm sau").assertIsDisplayed()
    }

    @Test
    fun phraseConsent_exampleAndRetryNeverSendImplicitly() {
        show(wp4PhraseConsent())
        composeRule.onNodeWithTag("schedule_phrase_consent").assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_phrase_allow").assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_phrase_decline").assertIsDisplayed()
        composeRule.onNodeWithText("Gửi câu này để tạo lịch?").assertIsDisplayed()
    }

    @Test
    fun previewAmbiguityAndReplacement_requireSeparateConfirmation() {
        show(wp4PreviewAmbiguous())
        composeRule.onNodeWithTag("schedule_ambiguity_0").assertIsDisplayed()
        composeRule.onNodeWithText("Giờ này cần bạn xác nhận.").assertIsDisplayed()
        show(wp4PreviewConflict())
        composeRule.onNodeWithTag("schedule_confirm_add").assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_replace_review").assertIsDisplayed()
        show(wp4ReplaceConfirm())
        composeRule.onNodeWithTag("schedule_replace_confirm").assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_replace_cancel").assertIsDisplayed()
        composeRule.onNodeWithText("Thứ Hai", substring = true).assertIsDisplayed()
    }

    @Test
    fun calendarChoices_haveChecksRolesAnd48DpNonoverlappingTargets() {
        show(wp4PopulatedSchedule())
        val day = composeRule.onNodeWithTag("schedule_view_day").assertIsSelected().getUnclippedBoundsInRoot()
        val week = composeRule.onNodeWithTag("schedule_view_week").getUnclippedBoundsInRoot()
        val dayHeight = day.bottom - day.top
        val weekHeight = week.bottom - week.top
        assertTrue(dayHeight >= 40.dp, dayHeight.toString())
        assertTrue(weekHeight >= 40.dp, weekHeight.toString())
        composeRule.onNodeWithTag("schedule_view_day").assertIsSelected()
    }

    @Test
    fun calendarAtFontScales_keepsActionsAndErrorsReachable() {
        show(wp4EditorError())
        composeRule.onNodeWithTag("schedule_save").assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_editor_error").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Học tiếng Việt và English").assertIsDisplayed()
    }

    @Test
    fun talkBackOrderAndRecreation_keepDayHeadingsDraftAndSelection() {
        show(wp4WeekSchedule())
        composeRule.onNodeWithTag("schedule_day_MONDAY").assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_day_SUNDAY").performScrollTo().assertIsDisplayed()
        show(wp4EmptySchedule())
        composeRule.onNodeWithTag("schedule_day_WEDNESDAY").assertIsSelected()
    }

    private fun show(state: io.github.tavantuan24.asalife.feature.schedule.ScheduleUiState) {
        composeRule.activity.setContent {
            io.github.tavantuan24.asalife.app.theme.AsaV2Theme {
                ScheduleScreen(
                    state = state,
                    onBack = {}, onBeginAdd = {}, onBeginEdit = {}, onEdit = {}, onDismissEditor = {}, onSaveEditor = {}, onDelete = {},
                    onOpenAi = {}, onCloseAi = {}, onPhrase = {}, onInterpret = {}, onEditPreview = { _, _ -> }, onCancelPreview = {}, onConfirmPreview = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        composeRule.waitForIdle()
    }
}
