package io.github.tavantuan24.asalife.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.domain.model.ProfileDraft
import io.github.tavantuan24.asalife.domain.model.ProfileFieldError
import io.github.tavantuan24.asalife.domain.model.ProfileSaveResult
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ProfileFormViewModel(
    private val profiles: ProfileRepository,
    private val finishOnboarding: Boolean,
    val allowSkip: Boolean,
) : ViewModel() {
    var draft: ProfileDraft = ProfileDraft()
        private set
    var errors: Set<ProfileFieldError> = emptySet()
        private set
    private val _revision = kotlinx.coroutines.flow.MutableStateFlow(0)
    val revision = _revision
    private var edited = false
    private val _finished = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val finished: SharedFlow<Unit> = _finished.asSharedFlow()

    init {
        viewModelScope.launch {
            runCatching { profiles.initialize() }
            val profile = runCatching { profiles.observeProfile().first { it != null } }.getOrNull() ?: return@launch
            if (!edited) {
                draft = ProfileDraft.from(profile)
                _revision.value += 1
            }
        }
    }

    fun onDraftChange(value: ProfileDraft) {
        edited = true
        draft = value
        errors = emptySet()
        _revision.value += 1
    }

    fun save() {
        viewModelScope.launch {
            when (val result = profiles.saveProfile(draft, finishOnboarding)) {
                is ProfileSaveResult.Saved -> _finished.tryEmit(Unit)
                is ProfileSaveResult.Rejected -> {
                    errors = result.errors
                    _revision.value += 1
                }
            }
        }
    }

    fun skip() {
        if (!allowSkip) return
        viewModelScope.launch {
            profiles.skipOnboarding()
            _finished.tryEmit(Unit)
        }
    }
}
