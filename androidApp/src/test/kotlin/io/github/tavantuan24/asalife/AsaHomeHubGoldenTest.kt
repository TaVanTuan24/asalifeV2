package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.asahome.catalog.AsaHomeCatalog
import io.github.tavantuan24.asalife.asahome.economy.HomePurchaseResult
import io.github.tavantuan24.asalife.asahome.economy.Offer
import io.github.tavantuan24.asalife.asahome.economy.OfferStatus
import io.github.tavantuan24.asalife.feature.asahome.AsaHomeInventoryRow
import io.github.tavantuan24.asalife.feature.asahome.AsaHomeNotice
import io.github.tavantuan24.asalife.feature.asahome.AsaHomeProjectRow
import io.github.tavantuan24.asalife.feature.asahome.AsaHomeRoomChoice
import io.github.tavantuan24.asalife.feature.asahome.AsaHomeScreen
import io.github.tavantuan24.asalife.feature.asahome.AsaHomeStyleRow
import io.github.tavantuan24.asalife.feature.asahome.AsaHomeTab
import io.github.tavantuan24.asalife.feature.asahome.AsaHomeUiState
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import java.util.Locale
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w393dp-h851dp-xxhdpi")
class AsaHomeHubGoldenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val catalog = AsaHomeCatalog.default

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
    }

    @Test
    fun housesAndShop_lightAndDark() {
        capture(populated(AsaHomeTab.Houses), "asahome_hub_houses")
        capture(populated(AsaHomeTab.Shop), "asahome_hub_shop")
    }

    @Test
    fun inventoryEmptyAndPopulated_lightAndDark() {
        capture(populated(AsaHomeTab.Inventory).copy(inventory = emptyList()), "asahome_hub_inventory_empty")
        capture(populated(AsaHomeTab.Inventory), "asahome_hub_inventory")
    }

    @Test
    fun projectsStylesErrorAndNotice_lightAndDark() {
        capture(populated(AsaHomeTab.Projects), "asahome_hub_projects")
        capture(populated(AsaHomeTab.Styles), "asahome_hub_styles")
        capture(AsaHomeUiState(loading = false, failed = true, balance = 0), "asahome_hub_error")
        capture(
            populated(AsaHomeTab.Houses).copy(notice = AsaHomeNotice.Bought("Cây nhỏ A")),
            "asahome_hub_notice",
        )
    }

    @Test
    @Config(
        sdk = [36],
        application = RenderHostApplication::class,
        qualifiers = "w411dp-h1400dp-xxhdpi",
        fontScale = 1.6f,
    )
    fun houses_largeText() {
        show(populated(AsaHomeTab.Houses), dark = false)
        composeRule.onNodeWithTag("asahome_hub").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/asahome_hub_houses_large.png")
    }

    private fun capture(state: AsaHomeUiState, name: String) {
        show(state, dark = false)
        composeRule.onNodeWithTag("asahome_hub").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/${name}_light.png")
        show(state, dark = true)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/${name}_dark.png")
    }

    private fun show(state: AsaHomeUiState, dark: Boolean) {
        composeRule.activity.setContent {
            AsaV2Theme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AsaHomeScreen(
                        state = state,
                        onBack = {},
                        onTab = {},
                        onRetry = {},
                        onBuyHouse = {},
                        onSelectHouse = {},
                        onSelectRoom = {},
                        onBuyFurniture = {},
                        onStartProject = {},
                        onCompleteProject = {},
                        onApplyStyle = {},
                        onOpenRoom = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun populated(tab: AsaHomeTab): AsaHomeUiState {
        val starter = catalog.house(AsaHomeCatalog.STARTER_ROOM)!!
        val studio = catalog.house(AsaHomeCatalog.COZY_STUDIO)!!
        val rooms = catalog.rooms(AsaHomeCatalog.STARTER_ROOM).map { room ->
            AsaHomeRoomChoice(room.roomId, room.name, unlocked = true, active = room.roomId == "starter_main")
        }
        val plant = catalog.furniture("plant_small_a")!!
        val rug = catalog.furniture("rug_doormat")!!
        val bed = catalog.furniture("bed_single_pink")!!
        val sofa = catalog.furniture("sofa_corner_peach")!!
        val project = catalog.projects(AsaHomeCatalog.STARTER_ROOM).first()
        val styles = catalog.styles.take(4).mapIndexed { i, style ->
            AsaHomeStyleRow(style, unlocked = i < 3, applied = i == 0)
        }
        return AsaHomeUiState(
            loading = false,
            failed = false,
            tab = tab,
            balance = 1250L,
            activeHouseId = AsaHomeCatalog.STARTER_ROOM,
            activeRoomId = "starter_main",
            rooms = rooms,
            houses = listOf(
                Offer(starter, starter.price, OfferStatus.Owned, owned = 1L),
                Offer(studio, studio.price, OfferStatus.Available),
            ),
            shop = listOf(
                Offer(plant, plant.price, OfferStatus.Available),
                Offer(rug, rug.price, OfferStatus.TooExpensive(missing = 10L)),
                Offer(bed, bed.price, OfferStatus.Owned, owned = 1L),
                Offer(sofa, sofa.price, OfferStatus.Locked(HomePurchaseResult.TierTooLow(requiredTier = 2, currentTier = 0))),
            ),
            inventory = listOf(
                AsaHomeInventoryRow(bed, quantity = 1L, placed = 1L),
                AsaHomeInventoryRow(plant, quantity = 2L, placed = 0L),
            ),
            projects = listOf(AsaHomeProjectRow(Offer(project, project.cost, OfferStatus.Available), recordId = null, remainingMinutes = 0L)),
            styles = styles,
        )
    }
}
