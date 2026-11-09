package io.github.tavantuan24.asalife.feature.inventory

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.components.AsaChoiceChip
import io.github.tavantuan24.asalife.art.ShopItemArtwork
import io.github.tavantuan24.asalife.art.artDrawable
import io.github.tavantuan24.asalife.data.local.ShopSeeds
import io.github.tavantuan24.asalife.domain.model.InventoryItem
import io.github.tavantuan24.asalife.domain.model.ItemType
import io.github.tavantuan24.asalife.feature.home.AsaCharacterStage
import io.github.tavantuan24.asalife.feature.home.AsaPresentationState
import io.github.tavantuan24.asalife.feature.shop.ShopCategory
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.action_error
import io.github.tavantuan24.asalife.resources.action_processing
import io.github.tavantuan24.asalife.resources.back
import io.github.tavantuan24.asalife.resources.coin_balance
import io.github.tavantuan24.asalife.resources.coin_icon_description
import io.github.tavantuan24.asalife.resources.consume_invalid_operation
import io.github.tavantuan24.asalife.resources.consume_pending_explanation
import io.github.tavantuan24.asalife.resources.decor_equip
import io.github.tavantuan24.asalife.resources.decor_equip_description
import io.github.tavantuan24.asalife.resources.decor_selected
import io.github.tavantuan24.asalife.resources.inventory_category_empty
import io.github.tavantuan24.asalife.resources.inventory_empty
import io.github.tavantuan24.asalife.resources.inventory_error
import io.github.tavantuan24.asalife.resources.inventory_title
import io.github.tavantuan24.asalife.resources.item_consume
import io.github.tavantuan24.asalife.resources.item_consume_description
import io.github.tavantuan24.asalife.resources.item_consumed
import io.github.tavantuan24.asalife.resources.item_equip
import io.github.tavantuan24.asalife.resources.item_equip_description
import io.github.tavantuan24.asalife.resources.item_equipped_message
import io.github.tavantuan24.asalife.resources.item_image_description
import io.github.tavantuan24.asalife.resources.item_not_consumable
import io.github.tavantuan24.asalife.resources.item_not_owned
import io.github.tavantuan24.asalife.resources.item_out_of_stock
import io.github.tavantuan24.asalife.resources.item_quantity
import io.github.tavantuan24.asalife.resources.item_unsupported_slot
import io.github.tavantuan24.asalife.resources.item_worn
import io.github.tavantuan24.asalife.resources.loading_data
import io.github.tavantuan24.asalife.resources.retry
import io.github.tavantuan24.asalife.resources.shop_category_all
import io.github.tavantuan24.asalife.resources.shop_category_decor
import io.github.tavantuan24.asalife.resources.shop_category_food
import io.github.tavantuan24.asalife.resources.shop_category_wearables
import io.github.tavantuan24.asalife.resources.shop_invalid_item
import io.github.tavantuan24.asalife.resources.shop_owned
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryScreen(
    state: InventoryUiState,
    character: AsaPresentationState,
    onConsume: (String) -> Unit,
    onEquip: (String) -> Unit,
    onRetry: () -> Unit,
    onTapAsa: () -> Unit,
    onSelectCategory: (String) -> Unit,
    onBack: () -> Unit,
    motionAllowed: Boolean,
    modifier: Modifier = Modifier,
) {
    val backLabel = stringResource(Res.string.back)
    val foodName = foodName(character.animation.eatingAssetKey)
    Column(modifier.fillMaxSize()) {
        TopAppBar(
            modifier = Modifier.testTag("detail_top_bar"),
            title = { Text(stringResource(Res.string.inventory_title)) },
            navigationIcon = {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("inventory_back")
                        .semantics { contentDescription = backLabel },
                ) {
                    val color = MaterialTheme.colorScheme.onSurface
                    Canvas(Modifier.size(24.dp)) {
                        drawLine(
                            color = color,
                            start = Offset(size.width * 0.72f, size.height * 0.2f),
                            end = Offset(size.width * 0.28f, size.height * 0.5f),
                            strokeWidth = 4f,
                            cap = StrokeCap.Round,
                        )
                        drawLine(
                            color = color,
                            start = Offset(size.width * 0.28f, size.height * 0.5f),
                            end = Offset(size.width * 0.72f, size.height * 0.8f),
                            strokeWidth = 4f,
                            cap = StrokeCap.Round,
                        )
                    }
                }
            },
        )
        val equipment = when (state) {
            is InventoryUiState.Content -> state.equipment
            is InventoryUiState.Empty -> state.equipment
            else -> null
        }
        AsaCharacterStage(
            presentation = character,
            outfitAssetKey = equipment?.outfitAssetKey,
            accessoryAssetKey = equipment?.accessoryAssetKey,
            decorationAssetKey = equipment?.decorationAssetKey,
            outfitName = equipment?.outfitName,
            accessoryName = equipment?.accessoryName,
            decorationName = equipment?.decorationName ?: equipment?.decorations?.joinToString { it.name },
            eyewearAssetKey = equipment?.eyewearAssetKey,
            eyewearName = equipment?.eyewearName,
            decorations = equipment?.decorations.orEmpty(),
            foodName = foodName,
            onTap = onTapAsa,
            motionAllowed = motionAllowed,
            compact = true,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            balanceOf(state)?.let { InventoryBalance(it) }
            noticeText(noticeOf(state))?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
            if (pendingOf(state)) {
                Text(stringResource(Res.string.consume_pending_explanation))
                Button(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp).testTag("inventory_pending_retry")) {
                    Text(stringResource(Res.string.retry))
                }
            }
            when (state) {
                InventoryUiState.Loading -> {
                    CircularProgressIndicator()
                    Text(stringResource(Res.string.loading_data))
                }
                is InventoryUiState.Error -> {
                    Text(stringResource(Res.string.inventory_error))
                    Button(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(Res.string.retry))
                    }
                }
                is InventoryUiState.Empty -> Text(stringResource(Res.string.inventory_empty))
                is InventoryUiState.Content -> InventoryList(state, onConsume, onEquip, onSelectCategory)
            }
        }
    }
}

