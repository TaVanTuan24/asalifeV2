package io.github.tavantuan24.asalife.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.art.AsaReactionPhase
import io.github.tavantuan24.asalife.app.theme.Wp5Layout
import io.github.tavantuan24.asalife.domain.model.CompanionEquipment
import io.github.tavantuan24.asalife.domain.model.ShopSnapshot
import io.github.tavantuan24.asalife.feature.corner.CornerCategoryFilter
import io.github.tavantuan24.asalife.feature.corner.CornerHeading
import io.github.tavantuan24.asalife.feature.corner.CornerPreview
import io.github.tavantuan24.asalife.feature.corner.CornerSectionFilter
import io.github.tavantuan24.asalife.feature.corner.CornerSelection
import io.github.tavantuan24.asalife.feature.corner.ItemDetailSheet
import io.github.tavantuan24.asalife.feature.corner.PurchaseResultMessage
import io.github.tavantuan24.asalife.feature.corner.cornerItemDetails
import io.github.tavantuan24.asalife.feature.corner.cornerOwnedItems
import io.github.tavantuan24.asalife.feature.corner.cornerShopItems
import io.github.tavantuan24.asalife.feature.corner.inventoryEquipment
import io.github.tavantuan24.asalife.feature.home.AsaPresentationState
import io.github.tavantuan24.asalife.feature.inventory.InventoryNotice
import io.github.tavantuan24.asalife.feature.inventory.InventoryNoticeKind
import io.github.tavantuan24.asalife.feature.inventory.InventoryUiState
import io.github.tavantuan24.asalife.feature.onboarding.rememberReducedMotion
import io.github.tavantuan24.asalife.feature.shop.ShopCategory
import io.github.tavantuan24.asalife.feature.shop.ShopPurchaseState
import io.github.tavantuan24.asalife.feature.shop.ShopUiState
import io.github.tavantuan24.asalife.feature.shop.isUnresolved
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.retry
import io.github.tavantuan24.asalife.resources.wp5_checking_purchase
import io.github.tavantuan24.asalife.resources.wp5_consume_pending
import io.github.tavantuan24.asalife.resources.wp5_consumed
import io.github.tavantuan24.asalife.resources.wp5_equipped
import io.github.tavantuan24.asalife.resources.wp5_invalid_operation
import io.github.tavantuan24.asalife.resources.wp5_loading
import io.github.tavantuan24.asalife.resources.wp5_open_shop
import io.github.tavantuan24.asalife.resources.wp5_open_shop_decor
import io.github.tavantuan24.asalife.resources.wp5_open_shop_food
import io.github.tavantuan24.asalife.resources.wp5_open_shop_wearables
import io.github.tavantuan24.asalife.resources.wp5_out_of_stock
import io.github.tavantuan24.asalife.resources.wp5_owned_empty
import io.github.tavantuan24.asalife.resources.wp5_owned_empty_decor
import io.github.tavantuan24.asalife.resources.wp5_owned_empty_food
import io.github.tavantuan24.asalife.resources.wp5_owned_empty_wearables
import io.github.tavantuan24.asalife.resources.wp5_purchase_pending
import io.github.tavantuan24.asalife.resources.wp5_read_error
import io.github.tavantuan24.asalife.resources.wp5_retained_preview
import io.github.tavantuan24.asalife.resources.wp5_save_error
import io.github.tavantuan24.asalife.resources.wp5_shop_category_empty
import io.github.tavantuan24.asalife.resources.wp5_shop_empty
import io.github.tavantuan24.asalife.resources.wp5_unavailable
import io.github.tavantuan24.asalife.resources.wp5_unsupported_use
import org.jetbrains.compose.resources.stringResource

/**
 * The one Góc Asa surface. It only presents the two entry-scoped view models'
 * state and forwards commands; it owns no transaction.
 */
