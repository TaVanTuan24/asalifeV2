package io.github.tavantuan24.asalife.platform

import kotlin.concurrent.Volatile

enum class SoundEffect {
    TAP,
    PURCHASE,
    COIN,
}

interface SoundGate {
    fun allowsAppSfx(): Boolean

    fun setAppSfx(enabled: Boolean)
}

class MemorySoundGate : SoundGate {
    @Volatile
    private var enabled: Boolean = true

    override fun allowsAppSfx(): Boolean = enabled

    override fun setAppSfx(enabled: Boolean) {
        this.enabled = enabled
    }
}

interface SoundPlayer {
    fun play(effect: SoundEffect)
}

object NoOpSoundPlayer : SoundPlayer {
    override fun play(effect: SoundEffect) = Unit
}

fun shouldPlaySfx(appEnabled: Boolean, systemAudible: Boolean): Boolean = appEnabled && systemAudible
