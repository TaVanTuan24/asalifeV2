package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday
import io.github.tavantuan24.asalife.feature.schedule.SchedulePreview
import io.github.tavantuan24.asalife.feature.schedule.ScheduleScreen
import io.github.tavantuan24.asalife.feature.schedule.ScheduleUiState
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w411dp-h891dp-mdpi")
class SchedulePreviewGridUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val weekdays = 31

    private val state = ScheduleUiState(
        ready = true,
        rules = listOf(ScheduleInterval("study", "Học", ScheduleCategory.STUDY, ScheduleWeekday.TUESDAY.bit, 14 * 60, 15 * 60)),
        preview = SchedulePreview(
            events = listOf(
                ScheduleInterval("", "Học sáng", ScheduleCategory.STUDY, weekdays, 8 * 60, 9 * 60),
                ScheduleInterval("", "Gym", ScheduleCategory.HEALTH, ScheduleWeekday.MONDAY.bit, 19 * 60, 20 * 60),
            ),
            conflicts = emptySet(),
            note = null,
        ),
    )

    @Test
    fun preview_showsDraftsOnGrid() {
        show(state)
        composeRule.onNodeWithTag("schedule_draft_0_MONDAY").assertExists()
        composeRule.onNodeWithTag("schedule_draft_0_FRIDAY").assertExists()
        composeRule.onNodeWithTag("schedule_draft_1_MONDAY").assertExists()
        val saved = composeRule.onNodeWithTag("schedule_event_study_TUESDAY")
            .fetchSemanticsNode().config[SemanticsProperties.ContentDescription].single()
        assertFalse(saved.contains("bản nháp"), saved)
    }

    @Test
    fun tapDraftBlock_bringsItsRowIntoView() {
        show(state)
        composeRule.onNodeWithTag("schedule_draft_1_MONDAY").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("schedule_preview_1").assertIsDisplayed()
    }

    @Test
    fun saturdayDraft_staysInRowList_andCanStillBeSaved() {
        val saturday = ScheduleInterval("", "Bơi", ScheduleCategory.HEALTH, ScheduleWeekday.SATURDAY.bit, 9 * 60, 10 * 60)
        show(state.copy(preview = state.preview!!.copy(events = state.preview!!.events + saturday)))
        composeRule.onNodeWithTag("schedule_draft_0_MONDAY").assertExists()
        assertTrue(composeRule.onAllNodesWithTag("schedule_draft_2_SATURDAY").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("schedule_preview_2").assertExists()
        composeRule.onNodeWithTag("schedule_confirm_add").assertIsEnabled()
    }

    private fun show(state: ScheduleUiState) {
        composeRule.activity.setContent {
            AsaV2Theme {
                ScheduleScreen(
                    state = state,
                    onBack = {},
                    onBeginAdd = { _, _, _ -> },
                    onBeginEdit = {},
                    onEdit = {},
                    onDismissEditor = {},
                    onSaveEditor = {},
                    onDelete = {},
                    onOpenAi = {},
                    onCloseAi = {},
                    onPhrase = {},
                    onInterpret = {},
                    onEditPreview = { _, _ -> },
                    onCancelPreview = {},
                    onConfirmPreview = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        composeRule.waitForIdle()
    }
}
