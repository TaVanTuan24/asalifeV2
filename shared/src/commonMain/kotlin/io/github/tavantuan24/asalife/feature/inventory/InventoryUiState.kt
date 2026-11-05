package io.github.tavantuan24.asalife.feature.inventory

import io.github.tavantuan24.asalife.domain.model.CompanionEquipment
import io.github.tavantuan24.asalife.domain.model.InventoryItem
import io.github.tavantuan24.asalife.domain.model.ItemType
import io.github.tavantuan24.asalife.feature.shop.ShopCategory

enum class InventoryNoticeKind {
    CONSUMED,
    OUT_OF_STOCK,
    NOT_CONSUMABLE,
    INVALID_ITEM,
    INVALID_OPERATION,
    ACTION_ERROR,
    EQUIPPED,
    NOT_OWNED,
    UNSUPPORTED,
}

data class InventoryNotice(val kind: InventoryNoticeKind, val itemName: String)

sealed interface InventoryUiState {
    data object Loading : InventoryUiState

    data class Empty(
        val equipment: CompanionEquipment,
        val message: InventoryNotice?,
        val pendingConsumption: Boolean,
        val eating: Boolean,
        val balance: Long = 0L,
    ) : InventoryUiState

    data class Error(val reconciliationPending: Boolean) : InventoryUiState

    data class Content(
        val balance: Long,
        val inventory: List<InventoryItem>,
        val equipment: CompanionEquipment,
        val busyItemId: String?,
        val busyAction: String?,
        val message: InventoryNotice?,
        val pendingConsumption: Boolean,
        val selectedCategory: ShopCategory,
        val eating: Boolean,
    ) : InventoryUiState {
        fun visibleItems(): List<InventoryItem> = inventory.filter { item ->
            when (selectedCategory) {
                ShopCategory.ALL -> true
                ShopCategory.WEARABLES -> item.type == ItemType.OUTFIT || item.type == ItemType.ACCESSORY
                ShopCategory.FOOD -> item.type == ItemType.FOOD
                ShopCategory.DECORATION -> item.type == ItemType.DECORATION
            }
        }

        fun canConsume(item: InventoryItem): Boolean {
            if (busyAction != null || pendingConsumption || eating) return false
            if (item.type != ItemType.FOOD || item.quantity < 1L) return false
            return true
        }

        fun canEquip(item: InventoryItem): Boolean {
            if (busyAction != null || pendingConsumption || eating) return false
            if (item.quantity < 1L) return false
            if (item.type !in ItemType.EQUIPPABLE) return false
            return !item.equipped
        }
    }
}