@Composable
fun AsaCornerHost(
    selection: CornerSelection,
    shopState: ShopUiState,
    inventoryState: InventoryUiState,
    purchaseState: ShopPurchaseState,
    inventoryMutationsBlocked: Boolean,
    character: AsaPresentationState?,
    onSelectionChange: (CornerSelection) -> Unit,
    onBuy: (String) -> Unit,
    onEquip: (String) -> Unit,
    onConsume: (String) -> Unit,
    onRetryShop: () -> Unit,
    onRetryInventory: () -> Unit,
    onTapAsa: () -> Unit,
    onOpenSmallTasks: (() -> Unit)?,
    motionAllowed: Boolean,
    modifier: Modifier = Modifier,
    retainedShop: ShopSnapshot? = null,
    retainedInventory: ShopSnapshot? = null,
    onClearPurchaseFeedback: () -> Unit = {},
    showSections: Boolean = true,
    savedScroll: (String) -> CornerScroll? = { null },
    onScrolled: (String, CornerScroll) -> Unit = { _, _ -> },
) {
    val reducedMotion = rememberReducedMotion()
    val holder = rememberSaveableStateHolder()
    val focusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    var returnFocusTo by remember { mutableStateOf<String?>(null) }
    var scrollToOwned by remember { mutableStateOf<String?>(null) }
    val detailId = selection.detailItemId
    val blockedForOwned = inventoryMutationsBlocked || purchaseState.isUnresolved

    fun openDetails(id: String) {
        onClearPurchaseFeedback()
        returnFocusTo = id
        onSelectionChange(selection.copy(detailItemId = id))
    }

    fun dismissDetail(next: CornerSelection) {
        if (returnFocusTo == null) returnFocusTo = detailId
        onSelectionChange(next)
    }

    BoxWithConstraints(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).testTag("corner_root")) {
        val fontScale = LocalDensity.current.fontScale
        val contentWidth = maxWidth - AsaSpacing.md * 2
        val stacked = fontScale >= Wp5Layout.stackedFontScale || contentWidth < Wp5Layout.stackedBelowWidth
        val roomy = fontScale < Wp5Layout.stackedFontScale && maxHeight >= Wp5Layout.shortContentHeight
        val expanded = selection.previewExpanded ?: (roomy && character?.animation?.phase == AsaReactionPhase.EATING)
        val live = liveEquipment(shopState, inventoryState)
        val equipment = live ?: retainedInventory?.equipment ?: retainedShop?.equipment
        val showingRetained = live == null && equipment != null
        val balance = (shopState as? ShopUiState.Content)?.balance
            ?: (inventoryState as? InventoryUiState.Content)?.balance
            ?: (inventoryState as? InventoryUiState.Empty)?.balance
            ?: (shopState as? ShopUiState.Empty)?.balance
        val listKey = "${selection.section.name}_${selection.category.name}"
        val sheetOpen = detailId != null

        holder.SaveableStateProvider(listKey) {
            val listState = rememberLazyListState()
            // After process death the restored position arrives before the rows do: the first layout with only
            // the header clamps it to the top. Keep the saved index until matching content is laid out, then
            // apply it once. A shorter settled list is clamped once. A real user scroll cancels the pending
            // target; the loading clamp is not a scroll and is not written back over the saved position.
            val target = remember(listKey) {
                if (listState.firstVisibleItemIndex != 0 || listState.firstVisibleItemScrollOffset != 0) {
                    CornerScroll(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
                } else {
                    savedScroll(listKey)
                }
            }
            // Loading and a read error are short stand-ins. Clamping either one would
            // write that position over the saved index, and a later retry could not get it back.
            val catalogReady = when (selection.section) {
                CornerSection.Shop -> shopState is ShopUiState.Content || shopState is ShopUiState.Empty
                CornerSection.Owned -> inventoryState is InventoryUiState.Content || inventoryState is InventoryUiState.Empty
            }
            var settled by remember(listKey) { mutableStateOf(target == null) }
            var applyingRestore by remember(listKey) { mutableStateOf(false) }
            LaunchedEffect(listKey, catalogReady) {
                val goal = target ?: return@LaunchedEffect
                if (settled) return@LaunchedEffect
                snapshotFlow { listState.isScrollInProgress to listState.layoutInfo.totalItemsCount }
                    .collect { (scrolling, count) ->
                        if (settled || applyingRestore) return@collect
                        if (scrolling) {
                            settled = true
                            return@collect
                        }
                        if (!catalogReady || count <= 0) return@collect
                        applyingRestore = true
                        try {
                            val laidOut = listState.layoutInfo.totalItemsCount
                            if (laidOut > goal.index) {
                                val atTarget = listState.firstVisibleItemIndex == goal.index &&
                                    listState.firstVisibleItemScrollOffset == goal.offset
                                if (!atTarget) listState.scrollToItem(goal.index, goal.offset)
                                settled = true
                            } else {
                                // The first non-loading layout can still be the short loading list.
                                // One more frame distinguishes that from a settled shorter catalog.
                                withFrameNanos { }
                                if (listState.isScrollInProgress) {
                                    settled = true
                                    return@collect
                                }
                                val again = listState.layoutInfo.totalItemsCount
                                if (!catalogReady || again <= 0) return@collect
                                if (again > goal.index) {
                                    listState.scrollToItem(goal.index, goal.offset)
                                } else {
                                    listState.scrollToItem(again - 1, 0)
                                }
                                settled = true
                            }
                        } finally {
                            applyingRestore = false
                        }
                    }
            }
            LaunchedEffect(listState, listKey) {
                snapshotFlow { Triple(settled, listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset) }
                    .collect { (done, index, offset) -> if (done) onScrolled(listKey, CornerScroll(index, offset)) }
            }
            LaunchedEffect(scrollToOwned, inventoryState, selection.section) {
                val target = scrollToOwned ?: return@LaunchedEffect
                val content = inventoryState as? InventoryUiState.Content ?: return@LaunchedEffect
                if (selection.section != CornerSection.Owned) return@LaunchedEffect
                val index = content.visibleItems().indexOfFirst { it.itemId == target }
                val headerRows = if (character != null) HEADER_ROWS else HEADER_ROWS - 1
                if (index >= 0) listState.scrollToItem(headerRows + index)
                scrollToOwned = null
            }
            // Restored details never pass through openDetails, which is what normally records the
            // item. Capture that id when the sheet closes and focus the row once it is composed.
            // The catalogue may still be loading, so the row can appear later.
            LaunchedEffect(detailId) {
                if (detailId != null) return@LaunchedEffect
                val itemId = returnFocusTo ?: return@LaunchedEffect
                snapshotFlow { listState.layoutInfo.visibleItemsInfo.map { it.key } }
                    .collect {
                        if (returnFocusTo != itemId) return@collect
                        val requester = focusRequesters[itemId] ?: return@collect
                        if (runCatching { requester.requestFocus() }.getOrNull() == true) {
                            returnFocusTo = null
                            return@collect
                        }
                        withFrameNanos { }
                        if (returnFocusTo == itemId && runCatching { requester.requestFocus() }.getOrNull() == true) {
                            returnFocusTo = null
                        }
                    }
            }
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(bottom = AsaSpacing.lg),
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (sheetOpen) Modifier.clearAndSetSemantics { } else Modifier)
                    .testTag(if (selection.section == CornerSection.Owned) "owned_list" else "shop_list"),
            ) {
                item(key = "header") {
                    CornerHeading(balance, Modifier.padding(start = AsaSpacing.md, end = AsaSpacing.md, top = AsaSpacing.md))
                }
                if (character != null) item(key = "preview") {
                    Column(Modifier.padding(horizontal = AsaSpacing.md, vertical = AsaSpacing.sm)) {
                        CornerPreview(
                            equipment = equipment,
                            character = character,
                            expanded = expanded,
                            onExpandedChange = { onSelectionChange(selection.copy(previewExpanded = it)) },
                            onTapAsa = onTapAsa,
                            motionAllowed = motionAllowed && !reducedMotion && !sheetOpen,
                            compactHeight = !roomy,
                        )
                        if (showingRetained && expanded) {
                            AsaStatusMessage(stringResource(Res.string.wp5_retained_preview), AsaMessageTone.Info)
                        }
                    }
                }
                item(key = "sections") {
                    if (showSections) {
                        CornerSectionFilter(
                            selected = selection.section,
                            onSelect = { onSelectionChange(selection.copy(section = it)) },
                            modifier = Modifier.padding(horizontal = AsaSpacing.md, vertical = AsaSpacing.xs),
                        )
                    }
                }
                item(key = "categories") {
                    CornerCategoryFilter(
                        selected = selection.category,
                        onSelect = { onSelectionChange(selection.copy(category = it)) },
                        modifier = Modifier.padding(horizontal = AsaSpacing.md, vertical = AsaSpacing.xs),
                    )
                }
                item(key = "notice") {
                    Notices(
                        section = selection.section,
                        purchaseState = purchaseState,
                        inventoryState = inventoryState,
                        sheetOpen = sheetOpen,
                        onRetryShop = onRetryShop,
                        onRetryInventory = onRetryInventory,
                    )
                }
                when (selection.section) {
                    CornerSection.Shop -> shopRows(
                        state = (shopState as? ShopUiState.Content)?.copy(selectedCategory = selection.category) ?: shopState,
                        stacked = stacked,
                        onOpen = ::openDetails,
                        onRetry = onRetryShop,
                        focusRequesters = { id -> focusRequesters.getOrPut(id) { FocusRequester() } },
                    )
                    CornerSection.Owned -> ownedRows(
                        state = (inventoryState as? InventoryUiState.Content)?.copy(selectedCategory = selection.category) ?: inventoryState,
                        blocked = blockedForOwned,
                        stacked = stacked,
                        category = selection.category,
                        onOpen = ::openDetails,
                        onEquip = onEquip,
                        onConsume = onConsume,
                        onRetry = onRetryInventory,
                        onOpenShop = { category -> onSelectionChange(selection.copy(section = CornerSection.Shop, category = category)) },
                        focusRequesters = { id -> focusRequesters.getOrPut(id) { FocusRequester() } },
                    )
                }
            }
        }

        if (detailId != null) {
            ItemDetailSheet(
                details = cornerItemDetails(detailId, shopState, inventoryState, inventoryMutationsBlocked),
                loading = shopState is ShopUiState.Loading || inventoryState is InventoryUiState.Loading,
                purchaseState = purchaseState,
                onBuy = onBuy,
                onOpenOwned = { id ->
                    onClearPurchaseFeedback()
                    scrollToOwned = id
                    dismissDetail(selection.copy(section = CornerSection.Owned, detailItemId = null))
                },
                onOpenSmallTasks = onOpenSmallTasks?.let { open ->
                    {
                        dismissDetail(selection.copy(detailItemId = null))
                        open()
                    }
                },
                onRetry = onRetryShop,
                onDismiss = { dismissDetail(selection.copy(detailItemId = null)) },
            )
        }
    }
}

