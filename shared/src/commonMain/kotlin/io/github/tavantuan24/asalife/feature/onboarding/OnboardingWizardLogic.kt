package io.github.tavantuan24.asalife.feature.onboarding

import io.github.tavantuan24.asalife.domain.model.FieldEdit
import io.github.tavantuan24.asalife.domain.model.Gender
import io.github.tavantuan24.asalife.domain.model.NameEdit
import io.github.tavantuan24.asalife.domain.model.ProfileCompleteness
import io.github.tavantuan24.asalife.domain.model.ProfileDraft
import io.github.tavantuan24.asalife.domain.model.ProfileFieldError
import io.github.tavantuan24.asalife.domain.model.ProfileNames
import io.github.tavantuan24.asalife.domain.model.ProfilePatch
import io.github.tavantuan24.asalife.domain.model.ProfileQuestion
import io.github.tavantuan24.asalife.domain.model.ProfileValidation
import io.github.tavantuan24.asalife.domain.model.ProfileValidator
import io.github.tavantuan24.asalife.domain.model.UserProfile

enum class WizardStep {
    NAME,
    GENDER,
    AGE,
    OCCUPATION,
    SCHEDULE,
    ;

    val number: Int get() = ordinal + 1

    fun previous(): WizardStep? = entries.getOrNull(ordinal - 1)

    fun next(): WizardStep? = entries.getOrNull(ordinal + 1)

    companion object {
        fun fromQuestion(question: ProfileQuestion): WizardStep = when (question) {
            ProfileQuestion.NAME -> NAME
            ProfileQuestion.GENDER -> GENDER
            ProfileQuestion.AGE -> AGE
            ProfileQuestion.OCCUPATION -> OCCUPATION
        }
    }
}

enum class WizardEntry {
    FIRST_RUN,
    COMPLETE_PROFILE,
}

enum class WizardCommitment {
    UNTOUCHED,
    ANSWERED,
    SKIPPED,
}

data class WizardStepState(
    val commitment: WizardCommitment = WizardCommitment.UNTOUCHED,
    val text: String = "",
    val gender: Gender? = null,
)

data class WizardSession(
    val entry: WizardEntry,
    val startStep: WizardStep,
    val step: WizardStep,
    val steps: Map<WizardStep, WizardStepState>,
    val baseline: UserProfile,
    val error: ProfileFieldError? = null,
)

enum class WizardBackResult {
    PREVIOUS,
    CLOSE_APP,
    LEAVE,
    SAVE_AND_LEAVE,
}

object OnboardingWizard {
    fun initial(entry: WizardEntry, profile: UserProfile): WizardSession {
        val start = when (entry) {
            WizardEntry.FIRST_RUN -> WizardStep.NAME
            WizardEntry.COMPLETE_PROFILE ->
                ProfileCompleteness.firstMissing(profile)?.let(WizardStep::fromQuestion) ?: WizardStep.NAME
        }
        val steps = WizardStep.entries.associateWith { step -> savedState(profile, step) }
        return WizardSession(
            entry = entry,
            startStep = start,
            step = start,
            steps = steps,
            baseline = profile,
        )
    }

    fun savedState(profile: UserProfile, step: WizardStep): WizardStepState = when (step) {
        WizardStep.NAME -> WizardStepState(text = if (profile.nameProvided) profile.displayName else "")
        WizardStep.GENDER -> WizardStepState(gender = profile.gender)
        WizardStep.AGE -> WizardStepState(text = profile.ageYears?.toString().orEmpty())
        WizardStep.OCCUPATION -> WizardStepState(text = profile.occupation.orEmpty())
        WizardStep.SCHEDULE -> WizardStepState(text = profile.workSchedule.orEmpty())
    }

    fun address(session: WizardSession): String {
        val name = session.steps.getValue(WizardStep.NAME)
        if (name.commitment == WizardCommitment.ANSWERED && name.text.trim().isNotEmpty()) {
            return name.text.trim()
        }
        if (session.baseline.nameProvided && session.baseline.displayName.isNotBlank()) {
            return session.baseline.displayName.trim()
        }
        return ProfileNames.FALLBACK
    }

    fun edit(session: WizardSession, text: String? = null, gender: Gender? = null): WizardSession {
        val current = session.steps.getValue(session.step)
        val updated = when (session.step) {
            WizardStep.AGE -> current.copy(text = text.orEmpty().filter { it.isDigit() }.take(3))
            WizardStep.GENDER -> current.copy(gender = gender)
            else -> current.copy(text = text ?: current.text)
        }
        return session.copy(
            steps = session.steps + (session.step to updated),
            error = null,
        )
    }

    fun next(session: WizardSession): WizardSession {
        val state = session.steps.getValue(session.step)
        val failure = fieldError(session.step, state)
        if (failure != null) {
            return session.copy(error = failure)
        }
        val answered = hasValue(session.step, state)
        val committed = state.copy(
            commitment = if (answered) WizardCommitment.ANSWERED else WizardCommitment.SKIPPED,
        )
        val steps = session.steps + (session.step to committed)
        val following = session.step.next()
        return session.copy(
            step = following ?: session.step,
            steps = steps,
            error = null,
        )
    }

    fun skipStep(session: WizardSession): WizardSession {
        val reset = savedState(session.baseline, session.step).copy(commitment = WizardCommitment.SKIPPED)
        val steps = session.steps + (session.step to reset)
        val following = session.step.next()
        return session.copy(
            step = following ?: session.step,
            steps = steps,
            error = null,
        )
    }

