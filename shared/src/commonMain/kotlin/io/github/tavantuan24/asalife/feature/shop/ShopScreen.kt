package io.github.tavantuan24.asalife.feature.shop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.art.ShopItemArtwork
import io.github.tavantuan24.asalife.art.artDrawable
import io.github.tavantuan24.asalife.domain.model.CompanionEquipment
import io.github.tavantuan24.asalife.domain.model.ItemType
import io.github.tavantuan24.asalife.domain.model.ShopItem
import io.github.tavantuan24.asalife.feature.home.PlusGlyph
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.coin_balance
import io.github.tavantuan24.asalife.resources.coin_icon_description
import io.github.tavantuan24.asalife.resources.inventory_title
import io.github.tavantuan24.asalife.resources.item_image_description
import io.github.tavantuan24.asalife.resources.item_quantity
import io.github.tavantuan24.asalife.resources.item_worn
import io.github.tavantuan24.asalife.resources.loading_data
import io.github.tavantuan24.asalife.resources.open_inventory
import io.github.tavantuan24.asalife.resources.retry
import io.github.tavantuan24.asalife.resources.shop_badge_placed
import io.github.tavantuan24.asalife.resources.shop_buy_name
import io.github.tavantuan24.asalife.resources.shop_category_all
import io.github.tavantuan24.asalife.resources.shop_category_decor
import io.github.tavantuan24.asalife.resources.shop_category_food
import io.github.tavantuan24.asalife.resources.shop_empty
import io.github.tavantuan24.asalife.resources.shop_error
import io.github.tavantuan24.asalife.resources.shop_food_count
import io.github.tavantuan24.asalife.resources.shop_insufficient
import io.github.tavantuan24.asalife.resources.shop_insufficient_reason
import io.github.tavantuan24.asalife.resources.shop_not_owned
import io.github.tavantuan24.asalife.resources.shop_owned
import io.github.tavantuan24.asalife.resources.shop_owned_reason
import io.github.tavantuan24.asalife.resources.shop_pending_explanation
import io.github.tavantuan24.asalife.resources.shop_price
import io.github.tavantuan24.asalife.resources.shop_tab_wearables
import io.github.tavantuan24.asalife.resources.tab_shop
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun ShopScreen(
    state: ShopUiState,
    onBuy: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenInventory: () -> Unit = {},
    onSelectCategory: (String) -> Unit = {},
) {
    Column(modifier.fillMaxSize()) {
        when (state) {
            ShopUiState.Loading -> {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ShopTitle()
                    CircularProgressIndicator()
                    Text(stringResource(Res.string.loading_data), style = MaterialTheme.typography.bodyLarge)
                }
            }
            is ShopUiState.Empty -> {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ShopTitle(state.balance)
                    Text(stringResource(Res.string.shop_empty), style = MaterialTheme.typography.bodyLarge)
                    RetryButton(onRetry)
                }
            }
            ShopUiState.Error -> {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ShopTitle()
                    Text(stringResource(Res.string.shop_error), style = MaterialTheme.typography.bodyLarge)
                    RetryButton(onRetry)
                }
            }
            is ShopUiState.Content -> ShopGrid(state, onBuy, onRetry, onOpenInventory, onSelectCategory)
        }
    }
}

@Composable
private fun ShopGrid(
    state: ShopUiState.Content,
    onBuy: (String) -> Unit,
    onRetry: () -> Unit,
    onOpenInventory: () -> Unit,
    onSelectCategory: (String) -> Unit,
) {
    val visible = state.visibleItems()
    val rows = (visible.size + 1) / 2
    Column(
        Modifier
            .fillMaxSize()
            .testTag("shop_list")
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ShopTitle(state.balance)
        CategoryTabs(state.selectedCategory, onSelectCategory, onOpenInventory)
        if (state.pendingPurchase && state.busyAction == null) {
            Text(stringResource(Res.string.shop_pending_explanation))
            RetryButton(onRetry, Modifier.testTag("shop_pending_retry"))
        }
        state.message?.let { message ->
            Text(text = message, style = MaterialTheme.typography.bodyLarge)
        }
        if (visible.isNotEmpty()) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxWidth().height(340.dp * rows),
                userScrollEnabled = false,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(visible.size, key = { visible[it].id }) { index ->
                    ShopItemCard(visible[index], state, onBuy)
                }
            }
        }
    }
}

@Composable
private fun ShopTitle(balance: Long? = null) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(Res.string.tab_shop),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.testTag("shop_title"),
        )
        if (balance != null) {
            CoinLine(balance)
        }
    }
}

@Composable
private fun CoinLine(balance: Long) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(
            painter = painterResource(artDrawable("icon_asa_coin_256")),
            contentDescription = stringResource(Res.string.coin_icon_description),
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(Res.string.coin_balance, balance.toString()),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.testTag("coin_balance"),
        )
    }
}

