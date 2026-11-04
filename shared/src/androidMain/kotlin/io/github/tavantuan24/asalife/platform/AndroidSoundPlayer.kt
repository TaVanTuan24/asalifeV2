package io.github.tavantuan24.asalife.platform

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import io.github.tavantuan24.asalife.resources.Res
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.ExperimentalResourceApi

class AndroidSoundPlayer(
    context: Context,
    private val gate: SoundGate,
) : SoundPlayer {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val pool = SoundPool.Builder()
        .setMaxStreams(3)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
    private val ids = ConcurrentHashMap<SoundEffect, Int>()
    private val pending = ConcurrentHashMap<Int, SoundEffect>()

    init {
        pool.setOnLoadCompleteListener { _, sampleId, status ->
            val effect = pending.remove(sampleId) ?: return@setOnLoadCompleteListener
            if (status == 0) ids[effect] = sampleId
        }
        scope.launch { warm() }
    }

    override fun play(effect: SoundEffect) {
        val manager = appContext.getSystemService(AudioManager::class.java)
        val audible = manager == null || manager.ringerMode == AudioManager.RINGER_MODE_NORMAL
        if (!shouldPlaySfx(gate.allowsAppSfx(), audible)) return
        val id = ids[effect] ?: return
        runCatching { pool.play(id, 1f, 1f, 1, 0, 1f) }
    }

    fun release() {
        scope.cancel()
        runCatching { pool.release() }
    }

    @OptIn(ExperimentalResourceApi::class)
    private suspend fun warm() {
        SoundEffect.entries.forEach { effect ->
            runCatching {
                val name = when (effect) {
                    SoundEffect.TAP -> "sfx_tap.ogg"
                    SoundEffect.PURCHASE -> "sfx_purchase.ogg"
                    SoundEffect.COIN -> "sfx_coin_get.ogg"
                }
                val bytes = Res.readBytes("files/audio/$name")
                val file = File(appContext.cacheDir, name)
                file.writeBytes(bytes)
                val sampleId = pool.load(file.absolutePath, 1)
                if (sampleId != 0) pending[sampleId] = effect
            }
        }
    }
}
