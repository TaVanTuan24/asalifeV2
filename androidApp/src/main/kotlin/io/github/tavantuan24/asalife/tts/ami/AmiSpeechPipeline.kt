package io.github.tavantuan24.asalife.tts.ami

import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

data class AmiSentenceTiming(
    val text: String,
    val synthMillis: Long,
    val audioMillis: Long,
) {
    val rtf: Double
        get() = if (audioMillis > 0L) synthMillis.toDouble() / audioMillis.toDouble() else 0.0
}

data class AmiSpeakReport(
    val timeToFirstAudioMillis: Long,
    val sentences: List<AmiSentenceTiming>,
) {
    fun summary(): String {
        if (sentences.isEmpty() || timeToFirstAudioMillis < 0L) return "Không đo được"
        val rtfs = sentences.joinToString(" · ") { formatRtf(it.rtf) }
        return "Câu đầu $timeToFirstAudioMillis ms. RTF $rtfs"
    }
}

class AmiSentenceFailure(val index: Int, cause: Exception) : Exception(cause.message, cause)

/**
 * Synthesizes one sentence ahead of playback. Each chunk is loudness-matched
 * to the fixed C4 target, then faded and padded so the joins do not click.
 */
class AmiSentencePlayer(
    private val synthesize: (String, () -> Boolean) -> FloatArray,
    private val player: PcmPlayer,
    private val cancelled: AtomicBoolean,
) {
    suspend fun play(sentences: List<String>): AmiSpeakReport = coroutineScope {
        val queue = Channel<FloatArray>(capacity = 1)
        val timings = ArrayList<AmiSentenceTiming>()
        val firstAudio = AtomicLong(-1L)
        val started = System.nanoTime()
        val playback = launch(Dispatchers.IO) {
            for (audio in queue) {
                if (cancelled.get()) continue
                firstAudio.compareAndSet(-1L, (System.nanoTime() - started) / 1_000_000L)
                player.write(audio, C4FinalProcessor.SAMPLE_RATE)
            }
        }
        var failure: AmiSentenceFailure? = null
        try {
            for ((index, sentence) in sentences.withIndex()) {
                if (cancelled.get()) break
                try {
                    val synthStarted = System.nanoTime()
                    val raw = synthesize(sentence) { cancelled.get() }
                    if (cancelled.get() || raw.isEmpty()) break
                    val audio = amiPlaybackChunk(raw)
                    val synthMillis = (System.nanoTime() - synthStarted) / 1_000_000L
                    val audioMillis = audio.size * 1000L / C4FinalProcessor.SAMPLE_RATE
                    timings += AmiSentenceTiming(sentence, synthMillis, audioMillis)
                    if (audio.isNotEmpty()) queue.send(audio)
                } catch (cancelledError: CancellationException) {
                    throw cancelledError
                } catch (error: Exception) {
                    failure = AmiSentenceFailure(index, error)
                    break
                }
            }
        } finally {
            queue.close()
        }
        playback.join()
        failure?.let { throw it }
        AmiSpeakReport(firstAudio.get(), timings.toList())
    }
}

fun amiPlaybackChunk(samples: FloatArray, sampleRate: Int = C4FinalProcessor.SAMPLE_RATE): FloatArray {
    if (samples.isEmpty()) return FloatArray(0)
    return fadeAndPad(C4FinalProcessor.process(samples, sampleRate), sampleRate)
}

internal fun fadeAndPad(samples: FloatArray, sampleRate: Int): FloatArray {
    if (samples.isEmpty()) return FloatArray(0)
    val fade = min((sampleRate * 0.008).toInt().coerceAtLeast(1), samples.size / 2)
    val pad = (sampleRate * 0.030).toInt()
    val out = FloatArray(samples.size + pad)
    samples.copyInto(out)
    if (fade > 0) {
        for (index in 0 until fade) {
            val gain = index / fade.toFloat()
            out[index] *= gain
            out[samples.size - 1 - index] *= gain
        }
    }
    return out
}

internal fun formatRtf(value: Double): String {
    if (!value.isFinite() || value < 0.0) return "0.00"
    val scaled = (value * 100.0).toInt().coerceIn(0, 9999)
    val whole = scaled / 100
    val frac = (scaled % 100).toString().padStart(2, '0')
    return "$whole.$frac"
}
