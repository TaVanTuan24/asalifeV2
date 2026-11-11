package io.github.tavantuan24.asalife.tts.ami

import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

data class AmiSentenceTiming(
    val text: String,
    val synthMillis: Long,
    val audioMillis: Long,
    val stages: String = "",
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
        val head = "Câu đầu $timeToFirstAudioMillis ms. RTF $rtfs"
        val stages = sentences.first().stages
        return if (stages.isBlank()) head else "$head\n$stages"
    }
}

class AmiStageTiming {
    var tokenizeMs: Long = 0L
    var embedMs: Long = 0L
    var prefillMs: Long = 0L
    var arMs: Long = 0L
    var steps: Int = 0
    var codecMs: Long = 0L
    var postMs: Long = 0L

    fun breakdown(): String {
        val per = if (steps > 0) arMs / steps else 0L
        val parts = ArrayList<String>()
        if (tokenizeMs > 0L) parts += "Token $tokenizeMs"
        if (prefillMs > 0L) parts += "Prefill $prefillMs"
        if (arMs > 0L) parts += "AR $arMs (${steps} bước, $per ms/bước)"
        if (codecMs > 0L) parts += "Codec $codecMs"
        if (postMs > 0L) parts += "C4 $postMs"
        return parts.joinToString(" · ")
    }
}

class AmiSentenceFailure(val index: Int, cause: Exception) : Exception(cause.message, cause)

/**
 * Synthesizes one sentence ahead of playback. Each finished sentence is
 * loudness-matched to the fixed C4 target. When the engine streams partial
 * PCM, the first slice uses a cheaper C4 pass so playback can start sooner;
 * later slices reuse that slice's gain so the level does not pump.
 */
class AmiSentencePlayer(
    private val synthesize: (String, () -> Boolean) -> FloatArray,
    private val player: PcmPlayer,
    private val cancelled: AtomicBoolean,
    private val streamSynthesize: ((String, () -> Boolean, (FloatArray) -> Unit, AmiStageTiming) -> FloatArray)? = null,
) {
    suspend fun play(sentences: List<String>): AmiSpeakReport = coroutineScope {
        val queue = Channel<FloatArray>(capacity = 2)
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
                    val stages = AmiStageTiming()
                    var postMs = 0L
                    var streamedSamples = 0
                    var followGain = 1f
                    var firstSlice = true
                    val streamer = streamSynthesize
                    val raw = if (streamer != null) {
                        streamer(sentence, { cancelled.get() }, { pcm ->
                            if (cancelled.get() || pcm.isEmpty()) return@streamer
                            val t0 = System.nanoTime()
                            val audio: FloatArray
                            if (firstSlice) {
                                firstSlice = false
                                audio = amiPlaybackChunk(pcm, fadeOut = false, pad = false, fast = true)
                                followGain = matchedGain(pcm, audio)
                            } else {
                                audio = fadeAndPad(applyGain(pcm, followGain), C4FinalProcessor.SAMPLE_RATE, fadeIn = false, fadeOut = false, pad = false)
                            }
                            postMs += (System.nanoTime() - t0) / 1_000_000L
                            streamedSamples += pcm.size
                            if (audio.isNotEmpty()) runBlocking { queue.send(audio) }
                        }, stages)
                    } else {
                        synthesize(sentence) { cancelled.get() }
                    }
                    if (cancelled.get()) break
                    if (streamedSamples == 0) {
                        if (raw.isEmpty()) break
                        val t0 = System.nanoTime()
                        val audio = amiPlaybackChunk(raw)
                        postMs += (System.nanoTime() - t0) / 1_000_000L
                        if (audio.isNotEmpty()) queue.send(audio)
                        streamedSamples = raw.size
                    } else {
                        val pad = FloatArray((C4FinalProcessor.SAMPLE_RATE * 0.030).toInt())
                        runBlocking { queue.send(pad) }
                    }
                    stages.postMs = postMs
                    val synthMillis = (System.nanoTime() - synthStarted) / 1_000_000L
                    val audioMillis = streamedSamples * 1000L / C4FinalProcessor.SAMPLE_RATE + 30L
                    timings += AmiSentenceTiming(sentence, synthMillis, audioMillis, stages.breakdown())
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

internal fun matchedGain(raw: FloatArray, processed: FloatArray): Float {
    var rawEnergy = 0.0
    val n = min(raw.size, processed.size)
    if (n <= 0) return 1f
    var outEnergy = 0.0
    for (i in 0 until n) {
        rawEnergy += raw[i] * raw[i]
        outEnergy += processed[i] * processed[i]
    }
    if (rawEnergy <= 1e-12) return 1f
    return kotlin.math.sqrt(outEnergy / rawEnergy).toFloat().coerceIn(0.25f, 8f)
}

internal fun applyGain(samples: FloatArray, gain: Float): FloatArray {
    val out = FloatArray(samples.size)
    for (i in samples.indices) {
        out[i] = (samples[i] * gain).coerceIn(-0.87f, 0.87f)
    }
    return out
}

fun amiPlaybackChunk(
    samples: FloatArray,
    sampleRate: Int = C4FinalProcessor.SAMPLE_RATE,
    fadeIn: Boolean = true,
    fadeOut: Boolean = true,
    pad: Boolean = true,
    fast: Boolean = false,
): FloatArray {
    if (samples.isEmpty()) return FloatArray(0)
    val processed = C4FinalProcessor.process(samples, sampleRate, if (fast) 1 else 8)
    return fadeAndPad(processed, sampleRate, fadeIn, fadeOut, pad)
}

internal fun fadeAndPad(
    samples: FloatArray,
    sampleRate: Int,
    fadeIn: Boolean = true,
    fadeOut: Boolean = true,
    pad: Boolean = true,
): FloatArray {
    if (samples.isEmpty()) return FloatArray(0)
    val fade = min((sampleRate * 0.008).toInt().coerceAtLeast(1), samples.size / 2)
    val extra = if (pad) (sampleRate * 0.030).toInt() else 0
    val out = FloatArray(samples.size + extra)
    samples.copyInto(out)
    if (fade > 0) {
        for (index in 0 until fade) {
            val gain = index / fade.toFloat()
            if (fadeIn) out[index] *= gain
            if (fadeOut) out[samples.size - 1 - index] *= gain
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
