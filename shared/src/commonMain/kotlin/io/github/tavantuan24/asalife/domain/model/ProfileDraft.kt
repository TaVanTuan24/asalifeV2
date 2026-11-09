package io.github.tavantuan24.asalife.domain.model

data class ProfileDraft(
    val displayName: String = "",
    val gender: Gender? = null,
    val ageText: String = "",
    val occupation: String = "",
    val workSchedule: String = "",
) {
    companion object {
        fun from(profile: UserProfile): ProfileDraft = ProfileDraft(
            displayName = profile.displayName,
            gender = profile.gender,
            ageText = profile.ageYears?.toString().orEmpty(),
            occupation = profile.occupation.orEmpty(),
            workSchedule = profile.workSchedule.orEmpty(),
        )
    }
}

enum class ProfileFieldError {
    NAME_BLANK,
    NAME_TOO_LONG,
    GENDER_REQUIRED,
    AGE_INVALID,
    OCCUPATION_BLANK,
    OCCUPATION_TOO_LONG,
    SCHEDULE_TOO_LONG,
}

sealed interface ProfileValidation {
    data class Accepted(
        val displayName: String,
        val gender: Gender?,
        val ageYears: Int?,
        val occupation: String?,
        val workSchedule: String?,
        val incomplete: Boolean,
    ) : ProfileValidation

    data class Rejected(val errors: Set<ProfileFieldError>) : ProfileValidation
}

sealed interface ProfileSaveResult {
    data class Saved(val incomplete: Boolean) : ProfileSaveResult

    data class Rejected(val errors: Set<ProfileFieldError>) : ProfileSaveResult
}

object ProfileValidator {
    const val MIN_AGE = 13
    const val MAX_AGE = 120
    const val MAX_NAME = 40
    const val MAX_OCCUPATION = 80
    const val MAX_SCHEDULE = 120

    fun validate(draft: ProfileDraft): ProfileValidation {
        val name = draft.displayName.trim()
        val occupation = draft.occupation.trim()
        val schedule = draft.workSchedule.trim()
        val ageRaw = draft.ageText.trim()
        val errors = mutableSetOf<ProfileFieldError>()
        if (name.isEmpty()) errors += ProfileFieldError.NAME_BLANK
        if (name.length > MAX_NAME) errors += ProfileFieldError.NAME_TOO_LONG
        if (occupation.length > MAX_OCCUPATION) errors += ProfileFieldError.OCCUPATION_TOO_LONG
        if (schedule.length > MAX_SCHEDULE) errors += ProfileFieldError.SCHEDULE_TOO_LONG
        val age = when {
            ageRaw.isEmpty() -> null
            else -> {
                val parsed = ageRaw.toIntOrNull()
                if (parsed == null || parsed !in MIN_AGE..MAX_AGE) {
                    errors += ProfileFieldError.AGE_INVALID
                    null
                } else {
                    parsed
                }
            }
        }
        if (errors.isNotEmpty()) return ProfileValidation.Rejected(errors)
        val storedOccupation = occupation.ifEmpty { null }
        val storedSchedule = schedule.ifEmpty { null }
        val incomplete = name.isEmpty() || draft.gender == null || age == null || storedOccupation == null
        return ProfileValidation.Accepted(
            displayName = name,
            gender = draft.gender,
            ageYears = age,
            occupation = storedOccupation,
            workSchedule = storedSchedule,
            incomplete = incomplete,
        )
    }
}
