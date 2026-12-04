package io.github.tavantuan24.asalife.feature.corner

import io.github.tavantuan24.asalife.app.CornerSection
import io.github.tavantuan24.asalife.domain.model.ShopSeeds
import io.github.tavantuan24.asalife.domain.model.WearSlot
import io.github.tavantuan24.asalife.domain.model.CompanionEquipment
import io.github.tavantuan24.asalife.domain.model.EquippedDecoration
import io.github.tavantuan24.asalife.domain.model.InventoryItem
import io.github.tavantuan24.asalife.domain.model.ItemType
import io.github.tavantuan24.asalife.domain.model.RoomSlot
import io.github.tavantuan24.asalife.domain.model.ShopItem
import io.github.tavantuan24.asalife.feature.inventory.InventoryUiState
import io.github.tavantuan24.asalife.feature.shop.ShopCategory
import io.github.tavantuan24.asalife.feature.shop.ShopUiState
import io.github.tavantuan24.asalife.platform.equipmentRequiresSprite

data class CornerSelection(
    val section: CornerSection = CornerSection.Owned,
    val category: ShopCategory = ShopCategory.ALL,
    val selectedItemId: String? = null, // null = the worn item, else the first one shown
    val detailItemId: String? = null,
)

enum class CornerUseAction { Wear, PutOn, Eat, Place }

data class CornerPrice(
    val price: Long,
    val available: Long,
    val shortfall: Long,
    val afterPurchase: Long?, // null when insufficient or item cannot be sold
)

data class CornerItemDetails(
    val itemId: String,
    val name: String,
    val assetKey: String,
    val type: String,
    val price: CornerPrice?, // null for owned-only/retired items lacking a valid catalog row
    val quantity: Long,
    val equipped: Boolean,
    val useAction: CornerUseAction?,
    val roomSlot: RoomSlot?,
    val requiresSprite: Boolean,
    val canBuy: Boolean,
)

fun ShopCategory.includesItemType(type: String): Boolean = when (this) {
    ShopCategory.ALL -> true
    ShopCategory.WEARABLES -> type in ItemType.WEARABLE
    ShopCategory.FOOD -> type == ItemType.FOOD
    ShopCategory.DECORATION -> type == ItemType.DECORATION
}

private fun categoryOrNull(raw: String?): ShopCategory? =
    raw?.takeIf { it.isNotBlank() }?.let { value -> ShopCategory.entries.firstOrNull { it.name == value } }

/** Route request (one shot) wins, then the saved WP5 choice, then an older per-screen choice. */
fun restoreCornerCategory(routeRequest: String?, saved: String?, legacy: String?): ShopCategory =
    categoryOrNull(routeRequest) ?: categoryOrNull(saved) ?: categoryOrNull(legacy) ?: ShopCategory.ALL

fun cornerUseAction(type: String): CornerUseAction? = when (type) {
    ItemType.OUTFIT -> CornerUseAction.Wear
    ItemType.ACCESSORY -> CornerUseAction.PutOn
    ItemType.FOOD -> CornerUseAction.Eat
    ItemType.DECORATION -> CornerUseAction.Place
    else -> null
}

fun cornerPrice(price: Long, balance: Long, enabled: Boolean): CornerPrice {
    if (!enabled || price <= 0L || balance < 0L) {
        return CornerPrice(price = price, available = balance, shortfall = 0L, afterPurchase = null)
    }
    // Both operands are nonnegative here, so neither subtraction can overflow.
    val shortfall = price - minOf(price, balance)
    val after = if (balance >= price) balance - price else null
    return CornerPrice(price = price, available = balance, shortfall = shortfall, afterPurchase = after)
}

/** The wearable explanation uses the same predicate Home uses to pick its renderer. */
fun itemRequiresSprite(itemId: String, type: String, assetKey: String): Boolean = when (type) {
    ItemType.OUTFIT -> equipmentRequiresSprite(CompanionEquipment(outfitId = itemId, outfitAssetKey = assetKey))
    ItemType.ACCESSORY -> equipmentRequiresSprite(CompanionEquipment(accessoryId = itemId, accessoryAssetKey = assetKey))
    else -> false
}

