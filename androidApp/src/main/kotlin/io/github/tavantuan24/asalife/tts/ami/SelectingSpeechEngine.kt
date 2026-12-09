package io.github.tavantuan24.asalife.tts.ami

import android.util.Log
import io.github.tavantuan24.asalife.feature.settings.AmiVoiceChoice
import io.github.tavantuan24.asalife.feature.settings.effectiveAmiVoice
import io.github.tavantuan24.asalife.platform.SpeechEngine
import io.github.tavantuan24.asalife.platform.SpeechResult
import io.github.tavantuan24.asalife.tts.SpeechAdmission
import io.github.tavantuan24.asalife.tts.SpeechMouth
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface PcmPlayer {
    fun write(samples: FloatArray, sampleRate: Int)

    /** Playback generation a write must present. [stop] retires it. */
    fun generation(): Long = 0L

    fun write(samples: FloatArray, sampleRate: Int, generation: Long) {
        write(samples, sampleRate)
    }

    fun stop()
}

/**
 * Uses Ami when the user selected it and the pack is verified. Any failure
 * plays the remaining sentences with the system voice.
 */
class SelectingSpeechEngine(
    private val system: SpeechEngine,
    private val player: PcmPlayer,
    private val voice: () -> AmiVoiceChoice,
    private val packReady: () -> Boolean,
    private val synthesize: (String, () -> Boolean) -> FloatArray,
    private val streamSynthesize: ((String, () -> Boolean, (FloatArray) -> Unit, AmiStageTiming) -> FloatArray)? = null,
    private val shutdownSystem: () -> Unit = {},
) : SpeechEngine {
    private val cancellationLock = Any()
    private val owner = AtomicLong()
    private val cancellation = AtomicReference(AtomicBoolean(true))
    var lastReport: AmiSpeakReport? = null
        private set

    override suspend fun speak(text: String): SpeechResult {
        val spoken = text.trim()
        if (spoken.isEmpty()) return SpeechResult.Failure("empty")
        // A fresh flag so a later utterance cannot clear this one's stop and replay its queue.
        val cancelled = AtomicBoolean(false)
        val (mine, playback) = synchronized(cancellationLock) {
            cancellation.get().set(true)
            cancellation.set(cancelled)
            owner.incrementAndGet() to player.generation()
        }
        if (effectiveAmiVoice(voice(), packReady()) != AmiVoiceChoice.AMI) {
            if (!stillCurrent(mine, cancelled)) return SpeechResult.Success
            return speakSystem(spoken, mine, cancelled)
        }
        val sentences = amiSentences(spoken)
        return try {
            withContext(Dispatchers.Default) {
                try {
                    val report = AmiSentencePlayer(
                        synthesize,
                        player,
                        cancelled,
                        streamSynthesize,
                        generation = playback,
                    ).play(sentences)
                    lastReport = report
                    for (sentence in report.sentences) {
                        amiLog(
                            "ami sentence chars=${sentence.text.length} synth_ms=${sentence.synthMillis} " +
                                "audio_ms=${sentence.audioMillis} rtf=${formatRtf(sentence.rtf)}",
                        )
                    }
                    amiLog("ami ttfa_ms=${report.timeToFirstAudioMillis}")
                    SpeechResult.Success
                } catch (error: AmiSentenceFailure) {
                    amiLog("ami failed, falling back to the system voice", error)
                    val fallback = synchronized(cancellationLock) {
                        if (owner.get() != mine) {
                            false
                        } else {
                            player.stop()
                            !cancelled.get()
                        }
                    }
                    if (!fallback) return@withContext SpeechResult.Success
                    val rest = sentences.drop(error.index).joinToString(" ")
                    if (!stillCurrent(mine, cancelled)) return@withContext SpeechResult.Success
                    speakSystem(rest.ifBlank { spoken }, mine, cancelled)
                }
            }
        } catch (cancelledError: CancellationException) {
            cancelled.set(true)
            synchronized(cancellationLock) {
                if (owner.get() == mine) {
                    try {
                        system.stop()
                    } finally {
                        player.stop()
                    }
                }
            }
            throw cancelledError
        }
    }

    // Both voices feed the mouth; null means neither is playing.
    override fun isSpeaking(): Boolean = SpeechMouth.target() != null

    override fun stop() {
        synchronized(cancellationLock) {
            cancellation.get().set(true)
            try {
                system.stop()
            } finally {
                player.stop()
            }
        }
    }

    private fun stillCurrent(mine: Long, cancelled: AtomicBoolean): Boolean =
        owner.get() == mine && !cancelled.get()

    /** Hands the selector generation to system TTS and rechecks it at enqueue. */
    private suspend fun speakSystem(text: String, mine: Long, cancelled: AtomicBoolean): SpeechResult {
        val stillAdmitted = { stillCurrent(mine, cancelled) }
        SpeechAdmission.prepare(stillAdmitted)
        val postedOn = Thread.currentThread()
        try {
            return system.speak(text)
        } finally {
            if (Thread.currentThread() === postedOn) SpeechAdmission.clear(stillAdmitted)
        }
    }

    fun shutdown() {
        stop()
        shutdownSystem()
    }

    private companion object {
        const val TAG = "AmiSpeech"

        private fun amiLog(message: String, error: Throwable? = null) {
            runCatching {
                if (error == null) Log.i(TAG, message) else Log.w(TAG, message, error)
            }
        }
    }
}
