package io.github.tavantuan24.asalife.tts

import android.speech.tts.UtteranceProgressListener
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

/**
 * How open Asa's mouth should be for the speech playing now, 0-1, or null while she is silent. The Live2D
 * render thread reads [target] every frame. Ami reports the loudness of the audio it is playing; the system
 * voice gives no audio, so its mouth follows the word callbacks, or a steady flap on engines that send none.
 */
object SpeechMouth {
    /** Loudness of the Ami audio at the playback head, null when none plays; set once by the app container. */
    @Volatile
    var pcm: (() -> Float?)? = null

    /** 0 while the system voice is silent. */
    @Volatile
    private var systemStartedNanos = 0L

    @Volatile
    private var lastWordNanos = 0L

    fun target(now: Long = System.nanoTime()): Float? {
        val ami = pcm?.invoke()
        val started = systemStartedNanos
        val system = if (started == 0L) null else MouthShape.systemLevel(now, started, lastWordNanos)
        return if (ami == null || system == null) ami ?: system else maxOf(ami, system)
    }

    fun systemStopped() {
        systemStartedNanos = 0L
    }

    val systemListener: UtteranceProgressListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {
            lastWordNanos = 0L
            systemStartedNanos = System.nanoTime()
        }

        override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
            lastWordNanos = System.nanoTime()
        }

        override fun onDone(utteranceId: String?) = systemStopped()

        override fun onStop(utteranceId: String?, interrupted: Boolean) = systemStopped()

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) = systemStopped()

        override fun onError(utteranceId: String?, errorCode: Int) = systemStopped()
    }
}

/** The numbers behind [SpeechMouth], kept pure so a JVM test can pin them. */
object MouthShape {
    /** RMS of float PCM below this is silence; at [FULL_RMS] the mouth is fully open. */
    const val SILENT_RMS = 0.012f
    const val FULL_RMS = 0.16f
    /** Asa's widest ParamMouthOpenY, from any source: further open, her 20x14 px mouth art stretches into a blob. */
    const val ASA_MAX_OPEN = 0.35f
    private const val ATTACK_SECONDS = 0.03f
    private const val RELEASE_SECONDS = 0.09f
    private const val TAKE_SECONDS = 0.08f
    // Slower than a word gap, so the mouth stays the voice's between Ami's sentences.
    private const val GIVE_BACK_SECONDS = 0.35f
    private const val SYLLABLE_RISE_SECONDS = 0.05f
    private const val SYLLABLE_FALL_SECONDS = 0.2f
    private const val FLAP_HZ = 4.5

    // shortcut: fixed thresholds from typical speech levels, recalibrate if Ami's output gain changes.
    fun level(rms: Float): Float = ((rms - SILENT_RMS) / (FULL_RMS - SILENT_RMS)).coerceIn(0f, 1f)

    /** Opens quickly and closes a little slower, so the mouth does not chatter on every window. */
    fun smooth(current: Float, target: Float, deltaSeconds: Float): Float {
        if (deltaSeconds <= 0f) return current
        val tau = if (target > current) ATTACK_SECONDS else RELEASE_SECONDS
        return current + (target - current) * (1f - exp(-deltaSeconds / tau))
    }

    /** How much the voice owns the mouth, 0-1: taken quickly when speech starts, handed back slowly. */
    fun handover(current: Float, speaking: Boolean, deltaSeconds: Float): Float {
        if (deltaSeconds <= 0f) return current
        val target = if (speaking) 1f else 0f
        val tau = if (speaking) TAKE_SECONDS else GIVE_BACK_SECONDS
        return current + (target - current) * (1f - exp(-deltaSeconds / tau))
    }

    /** Vietnamese words are single syllables, so one word callback is one mouth opening. */
    fun systemLevel(now: Long, startedNanos: Long, lastWordNanos: Long): Float {
        if (startedNanos == 0L || now < startedNanos) return 0f
        if (lastWordNanos >= startedNanos) {
            val t = (now - lastWordNanos) / 1e9f
            return when {
                t < SYLLABLE_RISE_SECONDS -> t / SYLLABLE_RISE_SECONDS
                else -> (1f - (t - SYLLABLE_RISE_SECONDS) / SYLLABLE_FALL_SECONDS).coerceAtLeast(0f)
            }
        }
        val t = (now - startedNanos) / 1e9
        return (0.75 * abs(sin(PI * FLAP_HZ * t))).toFloat()
    }
}
