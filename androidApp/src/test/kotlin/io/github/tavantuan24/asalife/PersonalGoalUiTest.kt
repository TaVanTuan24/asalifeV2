package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.domain.model.DailyQuest
import io.github.tavantuan24.asalife.domain.model.QuestAttempt
import io.github.tavantuan24.asalife.domain.model.QuestDefinition
import io.github.tavantuan24.asalife.domain.model.QuestStatus
import io.github.tavantuan24.asalife.feature.quest.GoalSave
import io.github.tavantuan24.asalife.feature.quest.GoalSaveStatus
import io.github.tavantuan24.asalife.feature.quest.QuestsScreen
import io.github.tavantuan24.asalife.feature.quest.QuestsUiState
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class, qualifiers = "w411dp-h1200dp-xxhdpi")
class PersonalGoalUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @After
    fun tearDown() {
        runCatching { composeRule.activityRule.scenario.close() }
        ApplicationProvider.getApplicationContext<TestAsaLifeApplication>().deleteDatabaseDir()
    }

    private val date = LocalDate.parse("2026-11-17")

    private fun goal(custom: String?) = DailyQuest(
        QuestDefinition("personal_goal", "Hoàn thành mục tiêu cá nhân", "PERSONAL_GOAL", 50L, 1, true),
        QuestAttempt("g", "personal_goal", date, 1, QuestStatus.AVAILABLE),
        0,
        0L,
        customTitle = custom,
    )

    private val wake = DailyQuest(
        QuestDefinition("wake", "Thức dậy", "WAKE", 30L, 1, true),
        QuestAttempt("w", "wake", date, 1, QuestStatus.AVAILABLE),
        0,
        0L,
    )

    @Test
    fun settingAGoal_savesTheTextAndShowsIt() {
        val saved = mutableListOf<String>()
        var custom by mutableStateOf<String?>(null)
        var save by mutableStateOf<GoalSave?>(null)
        composeRule.activity.setContent {
            AsaV2Theme {
                QuestsScreen(
                    state = QuestsUiState.Content(date, "UTC", 0L, 0L, 80L, listOf(wake, goal(custom)), null, null, goalSave = save),
                    onComplete = { _, _, _ -> },
                    onRetry = {},
                    onSaveGoal = { text ->
                        saved += text
                        custom = text.trim().ifBlank { null }
                        save = GoalSave(saved.size, text, GoalSaveStatus.SAVED)
                    },
                )
            }
        }
        // Only the personal task can be renamed.
        assertEquals(1, composeRule.onAllNodesWithTag("edit_goal").fetchSemanticsNodes().size)
        composeRule.onNodeWithText("Đặt mục tiêu").performClick()
        composeRule.onNodeWithTag("goal_input").performTextReplacement("Đọc 20 trang sách")
        composeRule.onNodeWithTag("goal_save").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("Đọc 20 trang sách"), saved)
        assertTrue(composeRule.onAllNodesWithTag("goal_editor").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithText("Đọc 20 trang sách").assertIsDisplayed()
        // The hint sits behind the (!) next to the title.
        composeRule.onNodeWithContentDescription("Mục tiêu bạn tự đặt.").performClick()
        composeRule.waitForIdle()
        // Robolectric lays popups out at (0,0) with a squeezed width, so only presence is checked here.
        composeRule.onNodeWithText("Mục tiêu bạn tự đặt.").assertExists()
        composeRule.onNodeWithText("Đổi mục tiêu").performClick()
        // The editor opens on the current goal.
        composeRule.onNodeWithTag("goal_input").assertTextContains("Đọc 20 trang sách")
        composeRule.onNodeWithTag("goal_cancel").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("goal_editor").fetchSemanticsNodes().isEmpty())
        assertEquals(1, saved.size)
    }

    @Test
    fun completedQuest_hasNoHint() {
        composeRule.activity.setContent {
            AsaV2Theme {
                QuestsScreen(
                    state = QuestsUiState.Content(date, "UTC", 0L, 0L, 80L, listOf(wake.copy(claimedCount = 1, earnedAmount = 30L), goal(null)), null, null),
                    onComplete = { _, _, _ -> },
                    onRetry = {},
                    onSaveGoal = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quest_done_wake").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithContentDescription("Đánh dấu khi bạn đã thức dậy.").fetchSemanticsNodes().isEmpty())
        // The open task keeps its hint, behind the (!).
        assertTrue(composeRule.onAllNodesWithText("Một mục tiêu do bạn tự chọn.").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithContentDescription("Một mục tiêu do bạn tự chọn.").assertExists()
    }

    @Test
    fun failedGoalSave_keepsEditorTextAndRetry() {
        val saved = mutableListOf<String>()
        var save by mutableStateOf<GoalSave?>(null)
        var failNext = true
        showGoal({ save }) { text ->
            saved += text
            save = GoalSave(saved.size, text, if (failNext) GoalSaveStatus.FAILED else GoalSaveStatus.SAVED)
        }
        composeRule.onNodeWithText("Đặt mục tiêu").performClick()
        composeRule.onNodeWithTag("goal_input").performTextReplacement("Chạy 2 km")
        composeRule.onNodeWithTag("goal_save").performScrollTo().performClick()
        composeRule.waitForIdle()
        // Still open, same text, with the error and a working Lưu.
        composeRule.onNodeWithTag("goal_input").assertTextContains("Chạy 2 km")
        composeRule.onNodeWithTag("goal_error").performScrollTo().assertIsDisplayed()
        failNext = false
        composeRule.onNodeWithTag("goal_save").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("Chạy 2 km", "Chạy 2 km"), saved)
        assertTrue(composeRule.onAllNodesWithTag("goal_editor").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun heldGoalSave_doesNotCloseReplacementDraft() {
        val saved = mutableListOf<String>()
        var save by mutableStateOf<GoalSave?>(null)
        showGoal({ save }) { text ->
            saved += text
            save = GoalSave(saved.size, text, GoalSaveStatus.SAVING)
        }
        composeRule.onNodeWithText("Đặt mục tiêu").performClick()
        composeRule.onNodeWithTag("goal_input").performTextReplacement("Bản cũ")
        composeRule.onNodeWithTag("goal_save").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("goal_save").assertIsNotEnabled()
        // The user keeps typing while the first write is held.
        composeRule.onNodeWithTag("goal_input").performTextReplacement("Bản mới")
        save = GoalSave(1, "Bản cũ", GoalSaveStatus.SAVED)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("goal_editor").assertIsDisplayed()
        composeRule.onNodeWithTag("goal_input").assertTextContains("Bản mới")
        composeRule.onNodeWithTag("goal_save").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("Bản cũ", "Bản mới"), saved)
        save = GoalSave(2, "Bản mới", GoalSaveStatus.SAVED)
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("goal_editor").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun recreation_duringFailedGoalSave_keepsDraft() {
        val saved = mutableListOf<String>()
        val save = mutableStateOf<GoalSave?>(null)
        val onSave: (String) -> Unit = { text ->
            saved += text
            save.value = GoalSave(saved.size, text, GoalSaveStatus.FAILED)
        }
        showGoal({ save.value }, onSave)
        composeRule.onNodeWithText("Đặt mục tiêu").performClick()
        composeRule.onNodeWithTag("goal_input").performTextReplacement("Ngủ trước 23h")
        composeRule.onNodeWithTag("goal_save").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.activityRule.scenario.recreate()
        // The view model's state survives recreation; the screen's draft comes back from saved state.
        showGoal({ save.value }, onSave)
        composeRule.onNodeWithTag("goal_input").assertTextContains("Ngủ trước 23h")
        composeRule.onNodeWithTag("goal_error").performScrollTo().assertIsDisplayed()
        assertEquals(1, saved.size)
    }

    @Test
    fun processDeath_newViewModelSave_closesRestoredEditor() {
        val save = mutableStateOf<GoalSave?>(null)
        var requests = 0
        val onSave: (String) -> Unit = { text -> save.value = GoalSave(++requests, text, GoalSaveStatus.SAVED) }
        showGoal({ save.value }, onSave)
        // Two earlier saves in this process: the screen has handled request 2.
        repeat(2) { i ->
            composeRule.onNodeWithText("Đặt mục tiêu").performClick()
            composeRule.onNodeWithTag("goal_input").performTextReplacement("Mục tiêu $i")
            composeRule.onNodeWithTag("goal_save").performScrollTo().performClick()
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithText("Đặt mục tiêu").performClick()
        composeRule.onNodeWithTag("goal_input").performTextReplacement("Đọc 10 trang")
        // Process death: the saved editor comes back, the new view model has no save and counts from 1.
        save.value = null
        requests = 0
        composeRule.activityRule.scenario.recreate()
        showGoal({ save.value }, onSave)
        composeRule.onNodeWithTag("goal_input").assertTextContains("Đọc 10 trang")
        composeRule.onNodeWithTag("goal_save").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("goal_editor").fetchSemanticsNodes().isEmpty())
    }

    private fun showGoal(save: () -> GoalSave?, onSave: (String) -> Unit) {
        composeRule.activity.setContent {
            AsaV2Theme {
                QuestsScreen(
                    state = QuestsUiState.Content(date, "UTC", 0L, 0L, 50L, listOf(goal(null)), null, null, goalSave = save()),
                    onComplete = { _, _, _ -> },
                    onRetry = {},
                    onSaveGoal = onSave,
                )
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun withoutASaveAction_thereIsNoEditButton() {
        composeRule.activity.setContent {
            AsaV2Theme {
                QuestsScreen(
                    state = QuestsUiState.Content(date, "UTC", 0L, 0L, 50L, listOf(goal("Chạy bộ")), null, null),
                    onComplete = { _, _, _ -> },
                    onRetry = {},
                )
            }
        }
        composeRule.onNodeWithText("Chạy bộ").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("edit_goal").fetchSemanticsNodes().isEmpty())
    }
}
