package io.github.tavantuan24.asalife.domain.model

data class UserProfile(
    val id: String,
    val displayName: String,
    val preferredMode: String,
    val createdAt: Long,
    val gender: Gender? = null,
    val ageYears: Int? = null,
    val occupation: String? = null,
    val workSchedule: String? = null,
    val nameProvided: Boolean = false,
)
