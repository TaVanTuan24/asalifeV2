package io.github.tavantuan24.asalife.fixtures

import android.graphics.BitmapFactory
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.tavantuan24.asalife.MainActivity
import io.github.tavantuan24.asalife.app.AppTab
import io.github.tavantuan24.asalife.app.AsaBottomBar
import io.github.tavantuan24.asalife.app.AsaCornerHost
import io.github.tavantuan24.asalife.app.CornerSection
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.art.AsaAnimationState
import io.github.tavantuan24.asalife.art.AsaExpression
import io.github.tavantuan24.asalife.art.AsaReactionPhase
import io.github.tavantuan24.asalife.data.local.ShopSeeds
import io.github.tavantuan24.asalife.domain.model.CompanionEquipment
import io.github.tavantuan24.asalife.domain.model.EquippedDecoration
import io.github.tavantuan24.asalife.domain.model.InventoryItem
import io.github.tavantuan24.asalife.domain.model.ItemType
import io.github.tavantuan24.asalife.domain.model.PurchaseResult
import io.github.tavantuan24.asalife.domain.model.RoomSlot
import io.github.tavantuan24.asalife.domain.model.ShopItem
import io.github.tavantuan24.asalife.domain.model.ShopSnapshot
import io.github.tavantuan24.asalife.feature.corner.CornerSelection
import io.github.tavantuan24.asalife.feature.home.AsaPresentationState
import io.github.tavantuan24.asalife.feature.inventory.InventoryNotice
import io.github.tavantuan24.asalife.feature.inventory.InventoryNoticeKind
import io.github.tavantuan24.asalife.feature.inventory.InventoryUiState
import io.github.tavantuan24.asalife.feature.inventory.InventoryViewModel
import io.github.tavantuan24.asalife.feature.shop.ShopCategory
import io.github.tavantuan24.asalife.feature.shop.ShopPurchaseState
import io.github.tavantuan24.asalife.feature.shop.ShopUiState
import io.github.tavantuan24.asalife.feature.shop.ShopViewModel
import java.io.File
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.time.Instant
import org.robolectric.RuntimeEnvironment

val wp5Now: Instant = Instant.parse("2026-11-12T05:00:00Z")

fun wp5Character(phase: AsaReactionPhase = AsaReactionPhase.REST, eatingAssetKey: String? = null) = AsaPresentationState(
    AsaAnimationState(AsaExpression.IDLE, phase, wp5Now, wp5Now, null, wp5Now, wp5Now, eatingAssetKey, wp5Now),
    null,
)

fun wp5ShopItem(id: String, owned: Long = 0L, name: String? = null, enabled: Boolean = true): ShopItem {
    val seed = ShopSeeds.byId(id) ?: error(id)
    return ShopItem(seed.id, seed.type, name ?: seed.name, seed.price, seed.assetKey, seed.isConsumable, enabled, owned)
}

fun wp5Owned(id: String, quantity: Long = 1L, equipped: Boolean = false, name: String? = null): InventoryItem {
    val seed = ShopSeeds.byId(id) ?: error(id)
    return InventoryItem(seed.id, name ?: seed.name, seed.type, seed.assetKey, quantity, equipped)
}

private fun decoration(id: String): EquippedDecoration {
    val seed = ShopSeeds.byId(id)!!
    return EquippedDecoration(seed.roomSlot!!, seed.id, seed.name, seed.assetKey)
}

/** Named, deterministic Corner states from the WP5 plan §9.1. */
object Wp5States {
    val pajamaEquipment = CompanionEquipment(
        outfitId = "outfit_pajama", outfitName = "Bộ đồ ngủ", outfitAssetKey = "outfit.pajama.v1",
        decorations = listOf(decoration("decor_vase"), decoration("decor_desk_lamp")),
    )

    val allDecor = listOf("decor_desk_lamp", "decor_vase", "decor_notebook", "decor_pillow", "decor_teddy")

    fun ownedItems(): List<InventoryItem> = listOf(
        wp5Owned("outfit_pajama", equipped = true),
        wp5Owned("accessory_beret"),
        wp5Owned("accessory_glasses"),
        wp5Owned("food_bento", quantity = 2L),
    ) + allDecor.map { wp5Owned(it, equipped = it == "decor_vase" || it == "decor_desk_lamp") }

    /** Owned items for buy samples: the beret is still in the shop, not owned. */
    fun ownedNoBeret() = owned(inventory = ownedItems().filterNot { it.itemId == "accessory_beret" })

    fun owned(
        category: ShopCategory = ShopCategory.ALL,
        inventory: List<InventoryItem> = ownedItems(),
        equipment: CompanionEquipment = pajamaEquipment,
        balance: Long = 80L,
        busyItemId: String? = null,
        busyAction: String? = null,
        message: InventoryNotice? = null,
        pending: Boolean = false,
        eating: Boolean = false,
    ) = InventoryUiState.Content(
        balance = balance,
        inventory = inventory,
        equipment = equipment,
        busyItemId = busyItemId,
        busyAction = busyAction,
        message = message,
        pendingConsumption = pending,
        selectedCategory = category,
        eating = eating,
    )

    fun catalog(ownedIds: Map<String, Long> = emptyMap()): List<ShopItem> =
        ShopSeeds.all.map { wp5ShopItem(it.id, ownedIds[it.id] ?: 0L) }

