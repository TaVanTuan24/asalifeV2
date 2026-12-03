package io.github.tavantuan24.asalife.alarm

import android.content.Context
import android.content.res.AssetManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.AtomicFile
import io.github.tavantuan24.asalife.domain.alarm.AlarmAudioSource
import io.github.tavantuan24.asalife.domain.alarm.selectAlarmAudio
import io.github.tavantuan24.asalife.resources.Res
import java.io.File
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.ExperimentalResourceApi

class AlarmRinger(context: Context) {
    private val app = context.applicationContext
    private val players = mutableListOf<MediaPlayer>()
    private val voices = mutableSetOf<MediaPlayer>()
    private var ringtonePlayer: MediaPlayer? = null
    private var stopped = false
    private var vibrator: Vibrator? = null
    /** Volume of the looping chime; speech ducks it to a quarter of this. */
    private var baseGain = 1f

    /**
     * Copies the bundled chime and greeting into device-protected storage.
     * The bytes come from the APK, which is readable before the first unlock.
     */
    suspend fun warmDeviceProtectedAudio() {
        cache("alarm_chime_loop_16s.ogg")
        cache("voice_wakeup_greeting.ogg")
    }

    /** [gentle]: a reminder during the day, with a quiet chime and one short buzz. */
    @OptIn(ExperimentalResourceApi::class)
    suspend fun start(usePlaceholder: Boolean = true, gentle: Boolean = false): AlarmAudioSource {
        val chime = cachedAudio("alarm_chime_loop_16s.ogg")
        val ringtone = runCatching { RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) }.getOrNull()
        val choice = selectAlarmAudio(chime != null && chime.length() > 0L, ringtone != null)
        if (gentle) baseGain = GENTLE_GAIN
        val source = startAudio(choice, chime, usePlaceholder)
        // Without sound the full vibration stays, so the reminder is still noticed.
        if (gentle && source != AlarmAudioSource.VIBRATE_AND_SHOW) buzzOnce()
        return source
    }

    private suspend fun startAudio(choice: AlarmAudioSource, chime: File?, usePlaceholder: Boolean): AlarmAudioSource =
        try {
            when (choice) {
                AlarmAudioSource.BUNDLED -> {
                    if (!playFile(chime!!, loop = true)) {
                        if (playRingtone()) AlarmAudioSource.SYSTEM_RINGTONE else visual()
                    } else {
                        if (usePlaceholder) cachedAudio("voice_wakeup_greeting.ogg")?.let { voice ->
                            playFile(voice, loop = false)
                        }
                        AlarmAudioSource.BUNDLED
                    }
                }
                AlarmAudioSource.SYSTEM_RINGTONE -> if (playRingtone()) AlarmAudioSource.SYSTEM_RINGTONE else visual()
                AlarmAudioSource.VIBRATE_AND_SHOW -> visual()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: RuntimeException) {
            visual()
        }

    fun stop() {
        val snapshot = synchronized(players) {
            stopped = true
            ringtonePlayer = null
            players.toList().also { players.clear(); voices.clear() }
        }
        snapshot.forEach { runCatching { it.release() } }
        runCatching { vibrator?.cancel() }
    }

    /** Stops the chime and vibration; Asa's voice goes on, and [speak] still works, until [stop]. */
    fun silence() {
        val snapshot = synchronized(players) {
            ringtonePlayer = null
            players.filter { it !in voices }.also { players.removeAll(it) }
        }
        snapshot.forEach { runCatching { it.release() } }
        runCatching { vibrator?.cancel() }
    }

    suspend fun speak(clips: List<File>) {
        // The chime stays ducked from the first clip to the last, then comes back once.
        try {
            for (clip in clips) {
                val player = MediaPlayer()
                val registered = synchronized(players) { !stopped && players.add(player) && voices.add(player) }
                if (!registered) {
                    player.release()
                    return
                }
                try {
                    player.setAudioAttributes(alarmAttributes(AudioAttributes.CONTENT_TYPE_SPEECH))
                    player.setDataSource(clip.absolutePath)
                    val prepared = withTimeoutOrNull(2_000) {
                        suspendCancellableCoroutine { continuation ->
                            player.setOnPreparedListener {
                                if (continuation.isActive) continuation.resume(true)
                            }
                            player.setOnErrorListener { _, _, _ ->
                                if (continuation.isActive) continuation.resume(false)
                                true
                            }
                            player.prepareAsync()
                        }
                    } == true
                    if (prepared) {
                        withTimeoutOrNull(player.duration.coerceAtLeast(0) + 3_000L) {
                            suspendCancellableCoroutine<Unit> { continuation ->
                                player.setOnCompletionListener {
                                    if (continuation.isActive) continuation.resume(Unit)
                                }
                                player.setOnErrorListener { _, _, _ ->
                                    if (continuation.isActive) continuation.resume(Unit)
                                    true
                                }
                                player.start()
                                setRingtoneVolume(baseGain * 0.25f)
                            }
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // Failure in one clip must leave the ringtone and the other clips available.
                } finally {
                    if (synchronized(players) { voices.remove(player); players.remove(player) }) runCatching { player.release() }
                }
            }
        } finally {
            setRingtoneVolume(baseGain)
        }
    }

    private fun setRingtoneVolume(gain: Float) {
        synchronized(players) { runCatching { ringtonePlayer?.setVolume(gain, gain) } }
    }

    private suspend fun cachedAudio(name: String): File? = try {
        cache(name)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }

    @OptIn(ExperimentalResourceApi::class)
    private suspend fun cache(name: String): File = withContext(Dispatchers.IO) {
        val directory = app.createDeviceProtectedStorageContext().filesDir
        directory.mkdirs()
        val file = File(directory, name)
        if (file.isFile && file.length() > 0L) return@withContext file
        val bytes = packagedBytes(name) ?: Res.readBytes("files/audio/$name")
        val atomic = AtomicFile(file)
        val output = atomic.startWrite()
        try {
            output.write(bytes)
            output.flush()
            atomic.finishWrite(output)
        } catch (error: Exception) {
            atomic.failWrite(output)
            throw error
        }
        file
    }

    private fun packagedBytes(name: String): ByteArray? {
        val direct = app.assets.openOrNull(
            "composeResources/io.github.tavantuan24.asalife.resources/files/audio/$name",
        )
        if (direct != null && direct.isNotEmpty()) return direct
        return findAsset(app.assets, name, "")
    }

    private suspend fun playFile(file: File, loop: Boolean): Boolean =
        playRingtoneAudio(loop) { it.setDataSource(file.absolutePath) }

    private suspend fun playRingtone(): Boolean {
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) ?: return false
        return playRingtoneAudio(loop = true) { it.setDataSource(app, uri) }
    }

    private suspend fun playRingtoneAudio(loop: Boolean, source: (MediaPlayer) -> Unit): Boolean =
        withContext(Dispatchers.IO) {
            val player = MediaPlayer()
            var playing = false
            try {
                player.setAudioAttributes(alarmAttributes())
                source(player)
                player.isLooping = loop
                player.prepare()
                currentCoroutineContext().ensureActive()
                synchronized(players) {
                    if (stopped) return@withContext false
                    if (loop) player.setVolume(baseGain, baseGain)
                    player.start()
                    players += player
                    if (loop) ringtonePlayer = player
                    playing = true
                }
                true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                false
            } finally {
                if (!playing) runCatching { player.release() }
            }
        }

    private fun visual(): AlarmAudioSource {
        vibrate()
        return AlarmAudioSource.VIBRATE_AND_SHOW
    }

    private fun buzzOnce() {
        vibrator = defaultVibrator()
        runCatching { vibrator?.vibrate(VibrationEffect.createOneShot(400, VibrationEffect.DEFAULT_AMPLITUDE)) }
    }

    private fun defaultVibrator(): Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
        app.getSystemService(VibratorManager::class.java).defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        app.getSystemService(Vibrator::class.java)
    }

    private fun vibrate() {
        val effect = VibrationEffect.createWaveform(longArrayOf(0, 600, 400, 600), 0)
        vibrator = defaultVibrator()
        runCatching { vibrator?.vibrate(effect) }
    }

    private fun alarmAttributes(contentType: Int = AudioAttributes.CONTENT_TYPE_SONIFICATION): AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(contentType)
        .build()
}

/** A reminder's chime: heard nearby, not across an office. */
private const val GENTLE_GAIN = 0.35f

private fun AssetManager.openOrNull(path: String): ByteArray? =
    runCatching { open(path).use { it.readBytes() } }.getOrNull()

private fun findAsset(assets: AssetManager, name: String, prefix: String): ByteArray? {
    val entries = runCatching { assets.list(prefix) }.getOrNull() ?: return null
    for (entry in entries) {
        val path = if (prefix.isEmpty()) entry else "$prefix/$entry"
        if (entry == name) {
            assets.openOrNull(path)?.takeIf { it.isNotEmpty() }?.let { return it }
        }
        if (!entry.contains('.')) {
            findAsset(assets, name, path)?.let { return it }
        }
    }
    return null
}
