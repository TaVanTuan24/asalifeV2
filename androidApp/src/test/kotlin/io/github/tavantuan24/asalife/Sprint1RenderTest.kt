package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.domain.model.CompanionEquipment
import io.github.tavantuan24.asalife.domain.model.DailyQuest
import io.github.tavantuan24.asalife.domain.model.InventoryItem
import io.github.tavantuan24.asalife.domain.model.ItemType
import io.github.tavantuan24.asalife.domain.model.QuestAttempt
import io.github.tavantuan24.asalife.domain.model.QuestDefinition
import io.github.tavantuan24.asalife.domain.model.QuestStatus
import io.github.tavantuan24.asalife.domain.model.ShopItem
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.feature.home.HomeScreen
import io.github.tavantuan24.asalife.feature.home.HomeUiState
import io.github.tavantuan24.asalife.feature.quest.QuestsScreen
import io.github.tavantuan24.asalife.feature.quest.QuestsUiState
import io.github.tavantuan24.asalife.feature.corner.ShopScreen
import io.github.tavantuan24.asalife.feature.corner.ShopUiState
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import java.util.Locale
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w411dp-h1200dp-xxhdpi")
class Sprint1RenderTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
    }

    @Test
    fun quests_lightAndDark_matchGoldens() {
        showQuests(false)
        composeRule.onAllNodesWithText("Đã xong hôm nay")[0].assertIsDisplayed()
        composeRule.onAllNodesWithText("Mình làm xong rồi")[0].assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/quests_light.png")
        showQuests(true)
        composeRule.onNodeWithText("Việc nhỏ hôm nay").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/quests_dark.png")
    }

    @Test
    fun shop_lightAndDarkLargeFont_matchGoldens() {
        showShop(false)
        composeRule.onAllNodesWithText("Mũ beret")[0].assertIsDisplayed()
        composeRule.onAllNodesWithText("Đang đeo")[0].assertIsDisplayed()
        // The worn beret is picked first, so the action bar offers its details.
        val bounds = composeRule.onNodeWithTag("view_accessory_beret").getUnclippedBoundsInRoot()
        assertTrue((bounds.bottom - bounds.top) >= 48.dp)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/shop_light.png")
        org.robolectric.RuntimeEnvironment.setQualifiers("w411dp-h1200dp-night-xxhdpi")
        org.robolectric.RuntimeEnvironment.setFontScale(1.5f)
        showShop(true)
        composeRule.onNodeWithText("Cửa hàng").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/shop_dark_large_font.png")
    }

    @Test
    fun homeWithOutfit_lightAndDark_matchGoldens() {
        showHome(false)
        composeRule.onNodeWithTag("asa_character").assertIsDisplayed()
        composeRule.onNodeWithTag("asa_character").assertContentDescriptionContains("Bộ đồ ngủ", substring = true)
        kotlin.test.assertTrue(composeRule.onAllNodesWithTag("coin_balance").fetchSemanticsNodes().isEmpty())
        composeRule.onRoot().captureRoboImage("src/test/screenshots/home_outfit_light.png")
        showHome(true)
        composeRule.onNodeWithTag("asa_character").assertContentDescriptionContains("Bộ đồ ngủ", substring = true)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/home_outfit_dark.png")
    }

    private fun showQuests(dark: Boolean) {
        val date = LocalDate.parse("2026-11-03")
        val wake = DailyQuest(QuestDefinition("wake", "Thức dậy", "WAKE", 30L, 1, true), QuestAttempt("a", "wake", date, 1, QuestStatus.CLAIMED), 1, 30L)
        val start = DailyQuest(QuestDefinition("start_day", "Bắt đầu ngày làm việc hoặc học tập", "START_DAY", 20L, 1, true), QuestAttempt("b", "start_day", date, 1, QuestStatus.AVAILABLE), 0, 0L)
        val goal = DailyQuest(QuestDefinition("personal_goal", "Hoàn thành mục tiêu cá nhân", "PERSONAL_GOAL", 50L, 1, true), QuestAttempt("c", "personal_goal", date, 1, QuestStatus.AVAILABLE), 0, 0L)
        composeRule.activity.setContent {
            AsaV2Theme(darkTheme = dark) {
                ThemedSurface {
                    QuestsScreen(
                        QuestsUiState.Content(date, "UTC", 80L, 30L, 100L, listOf(wake, start, goal), null, null),
                        { _, _, _ -> },
                        {},
                        Modifier.fillMaxSize(),
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun showShop(dark: Boolean) {
        val bow = ShopItem("accessory_beret", ItemType.ACCESSORY, "Mũ beret", 80L, "accessory.beret.v1", false, true, 1L)
        val sakura = ShopItem("outfit_pajama", ItemType.OUTFIT, "Bộ đồ ngủ", 150L, "outfit.pajama.v1", false, true, 0L)
        composeRule.activity.setContent {
            io.github.tavantuan24.asalife.app.theme.AsaV2Theme(darkTheme = dark) {
                ThemedSurface {
                    ShopScreen(
                        ShopUiState.Content(
                            0L,
                            listOf(bow, sakura),
                            listOf(InventoryItem("accessory_beret", "Mũ beret", ItemType.ACCESSORY, "accessory.beret.v1", 1L, true)),
                            CompanionEquipment(accessoryId = "accessory_beret", accessoryName = "Mũ beret", accessoryAssetKey = "accessory.beret.v1"),
                            null,
                            null,
                            null,
                        ),
                        {},
                        {},
                        Modifier.fillMaxSize(),
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun showHome(dark: Boolean) {
        composeRule.activity.setContent {
            AsaV2Theme(darkTheme = dark) {
                ThemedSurface {
                    HomeScreen(
                        HomeUiState.Content(
                            profile = UserProfile("p", "Bạn", "UNSET", 0L),
                            coinBalance = 0L,
                            equippedOutfitId = "outfit_pajama",
                            equippedOutfitName = "Bộ đồ ngủ",
                            equippedOutfitAssetKey = "outfit.pajama.v1",
                        ),
                        onRetry = {},
                        onOpenSettings = {},
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }
}

@Composable
private fun ThemedSurface(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
    ) {
        content()
    }
}
