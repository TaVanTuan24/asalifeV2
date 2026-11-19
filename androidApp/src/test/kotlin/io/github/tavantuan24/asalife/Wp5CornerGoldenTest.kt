package io.github.tavantuan24.asalife

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.CornerSection
import io.github.tavantuan24.asalife.art.AsaReactionPhase
import io.github.tavantuan24.asalife.domain.model.CompanionEquipment
import io.github.tavantuan24.asalife.domain.model.PurchaseResult
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.feature.corner.CornerSelection
import io.github.tavantuan24.asalife.feature.home.HomeScreen
import io.github.tavantuan24.asalife.feature.home.HomeUiState
import io.github.tavantuan24.asalife.feature.inventory.InventoryUiState
import io.github.tavantuan24.asalife.feature.shop.ShopCategory
import io.github.tavantuan24.asalife.feature.shop.ShopPurchaseState
import io.github.tavantuan24.asalife.feature.shop.ShopUiState
import io.github.tavantuan24.asalife.fixtures.CornerSample
import io.github.tavantuan24.asalife.fixtures.OwnedDecorCorner
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import io.github.tavantuan24.asalife.fixtures.Wp3Compact
import io.github.tavantuan24.asalife.fixtures.Wp3Viewport
import io.github.tavantuan24.asalife.fixtures.Wp3Wide
import io.github.tavantuan24.asalife.fixtures.Wp5States
import io.github.tavantuan24.asalife.fixtures.captureWp5
import io.github.tavantuan24.asalife.fixtures.resetWp5Environment
import io.github.tavantuan24.asalife.fixtures.showWp5
import io.github.tavantuan24.asalife.fixtures.wp5Character
import io.github.tavantuan24.asalife.fixtures.wp5Owned
import io.github.tavantuan24.asalife.fixtures.wp5ScrollTo
import io.github.tavantuan24.asalife.platform.CharacterRenderMode
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w360dp-h640dp-mdpi")
class Wp5CornerGoldenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @After
    fun reset() = resetWp5Environment()

    private val viewports = listOf(Wp3Compact, Wp3Wide)

    private fun matrix(scales: List<Float>, block: (Wp3Viewport, Boolean, Float) -> Unit) {
        viewports.forEach { viewport ->
            listOf(false, true).forEach { dark -> scales.forEach { scale -> block(viewport, dark, scale) } }
        }
    }

    private fun full(block: (Wp3Viewport, Boolean, Float) -> Unit) = matrix(listOf(1f, 2f), block)

    private fun large(block: (Wp3Viewport, Boolean, Float) -> Unit) = matrix(listOf(2f), block)

    private fun shot(
        viewport: Wp3Viewport,
        dark: Boolean,
        scale: Float,
        specimen: String,
        anchors: List<Pair<String, String?>>,
        systemFont: Boolean = false,
        content: @Composable () -> Unit,
    ) {
        composeRule.showWp5(viewport, dark, scale, systemFont) { content() }
        anchors.forEach { (anchor, target) ->
            if (target != null) reveal(target)
            composeRule.captureWp5(viewport, dark, scale, specimen, anchor)
        }
    }

    /** Scrolls [tag] into view and proves it sits fully inside the content area, above the bar. */
    private fun reveal(tag: String) {
        val modal = composeRule.onAllNodes(hasTestTag("wp5_detail")).fetchSemanticsNodes().isNotEmpty()
        if (!modal) {
            composeRule.wp5ScrollTo(tag)
        } else {
            // Inside the sheet only the body scrolls; the footer is fixed.
            runCatching { composeRule.onNodeWithTag(tag).performScrollTo() }
        }
        composeRule.waitForIdle()
        if (!modal) {
            val node = composeRule.onNodeWithTag(tag).getBoundsInRoot()
            val bar = composeRule.onNodeWithTag("tab_corner", useUnmergedTree = true).getBoundsInRoot()
            assertTrue(node.top >= 24.dp - 1.dp, "$tag above content")
            assertTrue(node.bottom <= bar.top + 1.dp, "$tag under the bar")
        } else {
            // The sheet is a separate window, so compare against that window, not the bar behind it.
            val node = composeRule.onNodeWithTag(tag).fetchSemanticsNode()
            val window = generateSequence(node) { it.parent }.last()
            val top = node.positionInWindow.y
            val bottom = top + node.size.height
            assertTrue(top >= 0f, "$tag above the modal window")
            assertTrue(bottom <= window.size.height + 1f, "$tag below the modal window")
        }
    }

    @Test
    fun ownedAndShop_360And411_lightDark_100And200() = full { v, d, s ->
        shot(v, d, s, "owned_ready", listOf("top" to null, "action" to "equip_accessory_beret")) { CornerSample() }
        shot(v, d, s, "shop_ready", listOf("top" to null, "action" to "view_accessory_beret")) {
            CornerSample(initial = CornerSelection(CornerSection.Shop))
        }
    }

    @Test
    fun itemDetailsAndInsufficient_360And411_lightDark_100And200() = full { v, d, s ->
        val anchors = listOf("top" to null, "action" to "buy_accessory_beret")
        shot(v, d, s, "detail_ready", anchors) {
            CornerSample(
                initial = CornerSelection(CornerSection.Shop, detailItemId = "accessory_beret"),
                shop = Wp5States.shop(balance = 100L, items = Wp5States.catalog()),
                inventory = Wp5States.ownedNoBeret(),
            )
        }
        shot(v, d, s, "detail_insufficient", listOf("top" to null, "action" to "wp5_open_tasks")) {
            CornerSample(
                initial = CornerSelection(CornerSection.Shop, detailItemId = "accessory_beret"),
                shop = Wp5States.shop(balance = 20L, items = Wp5States.catalog()),
                inventory = Wp5States.ownedNoBeret(),
            )
        }
    }

    @Test
    fun buyingPendingSuccessAndFailure_360And411_lightDark_200() = large { v, d, s ->
        val detail = CornerSelection(CornerSection.Shop, detailItemId = "accessory_beret")
        shot(v, d, s, "buying", listOf("action" to "buy_accessory_beret")) {
            CornerSample(
                initial = detail,
                shop = Wp5States.shop(balance = 100L, items = Wp5States.catalog(), busyItemId = "accessory_beret", pending = true),
                inventory = Wp5States.ownedNoBeret(),
                purchase = ShopPurchaseState.Buying("accessory_beret"),
            )
        }
        shot(v, d, s, "purchase_pending", listOf("action" to "wp5_detail_retry")) {
            CornerSample(
                initial = detail,
                shop = Wp5States.shop(balance = 100L, items = Wp5States.catalog(), pending = true),
                inventory = Wp5States.ownedNoBeret(),
                purchase = ShopPurchaseState.Checking("accessory_beret"),
            )
        }
        shot(v, d, s, "purchase_success", listOf("action" to "wp5_open_owned", "result" to "wp5_result")) {
            CornerSample(
                initial = detail,
                shop = Wp5States.shop(balance = 20L, items = Wp5States.catalog(mapOf("accessory_beret" to 1L))),
                purchase = ShopPurchaseState.Resolved("accessory_beret", Wp5States.purchased),
            )
        }
        shot(v, d, s, "purchase_failure", listOf("action" to "buy_accessory_beret")) {
            CornerSample(
                initial = detail,
                shop = Wp5States.shop(balance = 100L, items = Wp5States.catalog()),
                inventory = Wp5States.ownedNoBeret(),
                purchase = ShopPurchaseState.Resolved("accessory_beret", PurchaseResult.InvalidItem),
            )
        }
    }

    @Test
    fun ownedUseAndError_360And411_lightDark_200() = large { v, d, s ->
        shot(v, d, s, "owned_empty", listOf("top" to null, "action" to "owned_empty_open_shop")) {
            CornerSample(inventory = InventoryUiState.Empty(CompanionEquipment(), null, false, false, 50L))
        }
        shot(v, d, s, "category_empty", listOf("top" to null, "action" to "owned_empty_open_shop")) {
            CornerSample(
                initial = CornerSelection(category = ShopCategory.FOOD),
                inventory = Wp5States.owned(category = ShopCategory.FOOD, inventory = listOf(wp5Owned("accessory_beret"))),
            )
        }
        shot(v, d, s, "loading", listOf("top" to null)) {
            CornerSample(shop = ShopUiState.Loading, inventory = InventoryUiState.Loading)
        }
        shot(v, d, s, "read_error_retained", listOf("top" to null, "action" to "inventory_retry")) {
            CornerSample(
                initial = CornerSelection(previewExpanded = true),
                shop = ShopUiState.Error,
                inventory = InventoryUiState.Error(false),
                retainedInventory = Wp5States.snapshot(),
            )
        }
        shot(v, d, s, "equip_error", listOf("top" to null, "action" to "equip_accessory_beret")) {
            CornerSample(inventory = Wp5States.owned(message = Wp5States.equipError))
        }
    }

    @Test
    fun foodReadyEatingAndPending_360And411_lightDark_200() = large { v, d, s ->
        val food = CornerSelection(category = ShopCategory.FOOD)
        shot(v, d, s, "food_ready", listOf("action" to "consume_food_bento")) {
            CornerSample(initial = food, inventory = Wp5States.owned(category = ShopCategory.FOOD))
        }
        shot(v, d, s, "food_ready", listOf("result" to "wp5_result")) {
            CornerSample(
                initial = food,
                inventory = Wp5States.owned(
                    category = ShopCategory.FOOD,
                    inventory = Wp5States.ownedItems().map { if (it.itemId == "food_bento") it.copy(quantity = 1L) else it },
                    message = Wp5States.consumed,
                    eating = true,
                ),
                inventoryBlocked = true,
                character = wp5Character(AsaReactionPhase.EATING, "food.bento.v1"),
            )
        }
        shot(v, d, s, "food_eating", listOf("action" to "consume_food_bento")) {
            CornerSample(
                initial = food,
                inventory = Wp5States.owned(category = ShopCategory.FOOD, busyItemId = "food_bento", busyAction = Wp5States.consumeAction),
                inventoryBlocked = true,
            )
        }
        shot(v, d, s, "food_pending", listOf("action" to "inventory_pending_retry")) {
            CornerSample(initial = food, inventory = Wp5States.owned(category = ShopCategory.FOOD, pending = true), inventoryBlocked = true)
        }
    }

    @Test
    fun roomAndHouseAlias_360And411_lightDark_100And200() = full { v, d, s ->
        shot(v, d, s, "room_five_slots", listOf("top" to null, "action" to "owned_decor_teddy")) {
            CornerSample(
                initial = CornerSelection(category = ShopCategory.DECORATION, previewExpanded = true),
                inventory = Wp5States.owned(
                    category = ShopCategory.DECORATION,
                    inventory = Wp5States.allDecor.map { wp5Owned(it, equipped = true) },
                    equipment = CompanionEquipment(
                        decorations = Wp5States.allDecor.map { id ->
                            val seed = io.github.tavantuan24.asalife.data.local.ShopSeeds.byId(id)!!
                            io.github.tavantuan24.asalife.domain.model.EquippedDecoration(seed.roomSlot!!, id, seed.name, seed.assetKey)
                        },
                    ),
                ),
            )
        }
        shot(v, d, s, "house_alias", listOf("top" to null, "action" to "owned_decor_vase")) { OwnedDecorCorner() }
    }

    @Test
    fun longNamesAndFallback_360And411_lightDark_200() = large { v, d, s ->
        val items = Wp5States.catalog().map {
            when (it.id) {
                "outfit_pajama" -> it.copy(name = Wp5States.longName)
                "decor_teddy" -> it.copy(name = Wp5States.decomposedName)
                "accessory_glasses" -> it.copy(name = "Kính tròn Retro (Limited)")
                else -> it
            }
        }
        shot(v, d, s, "long_name", listOf("top" to null, "action" to "view_outfit_pajama")) {
            CornerSample(initial = CornerSelection(CornerSection.Shop), shop = Wp5States.shop(items = items))
        }
        shot(v, d, s, "system_font", listOf("top" to null, "action" to "view_outfit_pajama"), systemFont = true) {
            CornerSample(initial = CornerSelection(CornerSection.Shop), shop = Wp5States.shop(items = items))
        }
    }

    @Test
    fun rendererUnsupportedAndReducedMotion_360And411_lightDark_200() = large { v, d, s ->
        shot(v, d, s, "unsupported_wearable", listOf("action" to "equip_accessory_beret")) {
            CornerSample(initial = CornerSelection(category = ShopCategory.WEARABLES), inventory = Wp5States.owned(category = ShopCategory.WEARABLES))
        }
        shot(v, d, s, "reduced_motion", listOf("action" to "corner_preview")) {
            CornerSample(initial = CornerSelection(previewExpanded = true))
        }
        var live2dCalls = 0
        composeRule.showWp5(v, d, s, selected = io.github.tavantuan24.asalife.app.AppTab.Today) {
            HomeScreen(
                state = HomeUiState.Content(
                    profile = UserProfile("p", "Bạn", "UNSET", 0L),
                    coinBalance = 0L,
                    equippedAccessoryId = "accessory_beret",
                    equippedAccessoryName = "Mũ beret",
                    equippedAccessoryAssetKey = "accessory.beret.v1",
                ),
                onRetry = {},
                onOpenSettings = {},
                character = wp5Character(),
                motionAllowed = false,
                characterRenderMode = CharacterRenderMode.LIVE2D,
                live2dAvailable = true,
                live2dContent = { _, _, _ ->
                    live2dCalls += 1
                    Box(Modifier.fillMaxSize().testTag("live2d_fake_slot"))
                },
            )
        }
        // Saved LIVE2D + available renderer, but the beret needs the sprite: the fake surface never mounts.
        assertTrue(composeRule.onAllNodes(hasTestTag("live2d_fake_slot")).fetchSemanticsNodes().isEmpty())
        assertFalse(live2dCalls > 0)
        assertTrue(composeRule.onAllNodes(hasTestTag("asa_character")).fetchSemanticsNodes().isNotEmpty())
        composeRule.captureWp5(v, d, s, "home_equipped", "result")
    }
}
