package io.github.tavantuan24.asalife.data.local.dao

data class ShopSnapshotRow(
    val itemId: String,
    val type: String,
    val name: String,
    val price: Long,
    val assetKey: String,
    val isConsumable: Boolean,
    val enabled: Boolean,
    val quantity: Long,
    val balance: Long,
    val equippedOutfitId: String?,
    val equippedOutfitName: String?,
    val equippedOutfitAssetKey: String?,
    val equippedAccessoryId: String?,
    val equippedAccessoryName: String?,
    val equippedAccessoryAssetKey: String?,
    val equippedDecorationId: String?,
    val equippedDecorationName: String?,
    val equippedDecorationAssetKey: String?,
)
