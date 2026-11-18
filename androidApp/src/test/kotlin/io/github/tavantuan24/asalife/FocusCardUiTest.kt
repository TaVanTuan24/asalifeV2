package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.domain.focus.FocusSession
import io.github.tavantuan24.asalife.domain.model.DailyQuest
import io.github.tavantuan24.asalife.domain.model.QuestAttempt
import io.github.tavantuan24.asalife.domain.model.QuestDefinition
import io.github.tavantuan24.asalife.domain.model.QuestStatus
import io.github.tavantuan24.asalife.feature.focus.FocusAction
import io.github.tavantuan24.asalife.feature.focus.FocusCardState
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
class FocusCardUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @After
    fun tearDown() {
        runCatching { composeRule.activityRule.scenario.close() }
        ApplicationProvider.getApplicationContext<TestAsaLifeApplication>().deleteDatabaseDir()
    }

    private val date = LocalDate.parse("2026-11-18")
    private val focusQuest = DailyQuest(
        QuestDefinition("focus", "Tập trung 25 phút", "FOCUS", 40L, 1, true),
        QuestAttempt("f", "focus", date, 1, QuestStatus.AVAILABLE),
        0,
        0L,
    )

    @Test
    fun idleRunningPaused_showTheRightControls_andNeverHoanThanh() {
        val actions = mutableListOf<FocusAction>()
        var card by mutableStateOf(FocusCardState())
        composeRule.activity.setContent {
            AsaV2Theme {
                QuestsScreen(
                    state = QuestsUiState.Content(date, "UTC", 0L, 0L, 40L, listOf(focusQuest), null, null),
                    onComplete = { _, _, _ -> },
                    onRetry = {},
                    focus = card,
                    onFocus = { actions += it },
                )
            }
        }
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("complete_focus").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("focus_start").performScrollTo().assertTextEquals("Bắt đầu 25 phút").performClick()

        card = FocusCardState(FocusSession(0L, 0L, true), remainingMillis = 24 * 60_000L + 59_500L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("focus_remaining", useUnmergedTree = true).assertTextEquals("25:00")
        composeRule.onNodeWithTag("focus_pause").performScrollTo().performClick()

        card = FocusCardState(FocusSession(0L, 10 * 60_000L, false), remainingMillis = 15 * 60_000L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("focus_remaining", useUnmergedTree = true).assertTextEquals("15:00")
        assertTrue(composeRule.onAllNodesWithTag("focus_pause").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("focus_resume").performScrollTo().performClick()
        composeRule.onNodeWithTag("focus_cancel").performScrollTo().performClick()
        assertEquals(listOf(FocusAction.START, FocusAction.PAUSE, FocusAction.RESUME, FocusAction.CANCEL), actions)
    }
}
