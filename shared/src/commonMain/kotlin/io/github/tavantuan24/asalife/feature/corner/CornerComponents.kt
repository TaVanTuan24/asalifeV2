package io.github.tavantuan24.asalife.feature.corner

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.CornerSection
import io.github.tavantuan24.asalife.app.components.AsaChoiceChip
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.theme.AsaDesign
import io.github.tavantuan24.asalife.app.theme.AsaShapes
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.app.theme.Wp5Layout
import io.github.tavantuan24.asalife.app.theme.clayLip
import io.github.tavantuan24.asalife.art.ShopItemArtwork
import io.github.tavantuan24.asalife.art.artDrawable
import io.github.tavantuan24.asalife.domain.model.CompanionEquipment
import io.github.tavantuan24.asalife.domain.model.InventoryItem
import io.github.tavantuan24.asalife.domain.model.ItemType
import io.github.tavantuan24.asalife.domain.model.RoomSlot
import io.github.tavantuan24.asalife.domain.model.ShopItem
import io.github.tavantuan24.asalife.feature.home.AsaCharacterStage
import io.github.tavantuan24.asalife.feature.home.DialogueBubble
import io.github.tavantuan24.asalife.data.local.ShopSeeds
import io.github.tavantuan24.asalife.feature.home.AsaPresentationState
import io.github.tavantuan24.asalife.feature.inventory.InventoryUiState
import io.github.tavantuan24.asalife.feature.inventory.InventoryViewModel
import io.github.tavantuan24.asalife.feature.shop.ShopCategory
import io.github.tavantuan24.asalife.feature.shop.ShopUiState
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.coin_balance
import io.github.tavantuan24.asalife.resources.coin_icon_description
import io.github.tavantuan24.asalife.resources.wp3_corner_owned
import io.github.tavantuan24.asalife.resources.wp3_corner_shop
import io.github.tavantuan24.asalife.resources.wp5_accessory_worn
import io.github.tavantuan24.asalife.resources.wp5_category_all
import io.github.tavantuan24.asalife.resources.wp5_category_decor
import io.github.tavantuan24.asalife.resources.wp5_category_food
import io.github.tavantuan24.asalife.resources.wp5_category_wearables
import io.github.tavantuan24.asalife.resources.wp5_eat
import io.github.tavantuan24.asalife.resources.wp5_eating
import io.github.tavantuan24.asalife.resources.wp5_not_owned
import io.github.tavantuan24.asalife.resources.wp5_open_shop_food
import io.github.tavantuan24.asalife.resources.wp5_out_of_stock
import io.github.tavantuan24.asalife.resources.wp5_owned
import io.github.tavantuan24.asalife.resources.wp5_place
import io.github.tavantuan24.asalife.resources.wp5_placed_lamp
import io.github.tavantuan24.asalife.resources.wp5_placed_notebook
import io.github.tavantuan24.asalife.resources.wp5_placed_pillow
import io.github.tavantuan24.asalife.resources.wp5_placed_teddy
import io.github.tavantuan24.asalife.resources.wp5_placed_vase
import io.github.tavantuan24.asalife.resources.wp5_preview_caption
import io.github.tavantuan24.asalife.resources.wp5_preview_collapse
import io.github.tavantuan24.asalife.resources.wp5_preview_collapsed
import io.github.tavantuan24.asalife.resources.wp5_preview_expand
import io.github.tavantuan24.asalife.resources.wp5_preview_expanded
import io.github.tavantuan24.asalife.resources.wp5_price
import io.github.tavantuan24.asalife.resources.wp5_missing_coins
import io.github.tavantuan24.asalife.resources.shop_price
import io.github.tavantuan24.asalife.resources.wp5_put_on
import io.github.tavantuan24.asalife.resources.wp5_quantity
import io.github.tavantuan24.asalife.resources.wp5_loading
import io.github.tavantuan24.asalife.resources.wp5_sprite_explanation
import io.github.tavantuan24.asalife.resources.wp5_title
import io.github.tavantuan24.asalife.resources.wp5_type_accessory
import io.github.tavantuan24.asalife.resources.wp5_type_other
import io.github.tavantuan24.asalife.resources.wp5_unsupported_use
import io.github.tavantuan24.asalife.resources.wp5_use_description
import io.github.tavantuan24.asalife.resources.xanhsm_live2d_note
import io.github.tavantuan24.asalife.resources.wp5_using
import io.github.tavantuan24.asalife.resources.wp5_view_item
import io.github.tavantuan24.asalife.resources.wp5_view_item_description
import io.github.tavantuan24.asalife.resources.wp5_wear
import io.github.tavantuan24.asalife.resources.wp5_worn
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CornerHeading(balance: Long?, modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(Res.string.wp5_title),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(end = AsaSpacing.sm).testTag("corner_title").semantics { heading() },
        )
        // Loading shows no number rather than a made-up zero.
        if (balance != null) {
            // Gold pill: the warning pair is the one AsaColorContrastTest checks.
            Row(
                modifier = Modifier
                    .background(AsaDesign.colors.warning.container, AsaShapes.chip)
                    .padding(start = AsaSpacing.xxs, end = AsaSpacing.sm, top = AsaSpacing.xxs, bottom = AsaSpacing.xxs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
            ) {
                Image(
                    painter = painterResource(artDrawable("icon_asa_coin_256")),
                    contentDescription = stringResource(Res.string.coin_icon_description),
                    modifier = Modifier.size(28.dp),
                )
                Text(
                    text = stringResource(Res.string.coin_balance, balance.toString()),
                    style = MaterialTheme.typography.titleSmall,
                    color = AsaDesign.colors.warning.onContainer,
                    modifier = Modifier.testTag("coin_balance"),
                )
            }
        }
    }
}