    fun previous(session: WizardSession): WizardSession {
        val prior = session.step.previous() ?: return session
        return session.copy(step = prior, error = null)
    }

    fun back(session: WizardSession): WizardBackResult {
        if (session.step.ordinal > session.startStep.ordinal) return WizardBackResult.PREVIOUS
        if (session.step.ordinal < session.startStep.ordinal && session.step != WizardStep.NAME) {
            return WizardBackResult.PREVIOUS
        }
        if (session.entry == WizardEntry.FIRST_RUN) return WizardBackResult.CLOSE_APP
        return if (hasPersistableInput(session)) WizardBackResult.SAVE_AND_LEAVE else WizardBackResult.LEAVE
    }

    fun patch(session: WizardSession): ProfilePatch {
        val steps = session.steps
        return ProfilePatch(
            name = nameEdit(session.baseline, steps.getValue(WizardStep.NAME)),
            gender = genderEdit(session.baseline, steps.getValue(WizardStep.GENDER)),
            ageText = textEdit(
                step = WizardStep.AGE,
                saved = session.baseline.ageYears?.toString().orEmpty(),
                state = steps.getValue(WizardStep.AGE),
            ),
            occupation = textEdit(
                step = WizardStep.OCCUPATION,
                saved = session.baseline.occupation.orEmpty(),
                state = steps.getValue(WizardStep.OCCUPATION),
            ),
            workSchedule = textEdit(
                step = WizardStep.SCHEDULE,
                saved = session.baseline.workSchedule.orEmpty(),
                state = steps.getValue(WizardStep.SCHEDULE),
            ),
        )
    }

    fun hasPersistableInput(session: WizardSession): Boolean {
        if (session.steps.values.any { it.commitment == WizardCommitment.ANSWERED }) return true
        val patch = patch(session)
        if (patch.name is NameEdit.Confirm) return true
        if (patch.gender is FieldEdit.Set) return true
        if (patch.ageText is FieldEdit.Set) return true
        if (patch.occupation is FieldEdit.Set) return true
        if (patch.workSchedule is FieldEdit.Set) return true
        return false
    }
}

internal fun fieldError(step: WizardStep, state: WizardStepState): ProfileFieldError? {
    val draft = probe(step, state)
    val result = ProfileValidator.validate(draft)
    val rejected = result as? ProfileValidation.Rejected ?: return null
    val relevant = when (step) {
        WizardStep.NAME -> setOf(ProfileFieldError.NAME_TOO_LONG)
        WizardStep.AGE -> setOf(ProfileFieldError.AGE_INVALID)
        WizardStep.OCCUPATION -> setOf(ProfileFieldError.OCCUPATION_TOO_LONG)
        WizardStep.SCHEDULE -> setOf(ProfileFieldError.SCHEDULE_TOO_LONG)
        WizardStep.GENDER -> emptySet()
    }
    return rejected.errors.firstOrNull { it in relevant }
}

private fun hasValue(step: WizardStep, state: WizardStepState): Boolean = when (step) {
    WizardStep.GENDER -> state.gender != null
    else -> state.text.trim().isNotEmpty()
}

private fun probe(step: WizardStep, state: WizardStepState): ProfileDraft {
    val validName = "A"
    val validAge = "20"
    val validJob = "x"
    return when (step) {
        WizardStep.NAME -> ProfileDraft(
            displayName = state.text,
            gender = Gender.MALE,
            ageText = validAge,
            occupation = validJob,
        )
        WizardStep.GENDER -> ProfileDraft(
            displayName = validName,
            gender = state.gender,
            ageText = validAge,
            occupation = validJob,
        )
        WizardStep.AGE -> ProfileDraft(
            displayName = validName,
            gender = Gender.MALE,
            ageText = state.text,
            occupation = validJob,
        )
        WizardStep.OCCUPATION -> ProfileDraft(
            displayName = validName,
            gender = Gender.MALE,
            ageText = validAge,
            occupation = state.text,
        )
        WizardStep.SCHEDULE -> ProfileDraft(
            displayName = validName,
            gender = Gender.MALE,
            ageText = validAge,
            occupation = validJob,
            workSchedule = state.text,
        )
    }
}

private fun nameEdit(profile: UserProfile, state: WizardStepState): NameEdit {
    val savedDisplay = if (profile.nameProvided) profile.displayName else ""
    val submitted = state.commitment == WizardCommitment.ANSWERED || state.text != savedDisplay
    val tooLong = fieldError(WizardStep.NAME, state) != null
    if (submitted && !tooLong && state.text.trim().isNotEmpty()) {
        return NameEdit.Confirm(state.text)
    }
    return NameEdit.Omit
}

private fun genderEdit(profile: UserProfile, state: WizardStepState): FieldEdit<Gender> {
    val selected = state.gender
    val submitted = state.commitment == WizardCommitment.ANSWERED || selected != profile.gender
    if (submitted && selected != null) return FieldEdit.Set(selected)
    return FieldEdit.Keep
}

private fun textEdit(step: WizardStep, saved: String, state: WizardStepState): FieldEdit<String> {
    val submitted = state.commitment == WizardCommitment.ANSWERED || state.text != saved
    if (!submitted) return FieldEdit.Keep
    if (fieldError(step, state) != null || state.text.trim().isEmpty()) return FieldEdit.Keep
    return FieldEdit.Set(state.text)
}
