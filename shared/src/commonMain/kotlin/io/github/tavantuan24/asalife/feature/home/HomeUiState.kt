package io.github.tavantuan24.asalife.feature.home

import io.github.tavantuan24.asalife.domain.model.UserProfile

sealed interface HomeUiState {
    data object Loading : HomeUiState

    data object Empty : HomeUiState

    data object Error : HomeUiState

    data class Content(
        val profile: UserProfile,
        val coinBalance: Long,
    ) : HomeUiState
}
