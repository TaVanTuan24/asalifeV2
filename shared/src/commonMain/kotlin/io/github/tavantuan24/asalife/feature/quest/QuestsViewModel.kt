package io.github.tavantuan24.asalife.feature.quest

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.domain.focus.FocusPolicy
import io.github.tavantuan24.asalife.domain.model.DailyQuest
import io.github.tavantuan24.asalife.domain.model.CompleteQuestResult
import io.github.tavantuan24.asalife.domain.model.DayProgress
import io.github.tavantuan24.asalife.domain.model.DayStreak
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.QuestRepository
import io.github.tavantuan24.asalife.domain.time.LocalDayObserver
import io.github.tavantuan24.asalife.domain.usecase.CompleteQuestUseCase
import io.github.tavantuan24.asalife.domain.usecase.ObserveWalletUseCase
import io.github.tavantuan24.asalife.feature.home.AsaInteractionController
import io.github.tavantuan24.asalife.platform.NoOpSoundPlayer
import io.github.tavantuan24.asalife.platform.SoundEffect
import io.github.tavantuan24.asalife.platform.SoundPlayer
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

class QuestsViewModel(
    private val profileRepository: ProfileRepository,
    private val questRepository: QuestRepository,
    private val completeQuest: CompleteQuestUseCase,
    private val observeWallet: ObserveWalletUseCase,
    private val localDayObserver: LocalDayObserver,
    private val timeChanges: Flow<Unit>,
    private val character: AsaInteractionController,
    private val sounds: SoundPlayer = NoOpSoundPlayer,
) : ViewModel() {
    private val _state = MutableStateFlow<QuestsUiState>(QuestsUiState.Loading)
    private var goalSave: GoalSave? = null
    private var goalRequests = 0
    val state: StateFlow<QuestsUiState> = _state.asStateFlow()

    private var profileJob: Job? = null
    private var dayJob: Job? = null
    private var userId: String? = null
    private var resumed = false
    private var actionBusy = false
    private var busyQuestId: String? = null
    private var message: String? = null
    private var actionErrorQuestId: String? = null
    private var loaded = false
    private var lastDate: LocalDate? = null
    private var lastZone: String? = null
    private var lastBalance: Long = 0L
    private var lastQuests: List<DailyQuest> = emptyList()
    private var lastWeek: List<DayProgress> = emptyList()
    private var lastStreak: DayStreak = DayStreak.NONE
    private var dayGeneration = 0

    init {
        loadProfile()
    }

    fun retry() {
        if (_state.value is QuestsUiState.Loading) return
        loaded = false
        message = null
        userId = null
        dayJob?.cancel()
        loadProfile()
    }

    fun onResume() {
        resumed = true
        if (userId != null) {
            startDayLoop()
        }
    }

    fun onPause() {
        resumed = false
        dayJob?.cancel()
        dayJob = null
    }

    fun onComplete(questId: String, attemptId: String, displayedDate: LocalDate) {
        if (actionBusy) return
        val current = _state.value as? QuestsUiState.Content ?: return
        val id = userId ?: return
        if (current.quests.none { it.definition.id == questId && it.attempt.id == attemptId }) return
        // Only a finished 25-minute session completes the focus task.
        if (questId == FocusPolicy.QUEST_ID) return
        actionBusy = true
        busyQuestId = questId
        message = null
        actionErrorQuestId = null
        publish()
        val generation = dayGeneration
        viewModelScope.launch {
            try {
                val result = completeQuest(id, questId, displayedDate, attemptId)
                if (result is CompleteQuestResult.Awarded) {
                    sounds.play(SoundEffect.COIN)
                    character.onQuestAwarded(result.transactionId)
                }
                if (generation != dayGeneration) return@launch
                message = QuestMessages.forResult(result)
                actionErrorQuestId = if (QuestMessages.isCommandError(result)) questId else null
                if (result is CompleteQuestResult.DayChanged) {
                    loaded = false
                    lastQuests = emptyList()
                    _state.value = QuestsUiState.Loading
                    if (resumed) {
                        startDayLoop()
                    } else {
                        dayJob?.cancel()
                        dayJob = null
                        dayGeneration += 1
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                if (generation == dayGeneration) {
                    message = QuestMessages.ACTION_ERROR
                    actionErrorQuestId = questId
                }
            } finally {
                actionBusy = false
                busyQuestId = null
                if (loaded) {
                    publish()
                }
            }
        }
    }

    /** One goal write at a time. A failure keeps the editor's text; only success closes it. */
    fun onSaveGoal(text: String) {
        val id = userId ?: return
        if (goalSave?.status == GoalSaveStatus.SAVING) return
        val request = ++goalRequests
        goalSave = GoalSave(request, text, GoalSaveStatus.SAVING)
        publish()
        viewModelScope.launch {
            val saved = try {
                questRepository.setPersonalGoal(id, text)
                true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                false
            }
            if (goalSave?.request != request) return@launch
            goalSave = GoalSave(request, text, if (saved) GoalSaveStatus.SAVED else GoalSaveStatus.FAILED)
            publish()
        }
    }

    private fun loadProfile() {
        profileJob?.cancel()
        _state.value = QuestsUiState.Loading
        profileJob = viewModelScope.launch {
            try {
                userId = profileRepository.initialize().id
                if (resumed) {
                    startDayLoop()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                _state.value = QuestsUiState.Error
            }
        }
    }

    private fun startDayLoop() {
        val id = userId ?: return
        val generation = ++dayGeneration
        dayJob?.cancel()
        dayJob = viewModelScope.launch {
            try {
                localDayObserver.observe(timeChanges).collectLatest {
                    val prepared = questRepository.prepareDay(id)
                    combine(
                        questRepository.observeDay(id, prepared.localDate),
                        observeWallet(id),
                        questRepository.observeWeek(id, prepared.localDate),
                        questRepository.observeStreak(id, prepared.localDate),
                    ) { quests, balance, week, streak ->
                        lastWeek = week
                        lastStreak = streak
                        Triple(prepared, quests, balance)
                    }.collect { (snap, quests, balance) ->
                        if (generation != dayGeneration) return@collect
                        val dayMoved = loaded && lastDate != null && lastDate != snap.localDate
                        val zoneMoved = loaded && lastZone != null && lastZone != snap.zone.id
                        loaded = true
                        if (dayMoved || zoneMoved) {
                            if (message != QuestMessages.DAY_CHANGED) message = null
                            actionErrorQuestId = null
                        }
                        lastDate = snap.localDate
                        lastZone = snap.zone.id
                        lastQuests = quests
                        lastBalance = balance
                        publish()
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                if (generation != dayGeneration) return@launch
                loaded = false
                lastQuests = emptyList()
                _state.value = QuestsUiState.Error
            }
        }
    }

    private fun publish() {
        if (!loaded || lastDate == null || lastZone == null) return
        if (lastQuests.isEmpty()) {
            _state.value = QuestsUiState.Empty
            return
        }
        val earnedToday = lastQuests.sumOf { it.earnedAmount }
        val maxToday = lastQuests.sumOf { it.definition.rewardAmount }
        _state.value = QuestsUiState.Content(
            date = lastDate!!,
            zoneId = lastZone!!,
            balance = lastBalance,
            dailyEarned = earnedToday,
            dailyMaximum = maxToday,
            quests = lastQuests,
            busyQuestId = busyQuestId,
            message = message,
            actionErrorQuestId = actionErrorQuestId,
            earnedToday = earnedToday,
            maxToday = maxToday,
            week = lastWeek,
            streak = lastStreak,
            goalSave = goalSave,
        )
    }
}