@Composable
fun CornerSectionFilter(
    selected: CornerSection,
    onSelect: (CornerSection) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Whole-pixel halves, not weights: weights hand the odd pixel to one chip after intrinsics measured both
    // at the larger half, so a label that just fits there wraps in layout and overflows the shared height.
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val chipWidth = with(density) { ((constraints.maxWidth - AsaSpacing.xs.roundToPx()) / 2).toDp() }
        Row(
            modifier = Modifier.height(IntrinsicSize.Min).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
        ) {
            AsaChoiceChip(
                label = stringResource(Res.string.wp3_corner_owned),
                selected = selected == CornerSection.Owned,
                onClick = { onSelect(CornerSection.Owned) },
                modifier = Modifier.width(chipWidth).fillMaxHeight().testTag("corner_owned"),
            )
            AsaChoiceChip(
                label = stringResource(Res.string.wp3_corner_shop),
                selected = selected == CornerSection.Shop,
                onClick = { onSelect(CornerSection.Shop) },
                modifier = Modifier.width(chipWidth).fillMaxHeight().testTag("corner_shop"),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CornerCategoryFilter(
    selected: ShopCategory,
    onSelect: (ShopCategory) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
    ) {
        ShopCategory.entries.forEach { category ->
            AsaChoiceChip(
                label = categoryLabel(category),
                selected = selected == category,
                onClick = { onSelect(category) },
                modifier = Modifier.testTag("category_" + category.name),
            )
        }
    }
}

@Composable
internal fun categoryLabel(category: ShopCategory): String = stringResource(
    when (category) {
        ShopCategory.ALL -> Res.string.wp5_category_all
        ShopCategory.WEARABLES -> Res.string.wp5_category_wearables
        ShopCategory.FOOD -> Res.string.wp5_category_food
        ShopCategory.DECORATION -> Res.string.wp5_category_decor
    },
)

@Composable
internal fun typeLabel(type: String): String = stringResource(
    when (type) {
        ItemType.OUTFIT -> Res.string.wp5_category_wearables
        ItemType.ACCESSORY -> Res.string.wp5_type_accessory
        ItemType.FOOD -> Res.string.wp5_category_food
        ItemType.DECORATION -> Res.string.wp5_category_decor
        else -> Res.string.wp5_type_other
    },
)

@Composable
internal fun placedLabel(slot: RoomSlot): String = stringResource(
    when (slot) {
        RoomSlot.LAMP -> Res.string.wp5_placed_lamp
        RoomSlot.VASE -> Res.string.wp5_placed_vase
        RoomSlot.NOTEBOOK -> Res.string.wp5_placed_notebook
        RoomSlot.PILLOW -> Res.string.wp5_placed_pillow
        RoomSlot.TEDDY -> Res.string.wp5_placed_teddy
    },
)

@Composable
internal fun useLabel(action: CornerUseAction): String = stringResource(
    when (action) {
        CornerUseAction.Wear -> Res.string.wp5_wear
        CornerUseAction.PutOn -> Res.string.wp5_put_on
        CornerUseAction.Eat -> Res.string.wp5_eat
        CornerUseAction.Place -> Res.string.wp5_place
    },
)

/** Visible ownership line: saved state wins over plain ownership. */
@Composable
internal fun ownershipLabel(
    itemId: String,
    type: String,
    quantity: Long,
    equipped: Boolean,
    equipment: CompanionEquipment?,
): String = when {
    type == ItemType.FOOD -> stringResource(Res.string.wp5_quantity, quantity.toString())
    equipped && type == ItemType.OUTFIT -> stringResource(Res.string.wp5_worn)
    equipped && type == ItemType.ACCESSORY -> stringResource(Res.string.wp5_accessory_worn)
    equipped && type == ItemType.DECORATION ->
        cornerRoomSlot(itemId, equipment)?.let { placedLabel(it) } ?: stringResource(Res.string.wp5_owned)
    quantity >= 1L -> stringResource(Res.string.wp5_owned)
    else -> stringResource(Res.string.wp5_not_owned)
}

@Composable
internal fun CheckMark(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(18.dp)) {
        drawLine(color, Offset(size.width * 0.18f, size.height * 0.52f), Offset(size.width * 0.42f, size.height * 0.76f), 3.dp.toPx(), StrokeCap.Round)
        drawLine(color, Offset(size.width * 0.42f, size.height * 0.76f), Offset(size.width * 0.84f, size.height * 0.26f), 3.dp.toPx(), StrokeCap.Round)
    }
}

@Composable
internal fun OwnershipLine(text: String, confirmed: Boolean, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AsaSpacing.xxs)) {
        if (confirmed) CheckMark(AsaDesign.colors.success.foreground)
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (confirmed) AsaDesign.colors.success.foreground else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Suppress("DEPRECATION") // The single-decoration column is still the legacy room fallback.
@Composable
fun CornerPreview(
    equipment: CompanionEquipment?,
    character: AsaPresentationState,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onTapAsa: () -> Unit,
    motionAllowed: Boolean,
    modifier: Modifier = Modifier,
    compactHeight: Boolean = false,
) {
    val stateLabel = stringResource(if (expanded) Res.string.wp5_preview_expanded else Res.string.wp5_preview_collapsed)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs)) {
        // Asa's reaction stays readable as text even when the preview is collapsed.
        character.bubbleLine?.let { DialogueBubble(it) }
        AsaSecondaryButton(
            label = stringResource(if (expanded) Res.string.wp5_preview_collapse else Res.string.wp5_preview_expand),
            onClick = { onExpandedChange(!expanded) },
            modifier = Modifier.fillMaxWidth().testTag("corner_preview_toggle").semantics { stateDescription = stateLabel },
        )
        if (expanded) {
            Text(
                text = stringResource(Res.string.wp5_preview_caption),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (equipment == null) {
                // Never fall back to the default outfit while the saved look is unknown.
                AsaStatusMessage(text = stringResource(Res.string.wp5_loading), tone = AsaMessageTone.Info)
            } else {
                AsaCharacterStage(
                    presentation = character,
                    outfitAssetKey = equipment.outfitAssetKey,
                    accessoryAssetKey = equipment.accessoryAssetKey,
                    decorationAssetKey = equipment.decorationAssetKey,
                    outfitName = equipment.outfitName,
                    accessoryName = equipment.accessoryName,
                    decorationName = equipment.decorations.joinToString { it.name }.ifBlank { null },
                    eyewearAssetKey = equipment.eyewearAssetKey,
                    eyewearName = equipment.eyewearName,
                    decorations = equipment.decorations,
                    foodName = character.animation.eatingAssetKey?.let { key -> ShopSeeds.all.firstOrNull { it.assetKey == key }?.name },
                    onTap = onTapAsa,
                    motionAllowed = motionAllowed,
                    compact = true,
                    stageHeight = if (compactHeight) Wp5Layout.compactPreviewHeight else Wp5Layout.previewHeight,
                    showDialogue = false,
                    modifier = Modifier
                        .clip(AsaShapes.card)
                        .background(AsaDesign.colors.surfaceRaised)
                        .testTag("corner_preview"),
                )
            }
        }
    }
}

