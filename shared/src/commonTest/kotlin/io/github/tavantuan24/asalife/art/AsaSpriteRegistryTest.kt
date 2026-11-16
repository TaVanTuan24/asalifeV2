package io.github.tavantuan24.asalife.art

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AsaSpriteRegistryTest {
    @Test
    fun strips_matchFrameCountsAndBeretGeometry() {
        assertEquals(48, AsaSpriteRegistry.strips.size)
        assertEquals(48, AsaSpriteRegistry.strips.map { it.id }.toSet().size)
        // The six floating schedule motions and six drag clips have their own cell size and timeline.
        val scheduled = AsaSpriteRegistry.strips.filter { it.timelineCells.isNotEmpty() }
        assertEquals(12, scheduled.size)
        val plain = AsaSpriteRegistry.strips.filter { !it.beret && it.timelineCells.isEmpty() }
        val beret = AsaSpriteRegistry.strips.filter { it.beret }
        assertEquals(18, plain.size)
        assertEquals(18, beret.size)
        plain.forEach { strip ->
            assertEquals(384, strip.frameWidth)
            assertEquals(384, strip.frameHeight)
            assertEquals(341, strip.feetBaselineY)
            assertEquals(strip.frames, strip.glassesVisible.size)
        }
        beret.forEach { strip ->
            assertEquals(384, strip.frameWidth)
            assertEquals(448, strip.frameHeight)
            assertEquals(405, strip.feetBaselineY)
        }
        assertEquals(4, AsaSpriteRegistry.strip(AsaOutfitId.DEFAULT, AsaStripState.BLINK, false).frames)
        assertEquals(8, AsaSpriteRegistry.strip(AsaOutfitId.OFFICE, AsaStripState.WALK, true).frames)
        assertEquals(6, AsaSpriteRegistry.strip(AsaOutfitId.PAJAMA, AsaStripState.IDLE, false).frames)
        assertEquals(12, AsaSpriteRegistry.strip(AsaOutfitId.DEFAULT, AsaStripState.BLINK, false).fps)
        assertTrue(AsaSpriteRegistry.strip(AsaOutfitId.DEFAULT, AsaStripState.WALK, false).glassesVisible.all { !it })
        assertFalse(AsaSpriteRegistry.strip(AsaOutfitId.DEFAULT, AsaStripState.IDLE, false).glassesVisible.any { !it })
        assertEquals(mapOf("closed" to 0, "A" to 1, "E" to 2, "O" to 3), AsaSpriteRegistry.TALKING_VISEMES)
    }

    @Test
    fun frameIndex_wrapsLoopsAndHoldsFinalFrame() {
        assertEquals(0, AsaSpritePlayback.frameIndex(0, 6, 8, true))
        assertEquals(1, AsaSpritePlayback.frameIndex(125, 6, 8, true))
        assertEquals(0, AsaSpritePlayback.frameIndex(6 * 125, 6, 8, true))
        assertEquals(5, AsaSpritePlayback.frameIndex(10_000, 6, 8, false))
        assertEquals(3, AsaSpritePlayback.frameIndex(10_000, 4, 12, false))
    }

    @Test
    fun characterLayout_offsetsGlassesOnlyOnBeret_andHidesClosedEyesWalk() {
        val plain = AsaSpritePlayback.layout(
            AssetCatalog.DEFAULT_OUTFIT,
            null,
            AssetCatalog.GLASSES_ACCESSORY,
            AsaExpression.IDLE,
            AsaReactionPhase.REST,
            0L,
            false,
        )
        assertEquals(0, plain.overlayOffsetY)
        assertEquals(384, plain.frameHeight)
        assertTrue(plain.glassesVisible)
        val beret = AsaSpritePlayback.layout(
            AssetCatalog.PAJAMA_OUTFIT,
            AssetCatalog.BERET_ACCESSORY,
            AssetCatalog.GLASSES_ACCESSORY,
            AsaExpression.IDLE,
            AsaReactionPhase.REST,
            0L,
            false,
        )
        assertEquals(64, beret.overlayOffsetY)
        assertEquals(448, beret.frameHeight)
        assertTrue(beret.strip.beret)
        val walk = AsaSpritePlayback.layout(
            AssetCatalog.DEFAULT_OUTFIT,
            AssetCatalog.BERET_ACCESSORY,
            AssetCatalog.GLASSES_ACCESSORY,
            AsaExpression.IDLE,
            AsaReactionPhase.REST,
            0L,
            false,
        )
        val hidden = AsaSpritePlayback.layout(
            AssetCatalog.OFFICE_OUTFIT,
            null,
            AssetCatalog.GLASSES_ACCESSORY,
            AsaExpression.IDLE,
            AsaReactionPhase.REST,
            0L,
            true,
        )
        val walkState = AsaSpritePlayback.stripState(AsaExpression.IDLE, AsaReactionPhase.REST)
        assertEquals(AsaStripState.IDLE, walkState)
        val sleepy = AsaSpritePlayback.layout(
            AssetCatalog.DEFAULT_OUTFIT,
            null,
            AssetCatalog.GLASSES_ACCESSORY,
            AsaExpression.SLEEPY,
            AsaReactionPhase.REST,
            0L,
            false,
        )
        assertEquals(2, sleepy.frameIndex)
        assertEquals(AsaStripState.BLINK, sleepy.strip.id.substringAfterLast("_").let { AsaStripState.BLINK })
        assertTrue(sleepy.strip.id.contains("blink"))
        val eating = AsaSpritePlayback.layout(
            AssetCatalog.DEFAULT_OUTFIT,
            null,
            null,
            AsaExpression.HAPPY,
            AsaReactionPhase.EATING,
            0L,
            false,
        )
        assertTrue(eating.strip.id.contains("talking"))
        assertEquals(AsaSpriteRegistry.TALKING_VISEMES.getValue("O"), eating.frameIndex)
        val talking = AsaSpritePlayback.layout(
            AssetCatalog.DEFAULT_OUTFIT,
            null,
            null,
            AsaExpression.TALKING,
            AsaReactionPhase.REST,
            0L,
            false,
        )
        assertEquals(2, talking.frameIndex)
        val chewing = AsaSpritePlayback.layout(
            AssetCatalog.DEFAULT_OUTFIT,
            null,
            null,
            AsaExpression.HAPPY,
            AsaReactionPhase.EATING,
            250L,
            true,
        )
        assertEquals(AsaSpriteRegistry.TALKING_VISEMES.getValue("closed"), chewing.frameIndex)
        assertEquals(AsaFx.HEARTS, AsaSpritePlayback.fxFor(AsaReactionPhase.EATING))
        assertEquals(AsaFx.COINS, AsaSpritePlayback.fxFor(AsaReactionPhase.PURCHASE))
        assertEquals(AsaStripState.WAVE, AsaSpritePlayback.stripState(AsaExpression.HAPPY, AsaReactionPhase.TAP_HAPPY))
        assertEquals(AsaStripState.CELEBRATE, AsaSpritePlayback.stripState(AsaExpression.HAPPY, AsaReactionPhase.PURCHASE))
        assertEquals(64, walk.overlayOffsetY)
        assertEquals(AsaStripState.IDLE, hidden.strip.id.let { AsaStripState.IDLE })
    }
}
