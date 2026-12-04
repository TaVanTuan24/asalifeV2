package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.github.tavantuan24.asalife.app.AsaCornerHost
import io.github.tavantuan24.asalife.app.CornerScroll
import io.github.tavantuan24.asalife.app.CornerSection
import io.github.tavantuan24.asalife.fixtures.wp5Select
import androidx.compose.ui.test.assertTextEquals
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.domain.model.PurchaseResult
import io.github.tavantuan24.asalife.domain.model.ShopSnapshot
import io.github.tavantuan24.asalife.feature.corner.CornerSelection
import io.github.tavantuan24.asalife.feature.corner.InventoryUiState
import io.github.tavantuan24.asalife.feature.corner.ShopCategory
import io.github.tavantuan24.asalife.feature.corner.ShopPurchaseState
import io.github.tavantuan24.asalife.feature.corner.ShopUiState
import io.github.tavantuan24.asalife.fixtures.CornerSample
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import io.github.tavantuan24.asalife.fixtures.Wp5States
import io.github.tavantuan24.asalife.fixtures.resetWp5Environment
import io.github.tavantuan24.asalife.fixtures.wp5CloseDetails
import io.github.tavantuan24.asalife.fixtures.wp5OpenDetails
import io.github.tavantuan24.asalife.fixtures.wp5Owned
import io.github.tavantuan24.asalife.fixtures.wp5ScrollTo
import io.github.tavantuan24.asalife.fixtures.wp5ShopItem
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class Wp5CornerUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @After
    fun reset() = resetWp5Environment()

    private fun show(dark: Boolean = false, content: @Composable () -> Unit) {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
        composeRule.activity.setContent {
            key(dark) {
                AsaV2Theme(darkTheme = dark) {
                    Surface(color = MaterialTheme.colorScheme.background) { content() }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun chipHasCheck(tag: String): Boolean = composeRule.onAllNodes(
        hasTestTag(tag) and hasAnyDescendant(hasTestTag("asa_chip_check")),
        useUnmergedTree = true,
    ).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun firstEntry_showsOwnedAndConsistentCategories() {
        show { CornerSample() }
        composeRule.onNodeWithTag("corner_owned").assertIsSelected()
        composeRule.onNodeWithTag("corner_shop").assertIsNotSelected()
        val labels = listOf("Tất cả", "Trang phục", "Đồ ăn", "Trang trí")
        val tags = ShopCategory.entries.map { "category_" + it.name }
        tags.zip(labels).forEach { (tag, label) ->
            composeRule.onNode(hasTestTag(tag) and hasText(label)).assertIsDisplayed()
        }
        composeRule.onNodeWithTag("category_ALL").assertIsSelected()
        composeRule.onNodeWithTag("category_WEARABLES").performClick()
        composeRule.waitForIdle()
        // Trang phục covers outfits, headwear and eyewear in Đồ của mình …
        listOf("owned_outfit_pajama", "owned_accessory_beret", "owned_accessory_glasses").forEach { composeRule.wp5ScrollTo(it) }
        composeRule.wp5ScrollTo("corner_shop")
        composeRule.onNodeWithTag("corner_shop").performClick()
        composeRule.waitForIdle()
        // … and in Mua đồ, with the one category kept across the switch.
        composeRule.onNodeWithTag("category_WEARABLES").assertIsSelected()
        tags.zip(labels).forEach { (tag, label) -> composeRule.onNode(hasTestTag(tag) and hasText(label)).assertExists() }
        listOf("item_outfit_pajama", "item_outfit_office", "item_accessory_beret", "item_accessory_glasses").forEach { composeRule.wp5ScrollTo(it) }
        assertTrue(composeRule.onAllNodes(hasTestTag("item_food_bento")).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun shopCardOpensDetails_withoutPurchasing() {
        var buys = 0
        show { CornerSample(initial = CornerSelection(CornerSection.Shop), onBuy = { buys += 1 }) }
        // Cards carry no buy control at all.
        assertTrue(composeRule.onAllNodes(hasTestTag("buy_accessory_beret")).fetchSemanticsNodes().isEmpty())
        composeRule.wp5OpenDetails("accessory_beret")
        composeRule.onNodeWithTag("wp5_detail").assertIsDisplayed()
        composeRule.onNodeWithText("Mũ beret").assertIsDisplayed()
        assertEquals(0, buys)
        composeRule.wp5CloseDetails()
        assertEquals(0, buys)
    }

    @Test
    fun shopCard_showsShortfallOnlyWhenTheItemCanStillBeBoughtAndIsTooDear() {
        var balance by mutableStateOf(50L)
        var owned by mutableStateOf(0L)
        show {
            CornerSample(
                initial = CornerSelection(CornerSection.Shop),
                shop = Wp5States.shop(balance = balance, items = listOf(wp5ShopItem("accessory_beret", owned = owned))),
                inventory = Wp5States.ownedNoBeret(),
            )
        }
        composeRule.wp5ScrollTo("item_accessory_beret")
        composeRule.onNode(hasTestTag("price_accessory_beret") and hasContentDescription("Giá: 80 xu"), useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNode(hasTestTag("shortfall_accessory_beret") and hasAnyDescendant(hasText("Còn thiếu 30 xu"))).assertIsDisplayed()
        composeRule.runOnIdle { balance = 80L }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("shortfall_accessory_beret").assertCountEquals(0)
        composeRule.runOnIdle { balance = 10L; owned = 1L }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithTag("shortfall_accessory_beret").assertCountEquals(0)
    }

    @Test
    fun detailShowsPriceBalanceAndShortfall_beforeExplicitBuy() {
        val bought = mutableListOf<String>()
        var tasks = 0
        var balance by mutableStateOf(100L)
        show {
            CornerSample(
                initial = CornerSelection(CornerSection.Shop),
                shop = Wp5States.shop(balance = balance, items = Wp5States.catalog()),
                inventory = Wp5States.ownedNoBeret(),
                onBuy = { bought += it },
                onOpenSmallTasks = { tasks += 1 },
            )
        }
        composeRule.wp5OpenDetails("accessory_beret")
        composeRule.onNodeWithText("Giá: 80 xu").assertIsDisplayed()
        composeRule.onNodeWithText("Bạn có 100 xu").assertIsDisplayed()
        composeRule.onNodeWithText("Sau khi mua: 20 xu").assertIsDisplayed()
        composeRule.onNodeWithTag("buy_accessory_beret").assertIsEnabled()
        composeRule.onNode(hasTestTag("buy_accessory_beret") and hasText("Mua · 80 xu")).assertExists()
        composeRule.onNodeWithTag("buy_accessory_beret").performClick()
        assertEquals(listOf("accessory_beret"), bought)
        composeRule.wp5CloseDetails()
        balance = 20L
        composeRule.waitForIdle()
        composeRule.wp5OpenDetails("accessory_beret")
        composeRule.onNodeWithText("Bạn có 20 xu, còn thiếu 60 xu.").assertIsDisplayed()
        composeRule.onNodeWithTag("buy_accessory_beret").assertIsNotEnabled().performClick()
        assertEquals(1, bought.size)
        composeRule.onNodeWithTag("wp5_open_tasks").assertIsEnabled().performClick()
        composeRule.waitForIdle()
        assertEquals(1, tasks)
        assertTrue(composeRule.onAllNodes(hasTestTag("wp5_detail")).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun purchaseHeldPendingAndFailure_neverShowFalseSuccess() {
        var purchase by mutableStateOf<ShopPurchaseState>(ShopPurchaseState.Buying("accessory_beret"))
        var retries = 0
        show {
            CornerSample(
                initial = CornerSelection(CornerSection.Shop, detailItemId = "accessory_beret"),
                shop = Wp5States.shop(items = Wp5States.catalog(), busyItemId = "accessory_beret", pending = true),
                inventory = Wp5States.ownedNoBeret(),
                purchase = purchase,
                onRetryShop = { retries += 1 },
            )
        }
        val success = "Đã thêm vào đồ của mình."
        composeRule.onNodeWithTag("buy_accessory_beret")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Đang mua…"))
        assertTrue(composeRule.onAllNodes(hasText(success)).fetchSemanticsNodes().isEmpty())
        purchase = ShopPurchaseState.Checking("accessory_beret")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Giao dịch chưa được xác nhận. Chọn Thử lại để kiểm tra.").assertIsDisplayed()
        assertTrue(composeRule.onAllNodes(hasText(success)).fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("wp5_detail_retry").performClick()
        assertEquals(1, retries)
        purchase = ShopPurchaseState.Checking("accessory_beret", reconciling = true)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Đang kiểm tra giao dịch.").assertIsDisplayed()
        purchase = ShopPurchaseState.Resolved("accessory_beret", PurchaseResult.InvalidItem)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Món này hiện không khả dụng.").assertIsDisplayed()
        assertTrue(composeRule.onAllNodes(hasText(success)).fetchSemanticsNodes().isEmpty())
        purchase = ShopPurchaseState.Resolved("accessory_beret", PurchaseResult.InvalidOperation)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Chưa xác nhận được giao dịch này. Thử tải lại nhé.").assertIsDisplayed()
        assertTrue(composeRule.onAllNodes(hasText(success)).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun confirmedPurchase_opensMatchingOwnedRowWithoutAutoUse() {
        var equips = 0
        var consumes = 0
        show {
            CornerSample(
                initial = CornerSelection(CornerSection.Shop, detailItemId = "accessory_beret"),
                shop = Wp5States.shop(items = Wp5States.catalog(mapOf("accessory_beret" to 1L))),
                inventory = Wp5States.owned(inventory = Wp5States.ownedItems()),
                purchase = ShopPurchaseState.Resolved("accessory_beret", Wp5States.purchased),
                onEquip = { equips += 1 },
                onConsume = { consumes += 1 },
            )
        }
        composeRule.onNodeWithText("Đã thêm vào đồ của mình.").assertIsDisplayed()
        composeRule.onNodeWithTag("wp5_open_owned").performClick()
        composeRule.waitForIdle()
        // The list scrolls straight to the matching owned row.
        assertEquals(1, composeRule.onAllNodes(hasTestTag("owned_list")).fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("owned_accessory_beret").assertIsDisplayed()
        composeRule.onNodeWithTag("equip_accessory_beret").assertIsEnabled()
        assertEquals(0, equips)
        assertEquals(0, consumes)
    }

    @Test
    fun ownedActions_showTypeSpecificVerbsAndSavedStates() {
        show { CornerSample() }
        // Each status and verb is shown in the action bar once its tile is picked.
        fun row(id: String, text: String) {
            composeRule.wp5Select(id)
            composeRule.onNode(hasTestTag("corner_action_bar") and hasAnyDescendant(hasText(text)), useUnmergedTree = true).assertExists()
        }
        row("outfit_pajama", "Đang mặc")
        assertTrue(composeRule.onAllNodes(hasTestTag("equip_outfit_pajama")).fetchSemanticsNodes().isEmpty())
        row("accessory_beret", "Đeo")
        composeRule.onNodeWithTag("equip_accessory_beret").assertContentDescriptionEquals("Đeo: Mũ beret")
        row("accessory_glasses", "Đeo")
        row("food_bento", "Số lượng: 2")
        composeRule.onNodeWithTag("consume_food_bento").assertContentDescriptionEquals("Mời Asa ăn: Cơm hộp")
        row("decor_vase", "Đang đặt ở bàn · Bình hoa")
        row("decor_desk_lamp", "Đang đặt ở bàn · Đèn bàn")
        row("decor_teddy", "Đặt trong phòng")
        composeRule.onNodeWithTag("equip_decor_teddy").assertContentDescriptionEquals("Đặt trong phòng: Gấu bông")
        show {
            CornerSample(
                inventory = Wp5States.owned(
                    inventory = listOf(
                        wp5Owned("decor_pillow", equipped = true),
                        wp5Owned("decor_notebook", equipped = true),
                        wp5Owned("decor_teddy", equipped = true),
                        wp5Owned("food_cake", quantity = 0L),
                    ),
                    equipment = io.github.tavantuan24.asalife.domain.model.CompanionEquipment(),
                ),
            )
        }
        row("decor_pillow", "Đang đặt trên giường · Gối")
        row("decor_notebook", "Đang đặt ở bàn · Sổ")
        row("decor_teddy", "Đang đặt ở kệ · Gấu bông")
        row("food_cake", "Đã hết món này.")
        assertTrue(composeRule.onAllNodes(hasTestTag("consume_food_cake")).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun unsupportedWearable_explainsSpriteBeforeUse() {
        show { CornerSample() }
        composeRule.wp5ScrollTo("equip_accessory_beret")
        val note = composeRule.onNodeWithTag("sprite_note_accessory_beret", useUnmergedTree = true)
        note.assertExists()
        composeRule.onNodeWithText("Món này hiển thị bằng hình 2D để Asa mặc đúng đồ bạn chọn.", useUnmergedTree = true).assertExists()
        val noteBounds = note.getBoundsInRoot()
        val button = composeRule.onNodeWithTag("equip_accessory_beret").getBoundsInRoot()
        assertTrue(noteBounds.bottom <= button.top, "explanation must precede Đeo")
        // Decorations and food need no renderer explanation.
        assertTrue(composeRule.onAllNodes(hasTestTag("sprite_note_decor_teddy"), useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        composeRule.wp5OpenDetails("accessory_glasses")
        composeRule.onNodeWithText("Món này hiển thị bằng hình 2D để Asa mặc đúng đồ bạn chọn.").assertIsDisplayed()
    }

    @Test
    fun filters_haveChecksSelectedRolesAnd48DpTargets() {
        show { CornerSample() }
        val all = listOf("corner_owned", "corner_shop") + ShopCategory.entries.map { "category_" + it.name }
        all.forEach { tag ->
            val node = composeRule.onNodeWithTag(tag)
            node.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            val b = node.getBoundsInRoot()
            assertTrue(b.right - b.left >= 48.dp && b.bottom - b.top >= 48.dp, tag)
        }
        assertTrue(chipHasCheck("corner_owned"))
        assertFalse(chipHasCheck("corner_shop"))
        assertTrue(chipHasCheck("category_ALL"))
        composeRule.onNodeWithTag("category_FOOD").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("category_FOOD").assertIsSelected()
        composeRule.onNodeWithTag("category_ALL").assertIsNotSelected()
        assertTrue(chipHasCheck("category_FOOD"))
        assertFalse(chipHasCheck("category_ALL"))
    }

    @Test
    fun allActions_atWidthsAndFontScales_areReachableUncutAndNonoverlapping() {
        val viewports = listOf(360 to 640, 411 to 891)
        val scales = listOf(1.0f, 1.3f, 1.6f, 2.0f)
        viewports.forEach { (w, h) ->
            listOf(false, true).forEach { dark ->
                scales.forEach { scale ->
                    val night = if (dark) "-night" else ""
                    RuntimeEnvironment.setQualifiers("w${w}dp-h${h}dp$night-mdpi")
                    RuntimeEnvironment.setFontScale(scale)
                    val label = "${w}x$h dark=$dark fs=$scale"
                    val calls = mutableMapOf<String, Int>()
                    fun hit(name: String) { calls[name] = (calls[name] ?: 0) + 1 }
                    show(dark) {
                        CornerSample(
                            shop = Wp5States.shop(balance = 20L, items = Wp5States.catalog()),
                inventory = Wp5States.ownedNoBeret(),
                            onEquip = { hit("equip:$it") },
                            onConsume = { hit("consume:$it") },
                            onOpenSmallTasks = { hit("tasks") },
                        )
                    }
                    val owned = listOf(
                        "corner_owned", "corner_shop",
                        "category_ALL", "category_WEARABLES", "category_FOOD", "category_DECORATION",
                        "equip_accessory_glasses", "view_accessory_glasses", "consume_food_bento", "equip_decor_teddy",
                    )
                    composeRule.wp5ScrollTo("corner_owned")
                    assertNoOverlap(listOf("corner_owned", "corner_shop"), label)
                    composeRule.wp5ScrollTo("category_ALL")
                    assertNoOverlap(ShopCategory.entries.map { "category_" + it.name }, label)
                    owned.forEach { assertReachable(it, "owned_list", label) }
                    composeRule.wp5ScrollTo("equip_accessory_glasses")
                    composeRule.onNodeWithTag("equip_accessory_glasses").performClick()
                    composeRule.wp5ScrollTo("consume_food_bento")
                    composeRule.onNodeWithTag("consume_food_bento").performClick()
                    assertEquals(1, calls["equip:accessory_glasses"], label)
                    assertEquals(1, calls["consume:food_bento"], label)
                    composeRule.wp5ScrollTo("corner_shop")
                    composeRule.onNodeWithTag("corner_shop").performClick()
                    composeRule.waitForIdle()
                    assertReachable("view_accessory_beret", "shop_list", label)
                    composeRule.wp5OpenDetails("accessory_beret")
                    listOf("wp5_detail_close", "buy_accessory_beret", "wp5_open_tasks").forEach { tag ->
                        val node = composeRule.onNodeWithTag(tag).fetchSemanticsNode()
                        val full = composeRule.onNodeWithTag(tag).getUnclippedBoundsInRoot()
                        val b = composeRule.onNodeWithTag(tag).getBoundsInRoot()
                        val sheetNode = composeRule.onNodeWithTag("wp5_detail").fetchSemanticsNode()
                        val sheet = composeRule.onNodeWithTag("wp5_detail").getBoundsInRoot()
                        val window = generateSequence(sheetNode) { it.parent }.last()
                        val top = node.positionInWindow.y
                        val bottom = top + node.size.height
                        val left = node.positionInWindow.x
                        val right = left + node.size.width
                        assertTrue(full.height >= 48.dp && full.width >= 48.dp, "$tag small $label")
                        assertTrue(
                            b.height + 1.dp >= full.height && b.width + 1.dp >= full.width,
                            "$tag clipped from $full to $b $label",
                        )
                        assertTrue(b.top >= sheet.top && b.bottom <= sheet.bottom + 1.dp, "$tag cut $label")
                        assertTrue(top >= 0f && left >= 0f, "$tag outside modal window $label")
                        assertTrue(
                            bottom <= window.size.height + 1f && right <= window.size.width + 1f,
                            "$tag outside modal window $label",
                        )
                        composeRule.wp4LabelFits(tag)
                    }
                    assertNoOverlap(listOf("wp5_detail_close", "buy_accessory_beret", "wp5_open_tasks"), label)
                    assertTextFits("Bạn có 20 xu, còn thiếu 60 xu.", label)
                    composeRule.onNodeWithTag("buy_accessory_beret").assertIsNotEnabled()
                    composeRule.onNodeWithTag("wp5_open_tasks").performClick()
                    composeRule.waitForIdle()
                    assertEquals(1, calls["tasks"], label)
                }
            }
        }
    }

    private fun assertReachable(tag: String, list: String, label: String) {
        composeRule.wp5ScrollTo(tag)
        val full = composeRule.onNodeWithTag(tag).getUnclippedBoundsInRoot()
        val b = composeRule.onNodeWithTag(tag).getBoundsInRoot()
        // Bar actions sit in the pinned action bar, below the list.
        val container = if (io.github.tavantuan24.asalife.fixtures.barItemId(tag) != null) "corner_action_bar" else list
        val viewport = composeRule.onNodeWithTag(container).getBoundsInRoot()
        assertTrue(full.height >= 48.dp && full.width >= 48.dp, "$tag smaller than 48dp $label")
        assertTrue(
            b.height + 1.dp >= full.height && b.width + 1.dp >= full.width,
            "$tag clipped from $full to $b $label",
        )
        assertTrue(b.top >= viewport.top - 1.dp && b.bottom <= viewport.bottom + 1.dp, "$tag clipped $label")
        runCatching { composeRule.wp4LabelFits(tag) }.onFailure { throw AssertionError("${it.message} $label", it) }
    }

    private fun assertNoOverlap(tags: List<String>, label: String) {
        val rects = tags.map { composeRule.onNodeWithTag(it).getBoundsInRoot() }
        for (i in rects.indices) for (j in i + 1 until rects.size) {
            val a = rects[i]
            val b = rects[j]
            val overlap = a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom
            assertFalse(overlap, "${tags[i]} overlaps ${tags[j]} $label")
        }
    }

    private fun assertTextFits(text: String, label: String) {
        val node = composeRule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode()
        val results = mutableListOf<TextLayoutResult>()
        node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
        assertTrue(results.isNotEmpty(), "no layout for $text")
        assertFalse(results.first().hasVisualOverflow, "$text overflows $label")
    }

    @Test
    fun pickedItem_isTriedOnAndActedOnFromTheBar() {
        show {
            CornerSample(
                initial = CornerSelection(CornerSection.Shop),
                inventory = Wp5States.owned(message = Wp5States.consumed),
            )
        }
        composeRule.onNodeWithTag("corner_preview").assertIsDisplayed()
        // Nothing picked yet: the worn item, else the first, so the bar always has an action.
        composeRule.onNodeWithTag("corner_action_bar").assertExists()
        assertTrue(composeRule.onAllNodes(hasTestTag("corner_trying_on")).fetchSemanticsNodes().isEmpty())
        composeRule.wp5Select("accessory_glasses")
        composeRule.onNodeWithTag("item_accessory_glasses")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Đang chọn"))
        composeRule.onNodeWithTag("corner_action_name").assertTextEquals("Kính tròn")
        composeRule.wp5ScrollTo("corner_trying_on")
        composeRule.onNodeWithTag("corner_trying_on").assertIsDisplayed()
        composeRule.onNodeWithTag("view_accessory_glasses").assertIsDisplayed()
        // Food is not worn, so picking it in Đồ của mình leaves the stage alone.
        composeRule.onNodeWithTag("corner_owned").performClick()
        composeRule.wp5ScrollTo("consume_food_bento")
        composeRule.onNodeWithTag("consume_food_bento").assertIsEnabled()
        assertTrue(composeRule.onAllNodes(hasTestTag("corner_trying_on")).fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("wp5_result")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, androidx.compose.ui.semantics.LiveRegionMode.Polite))
    }

    @Test
    fun sheetBackCloseAndFocus_restoreTheInvokingItem() {
        var inputMode: androidx.compose.ui.input.InputModeManager? = null
        show {
            inputMode = androidx.compose.ui.platform.LocalInputModeManager.current
            CornerSample(initial = CornerSelection(CornerSection.Shop))
        }
        composeRule.runOnUiThread { inputMode!!.requestInputMode(androidx.compose.ui.input.InputMode.Keyboard) }
        composeRule.waitForIdle()
        composeRule.wp5OpenDetails("food_latte")
        // While open, the list underneath is out of the accessibility tree.
        assertTrue(composeRule.onAllNodes(hasTestTag("view_food_latte")).fetchSemanticsNodes().isEmpty())
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodes(hasTestTag("wp5_detail")).fetchSemanticsNodes().isEmpty())
        assertFalse(composeRule.activity.isFinishing)
        composeRule.wp5OpenDetails("food_latte")
        composeRule.onNodeWithTag("wp5_detail_close").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodes(hasTestTag("wp5_detail")).fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("view_food_latte").assertIsFocused()
    }

    @Test
    fun loadingEmptyReadErrorAndRetainedPreview_remainTruthful() {
        show { CornerSample(shop = ShopUiState.Loading, inventory = InventoryUiState.Loading) }
        assertTrue(composeRule.onAllNodes(hasText("Đang đọc đồ trên máy…"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        // No invented zero balance while reading.
        assertTrue(composeRule.onAllNodes(hasTestTag("coin_balance")).fetchSemanticsNodes().isEmpty())
        var retries = 0
        show {
            CornerSample(
                initial = CornerSelection(),
                shop = ShopUiState.Error,
                inventory = InventoryUiState.Error(reconciliationPending = false),
                onRetryInventory = { retries += 1 },
                retainedInventory = Wp5States.snapshot(),
            )
        }
        composeRule.onNodeWithText("Chưa đọc được đồ trên máy. Bạn thử lại nhé.").assertIsDisplayed()
        composeRule.onNodeWithText("Đang hiển thị đồ đã đọc trước đó.").assertIsDisplayed()
        composeRule.onNodeWithTag("corner_preview").assertExists()
        composeRule.wp5ScrollTo("inventory_retry")
        composeRule.onNodeWithTag("inventory_retry").performClick()
        assertEquals(1, retries)
        show { CornerSample(inventory = InventoryUiState.Empty(io.github.tavantuan24.asalife.domain.model.CompanionEquipment(), null, false, false, 30L)) }
        composeRule.onNodeWithText("Bạn chưa có món nào. Ghé cửa hàng xem nhé.").assertIsDisplayed()
        composeRule.onNodeWithTag("owned_empty_open_shop").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("corner_shop").assertIsSelected()
        show {
            CornerSample(
                initial = CornerSelection(CornerSection.Shop, ShopCategory.FOOD),
                shop = Wp5States.shop(category = ShopCategory.FOOD, items = listOf(wp5ShopItem("accessory_beret"))),
            )
        }
        composeRule.onNodeWithText("Chưa có món trong danh mục này.").assertIsDisplayed()
    }

    @Test
    fun readError_keepsPendingScrollUntilRetryShowsContent() {
        var shop by mutableStateOf<ShopUiState>(ShopUiState.Error)
        val scrolled = mutableListOf<String>()
        RuntimeEnvironment.setQualifiers("w411dp-h420dp-xxhdpi")
        show {
            var selection by remember { mutableStateOf(CornerSelection(CornerSection.Shop)) }
            AsaCornerHost(
                selection = selection,
                shopState = shop,
                inventoryState = InventoryUiState.Loading,
                purchaseState = ShopPurchaseState.Idle,
                inventoryMutationsBlocked = false,
                character = null,
                onSelectionChange = { selection = it },
                onBuy = {},
                onEquip = {},
                onConsume = {},
                onRetryShop = {},
                onRetryInventory = {},
                onTapAsa = {},
                onOpenSmallTasks = null,
                motionAllowed = false,
                savedScroll = { key -> if (key == "Shop_ALL") CornerScroll(6, 0) else null },
                onScrolled = { key, scroll -> scrolled += key + "=" + scroll.index + "," + scroll.offset },
            )
        }
        composeRule.onNodeWithTag("shop_retry").assertIsDisplayed()
        composeRule.mainClock.advanceTimeBy(6_000)
        composeRule.waitForIdle()
        assertTrue(scrolled.isEmpty(), "a read error must not replace the saved scroll: " + scrolled)
        composeRule.runOnIdle { shop = ShopUiState.Loading }
        composeRule.waitForIdle()
        assertTrue(scrolled.isEmpty(), "retrying must still keep the pending scroll: " + scrolled)
        composeRule.runOnIdle { shop = Wp5States.shop() }
        composeRule.waitForIdle()
        assertTrue(
            scrolled.isNotEmpty() && scrolled.last().startsWith("Shop_ALL=6,"),
            "retry restored the pending index: " + scrolled,
        )
        val offset = composeRule.onNodeWithTag("shop_list").fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
        assertTrue(offset > 0f, "the list actually moved to the saved row")
    }

    @Test
    fun restoreAtListEnd_whileTabBarIsLate_landsWhereTheUserLeft() {
        RuntimeEnvironment.setQualifiers("w411dp-h640dp-xxhdpi")
        var bar by mutableStateOf(88.dp)
        var saved: CornerScroll? = null
        val scrolled = mutableListOf<String>()
        var round by mutableStateOf(0)
        val corner: @Composable () -> Unit = {
            // A new key is a fresh screen, as after process death; setContent alone keeps the old state.
            key(round) {
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f)) {
                        AsaCornerHost(
                            selection = CornerSelection(CornerSection.Shop),
                            shopState = Wp5States.shop(),
                            inventoryState = InventoryUiState.Loading,
                            purchaseState = ShopPurchaseState.Idle,
                            inventoryMutationsBlocked = false,
                            character = null,
                            onSelectionChange = {},
                            onBuy = {},
                            onEquip = {},
                            onConsume = {},
                            onRetryShop = {},
                            onRetryInventory = {},
                            onTapAsa = {},
                            onOpenSmallTasks = null,
                            motionAllowed = false,
                            savedScroll = { key -> if (key == "Shop_ALL") saved else null },
                            onScrolled = { key, scroll -> scrolled += key + "=" + scroll.index + "," + scroll.offset },
                        )
                    }
                    Spacer(Modifier.height(bar))
                }
            }
        }
        show(content = corner)
        repeat(6) { composeRule.onNodeWithTag("shop_list").performTouchInput { swipeUp() } }
        composeRule.waitForIdle()
        val end = scrolled.last()
        assertTrue(!end.endsWith("=0,0"), "scrolled to the end: $end")
        saved = end.substringAfter('=').split(',').let { CornerScroll(it[0].toInt(), it[1].toInt()) }

        // After process death the app's tab bar arrives a frame after the restored screen.
        composeRule.runOnIdle {
            scrolled.clear()
            bar = 0.dp
            round = 1
        }
        composeRule.waitForIdle()
        assertTrue(scrolled.isEmpty(), "the clamped position is not written back: $scrolled")
        composeRule.runOnIdle { bar = 88.dp }
        composeRule.waitForIdle()
        assertEquals(end, scrolled.lastOrNull(), "the end of the list must not stay clamped to the taller screen")
    }

    @Test
    fun busyAndRecoveryActions_keepTextVisibleAndOnTarget() {
        RuntimeEnvironment.setQualifiers("w360dp-h640dp-mdpi")
        RuntimeEnvironment.setFontScale(2f)
        show {
            CornerSample(
                inventory = Wp5States.owned(
                    busyItemId = "food_bento",
                    busyAction = Wp5States.consumeAction,
                ),
            )
        }
        composeRule.wp5ScrollTo("consume_food_bento")
        composeRule.wp4Operational("consume_food_bento")
        show {
            CornerSample(
                initial = CornerSelection(CornerSection.Shop, detailItemId = "accessory_beret"),
                shop = Wp5States.shop(items = Wp5States.catalog(), busyItemId = "accessory_beret", pending = true),
                inventory = Wp5States.ownedNoBeret(),
                purchase = ShopPurchaseState.Buying("accessory_beret"),
            )
        }
        composeRule.wp4Operational("buy_accessory_beret")
        show {
            CornerSample(
                initial = CornerSelection(CornerSection.Shop, detailItemId = "accessory_beret"),
                shop = Wp5States.shop(items = Wp5States.catalog()),
                inventory = Wp5States.ownedNoBeret(),
                purchase = ShopPurchaseState.Checking("accessory_beret"),
            )
        }
        composeRule.wp4Operational("wp5_detail_retry")
    }
}