@Composable
private fun CategoryTabs(
    selected: ShopCategory,
    onSelect: (String) -> Unit,
    onOpenInventory: () -> Unit,
) {
    val inventoryDescription = stringResource(Res.string.open_inventory)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CategoryTab(ShopCategory.ALL, stringResource(Res.string.shop_category_all), selected, onSelect)
            CategoryTab(ShopCategory.WEARABLES, stringResource(Res.string.shop_tab_wearables), selected, onSelect)
            CategoryTab(ShopCategory.FOOD, stringResource(Res.string.shop_category_food), selected, onSelect)
            CategoryTab(ShopCategory.DECORATION, stringResource(Res.string.shop_category_decor), selected, onSelect)
        }
        Surface(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("open_inventory")
                .semantics { contentDescription = inventoryDescription }
                .clickable(role = Role.Button, onClick = onOpenInventory),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Box(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(Res.string.inventory_title))
            }
        }
    }
}

@Composable
private fun CategoryTab(
    category: ShopCategory,
    label: String,
    selected: ShopCategory,
    onSelect: (String) -> Unit,
) {
    val active = selected == category
    Column(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("category_" + category.name)
            .clickable(role = Role.Button) { onSelect(category.name) }
            .padding(horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = label,
            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
        )
        Box(
            Modifier
                .padding(top = 4.dp)
                .height(3.dp)
                .width(28.dp)
                .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent),
        )
    }
}

@Composable
private fun ShopItemCard(
    item: ShopItem,
    state: ShopUiState.Content,
    onBuy: (String) -> Unit,
) {
    val canBuy = state.canBuy(item)
    val owned = !item.isConsumable && item.ownedQuantity >= 1L
    val insufficient = state.balance < item.price
    val equipped = isShownEquipped(item, state.equipment)
    val buyLabel = when {
        canBuy -> stringResource(Res.string.shop_buy_name, item.name)
        owned -> stringResource(Res.string.shop_owned_reason, item.name)
        insufficient -> stringResource(Res.string.shop_insufficient_reason, item.name)
        else -> stringResource(Res.string.shop_buy_name, item.name)
    }
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("item_${item.id}"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                ShopItemArtwork(
                    assetKey = item.assetKey,
                    contentDescription = stringResource(Res.string.item_image_description, item.name),
                    testTag = "art_" + item.id,
                    expand = true,
                    modifier = Modifier.fillMaxSize().padding(8.dp),
                )
                if (equipped) {
                    Badge(
                        text = if (item.type == ItemType.DECORATION) {
                            stringResource(Res.string.shop_badge_placed)
                        } else {
                            stringResource(Res.string.item_worn)
                        },
                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
                    )
                }
                Badge(
                    text = stringResource(Res.string.shop_price, item.price.toString()),
                    modifier = Modifier.align(Alignment.BottomStart).padding(6.dp),
                )
                BuyButton(
                    enabled = canBuy,
                    label = buyLabel,
                    tag = "buy_${item.id}",
                    onClick = { onBuy(item.id) },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
                )
            }
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = saleStatus(item, state, equipped),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (insufficient && item.ownedQuantity < 1L) {
                Text(text = stringResource(Res.string.shop_insufficient), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun Badge(text: String, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(12.dp), color = Color.White.copy(alpha = 0.92f)) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xFF2C2433),
            maxLines = 1,
        )
    }
}

@Composable
private fun BuyButton(
    enabled: Boolean,
    label: String,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .size(48.dp)
            .testTag(tag)
            .clip(CircleShape)
            .background(if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
            .semantics { contentDescription = label }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        PlusGlyph(if (enabled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun RetryButton(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Button(onClick = onRetry, modifier = modifier.heightIn(min = 48.dp)) {
        Text(stringResource(Res.string.retry))
    }
}

@Composable
private fun saleStatus(item: ShopItem, state: ShopUiState.Content, equipped: Boolean): String {
    if (item.isConsumable || item.type == ItemType.FOOD) {
        val count = stringResource(Res.string.item_quantity, item.ownedQuantity.toString())
        return if (item.ownedQuantity > 0L) {
            count + " " + stringResource(Res.string.shop_food_count, item.ownedQuantity.toString())
        } else {
            count
        }
    }
    return when {
        equipped && item.type == ItemType.DECORATION -> stringResource(Res.string.shop_badge_placed)
        equipped -> stringResource(Res.string.item_worn)
        item.ownedQuantity >= 1L -> stringResource(Res.string.shop_owned)
        else -> stringResource(Res.string.shop_not_owned)
    }
}

private fun isShownEquipped(item: ShopItem, equipment: CompanionEquipment): Boolean = when (item.type) {
    ItemType.OUTFIT -> item.id == equipment.outfitId
    ItemType.ACCESSORY -> item.id == equipment.accessoryId || item.id == equipment.eyewearId
    ItemType.DECORATION -> item.id == equipment.decorationId || equipment.decorations.any { it.itemId == item.id }
    else -> false
}
