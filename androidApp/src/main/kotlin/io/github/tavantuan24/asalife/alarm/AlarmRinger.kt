package io.github.tavantuan24.asalife.alarm

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import io.github.tavantuan24.asalife.domain.alarm.AlarmAudioSource
import io.github.tavantuan24.asalife.domain.alarm.selectAlarmAudio
import io.github.tavantuan24.asalife.resources.Res
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.ExperimentalResourceApi

class AlarmRinger(context: Context) {
    private val app = context.applicationContext
    private val players = mutableListOf<MediaPlayer>()
    private var vibrator: Vibrator? = null

    @OptIn(ExperimentalResourceApi::class)
    suspend fun start(): AlarmAudioSource {
        val chime = runCatching { cache("alarm_chime_loop_16s.ogg") }.getOrNull()
        val ringtone = runCatching { RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) }.getOrNull()
        val choice = selectAlarmAudio(chime != null && chime.length() > 0L, ringtone != null)
        return try {
            when (choice) {
                AlarmAudioSource.BUNDLED -> {
                    if (!playFile(chime!!, loop = true)) {
                        if (playRingtone()) AlarmAudioSource.SYSTEM_RINGTONE else visual()
                    } else {
                        runCatching { cache("voice_wakeup_greeting.ogg") }.getOrNull()?.let { voice ->
                            playFile(voice, loop = false)
                        }
                        AlarmAudioSource.BUNDLED
                    }
                }
                AlarmAudioSource.SYSTEM_RINGTONE -> if (playRingtone()) AlarmAudioSource.SYSTEM_RINGTONE else visual()
                AlarmAudioSource.VIBRATE_AND_SHOW -> visual()
            }
        } catch (_: RuntimeException) {
            visual()
        }
    }

    fun stop() {
        val snapshot = synchronized(players) { players.toList().also { players.clear() } }
        snapshot.forEach { player ->
            runCatching {
                if (player.isPlaying) player.stop()
                player.release()
            }
        }
        runCatching { vibrator?.cancel() }
    }

    @OptIn(ExperimentalResourceApi::class)
    private suspend fun cache(name: String): File {
        val bytes = Res.readBytes("files/audio/$name")
        val file = File(app.cacheDir, name)
        file.writeBytes(bytes)
        return file
    }

    private suspend fun playFile(file: File, loop: Boolean): Boolean = withContext(Dispatchers.IO) {
        val player = MediaPlayer()
        synchronized(players) { players += player }
        try {
            player.setAudioAttributes(alarmAttributes())
            player.setDataSource(file.absolutePath)
            player.isLooping = loop
            player.prepare()
            player.start()
            true
        } catch (_: RuntimeException) {
            false
        }
    }

    private suspend fun playRingtone(): Boolean = withContext(Dispatchers.IO) {
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) ?: return@withContext false
        val player = MediaPlayer()
        synchronized(players) { players += player }
        try {
            player.setAudioAttributes(alarmAttributes())
            player.setDataSource(app, uri)
            player.isLooping = true
            player.prepare()
            player.start()
            true
        } catch (_: RuntimeException) {
            false
        }
    }

    private fun visual(): AlarmAudioSource {
        vibrate()
        return AlarmAudioSource.VIBRATE_AND_SHOW
    }

    private fun vibrate() {
        val effect = VibrationEffect.createWaveform(longArrayOf(0, 600, 400, 600), 0)
        vibrator = if (Build.VERSION.SDK_INT >= 31) {
            app.getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            app.getSystemService(Vibrator::class.java)
        }
        runCatching { vibrator?.vibrate(effect) }
    }

    private fun alarmAttributes(): AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
}
