package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import io.github.tavantuan24.asalife.art.AsaAnimationState
import io.github.tavantuan24.asalife.art.AsaExpression
import io.github.tavantuan24.asalife.art.AsaReactionPhase
import io.github.tavantuan24.asalife.data.local.ShopSeeds
import io.github.tavantuan24.asalife.domain.model.CompanionEquipment
import io.github.tavantuan24.asalife.domain.model.DailyQuest
import io.github.tavantuan24.asalife.domain.model.QuestAttempt
import io.github.tavantuan24.asalife.domain.model.QuestDefinition
import io.github.tavantuan24.asalife.domain.model.QuestStatus
import io.github.tavantuan24.asalife.domain.model.ShopItem
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.feature.chat.ChatPanelState
import io.github.tavantuan24.asalife.feature.home.AsaPresentationState
import io.github.tavantuan24.asalife.feature.home.HomeScreen
import io.github.tavantuan24.asalife.feature.home.HomeUiState
import io.github.tavantuan24.asalife.platform.ChatMessage
import io.github.tavantuan24.asalife.feature.house.HouseScreen
import io.github.tavantuan24.asalife.feature.quest.QuestsScreen
import io.github.tavantuan24.asalife.feature.quest.QuestsUiState
import io.github.tavantuan24.asalife.feature.shop.ShopCategory
import io.github.tavantuan24.asalife.feature.shop.ShopScreen
import io.github.tavantuan24.asalife.feature.shop.ShopUiState
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import java.util.Locale
import kotlin.time.Instant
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
class Sprint5GoldenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val now = Instant.parse("2026-11-03T12:00:00Z")

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
    }

    @Test
    fun homeCollapsed_lightAndDark_matchGoldens() {
        showHome(dark = false)
        composeRule.onNodeWithTag("home_menu").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_fab").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s5_home_collapsed_light.png")
        showHome(dark = true)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s5_home_collapsed_dark.png")
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h1200dp-xxhdpi", fontScale = 2.0f)
    fun homeLargeFont_matchesGolden() {
        showHome(dark = false)
        composeRule.onNodeWithTag("asa_character").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s5_home_large_font.png")
    }

    @Test
    fun homeMenuOpen_matchesGolden() {
        showHome(dark = false)
        composeRule.onNodeWithTag("home_menu").performClick()
        composeRule.onNodeWithTag("open_schedule").assertIsDisplayed()
        composeRule.onNodeWithTag("open_inventory").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s5_home_menu_open.png")
    }

    @Test
    fun homeChatSheet_matchesGolden() {
        showHome(
            dark = false,
            chat = ChatPanelState(
                lines = listOf(
                    ChatMessage("u", "user", "hi", 1L),
                    ChatMessage("a", "assistant", "Hi hi! Asa đây.", 2L),
                ),
            ),
        )
        composeRule.onNodeWithTag("chat_fab").performClick()
        composeRule.onNodeWithText("Nhắn cho Asa").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_avatar_asa").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s5_home_chat_sheet.png")
    }

    @Test
    fun questsCards_lightDarkAndLarge_matchGoldens() {
        showQuests(dark = false)
        composeRule.onNodeWithText("Nhiệm vụ hôm nay").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s5_quests_cards_light.png")
        showQuests(dark = true)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s5_quests_cards_dark.png")
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h1600dp-xxhdpi", fontScale = 2.0f)
    fun questsCardsLarge_matchesGolden() {
        showQuests(dark = false)
        composeRule.onNodeWithTag("quest_wake").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s5_quests_cards_large.png")
    }

    @Test
    fun shopGrid_lightAndDark_matchGoldens() {
        showShop(dark = false, category = ShopCategory.ALL)
        composeRule.onNodeWithText("Mũ beret").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s5_shop_grid_light.png")
        showShop(dark = true, category = ShopCategory.ALL)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s5_shop_grid_dark.png")
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h1600dp-xxhdpi", fontScale = 2.0f)
    fun shopGridLarge_matchesGolden() {
        showShop(dark = false, category = ShopCategory.ALL)
        composeRule.onNodeWithTag("buy_accessory_beret").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s5_shop_grid_large.png")
    }

    @Test
    fun shopCategoryFood_matchesGolden() {
        showShop(dark = false, category = ShopCategory.FOOD)
        composeRule.onNodeWithText("Cơm hộp").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s5_shop_category_food.png")
    }

    @Test
    fun housePlaceholder_matchesGolden() {
        composeRule.activity.setContent {
            AsaTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    HouseScreen()
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("đang phát triển", substring = true).assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s5_house_placeholder.png")
    }

    private fun showHome(dark: Boolean, chat: ChatPanelState = ChatPanelState()) {
        composeRule.activity.setContent {
            AsaTheme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize()) {
                        HomeScreen(
                            state = HomeUiState.Content(UserProfile("p", "Bạn", "UNSET", 0L), 0L),
                            onRetry = {},
                            onOpenAlarms = {},
                            onOpenSettings = {},
                            character = AsaPresentationState(
                                AsaAnimationState(
                                    AsaExpression.IDLE,
                                    AsaReactionPhase.REST,
                                    now,
                                    now,
                                    null,
                                    now,
                                    now,
                                    null,
                                    now,
                                ),
                                null,
                            ),
                            motionAllowed = false,
                            bottomChrome = 96.dp,
                            modifier = Modifier.fillMaxSize(),
                            chatState = chat,
                        )
                        TranslucentTabs(Modifier.align(Alignment.BottomCenter))
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun showQuests(dark: Boolean) {
        val date = LocalDate.parse("2026-11-03")
        val wake = DailyQuest(
            QuestDefinition("wake", "Thức dậy", "WAKE", 30L, 1, true),
            QuestAttempt("a", "wake", date, 1, QuestStatus.CLAIMED),
            1,
            30L,
        )
        val start = DailyQuest(
            QuestDefinition("start_day", "Bắt đầu ngày làm việc hoặc học tập", "START_DAY", 20L, 1, true),
            QuestAttempt("b", "start_day", date, 1, QuestStatus.AVAILABLE),
            0,
            0L,
        )
        val goal = DailyQuest(
            QuestDefinition("personal_goal", "Hoàn thành mục tiêu cá nhân", "PERSONAL_GOAL", 50L, 1, true),
            QuestAttempt("c", "personal_goal", date, 1, QuestStatus.AVAILABLE),
            0,
            0L,
        )
        composeRule.activity.setContent {
            AsaTheme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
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

    private fun showShop(dark: Boolean, category: ShopCategory) {
        val items = ShopSeeds.all.map { seed ->
            val owned = if (seed.id == "accessory_beret") 1L else 0L
            ShopItem(seed.id, seed.type, seed.name, seed.price, seed.assetKey, seed.isConsumable, true, owned)
        }
        composeRule.activity.setContent {
            AsaTheme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    ShopScreen(
                        state = ShopUiState.Content(
                            balance = 80L,
                            items = items,
                            inventory = emptyList(),
                            equipment = CompanionEquipment(accessoryId = "accessory_beret", accessoryName = "Mũ beret"),
                            busyItemId = null,
                            busyAction = null,
                            message = null,
                            selectedCategory = category,
                        ),
                        onBuy = {},
                        onRetry = {},
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }
}

@Composable
private fun TranslucentTabs(modifier: Modifier = Modifier) {
    NavigationBar(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
        tonalElevation = 0.dp,
    ) {
        listOf("Trang chủ" to true, "Nhiệm vụ" to false, "Cửa hàng" to false, "Nhà" to false).forEach { (label, selected) ->
            NavigationBarItem(
                selected = selected,
                onClick = {},
                icon = { Box(Modifier.size(24.dp)) },
                label = { Text(label) },
            )
        }
    }
}
