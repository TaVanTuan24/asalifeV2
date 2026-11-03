package io.github.tavantuan24.asalife.domain.model

data class UserProfile(
    val id: String,
    val displayName: String,
    val preferredMode: String,
    val createdAt: Long,
)