@Composable
private fun ItemArt(assetKey: String, itemId: String, size: androidx.compose.ui.unit.Dp) {
    Box(
        Modifier
            .size(size)
            .background(AsaDesign.colors.surfaceRaised, AsaShapes.card),
        contentAlignment = Alignment.Center,
    ) {
        // Decorative: the neighbouring name already identifies the item.
        ShopItemArtwork(
            assetKey = assetKey,
            contentDescription = null,
            testTag = "art_$itemId",
            expand = true,
            modifier = Modifier.size(size).padding(AsaSpacing.xs),
        )
    }
}

@Composable
private fun CornerCard(
    tag: String,
    assetKey: String,
    itemId: String,
    stacked: Boolean,
    modifier: Modifier,
    /** Pinned to the bottom of a stacked card so grid neighbours line up. */
    footer: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clayLip(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f), AsaShapes.card)
            .testTag(tag),
        shape = AsaShapes.card,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        if (stacked) {
            Column(
                Modifier.fillMaxHeight().padding(AsaSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(Wp5Layout.stackedArtwork + AsaSpacing.md)
                        .background(AsaDesign.colors.surfaceRaised, AsaShapes.card),
                    contentAlignment = Alignment.Center,
                ) {
                    // Decorative: the neighbouring name already identifies the item.
                    ShopItemArtwork(
                        assetKey = assetKey,
                        contentDescription = null,
                        testTag = "art_$itemId",
                        expand = true,
                        modifier = Modifier.size(Wp5Layout.stackedArtwork).padding(AsaSpacing.xs),
                    )
                }
                Column(
                    Modifier.fillMaxHeight().padding(horizontal = AsaSpacing.xxs),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs)) { content() }
                    Box(Modifier.padding(top = AsaSpacing.xs)) { footer() }
                }
            }
        } else {
            Row(Modifier.padding(AsaSpacing.md), horizontalArrangement = Arrangement.spacedBy(AsaSpacing.md)) {
                ItemArt(assetKey, itemId, Wp5Layout.rowArtwork)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs)) {
                    content()
                    footer()
                }
            }
        }
    }
}

