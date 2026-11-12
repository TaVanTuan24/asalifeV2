package io.github.tavantuan24.asalife.art

import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaMotion
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaOutfit
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaScheduleAppearance
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaSlot
import io.github.tavantuan24.asalife.domain.schedule.DaySegment
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class FloatingAsaScheduleSpriteTest {
    @Test
    fun scheduleStrips_resolveGlassesBeretAndIgnoreShopOutfit() {
        val expected = listOf(
            Triple(AsaOutfitId.PAJAMA, AsaStripState.SLEEPY, 6),
            Triple(AsaOutfitId.PAJAMA, AsaStripState.SLEEPING, 6),
            Triple(AsaOutfitId.OFFICE, AsaStripState.TYPING, 8),
            Triple(AsaOutfitId.OFFICE, AsaStripState.EATING, 6),
            Triple(AsaOutfitId.OFFICE, AsaStripState.NAP, 6),
        )
        expected.forEach { (outfit, state, frames) ->
            val plain = AsaSpriteRegistry.strip(outfit, state, beret = false)
            val beret = AsaSpriteRegistry.strip(outfit, state, beret = true)
            assertEquals(frames, plain.frames, plain.id)
            assertEquals(frames, beret.frames, beret.id)
            assertEquals(384, plain.frameHeight, plain.id)
            assertEquals(448, beret.frameHeight, beret.id)
            assertEquals(341, plain.feetBaselineY, plain.id)
            assertEquals(405, beret.feetBaselineY, beret.id)
            assertTrue(plain.glassesVisible.all { it }, plain.id)
            assertTrue(plain.loop, plain.id)
            val glasses = AsaSpriteRegistry.glassesOverlay(outfit, state)
            assertEquals(
                "overlay_glasses_${outfit.name.lowercase()}_${state.name.lowercase()}_${frames}f_384",
                glasses.resourceName,
            )
        }
        val work = DaySegment("w", "Việc", ScheduleCategory.WORK, 9 * 60, 17 * 60, false)
        val appearance = FloatingAsaScheduleAppearance.resolveAppearance(
            nowMinute = 10 * 60,
            segments = listOf(work),
            wakeAlarmMinute = null,
            equippedBeret = true,
            equippedGlasses = false,
        )
        assertEquals(FloatingAsaSlot.WORK, appearance.slot)
        assertEquals(FloatingAsaOutfit.OFFICE, appearance.outfit)
        assertEquals(FloatingAsaMotion.TYPING, appearance.motion)
        val shopPajama = AssetCatalog.PAJAMA_OUTFIT
        assertEquals(AssetCatalog.OFFICE_OUTFIT, floatingBubbleOutfitAssetKey(shopPajama, appearance))
        assertNotEquals(shopPajama, floatingBubbleOutfitAssetKey(shopPajama, appearance))
        val layout = AsaSpritePlayback.scheduleLayout(
            outfit = appearance.outfit.toOutfitId(),
            state = appearance.motion.toStripState(),
            beret = appearance.wearBeret,
            glasses = appearance.wearGlasses,
            elapsedMs = 0L,
            motionAllowed = true,
        )
        assertEquals("chibi_office_typing_beret", layout.strip.id)
        assertEquals(64, layout.overlayOffsetY)
        assertTrue(layout.glassesVisible)
        assertEquals("overlay_glasses_office_typing_8f_384", layout.overlay?.resourceName)
        val nap = FloatingAsaScheduleAppearance.resolveAppearance(
            nowMinute = 12 * 60 + 30,
            segments = listOf(DaySegment("m", "Trưa", ScheduleCategory.MEAL, 12 * 60, 13 * 60, false)),
            wakeAlarmMinute = null,
            equippedBeret = true,
            equippedGlasses = false,
        )
        assertEquals(AsaStripState.NAP, nap.motion.toStripState())
        assertEquals("chibi_office_nap_beret", AsaSpriteRegistry.strip(nap.outfit.toOutfitId(), nap.motion.toStripState(), true).id)
        val night = FloatingAsaScheduleAppearance.resolveAppearance(22 * 60, emptyList(), null, true, true)
        assertEquals("chibi_pajama_sleeping_beret", AsaSpriteRegistry.strip(night.outfit.toOutfitId(), night.motion.toStripState(), true).id)
    }
}
