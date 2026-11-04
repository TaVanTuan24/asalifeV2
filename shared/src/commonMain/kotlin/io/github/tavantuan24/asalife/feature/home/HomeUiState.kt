package io.github.tavantuan24.asalife.feature.home

import io.github.tavantuan24.asalife.domain.model.EquippedDecoration
import io.github.tavantuan24.asalife.domain.model.UserProfile

sealed interface HomeUiState {
    data object Loading : HomeUiState

    data object Empty : HomeUiState

    data object Error : HomeUiState

    data class Content(
        val profile: UserProfile,
        val coinBalance: Long,
        val equippedOutfitId: String? = null,
        val equippedOutfitName: String? = null,
        val equippedOutfitAssetKey: String? = null,
        val equippedAccessoryId: String? = null,
        val equippedAccessoryName: String? = null,
        val equippedAccessoryAssetKey: String? = null,
        val equippedEyewearId: String? = null,
        val equippedEyewearName: String? = null,
        val equippedEyewearAssetKey: String? = null,
        val equippedDecorations: List<EquippedDecoration> = emptyList(),
        val equippedDecorationId: String? = null,
        val equippedDecorationName: String? = null,
        val equippedDecorationAssetKey: String? = null,
    ) : HomeUiState
}
