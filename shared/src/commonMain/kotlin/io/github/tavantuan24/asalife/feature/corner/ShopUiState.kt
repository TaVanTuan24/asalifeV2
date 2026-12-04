package io.github.tavantuan24.asalife.feature.corner

import io.github.tavantuan24.asalife.domain.model.CompanionEquipment
import io.github.tavantuan24.asalife.feature.corner.includesItemType
import io.github.tavantuan24.asalife.domain.model.EquipResult
import io.github.tavantuan24.asalife.domain.model.InventoryItem
import io.github.tavantuan24.asalife.domain.model.ItemType
import io.github.tavantuan24.asalife.domain.model.PurchaseResult
import io.github.tavantuan24.asalife.domain.model.ShopItem

enum class ShopCategory {
    ALL,
    WEARABLES,
    FOOD,
    DECORATION,
}

sealed interface ShopUiState {
    data object Loading : ShopUiState

    data class Empty(val balance: Long) : ShopUiState

    data object Error : ShopUiState

    data class Content(
        val balance: Long,
        val items: List<ShopItem>,
        val inventory: List<InventoryItem>,
        val equipment: CompanionEquipment,
        val busyItemId: String?,
        val busyAction: String?,
        val message: String?,
        val pendingPurchase: Boolean = false,
        val selectedCategory: ShopCategory = ShopCategory.ALL,
    ) : ShopUiState {
        fun canBuy(item: ShopItem): Boolean {
            if (busyAction != null || pendingPurchase) return false
            if (!item.enabled || item.price <= 0L) return false
            if (!item.isConsumable && item.ownedQuantity >= 1L) return false
            return balance >= item.price
        }

        fun canEquip(item: InventoryItem): Boolean {
            if (busyAction != null || pendingPurchase) return false
            if (item.quantity < 1L) return false
            if (item.type !in ItemType.EQUIPPABLE) return false
            return !item.equipped
        }

        fun visibleItems(): List<ShopItem> = items.filter { item -> selectedCategory.includesItemType(item.type) }
    }
}

/**
 * Authoritative purchase feedback. [Checking] covers both an unresolved saved
 * operation ([reconciling] false, waits for an explicit retry) and the retry itself.
 */
sealed interface ShopPurchaseState {
    data object Idle : ShopPurchaseState
    data class Buying(val itemId: String) : ShopPurchaseState
    data class Checking(val itemId: String, val reconciling: Boolean = false) : ShopPurchaseState
    data class Resolved(val itemId: String, val result: PurchaseResult) : ShopPurchaseState
}

val ShopPurchaseState.isUnresolved: Boolean
    get() = this is ShopPurchaseState.Buying || this is ShopPurchaseState.Checking

object ShopMessages {
    const val ACTION_ERROR = "Chưa thể hoàn tất thao tác. Vui lòng thử lại."
    const val INVALID_ITEM = "Vật phẩm này hiện không khả dụng."
    const val INVALID_OPERATION = "Không thể xác nhận giao dịch. Vui lòng tải lại cửa hàng."
    const val NOT_OWNED = "Bạn chưa sở hữu vật phẩm này."
    const val UNSUPPORTED = "Chưa thể trang bị loại vật phẩm này."

    fun purchased(name: String): String = "Đã mua $name."

    fun insufficient(required: Long, available: Long): String =
        "Cần $required xu; bạn đang có $available xu."

    fun equipped(name: String): String = "Asa đã trang bị $name."

    fun forPurchase(result: PurchaseResult, name: String): String = when (result) {
        is PurchaseResult.Purchased -> purchased(name)
        is PurchaseResult.AlreadyPurchased -> purchased(name)
        PurchaseResult.AlreadyOwned -> "Đã sở hữu"
        is PurchaseResult.InsufficientFunds -> insufficient(result.required, result.available)
        PurchaseResult.InvalidItem -> INVALID_ITEM
        PurchaseResult.InvalidOperation -> INVALID_OPERATION
    }

    fun forEquip(result: EquipResult, name: String): String = when (result) {
        EquipResult.Equipped -> equipped(name)
        EquipResult.Removed -> "Asa đã tháo $name."
        EquipResult.AlreadyEquipped -> equipped(name)
        EquipResult.NotOwned -> NOT_OWNED
        EquipResult.UnsupportedSlot -> UNSUPPORTED
        EquipResult.InvalidItem -> INVALID_ITEM
    }
}
