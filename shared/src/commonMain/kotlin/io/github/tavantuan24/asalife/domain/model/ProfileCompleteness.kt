package io.github.tavantuan24.asalife.domain.model

enum class ProfileQuestion {
    NAME,
    GENDER,
    AGE,
    OCCUPATION,
}

object ProfileCompleteness {
    fun isIncomplete(profile: UserProfile): Boolean =
        !profile.nameProvided ||
            profile.gender == null ||
            profile.ageYears == null ||
            profile.occupation.isNullOrBlank()

    fun firstMissing(profile: UserProfile): ProfileQuestion? = when {
        !profile.nameProvided -> ProfileQuestion.NAME
        profile.gender == null -> ProfileQuestion.GENDER
        profile.ageYears == null -> ProfileQuestion.AGE
        profile.occupation.isNullOrBlank() -> ProfileQuestion.OCCUPATION
        else -> null
    }
}
