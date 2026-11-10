package io.github.tavantuan24.asalife

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import io.github.tavantuan24.asalife.app.AppTab
import io.github.tavantuan24.asalife.app.AsaCornerHost
import io.github.tavantuan24.asalife.app.CornerSection
import io.github.tavantuan24.asalife.app.PlannerHost
import io.github.tavantuan24.asalife.app.PlannerSection
import io.github.tavantuan24.asalife.art.AsaAnimationState
import io.github.tavantuan24.asalife.art.AsaExpression
import io.github.tavantuan24.asalife.art.AsaReactionPhase
import io.github.tavantuan24.asalife.domain.model.DailyQuest
import io.github.tavantuan24.asalife.domain.model.QuestAttempt
import io.github.tavantuan24.asalife.domain.model.QuestDefinition
import io.github.tavantuan24.asalife.domain.model.QuestStatus
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.domain.time.TimeSnapshot
import io.github.tavantuan24.asalife.feature.home.AsaPresentationState
import io.github.tavantuan24.asalife.feature.home.HomeScreen
import io.github.tavantuan24.asalife.feature.home.HomeSummaryState
import io.github.tavantuan24.asalife.feature.home.HomeUiState
import io.github.tavantuan24.asalife.feature.home.HomeUtilityState
import io.github.tavantuan24.asalife.feature.quest.QuestsScreen
import io.github.tavantuan24.asalife.feature.quest.QuestsUiState
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import io.github.tavantuan24.asalife.fixtures.Wp3Compact
import io.github.tavantuan24.asalife.fixtures.Wp3Viewport
import io.github.tavantuan24.asalife.fixtures.Wp3Wide
import io.github.tavantuan24.asalife.fixtures.captureWp3
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w360dp-h640dp-mdpi")
class Wp3GoldenTest {
    private val rule = createAndroidComposeRule<MainActivity>()
    private val saved = Locale.getDefault()

    @After fun restore() {
        Locale.setDefault(saved)
        RuntimeEnvironment.setFontScale(1f)
        RuntimeEnvironment.setQualifiers("w360dp-h640dp-mdpi")
    }

    @get:org.junit.Rule val composeRule = rule

    @Test fun home_360_100_lightAndDark() = homePair(Wp3Compact, 1f)
    @Test fun home_360_200_lightAndDark() = homePair(Wp3Compact, 2f)
    @Test fun home_411_100_lightAndDark() = homePair(Wp3Wide, 1f)
    @Test fun home_411_200_lightAndDark() = homePair(Wp3Wide, 2f)

    @Test fun homeAllDone_360And411_200_lightAndDark() {
        listOf(Wp3Compact, Wp3Wide).forEach { viewport ->
            themes(viewport, 2f, "all_done", "top") { HomeSample(done = true) }
            themes(viewport, 2f, "all_done", "action", "open_corner") { HomeSample(done = true) }
        }
    }

    @Test fun homeUtilityStates_360And411_200_lightAndDark() {
        listOf(Wp3Compact, Wp3Wide).forEach { viewport ->
            themes(viewport, 2f, "utilities_loading", "bottom", "home_schedule_summary") { HomeSample(alarm = HomeUtilityState.Loading, schedule = HomeUtilityState.Loading) }
            themes(viewport, 2f, "utilities_empty", "bottom", "home_schedule_summary") { HomeSample() }
            themes(viewport, 2f, "alarm_error", "bottom", "retry_alarms") { HomeSample(alarm = HomeUtilityState.Error) }
            themes(viewport, 2f, "schedule_error", "bottom", "retry_schedule") { HomeSample(schedule = HomeUtilityState.Error) }
        }
    }

    @Test fun homeTaskError_360And411_200_lightAndDark() {
        listOf(Wp3Compact, Wp3Wide).forEach { viewport ->
            themes(viewport, 2f, "task_error", "action", "complete_wake") { HomeSample(errorId = "wake") }
        }
    }

    @Test fun quests_360_100_lightAndDark() = questPair(Wp3Compact, 1f)
    @Test fun quests_360_200_lightAndDark() = questPair(Wp3Compact, 2f)
    @Test fun quests_411_100_lightAndDark() = questPair(Wp3Wide, 1f)
    @Test fun quests_411_200_lightAndDark() = questPair(Wp3Wide, 2f)

    @Test fun questStates_360And411_200_lightAndDark() {
        listOf(Wp3Compact, Wp3Wide).forEach { viewport ->
            themes(viewport, 2f, "saving", "action", "complete_wake", AppTab.SmallTasks) { QuestSample(busy = "wake") }
            themes(viewport, 2f, "completed", "bottom", "quest_done_wake", AppTab.SmallTasks) { QuestSample(done = true) }
            themes(viewport, 2f, "save_error", "action", "complete_wake", AppTab.SmallTasks) { QuestSample(error = "wake") }
            themes(viewport, 2f, "empty", "top", null, AppTab.SmallTasks) { QuestsScreen(QuestsUiState.Empty, { _, _, _ -> }, {}) }
            themes(viewport, 2f, "load_error", "action", null, AppTab.SmallTasks) { QuestsScreen(QuestsUiState.Error, { _, _, _ -> }, {}) }
            themes(viewport, 2f, "day_changed", "top", null, AppTab.SmallTasks) { QuestSample(message = "Sang ngày mới rồi. Việc nhỏ đã được làm mới.") }
        }
    }

