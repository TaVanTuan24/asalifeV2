package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import io.github.tavantuan24.asalife.art.AsaAnimationState
import io.github.tavantuan24.asalife.art.AsaExpression
import io.github.tavantuan24.asalife.art.AsaReactionPhase
import io.github.tavantuan24.asalife.art.AssetCatalog
import io.github.tavantuan24.asalife.domain.model.EquippedDecoration
import io.github.tavantuan24.asalife.domain.model.RoomSlot
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.feature.home.AsaPresentationState
import io.github.tavantuan24.asalife.feature.home.HomeScreen
import io.github.tavantuan24.asalife.feature.home.HomeUiState
import kotlin.time.Instant
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w411dp-h731dp-xxhdpi")
class RoomDecorUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun fiveDecorations_showVietnameseDescriptionsTogether() {
        val decorations = listOf(
            EquippedDecoration(RoomSlot.LAMP, "decor_desk_lamp", "Đèn bàn", AssetCatalog.LAMP_DECOR),
            EquippedDecoration(RoomSlot.VASE, "decor_vase", "Bình hoa anh đào", AssetCatalog.VASE_DECOR),
            EquippedDecoration(RoomSlot.NOTEBOOK, "decor_notebook", "Sổ anh đào", AssetCatalog.NOTEBOOK_DECOR),
            EquippedDecoration(RoomSlot.PILLOW, "decor_pillow", "Gối anh đào", AssetCatalog.PILLOW_DECOR),
            EquippedDecoration(RoomSlot.TEDDY, "decor_teddy", "Gấu bông", AssetCatalog.TEDDY_DECOR),
        )
        composeRule.activity.setContent {
            AsaTheme {
                Surface(Modifier.fillMaxSize()) {
                    HomeScreen(
                        state = HomeUiState.Content(
                            profile = UserProfile("p", "Bạn", "UNSET", 0L),
                            coinBalance = 12L,
                            equippedDecorations = decorations,
                        ),
                        onRetry = {},
                        onOpenAlarms = {},
                        onOpenSettings = {},
                        onOpenInventory = {},
                        onTapAsa = {},
                        character = AsaPresentationState(
                            AsaAnimationState(
                                AsaExpression.IDLE,
                                AsaReactionPhase.REST,
                                Instant.parse("2026-11-03T12:00:00Z"),
                                Instant.parse("2026-11-03T12:00:00Z"),
                                null,
                                Instant.parse("2026-11-03T12:00:00Z"),
                                Instant.parse("2026-11-03T12:00:00Z"),
                                null,
                                Instant.parse("2026-11-03T12:00:00Z"),
                            ),
                            null,
                        ),
                        motionAllowed = false,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        composeRule.waitForIdle()
        decorations.forEach { decor ->
            composeRule.onNodeWithContentDescription("Đồ trang trí " + decor.name).assertIsDisplayed()
            composeRule.onNodeWithText("Trang trí: " + decor.name).assertIsDisplayed()
        }
    }
}
