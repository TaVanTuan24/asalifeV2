package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.domain.overlay.BubbleEdge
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
            .assertTextContains("Ẩn: Asa hiện lại khi bạn mở rồi rời AsaLife", substring = true)
            .assertTextContains("Tắt: tắt hẳn", substring = true)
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
        composeRule.onNodeWithTag("quick_hide").assertTextContains("Ẩn Asa")
            .assertTextContains("Hiện lại khi bạn mở rồi rời AsaLife", substring = true)
        composeRule.onNodeWithTag("quick_stop").assertTextContains("Tắt Asa nổi")
            .assertTextContains("Bật lại trong Cài đặt", substring = true)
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
            composeRule.onNodeWithTag(tag).performScrollTo().assertIsDisplayed().performClick()
        }
        assertEquals(BubbleQuickActions.order, clicks)
    }

    @Test
    fun panelOpen_onNarrowScreen_keepsBubbleSize() {
        RuntimeEnvironment.setQualifiers("w360dp-h640dp-mdpi")
        show {
            Box {
                FloatingAsaBubble(
                    size = BubbleSize.M,
                    edge = BubbleEdge.RIGHT,
                    panelOpen = true,
                    line = null,
                    motionAllowed = false,
                    onTap = {},
                    onDrag = { _, _ -> },
                    onDragEnd = {},
                    onAction = {},
                    onGreetingFinished = {},
                )
            }
        }
        val character = composeRule.onNodeWithTag("floating_asa_character").getUnclippedBoundsInRoot()
        assertEquals(96f, character.width.value, 0.5f)
        val panel = composeRule.onNodeWithTag("quick_actions_panel").getUnclippedBoundsInRoot()
        assertTrue(panel.right <= character.left + 0.5.dp, "panel sits beside Asa without overlap")
    }

    @Test
    fun panelAllSizesAndEdges_at200Percent_staysInsideSafeViewport() {
        val viewports = listOf("w360dp-h640dp-mdpi", "w411dp-h891dp-mdpi", "w640dp-h360dp-land-mdpi")
        val lines = listOf(
            null to "silent",
            io.github.tavantuan24.asalife.feature.home.DialogueLineId.TAP_1 to "greeting",
        )
        BubbleSize.entries.forEach { size ->
            BubbleEdge.entries.forEach { edge ->
                viewports.forEach { qualifiers ->
                    lines.forEach { (line, lineName) ->
                    RuntimeEnvironment.setQualifiers(qualifiers)
                    RuntimeEnvironment.setFontScale(2f)
                    val label = size.name + " " + edge.name + " " + qualifiers + " " + lineName
                    show {
                        val topInset = 24.dp
                        val bottomInset = 16.dp
                        val cutoutInset = 8.dp
                        Box(Modifier.fillMaxSize().testTag("overlay_screen")) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .padding(
                                        start = if (edge == BubbleEdge.LEFT) cutoutInset else 0.dp,
                                        top = topInset,
                                        end = if (edge == BubbleEdge.RIGHT) cutoutInset else 0.dp,
                                        bottom = bottomInset,
                                    )
                                    .testTag("overlay_safe_viewport"),
                            ) {
                            FloatingAsaBubble(
                                size = size,
                                edge = edge,
                                panelOpen = true,
                                line = line,
                                motionAllowed = false,
                                onTap = {},
                                onDrag = { _, _ -> },
                                onDragEnd = {},
                                onAction = {},
                                onGreetingFinished = {},
                                modifier = Modifier.align(if (edge == BubbleEdge.RIGHT) Alignment.TopEnd else Alignment.TopStart),
                            )
                            }
                        }
                    }
                    val root = composeRule.onNodeWithTag("overlay_screen").getUnclippedBoundsInRoot()
                    val safe = composeRule.onNodeWithTag("overlay_safe_viewport").getUnclippedBoundsInRoot()
                    assertTrue(safe.top >= root.top + 24.dp - 0.5.dp, "status inset missing $label")
                    assertTrue(safe.bottom <= root.bottom - 16.dp + 0.5.dp, "navigation inset missing $label")
                    val sideGap = if (edge == BubbleEdge.LEFT) safe.left - root.left else root.right - safe.right
                    assertTrue(sideGap >= 8.dp - 0.5.dp, "cutout inset missing $label")
                    val bubble = composeRule.onNodeWithTag("floating_asa_bubble").getUnclippedBoundsInRoot()
                    val character = composeRule.onNodeWithTag("floating_asa_character").getUnclippedBoundsInRoot()
                    val panelFull = composeRule.onNodeWithTag("quick_actions_panel").getUnclippedBoundsInRoot()
                    val panelVisible = composeRule.onNodeWithTag("quick_actions_panel").getBoundsInRoot()
                    assertTrue(bubble.left >= safe.left - 1.dp && bubble.right <= safe.right + 1.dp, "bubble wide $label")
                    assertTrue(bubble.top >= safe.top - 1.dp && bubble.bottom <= safe.bottom + 1.dp, "bubble tall $label")
                    assertTrue(panelFull.left >= safe.left - 1.dp && panelFull.right <= safe.right + 1.dp, "panel wide $label")
                    assertTrue(panelFull.top >= safe.top - 1.dp && panelFull.bottom <= safe.bottom + 1.dp, "panel tall $label")
                    assertTrue(panelVisible.height + 1.dp >= panelFull.height, "panel clipped $label")
                    assertEquals(size.dp.toFloat(), character.width.value, 1f, "Asa keeps its size $label")
                    val beside = if (edge == BubbleEdge.RIGHT) panelFull.right <= character.left + 1.dp else character.right <= panelFull.left + 1.dp
                    assertTrue(beside, "panel overlaps Asa $label")
                    composeRule.wp4LabelFits("quick_actions_panel")
                    if (line != null) composeRule.wp4LabelFits("asa_bubble")
                    listOf("quick_open", "quick_quests", "quick_alarms", "quick_hide", "quick_stop", "quick_close").forEach { tag ->
                        composeRule.onNodeWithTag(tag).performScrollTo()
                        val action = composeRule.onNodeWithTag(tag).getUnclippedBoundsInRoot()
                        val seen = composeRule.onNodeWithTag(tag).getBoundsInRoot()
                        assertTrue(action.height >= 48.dp && action.width >= 48.dp, "$tag small $label")
                        assertTrue(seen.top >= panelVisible.top - 1.dp && seen.bottom <= panelVisible.bottom + 1.dp, "$tag outside panel $label")
                        assertTrue(seen.height + 1.dp >= action.height && seen.width + 1.dp >= action.width, "$tag clipped $label")
                        composeRule.wp4LabelFits(tag)
                    }
                    }
                }
            }
        }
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
                    edge = BubbleEdge.RIGHT,
                    panelOpen = false,
                    line = null,
                    motionAllowed = false,
                    onTap = { taps += 1 },
                    onDrag = { _, _ -> drags += 1 },
                    onDragEnd = { dragEnds += 1 },
                    onAction = {},
                    onGreetingFinished = {},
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
        var finished = 0
        var panelOpen by mutableStateOf(true)
        show {
            Box(Modifier.padding(16.dp)) {
                FloatingAsaBubble(
                    size = BubbleSize.M,
                    edge = BubbleEdge.RIGHT,
                    panelOpen = panelOpen,
                    line = io.github.tavantuan24.asalife.feature.home.DialogueLineId.TAP_1,
                    motionAllowed = false,
                    onTap = {},
                    onDrag = { _, _ -> },
                    onDragEnd = {},
                    onAction = {},
                    onGreetingFinished = { finished += 1 },
                )
            }
        }
        val before = composeRule.onNodeWithTag("quick_close").getUnclippedBoundsInRoot().top
        composeRule.mainClock.advanceTimeBy(5_000)
        composeRule.waitForIdle()
        assertEquals(0, finished, "no timeout while the shortcuts are open")
        assertEquals(before, composeRule.onNodeWithTag("quick_close").getUnclippedBoundsInRoot().top)
        panelOpen = false
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(5_000)
        composeRule.waitForIdle()
        assertEquals(1, finished)
    }
}
