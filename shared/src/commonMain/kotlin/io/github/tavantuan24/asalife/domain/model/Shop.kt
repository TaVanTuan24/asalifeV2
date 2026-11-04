package io.github.tavantuan24.asalife.domain.model

data class ShopItem(
    val id: String,
    val type: String,
    val name: String,
    val price: Long,
    val assetKey: String,
    val isConsumable: Boolean,
    val enabled: Boolean,
    val ownedQuantity: Long,
)

data class InventoryItem(
    val itemId: String,
    val name: String,
    val type: String,
    val assetKey: String,
    val quantity: Long,
    val equipped: Boolean,
)

data class CompanionEquipment(
    val outfitId: String? = null,
    val outfitName: String? = null,
    val outfitAssetKey: String? = null,
    val accessoryId: String? = null,
    val accessoryName: String? = null,
    val accessoryAssetKey: String? = null,
    val eyewearId: String? = null,
    val eyewearName: String? = null,
    val eyewearAssetKey: String? = null,
    val decorations: List<EquippedDecoration> = emptyList(),
    @Deprecated("Room decorations live in decoration_slots")
    val decorationId: String? = null,
    @Deprecated("Room decorations live in decoration_slots")
    val decorationName: String? = null,
    @Deprecated("Room decorations live in decoration_slots")
    val decorationAssetKey: String? = null,
)

data class ShopSnapshot(
    val balance: Long,
    val items: List<ShopItem>,
    val inventory: List<InventoryItem>,
    val equipment: CompanionEquipment,
)

object ItemType {
    const val OUTFIT = "OUTFIT"
    const val ACCESSORY = "ACCESSORY"
    const val FOOD = "FOOD"
    const val DECORATION = "DECORATION"
    val KNOWN = setOf(OUTFIT, ACCESSORY, FOOD, DECORATION)
    val WEARABLE = setOf(OUTFIT, ACCESSORY)
    val EQUIPPABLE = setOf(OUTFIT, ACCESSORY, DECORATION)
}
