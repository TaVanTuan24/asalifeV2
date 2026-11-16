package io.github.tavantuan24.asalife.feature.inventory

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.AsaCornerHost
import io.github.tavantuan24.asalife.app.CornerSection
import io.github.tavantuan24.asalife.feature.corner.CornerSelection
import io.github.tavantuan24.asalife.feature.home.AsaPresentationState
import io.github.tavantuan24.asalife.feature.shop.ShopCategory
import io.github.tavantuan24.asalife.feature.shop.ShopPurchaseState
import io.github.tavantuan24.asalife.feature.shop.ShopUiState
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.back
import io.github.tavantuan24.asalife.resources.wp3_corner_owned
import org.jetbrains.compose.resources.stringResource

/**
 * Standalone owned-items presentation over the shared Corner components, with a
 * back bar. Callers supply the theme.
 */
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
    mutationsBlocked: Boolean = false,
) {
    val backLabel = stringResource(Res.string.back)
    var detail by rememberSaveable { mutableStateOf<String?>(null) }
    var preview by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val category = (state as? InventoryUiState.Content)?.selectedCategory ?: ShopCategory.ALL
    Column(modifier.fillMaxSize()) {
        TopAppBar(
            modifier = Modifier.testTag("detail_top_bar"),
            title = { Text(stringResource(Res.string.wp3_corner_owned)) },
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
                        drawLine(color, Offset(size.width * 0.72f, size.height * 0.2f), Offset(size.width * 0.28f, size.height * 0.5f), 4f, StrokeCap.Round)
                        drawLine(color, Offset(size.width * 0.28f, size.height * 0.5f), Offset(size.width * 0.72f, size.height * 0.8f), 4f, StrokeCap.Round)
                    }
                }
            },
        )
        AsaCornerHost(
            selection = CornerSelection(CornerSection.Owned, category, preview, detail),
            shopState = ShopUiState.Loading,
            inventoryState = state,
            purchaseState = ShopPurchaseState.Idle,
            inventoryMutationsBlocked = mutationsBlocked,
            character = character,
            onSelectionChange = { next ->
                if (next.category != category) onSelectCategory(next.category.name)
                preview = next.previewExpanded
                detail = next.detailItemId
            },
            onBuy = {},
            onEquip = onEquip,
            onConsume = onConsume,
            onRetryShop = {},
            onRetryInventory = onRetry,
            onTapAsa = onTapAsa,
            onOpenSmallTasks = null,
            motionAllowed = motionAllowed,
            showSections = false,
        )
    }
}
