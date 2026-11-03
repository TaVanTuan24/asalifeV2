package io.github.tavantuan24.asalife.domain.model

data class HomeSnapshot(
    val profile: UserProfile,
    val coinBalance: Long,
    val equippedOutfitId: String? = null,
    val equippedOutfitName: String? = null,
    val equippedOutfitAssetKey: String? = null,
    val equippedAccessoryId: String? = null,
    val equippedAccessoryName: String? = null,
    val equippedAccessoryAssetKey: String? = null,
    val equippedDecorationId: String? = null,
    val equippedDecorationName: String? = null,
    val equippedDecorationAssetKey: String? = null,
)
