package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.domain.overlay.BubbleQuickAction
import io.github.tavantuan24.asalife.domain.overlay.BubbleQuickActions
import io.github.tavantuan24.asalife.domain.overlay.BubbleSize
import io.github.tavantuan24.asalife.feature.overlay.FloatingAsaBubble
import io.github.tavantuan24.asalife.feature.overlay.FloatingAsaSettingsSection
import io.github.tavantuan24.asalife.feature.overlay.FloatingAsaUiState
import io.github.tavantuan24.asalife.feature.overlay.OverlayConsentScreen
import io.github.tavantuan24.asalife.feature.overlay.QuickActionsPanel
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import io.github.tavantuan24.asalife.fixtures.resetWp5Environment
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class Wp7OverlayUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
    }

    @After
    fun reset() = resetWp5Environment()

    private fun show(content: @Composable () -> Unit) {
        composeRule.activity.setContent {
            AsaV2Theme(darkTheme = false) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() }
            }
        }
        composeRule.waitForIdle()
    }

    private fun showSection(state: FloatingAsaUiState, onToggle: (Boolean) -> Unit = {}, onSize: (BubbleSize) -> Unit = {}) = show {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
            FloatingAsaSettingsSection(state = state, onToggle = onToggle, onSize = onSize)
        }
    }

    @Test
    fun consent_copyHierarchyAndPreview() {
        var allows = 0
        var laters = 0
        show { OverlayConsentScreen(onAllow = { allows += 1 }, onLater = { laters += 1 }, onBack = {}) }
        composeRule.onNodeWithTag("overlay_consent_title").assertTextContains("Cho Asa xuất hiện trên ứng dụng khác?")
        composeRule.onNodeWithTag("floating_asa_preview").assertIsDisplayed()
        composeRule.onNodeWithText("không đọc nội dung màn hình của ứng dụng khác", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Bạn có thể ẩn hoặc tắt ngay từ Asa nổi.").assertIsDisplayed()
        val allow = composeRule.onNodeWithTag("overlay_consent_allow").performScrollTo().assertTextContains("Mở cài đặt quyền")
        val later = composeRule.onNodeWithTag("overlay_consent_later").performScrollTo().assertTextContains("Để sau")
        assertTrue(allow.getUnclippedBoundsInRoot().height >= 56.dp, "primary keeps the larger target")
        assertTrue(later.getUnclippedBoundsInRoot().height >= 48.dp)
        assertTrue(composeRule.onAllNodes(hasTestTag("overlay_consent_back")).fetchSemanticsNodes().isEmpty(), "no duplicate back button")
        allow.performClick()
        later.performClick()
        assertEquals(1, allows)
        assertEquals(1, laters)
    }

    @Test
    fun settings_notGranted_neverShowsSwitchOn() {
        val toggles = mutableListOf<Boolean>()
        showSection(FloatingAsaUiState(enabled = false, awaitingConsent = true), onToggle = { toggles += it })
        composeRule.onNodeWithTag("settings_floating_asa").assertIsOff().assertTextContains("Bật Asa nổi")
        composeRule.onNodeWithTag("floating_asa_status").assertTextContains("Đang chờ bạn cấp quyền trong cài đặt của máy.")
        composeRule.onNodeWithTag("settings_floating_asa").performClick()
        // The row asks to turn on; it stays off until the caller's state says the session started.
        assertEquals(listOf(true), toggles)
        composeRule.onNodeWithTag("settings_floating_asa").assertIsOff()
    }

    @Test
    fun settings_revoked_returnsToOffWithStatus() {
        showSection(FloatingAsaUiState(enabled = false, revoked = true))
        composeRule.onNodeWithTag("settings_floating_asa").assertIsOff()
        composeRule.onNodeWithTag("floating_asa_banner").assertTextContains("đã bị thu hồi", substring = true)
        assertTrue(composeRule.onAllNodes(hasTestTag("floating_asa_status")).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun settings_sizeChipsAndPreview_workWhileOff() {
        var state by mutableStateOf(FloatingAsaUiState(enabled = false, size = BubbleSize.M))
        show {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                FloatingAsaSettingsSection(state = state, onToggle = {}, onSize = { state = state.copy(size = it) })
            }
        }
        composeRule.onNodeWithTag("bubble_size_m").assertIsSelected()
        composeRule.onNodeWithTag("floating_asa_preview_m", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("bubble_size_l").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bubble_size_l").assertIsSelected()
        val large = composeRule.onNodeWithTag("floating_asa_preview_l", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals(128f, large.width.value, 0.5f)
        composeRule.onNodeWithTag("floating_asa_preview").assert(hasContentDescription("Lớn", substring = true))
        composeRule.onNodeWithTag("settings_floating_asa").assertIsOff()
    }

    @Test
    fun settings_onStatus_andHelpExplainHideAndStop() {
        showSection(FloatingAsaUiState(enabled = true, size = BubbleSize.S))
        composeRule.onNodeWithTag("settings_floating_asa").assertIsOn()
        composeRule.onNodeWithTag("floating_asa_status").assertTextContains("Đã bật. Asa hiện khi bạn rời AsaLife.")
        composeRule.onNodeWithTag("floating_asa_help").performScrollTo()
            .assertTextContains("Hiện lại", substring = true)
            .assertTextContains("Tắt: bật lại ở đây", substring = true)
    }

    @Test
    fun panel_groupsNavigationAndControls_withClose() {
        val clicks = mutableListOf<BubbleQuickAction>()
        var closes = 0
        show { Box(Modifier.padding(16.dp)) { QuickActionsPanel(onAction = { clicks += it }, onClose = { closes += 1 }) } }
        val order = listOf("quick_open", "quick_quests", "quick_alarms", "quick_divider", "quick_hide", "quick_stop")
        val tops = order.map { composeRule.onNodeWithTag(it).getUnclippedBoundsInRoot().top.value }
        assertEquals(tops.sorted(), tops, "navigation rows, divider, then display controls")
        composeRule.onNodeWithTag("quick_open").assertTextContains("Mở AsaLife")
        composeRule.onNodeWithTag("quick_quests").assertTextContains("Việc nhỏ")
        composeRule.onNodeWithTag("quick_alarms").assertTextContains("Báo thức")
        composeRule.onNodeWithTag("quick_hide").assert(hasContentDescription("Ẩn Asa"))
        composeRule.onNodeWithTag("quick_stop").assert(hasContentDescription("Tắt Asa nổi"))
        listOf("quick_open", "quick_quests", "quick_alarms", "quick_hide", "quick_stop", "quick_close").forEach { tag ->
            val b = composeRule.onNodeWithTag(tag).getUnclippedBoundsInRoot()
            assertTrue(b.height >= 48.dp && b.width >= 48.dp, "$tag below 48dp")
        }
        composeRule.onNodeWithTag("quick_close").performClick()
        assertEquals(1, closes)
        order.filter { it != "quick_divider" }.forEach { composeRule.onNodeWithTag(it).performClick() }
        assertEquals(BubbleQuickActions.order, clicks)
    }

    @Test
    fun panel_at200PercentFont_staysUsable() {
        RuntimeEnvironment.setQualifiers("w360dp-h640dp-mdpi")
        RuntimeEnvironment.setFontScale(2f)
        val clicks = mutableListOf<BubbleQuickAction>()
        // A Box like the overlay row, so the panel is not stretched to the screen width.
        show { Box { QuickActionsPanel(onAction = { clicks += it }) } }
        val panel = composeRule.onNodeWithTag("quick_actions_panel").getUnclippedBoundsInRoot()
        assertTrue(panel.width <= 280.dp, "panel stays compact: ${panel.width}")
        listOf("quick_open", "quick_quests", "quick_alarms", "quick_hide", "quick_stop").forEach { tag ->
            composeRule.onNodeWithTag(tag).assertIsDisplayed().performClick()
        }
        assertEquals(BubbleQuickActions.order, clicks)
    }

    @Test
    fun panelOnAShortScreen_scrollsAllTheWayToTheDisplayControls() {
        RuntimeEnvironment.setFontScale(2f)
        val clicks = mutableListOf<BubbleQuickAction>()
        show {
            Box { QuickActionsPanel(onAction = { clicks += it }, modifier = Modifier.heightIn(max = 160.dp)) }
        }
        composeRule.onNodeWithTag("quick_open").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("quick_stop").assertIsNotDisplayed()
        repeat(2) { composeRule.onNodeWithTag("quick_actions_panel").performTouchInput { swipeUp() } }
        composeRule.onNodeWithTag("quick_hide").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("quick_stop").assertIsDisplayed().performClick()
        assertEquals(listOf(BubbleQuickAction.OPEN_APP, BubbleQuickAction.HIDE, BubbleQuickAction.STOP), clicks)
    }

    @Test
    fun panelOnAConstrainedScreen_keepsTheDisplayControlsVisible() {
        RuntimeEnvironment.setFontScale(2f)
        show {
            Box {
                QuickActionsPanel(
                    onAction = {},
                    modifier = Modifier.heightIn(max = 220.dp),
                    greeting = io.github.tavantuan24.asalife.feature.home.DialogueLineId.TAP_1,
                )
            }
        }
        composeRule.onNodeWithTag("quick_hide").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_stop").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_alarms").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("quick_stop").assertIsDisplayed()
    }

    @Test
    fun bubble_realTapOpens_dragMovesWithoutTap() {
        var taps = 0
        var drags = 0
        var dragEnds = 0
        show {
            Box(Modifier.padding(48.dp)) {
                FloatingAsaBubble(
                    size = BubbleSize.M,
                    motionAllowed = false,
                    onTap = { taps += 1 },
                    onDrag = { _, _ -> drags += 1 },
                    onDragEnd = { dragEnds += 1 },
                )
            }
        }
        // A finger tap that never passes touch slop must still open the shortcuts.
        composeRule.onNodeWithTag("floating_asa_character").performTouchInput { down(center); up() }
        composeRule.waitForIdle()
        assertEquals(1, taps)
        composeRule.onNodeWithTag("floating_asa_character").performTouchInput { swipeLeft(startX = right - 4f, endX = left + 4f) }
        composeRule.waitForIdle()
        assertEquals(1, taps, "a drag is not a tap")
        assertTrue(drags > 0)
        assertEquals(1, dragEnds)
        composeRule.onNodeWithTag("floating_asa_character").assert(hasClickAction())
    }

    @Test
    fun greeting_staysWhilePanelOpen_soRowsDoNotShift() {
        show {
            QuickActionsPanel(
                onAction = {},
                greeting = io.github.tavantuan24.asalife.feature.home.DialogueLineId.TAP_1,
            )
        }
        val before = composeRule.onNodeWithTag("quick_open").getUnclippedBoundsInRoot().top
        composeRule.mainClock.advanceTimeBy(5_000)
        composeRule.waitForIdle()
        assertEquals(before, composeRule.onNodeWithTag("quick_open").getUnclippedBoundsInRoot().top)
    }
}
