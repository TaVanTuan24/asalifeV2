package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.domain.overlay.BubbleEdge
import io.github.tavantuan24.asalife.domain.overlay.BubbleSize
import io.github.tavantuan24.asalife.feature.home.DialogueBubble
import io.github.tavantuan24.asalife.feature.home.DialogueLineId
import io.github.tavantuan24.asalife.feature.overlay.FloatingAsaBubble
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import io.github.tavantuan24.asalife.fixtures.resetWp5Environment
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class Wp8FixesUiTest {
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

    @Test
    fun questLine_isNotAnnouncedAgain_whileTapLineStillIs() {
        show {
            Column {
                DialogueBubble(DialogueLineId.QUEST_1)
                DialogueBubble(DialogueLineId.TAP_1)
            }
        }
        val bubbles = composeRule.onAllNodesWithTag("asa_bubble").fetchSemanticsNodes()
        assertEquals(2, bubbles.size)
        // The task result message already announces a finished task.
        assertFalse(SemanticsProperties.LiveRegion in bubbles[0].config, "quest line read twice")
        assertTrue(SemanticsProperties.LiveRegion in bubbles[1].config, "tap reply still announced")
    }

    @Test
    fun wideWindow_keepsAsaOnHerEdge() {
        listOf(BubbleEdge.RIGHT, BubbleEdge.LEFT).forEach { edge ->
            show {
                // The overlay window grows to the widest child (a greeting or the panel); Asa must stay on her edge.
                Box(Modifier.wrapContentSize(androidx.compose.ui.Alignment.TopStart).padding(16.dp).width(300.dp)) {
                    FloatingAsaBubble(
                        size = BubbleSize.S,
                        edge = edge,
                        panelOpen = false,
                        line = null,
                        motionAllowed = false,
                        onTap = {},
                        onDrag = { _, _ -> },
                        onDragEnd = {},
                        onAction = {},
                        onGreetingFinished = {},
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            val window = composeRule.onNodeWithTag("floating_asa_bubble").getUnclippedBoundsInRoot()
            val asa = composeRule.onNodeWithTag("floating_asa_character").getUnclippedBoundsInRoot()
            assertEquals(300f, (window.right - window.left).value, 0.5f)
            if (edge == BubbleEdge.RIGHT) {
                assertEquals(window.right.value, asa.right.value, 0.5f, "right edge")
            } else {
                assertEquals(window.left.value, asa.left.value, 0.5f, "left edge")
            }
        }
    }
}
