package io.github.tavantuan24.asalife.feature.corner

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.components.AsaTextButton
import io.github.tavantuan24.asalife.app.theme.AsaDesign
import io.github.tavantuan24.asalife.app.theme.AsaShapes
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.app.theme.Wp5Layout
import io.github.tavantuan24.asalife.art.ShopItemArtwork
import io.github.tavantuan24.asalife.domain.model.ItemType
import io.github.tavantuan24.asalife.domain.model.PurchaseResult
import io.github.tavantuan24.asalife.feature.home.CloseOnBack
import io.github.tavantuan24.asalife.feature.shop.ShopPurchaseState
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.item_image_description
import io.github.tavantuan24.asalife.resources.xanhsm_live2d_note
import io.github.tavantuan24.asalife.resources.retry
import io.github.tavantuan24.asalife.resources.wp5_after_purchase
import io.github.tavantuan24.asalife.resources.wp5_already_owned
import io.github.tavantuan24.asalife.resources.wp5_available
import io.github.tavantuan24.asalife.resources.wp5_buy
import io.github.tavantuan24.asalife.resources.wp5_buying
import io.github.tavantuan24.asalife.resources.wp5_checking_purchase
import io.github.tavantuan24.asalife.resources.wp5_close_item
import io.github.tavantuan24.asalife.resources.wp5_insufficient
import io.github.tavantuan24.asalife.resources.wp5_invalid_operation
import io.github.tavantuan24.asalife.resources.wp5_loading
import io.github.tavantuan24.asalife.resources.wp5_open_owned
import io.github.tavantuan24.asalife.resources.wp5_open_tasks
import io.github.tavantuan24.asalife.resources.wp5_price
import io.github.tavantuan24.asalife.resources.wp5_purchase_pending
import io.github.tavantuan24.asalife.resources.wp5_purchase_success
import io.github.tavantuan24.asalife.resources.wp5_sprite_explanation
import io.github.tavantuan24.asalife.resources.wp5_unavailable
import org.jetbrains.compose.resources.stringResource

/**
 * In-layout modal: the host hides the list from accessibility while this is open,
 * and system Back closes it before navigation.
 */
@Composable
fun ItemDetailSheet(
    details: CornerItemDetails?,
    purchaseState: ShopPurchaseState,
    onBuy: (String) -> Unit,
    onOpenOwned: (String) -> Unit,
    onOpenSmallTasks: (() -> Unit)?,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
) {
    CloseOnBack(enabled = true, onBack = onDismiss)
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(AsaDesign.colors.scrim)
            // Tap outside closes; pointerInput adds no semantics, so TalkBack still reads each item.
            .pointerInput(onDismiss) { detectTapGestures { onDismiss() } },
    ) {
        val compact = LocalDensity.current.fontScale >= Wp5Layout.stackedFontScale || maxHeight < Wp5Layout.shortContentHeight
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = maxHeight * 0.92f)
                .background(MaterialTheme.colorScheme.surface, AsaShapes.sheet)
                // Swallow taps so only the scrim closes the sheet.
                .pointerInput(Unit) { detectTapGestures { } }
                .semantics { isTraversalGroup = true }
                .testTag("wp5_detail"),
        ) {
            val title: @Composable (Modifier) -> Unit = { titleModifier ->
                Text(
                    text = details?.name ?: stringResource(if (loading) Res.string.wp5_loading else Res.string.wp5_unavailable),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = titleModifier.padding(vertical = AsaSpacing.xs).semantics { heading() },
                )
            }
            val close: @Composable () -> Unit = {
                AsaTextButton(
                    label = stringResource(Res.string.wp5_close_item),
                    onClick = onDismiss,
                    modifier = Modifier.testTag("wp5_detail_close"),
                )
            }
            if (compact) {
                // Large text or a short screen: never squeeze the full title beside the close button.
                Column(Modifier.fillMaxWidth().padding(start = AsaSpacing.md, end = AsaSpacing.xs, top = AsaSpacing.xs)) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) { close() }
                    title(Modifier.fillMaxWidth().padding(end = AsaSpacing.xs))
                }
            } else {
                Row(
                    Modifier.fillMaxWidth().padding(start = AsaSpacing.md, end = AsaSpacing.xs, top = AsaSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    title(Modifier.weight(1f))
                    close()
                }
            }
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = AsaSpacing.md)
                    .testTag("wp5_detail_body"),
                verticalArrangement = Arrangement.spacedBy(AsaSpacing.sm),
            ) {
                // The outcome of this item's purchase comes first so it is read before the details.
                Feedback(details, purchaseState, onRetry)
                if (details == null && loading) {
                    // Restored before the first read: say so instead of calling the item unavailable.
                    AsaStatusMessage(text = stringResource(Res.string.wp5_loading), tone = AsaMessageTone.Info)
                } else if (details == null) {
                    AsaStatusMessage(text = stringResource(Res.string.wp5_unavailable), tone = AsaMessageTone.Error)
                } else {
                    DetailBody(details, compact)
                }
            }
            Column(
                Modifier.fillMaxWidth().padding(Wp5Layout.footerPadding).testTag("wp5_detail_action"),
                verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
            ) {
                if (!(details == null && loading)) Footer(details, purchaseState, onBuy, onOpenOwned, onOpenSmallTasks, onRetry)
            }
        }
    }
}

