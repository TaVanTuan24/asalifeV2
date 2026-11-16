package io.github.tavantuan24.asalife.tts.ami

import android.util.Log
import io.github.tavantuan24.asalife.feature.settings.AmiVoiceChoice
import io.github.tavantuan24.asalife.feature.settings.effectiveAmiVoice
import io.github.tavantuan24.asalife.platform.SpeechEngine
import io.github.tavantuan24.asalife.platform.SpeechResult
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface PcmPlayer {
    fun write(samples: FloatArray, sampleRate: Int)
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
    private var cancellation = AtomicBoolean(true)
    var lastReport: AmiSpeakReport? = null
        private set

    override suspend fun speak(text: String): SpeechResult {
        val spoken = text.trim()
        if (spoken.isEmpty()) return SpeechResult.Failure("empty")
        // A fresh flag so a later utterance cannot clear this one's stop and replay its queue.
        val cancelled = AtomicBoolean(false)
        synchronized(cancellationLock) {
            cancellation.set(true)
            cancellation = cancelled
        }
        if (effectiveAmiVoice(voice(), packReady()) != AmiVoiceChoice.AMI) {
            return system.speak(spoken)
        }
        val sentences = amiSentences(spoken)
        return try {
            withContext(Dispatchers.Default) {
                try {
                    val report = AmiSentencePlayer(synthesize, player, cancelled, streamSynthesize).play(sentences)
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
                    player.stop()
                    if (cancelled.get()) return@withContext SpeechResult.Success
                    val rest = sentences.drop(error.index).joinToString(" ")
                    system.speak(rest.ifBlank { spoken })
                }
            }
        } catch (cancelledError: CancellationException) {
            cancelled.set(true)
            try {
                system.stop()
            } finally {
                player.stop()
            }
            throw cancelledError
        }
    }

    override fun stop() {
        synchronized(cancellationLock) { cancellation.set(true) }
        try {
            system.stop()
        } finally {
            player.stop()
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
