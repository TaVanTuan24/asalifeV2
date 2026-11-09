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
    private val shutdownSystem: () -> Unit = {},
) : SpeechEngine {
    private val cancelled = AtomicBoolean(false)

    override suspend fun speak(text: String): SpeechResult {
        val spoken = text.trim()
        if (spoken.isEmpty()) return SpeechResult.Failure("empty")
        cancelled.set(false)
        if (effectiveAmiVoice(voice(), packReady()) != AmiVoiceChoice.AMI) {
            return system.speak(spoken)
        }
        val sentences = amiSentences(spoken)
        return try {
            withContext(Dispatchers.Default) {
                for ((index, sentence) in sentences.withIndex()) {
                    if (cancelled.get()) return@withContext SpeechResult.Success
                    try {
                        val started = System.nanoTime()
                        val raw = synthesize(sentence) { cancelled.get() }
                        val audio = C4FinalProcessor.process(raw, C4FinalProcessor.SAMPLE_RATE)
                        val seconds = audio.size / C4FinalProcessor.SAMPLE_RATE.toDouble()
                        val rtf = if (seconds > 0.0) ((System.nanoTime() - started) / 1_000_000_000.0) / seconds else 0.0
                        amiLog("ami sentence chars=${sentence.length} dur_s=$seconds rtf=$rtf")
                        if (!cancelled.get() && audio.isNotEmpty()) player.write(audio, C4FinalProcessor.SAMPLE_RATE)
                    } catch (cancelledError: CancellationException) {
                        throw cancelledError
                    } catch (error: Exception) {
                        amiLog("ami failed, falling back to the system voice", error)
                        player.stop()
                        val rest = sentences.drop(index).joinToString(" ")
                        return@withContext system.speak(rest.ifBlank { spoken })
                    }
                }
                SpeechResult.Success
            }
        } catch (cancelledError: CancellationException) {
            player.stop()
            throw cancelledError
        }
    }

    override fun stop() {
        cancelled.set(true)
        player.stop()
        system.stop()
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
