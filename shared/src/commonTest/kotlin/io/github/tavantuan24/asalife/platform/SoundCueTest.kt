package io.github.tavantuan24.asalife.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SoundCueTest {
    @Test
    fun sfx_respectsAppToggleAndSystemSilence() {
        assertTrue(shouldPlaySfx(appEnabled = true, systemAudible = true))
        assertFalse(shouldPlaySfx(appEnabled = false, systemAudible = true))
        assertFalse(shouldPlaySfx(appEnabled = true, systemAudible = false))
        val played = mutableListOf<SoundEffect>()
        val player = object : SoundPlayer {
            override fun play(effect: SoundEffect) {
                if (shouldPlaySfx(true, true)) played += effect
            }
        }
        player.play(SoundEffect.TAP)
        player.play(SoundEffect.PURCHASE)
        player.play(SoundEffect.COIN)
        assertEquals(listOf(SoundEffect.TAP, SoundEffect.PURCHASE, SoundEffect.COIN), played)
    }
}