/** Rows before the first item: header, preview, sections, categories, notice. */
private const val HEADER_ROWS = 5

private fun liveEquipment(shop: ShopUiState, inventory: InventoryUiState): CompanionEquipment? =
    inventoryEquipment(inventory) ?: (shop as? ShopUiState.Content)?.equipment

@Composable
private fun Notices(
    section: CornerSection,
    purchaseState: ShopPurchaseState,
    inventoryState: InventoryUiState,
    sheetOpen: Boolean,
    onRetryShop: () -> Unit,
    onRetryInventory: () -> Unit,
) {
    val inventoryPending = when (inventoryState) {
        is InventoryUiState.Content -> inventoryState.pendingConsumption
        is InventoryUiState.Empty -> inventoryState.pendingConsumption
        is InventoryUiState.Error -> inventoryState.reconciliationPending
        InventoryUiState.Loading -> false
    }
    val notice = when (inventoryState) {
        is InventoryUiState.Content -> inventoryState.message
        is InventoryUiState.Empty -> inventoryState.message
        else -> null
    }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = AsaSpacing.md, vertical = AsaSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
    ) {
        // Both unresolved operations stay visible in either section; each has its own retry.
        when {
            purchaseState is ShopPurchaseState.Checking && !purchaseState.reconciling -> {
                AsaStatusMessage(stringResource(Res.string.wp5_purchase_pending), AsaMessageTone.Info)
                AsaSecondaryButton(stringResource(Res.string.retry), onRetryShop, Modifier.fillMaxWidth().testTag("shop_pending_retry"))
            }
            purchaseState is ShopPurchaseState.Checking ->
                AsaStatusMessage(stringResource(Res.string.wp5_checking_purchase), AsaMessageTone.Info)
            purchaseState is ShopPurchaseState.Resolved && !sheetOpen && section == CornerSection.Shop ->
                PurchaseResultMessage(purchaseState.result)
        }
        if (inventoryPending) {
            AsaStatusMessage(stringResource(Res.string.wp5_consume_pending), AsaMessageTone.Info)
            AsaSecondaryButton(stringResource(Res.string.retry), onRetryInventory, Modifier.fillMaxWidth().testTag("inventory_pending_retry"))
        }
        if (notice != null && section == CornerSection.Owned) InventoryNoticeMessage(notice)
    }
}