@Composable
private fun InventoryBalance(balance: Long) {
    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

private fun balanceOf(state: InventoryUiState): Long? = when (state) {
    is InventoryUiState.Content -> state.balance
    is InventoryUiState.Empty -> state.balance
    else -> null
}

@Composable
private fun InventoryList(
    state: InventoryUiState.Content,
    onConsume: (String) -> Unit,
    onEquip: (String) -> Unit,
    onSelectCategory: (String) -> Unit,
) {
    CategoryChips(state.selectedCategory, onSelectCategory)
    val visible = state.visibleItems()
    if (visible.isEmpty()) {
        Text(stringResource(Res.string.inventory_category_empty))
    }
    visible.forEach { item ->
        OwnedRow(item, state, onConsume, onEquip)
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun CategoryChips(selected: ShopCategory, onSelect: (String) -> Unit) {
    val chips = listOf(
        ShopCategory.ALL to stringResource(Res.string.shop_category_all),
        ShopCategory.WEARABLES to stringResource(Res.string.shop_category_wearables),
        ShopCategory.FOOD to stringResource(Res.string.shop_category_food),
        ShopCategory.DECORATION to stringResource(Res.string.shop_category_decor),
    )
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        FlowRow(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            maxItemsInEachRow = 2,
        ) {
            chips.forEach { (category, label) ->
                AsaChoiceChip(
                    label = label,
                    selected = selected == category,
                    onClick = { onSelect(category.name) },
                    modifier = Modifier
                        .widthIn(max = this@BoxWithConstraints.maxWidth)
                        .testTag("category_" + category.name),
                )
            }
        }
    }
}

@Composable
private fun OwnedRow(
    item: InventoryItem,
    state: InventoryUiState.Content,
    onConsume: (String) -> Unit,
    onEquip: (String) -> Unit,
) {
    Column(Modifier.fillMaxWidth().testTag("owned_" + item.itemId), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ShopItemArtwork(
            assetKey = item.assetKey,
            contentDescription = stringResource(Res.string.item_image_description, item.name),
            testTag = "art_" + item.itemId,
        )
        Text(item.name, style = MaterialTheme.typography.titleMedium)
        Text(
            when {
                item.type == ItemType.FOOD -> stringResource(Res.string.item_quantity, item.quantity.toString())
                item.equipped && item.type == ItemType.DECORATION -> stringResource(Res.string.decor_selected)
                item.equipped -> stringResource(Res.string.item_worn)
                else -> stringResource(Res.string.shop_owned)
            },
        )
        if (item.type == ItemType.FOOD) {
            val description = stringResource(Res.string.item_consume_description, item.name)
            Button(
                onClick = { onConsume(item.itemId) },
                enabled = state.canConsume(item),
                modifier = Modifier.heightIn(min = 48.dp).testTag("consume_" + item.itemId).semantics { contentDescription = description },
            ) {
                Text(
                    if (state.busyAction == InventoryViewModel.ACTION_CONSUME && state.busyItemId == item.itemId) {
                        stringResource(Res.string.action_processing)
                    } else {
                        stringResource(Res.string.item_consume)
                    },
                )
            }
        } else if (item.type in ItemType.EQUIPPABLE) {
            val description = if (item.type == ItemType.DECORATION) {
                stringResource(Res.string.decor_equip_description, item.name)
            } else {
                stringResource(Res.string.item_equip_description, item.name)
            }
            Button(
                onClick = { onEquip(item.itemId) },
                enabled = state.canEquip(item),
                modifier = Modifier.heightIn(min = 48.dp).testTag("equip_" + item.itemId).semantics { contentDescription = description },
            ) {
                Text(
                    when {
                        state.busyAction == InventoryViewModel.ACTION_EQUIP && state.busyItemId == item.itemId -> stringResource(Res.string.action_processing)
                        item.type == ItemType.DECORATION -> stringResource(Res.string.decor_equip)
                        else -> stringResource(Res.string.item_equip)
                    },
                )
            }
        }
    }
}

private fun noticeOf(state: InventoryUiState): InventoryNotice? = when (state) {
    is InventoryUiState.Content -> state.message
    is InventoryUiState.Empty -> state.message
    else -> null
}

private fun pendingOf(state: InventoryUiState): Boolean = when (state) {
    is InventoryUiState.Content -> state.pendingConsumption
    is InventoryUiState.Empty -> state.pendingConsumption
    is InventoryUiState.Error -> state.reconciliationPending
    InventoryUiState.Loading -> false
}

private fun foodName(eatingAssetKey: String?): String? {
    if (eatingAssetKey == null) return null
    return ShopSeeds.all.firstOrNull { it.assetKey == eatingAssetKey }?.name
}

@Composable
private fun noticeText(notice: InventoryNotice?): String? {
    notice ?: return null
    return when (notice.kind) {
        InventoryNoticeKind.CONSUMED -> stringResource(Res.string.item_consumed, notice.itemName)
        InventoryNoticeKind.OUT_OF_STOCK -> stringResource(Res.string.item_out_of_stock)
        InventoryNoticeKind.NOT_CONSUMABLE -> stringResource(Res.string.item_not_consumable)
        InventoryNoticeKind.INVALID_ITEM -> stringResource(Res.string.shop_invalid_item)
        InventoryNoticeKind.INVALID_OPERATION -> stringResource(Res.string.consume_invalid_operation)
        InventoryNoticeKind.ACTION_ERROR -> stringResource(Res.string.action_error)
        InventoryNoticeKind.EQUIPPED -> stringResource(Res.string.item_equipped_message, notice.itemName)
        InventoryNoticeKind.NOT_OWNED -> stringResource(Res.string.item_not_owned)
        InventoryNoticeKind.UNSUPPORTED -> stringResource(Res.string.item_unsupported_slot)
    }
}