    fun shop(
        balance: Long = 200L,
        category: ShopCategory = ShopCategory.ALL,
        items: List<ShopItem> = catalog(mapOf("outfit_pajama" to 1L, "decor_vase" to 1L, "food_bento" to 2L)),
        equipment: CompanionEquipment = pajamaEquipment,
        busyItemId: String? = null,
        pending: Boolean = false,
    ) = ShopUiState.Content(
        balance = balance,
        items = items,
        inventory = emptyList(),
        equipment = equipment,
        busyItemId = busyItemId,
        busyAction = if (busyItemId != null) ShopViewModel.ACTION_BUY else null,
        message = null,
        pendingPurchase = pending,
        selectedCategory = category,
    )

    fun snapshot() = ShopSnapshot(80L, catalog(), ownedItems(), pajamaEquipment)

    val longName = "Bộ đồ ngủ mùa đông cùng Asa — phiên bản hoa anh đào"
    // Same visible text, decomposed accents (NFD).
    val decomposedName = java.text.Normalizer.normalize("Gấu bông Teddy mùa đông", java.text.Normalizer.Form.NFD)

    val consumed = InventoryNotice(InventoryNoticeKind.CONSUMED, "Cơm hộp")
    val equipError = InventoryNotice(InventoryNoticeKind.ACTION_ERROR, "Mũ beret")
    val purchased = PurchaseResult.Purchased("tx-1", "accessory_beret")
    const val equipAction = InventoryViewModel.ACTION_EQUIP
    const val consumeAction = InventoryViewModel.ACTION_CONSUME
}

/** Stateful host sample: selection changes stay local so tests can drive the real controls. */
@Composable
fun CornerSample(
    initial: CornerSelection = CornerSelection(),
    shop: ShopUiState = Wp5States.shop(),
    inventory: InventoryUiState = Wp5States.owned(),
    purchase: ShopPurchaseState = ShopPurchaseState.Idle,
    inventoryBlocked: Boolean = false,
    character: AsaPresentationState? = wp5Character(),
    onBuy: (String) -> Unit = {},
    onEquip: (String) -> Unit = {},
    onConsume: (String) -> Unit = {},
    onRetryShop: () -> Unit = {},
    onRetryInventory: () -> Unit = {},
    onOpenSmallTasks: () -> Unit = {},
    onSelection: (CornerSelection) -> Unit = {},
    retainedShop: ShopSnapshot? = null,
    retainedInventory: ShopSnapshot? = null,
) {
    var selection by remember { mutableStateOf(initial) }
    AsaCornerHost(
        selection = selection,
        shopState = shop,
        inventoryState = inventory,
        purchaseState = purchase,
        inventoryMutationsBlocked = inventoryBlocked,
        character = character,
        onSelectionChange = {
            selection = it
            onSelection(it)
        },
        onBuy = onBuy,
        onEquip = onEquip,
        onConsume = onConsume,
        onRetryShop = onRetryShop,
        onRetryInventory = onRetryInventory,
        onTapAsa = {},
        onOpenSmallTasks = onOpenSmallTasks,
        motionAllowed = false,
        retainedShop = retainedShop,
        retainedInventory = retainedInventory,
    )
}

@Composable
fun OwnedDecorCorner() {
    CornerSample(
        initial = CornerSelection(CornerSection.Owned, ShopCategory.DECORATION, previewExpanded = true),
        inventory = Wp5States.owned(
            category = ShopCategory.DECORATION,
            inventory = listOf(wp5Owned("decor_vase", equipped = true)),
            equipment = CompanionEquipment(decorations = listOf(decoration("decor_vase"))),
            balance = 50L,
        ),
        shop = ShopUiState.Loading,
    )
}

/** Real-height WP5 sample: app bar reservation, content, real bottom bar on Corner. */
fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.showWp5(
    viewport: Wp3Viewport,
    dark: Boolean,
    fontScale: Float,
    useSystemFont: Boolean = false,
    selected: AppTab = AppTab.Corner,
    content: @Composable () -> Unit,
) {
    Locale.setDefault(Locale.forLanguageTag("vi-VN"))
    val night = if (dark) "-night" else ""
    RuntimeEnvironment.setQualifiers("w" + viewport.widthDp + "dp-h" + viewport.heightDp + "dp" + night + "-mdpi")
    RuntimeEnvironment.setFontScale(fontScale)
    activity.setContent {
        key(dark, fontScale, useSystemFont, viewport, selected) {
            AsaV2Theme(darkTheme = dark, useSystemFont = useSystemFont) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.size(viewport.widthDp.dp, viewport.heightDp.dp).testTag("wp5_sample")) {
                        Box(Modifier.weight(1f).fillMaxWidth().padding(top = 24.dp)) { content() }
                        AsaBottomBar(selected = selected, onSelect = {})
                        Box(Modifier.fillMaxWidth().padding(bottom = 24.dp))
                    }
                }
            }
        }
    }
    waitForIdle()
}

fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.captureWp5(
    viewport: Wp3Viewport,
    dark: Boolean,
    fontScale: Float,
    specimen: String,
    anchor: String,
) {
    val theme = if (dark) "dark" else "light"
    val scale = if (fontScale >= 1.5f) "200" else "100"
    val name = "wp5_" + specimen + "_" + viewport.widthDp + "x" + viewport.heightDp + "_" + theme + "_fs" + scale + "_" + anchor + ".png"
    val path = "src/test/screenshots/" + name
    waitForIdle()
    onNodeWithTag("wp5_sample").captureRoboImage(path)
    val bitmap = BitmapFactory.decodeFile(File(path).absolutePath)
    assertEquals(viewport.widthDp, bitmap.width)
    assertEquals(viewport.heightDp, bitmap.height)
}

fun resetWp5Environment() {
    RuntimeEnvironment.setFontScale(1f)
    RuntimeEnvironment.setQualifiers("w411dp-h891dp-xxhdpi")
}
