package io.github.tavantuan24.asalife.feature.home

import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.domain.model.CompleteQuestResult
import io.github.tavantuan24.asalife.domain.model.DailyQuest
import io.github.tavantuan24.asalife.domain.model.HomeSnapshot
import io.github.tavantuan24.asalife.domain.model.QuestAttempt
import io.github.tavantuan24.asalife.domain.model.QuestDefinition
import io.github.tavantuan24.asalife.domain.model.QuestStatus
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.QuestRepository
import io.github.tavantuan24.asalife.domain.time.LocalDayObserver
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.time.TimeSnapshot
import io.github.tavantuan24.asalife.domain.time.TimeZoneProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class HomeTasksTest {
    private val now = Instant.parse("2026-11-03T12:00:00Z")
    private val time = TimeEnvironment(object : Clock { override fun now() = now }, TimeZoneProvider { TimeZone.UTC })
    private val today = now.toLocalDateTime(TimeZone.UTC).date

    @Test
    fun countsTodaysTasksWhileVisible_andFollowsCompletions() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val day = MutableStateFlow(listOf(quest("wake", done = true), quest("water", done = false), quest("walk", done = false)))
            val viewModel = model(fakeQuests(day))
            runCurrent()
            assertNull(viewModel.tasks.value) // not counted until Home is on screen
            viewModel.onResume()
            runCurrent()
            assertEquals(TodayTasks(done = 1, total = 3, nextTitle = "water"), viewModel.tasks.value)
            day.value = day.value.map { quest(it.definition.id, done = it.definition.id != "walk") }
            runCurrent()
            assertEquals(TodayTasks(done = 2, total = 3, nextTitle = "walk"), viewModel.tasks.value)
            viewModel.onPause()
            viewModel.viewModelScope.cancel()
            runCurrent()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun aFailingQuestStore_hidesTheTallyInsteadOfCrashingHome() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val broken = object : QuestRepository by fakeQuests(MutableStateFlow(emptyList())) {
                override suspend fun prepareDay(userId: String): TimeSnapshot = error("database unavailable")
            }
            val viewModel = model(broken)
            viewModel.onResume()
            runCurrent()
            assertNull(viewModel.tasks.value)
            assertEquals(41L, (viewModel.state.value as HomeUiState.Content).coinBalance)
            viewModel.onPause()
            viewModel.viewModelScope.cancel()
            runCurrent()
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun model(quests: QuestRepository): HomeViewModel {
        val profile = UserProfile("profile-1", "Bạn", "UNSET", 10L)
        val profiles = object : ProfileRepository {
            override suspend fun initialize() = profile
            override fun observeHome() = flowOf(HomeSnapshot(profile, 41L))
        }
        return HomeViewModel(
            repository = profiles,
            characterController = AsaInteractionController(time),
            timeChanges = MutableSharedFlow(),
            quests = quests,
            dayObserver = LocalDayObserver(time),
        )
    }

    private fun fakeQuests(day: MutableStateFlow<List<DailyQuest>>) = object : QuestRepository {
        override suspend fun prepareDay(userId: String) = TimeSnapshot(now, TimeZone.UTC, today)
        override fun observeDay(userId: String, date: LocalDate) = if (date == today) day else MutableStateFlow(emptyList())
        override suspend fun complete(userId: String, questId: String, displayedDate: LocalDate, attemptId: String) =
            CompleteQuestResult.InvalidQuest
    }

    private fun quest(id: String, done: Boolean) = DailyQuest(
        QuestDefinition(id, id, "WAKE", 30L, 1, true),
        QuestAttempt("attempt-$id", id, today, 1, if (done) QuestStatus.CLAIMED else QuestStatus.AVAILABLE),
        if (done) 1 else 0,
        if (done) 30L else 0L,
    )
}
