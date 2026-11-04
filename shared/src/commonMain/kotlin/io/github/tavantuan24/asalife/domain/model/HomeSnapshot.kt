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
    val equippedEyewearId: String? = null,
    val equippedEyewearName: String? = null,
    val equippedEyewearAssetKey: String? = null,
    val equippedDecorations: List<EquippedDecoration> = emptyList(),
    @Deprecated("Room decorations live in decoration_slots")
    val equippedDecorationId: String? = null,
    @Deprecated("Room decorations live in decoration_slots")
    val equippedDecorationName: String? = null,
    @Deprecated("Room decorations live in decoration_slots")
    val equippedDecorationAssetKey: String? = null,
)
