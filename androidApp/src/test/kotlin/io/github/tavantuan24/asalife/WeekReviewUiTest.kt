package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.domain.model.DailyQuest
import io.github.tavantuan24.asalife.domain.model.DayProgress
import io.github.tavantuan24.asalife.domain.model.DayStreak
import io.github.tavantuan24.asalife.domain.model.QuestAttempt
import io.github.tavantuan24.asalife.domain.model.QuestDefinition
import io.github.tavantuan24.asalife.domain.model.QuestStatus
import io.github.tavantuan24.asalife.feature.quest.QuestsScreen
import io.github.tavantuan24.asalife.feature.quest.QuestsUiState
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class, qualifiers = "w411dp-h1200dp-xxhdpi")
class WeekReviewUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @After
    fun tearDown() {
        runCatching { composeRule.activityRule.scenario.close() }
        ApplicationProvider.getApplicationContext<TestAsaLifeApplication>().deleteDatabaseDir()
    }

    private val today = LocalDate.parse("2026-11-17")

    private fun quest(id: String) = DailyQuest(
        QuestDefinition(id, id, id.uppercase(), 30L, 1, true),
        QuestAttempt(id, id, today, 1, QuestStatus.AVAILABLE),
        0,
        0L,
    )

    private fun show(week: List<DayProgress>, streak: DayStreak = DayStreak.NONE) {
        composeRule.activity.setContent {
            AsaV2Theme {
                QuestsScreen(
                    state = QuestsUiState.Content(
                        today, "UTC", 0L, 0L, 100L,
                        listOf(quest("wake"), quest("start_day"), quest("personal_goal")),
                        null, null,
                        week = week,
                        streak = streak,
                    ),
                    onComplete = { _, _, _ -> },
                    onRetry = {},
                )
            }
        }
    }

    @Test
    fun streakCard_sitsAboveTheTasks_withRunBestAndWeekTotal() {
        val done = listOf(0, 0, 0, 0, 2, 3, 1)
        show(done.mapIndexed { i, n -> DayProgress(LocalDate.parse("2026-11-${11 + i}"), n) }, DayStreak(current = 3, best = 9))
        composeRule.onNodeWithText("3 ngày liền").assertIsDisplayed()
        composeRule.onNodeWithText("Dài nhất: 9 ngày").assertIsDisplayed()
        composeRule.onNodeWithText("6 việc · 7 ngày").assertIsDisplayed()
        val card = composeRule.onNodeWithTag("week_review").fetchSemanticsNode().boundsInRoot
        val hero = composeRule.onNodeWithTag("quest_hero").fetchSemanticsNode().boundsInRoot
        assertTrue("streak card is above the day's progress", card.bottom <= hero.top)
    }

    @Test
    fun lastSevenDays_showTotalsAndSpeakEachDay() {
        show((0..6).map { DayProgress(LocalDate.parse("2026-11-${11 + it}"), if (it == 4) 2 else if (it == 6) 1 else 0) })
        composeRule.onNodeWithText("3 việc · 7 ngày").performScrollTo().assertIsDisplayed()
        // Today is spoken by weekday; the visible "Nay" label sits under the merged description.
        composeRule.onNodeWithContentDescription("Thứ Ba: xong 1 trên 3 việc").assertIsDisplayed()
        // 2026-11-15 is a Sunday.
        composeRule.onNodeWithContentDescription("Chủ Nhật: xong 2 trên 3 việc").assertIsDisplayed()
    }

    @Test
    fun emptyWeek_isEncouragingAndNoWeekHidesTheCard() {
        show((0..6).map { DayProgress(LocalDate.parse("2026-11-${11 + it}"), 0) })
        composeRule.onNodeWithText("Bắt đầu chuỗi mới").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Xong 1 việc nhỏ là có ngày đầu tiên.").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("0 việc · 7 ngày").fetchSemanticsNodes().isEmpty())
        // A missed day only restarts the count; the best run stays visible.
        show((0..6).map { DayProgress(LocalDate.parse("2026-11-${11 + it}"), 0) }, DayStreak(current = 0, best = 5))
        composeRule.onNodeWithText("Dài nhất: 5 ngày").performScrollTo().assertIsDisplayed()
        show(emptyList())
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("week_review").fetchSemanticsNodes().isEmpty())
    }
}
