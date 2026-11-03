package io.github.tavantuan24.asalife.feature.shop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.domain.model.InventoryItem
import io.github.tavantuan24.asalife.domain.model.ShopItem
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.action_processing
import io.github.tavantuan24.asalife.resources.coin_balance
import io.github.tavantuan24.asalife.resources.inventory_empty
import io.github.tavantuan24.asalife.resources.inventory_title
import io.github.tavantuan24.asalife.resources.item_equip
import io.github.tavantuan24.asalife.resources.item_equip_description
import io.github.tavantuan24.asalife.resources.item_equipped
import io.github.tavantuan24.asalife.resources.loading_data
import io.github.tavantuan24.asalife.resources.retry
import io.github.tavantuan24.asalife.resources.shop_buy
import io.github.tavantuan24.asalife.resources.shop_buy_description
import io.github.tavantuan24.asalife.resources.shop_empty
import io.github.tavantuan24.asalife.resources.shop_error
import io.github.tavantuan24.asalife.resources.shop_insufficient
import io.github.tavantuan24.asalife.resources.shop_owned
import io.github.tavantuan24.asalife.resources.shop_price
import io.github.tavantuan24.asalife.resources.tab_shop
import org.jetbrains.compose.resources.stringResource

@Composable
fun ShopScreen(
    state: ShopUiState,
    onBuy: (String) -> Unit,
    onEquip: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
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
        )
        when (state) {
            ShopUiState.Loading -> {
                CircularProgressIndicator()
                Text(stringResource(Res.string.loading_data), style = MaterialTheme.typography.bodyLarge)
            }
            is ShopUiState.Empty -> {
                Text(
                    text = stringResource(Res.string.coin_balance, state.balance.toString()),
                    modifier = Modifier.testTag("coin_balance"),
                )
                Text(stringResource(Res.string.shop_empty), style = MaterialTheme.typography.bodyLarge)
                RetryButton(onRetry)
            }
            ShopUiState.Error -> {
                Text(stringResource(Res.string.shop_error), style = MaterialTheme.typography.bodyLarge)
                RetryButton(onRetry)
            }
            is ShopUiState.Content -> ShopContent(state, onBuy, onEquip, onRetry)
        }
    }
}

@Composable
private fun ShopContent(
    state: ShopUiState.Content,
    onBuy: (String) -> Unit,
    onEquip: (String) -> Unit,
    onRetry: () -> Unit,
) {
    Text(
        text = stringResource(Res.string.coin_balance, state.balance.toString()),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.testTag("coin_balance"),
    )
    if (state.pendingPurchase && state.busyAction == null) {
        RetryButton(onRetry, Modifier.testTag("shop_pending_retry"))
    }
    state.message?.let { message ->
        Text(text = message, style = MaterialTheme.typography.bodyLarge)
    }
    state.items.forEach { item ->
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
        Text(text = item.name, style = MaterialTheme.typography.titleMedium)
        Text(text = stringResource(Res.string.shop_price, item.price.toString()))
        if (owned) {
            Text(text = stringResource(Res.string.shop_owned))
        } else if (insufficient) {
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
        if (item.equipped) {
            Text(text = stringResource(Res.string.item_equipped))
        }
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
