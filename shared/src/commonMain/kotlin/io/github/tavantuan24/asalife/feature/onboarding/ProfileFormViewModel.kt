package io.github.tavantuan24.asalife.feature.onboarding

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.domain.model.NameEdit
import io.github.tavantuan24.asalife.domain.model.ProfileDraft
import io.github.tavantuan24.asalife.domain.model.ProfileFieldError
import io.github.tavantuan24.asalife.domain.model.ProfileSaveResult
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.domain.model.settingsFormPatch
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ProfileFormViewModel(
    private val profiles: ProfileRepository,
    private val finishOnboarding: Boolean,
    val allowSkip: Boolean,
    private val savedState: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {
    // Read before any edit. A keystroke during a slow load must not look like a restored draft.
    private val restoredDraft = savedState.get<Boolean>(KEY_READY) == true
    var draft: ProfileDraft = readDraft() ?: ProfileDraft()
        private set
    var errors: Set<ProfileFieldError> = emptySet()
        private set
    var nameProvided: Boolean = savedState.get<Boolean>(KEY_PROVIDED) == true
        private set
    var confirmFallbackName: Boolean = savedState.get<Boolean>(KEY_CONFIRM) == true
        private set
    var baselineReady: Boolean = false
        private set
    /** Both the read and the fallback observe failed; the screen offers Thử lại instead of locked controls. */
    var loadFailed: Boolean = false
        private set
    private val _revision = MutableStateFlow(0)
    val revision = _revision
    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()
    private val _saveFailed = MutableStateFlow(false)
    val saveFailed: StateFlow<Boolean> = _saveFailed.asStateFlow()
    private var baseline: UserProfile? = null
    private val _finished = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val finished: SharedFlow<Unit> = _finished.asSharedFlow()

    init {
        load()
    }

    fun retryLoad() {
        if (baselineReady || !loadFailed) return
        load()
    }

    private fun load() {
        loadFailed = false
        _revision.value += 1
        viewModelScope.launch {
            val profile = runCatching { profiles.initialize() }.getOrNull()
                ?: runCatching { profiles.observeProfile().first { it != null } }.getOrNull()
            if (profile == null) {
                loadFailed = true
                _revision.value += 1
                return@launch
            }
            baseline = profile
            nameProvided = profile.nameProvided
            savedState[KEY_PROVIDED] = profile.nameProvided
            if (!restoredDraft) {
                draft = ProfileDraft.from(profile)
                writeDraft()
            }
            baselineReady = true
            _revision.value += 1
        }
    }

    fun onDraftChange(value: ProfileDraft) {
        if (!baselineReady) return
        draft = value
        errors = emptySet()
        _saveFailed.value = false
        writeDraft()
        _revision.value += 1
    }

    fun onConfirmFallbackName(enabled: Boolean) {
        if (!baselineReady) return
        confirmFallbackName = enabled
        savedState[KEY_CONFIRM] = enabled
        errors = emptySet()
        _revision.value += 1
    }

    fun save() {
        if (!baselineReady || _saving.value) return
        val current = baseline ?: return
        val built = settingsFormPatch(current, draft, confirmFallbackName)
        val patch = if (draft.displayName.isBlank() && !confirmFallbackName) {
            built.copy(name = NameEdit.Omit)
        } else {
            built
        }
        _saving.value = true
        _saveFailed.value = false
        viewModelScope.launch {
            try {
                when (val result = profiles.saveProfilePatch(patch, finishOnboarding)) {
                    is ProfileSaveResult.Saved -> {
                        _saveFailed.value = false
                        _finished.tryEmit(Unit)
                    }
                    is ProfileSaveResult.Rejected -> {
                        errors = result.errors
                        _saveFailed.value = false
                        _revision.value += 1
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                _saveFailed.value = true
                _revision.value += 1
            } finally {
                _saving.value = false
            }
        }
    }

    fun skip() {
        if (!allowSkip || !baselineReady || _saving.value) return
        _saving.value = true
        _saveFailed.value = false
        viewModelScope.launch {
            try {
                profiles.skipOnboarding()
                _finished.tryEmit(Unit)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                _saveFailed.value = true
                _revision.value += 1
            } finally {
                _saving.value = false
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
