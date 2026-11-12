package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.components.AsaCard
import io.github.tavantuan24.asalife.app.components.AsaChoiceChip
import io.github.tavantuan24.asalife.app.components.AsaChipSelection
import io.github.tavantuan24.asalife.app.components.checkAsaEmptyAction
import io.github.tavantuan24.asalife.app.components.AsaEmptyState
import io.github.tavantuan24.asalife.app.components.AsaErrorState
import io.github.tavantuan24.asalife.app.components.AsaIconButton
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.components.AsaTextButton
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import io.github.tavantuan24.asalife.fixtures.Wp1Failure
import io.github.tavantuan24.asalife.fixtures.Wp1PrimaryLabel
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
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
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w411dp-h891dp-mdpi")
class AsaComponentsUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val savedLocale = Locale.getDefault()

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
    }

    @After
    fun restore() {
        Locale.setDefault(savedLocale)
        RuntimeEnvironment.setFontScale(1f)
        RuntimeEnvironment.setQualifiers("w411dp-h891dp-mdpi")
    }

    @Test
    fun primaryButton_clicksOnceAndLoadingBlocksInput() {
        var clicks = 0
        val loading = mutableStateOf(false)
        show {
            AsaPrimaryButton(
                label = Wp1PrimaryLabel,
                onClick = {
                    clicks += 1
                    loading.value = true
                },
                loading = loading.value,
                modifier = Modifier.fillMaxWidth().testTag("primary"),
            )
        }
        composeRule.onNodeWithTag("primary").performClick()
        assertEquals(1, clicks)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("primary").performTouchInput { click() }
        composeRule.onNodeWithTag("primary").performClick()
        assertEquals(1, clicks)
        composeRule.onNodeWithText(Wp1PrimaryLabel).assertExists()
        composeRule.onNode(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Đang lưu…")).assertExists()
        assertEquals(0, composeRule.onAllNodesWithText("Đang lưu…").fetchSemanticsNodes().size)
    }

    @Test
    fun secondaryAndTextButtons_exposeRoleAndDisabledState() {
        var secondary = 0
        var textClicks = 0
        show {
            AsaSecondaryButton("Để sau", { secondary += 1 }, modifier = Modifier.testTag("secondary"))
            AsaTextButton("Đóng", { textClicks += 1 }, enabled = false, modifier = Modifier.testTag("text"))
        }
        val button = composeRule.onNodeWithText("Để sau").fetchSemanticsNode()
        assertEquals(Role.Button, button.config.getOrNull(SemanticsProperties.Role))
        assertTrue(button.config.contains(SemanticsActions.OnClick))
        val textNodes = composeRule.onAllNodesWithText("Để sau", useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue(textNodes.none { it.config.contains(SemanticsActions.OnClick) })
        composeRule.onNodeWithTag("secondary").performClick()
        assertEquals(1, secondary)
        composeRule.onNodeWithTag("text").assertIsNotEnabled()
        runCatching { composeRule.onNodeWithTag("text").performClick() }
        assertEquals(0, textClicks)
    }

    @Test
    fun iconButton_hasOneVietnameseLabelAndFortyEightDpBounds() {
        var clicks = 0
        show {
            AsaIconButton("Đóng bảng mẫu", { clicks += 1 }, modifier = Modifier.testTag("icon")) {
                Text("x")
            }
        }
        val node = composeRule.onNodeWithContentDescription("Đóng bảng mẫu")
        node.assertIsDisplayed()
        val bounds = node.getUnclippedBoundsInRoot()
        assertTrue(bounds.right - bounds.left >= 48.dp)
        assertTrue(bounds.bottom - bounds.top >= 48.dp)
        assertEquals(1, composeRule.onAllNodesWithContentDescription("Đóng bảng mẫu").fetchSemanticsNodes().size)
        node.performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun singleChoiceChip_exposesSelectionAndVisibleCheck() {
        val selected = mutableStateOf(false)
        show {
            AsaChoiceChip(
                label = "Tất cả",
                selected = selected.value,
                onClick = { selected.value = true },
                modifier = Modifier.testTag("chip"),
            )
        }
        val chip = composeRule.onNodeWithTag("chip")
        chip.assertIsNotSelected()
        assertEquals(Role.RadioButton, chip.fetchSemanticsNode().config.getOrNull(SemanticsProperties.Role))
        assertTrue(chip.fetchSemanticsNode().config.contains(SemanticsActions.OnClick))
        assertEquals(0, composeRule.onAllNodesWithTag("asa_chip_check", useUnmergedTree = true).fetchSemanticsNodes().size)
        chip.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chip").assertIsSelected()
        composeRule.onNodeWithTag("asa_chip_check", useUnmergedTree = true).assertExists()
    }

    @Test
    fun multipleChoiceChip_exposesToggleStateAndVisibleCheck() {
        val selected = mutableStateOf(false)
        show {
            AsaChoiceChip(
                label = "Thứ Hai",
                selected = selected.value,
                onClick = { selected.value = !selected.value },
                selection = AsaChipSelection.Multiple,
                modifier = Modifier.testTag("multi"),
            )
        }
        val chip = composeRule.onNodeWithTag("multi")
        chip.assertIsOff()
        chip.assertIsNotSelected()
        val before = chip.getUnclippedBoundsInRoot().let { it.right - it.left }
        chip.performClick()
        composeRule.waitForIdle()
        val afterNode = composeRule.onNodeWithTag("multi")
        afterNode.assertIsOn()
        afterNode.assertIsSelected()
        assertEquals(before, afterNode.getUnclippedBoundsInRoot().let { it.right - it.left })
        composeRule.onNodeWithTag("asa_chip_check", useUnmergedTree = true).assertExists()
    }

    @Test
    fun wrappedControls_haveNonOverlappingFortyEightDpTargets() {
        listOf(360 to 640, 411 to 891).forEach { (width, height) ->
            listOf(1f, 1.3f, 1.6f, 2f).forEach { scale ->
                RuntimeEnvironment.setQualifiers("w" + width + "dp-h" + height + "dp-mdpi")
                RuntimeEnvironment.setFontScale(scale)
                val hits = mutableStateOf(0)
                showWrapped(width, height, hits)
                val tags = listOf("chip_a", "chip_b", "chip_c")
                val bounds = tags.map { tag ->
                    val node = composeRule.onNodeWithTag(tag).performScrollTo()
                    val rect = node.getUnclippedBoundsInRoot()
                    assertTrue(rect.right - rect.left >= 48.dp, tag + " width " + (rect.right - rect.left) + " at " + scale)
                    assertTrue(rect.bottom - rect.top >= 48.dp, tag + " height " + (rect.bottom - rect.top) + " at " + scale)
                    node.performTouchInput { click(Offset(2f, this.height / 2f)) }
                    rect
                }
                for (i in bounds.indices) {
                    for (j in i + 1 until bounds.size) {
                        assertFalse(overlaps(bounds[i], bounds[j]), "overlap " + tags[i] + " " + tags[j])
                    }
                }
                assertEquals(3, hits.value)
            }
        }
    }

    @Test
    fun longPrimaryCta_atTwoHundredPercent_hasNoTextOverflow() {
        listOf(360 to 640, 411 to 891).forEach { (width, height) ->
            RuntimeEnvironment.setQualifiers("w" + width + "dp-h" + height + "dp-mdpi")
            RuntimeEnvironment.setFontScale(2f)
            show {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    AsaPrimaryButton(Wp1PrimaryLabel, {}, Modifier.fillMaxWidth().testTag("cta"))
                }
            }
            composeRule.onNodeWithTag("cta").performScrollTo().assertIsDisplayed()
            val results = mutableListOf<TextLayoutResult>()
            composeRule.onNodeWithText(Wp1PrimaryLabel, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) {
                it(results)
            }
            val layout = results.single()
            assertTextWithinConstraints(layout, Wp1PrimaryLabel)
            assertTrue(layout.lineCount > 1)
            for (line in 0 until layout.lineCount) assertFalse(layout.isLineEllipsized(line))
            val button = composeRule.onNodeWithTag("cta").getUnclippedBoundsInRoot()
            val root = composeRule.onRoot().getUnclippedBoundsInRoot()
            assertTrue(button.left >= root.left && button.right <= root.right)
        }
    }

    @Test
    fun loadingButton_keepsWidthAndAnnouncesOneBusyState() {
        val loading = mutableStateOf(false)
        show {
            AsaPrimaryButton(
                label = Wp1PrimaryLabel,
                onClick = {},
                loading = loading.value,
                modifier = Modifier.widthIn(max = 240.dp).testTag("busy"),
            )
        }
        val idle = composeRule.onNodeWithTag("busy").getUnclippedBoundsInRoot().let { it.right - it.left }
        loading.value = true
        composeRule.waitForIdle()
        val busy = composeRule.onNodeWithTag("busy").getUnclippedBoundsInRoot().let { it.right - it.left }
        assertEquals(idle, busy)
        assertEquals(0, composeRule.onAllNodesWithText("Đang lưu…", useUnmergedTree = true).fetchSemanticsNodes().size)
        assertEquals(1, composeRule.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Đang lưu…")).fetchSemanticsNodes().size)
        assertEquals(1, composeRule.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)).fetchSemanticsNodes().size)
    }

    @Test
    fun emptyAndErrorStates_atTwoHundredPercent_keepActionsReachable() {
        RuntimeEnvironment.setFontScale(2f)
        RuntimeEnvironment.setQualifiers("w360dp-h640dp-mdpi")
        val thrown = runCatching { checkAsaEmptyAction("x", null) }.exceptionOrNull()
        assertNotNull(thrown)
        assertTrue(thrown is IllegalArgumentException)
        checkAsaEmptyAction(null, null)
        checkAsaEmptyAction("x") {}
        val retries = mutableIntStateOf(0)
        val draft = mutableStateOf("")
        val showError = mutableStateOf(true)
        show {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                androidx.compose.material3.OutlinedTextField(
                    value = draft.value,
                    onValueChange = { draft.value = it },
                    modifier = Modifier.testTag("draft_field"),
                )
                AsaEmptyState(
                    title = "Chưa có nội dung",
                    body = "Mình bắt đầu từ một việc nhỏ nhé?",
                    actionLabel = "Thêm việc đầu tiên",
                    onAction = {},
                )
                if (showError.value) {
                    AsaErrorState(Wp1Failure, onRetry = { retries.intValue += 1 })
                }
            }
        }
        composeRule.onNodeWithText("Thêm việc đầu tiên").performScrollTo().assertIsDisplayed()
        assertNoOverflow("Thêm việc đầu tiên")
        composeRule.onNodeWithText("Thử lại").performScrollTo().assertIsDisplayed()
        assertNoOverflow("Thử lại")
        composeRule.onNodeWithTag("draft_field").performScrollTo().performTextInput("giữ nháp")
        composeRule.onNodeWithText("Thử lại").performScrollTo().performClick()
        assertEquals(1, retries.intValue)
        // Retrying must not reset what the user typed.
        assertEquals("giữ nháp", draft.value)
        composeRule.onNodeWithTag("draft_field").assertTextContains("giữ nháp")
        composeRule.onNodeWithText(Wp1Failure).assertIsDisplayed()
        showError.value = false
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithText(Wp1Failure).fetchSemanticsNodes().size)
    }

    @Test
    fun statusAndCard_haveSingleReadableMessagesAndExplicitActions() {
        var clicks = 0
        val announce = mutableStateOf(false)
        show {
            AsaStatusMessage("Đã lưu thay đổi.", AsaMessageTone.Success, announce = announce.value)
            AsaStatusMessage("Một số tính năng đang bị giới hạn.", AsaMessageTone.Warning)
            AsaStatusMessage(Wp1Failure, AsaMessageTone.Error)
            AsaStatusMessage("Bạn có thể thay đổi sau.", AsaMessageTone.Info)
            AsaCard(Modifier.testTag("card").fillMaxWidth()) {
                Text("Thẻ việc", modifier = Modifier.testTag("card_title"))
                Text("Nội dung thẻ")
                AsaTextButton("Đóng", { clicks += 1 })
            }
        }
        listOf("success", "warning", "error", "info").forEach { tone ->
            composeRule.onNodeWithTag("asa_glyph_" + tone, useUnmergedTree = true).assertIsDisplayed()
        }
        assertEquals(0, composeRule.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)).fetchSemanticsNodes().size)
        announce.value = true
        composeRule.waitForIdle()
        assertEquals(1, composeRule.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)).fetchSemanticsNodes().size)
        val card = composeRule.onNodeWithTag("card").fetchSemanticsNode()
        assertNull(card.config.getOrNull(SemanticsProperties.Role))
        assertFalse(card.config.contains(SemanticsActions.OnClick))
        composeRule.onNodeWithText("Đóng").performClick()
        assertEquals(1, clicks)
        // Reading order follows the visual order inside the card: title, body, then its action.
        val tops = listOf("Thẻ việc", "Nội dung thẻ", "Đóng").map {
            composeRule.onNodeWithText(it, useUnmergedTree = true).getUnclippedBoundsInRoot().top.value
        }
        assertEquals(tops.sorted(), tops)
        assertEquals(tops.size, tops.toSet().size, "each item sits on its own line")
        composeRule.onNodeWithText("Nội dung thẻ").assertIsDisplayed()
    }

    private fun assertNoOverflow(label: String) {
        val results = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(label, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) {
            it(results)
        }
        val layout = results.single()
        assertTextWithinConstraints(layout, label)
    }

    private fun assertTextWithinConstraints(layout: TextLayoutResult, label: String) {
        assertFalse(layout.didOverflowHeight, label)
        val limit = layout.layoutInput.constraints.maxWidth.toFloat()
        for (line in 0 until layout.lineCount) {
            assertFalse(layout.isLineEllipsized(line), label)
            assertTrue(layout.getLineRight(line) <= limit + 1f, label + " line " + line)
        }
    }

    @OptIn(ExperimentalLayoutApi::class)
    private fun showWrapped(width: Int, height: Int, hits: androidx.compose.runtime.MutableState<Int>) {
        show {
            Box(Modifier.size(width.dp, height.dp)) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().selectableGroup(),
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                        maxItemsInEachRow = 2,
                    ) {
                        listOf(
                            "chip_a" to "Lưu thay đổi cho ngày hôm nay",
                            "chip_b" to "Một việc nhỏ khác cho cuối tuần",
                            "chip_c" to "Trang phục và phụ kiện thật dài",
                        ).forEach { (tag, label) ->
                            AsaChoiceChip(
                                label = label,
                                selected = false,
                                onClick = { hits.value += 1 },
                                modifier = Modifier.testTag(tag),
                            )
                        }
                    }
                }
            }
        }
    }

    private fun show(content: @Composable () -> Unit) {
        composeRule.activity.setContent {
            AsaV2Theme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.fillMaxSize(), content = { content() })
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun overlaps(a: DpRect, b: DpRect): Boolean =
        a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom
}