@Composable
private fun DetailBody(details: CornerItemDetails, compact: Boolean) {
    // The buying decision (price, balance, shortfall) comes before the decorative artwork.
    val price = details.price
    val durableOwned = details.type != ItemType.FOOD && details.quantity >= 1L
    if (price != null && !durableOwned) {
        Text(
            stringResource(Res.string.wp5_price, price.price.toString()),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.testTag("wp5_detail_price"),
        )
        when {
            price.afterPurchase != null -> {
                Text(stringResource(Res.string.wp5_available, price.available.toString()), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                Text(stringResource(Res.string.wp5_after_purchase, price.afterPurchase.toString()), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            }
            price.shortfall > 0L -> AsaStatusMessage(
                text = stringResource(Res.string.wp5_insufficient, price.available.toString(), price.shortfall.toString()),
                tone = AsaMessageTone.Warning,
                modifier = Modifier.testTag("wp5_shortfall"),
            )
            else -> AsaStatusMessage(text = stringResource(Res.string.wp5_unavailable), tone = AsaMessageTone.Error)
        }
    }
    Text(typeLabel(details.type), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    OwnershipLine(
        text = ownershipLabel(details.itemId, details.type, details.quantity, details.equipped, null).let { label ->
            if (details.equipped && details.type == ItemType.DECORATION && details.roomSlot != null) placedLabel(details.roomSlot) else label
        },
        confirmed = details.equipped || (details.type != ItemType.FOOD && details.quantity >= 1L),
    )
    if (details.requiresSprite) {
        AsaStatusMessage(text = stringResource(Res.string.wp5_sprite_explanation), tone = AsaMessageTone.Info)
    }
    if (details.assetKey == io.github.tavantuan24.asalife.art.AssetCatalog.XANHSM_OUTFIT) {
        AsaStatusMessage(
            text = stringResource(Res.string.xanhsm_live2d_note),
            tone = AsaMessageTone.Info,
            modifier = Modifier.testTag("detail_live2d_note"),
        )
    }
    val art = if (compact) Wp5Layout.compactDetailArtwork else Wp5Layout.detailArtwork
    Box(
        Modifier.fillMaxWidth().background(AsaDesign.colors.surfaceRaised, AsaShapes.card).padding(AsaSpacing.sm),
        contentAlignment = Alignment.Center,
    ) {
        ShopItemArtwork(
            assetKey = details.assetKey,
            contentDescription = stringResource(Res.string.item_image_description, details.name),
            testTag = "detail_art_${details.itemId}",
            expand = true,
            modifier = Modifier.size(art),
        )
    }
}

@Composable
private fun Feedback(details: CornerItemDetails?, purchase: ShopPurchaseState, onRetry: () -> Unit) {
    val id = details?.itemId ?: return
    when {
        purchase is ShopPurchaseState.Checking && purchase.itemId == id && !purchase.reconciling ->
            AsaStatusMessage(text = stringResource(Res.string.wp5_purchase_pending), tone = AsaMessageTone.Info, announce = true)
        purchase is ShopPurchaseState.Checking && purchase.itemId == id ->
            AsaStatusMessage(text = stringResource(Res.string.wp5_checking_purchase), tone = AsaMessageTone.Info, announce = true)
        purchase is ShopPurchaseState.Resolved && purchase.itemId == id -> PurchaseResultMessage(purchase.result)
    }
}

@Composable
internal fun PurchaseResultMessage(result: PurchaseResult, modifier: Modifier = Modifier) {
    val (text, tone) = when (result) {
        is PurchaseResult.Purchased, is PurchaseResult.AlreadyPurchased ->
            stringResource(Res.string.wp5_purchase_success) to AsaMessageTone.Success
        PurchaseResult.AlreadyOwned -> stringResource(Res.string.wp5_already_owned) to AsaMessageTone.Info
        is PurchaseResult.InsufficientFunds -> stringResource(
            Res.string.wp5_insufficient,
            result.available.toString(),
            (result.required - minOf(result.required, result.available.coerceAtLeast(0L))).toString(),
        ) to AsaMessageTone.Warning
        PurchaseResult.InvalidItem -> stringResource(Res.string.wp5_unavailable) to AsaMessageTone.Error
        PurchaseResult.InvalidOperation -> stringResource(Res.string.wp5_invalid_operation) to AsaMessageTone.Error
    }
    AsaStatusMessage(text = text, tone = tone, announce = true, modifier = modifier.testTag("wp5_result"))
}

@Composable
private fun Footer(
    details: CornerItemDetails?,
    purchase: ShopPurchaseState,
    onBuy: (String) -> Unit,
    onOpenOwned: (String) -> Unit,
    onOpenSmallTasks: (() -> Unit)?,
    onRetry: () -> Unit,
) {
    val id = details?.itemId
    if (details == null || id == null) {
        AsaSecondaryButton(label = stringResource(Res.string.retry), onClick = onRetry, modifier = Modifier.fillMaxWidth().testTag("wp5_detail_retry"))
        return
    }
    val mine = when (purchase) {
        is ShopPurchaseState.Buying -> purchase.itemId == id
        is ShopPurchaseState.Checking -> purchase.itemId == id
        else -> false
    }
    if (purchase is ShopPurchaseState.Checking && mine && !purchase.reconciling) {
        AsaPrimaryButton(
            label = stringResource(Res.string.retry),
            onClick = onRetry,
            modifier = Modifier.fillMaxWidth().testTag("wp5_detail_retry"),
        )
        return
    }
    val owned = details.quantity >= 1L
    val durableOwned = details.type != ItemType.FOOD && owned
    val price = details.price
    if (!durableOwned && price != null && price.price > 0L) {
        AsaPrimaryButton(
            label = stringResource(Res.string.wp5_buy, price.price.toString()),
            onClick = { onBuy(id) },
            enabled = details.canBuy && !mine,
            loading = mine,
            loadingLabel = stringResource(
                if (purchase is ShopPurchaseState.Checking) Res.string.wp5_checking_purchase else Res.string.wp5_buying,
            ),
            modifier = Modifier.fillMaxWidth().testTag("buy_$id"),
        )
        if (price.shortfall > 0L && onOpenSmallTasks != null) {
            AsaSecondaryButton(
                label = stringResource(Res.string.wp5_open_tasks),
                onClick = onOpenSmallTasks,
                modifier = Modifier.fillMaxWidth().testTag("wp5_open_tasks"),
            )
        }
    }
    // Only link to an owned row that the observed inventory already contains.
    if (owned) {
        AsaSecondaryButton(
            label = stringResource(Res.string.wp5_open_owned),
            onClick = { onOpenOwned(id) },
            modifier = Modifier.fillMaxWidth().testTag("wp5_open_owned"),
        )
    }
}