fun isEquippedIn(itemId: String, type: String, equipment: CompanionEquipment): Boolean = when (type) {
    ItemType.OUTFIT -> itemId == equipment.outfitId
    ItemType.ACCESSORY -> itemId == equipment.accessoryId || itemId == equipment.eyewearId
    @Suppress("DEPRECATION")
    ItemType.DECORATION -> itemId == equipment.decorationId || equipment.decorations.any { it.itemId == itemId }
    else -> false
}

fun cornerRoomSlot(itemId: String, equipment: CompanionEquipment?): RoomSlot? =
    ShopSeeds.roomSlotFor(itemId) ?: equipment?.decorations?.firstOrNull { it.itemId == itemId }?.slot

fun cornerItemDetails(
    itemId: String,
    shop: ShopUiState,
    inventory: InventoryUiState,
    mutationsBlocked: Boolean,
): CornerItemDetails? {
    val shopContent = shop as? ShopUiState.Content
    val shopRow: ShopItem? = shopContent?.items?.firstOrNull { it.id == itemId }
    val ownedRow: InventoryItem? = inventoryItems(inventory).firstOrNull { it.itemId == itemId }
        ?: shopContent?.inventory?.firstOrNull { it.itemId == itemId }
    if (shopRow == null && ownedRow == null) return null
    val type = shopRow?.type ?: ownedRow!!.type
    val equipment = shopContent?.equipment ?: inventoryEquipment(inventory)
    val price = if (shopRow != null && shopContent != null) {
        cornerPrice(shopRow.price, shopContent.balance, shopRow.enabled)
    } else {
        null
    }
    val quantity = ownedRow?.quantity ?: shopRow?.ownedQuantity ?: 0L
    val equipped = ownedRow?.equipped == true || (equipment != null && isEquippedIn(itemId, type, equipment))
    val canBuy = !mutationsBlocked && shopRow != null && shopContent != null && shopContent.canBuy(shopRow)
    return CornerItemDetails(
        itemId = itemId,
        name = shopRow?.name ?: ownedRow!!.name,
        assetKey = shopRow?.assetKey ?: ownedRow!!.assetKey,
        type = type,
        price = price,
        quantity = quantity,
        equipped = equipped,
        useAction = cornerUseAction(type),
        roomSlot = if (type == ItemType.DECORATION) cornerRoomSlot(itemId, equipment) else null,
        requiresSprite = itemRequiresSprite(itemId, type, shopRow?.assetKey ?: ownedRow!!.assetKey),
        canBuy = canBuy,
    )
}

internal fun inventoryItems(state: InventoryUiState): List<InventoryItem> =
    (state as? InventoryUiState.Content)?.inventory.orEmpty()

internal fun inventoryEquipment(state: InventoryUiState): CompanionEquipment? = when (state) {
    is InventoryUiState.Content -> state.equipment
    is InventoryUiState.Empty -> state.equipment
    else -> null
}

/** What the fitting room shows: [equipment] with the picked item put on in its own slot. */
fun tryOn(equipment: CompanionEquipment, itemId: String, type: String, name: String, assetKey: String): CompanionEquipment =
    when (type) {
        ItemType.OUTFIT -> equipment.copy(outfitId = itemId, outfitName = name, outfitAssetKey = assetKey)
        ItemType.ACCESSORY -> if (ShopSeeds.byId(itemId)?.wearSlot == WearSlot.EYEWEAR) {
            equipment.copy(eyewearId = itemId, eyewearName = name, eyewearAssetKey = assetKey)
        } else {
            equipment.copy(accessoryId = itemId, accessoryName = name, accessoryAssetKey = assetKey)
        }
        ItemType.DECORATION -> cornerRoomSlot(itemId, equipment)?.let { slot ->
            if (equipment.decorations.any { it.itemId == itemId }) {
                equipment
            } else {
                equipment.copy(decorations = equipment.decorations.filterNot { it.slot == slot } + EquippedDecoration(slot, itemId, name, assetKey))
            }
        } ?: equipment
        else -> equipment
    }
