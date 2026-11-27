package io.github.tavantuan24.asalife.feature.quest

import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.domain.model.CompleteQuestResult
import io.github.tavantuan24.asalife.domain.model.DailyQuest
import io.github.tavantuan24.asalife.domain.model.QuestAttempt
import io.github.tavantuan24.asalife.domain.model.QuestDefinition
import io.github.tavantuan24.asalife.domain.model.QuestStatus
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.QuestRepository
import io.github.tavantuan24.asalife.domain.repository.WalletRepository
import io.github.tavantuan24.asalife.domain.time.LocalDayObserver
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.time.TimeSnapshot
import io.github.tavantuan24.asalife.domain.time.TimeZoneProvider
import io.github.tavantuan24.asalife.domain.usecase.CompleteQuestUseCase
import io.github.tavantuan24.asalife.domain.usecase.ObserveWalletUseCase
import io.github.tavantuan24.asalife.art.AsaReactionPhase
import io.github.tavantuan24.asalife.feature.home.AsaSurface
import io.github.tavantuan24.asalife.feature.home.DialogueLineId
import io.github.tavantuan24.asalife.feature.home.AsaInteractionController
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class QuestsViewModelTest {
    @Test
    fun loadingEmptyAndRetry_followRepositoryAndCancelSafely() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val gate = CompletableDeferred<Unit>()
            var fail = false
            val quests = fakeQuests(emptyMap())
            val viewModel = model(gate, { fail }, quests)
            runCurrent()
            assertEquals(QuestsUiState.Loading, viewModel.state.value)
            gate.complete(Unit)
            viewModel.onResume()
            runCurrent()
            assertTrue(viewModel.state.value is QuestsUiState.Empty)
            fail = true
            viewModel.retry()
            runCurrent()
            assertEquals(QuestsUiState.Error, viewModel.state.value)
            assertFalse(viewModel.state.value.toString().contains("database unavailable"))
            fail = false
            viewModel.retry()
            viewModel.onResume()
            runCurrent()
            assertTrue(viewModel.state.value is QuestsUiState.Empty)
            viewModel.viewModelScope.cancel()
            runCurrent()
            assertFalse(viewModel.state.value is QuestsUiState.Error)
            viewModel.onPause()
            viewModel.viewModelScope.cancel()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun tenTaps_reuseDisplayedAttemptAndRefreshFromRoom() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val date = LocalDate.parse("2026-11-03")
            val flows = mutableMapOf(date to MutableStateFlow(listOf(sample(date, false))))
            val calls = mutableListOf<String>()
            val hold = CompletableDeferred<CompleteQuestResult>()
            val balance = MutableStateFlow(50L)
            val quests = object : QuestRepository {
                override suspend fun prepareDay(userId: String) = snap()
                override fun observeDay(userId: String, date: LocalDate): Flow<List<DailyQuest>> =
                    flows.getOrPut(date) { MutableStateFlow(listOf(sample(date, false))) }
                override suspend fun complete(userId: String, questId: String, displayedDate: LocalDate, attemptId: String): CompleteQuestResult {
                    calls += attemptId
                    return hold.await()
                }
            }
            val viewModel = model(CompletableDeferred<Unit>().also { it.complete(Unit) }, { false }, quests, balance)
            viewModel.onResume()
            runCurrent()
            val content = viewModel.state.value as QuestsUiState.Content
            assertEquals(0L, content.earnedToday)
            assertEquals(30L, content.maxToday)
            repeat(10) { viewModel.onComplete("wake", "attempt-1", content.date) }
            runCurrent()
            assertEquals(listOf("attempt-1"), calls)
            assertEquals(50L, (viewModel.state.value as QuestsUiState.Content).balance)
            assertEquals(null, (viewModel.state.value as QuestsUiState.Content).message)
            assertEquals(null, (viewModel.state.value as QuestsUiState.Content).actionErrorQuestId)
            hold.complete(CompleteQuestResult.Awarded("tx", 30L))
            runCurrent()
            assertEquals(50L, (viewModel.state.value as QuestsUiState.Content).balance)
            assertEquals("Xong rồi · +30 xu", (viewModel.state.value as QuestsUiState.Content).message)
            assertEquals(null, (viewModel.state.value as QuestsUiState.Content).actionErrorQuestId)
            balance.value = 80L
            flows.getValue(date).value = listOf(sample(date, true))
            runCurrent()
            val updated = viewModel.state.value as QuestsUiState.Content
            assertEquals(80L, updated.balance)
            assertEquals(30L, updated.earnedToday)
            assertEquals(30L, updated.maxToday)
            assertTrue(updated.quests.single().completedToday)
            assertTrue(updated.quests.single().limitReached)
            assertFalse(updated.quests.single().canComplete)
            viewModel.onPause()
            viewModel.viewModelScope.cancel()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun dayAndZoneChanges_refreshWhileVisibleAndOnResume() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            var instant = Instant.parse("2026-11-03T12:00:00Z")
            val clock = object : Clock { override fun now() = instant }
            val time = TimeEnvironment(clock, TimeZoneProvider { TimeZone.UTC })
            val flows = mutableMapOf<LocalDate, MutableStateFlow<List<DailyQuest>>>()
            val quests = object : QuestRepository {
                override suspend fun prepareDay(userId: String) = time.snapshot()
                override fun observeDay(userId: String, date: LocalDate) =
                    flows.getOrPut(date) { MutableStateFlow(listOf(sample(date, false))) }
                override suspend fun complete(userId: String, questId: String, displayedDate: LocalDate, attemptId: String) =
                    CompleteQuestResult.Awarded("tx", 30L)
            }
            val refreshes = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
            val viewModel = QuestsViewModel(
                profile(),
                quests,
                CompleteQuestUseCase(quests),
                ObserveWalletUseCase(wallet(MutableStateFlow(50L))),
                LocalDayObserver(time),
                refreshes,
                AsaInteractionController(time),
            )
            viewModel.onResume()
            runCurrent()
            assertEquals(LocalDate.parse("2026-11-03"), (viewModel.state.value as QuestsUiState.Content).date)
            instant = Instant.parse("2026-11-04T00:00:00Z")
            refreshes.tryEmit(Unit)
            runCurrent()
            assertEquals(LocalDate.parse("2026-11-04"), (viewModel.state.value as QuestsUiState.Content).date)
            flows.getValue(LocalDate.parse("2026-11-03")).value = listOf(sample(LocalDate.parse("2026-11-03"), true))
            runCurrent()
            assertEquals(LocalDate.parse("2026-11-04"), (viewModel.state.value as QuestsUiState.Content).date)
            viewModel.onPause()
            instant = Instant.parse("2026-11-05T00:00:00Z")
            advanceTimeBy(48L * 60L * 60L * 1000L)
            runCurrent()
            assertEquals(LocalDate.parse("2026-11-04"), (viewModel.state.value as QuestsUiState.Content).date)
            viewModel.onResume()
            runCurrent()
            assertEquals(LocalDate.parse("2026-11-05"), (viewModel.state.value as QuestsUiState.Content).date)
            viewModel.onPause()
            viewModel.viewModelScope.cancel()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun staleCompletion_refreshesPreparedDayWithoutReplayingCommand() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            var instant = Instant.parse("2026-11-03T23:59:59Z")
            val clock = object : Clock { override fun now() = instant }
            val time = TimeEnvironment(clock, TimeZoneProvider { TimeZone.UTC })
            var prepares = 0
            val calls = mutableListOf<String>()
            val flows = mutableMapOf<LocalDate, MutableStateFlow<List<DailyQuest>>>()
            val quests = object : QuestRepository {
                override suspend fun prepareDay(userId: String): io.github.tavantuan24.asalife.domain.time.TimeSnapshot {
                    prepares += 1
                    if (prepares >= 2) instant = Instant.parse("2026-11-04T00:00:00Z")
                    return time.snapshot()
                }
                override fun observeDay(userId: String, date: LocalDate) =
                    flows.getOrPut(date) { MutableStateFlow(listOf(sample(date, false))) }
                override suspend fun complete(userId: String, questId: String, displayedDate: LocalDate, attemptId: String): CompleteQuestResult {
                    calls += displayedDate.toString()
                    return CompleteQuestResult.DayChanged
                }
            }
            val viewModel = QuestsViewModel(profile(), quests, CompleteQuestUseCase(quests), ObserveWalletUseCase(wallet(MutableStateFlow(50L))), LocalDayObserver(time), MutableSharedFlow(), AsaInteractionController(time))
            viewModel.onResume()
            runCurrent()
            val content = viewModel.state.value as QuestsUiState.Content
            viewModel.onComplete("wake", "attempt-1", content.date)
            runCurrent()
            assertEquals(listOf("2026-11-03"), calls)
            assertEquals(LocalDate.parse("2026-11-04"), (viewModel.state.value as QuestsUiState.Content).date)
            assertTrue(prepares >= 2)
            viewModel.onPause()
            viewModel.viewModelScope.cancel()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun automaticMidnight_withoutRefreshEvent_advancesVisibleDay() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val base = Instant.parse("2026-11-03T23:59:59Z")
            val clock = object : Clock {
                override fun now() = Instant.fromEpochMilliseconds(base.toEpochMilliseconds() + testScheduler.currentTime)
            }
            val time = TimeEnvironment(clock, TimeZoneProvider { TimeZone.UTC })
            val cancelled = mutableListOf<LocalDate>()
            val quests = object : QuestRepository {
                override suspend fun prepareDay(userId: String) = time.snapshot()
                override fun observeDay(userId: String, date: LocalDate) = kotlinx.coroutines.flow.callbackFlow {
                    trySend(listOf(sample(date, false)))
                    awaitClose { cancelled += date }
                }
                override suspend fun complete(userId: String, questId: String, displayedDate: LocalDate, attemptId: String) = CompleteQuestResult.InvalidQuest
            }
            val viewModel = QuestsViewModel(profile(), quests, CompleteQuestUseCase(quests), ObserveWalletUseCase(wallet(MutableStateFlow(50L))), LocalDayObserver(time), MutableSharedFlow(), AsaInteractionController(time))
            viewModel.onResume()
            runCurrent()
            assertEquals(LocalDate.parse("2026-11-03"), (viewModel.state.value as QuestsUiState.Content).date)
            viewModel.onComplete("wake", "attempt-1", LocalDate.parse("2026-11-03"))
            runCurrent()
            val failed = viewModel.state.value as QuestsUiState.Content
            assertEquals("wake", failed.actionErrorQuestId)
            assertEquals(QuestMessages.ACTION_ERROR, failed.message)
            assertFalse(failed.quests.single().completedToday)
            advanceTimeBy(1_000)
            runCurrent()
            assertEquals(LocalDate.parse("2026-11-04"), (viewModel.state.value as QuestsUiState.Content).date)
            assertEquals(null, (viewModel.state.value as QuestsUiState.Content).actionErrorQuestId)
            assertEquals(null, (viewModel.state.value as QuestsUiState.Content).message)
            assertTrue(cancelled.contains(LocalDate.parse("2026-11-03")))
            viewModel.onPause()
            viewModel.viewModelScope.cancel()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun timezoneChange_sameInstant_refreshesDateAndRestoresClaimsWhenReturning() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val instant = Instant.parse("2026-11-03T18:00:00Z")
            var zone: TimeZone = TimeZone.UTC
            val time = TimeEnvironment(object : Clock { override fun now() = instant }, TimeZoneProvider { zone })
            val calls = mutableListOf<String>()
            val flows = mutableMapOf<LocalDate, MutableStateFlow<List<DailyQuest>>>()
            val quests = object : QuestRepository {
                override suspend fun prepareDay(userId: String) = time.snapshot()
                override fun observeDay(userId: String, date: LocalDate) = flows.getOrPut(date) { MutableStateFlow(listOf(sample(date, date == LocalDate.parse("2026-11-03")))) }
                override suspend fun complete(userId: String, questId: String, displayedDate: LocalDate, attemptId: String): CompleteQuestResult {
                    calls += displayedDate.toString()
                    return CompleteQuestResult.AlreadyClaimed("tx")
                }
            }
            val refreshes = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
            val viewModel = QuestsViewModel(profile(), quests, CompleteQuestUseCase(quests), ObserveWalletUseCase(wallet(MutableStateFlow(80L))), LocalDayObserver(time), refreshes, AsaInteractionController(time))
            viewModel.onResume()
            runCurrent()
            assertEquals(LocalDate.parse("2026-11-03"), (viewModel.state.value as QuestsUiState.Content).date)
            viewModel.onComplete("wake", "attempt-1", LocalDate.parse("2026-11-03"))
            runCurrent()
            assertEquals(QuestMessages.DONE, (viewModel.state.value as QuestsUiState.Content).message)
            zone = TimeZone.of("Asia/Saigon")
            refreshes.tryEmit(Unit)
            runCurrent()
            val shifted = viewModel.state.value as QuestsUiState.Content
            assertEquals(LocalDate.parse("2026-11-04"), shifted.date)
            assertEquals(null, shifted.message)
            assertEquals(null, shifted.actionErrorQuestId)
            zone = TimeZone.UTC
            refreshes.tryEmit(Unit)
            runCurrent()
            val restored = viewModel.state.value as QuestsUiState.Content
            assertEquals(LocalDate.parse("2026-11-03"), restored.date)
            assertTrue(restored.quests.single().completedToday)
            assertEquals(listOf("2026-11-03"), calls)
            viewModel.onPause()
            viewModel.viewModelScope.cancel()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun resumeDuringHeldCompletion_clearsBusyAfterFailure() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val date = LocalDate.parse("2026-11-03")
            val flows = mutableMapOf(date to MutableStateFlow(listOf(sample(date, false))))
            val hold = CompletableDeferred<Unit>()
            var calls = 0
            val quests = object : QuestRepository {
                override suspend fun prepareDay(userId: String) = snap()
                override fun observeDay(userId: String, date: LocalDate) =
                    flows.getOrPut(date) { MutableStateFlow(listOf(sample(date, false))) }
                override suspend fun complete(
                    userId: String,
                    questId: String,
                    displayedDate: LocalDate,
                    attemptId: String,
                ): CompleteQuestResult {
                    calls += 1
                    hold.await()
                    error("completion failed without a database write")
                }
            }
            val viewModel = model(CompletableDeferred<Unit>().also { it.complete(Unit) }, { false }, quests)
            viewModel.onResume()
            runCurrent()
            val content = viewModel.state.value as QuestsUiState.Content
            viewModel.onComplete("wake", "attempt-1", content.date)
            runCurrent()
            assertEquals("wake", (viewModel.state.value as QuestsUiState.Content).busyQuestId)
            assertEquals(null, (viewModel.state.value as QuestsUiState.Content).message)
            assertEquals(null, (viewModel.state.value as QuestsUiState.Content).actionErrorQuestId)
            assertEquals(1, calls)
            viewModel.onPause()
            flows.getValue(date).value = listOf(sample(date, false))
            viewModel.onResume()
            runCurrent()
            assertEquals("wake", (viewModel.state.value as QuestsUiState.Content).busyQuestId)
            assertTrue((viewModel.state.value as QuestsUiState.Content).quests.single().canComplete)
            hold.complete(Unit)
            runCurrent()
            val cleared = viewModel.state.value as QuestsUiState.Content
            assertEquals(null, cleared.busyQuestId)
            assertEquals(null, cleared.actionErrorQuestId)
            assertEquals(null, cleared.message)
            assertTrue(cleared.quests.single().canComplete)
            assertFalse(cleared.quests.single().completedToday)
            assertEquals(1, calls)
            viewModel.onPause()
            viewModel.viewModelScope.cancel()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun resumeDuringAward_notifiesAsaBeforeGenerationGuard() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val date = LocalDate.parse("2026-11-03")
            val flows = mutableMapOf(date to MutableStateFlow(listOf(sample(date, false))))
            val hold = CompletableDeferred<CompleteQuestResult>()
            var calls = 0
            val quests = object : QuestRepository {
                override suspend fun prepareDay(userId: String) = snap()
                override fun observeDay(userId: String, date: LocalDate) =
                    flows.getOrPut(date) { MutableStateFlow(listOf(sample(date, false))) }
                override suspend fun complete(
                    userId: String,
                    questId: String,
                    displayedDate: LocalDate,
                    attemptId: String,
                ): CompleteQuestResult {
                    calls += 1
                    return hold.await()
                }
            }
            val time = TimeEnvironment(
                object : Clock { override fun now() = Instant.parse("2026-11-03T12:00:00Z") },
                TimeZoneProvider { TimeZone.UTC },
            )
            val character = AsaInteractionController(time)
            val viewModel = QuestsViewModel(
                profile(),
                quests,
                CompleteQuestUseCase(quests),
                ObserveWalletUseCase(wallet(MutableStateFlow(50L))),
                LocalDayObserver(time),
                MutableSharedFlow(),
                character,
            )
            val visible = launch { character.runVisible(AsaSurface.HOME, emptyFlow()) }
            viewModel.onResume()
            runCurrent()
            val content = viewModel.state.value as QuestsUiState.Content
            viewModel.onComplete("wake", "attempt-1", content.date)
            runCurrent()
            viewModel.onPause()
            viewModel.onResume()
            runCurrent()
            assertEquals(AsaReactionPhase.REST, character.state.value.animation.phase)
            assertEquals(null, character.state.value.bubbleLine)
            assertEquals(null, (viewModel.state.value as QuestsUiState.Content).message)
            hold.complete(CompleteQuestResult.Awarded("tx-kept", 30L))
            runCurrent()
            assertEquals(AsaReactionPhase.CELEBRATING, character.state.value.animation.phase)
            assertEquals(DialogueLineId.QUEST_1, character.state.value.bubbleLine)
            assertEquals(null, (viewModel.state.value as QuestsUiState.Content).message)
            assertEquals(null, (viewModel.state.value as QuestsUiState.Content).actionErrorQuestId)
            assertEquals(1, calls)
            assertEquals(null, (viewModel.state.value as QuestsUiState.Content).busyQuestId)
            visible.cancel()
            viewModel.onPause()
            viewModel.viewModelScope.cancel()
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun snap(): TimeSnapshot {
        val instant = Instant.parse("2026-11-03T12:00:00Z")
        val zone = TimeZone.UTC
        return TimeSnapshot(instant, zone, instant.toLocalDateTime(zone).date)
    }

    @Test
    fun goalSaveFailure_isReportedWithoutPublishingSuccess() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val date = LocalDate.parse("2026-11-03")
            val writes = mutableListOf<String>()
            var fail = true
            val hold = CompletableDeferred<Unit>()
            val stored = MutableStateFlow(listOf(sample(date, false)))
            val quests = object : QuestRepository {
                override suspend fun prepareDay(userId: String) = snap()
                override fun observeDay(userId: String, date: LocalDate): Flow<List<DailyQuest>> = stored
                override suspend fun complete(userId: String, questId: String, displayedDate: LocalDate, attemptId: String) =
                    CompleteQuestResult.InvalidQuest
                override suspend fun setPersonalGoal(userId: String, text: String) {
                    writes += text
                    if (fail) error("disk")
                    hold.await()
                }
            }
            val viewModel = model(CompletableDeferred<Unit>().also { it.complete(Unit) }, { false }, quests)
            viewModel.onResume()
            runCurrent()
            viewModel.onSaveGoal("Đọc 20 trang")
            runCurrent()
            val failed = (viewModel.state.value as QuestsUiState.Content).goalSave
            assertEquals(GoalSaveStatus.FAILED, failed?.status)
            assertEquals("Đọc 20 trang", failed?.text)
            // The failure stays with the editor; no generic banner, no reward or quest change.
            assertEquals(null, (viewModel.state.value as QuestsUiState.Content).message)
            assertEquals(listOf(sample(date, false)), (viewModel.state.value as QuestsUiState.Content).quests)

            fail = false
            viewModel.onSaveGoal("Đọc 20 trang")
            runCurrent()
            val saving = (viewModel.state.value as QuestsUiState.Content).goalSave
            assertEquals(GoalSaveStatus.SAVING, saving?.status)
            // A second tap while the write is held is ignored.
            viewModel.onSaveGoal("Đọc 20 trang")
            runCurrent()
            assertEquals(listOf("Đọc 20 trang", "Đọc 20 trang"), writes)
            hold.complete(Unit)
            runCurrent()
            val done = (viewModel.state.value as QuestsUiState.Content).goalSave
            assertEquals(GoalSaveStatus.SAVED, done?.status)
            assertTrue(done!!.request > failed!!.request)
            viewModel.onPause()
            viewModel.viewModelScope.cancel()
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun sample(date: LocalDate, claimed: Boolean) = DailyQuest(
        QuestDefinition("wake", "Thức dậy", "WAKE", 30L, 1, true),
        QuestAttempt("attempt-1", "wake", date, 1, if (claimed) QuestStatus.CLAIMED else QuestStatus.AVAILABLE),
        if (claimed) 1 else 0,
        if (claimed) 30L else 0L,
    )

    private fun profile() = object : ProfileRepository {
        override suspend fun initialize() = UserProfile("user", "Bạn", "UNSET", 1L)
        override fun observeHome() = emptyFlow<io.github.tavantuan24.asalife.domain.model.HomeSnapshot?>()
    }

    private fun wallet(balance: MutableStateFlow<Long>) = object : WalletRepository {
        override fun observeBalance(userId: String) = balance
        override fun observeHistory(userId: String) = emptyFlow<List<io.github.tavantuan24.asalife.domain.model.WalletTransaction>>()
    }

    private fun model(
        gate: CompletableDeferred<Unit>,
        fail: () -> Boolean,
        quests: QuestRepository,
        balance: MutableStateFlow<Long> = MutableStateFlow(50L),
    ): QuestsViewModel {
        val profiles = object : ProfileRepository {
            override suspend fun initialize(): UserProfile {
                gate.await()
                if (fail()) error("database unavailable")
                return UserProfile("user", "Bạn", "UNSET", 1L)
            }
            override fun observeHome() = emptyFlow<io.github.tavantuan24.asalife.domain.model.HomeSnapshot?>()
        }
        return QuestsViewModel(
            profiles,
            quests,
            CompleteQuestUseCase(quests),
            ObserveWalletUseCase(wallet(balance)),
            LocalDayObserver(TimeEnvironment(object : Clock { override fun now() = Instant.parse("2026-11-03T12:00:00Z") }, TimeZoneProvider { TimeZone.UTC })),
            MutableSharedFlow(),
            AsaInteractionController(TimeEnvironment(object : Clock { override fun now() = Instant.parse("2026-11-03T12:00:00Z") }, TimeZoneProvider { TimeZone.UTC })),
        )
    }

    private fun fakeQuests(map: Map<LocalDate, List<DailyQuest>>) = object : QuestRepository {
        override suspend fun prepareDay(userId: String) = snap()
        override fun observeDay(userId: String, date: LocalDate) = MutableStateFlow(map[date].orEmpty())
        override suspend fun complete(userId: String, questId: String, displayedDate: LocalDate, attemptId: String) =
            CompleteQuestResult.InvalidQuest
    }
}
