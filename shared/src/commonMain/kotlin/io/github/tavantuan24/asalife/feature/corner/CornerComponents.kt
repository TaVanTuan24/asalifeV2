package io.github.tavantuan24.asalife.feature.corner

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import io.github.tavantuan24.asalife.app.components.AsaMotionSpec
import io.github.tavantuan24.asalife.app.components.rememberMotionOn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.style.TextOverflow
import io.github.tavantuan24.asalife.resources.shop_food_count
import io.github.tavantuan24.asalife.resources.wp5_tile_selected
import io.github.tavantuan24.asalife.resources.wp5_trying_on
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
import io.github.tavantuan24.asalife.domain.model.ShopSeeds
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
import io.github.tavantuan24.asalife.resources.wp5_buy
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
import io.github.tavantuan24.asalife.resources.wp5_using
import io.github.tavantuan24.asalife.resources.wp5_view_item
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
                    text = stringResource(Res.string.coin_balance, io.github.tavantuan24.asalife.app.components.animatedCount(balance).toString()),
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

@Composable
fun CornerCategoryFilter(
    selected: ShopCategory,
    onSelect: (ShopCategory) -> Unit,
    modifier: Modifier = Modifier,
) {
    // One scrolling row: wrapping chips pushed the items below the fold.
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = AsaSpacing.md).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
    ) {
        ShopCategory.entries.forEach { category ->
            AsaChoiceChip(
                label = categoryLabel(category),
                selected = selected == category,
                onClick = { onSelect(category) },
                // Intrinsic width: the chip label is weighted, which collapses under an unbounded scrolling row.
                modifier = Modifier.width(IntrinsicSize.Max).testTag("category_" + category.name),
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

/** The fitting room: Asa in her room, wearing whatever item is picked below. */
@Composable
fun FittingStage(
    equipment: CompanionEquipment?,
    character: AsaPresentationState,
    tryingOn: Boolean,
    onTapAsa: () -> Unit,
    motionAllowed: Boolean,
    modifier: Modifier = Modifier,
    compactHeight: Boolean = false,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs)) {
        // The reaction line stays readable as text above the stage.
        character.bubbleLine?.let { DialogueBubble(it) }
        if (equipment == null) {
            // Never fall back to the default outfit while the saved look is unknown.
            AsaStatusMessage(text = stringResource(Res.string.wp5_loading), tone = AsaMessageTone.Info)
            return@Column
        }
        Box(
            Modifier
                .fillMaxWidth()
                .clip(AsaShapes.card)
                .background(AsaDesign.colors.surfaceRaised)
                .testTag("corner_preview"),
        ) {
            // Trying something on crossfades Asa from the old look to the new one.
            Crossfade(targetState = equipment, animationSpec = AsaMotionSpec.spec(rememberMotionOn()), label = "fitting") { equipment ->
            AsaCharacterStage(
                presentation = character,
                outfitAssetKey = equipment.outfitAssetKey,
                accessoryAssetKey = equipment.accessoryAssetKey,
                decorationAssetKey = null,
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
            )
            }
            if (tryingOn) {
                Text(
                    text = stringResource(Res.string.wp5_trying_on),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(AsaSpacing.sm)
                        .background(MaterialTheme.colorScheme.surface, AsaShapes.chip)
                        .padding(horizontal = AsaSpacing.sm, vertical = AsaSpacing.xxs)
                        .testTag("corner_trying_on"),
                )
            }
        }
    }
}

@Composable
private fun CornerTile(
    tag: String,
    itemId: String,
    name: String,
    assetKey: String,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier,
    topBadge: (@Composable () -> Unit)? = null,
    bottomBadge: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val selectedLabel = stringResource(Res.string.wp5_tile_selected)
    val motionOn = rememberMotionOn()
    // Picking a tile gives it a small press-and-settle; a badge that newly appears pops in.
    val pick = remember { Animatable(1f) }
    val pop = remember { Animatable(1f) }
    val hasBadge = topBadge != null
    var lastSelected by remember(itemId) { mutableStateOf(selected) }
    var lastBadge by remember(itemId) { mutableStateOf(hasBadge) }
    LaunchedEffect(selected) {
        if (selected && !lastSelected && motionOn) {
            pick.snapTo(0.94f)
            pick.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium))
        }
        lastSelected = selected
    }
    LaunchedEffect(hasBadge) {
        if (hasBadge && !lastBadge && motionOn) {
            pop.snapTo(0.3f)
            pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow))
        }
        lastBadge = hasBadge
    }
    Surface(
        selected = selected,
        onClick = onSelect,
        modifier = modifier
            .graphicsLayer {
                scaleX = pick.value
                scaleY = pick.value
            }
            .semantics { if (selected) stateDescription = selectedLabel }
            .testTag(tag),
        shape = AsaShapes.card,
        color = scheme.surface,
        border = BorderStroke(if (selected) 3.dp else 1.dp, if (selected) scheme.primary else AsaDesign.colors.divider),
    ) {
        Column(Modifier.padding(AsaSpacing.xs), verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .background(AsaDesign.colors.surfaceRaised, AsaShapes.card),
                contentAlignment = Alignment.Center,
            ) {
                // Decorative: the name below identifies the item.
                ShopItemArtwork(
                    assetKey = assetKey,
                    contentDescription = null,
                    testTag = "art_$itemId",
                    expand = true,
                    modifier = Modifier.fillMaxSize().padding(AsaSpacing.xs),
                )
                topBadge?.let {
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(AsaSpacing.xxs)
                            .graphicsLayer {
                                scaleX = pop.value
                                scaleY = pop.value
                            },
                    ) { it() }
                }
                bottomBadge?.let { Box(Modifier.align(Alignment.BottomCenter).padding(AsaSpacing.xxs)) { it() } }
            }
            Text(
                text = name,
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = AsaSpacing.xxs),
            )
        }
    }
}

