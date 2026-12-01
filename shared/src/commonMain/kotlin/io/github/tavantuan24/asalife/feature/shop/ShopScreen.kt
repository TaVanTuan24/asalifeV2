package io.github.tavantuan24.asalife.feature.shop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.tavantuan24.asalife.app.AsaCornerHost
import io.github.tavantuan24.asalife.app.CornerSection
import io.github.tavantuan24.asalife.feature.corner.CornerSelection
import io.github.tavantuan24.asalife.feature.inventory.InventoryUiState

/**
 * Standalone shop presentation over the shared Corner components. Callers supply
 * the theme. Buying always goes through the item details sheet.
 */
@Composable
fun ShopScreen(
    state: ShopUiState,
    onBuy: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenInventory: () -> Unit = {},
    onSelectCategory: (String) -> Unit = {},
    purchaseState: ShopPurchaseState = ShopPurchaseState.Idle,
    onOpenSmallTasks: (() -> Unit)? = null,
) {
    var detail by rememberSaveable { mutableStateOf<String?>(null) }
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val category = (state as? ShopUiState.Content)?.selectedCategory ?: ShopCategory.ALL
    AsaCornerHost(
        selection = CornerSelection(CornerSection.Shop, category, selectedItemId = picked, detailItemId = detail),
        shopState = state,
        inventoryState = InventoryUiState.Loading,
        purchaseState = purchaseState,
        inventoryMutationsBlocked = false,
        character = null,
        onSelectionChange = { next ->
            if (next.section == CornerSection.Owned) onOpenInventory()
            if (next.category != category) onSelectCategory(next.category.name)
            detail = next.detailItemId
            picked = next.selectedItemId
        },
        onBuy = onBuy,
        onEquip = {},
        onConsume = {},
        onRetryShop = onRetry,
        onRetryInventory = {},
        onTapAsa = {},
        onOpenSmallTasks = onOpenSmallTasks,
        motionAllowed = false,
        modifier = modifier,
        showSections = false,
    )
}
