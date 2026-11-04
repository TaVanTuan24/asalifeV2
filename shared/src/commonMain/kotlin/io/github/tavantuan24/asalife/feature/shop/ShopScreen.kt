package io.github.tavantuan24.asalife.feature.shop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.art.ShopItemArtwork
import io.github.tavantuan24.asalife.art.artDrawable
import io.github.tavantuan24.asalife.domain.model.InventoryItem
import io.github.tavantuan24.asalife.domain.model.ItemType
import io.github.tavantuan24.asalife.domain.model.ShopItem
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.action_processing
import io.github.tavantuan24.asalife.resources.coin_balance
import io.github.tavantuan24.asalife.resources.coin_icon_description
import io.github.tavantuan24.asalife.resources.inventory_empty
import io.github.tavantuan24.asalife.resources.inventory_title
import io.github.tavantuan24.asalife.resources.item_equip
import io.github.tavantuan24.asalife.resources.item_equip_description
import io.github.tavantuan24.asalife.resources.item_equipped
import io.github.tavantuan24.asalife.resources.item_image_description
import io.github.tavantuan24.asalife.resources.item_quantity
import io.github.tavantuan24.asalife.resources.item_worn
import io.github.tavantuan24.asalife.resources.loading_data
import io.github.tavantuan24.asalife.resources.open_inventory
import io.github.tavantuan24.asalife.resources.retry
import io.github.tavantuan24.asalife.resources.shop_buy
import io.github.tavantuan24.asalife.resources.shop_buy_description
import io.github.tavantuan24.asalife.resources.shop_empty
import io.github.tavantuan24.asalife.resources.shop_error
import io.github.tavantuan24.asalife.resources.shop_insufficient
import io.github.tavantuan24.asalife.resources.shop_owned
import io.github.tavantuan24.asalife.resources.shop_not_owned
import io.github.tavantuan24.asalife.resources.shop_pending_explanation
import io.github.tavantuan24.asalife.resources.shop_category_all
import io.github.tavantuan24.asalife.resources.shop_category_decor
import io.github.tavantuan24.asalife.resources.shop_category_food
import io.github.tavantuan24.asalife.resources.shop_category_wearables
import io.github.tavantuan24.asalife.resources.decor_selected
import io.github.tavantuan24.asalife.resources.shop_price
import io.github.tavantuan24.asalife.resources.tab_shop
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun ShopScreen(
    state: ShopUiState,
    onBuy: (String) -> Unit,
    onEquip: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenInventory: () -> Unit = {},
    onSelectCategory: (String) -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(Res.string.tab_shop),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.testTag("shop_title"),
        )
        when (state) {
            ShopUiState.Loading -> {
                CircularProgressIndicator()
                Text(stringResource(Res.string.loading_data), style = MaterialTheme.typography.bodyLarge)
            }
            is ShopUiState.Empty -> {
                CoinLine(state.balance)
                Text(stringResource(Res.string.shop_empty), style = MaterialTheme.typography.bodyLarge)
                RetryButton(onRetry)
            }
            ShopUiState.Error -> {
                Text(stringResource(Res.string.shop_error), style = MaterialTheme.typography.bodyLarge)
                RetryButton(onRetry)
            }
            is ShopUiState.Content -> ShopContent(state, onBuy, onEquip, onRetry, onOpenInventory, onSelectCategory)
        }
    }
}

@Composable
private fun CoinLine(balance: Long) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Image(
            painter = painterResource(artDrawable("icon_asa_coin_256")),
            contentDescription = stringResource(Res.string.coin_icon_description),
            modifier = Modifier.size(28.dp),
        )
        Text(
            text = stringResource(Res.string.coin_balance, balance.toString()),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.testTag("coin_balance"),
        )
    }
}

@Composable
private fun ShopContent(
    state: ShopUiState.Content,
    onBuy: (String) -> Unit,
    onEquip: (String) -> Unit,
    onRetry: () -> Unit,
    onOpenInventory: () -> Unit,
    onSelectCategory: (String) -> Unit,
) {
    CoinLine(state.balance)
    CategoryRow(state.selectedCategory, onSelectCategory)
    Button(
        onClick = onOpenInventory,
        modifier = Modifier.heightIn(min = 48.dp).testTag("open_inventory"),
    ) {
        Text(stringResource(Res.string.open_inventory))
    }
    if (state.pendingPurchase && state.busyAction == null) {
        Text(stringResource(Res.string.shop_pending_explanation))
        RetryButton(onRetry, Modifier.testTag("shop_pending_retry"))
    }
    state.message?.let { message ->
        Text(text = message, style = MaterialTheme.typography.bodyLarge)
    }
    state.visibleItems().forEach { item ->
        SaleRow(item, state, onBuy)
    }
    Text(
        text = stringResource(Res.string.inventory_title),
        style = MaterialTheme.typography.titleLarge,
    )
    if (state.inventory.isEmpty()) {
        Text(stringResource(Res.string.inventory_empty), style = MaterialTheme.typography.bodyLarge)
    } else {
        state.inventory.forEach { item ->
            InventoryRow(item, state, onEquip)
        }
    }
}