@Composable
private fun ItemTitle(name: String, stacked: Boolean) {
    Text(
        text = name,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = if (stacked) Int.MAX_VALUE else 2,
        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
    )
}

@Composable
private fun ViewButton(
    itemId: String,
    name: String,
    onOpen: (String) -> Unit,
    focusRequester: FocusRequester?,
) {
    val description = stringResource(Res.string.wp5_view_item_description, name)
    AsaSecondaryButton(
        label = stringResource(Res.string.wp5_view_item),
        onClick = { onOpen(itemId) },
        modifier = Modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .testTag("view_$itemId")
            .semantics { contentDescription = description },
    )
}

@Composable
fun CornerShopItemCard(
    item: ShopItem,
    equipment: CompanionEquipment,
    stacked: Boolean,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    /** Null while loading: no shortfall is shown rather than a guessed one. */
    balance: Long? = null,
) {
    val equipped = isEquippedIn(item.id, item.type, equipment)
    val ownedDurable = !item.isConsumable && item.ownedQuantity >= 1L
    CornerCard(
        "item_${item.id}",
        item.assetKey,
        item.id,
        stacked,
        modifier,
        footer = { ViewButton(item.id, item.name, onOpen, focusRequester) },
    ) {
        ItemTitle(item.name, stacked)
        Text(typeLabel(item.type), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        PriceChip(item.id, item.price)
        OwnershipLine(
            text = ownershipLabel(item.id, item.type, item.ownedQuantity, equipped, equipment),
            confirmed = equipped || ownedDurable,
        )
        if (balance != null && !ownedDurable && balance < item.price) Shortfall(item.id, balance, item.price)
    }
}

@Composable
private fun PriceChip(itemId: String, price: Long) {
    val description = stringResource(Res.string.wp5_price, price.toString())
    // Gold pill like the balance; read as "Giá: N xu" so the dropped label is not lost to TalkBack.
    Row(
        modifier = Modifier
            .background(AsaDesign.colors.warning.container, AsaShapes.chip)
            .padding(start = AsaSpacing.xxs, end = AsaSpacing.xs, top = 2.dp, bottom = 2.dp)
            .testTag("price_$itemId")
            .clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AsaSpacing.xxs),
    ) {
        Image(painter = painterResource(artDrawable("icon_asa_coin_256")), contentDescription = null, modifier = Modifier.size(20.dp))
        Text(
            text = stringResource(Res.string.shop_price, price.toString()),
            style = MaterialTheme.typography.titleSmall,
            color = AsaDesign.colors.warning.onContainer,
        )
    }
}

