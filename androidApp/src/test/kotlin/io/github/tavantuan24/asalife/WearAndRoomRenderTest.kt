package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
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
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import kotlin.time.Instant
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w411dp-h900dp-xxhdpi")
class WearAndRoomRenderTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val now = Instant.parse("2026-11-03T12:00:00Z")

    @Test
    fun glassesOnly_andBeretWithGlasses_matchGoldens() {
        show(eyewear = true, beret = false, dark = false, file = "s2_glasses_only_light.png")
        show(eyewear = true, beret = false, dark = true, file = "s2_glasses_only_dark.png")
        show(eyewear = true, beret = true, dark = false, file = "s2_beret_glasses_light.png")
        show(eyewear = true, beret = true, dark = true, file = "s2_beret_glasses_dark.png")
    }

    @Test
    fun roomDecorCounts_matchGoldens() {
        showDecor(emptyList(), "s2_room_decor_0.png", dark = false)
        showDecor(emptyList(), "s2_room_decor_0_dark.png", dark = true)
        showDecor(
            listOf(RoomSlot.LAMP, RoomSlot.VASE, RoomSlot.TEDDY),
            "s2_room_decor_3.png",
            dark = false,
        )
        showDecor(
            listOf(RoomSlot.LAMP, RoomSlot.VASE, RoomSlot.TEDDY),
            "s2_room_decor_3_dark.png",
            dark = true,
        )
        showDecor(RoomSlot.entries.toList(), "s2_room_decor_5.png", dark = false)
        showDecor(RoomSlot.entries.toList(), "s2_room_decor_5_dark.png", dark = true)
    }

    private fun show(eyewear: Boolean, beret: Boolean, dark: Boolean, file: String) {
        composeRule.activity.setContent {
            AsaV2Theme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    HomeScreen(
                        state = HomeUiState.Content(
                            profile = UserProfile("p", "Bạn", "UNSET", 0L),
                            coinBalance = 40L,
                            equippedAccessoryName = if (beret) "Mũ beret" else null,
                            equippedAccessoryAssetKey = if (beret) AssetCatalog.BERET_ACCESSORY else null,
                            equippedEyewearName = if (eyewear) "Kính tròn" else null,
                            equippedEyewearAssetKey = if (eyewear) AssetCatalog.GLASSES_ACCESSORY else null,
                        ),
                        onRetry = {},
                        onOpenAlarms = {},
                        onOpenSettings = {},
                        onOpenInventory = {},
                        onTapAsa = {},
                        character = AsaPresentationState(
                            AsaAnimationState(AsaExpression.IDLE, AsaReactionPhase.REST, now, now, null, now, now, null, now),
                            null,
                        ),
                        motionAllowed = false,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/$file")
    }

    private fun showDecor(slots: List<RoomSlot>, file: String, dark: Boolean) {
        val decor = slots.map(::equipped)
        composeRule.activity.setContent {
            AsaV2Theme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    HomeScreen(
                        state = HomeUiState.Content(
                            profile = UserProfile("p", "Bạn", "UNSET", 0L),
                            coinBalance = 10L,
                            equippedDecorations = decor,
                        ),
                        onRetry = {},
                        onOpenAlarms = {},
                        onOpenSettings = {},
                        onOpenInventory = {},
                        onTapAsa = {},
                        character = AsaPresentationState(
                            AsaAnimationState(AsaExpression.IDLE, AsaReactionPhase.REST, now, now, null, now, now, null, now),
                            null,
                        ),
                        motionAllowed = false,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        composeRule.waitForIdle()
        decor.forEach { item ->
            composeRule.onNodeWithContentDescription("Đồ trang trí " + item.name).assertIsDisplayed()
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/$file")
    }

    private fun equipped(slot: RoomSlot): EquippedDecoration {
        val (id, name, key) = when (slot) {
            RoomSlot.LAMP -> Triple("decor_desk_lamp", "Đèn bàn", AssetCatalog.LAMP_DECOR)
            RoomSlot.VASE -> Triple("decor_vase", "Bình hoa anh đào", AssetCatalog.VASE_DECOR)
            RoomSlot.NOTEBOOK -> Triple("decor_notebook", "Sổ anh đào", AssetCatalog.NOTEBOOK_DECOR)
            RoomSlot.PILLOW -> Triple("decor_pillow", "Gối anh đào", AssetCatalog.PILLOW_DECOR)
            RoomSlot.TEDDY -> Triple("decor_teddy", "Gấu bông", AssetCatalog.TEDDY_DECOR)
        }
        return EquippedDecoration(slot, id, name, key)
    }
}