@Composable
private fun WornBadge() {
    Box(
        Modifier.size(24.dp).background(AsaDesign.colors.success.foreground, CircleShape),
        contentAlignment = Alignment.Center,
    ) { CheckMark(AsaDesign.colors.success.onForeground, Modifier.size(14.dp)) }
}

@Composable
private fun TextBadge(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        modifier = Modifier
            .background(MaterialTheme.colorScheme.surface, AsaShapes.chip)
            .padding(horizontal = AsaSpacing.xs, vertical = 2.dp),
    )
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
        Image(painter = painterResource(artDrawable("icon_asa_coin_256")), contentDescription = null, modifier = Modifier.size(18.dp))
        Text(
            text = stringResource(Res.string.shop_price, price.toString()),
            style = MaterialTheme.typography.labelLarge,
            color = AsaDesign.colors.warning.onContainer,
            maxLines = 1,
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

private fun <T> LazyListScope.cornerGrid(
    keyPrefix: String,
    items: List<T>,
    id: (T) -> String,
    columns: Int,
    tile: @Composable (T, Modifier) -> Unit,
) {
    val rows = items.chunked(columns)
    items(rows.size, key = { keyPrefix + id(rows[it].first()) }) { index ->
        Row(
            Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max)
                .padding(horizontal = AsaSpacing.md, vertical = Wp5Layout.itemGap / 2),
            horizontalArrangement = Arrangement.spacedBy(AsaSpacing.sm),
        ) {
            rows[index].forEach { tile(it, Modifier.weight(1f).fillMaxHeight()) }
            repeat(columns - rows[index].size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

fun LazyListScope.cornerShopTiles(
    state: ShopUiState.Content,
    columns: Int,
    selectedId: String?,
    onSelect: (String) -> Unit,
) = cornerGrid("shop_", state.visibleItems(), { it.id }, columns) { item, modifier ->
    val ownedDurable = !item.isConsumable && item.ownedQuantity >= 1L
    CornerTile(
        tag = "item_${item.id}",
        itemId = item.id,
        name = item.name,
        assetKey = item.assetKey,
        selected = item.id == selectedId,
        onSelect = { onSelect(item.id) },
        modifier = modifier,
        topBadge = if (isEquippedIn(item.id, item.type, state.equipment)) ({ WornBadge() }) else null,
        bottomBadge = if (ownedDurable) ({ TextBadge(stringResource(Res.string.wp5_owned)) }) else ({ PriceChip(item.id, item.price) }),
    )
}

fun LazyListScope.cornerOwnedTiles(
    state: InventoryUiState.Content,
    columns: Int,
    selectedId: String?,
    onSelect: (String) -> Unit,
) = cornerGrid("owned_", state.visibleItems(), { it.itemId }, columns) { item, modifier ->
    CornerTile(
        tag = "owned_${item.itemId}",
        itemId = item.itemId,
        name = item.name,
        assetKey = item.assetKey,
        selected = item.itemId == selectedId,
        onSelect = { onSelect(item.itemId) },
        modifier = modifier,
        topBadge = if (item.equipped) ({ WornBadge() }) else null,
        bottomBadge = if (item.type == ItemType.FOOD) ({ TextBadge(stringResource(Res.string.shop_food_count, item.quantity.toString())) }) else null,
    )
}

@Composable
private fun ActionBarFrame(name: String, modifier: Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth().testTag("corner_action_bar"),
        shape = AsaShapes.sheet,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 8.dp,
    ) {
        Column(
            Modifier.padding(horizontal = AsaSpacing.md, vertical = AsaSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("corner_action_name"),
            )
            content()
        }
    }
}

@Composable
private fun ViewButton(
    itemId: String,
    label: String,
    primary: Boolean,
    onOpen: (String) -> Unit,
    focusRequester: FocusRequester?,
    modifier: Modifier,
) {
    val tagged = modifier
        .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
        .testTag("view_$itemId")
    if (primary) {
        AsaPrimaryButton(label = label, onClick = { onOpen(itemId) }, modifier = tagged)
    } else {
        AsaSecondaryButton(label = label, onClick = { onOpen(itemId) }, modifier = tagged)
    }
}

/** Shop section: buying always goes through the details sheet, which confirms the price. */
@Composable
fun CornerShopActionBar(
    item: ShopItem,
    equipment: CompanionEquipment,
    balance: Long?,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
) {
    val equipped = isEquippedIn(item.id, item.type, equipment)
    val ownedDurable = !item.isConsumable && item.ownedQuantity >= 1L
    ActionBarFrame(item.name, modifier) {
        OwnershipLine(
            text = ownershipLabel(item.id, item.type, item.ownedQuantity, equipped, equipment),
            confirmed = equipped || ownedDurable,
        )
        if (balance != null && !ownedDurable && balance < item.price) Shortfall(item.id, balance, item.price)
        val buyable = !ownedDurable && item.price > 0L
        ViewButton(
            itemId = item.id,
            label = if (buyable) stringResource(Res.string.wp5_buy, item.price.toString()) else stringResource(Res.string.wp5_view_item),
            primary = buyable,
            onOpen = onOpen,
            focusRequester = focusRequester,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun CornerOwnedActionBar(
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
    ActionBarFrame(item.name, modifier) {
        OwnershipLine(
            text = ownershipLabel(item.itemId, item.type, item.quantity, item.equipped, equipment),
            confirmed = item.equipped,
        )
        val description = action?.let { stringResource(Res.string.wp5_use_description, useLabel(it), item.name) }
        val wearPending = action != null && action != CornerUseAction.Eat && !item.equipped
        val outOfFood = action == CornerUseAction.Eat && item.quantity < 1L
        if (action == null) {
            Text(stringResource(Res.string.wp5_unsupported_use), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (outOfFood) {
            Text(stringResource(Res.string.wp5_out_of_stock), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
        if (wearPending && itemRequiresSprite(item.itemId, item.type, item.assetKey)) {
            // Shown before the user can apply the wearable, in both renderer modes.
            AsaStatusMessage(
                text = stringResource(Res.string.wp5_sprite_explanation),
                tone = AsaMessageTone.Info,
                modifier = Modifier.testTag("sprite_note_${item.itemId}"),
            )
        }
        val primary: (@Composable (Modifier) -> Unit)? = when {
            outOfFood -> { m ->
                AsaSecondaryButton(
                    label = stringResource(Res.string.wp5_open_shop_food),
                    onClick = onOpenShopFood,
                    modifier = m.testTag("shop_food_${item.itemId}"),
                )
            }
            action == CornerUseAction.Eat -> { m ->
                AsaPrimaryButton(
                    label = useLabel(action),
                    onClick = { onUse(item.itemId) },
                    enabled = canUse,
                    loading = busy && busyAction == InventoryViewModel.ACTION_CONSUME,
                    loadingLabel = stringResource(Res.string.wp5_eating),
                    modifier = m.testTag("consume_${item.itemId}").semantics { contentDescription = description!! },
                )
            }
            wearPending -> { m ->
                AsaPrimaryButton(
                    label = useLabel(action!!),
                    onClick = { onUse(item.itemId) },
                    enabled = canUse,
                    loading = busy && busyAction == InventoryViewModel.ACTION_EQUIP,
                    loadingLabel = stringResource(Res.string.wp5_using),
                    modifier = m.testTag("equip_${item.itemId}").semantics { contentDescription = description!! },
                )
            }
            else -> null
        }
        val view: @Composable (Modifier) -> Unit = { m ->
            ViewButton(item.itemId, stringResource(Res.string.wp5_view_item), primary = false, onOpen = onOpen, focusRequester = focusRequester, modifier = m)
        }
        when {
            primary == null -> view(Modifier.fillMaxWidth())
            stacked -> {
                primary(Modifier.fillMaxWidth())
                view(Modifier.fillMaxWidth())
            }
            else -> Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(AsaSpacing.xs)) {
                primary(Modifier.weight(1.4f).fillMaxHeight())
                view(Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}