    @Test fun navigationHosts_360And411_200_lightAndDark() {
        listOf(Wp3Compact, Wp3Wide).forEach { viewport ->
            AppTab.entries.forEach { tab ->
                themes(viewport, 2f, "bar_" + tab.name.lowercase(), "bottom", null, tab) { HomeSample() }
            }
            themes(viewport, 2f, "planner_alarms", "top", null, AppTab.Planner) {
                PlannerHost(PlannerSection.Alarms, {}, schedule = {}, alarms = {})
            }
            themes(viewport, 2f, "corner_decor", "top", null, AppTab.Corner) {
                AsaCornerHost(CornerSection.Owned, {}, owned = {}, shop = {})
            }
        }
    }

    @Test fun fallbackAndReducedMotion_360_200_lightAndDark() {
        themes(Wp3Compact, 2f, "system_font", "top", null, AppTab.Today, systemFont = true) { HomeSample() }
        themes(Wp3Compact, 2f, "sprite_after_live2d_failure", "action", "home_chat") { HomeSample() }
    }

    private fun homePair(viewport: Wp3Viewport, scale: Float) {
        themes(viewport, scale, "first_day", "top") { HomeSample() }
        themes(viewport, scale, "first_day", "action", "complete_wake") { HomeSample() }
    }

    private fun questPair(viewport: Wp3Viewport, scale: Float) {
        themes(viewport, scale, "pending", "top", null, AppTab.SmallTasks) { QuestSample() }
        themes(viewport, scale, "pending", "bottom", "quest_personal_goal", AppTab.SmallTasks) { QuestSample() }
    }

    private fun themes(
        viewport: Wp3Viewport,
        scale: Float,
        specimen: String,
        anchor: String,
        scrollTo: String? = null,
        selected: AppTab = AppTab.Today,
        systemFont: Boolean = false,
        content: @Composable () -> Unit,
    ) {
        listOf(false, true).forEach { dark ->
            composeRule.captureWp3(viewport, dark, scale, specimen, anchor, scrollTo, systemFont, selected, content)
        }
    }
}

private val sampleNow = Instant.parse("2026-11-10T00:00:00Z")
private val sampleDate = LocalDate(2026, 11, 10)

@Composable
private fun HomeSample(
    done: Boolean = false,
    errorId: String? = null,
    alarm: HomeUtilityState<io.github.tavantuan24.asalife.feature.home.NextHomeAlarm> = HomeUtilityState.Ready(null),
    schedule: HomeUtilityState<io.github.tavantuan24.asalife.feature.home.UpcomingHomeSchedule> = HomeUtilityState.Ready(null),
) {
    HomeScreen(
        state = HomeUiState.Content(UserProfile("wp3-user", "Nguyễn Thảo Uyên", "UNSET", 0L, nameProvided = true), 50L),
        onRetry = {},
        onOpenAlarms = {},
        onOpenSettings = {},
        character = stillCharacter(),
        motionAllowed = false,
        modifier = Modifier.fillMaxSize(),
        questsState = questContent(done, errorId, busy = null),
        summaryState = HomeSummaryState(
            snapshot = TimeSnapshot(sampleNow, TimeZone.of("Asia/Saigon"), sampleDate),
            alarm = alarm,
            schedule = schedule,
        ),
    )
}

@Composable
private fun QuestSample(done: Boolean = false, busy: String? = null, error: String? = null, message: String? = null) {
    QuestsScreen(state = questContent(done, error, busy, message), onComplete = { _, _, _ -> }, onRetry = {}, modifier = Modifier.fillMaxSize())
}

private fun questContent(done: Boolean, error: String?, busy: String?, message: String? = null): QuestsUiState.Content {
    fun quest(id: String, title: String, reward: Long) = DailyQuest(
        QuestDefinition(id, title, "DAILY", reward, 1, true),
        QuestAttempt("wp3-" + id + "-1", id, sampleDate, 1, if (done) QuestStatus.CLAIMED else QuestStatus.AVAILABLE),
        if (done) 1 else 0,
        if (done) reward else 0L,
    )
    return QuestsUiState.Content(
        date = sampleDate,
        zoneId = "Asia/Saigon",
        balance = if (done) 150L else 50L,
        dailyEarned = if (done) 100L else 0L,
        dailyMaximum = 100L,
        quests = listOf(quest("wake", "Thức dậy", 30), quest("start_day", "Bắt đầu ngày", 20), quest("personal_goal", "Mục tiêu", 50)),
        busyQuestId = busy,
        message = message ?: if (error != null) "Chưa lưu được. Thử lại nhé." else null,
        actionErrorQuestId = error,
    )
}

private fun stillCharacter() = AsaPresentationState(
    AsaAnimationState(AsaExpression.IDLE, AsaReactionPhase.REST, sampleNow, sampleNow, null, sampleNow, sampleNow, null, sampleNow),
    null,
)
