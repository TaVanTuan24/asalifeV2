package io.github.tavantuan24.asalife.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.QuestRepository
import io.github.tavantuan24.asalife.domain.time.LocalDayObserver
import io.github.tavantuan24.asalife.domain.repository.SettingsRepository
import io.github.tavantuan24.asalife.platform.CharacterRenderMode
import io.github.tavantuan24.asalife.platform.NoOpSoundPlayer
import io.github.tavantuan24.asalife.platform.SoundEffect
import io.github.tavantuan24.asalife.platform.SoundPlayer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class HomeViewModel(
    private val repository: ProfileRepository,
    private val characterController: AsaInteractionController,
    private val timeChanges: Flow<Unit>,
    private val sounds: SoundPlayer = NoOpSoundPlayer,
    private val settings: SettingsRepository? = null,
    private val quests: QuestRepository? = null,
    private val dayObserver: LocalDayObserver? = null,
) : ViewModel() {
    private val _state = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val state: StateFlow<HomeUiState> = _state.asStateFlow()
    val character: StateFlow<AsaPresentationState> = characterController.state
    private val _renderMode = MutableStateFlow(
        if (settings == null) CharacterRenderMode.SPRITE else CharacterRenderMode.LIVE2D,
    )
    val renderMode: StateFlow<CharacterRenderMode> = _renderMode.asStateFlow()
    private val _live2dFailed = MutableStateFlow(false)
    val live2dFailed: StateFlow<Boolean> = _live2dFailed.asStateFlow()
    private val _profileIncomplete = MutableStateFlow(false)
    val profileIncomplete: StateFlow<Boolean> = _profileIncomplete.asStateFlow()
    private val _tasks = MutableStateFlow<TodayTasks?>(null)
    val tasks: StateFlow<TodayTasks?> = _tasks.asStateFlow()
    private var job: Job? = null
    private var visibleJob: Job? = null

    init {
        val settingsRepository = settings
        if (settingsRepository != null) {
            viewModelScope.launch {
                val profile = runCatching { repository.initialize() }.getOrNull() ?: return@launch
                launch {
                    settingsRepository.observeCharacterRenderMode(profile.id).collect { stored ->
                        applyRenderMode(CharacterRenderMode.fromStored(stored))
                    }
                }
                launch {
                    settingsRepository.observeProfileIncomplete(profile.id).collect { incomplete ->
                        _profileIncomplete.value = incomplete == true
                    }
                }
            }
        }
        begin()
    }

    fun onTapAsa() {
        sounds.play(SoundEffect.TAP)
        characterController.onTap()
    }

    fun onTapAsaLive2d() {
        sounds.play(SoundEffect.TAP)
        characterController.onTap(withLine = false)
    }

    fun markLive2dFailed() {
        _live2dFailed.value = true
    }

    private fun applyRenderMode(mode: CharacterRenderMode) {
        if (mode == CharacterRenderMode.LIVE2D && _renderMode.value != CharacterRenderMode.LIVE2D) {
            _live2dFailed.value = false
        }
        _renderMode.value = mode
    }

    fun onResume() {
        if (visibleJob?.isActive == true) return
        visibleJob = viewModelScope.launch {
            launch { watchTasks() }
            characterController.runVisible(AsaSurface.HOME, timeChanges)
        }
    }

    /** Today's task tally while Home is visible; a new local day prepares and counts the new list. */
    private suspend fun watchTasks() {
        val repo = quests ?: return
        val observer = dayObserver ?: return
        try {
            val userId = repository.initialize().id
            observer.observe(timeChanges).collectLatest {
                val day = repo.prepareDay(userId)
                repo.observeDay(userId, day.localDate).collect { list ->
                    val next = list.firstOrNull { !it.completedToday }
                    _tasks.value = TodayTasks(
                        done = list.count { it.completedToday },
                        total = list.size,
                        nextTitle = next?.let { it.customTitle ?: it.definition.title },
                    )
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            // The HUD just hides the chip; Asa and the rest of Home keep working.
            _tasks.value = null
        }
    }

    fun onPause() {
        visibleJob?.cancel()
        visibleJob = null
    }

    fun retry() {
        if (_state.value is HomeUiState.Loading || _state.value is HomeUiState.Content) {
            return
        }
        begin()
    }

    private fun begin() {
        job?.cancel()
        _state.value = HomeUiState.Loading
        job = viewModelScope.launch {
            try {
                repository.initialize()
                repository.observeHome().collect { snapshot ->
                    _state.value = if (snapshot == null) {
                        HomeUiState.Empty
                    } else {
                        HomeUiState.Content(
                            profile = snapshot.profile,
                            coinBalance = snapshot.coinBalance,
                            equippedOutfitId = snapshot.equippedOutfitId,
                            equippedOutfitName = snapshot.equippedOutfitName,
                            equippedOutfitAssetKey = snapshot.equippedOutfitAssetKey,
                            equippedAccessoryId = snapshot.equippedAccessoryId,
                            equippedAccessoryName = snapshot.equippedAccessoryName,
                            equippedAccessoryAssetKey = snapshot.equippedAccessoryAssetKey,
                            equippedEyewearId = snapshot.equippedEyewearId,
                            equippedEyewearName = snapshot.equippedEyewearName,
                            equippedEyewearAssetKey = snapshot.equippedEyewearAssetKey,
                            equippedDecorations = snapshot.equippedDecorations,
                            equippedDecorationId = snapshot.equippedDecorationId,
                            equippedDecorationName = snapshot.equippedDecorationName,
                            equippedDecorationAssetKey = snapshot.equippedDecorationAssetKey,
                        )
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                _state.value = HomeUiState.Error
            }
        }
    }
}