@Composable
private fun InventoryNoticeMessage(notice: InventoryNotice) {
    val (text, tone) = when (notice.kind) {
        InventoryNoticeKind.CONSUMED -> stringResource(Res.string.wp5_consumed, notice.itemName) to AsaMessageTone.Success
        InventoryNoticeKind.EQUIPPED -> stringResource(Res.string.wp5_equipped, notice.itemName) to AsaMessageTone.Success
        InventoryNoticeKind.OUT_OF_STOCK -> stringResource(Res.string.wp5_out_of_stock) to AsaMessageTone.Warning
        InventoryNoticeKind.NOT_CONSUMABLE, InventoryNoticeKind.UNSUPPORTED ->
            stringResource(Res.string.wp5_unsupported_use) to AsaMessageTone.Warning
        InventoryNoticeKind.INVALID_ITEM, InventoryNoticeKind.NOT_OWNED ->
            stringResource(Res.string.wp5_unavailable) to AsaMessageTone.Error
        InventoryNoticeKind.INVALID_OPERATION -> stringResource(Res.string.wp5_invalid_operation) to AsaMessageTone.Error
        InventoryNoticeKind.ACTION_ERROR -> stringResource(Res.string.wp5_save_error) to AsaMessageTone.Error
    }
    AsaStatusMessage(text = text, tone = tone, announce = true, modifier = Modifier.testTag("wp5_result"))
}

