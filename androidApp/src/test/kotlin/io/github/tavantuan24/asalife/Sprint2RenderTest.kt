package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.printToString
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.art.AsaAnimationState
import io.github.tavantuan24.asalife.art.AsaExpression
import io.github.tavantuan24.asalife.art.AsaReactionPhase
import io.github.tavantuan24.asalife.domain.model.ShopSeeds
import io.github.tavantuan24.asalife.domain.model.CompanionEquipment
import io.github.tavantuan24.asalife.domain.model.InventoryItem
import io.github.tavantuan24.asalife.domain.model.ShopItem
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.feature.home.AsaPresentationState
import io.github.tavantuan24.asalife.feature.home.DialogueLineId
import io.github.tavantuan24.asalife.feature.home.HomeScreen
import io.github.tavantuan24.asalife.feature.home.HomeUiState
import io.github.tavantuan24.asalife.feature.corner.InventoryScreen
import io.github.tavantuan24.asalife.feature.corner.InventoryUiState
import io.github.tavantuan24.asalife.feature.corner.ShopCategory
import io.github.tavantuan24.asalife.feature.corner.ShopScreen
import io.github.tavantuan24.asalife.feature.corner.ShopUiState
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import java.util.Locale
import kotlin.time.Instant
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import io.github.tavantuan24.asalife.fixtures.wp5ScrollTo
import kotlin.test.assertEquals
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w411dp-h1200dp-xxhdpi")
class Sprint2RenderTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val now = Instant.parse("2026-11-03T12:00:00Z")

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
    }

    @Test
    fun homeWithBubble_lightAndDarkLargeFont_matchGoldens() {
        showHome(false, 1f)
        composeRule.onNodeWithText("Mình ở đây, cùng bạn nhé!").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s2_home_bubble_light.png")
        org.robolectric.RuntimeEnvironment.setQualifiers("w411dp-h1200dp-night-xxhdpi")
        org.robolectric.RuntimeEnvironment.setFontScale(1.5f)
        showHome(true, 1.5f)
        composeRule.onNodeWithTag("home_chat").assertIsDisplayed()
        composeRule.onNodeWithTag("open_settings").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s2_home_bubble_dark_large_font.png")
    }

    @Test
    fun eachAsaState_lightAndDark_matchGoldens() {
        AsaExpression.entries.forEach { expression ->
            showExpression(expression, false)
            composeRule.onNodeWithTag("asa_state_" + expression.name, useUnmergedTree = true).assertIsDisplayed()
            composeRule.onRoot().captureRoboImage("src/test/screenshots/s2_asa_" + expression.name.lowercase() + "_light.png")
            showExpression(expression, true)
            composeRule.onRoot().captureRoboImage("src/test/screenshots/s2_asa_" + expression.name.lowercase() + "_dark.png")
        }
    }

    @Test
    fun shopAllTen_lightAndDark_matchGoldens() {
        org.robolectric.RuntimeEnvironment.setQualifiers("w411dp-h4200dp-hdpi")
        showShop(false)
        // All twelve current items, reached through the lazy list rather than a computed grid height.
        assertEquals(20, ShopSeeds.all.size)
        ShopSeeds.all.forEach { seed ->
            composeRule.wp5ScrollTo("item_" + seed.id)
            composeRule.onNodeWithTag("item_" + seed.id).assertIsDisplayed()
            composeRule.onNodeWithTag("art_" + seed.id, useUnmergedTree = true).assertIsDisplayed()
        }
        composeRule.wp5ScrollTo("corner_title")
        composeRule.onNodeWithTag("corner_title").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Xu Asa").assertIsDisplayed()
        composeRule.onNodeWithTag("item_decor_teddy").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s2_shop_all_ten_light.png")
        org.robolectric.RuntimeEnvironment.setQualifiers("w411dp-h4200dp-night-hdpi")
        showShop(true)
        composeRule.onNodeWithTag("corner_title").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Xu Asa").assertIsDisplayed()
        composeRule.onNodeWithTag("item_decor_teddy").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s2_shop_all_ten_dark.png")
    }

    @Test
    fun inventory_lightAndDark_matchGoldens() {
        showInventory(false, eating = false)
        composeRule.onAllNodesWithText("Bộ đồ ngủ")[0].assertIsDisplayed() // tile; the action bar may repeat it
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s2_inventory_light.png")
        // Lower rows are virtualized; prove the food row is reachable after the capture.
        composeRule.wp5ScrollTo("owned_food_bento")
        composeRule.onNodeWithText("Cơm hộp").assertIsDisplayed()
        showInventory(true, eating = false)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s2_inventory_dark.png")
    }

    @Test
    fun eating_lightAndDark_matchGoldens() {
        showInventory(false, eating = true)
        composeRule.onNodeWithTag("asa_eating", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Ngon quá, cảm ơn bạn nhé!").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s2_eating_light.png")
        showInventory(true, eating = true)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s2_eating_dark.png")
    }

    private fun showHome(dark: Boolean, font: Float) {
        composeRule.activity.setContent {
            AsaV2Theme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    HomeScreen(
                        state = HomeUiState.Content(
                            profile = UserProfile("p", "Bạn", "UNSET", 0L),
                            coinBalance = 70L,
                            equippedAccessoryName = "Mũ beret",
                            equippedAccessoryAssetKey = "accessory.beret.v1",
                        ),
                        onRetry = {},
                        onOpenSettings = {},
                        onTapAsa = {},
                        character = presentation(AsaExpression.HAPPY, AsaReactionPhase.TAP_HAPPY, DialogueLineId.TAP_1, null),
                        motionAllowed = false,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun showExpression(expression: AsaExpression, dark: Boolean) {
        val phase = when (expression) {
            AsaExpression.IDLE, AsaExpression.SLEEPY -> AsaReactionPhase.REST
            AsaExpression.HAPPY -> AsaReactionPhase.TAP_HAPPY
            AsaExpression.TALKING -> AsaReactionPhase.TALKING
            AsaExpression.CELEBRATING -> AsaReactionPhase.CELEBRATING
        }
        composeRule.activity.setContent {
            AsaV2Theme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    HomeScreen(
                        state = HomeUiState.Content(UserProfile("p", "Bạn", "UNSET", 0L), 50L, equippedOutfitName = "Bộ đồ ngủ", equippedOutfitAssetKey = "outfit.pajama.v1", equippedAccessoryName = "Mũ beret", equippedAccessoryAssetKey = "accessory.beret.v1"),
                        onRetry = {},
                        onOpenSettings = {},
                        character = presentation(expression, phase, null, null),
                        motionAllowed = false,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun showShop(dark: Boolean) {
        val items = ShopSeeds.all.map { seed ->
            ShopItem(seed.id, seed.type, seed.name, seed.price, seed.assetKey, seed.isConsumable, true, 0L)
        }
        composeRule.activity.setContent {
            io.github.tavantuan24.asalife.app.theme.AsaV2Theme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    ShopScreen(
                        state = ShopUiState.Content(500L, items, emptyList(), CompanionEquipment(), null, null, null, false, ShopCategory.ALL),
                        onBuy = {},
                        onRetry = {},
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun showInventory(dark: Boolean, eating: Boolean) {
        val owned = listOf(
            InventoryItem("outfit_pajama", "Bộ đồ ngủ", "OUTFIT", "outfit.pajama.v1", 1, true),
            InventoryItem("accessory_glasses", "Kính tròn", "ACCESSORY", "accessory.glasses.v1", 1, false),
            InventoryItem("decor_vase", "Bình hoa anh đào", "DECORATION", "decor.vase.v1", 1, true),
            InventoryItem("food_bento", "Cơm hộp", "FOOD", "food.bento.v1", if (eating) 1 else 2, false),
            InventoryItem("decor_desk_lamp", "Đèn bàn", "DECORATION", "decor.desk_lamp.v1", 1, false),
        )
        val equipment = CompanionEquipment(outfitId = "outfit_pajama", outfitName = "Bộ đồ ngủ", outfitAssetKey = "outfit.pajama.v1", decorations = listOf(io.github.tavantuan24.asalife.domain.model.EquippedDecoration(io.github.tavantuan24.asalife.domain.model.RoomSlot.VASE, "decor_vase", "Bình hoa anh đào", "decor.vase.v1")))
        val phase = if (eating) AsaReactionPhase.EATING else AsaReactionPhase.REST
        val expression = if (eating) AsaExpression.HAPPY else AsaExpression.IDLE
        val line = if (eating) DialogueLineId.EAT_1 else null
        val food = if (eating) "food.bento.v1" else null
        composeRule.activity.setContent {
            io.github.tavantuan24.asalife.app.theme.AsaV2Theme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    InventoryScreen(
                        state = InventoryUiState.Content(20L, owned, equipment, null, null, null, false, ShopCategory.ALL, eating),
                        character = presentation(expression, phase, line, food),
                        onConsume = {},
                        onEquip = {},
                        onRetry = {},
                        onTapAsa = {},
                        onSelectCategory = {},
                        onBack = {},
                        motionAllowed = false,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun presentation(expression: AsaExpression, phase: AsaReactionPhase, line: DialogueLineId?, food: String?) = AsaPresentationState(
        AsaAnimationState(expression, phase, now, now, now, now, now, food, now),
        line,
    )
}
