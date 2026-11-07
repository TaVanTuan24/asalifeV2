package io.github.tavantuan24.asalife.feature.onboarding

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.domain.model.Gender
import io.github.tavantuan24.asalife.domain.model.ProfileFieldError
import io.github.tavantuan24.asalife.domain.model.ProfileSaveResult
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class WizardUiState(
    val session: WizardSession? = null,
    val saving: Boolean = false,
    val saveFailed: Boolean = false,
)

class OnboardingWizardViewModel(
    private val profiles: ProfileRepository,
    private val savedState: SavedStateHandle,
    private val entry: WizardEntry,
) : ViewModel() {
    private val _state = MutableStateFlow(WizardUiState())
    val state: StateFlow<WizardUiState> = _state.asStateFlow()
    private val _finished = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val finished: SharedFlow<Unit> = _finished.asSharedFlow()
    private var saving = false
    private var finishedEmitted = false

    init {
        val restored = readSession()
        if (restored != null) {
            _state.value = WizardUiState(session = restored)
            if (savedState.get<Boolean>(KEY_SAVED) == true) {
                finishSuccessfully()
            }
        } else {
            viewModelScope.launch {
                val profile = runCatching { profiles.initialize() }.getOrNull()
                if (profile == null) {
                    _state.value = _state.value.copy(saveFailed = true)
                    return@launch
                }
                if (readSession() != null) return@launch
                publish(OnboardingWizard.initial(entry, profile))
            }
        }
    }

    fun onText(value: String) {
        if (saving) return
        val session = _state.value.session ?: return
        publish(OnboardingWizard.edit(session, text = value))
    }

    fun onGender(gender: Gender) {
        if (saving) return
        val session = _state.value.session ?: return
        publish(OnboardingWizard.edit(session, gender = gender))
    }

    fun next() {
        val session = _state.value.session ?: return
        if (saving) return
        if (session.step == WizardStep.SCHEDULE) {
            val committed = OnboardingWizard.next(session)
            publish(committed)
            if (committed.error == null) save()
            return
        }
        publish(OnboardingWizard.next(session))
    }

    fun skipStep() {
        val session = _state.value.session ?: return
        if (saving) return
        publish(OnboardingWizard.skipStep(session))
    }

    fun previous() {
        val session = _state.value.session ?: return
        if (saving) return
        publish(OnboardingWizard.previous(session))
    }

    fun saveLater() {
        save()
    }

    fun consumesSystemBack(): Boolean {
        val session = _state.value.session
        if (session == null) return entry != WizardEntry.FIRST_RUN
        return OnboardingWizard.back(session) != WizardBackResult.CLOSE_APP
    }

    fun onSystemBack(): WizardBackResult {
        val session = _state.value.session ?: return if (entry == WizardEntry.FIRST_RUN) {
            WizardBackResult.CLOSE_APP
        } else {
            WizardBackResult.LEAVE
        }
        return when (val decision = OnboardingWizard.back(session)) {
            WizardBackResult.PREVIOUS -> {
                publish(OnboardingWizard.previous(session))
                WizardBackResult.PREVIOUS
            }
            WizardBackResult.SAVE_AND_LEAVE -> {
                save()
                WizardBackResult.SAVE_AND_LEAVE
            }
            WizardBackResult.CLOSE_APP, WizardBackResult.LEAVE -> decision
        }
    }

    private fun save() {
        val session = _state.value.session ?: return
        if (saving) return
        if (savedState.get<Boolean>(KEY_SAVED) == true) {
            finishSuccessfully()
            return
        }
        saving = true
        _state.value = _state.value.copy(saving = true, saveFailed = false)
        val patch = OnboardingWizard.patch(session)
        val finishOnboarding = session.entry == WizardEntry.FIRST_RUN
        viewModelScope.launch {
            try {
                when (val result = profiles.saveProfilePatch(patch, finishOnboarding)) {
                    is ProfileSaveResult.Saved -> finishSuccessfully()
                    is ProfileSaveResult.Rejected -> {
                        saving = false
                        val error = result.errors.firstOrNull()
                        publish(session.copy(error = error))
                        _state.value = _state.value.copy(saving = false, saveFailed = false)
                    }
                }
            } catch (cancelled: CancellationException) {
                saving = false
                throw cancelled
            } catch (_: Throwable) {
                logWizardFailure("save")
                if (finishOnboarding) {
                    try {
                        profiles.skipOnboarding()
                        finishSuccessfully()
                    } catch (cancelled: CancellationException) {
                        saving = false
                        throw cancelled
                    } catch (_: Throwable) {
                        logWizardFailure("skip")
                        saving = false
                        _state.value = _state.value.copy(saving = false, saveFailed = true)
                    }
                } else {
                    saving = false
                    _state.value = _state.value.copy(saving = false, saveFailed = true)
                }
            }
        }
    }

    private fun finishSuccessfully() {
        saving = false
        savedState[KEY_SAVED] = true
        _state.value = _state.value.copy(saving = false, saveFailed = false)
        if (finishedEmitted) return
        finishedEmitted = true
        _finished.tryEmit(Unit)
    }

    private fun publish(session: WizardSession) {
        writeSession(session)
        _state.value = _state.value.copy(session = session, saveFailed = false)
    }

    private fun writeSession(session: WizardSession) {
        savedState[KEY_READY] = true
        savedState[KEY_ENTRY] = session.entry.name
        savedState[KEY_START] = session.startStep.name
        savedState[KEY_STEP] = session.step.name
        savedState[KEY_ERROR] = session.error?.name
        val profile = session.baseline
        savedState[KEY_ID] = profile.id
        savedState[KEY_DISPLAY] = profile.displayName
        savedState[KEY_MODE] = profile.preferredMode
        savedState[KEY_CREATED] = profile.createdAt
        savedState[KEY_BASE_GENDER] = profile.gender?.name
        savedState[KEY_BASE_AGE] = profile.ageYears
        savedState[KEY_BASE_JOB] = profile.occupation
        savedState[KEY_BASE_SCHEDULE] = profile.workSchedule
        savedState[KEY_PROVIDED] = profile.nameProvided
        WizardStep.entries.forEach { step ->
            val state = session.steps.getValue(step)
            savedState[commitKey(step)] = state.commitment.name
            savedState[textKey(step)] = state.text
            savedState[genderKey(step)] = state.gender?.name
        }
    }

    private fun readSession(): WizardSession? {
        if (savedState.get<Boolean>(KEY_READY) != true) return null
        val profile = UserProfile(
            id = savedState.get<String>(KEY_ID).orEmpty(),
            displayName = savedState.get<String>(KEY_DISPLAY).orEmpty(),
            preferredMode = savedState.get<String>(KEY_MODE) ?: "UNSET",
            createdAt = savedState.get<Long>(KEY_CREATED) ?: 0L,
            gender = savedState.get<String>(KEY_BASE_GENDER)?.let(Gender::fromStored),
            ageYears = savedState.get<Int>(KEY_BASE_AGE),
            occupation = savedState.get<String>(KEY_BASE_JOB),
            workSchedule = savedState.get<String>(KEY_BASE_SCHEDULE),
            nameProvided = savedState.get<Boolean>(KEY_PROVIDED) == true,
        )
        val steps = WizardStep.entries.associateWith { step ->
            WizardStepState(
                commitment = savedState.get<String>(commitKey(step))
                    ?.let { runCatching { WizardCommitment.valueOf(it) }.getOrNull() }
                    ?: WizardCommitment.UNTOUCHED,
                text = savedState.get<String>(textKey(step)).orEmpty(),
                gender = savedState.get<String>(genderKey(step))?.let(Gender::fromStored),
            )
        }
        return WizardSession(
            entry = savedState.get<String>(KEY_ENTRY)?.let { runCatching { WizardEntry.valueOf(it) }.getOrNull() } ?: entry,
            startStep = savedState.get<String>(KEY_START)?.let { runCatching { WizardStep.valueOf(it) }.getOrNull() } ?: WizardStep.NAME,
            step = savedState.get<String>(KEY_STEP)?.let { runCatching { WizardStep.valueOf(it) }.getOrNull() } ?: WizardStep.NAME,
            steps = steps,
            baseline = profile,
            error = savedState.get<String>(KEY_ERROR)?.let { runCatching { ProfileFieldError.valueOf(it) }.getOrNull() },
        )
    }

    private companion object {
        const val KEY_READY = "wizard_ready"
        const val KEY_SAVED = "wizard_saved"
        const val KEY_ENTRY = "wizard_entry"
        const val KEY_START = "wizard_start"
        const val KEY_STEP = "wizard_step"
        const val KEY_ERROR = "wizard_error"
        const val KEY_ID = "wizard_id"
        const val KEY_DISPLAY = "wizard_display"
        const val KEY_MODE = "wizard_mode"
        const val KEY_CREATED = "wizard_created"
        const val KEY_BASE_GENDER = "wizard_base_gender"
        const val KEY_BASE_AGE = "wizard_base_age"
        const val KEY_BASE_JOB = "wizard_base_job"
        const val KEY_BASE_SCHEDULE = "wizard_base_schedule"
        const val KEY_PROVIDED = "wizard_provided"

        fun commitKey(step: WizardStep) = "wizard_${step.name}_commit"
        fun textKey(step: WizardStep) = "wizard_${step.name}_text"
        fun genderKey(step: WizardStep) = "wizard_${step.name}_gender"
    }
}

internal expect fun logWizardFailure(stage: String)
