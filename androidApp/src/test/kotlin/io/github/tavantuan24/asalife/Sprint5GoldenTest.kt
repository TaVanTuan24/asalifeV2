package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import android.graphics.BitmapFactory
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import io.github.tavantuan24.asalife.art.AsaAnimationState
import io.github.tavantuan24.asalife.art.AsaExpression
import io.github.tavantuan24.asalife.art.AsaReactionPhase
import io.github.tavantuan24.asalife.data.local.ShopSeeds
import io.github.tavantuan24.asalife.domain.model.CompanionEquipment
import io.github.tavantuan24.asalife.domain.model.EquippedDecoration
import io.github.tavantuan24.asalife.domain.model.InventoryItem
import io.github.tavantuan24.asalife.domain.model.ItemType
import io.github.tavantuan24.asalife.domain.model.RoomSlot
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
import io.github.tavantuan24.asalife.feature.inventory.InventoryScreen
import io.github.tavantuan24.asalife.feature.inventory.InventoryUiState
import io.github.tavantuan24.asalife.feature.quest.QuestsScreen
import io.github.tavantuan24.asalife.feature.quest.QuestsUiState
import io.github.tavantuan24.asalife.feature.shop.ShopCategory
import io.github.tavantuan24.asalife.feature.shop.ShopScreen
import io.github.tavantuan24.asalife.feature.shop.ShopUiState
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import java.util.Locale
import kotlin.time.Instant
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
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

    @After
    fun restoreQualifiers() {
        RuntimeEnvironment.setFontScale(1f)
        RuntimeEnvironment.setQualifiers("w411dp-h1200dp-xxhdpi")
    }

    @Test
    fun homeCollapsed_lightAndDark_matchGoldens() {
        showHome(dark = false)
        composeRule.onNodeWithTag("home_greeting").assertIsDisplayed()
        composeRule.onNodeWithTag("home_chat").assertIsDisplayed()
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
    fun homeLabelledUtilities_matchesGolden() {
        captureReplacement("wp3_home_utilities_411x891_light_fs100.png") {
            Column(Modifier.fillMaxSize()) {
                HomeScreen(
                    state = HomeUiState.Content(UserProfile("wp3-user", "Nguyễn Thảo Uyên", "UNSET", 0L, nameProvided = true), 50L),
                    onRetry = {},
                    onOpenAlarms = {},
                    onOpenSettings = {},
                    character = AsaPresentationState(
                        AsaAnimationState(AsaExpression.IDLE, AsaReactionPhase.REST, now, now, null, now, now, null, now),
                        null,
                    ),
                    motionAllowed = false,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    summaryState = io.github.tavantuan24.asalife.feature.home.HomeSummaryState(
                        snapshot = io.github.tavantuan24.asalife.domain.time.TimeSnapshot(
                            now,
                            kotlinx.datetime.TimeZone.of("Asia/Saigon"),
                            LocalDate(2026, 11, 10),
                        ),
                        alarm = io.github.tavantuan24.asalife.feature.home.HomeUtilityState.Ready(
                            io.github.tavantuan24.asalife.feature.home.NextHomeAlarm("wp3-wed", Instant.parse("2026-11-11T00:00:00Z")),
                        ),
                        schedule = io.github.tavantuan24.asalife.feature.home.HomeUtilityState.Ready(
                            io.github.tavantuan24.asalife.feature.home.UpcomingHomeSchedule("study", "Học", 8 * 60 + 30, 11 * 60 + 30, false),
                        ),
                    ),
                )
                io.github.tavantuan24.asalife.app.AsaBottomBar(
                    selected = io.github.tavantuan24.asalife.app.AppTab.Today,
                    onSelect = {},
                )
            }
        }
        composeRule.onNodeWithText("Báo thức tiếp theo", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Học", substring = true).performScrollTo().assertIsDisplayed()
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
        composeRule.onNodeWithTag("home_chat").performClick()
        composeRule.onNodeWithText("Nhắn cho Asa").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_avatar_asa").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s5_home_chat_sheet.png")
    }

    @Test
    fun questsCards_lightDarkAndLarge_matchGoldens() {
        showQuests(dark = false)
        composeRule.onNodeWithText("Việc nhỏ hôm nay").assertIsDisplayed()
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
    fun houseCompatibilityRoute_showsOwnedDecorationsGolden() {
        captureReplacement("wp3_house_alias_411x891_light_fs100.png") {
            AsaTheme {
                io.github.tavantuan24.asalife.app.AsaCornerHost(
                    section = io.github.tavantuan24.asalife.app.CornerSection.Owned,
                    onSectionChange = {},
                    owned = {
                        InventoryScreen(
                            state = InventoryUiState.Content(
                                balance = 50L,
                                inventory = listOf(
                                    InventoryItem("decor_vase", "Bình hoa anh đào", ItemType.DECORATION, "decor.vase.v1", 1L, true),
                                ),
                                equipment = CompanionEquipment(
                                    decorations = listOf(
                                        EquippedDecoration(RoomSlot.VASE, "decor_vase", "Bình hoa anh đào", "decor.vase.v1"),
                                    ),
                                ),
                                busyItemId = null,
                                busyAction = null,
                                message = null,
                                pendingConsumption = false,
                                selectedCategory = ShopCategory.DECORATION,
                                eating = false,
                            ),
                            character = AsaPresentationState(
                                AsaAnimationState(AsaExpression.IDLE, AsaReactionPhase.REST, now, now, null, now, now, null, now),
                                null,
                            ),
                            onConsume = {},
                            onEquip = {},
                            onRetry = {},
                            onTapAsa = {},
                            onSelectCategory = {},
                            onBack = {},
                            motionAllowed = false,
                            modifier = Modifier.fillMaxSize(),
                        )
                    },
                    shop = {},
                )
            }
        }
        composeRule.onNodeWithText("Đồ của mình").assertIsDisplayed()
        composeRule.onNodeWithText("Bình hoa anh đào").assertIsDisplayed()
    }

    private fun captureReplacement(name: String, content: @Composable () -> Unit) {
        RuntimeEnvironment.setQualifiers("w411dp-h891dp-mdpi")
        RuntimeEnvironment.setFontScale(1f)
        composeRule.activity.setContent {
            io.github.tavantuan24.asalife.app.theme.AsaV2Theme(darkTheme = false) {
                Surface(
                    Modifier.size(411.dp, 891.dp).testTag("wp3_replacement"),
                    color = MaterialTheme.colorScheme.background,
                ) { content() }
            }
        }
        composeRule.waitForIdle()
        val path = "src/test/screenshots/" + name
        composeRule.onNodeWithTag("wp3_replacement").captureRoboImage(path)
        val bitmap = BitmapFactory.decodeFile(java.io.File(path).absolutePath)
        assertEquals(411, bitmap.width)
        assertEquals(891, bitmap.height)
    }

    private fun showHome(dark: Boolean, chat: ChatPanelState = ChatPanelState()) {
        val date = LocalDate.parse("2026-11-03")
        val zone = kotlinx.datetime.TimeZone.UTC
        composeRule.activity.setContent {
            io.github.tavantuan24.asalife.app.theme.AsaV2Theme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.fillMaxSize()) {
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
                            bottomChrome = 0.dp,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            chatState = chat,
                            summaryState = io.github.tavantuan24.asalife.feature.home.HomeSummaryState(
                                snapshot = io.github.tavantuan24.asalife.domain.time.TimeSnapshot(now, zone, date),
                                alarm = io.github.tavantuan24.asalife.feature.home.HomeUtilityState.Ready(null),
                                schedule = io.github.tavantuan24.asalife.feature.home.HomeUtilityState.Ready(null),
                            ),
                        )
                        io.github.tavantuan24.asalife.app.AsaBottomBar(
                            selected = io.github.tavantuan24.asalife.app.AppTab.Today,
                            onSelect = {},
                        )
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
            io.github.tavantuan24.asalife.app.theme.AsaV2Theme(darkTheme = dark) {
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
