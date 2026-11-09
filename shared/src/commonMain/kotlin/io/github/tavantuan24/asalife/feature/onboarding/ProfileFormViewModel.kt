package io.github.tavantuan24.asalife.feature.onboarding

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.domain.model.ProfileDraft
import io.github.tavantuan24.asalife.domain.model.ProfileFieldError
import io.github.tavantuan24.asalife.domain.model.ProfileSaveResult
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.domain.model.settingsFormPatch
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ProfileFormViewModel(
    private val profiles: ProfileRepository,
    private val finishOnboarding: Boolean,
    val allowSkip: Boolean,
    private val savedState: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {
    var draft: ProfileDraft = readDraft() ?: ProfileDraft()
        private set
    var errors: Set<ProfileFieldError> = emptySet()
        private set
    var nameProvided: Boolean = savedState.get<Boolean>(KEY_PROVIDED) == true
        private set
    var confirmFallbackName: Boolean = savedState.get<Boolean>(KEY_CONFIRM) == true
        private set
    private val _revision = MutableStateFlow(0)
    val revision = _revision
    private var baseline: UserProfile? = null
    private var saving = false
    private val _finished = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val finished: SharedFlow<Unit> = _finished.asSharedFlow()

    init {
        viewModelScope.launch {
            val profile = runCatching { profiles.initialize() }.getOrNull()
                ?: runCatching { profiles.observeProfile().first { it != null } }.getOrNull()
                ?: return@launch
            baseline = profile
            nameProvided = profile.nameProvided
            savedState[KEY_PROVIDED] = profile.nameProvided
            if (savedState.get<Boolean>(KEY_READY) != true) {
                draft = ProfileDraft.from(profile)
                writeDraft()
                savedState[KEY_READY] = true
            }
            _revision.value += 1
        }
    }

    fun onDraftChange(value: ProfileDraft) {
        draft = value
        errors = emptySet()
        writeDraft()
        _revision.value += 1
    }

    fun onConfirmFallbackName(enabled: Boolean) {
        confirmFallbackName = enabled
        savedState[KEY_CONFIRM] = enabled
        errors = emptySet()
        _revision.value += 1
    }

    fun save() {
        if (saving) return
        val missing = buildSet {
            if (draft.gender == null) add(ProfileFieldError.GENDER_REQUIRED)
            if (draft.ageText.isBlank()) add(ProfileFieldError.AGE_INVALID)
            if (draft.occupation.isBlank()) add(ProfileFieldError.OCCUPATION_BLANK)
        }
        if (missing.isNotEmpty()) {
            errors = missing
            _revision.value += 1
            return
        }
        val current = baseline
        saving = true
        viewModelScope.launch {
            try {
                val result = if (confirmFallbackName && current != null) {
                    profiles.saveProfilePatch(settingsFormPatch(current, draft, confirmFallback = true), finishOnboarding)
                } else {
                    profiles.saveProfile(draft, finishOnboarding)
                }
                when (result) {
                    is ProfileSaveResult.Saved -> _finished.tryEmit(Unit)
                    is ProfileSaveResult.Rejected -> {
                        errors = result.errors
                        _revision.value += 1
                    }
                }
            } finally {
                saving = false
            }
        }
    }

    fun skip() {
        if (!allowSkip || saving) return
        saving = true
        viewModelScope.launch {
            try {
                profiles.skipOnboarding()
                _finished.tryEmit(Unit)
            } finally {
                saving = false
            }
        }
    }

    private fun writeDraft() {
        savedState[KEY_READY] = true
        savedState[KEY_NAME] = draft.displayName
        savedState[KEY_GENDER] = draft.gender?.name
        savedState[KEY_AGE] = draft.ageText
        savedState[KEY_JOB] = draft.occupation
        savedState[KEY_SCHEDULE] = draft.workSchedule
    }

    private fun readDraft(): ProfileDraft? {
        if (savedState.get<Boolean>(KEY_READY) != true) return null
        return ProfileDraft(
            displayName = savedState.get<String>(KEY_NAME).orEmpty(),
            gender = savedState.get<String>(KEY_GENDER)?.let(io.github.tavantuan24.asalife.domain.model.Gender::fromStored),
            ageText = savedState.get<String>(KEY_AGE).orEmpty(),
            occupation = savedState.get<String>(KEY_JOB).orEmpty(),
            workSchedule = savedState.get<String>(KEY_SCHEDULE).orEmpty(),
        )
    }

    private companion object {
        const val KEY_READY = "profile_form_ready"
        const val KEY_NAME = "profile_form_name"
        const val KEY_GENDER = "profile_form_gender"
        const val KEY_AGE = "profile_form_age"
        const val KEY_JOB = "profile_form_job"
        const val KEY_SCHEDULE = "profile_form_schedule"
        const val KEY_PROVIDED = "profile_form_provided"
        const val KEY_CONFIRM = "profile_form_confirm_fallback"
    }
}
