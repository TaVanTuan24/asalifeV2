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
    val stages: String = "",
) {
    val rtf: Double
        get() = if (audioMillis > 0L) synthMillis.toDouble() / audioMillis.toDouble() else 0.0
}

data class AmiSpeakReport(
    val timeToFirstAudioMillis: Long,
    val sentences: List<AmiSentenceTiming>,
) {
    /**
     * Benchmark text. Line one: time to first audio and per-sentence RTF
     * (synthesis time / audio length, below 1 means the sentence is produced
     * faster than it plays). A cold model load is shown separately and is
     * not part of either number. Line two (after " — "): first-sentence stages.
     */
    fun summary(loadMs: Long? = null): String {
        if (sentences.isEmpty() || timeToFirstAudioMillis < 0L) return "Không đo được"
        val rtfs = sentences.joinToString(" · ") { formatRtf(it.rtf) }
        val load = if (loadMs != null) " (nạp mô hình $loadMs ms, không tính)" else ""
        val head = "Câu đầu $timeToFirstAudioMillis ms$load. RTF $rtfs (<1 là kịp đọc liền)"
        val stages = sentences.first().stages
        return if (stages.isBlank()) head else "$head — $stages"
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

    /** Live progress the engine updates before each streamed slice. */
    @Volatile var liveFrames: Int = 0
    @Volatile var liveElapsedMs: Long = 0L
    @Volatile var estimatedFrames: Int = 0

    fun breakdown(): String {
        val per = if (steps > 0) arMs / steps else 0L
        return "Văn bản ${tokenizeMs + embedMs} · Prefill $prefillMs · AR $arMs (${steps} bước, $per ms/bước) · Codec $codecMs · C4 $postMs"
    }
}

class AmiSentenceFailure(val index: Int, cause: Exception) : Exception(cause.message, cause)

/**
 * Synthesizes sentences and streams them to the player through a jitter
 * buffer. A slice is only released once the audio already queued plus the
 * held slices cover the time the rest of the sentence still needs to be
 * generated, so a phone slower than realtime waits a little before a
 * sentence instead of stuttering inside it. The first slice uses a cheaper
 * C4 pass; later slices reuse its gain so the level does not pump.
 */
class AmiSentencePlayer(
    private val synthesize: (String, () -> Boolean) -> FloatArray,
    private val player: PcmPlayer,
    private val cancelled: AtomicBoolean,
    private val streamSynthesize: ((String, () -> Boolean, (FloatArray) -> Unit, AmiStageTiming) -> FloatArray)? = null,
    private val clock: () -> Long = System::nanoTime,
) {
    suspend fun play(sentences: List<String>): AmiSpeakReport = coroutineScope {
        val queue = Channel<FloatArray>(capacity = Channel.UNLIMITED)
        val timings = ArrayList<AmiSentenceTiming>()
        val firstAudio = AtomicLong(-1L)
        val started = clock()
        val playback = launch(Dispatchers.IO) {
            for (audio in queue) {
                if (cancelled.get()) continue
                firstAudio.compareAndSet(-1L, (clock() - started) / 1_000_000L)
                player.write(audio, C4FinalProcessor.SAMPLE_RATE)
            }
        }
        val buffer = JitterBuffer(clock)
        val upcoming = sentences.map { amiTextFrames(it) }
        var sentenceOverheadMs = -1L
        var failure: AmiSentenceFailure? = null
        try {
            for ((index, sentence) in sentences.withIndex()) {
                if (cancelled.get()) break
                try {
                    val synthStarted = clock()
                    val stages = AmiStageTiming()
                    var postMs = 0L
                    var streamedSamples = 0
                    var followGain = 1f
                    var firstSlice = true
                    val fadeInFirst = index == 0
                    val streamer = streamSynthesize
                    val raw = if (streamer != null) {
                        streamer(sentence, { cancelled.get() }, { pcm ->
                            if (cancelled.get() || pcm.isEmpty()) return@streamer
                            val t0 = clock()
                            val audio: FloatArray
                            if (firstSlice) {
                                firstSlice = false
                                audio = amiPlaybackChunk(pcm, fadeIn = fadeInFirst, fadeOut = false, pad = false, fast = true)
                                followGain = matchedGain(pcm, audio)
                            } else {
                                audio = applyGain(pcm, followGain)
                            }
                            postMs += (clock() - t0) / 1_000_000L
                            val frames = stages.liveFrames
                            val perFrame = if (frames > 0) stages.liveElapsedMs.toDouble() / frames else 0.0
                            if (streamedSamples == 0 && frames > 0) {
                                // Start-up cost of a sentence that produces no audio: text, prefill, codec latency.
                                val firstSliceMs = (t0 - synthStarted) / 1_000_000L
                                val overhead = (firstSliceMs - frames * perFrame).toLong().coerceAtLeast(0L)
                                sentenceOverheadMs = maxOf(sentenceOverheadMs, overhead)
                            }
                            streamedSamples += pcm.size
                            buffer.hold(audio)
                            val need = amiLeadNeededMs(frames, stages.liveElapsedMs, stages.estimatedFrames) +
                                amiReplyLeadMs(perFrame, upcoming.subList(index + 1, upcoming.size), sentenceOverheadMs)
                            if (buffer.queuedMs() + buffer.heldMs() >= need) buffer.release { queue.trySend(it) }
                        }, stages)
                    } else {
                        synthesize(sentence) { cancelled.get() }
                    }
                    if (cancelled.get()) break
                    if (streamedSamples == 0) {
                        if (raw.isEmpty()) break
                        val t0 = clock()
                        val audio = amiPlaybackChunk(raw, fadeIn = fadeInFirst, fadeOut = false, pad = false)
                        postMs += (clock() - t0) / 1_000_000L
                        buffer.hold(audio)
                        streamedSamples = raw.size
                    }
                    buffer.release { queue.trySend(it) }
                    stages.postMs = postMs
                    val synthMillis = (clock() - synthStarted) / 1_000_000L
                    val audioMillis = streamedSamples * 1000L / C4FinalProcessor.SAMPLE_RATE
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

/**
 * Audio lead (ms) that must already be queued before releasing more of a
 * sentence: the remaining frames times how much slower than realtime each
 * frame is being produced, plus a fixed margin. Zero deficit means the
 * phone keeps up and only the margin is needed.
 */
internal fun amiLeadNeededMs(framesDone: Int, elapsedMs: Long, estimatedFrames: Int): Long {
    if (framesDone <= 0) return LEAD_MARGIN_MS
    val perFrame = elapsedMs.toDouble() / framesDone
    val deficit = (perFrame * 1.1 - FRAME_MS).coerceAtLeast(0.0)
    val remaining = (estimatedFrames - framesDone).coerceAtLeast(MIN_REMAINING_FRAMES)
    return LEAD_MARGIN_MS + (remaining * deficit).toLong()
}

/**
 * Extra lead (ms) for the sentences still to come in this reply, so the
 * waits a slower-than-realtime phone needs are paid once while the current
 * sentence plays instead of as a 2-3 s silence before every sentence. Each
 * upcoming sentence costs its start-up overhead plus its frames times the
 * per-frame deficit; a phone faster than realtime earns that time back
 * (negative deficit), so only the worst running total is needed. Capped so
 * a long reply never makes the first sentence wait long.
 */
internal fun amiReplyLeadMs(
    perFrameMs: Double,
    upcomingFrames: List<Int>,
    sentenceOverheadMs: Long,
    capMs: Long = REPLY_LEAD_CAP_MS,
): Long {
    if (upcomingFrames.isEmpty() || perFrameMs <= 0.0) return 0L
    val deficit = perFrameMs * 1.1 - FRAME_MS
    val overhead = sentenceOverheadMs.coerceAtLeast(0L).toDouble()
    var running = 0.0
    var worst = 0.0
    for (frames in upcomingFrames) {
        running += overhead + frames * deficit
        if (running > worst) worst = running
    }
    return min(capMs.toDouble(), worst).toLong()
}

/** Frames a sentence will take, from its text: ~3.6 per Vietnamese syllable (one word each) plus 2. */
internal fun amiTextFrames(sentence: String): Int {
    val words = sentence.split(Regex("\\s+")).count { word -> word.any { it.isLetterOrDigit() } }
    return if (words == 0) 0 else kotlin.math.ceil(3.6 * words).toInt() + 2
}

internal const val REPLY_LEAD_CAP_MS = 2_500L
private const val FRAME_MS = 80.0
private const val LEAD_MARGIN_MS = 120L
private const val MIN_REMAINING_FRAMES = 4

/** Holds processed slices and tracks how much released audio is still queued. */
internal class JitterBuffer(private val clock: () -> Long) {
    private val held = ArrayList<FloatArray>()
    private var heldSamples = 0
    private var scheduledEnd = 0L

    fun hold(audio: FloatArray) {
        if (audio.isEmpty()) return
        held += audio
        heldSamples += audio.size
    }

    fun heldMs(): Long = heldSamples * 1000L / C4FinalProcessor.SAMPLE_RATE

    fun queuedMs(): Long = ((scheduledEnd - clock()) / 1_000_000L).coerceAtLeast(0L)

    fun release(send: (FloatArray) -> Unit) {
        if (held.isEmpty()) return
        val now = clock()
        val start = if (scheduledEnd > now) scheduledEnd else now
        scheduledEnd = start + heldSamples * 1_000_000_000L / C4FinalProcessor.SAMPLE_RATE
        val merged = FloatArray(heldSamples)
        var at = 0
        for (piece in held) {
            piece.copyInto(merged, at)
            at += piece.size
        }
        held.clear()
        heldSamples = 0
        send(merged)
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
