package io.github.tavantuan24.asalife.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CharacterModeSelectionTest {
    @Test
    fun live2d_requiresAnAvailableRenderer() {
        assertEquals(
            CharacterRenderMode.LIVE2D,
            resolveHomeCharacter(CharacterRenderMode.LIVE2D, rendererAvailable = true),
        )
        assertEquals(
            CharacterRenderMode.SPRITE,
            resolveHomeCharacter(CharacterRenderMode.LIVE2D, rendererAvailable = false),
        )
    }

    @Test
    fun spriteMode_staysOnSprite() {
        assertEquals(
            CharacterRenderMode.SPRITE,
            resolveHomeCharacter(CharacterRenderMode.SPRITE, rendererAvailable = true),
        )
    }

    @Test
    fun unknownStoredMode_fallsBackToSprite() {
        assertEquals(CharacterRenderMode.SPRITE, CharacterRenderMode.fromStored("NOPE"))
        assertEquals(CharacterRenderMode.LIVE2D, CharacterRenderMode.fromStored(null))
        assertEquals(CharacterRenderMode.SPRITE, CharacterRenderMode.fromStored("SPRITE"))
    }
}

class Live2DModelRegistryTest {
    @Test
    fun preferAsa_selectsAsaWhenTheModelJsonExists() {
        val selected = Live2DModelRegistry.select(
            assetPaths = listOf(Live2DModelRegistry.ASA_MODEL_JSON, Live2DModelRegistry.HIYORI_MODEL_JSON),
            preferAsa = true,
        )
        assertEquals("asa", selected?.id)
        assertEquals(Live2DModelRegistry.ASA_MODEL_JSON, selected?.modelJsonAssetPath)
    }

    @Test
    fun missingAsa_selectsHiyori() {
        val selected = Live2DModelRegistry.select(
            assetPaths = listOf(Live2DModelRegistry.HIYORI_MODEL_JSON),
            preferAsa = true,
        )
        assertEquals("hiyori", selected?.id)
    }

    @Test
    fun nothingPresent_isUnavailable() {
        assertNull(Live2DModelRegistry.select(emptyList(), preferAsa = true))
    }

    @Test
    fun preferAsaFalse_selectsHiyoriEvenIfAsaExists() {
        val selected = Live2DModelRegistry.select(
            assetPaths = setOf(Live2DModelRegistry.ASA_MODEL_JSON, Live2DModelRegistry.HIYORI_MODEL_JSON),
            preferAsa = false,
        )
        assertEquals("hiyori", selected?.id)
        assertTrue(selected?.displayName == "Hiyori")
    }

    @Test
    fun parentSegments_areRejected() {
        assertFailsWith<IllegalStateException> {
            resolveModelRelative("live2d/hiyori", "../secret.moc3")
        }
        assertFailsWith<IllegalStateException> {
            resolveModelRelative("live2d/hiyori", "textures/../../secret.moc3")
        }
    }

    @Test
    fun absolutePaths_areRejected() {
        assertFailsWith<IllegalStateException> {
            resolveModelRelative("live2d/hiyori", "/etc/passwd")
        }
    }

    @Test
    fun backslashPaths_areRejected() {
        assertFailsWith<IllegalStateException> {
            resolveModelRelative("live2d/hiyori", "textures\\texture_00.png")
        }
    }
}

class Live2DFrameClockTest {
    @Test
    fun pausedFrame_doesNotAdvance() {
        var now = 0L
        val clock = Live2DFrameClock { now }
        assertEquals(0f, clock.deltaSeconds(advance = true))
        now = 50_000_000L
        assertEquals(0f, clock.deltaSeconds(advance = false))
        now = 70_000_000L
        val delta = clock.deltaSeconds(advance = true)
        assertTrue(delta > 0.019f && delta < 0.021f, delta.toString())
    }

    @Test
    fun delta_isClampedAfterALongGap() {
        var now = 0L
        val clock = Live2DFrameClock { now }
        clock.deltaSeconds(advance = true)
        now = 5_000_000_000L
        val delta = clock.deltaSeconds(advance = true)
        assertTrue(delta == Live2DFrameClock.MAX_DELTA_SECONDS, delta.toString())
    }
}