private fun LazyListScope.stateRow(key: String, content: @Composable () -> Unit) {
    item(key = key) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = AsaSpacing.md, vertical = AsaSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
        ) { content() }
    }
}

private fun LazyListScope.shopRows(
    state: ShopUiState,
    stacked: Boolean,
    onOpen: (String) -> Unit,
    onRetry: () -> Unit,
    focusRequesters: (String) -> FocusRequester,
) {
    when (state) {
        ShopUiState.Loading -> stateRow("shop_loading") {
            AsaStatusMessage(stringResource(Res.string.wp5_loading), AsaMessageTone.Info)
        }
        ShopUiState.Error -> stateRow("shop_error") {
            AsaStatusMessage(stringResource(Res.string.wp5_read_error), AsaMessageTone.Error)
            AsaSecondaryButton(stringResource(Res.string.retry), onRetry, Modifier.fillMaxWidth().testTag("shop_retry"))
        }
        is ShopUiState.Empty -> stateRow("shop_empty") {
            AsaStatusMessage(stringResource(Res.string.wp5_shop_empty), AsaMessageTone.Info)
            AsaSecondaryButton(stringResource(Res.string.retry), onRetry, Modifier.fillMaxWidth().testTag("shop_retry"))
        }
        is ShopUiState.Content -> {
            if (state.visibleItems().isEmpty()) {
                stateRow("shop_category_empty") {
                    AsaStatusMessage(stringResource(Res.string.wp5_shop_category_empty), AsaMessageTone.Info)
                }
            }
            cornerShopItems(state, stacked, onOpen, focusRequesters)
        }
    }
}

private fun LazyListScope.ownedRows(
    state: InventoryUiState,
    blocked: Boolean,
    stacked: Boolean,
    category: ShopCategory,
    onOpen: (String) -> Unit,
    onEquip: (String) -> Unit,
    onConsume: (String) -> Unit,
    onRetry: () -> Unit,
    onOpenShop: (ShopCategory) -> Unit,
    focusRequesters: (String) -> FocusRequester,
) {
    when (state) {
        InventoryUiState.Loading -> stateRow("owned_loading") {
            AsaStatusMessage(stringResource(Res.string.wp5_loading), AsaMessageTone.Info)
        }
        is InventoryUiState.Error -> stateRow("owned_error") {
            AsaStatusMessage(stringResource(Res.string.wp5_read_error), AsaMessageTone.Error)
            AsaSecondaryButton(stringResource(Res.string.retry), onRetry, Modifier.fillMaxWidth().testTag("inventory_retry"))
        }
        is InventoryUiState.Empty -> stateRow("owned_empty") {
            EmptyOwned(ShopCategory.ALL, onOpenShop)
        }
        is InventoryUiState.Content -> {
            if (state.visibleItems().isEmpty()) {
                stateRow("owned_category_empty") { EmptyOwned(category, onOpenShop) }
            }
            cornerOwnedItems(
                state = state,
                mutationsBlocked = blocked,
                stacked = stacked,
                onOpen = onOpen,
                onEquip = onEquip,
                onConsume = onConsume,
                onOpenShopFood = { onOpenShop(ShopCategory.FOOD) },
                focusRequesters = focusRequesters,
            )
        }
    }
}

@Composable
private fun EmptyOwned(category: ShopCategory, onOpenShop: (ShopCategory) -> Unit) {
    val (message, action) = when (category) {
        ShopCategory.ALL -> Res.string.wp5_owned_empty to Res.string.wp5_open_shop
        ShopCategory.WEARABLES -> Res.string.wp5_owned_empty_wearables to Res.string.wp5_open_shop_wearables
        ShopCategory.FOOD -> Res.string.wp5_owned_empty_food to Res.string.wp5_open_shop_food
        ShopCategory.DECORATION -> Res.string.wp5_owned_empty_decor to Res.string.wp5_open_shop_decor
    }
    AsaStatusMessage(stringResource(message), AsaMessageTone.Info, Modifier.testTag("owned_empty_message"))
    AsaSecondaryButton(stringResource(action), { onOpenShop(category) }, Modifier.fillMaxWidth().testTag("owned_empty_open_shop"))
}

/** First visible row and its offset, stored per section and category list. */
data class CornerScroll(val index: Int, val offset: Int)
