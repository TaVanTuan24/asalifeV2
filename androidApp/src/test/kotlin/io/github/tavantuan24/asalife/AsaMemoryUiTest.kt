package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.performTextReplacement
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.domain.chat.ChatMemory
import io.github.tavantuan24.asalife.domain.chat.ChatMemoryKind
import io.github.tavantuan24.asalife.feature.settings.AsaMemoryScreen
import io.github.tavantuan24.asalife.feature.settings.AsaMemoryState
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import io.github.tavantuan24.asalife.fixtures.resetWp5Environment
import java.util.Locale
import kotlin.test.assertEquals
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
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w360dp-h640dp-mdpi")
class AsaMemoryUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @After
    fun reset() = resetWp5Environment()

    private val filled = AsaMemoryState(
        loading = false,
        groups = listOf(
            ChatMemoryKind.CALL_USER to listOf(ChatMemory("m1", ChatMemoryKind.CALL_USER, "anh Tuấn", 1L, 1L)),
            ChatMemoryKind.HABIT to listOf(ChatMemory("m2", ChatMemoryKind.HABIT, "chạy bộ lúc 6 giờ sáng", 2L, 2L)),
            ChatMemoryKind.LIKE to listOf(
                ChatMemory("m3", ChatMemoryKind.LIKE, "thích trà sữa ít đường", 3L, 3L),
                ChatMemory("m4", ChatMemoryKind.LIKE, "mê mèo", 4L, 4L),
            ),
        ),
        summary = "Người dùng đang ôn thi cuối kỳ, hay thức khuya và muốn dậy sớm hơn.",
    )

    private fun show(state: AsaMemoryState, dark: Boolean = false, onEdit: (String, String) -> Unit = { _, _ -> }, onClearAll: () -> Unit = {}) {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
        RuntimeEnvironment.setQualifiers(if (dark) "w360dp-h640dp-night-mdpi" else "w360dp-h640dp-mdpi")
        composeRule.activity.setContent {
            AsaV2Theme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AsaMemoryScreen(state, onBack = {}, onEdit = onEdit, onDelete = {}, onClearAll = onClearAll)
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun editInPlaceSaves() {
        val edits = mutableListOf<Pair<String, String>>()
        show(filled, onEdit = { id, text -> edits += id to text })
        composeRule.onNodeWithText("Asa gọi bạn là").assertIsDisplayed()
        composeRule.onAllNodes(hasTestTag("asa_memory_edit"))[0].performClick()
        composeRule.onNodeWithTag("asa_memory_edit_field").assertTextContains("anh Tuấn")
        composeRule.onNodeWithTag("asa_memory_edit_field").performTextReplacement("Tuấn\nnè")
        composeRule.onNodeWithTag("asa_memory_edit_save").performClick()
        assertEquals(listOf("m1" to "Tuấn nè"), edits)
    }

    @Test
    fun clearAllAsksFirst() {
        var cleared = 0
        show(filled, onClearAll = { cleared += 1 })
        composeRule.onNodeWithTag("asa_memory_clear_all").performClick()
        composeRule.onNodeWithText("Xóa hết những điều Asa nhớ? Không hoàn tác được.").assertIsDisplayed()
        assertEquals(0, cleared)
        composeRule.onNodeWithTag("asa_memory_clear_confirm").performClick()
        assertEquals(1, cleared)
    }

    @Test
    fun emptyStateShows() {
        show(AsaMemoryState(loading = false))
        composeRule.onNodeWithText("Asa chưa nhớ gì. Cứ trò chuyện, Asa sẽ tự ghi nhớ điều quan trọng.").assertIsDisplayed()
        assertTrue(composeRule.onAllNodes(hasTestTag("asa_memory_clear_all")).fetchSemanticsNodes().isEmpty())
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun goldens() {
        show(filled)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/asa_memory_list_light.png")
        show(filled, dark = true)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/asa_memory_list_dark.png")
        show(AsaMemoryState(loading = false))
        composeRule.onRoot().captureRoboImage("src/test/screenshots/asa_memory_empty_light.png")
    }
}