@Composable
private fun Shortfall(itemId: String, balance: Long, price: Long) {
    Column(Modifier.testTag("shortfall_$itemId"), verticalArrangement = Arrangement.spacedBy(AsaSpacing.xxs)) {
        Text(
            stringResource(Res.string.wp5_missing_coins, (price - balance).toString()),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // The line above says it in words; the bar only shows how close.
        val progress = if (price > 0L) (balance.coerceAtLeast(0L).toFloat() / price).coerceIn(0f, 1f) else 1f
        Box(
            Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clearAndSetSemantics {}
                .background(MaterialTheme.colorScheme.surfaceVariant, AsaShapes.chip),
        ) {
            Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(AsaDesign.colors.warning.foreground, AsaShapes.chip))
        }
    }
}

@Composable
fun CornerOwnedItemRow(
    item: InventoryItem,
    canUse: Boolean,
    busy: Boolean,
    stacked: Boolean,
    onOpen: (String) -> Unit,
    onUse: (String) -> Unit,
    modifier: Modifier = Modifier,
    equipment: CompanionEquipment? = null,
    busyAction: String? = null,
    onOpenShopFood: () -> Unit = {},
    focusRequester: FocusRequester? = null,
) {
    val action = cornerUseAction(item.type)
    CornerCard("owned_${item.itemId}", item.assetKey, item.itemId, stacked, modifier) {
        ItemTitle(item.name, stacked)
        Text(typeLabel(item.type), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OwnershipLine(
            text = ownershipLabel(item.itemId, item.type, item.quantity, item.equipped, equipment),
            confirmed = item.equipped,
        )
        val description = action?.let { stringResource(Res.string.wp5_use_description, useLabel(it), item.name) }
        when {
            action == null -> Text(
                stringResource(Res.string.wp5_unsupported_use),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            action == CornerUseAction.Eat && item.quantity < 1L -> {
                Text(stringResource(Res.string.wp5_out_of_stock), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                AsaSecondaryButton(
                    label = stringResource(Res.string.wp5_open_shop_food),
                    onClick = onOpenShopFood,
                    modifier = Modifier.fillMaxWidth().testTag("shop_food_${item.itemId}"),
                )
            }
            action == CornerUseAction.Eat -> AsaPrimaryButton(
                label = useLabel(action),
                onClick = { onUse(item.itemId) },
                enabled = canUse,
                loading = busy && busyAction == InventoryViewModel.ACTION_CONSUME,
                loadingLabel = stringResource(Res.string.wp5_eating),
                modifier = Modifier.fillMaxWidth().testTag("consume_${item.itemId}").semantics { contentDescription = description!! },
            )
            item.equipped -> Unit
            else -> {
                if (io.github.tavantuan24.asalife.platform.Live2DModelRegistry.isLive2DOnlyOutfit(item.assetKey)) {
                    AsaStatusMessage(
                        text = stringResource(Res.string.xanhsm_live2d_note),
                        tone = AsaMessageTone.Info,
                        modifier = Modifier.testTag("live2d_note_${item.itemId}"),
                    )
                }
                if (itemRequiresSprite(item.itemId, item.type, item.assetKey)) {
                    // Shown before the user can apply the wearable, in both renderer modes.
                    AsaStatusMessage(
                        text = stringResource(Res.string.wp5_sprite_explanation),
                        tone = AsaMessageTone.Info,
                        modifier = Modifier.testTag("sprite_note_${item.itemId}"),
                    )
                }
                AsaPrimaryButton(
                    label = useLabel(action),
                    onClick = { onUse(item.itemId) },
                    enabled = canUse,
                    loading = busy && busyAction == InventoryViewModel.ACTION_EQUIP,
                    loadingLabel = stringResource(Res.string.wp5_using),
                    modifier = Modifier.fillMaxWidth().testTag("equip_${item.itemId}").semantics { contentDescription = description!! },
                )
            }
        }
        ViewButton(item.itemId, item.name, onOpen, focusRequester)
    }
}

fun LazyListScope.cornerShopItems(
    state: ShopUiState.Content,
    stacked: Boolean,
    onOpen: (String) -> Unit,
    focusRequesters: (String) -> FocusRequester? = { null },
) {
    val visible = state.visibleItems()
    if (stacked) {
        items(visible.size, key = { "shop_" + visible[it].id }) { index ->
            val item = visible[index]
            CornerShopItemCard(
                item = item,
                equipment = state.equipment,
                stacked = true,
                onOpen = onOpen,
                focusRequester = focusRequesters(item.id),
                balance = state.balance,
                modifier = Modifier.padding(horizontal = AsaSpacing.md, vertical = Wp5Layout.itemGap / 2),
            )
        }
        return
    }
    val rows = visible.chunked(2)
    items(rows.size, key = { "shop_" + rows[it].first().id }) { index ->
        Row(
            Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max)
                .padding(horizontal = AsaSpacing.md, vertical = Wp5Layout.itemGap / 2),
            horizontalArrangement = Arrangement.spacedBy(AsaSpacing.sm),
        ) {
            rows[index].forEach { item ->
                CornerShopItemCard(
                    item = item,
                    equipment = state.equipment,
                    stacked = true,
                    onOpen = onOpen,
                    focusRequester = focusRequesters(item.id),
                    balance = state.balance,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
            if (rows[index].size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

fun LazyListScope.cornerOwnedItems(
    state: InventoryUiState.Content,
    mutationsBlocked: Boolean,
    stacked: Boolean,
    onOpen: (String) -> Unit,
    onEquip: (String) -> Unit,
    onConsume: (String) -> Unit,
    onOpenShopFood: () -> Unit = {},
    focusRequesters: (String) -> FocusRequester? = { null },
) {
    val visible = state.visibleItems()
    items(visible.size, key = { "owned_" + visible[it].itemId }) { index ->
        val item = visible[index]
        val food = item.type == ItemType.FOOD
        CornerOwnedItemRow(
            item = item,
            canUse = !mutationsBlocked && if (food) state.canConsume(item) else state.canEquip(item),
            busy = state.busyItemId == item.itemId,
            busyAction = state.busyAction,
            stacked = stacked,
            onOpen = onOpen,
            onUse = if (food) onConsume else onEquip,
            equipment = state.equipment,
            onOpenShopFood = onOpenShopFood,
            focusRequester = focusRequesters(item.itemId),
            modifier = Modifier.padding(horizontal = AsaSpacing.md, vertical = Wp5Layout.itemGap / 2),
        )
    }
}
