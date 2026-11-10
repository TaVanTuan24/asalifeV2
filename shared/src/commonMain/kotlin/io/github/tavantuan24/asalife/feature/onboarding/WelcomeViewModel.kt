package io.github.tavantuan24.asalife.feature.onboarding

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.domain.model.NameEdit
import io.github.tavantuan24.asalife.domain.model.ProfileFieldError
import io.github.tavantuan24.asalife.domain.model.ProfilePatch
import io.github.tavantuan24.asalife.domain.model.ProfileSaveResult
import io.github.tavantuan24.asalife.domain.model.ProfileValidator
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.SettingsRepository
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class WelcomeViewModel(
    private val profiles: ProfileRepository,
    private val settings: SettingsRepository?,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    private val _state = MutableStateFlow(readInitial())
    val state: StateFlow<WelcomeUiState> = _state.asStateFlow()
    private var loadJob: Job? = null

    init {
        reconcile()
    }

    fun expandName() {
        val current = _state.value
        if (current.saving || current.completed || current.loading) return
        savedState[KEY_EXPANDED] = true
        _state.value = current.copy(nameExpanded = true)
    }

    fun collapseName() {
        val current = _state.value
        if (current.saving || current.completed) return
        savedState[KEY_EXPANDED] = false
        _state.value = current.copy(nameExpanded = false)
    }

    fun onNameChange(value: String) {
        val current = _state.value
        if (current.saving || current.completed) return
        savedState[KEY_NAME] = value
        _state.value = current.copy(name = value, nameError = null, saveFailure = null)
    }

    fun continueToApp() {
        val current = _state.value
        if (!canSubmit(current)) return
        val trimmed = current.name.trim()
        val named = current.nameExpanded && trimmed.isNotEmpty()
        if (named && trimmed.length > ProfileValidator.MAX_NAME) {
            _state.value = current.copy(nameError = ProfileFieldError.NAME_TOO_LONG, saveFailure = null)
            return
        }
        if (named) submitNamed(trimmed) else submitUnnamed()
    }

    fun continueWithoutName() {
        if (!canSubmit(_state.value)) return
        submitUnnamed()
    }

    fun retryInitialization() {
        val current = _state.value
        if (current.saving || current.completed) return
        if (current.loadFailed) {
            _state.value = current.copy(loading = true, loadFailed = false)
            reconcile()
            return
        }
        when (current.saveFailure) {
            WelcomeSaveFailure.Named -> retryNamed(current)
            WelcomeSaveFailure.Unnamed -> submitUnnamed()
            null -> Unit
        }
    }

    private fun retryNamed(current: WelcomeUiState) {
        val trimmed = current.name.trim()
        if (trimmed.isEmpty()) {
            _state.value = current.copy(nameError = ProfileFieldError.NAME_BLANK, saveFailure = null)
            return
        }
        if (trimmed.length > ProfileValidator.MAX_NAME) {
            _state.value = current.copy(nameError = ProfileFieldError.NAME_TOO_LONG, saveFailure = null)
            return
        }
        submitNamed(trimmed)
    }

    private fun canSubmit(current: WelcomeUiState): Boolean =
        !current.loading && !current.saving && !current.completed && !current.loadFailed

    private fun submitNamed(trimmed: String) {
        _state.value = _state.value.copy(saving = true, saveFailure = null, nameError = null)
        viewModelScope.launch {
            try {
                when (val result = profiles.saveProfilePatch(ProfilePatch(name = NameEdit.Confirm(trimmed)), true)) {
                    is ProfileSaveResult.Saved -> _state.value = _state.value.copy(saving = false, completed = true, saveFailure = null)
                    is ProfileSaveResult.Rejected -> _state.value = _state.value.copy(
                        saving = false,
                        completed = false,
                        saveFailure = null,
                        nameError = result.errors.firstOrNull(),
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                logWizardFailure("named")
                _state.value = _state.value.copy(saving = false, completed = false, saveFailure = WelcomeSaveFailure.Named)
            }
        }
    }

    private fun submitUnnamed() {
        _state.value = _state.value.copy(saving = true, saveFailure = null, nameError = null)
        viewModelScope.launch {
            try {
                profiles.skipOnboarding()
                _state.value = _state.value.copy(saving = false, completed = true, saveFailure = null)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                logWizardFailure("unnamed")
                _state.value = _state.value.copy(saving = false, completed = false, saveFailure = WelcomeSaveFailure.Unnamed)
            }
        }
    }

    private fun reconcile() {
        if (loadJob?.isActive == true) return
        loadJob = viewModelScope.launch {
            try {
                val profile = profiles.initialize()
                val done = settings?.onboardingComplete(profile.id) == true
                _state.value = _state.value.copy(loading = false, loadFailed = false, completed = done)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                logWizardFailure("init")
                _state.value = _state.value.copy(loading = false, loadFailed = true, completed = false)
            }
        }
    }

    private fun readInitial(): WelcomeUiState {
        if (!savedState.keys().contains(KEY_NAME)) savedState[KEY_NAME] = ""
        if (!savedState.keys().contains(KEY_EXPANDED)) savedState[KEY_EXPANDED] = false
        return WelcomeUiState(
            loading = true,
            name = savedState.get<String>(KEY_NAME).orEmpty(),
            nameExpanded = savedState.get<Boolean>(KEY_EXPANDED) == true,
        )
    }

    private companion object {
        const val KEY_NAME = "wp2_name"
        const val KEY_EXPANDED = "wp2_name_expanded"
    }
}

internal expect fun logWizardFailure(stage: String)
