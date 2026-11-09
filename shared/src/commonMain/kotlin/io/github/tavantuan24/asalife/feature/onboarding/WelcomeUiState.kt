package io.github.tavantuan24.asalife.feature.onboarding

import io.github.tavantuan24.asalife.domain.model.ProfileFieldError

enum class WelcomeSaveFailure { Named, Unnamed }

data class WelcomeUiState(
    val loading: Boolean = true,
    val nameExpanded: Boolean = false,
    val name: String = "",
    val nameError: ProfileFieldError? = null,
    val saving: Boolean = false,
    val loadFailed: Boolean = false,
    val saveFailure: WelcomeSaveFailure? = null,
    val completed: Boolean = false,
)