@Composable
private fun SaleRow(
    item: ShopItem,
    state: ShopUiState.Content,
    onBuy: (String) -> Unit,
) {
    val description = stringResource(Res.string.shop_buy_description, item.name, item.price.toString())
    val busy = state.busyAction == ShopViewModel.ACTION_BUY && state.busyItemId == item.id
    val owned = !item.isConsumable && item.ownedQuantity >= 1L
    val insufficient = state.balance < item.price
    Column(
        modifier = Modifier.fillMaxWidth().testTag("item_${item.id}"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ShopItemArtwork(
            assetKey = item.assetKey,
            contentDescription = stringResource(Res.string.item_image_description, item.name),
            testTag = "art_" + item.id,
        )
        Text(text = item.name, style = MaterialTheme.typography.titleMedium)
        Text(text = stringResource(Res.string.shop_price, item.price.toString()))
        Text(text = saleStatus(item, state))
        if (insufficient && item.ownedQuantity < 1L) {
            Text(text = stringResource(Res.string.shop_insufficient))
        }
        Button(
            onClick = { onBuy(item.id) },
            enabled = state.canBuy(item),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("buy_${item.id}")
                .semantics { contentDescription = description },
        ) {
            Text(
                if (busy) stringResource(Res.string.action_processing) else stringResource(Res.string.shop_buy),
            )
        }
    }
}

@Composable
private fun InventoryRow(
    item: InventoryItem,
    state: ShopUiState.Content,
    onEquip: (String) -> Unit,
) {
    val description = stringResource(Res.string.item_equip_description, item.name)
    val busy = state.busyAction == ShopViewModel.ACTION_EQUIP && state.busyItemId == item.itemId
    Column(
        modifier = Modifier.fillMaxWidth().testTag("owned_${item.itemId}"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(text = item.name, style = MaterialTheme.typography.titleMedium)
        Text(text = ownershipLabel(item.type, item.equipped, item.quantity, item.type == ItemType.FOOD))
        Button(
            onClick = { onEquip(item.itemId) },
            enabled = state.canEquip(item),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("equip_${item.itemId}")
                .semantics { contentDescription = description },
        ) {
            Text(
                when {
                    busy -> stringResource(Res.string.action_processing)
                    item.equipped -> stringResource(Res.string.item_equipped)
                    else -> stringResource(Res.string.item_equip)
                },
            )
        }
    }
}

@Composable
private fun RetryButton(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Button(onClick = onRetry, modifier = modifier.heightIn(min = 48.dp)) {
        Text(stringResource(Res.string.retry))
    }
}

@Composable
private fun CategoryRow(selected: ShopCategory, onSelect: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        CategoryButton(ShopCategory.ALL, stringResource(Res.string.shop_category_all), selected, onSelect)
        CategoryButton(ShopCategory.WEARABLES, stringResource(Res.string.shop_category_wearables), selected, onSelect)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        CategoryButton(ShopCategory.FOOD, stringResource(Res.string.shop_category_food), selected, onSelect)
        CategoryButton(ShopCategory.DECORATION, stringResource(Res.string.shop_category_decor), selected, onSelect)
    }
}

@Composable
private fun CategoryButton(
    category: ShopCategory,
    label: String,
    selected: ShopCategory,
    onSelect: (String) -> Unit,
) {
    Button(
        onClick = { onSelect(category.name) },
        modifier = Modifier.heightIn(min = 48.dp).testTag("category_" + category.name),
    ) {
        Text(if (selected == category) label + " ·" else label)
    }
}

@Composable
private fun saleStatus(item: ShopItem, state: ShopUiState.Content): String {
    if (item.isConsumable || item.type == ItemType.FOOD) {
        return stringResource(Res.string.item_quantity, item.ownedQuantity.toString())
    }
    val selected = when (item.type) {
        ItemType.OUTFIT -> item.id == state.equipment.outfitId
        ItemType.ACCESSORY -> item.id == state.equipment.accessoryId
        ItemType.DECORATION -> item.id == state.equipment.decorationId
        else -> false
    }
    return when {
        selected && item.type == ItemType.DECORATION -> stringResource(Res.string.decor_selected)
        selected -> stringResource(Res.string.item_worn)
        item.ownedQuantity >= 1L -> stringResource(Res.string.shop_owned)
        else -> stringResource(Res.string.shop_not_owned)
    }
}

@Composable
private fun ownershipLabel(type: String, equipped: Boolean, quantity: Long, consumable: Boolean): String {
    if (consumable || type == ItemType.FOOD) {
        return stringResource(Res.string.item_quantity, quantity.toString())
    }
    return when {
        equipped && type == ItemType.DECORATION -> stringResource(Res.string.decor_selected)
        equipped -> stringResource(Res.string.item_worn)
        else -> stringResource(Res.string.shop_owned)
    }
}
