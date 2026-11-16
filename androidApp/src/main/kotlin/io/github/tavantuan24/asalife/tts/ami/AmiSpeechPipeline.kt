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
    val arMs: Long = 0L,
    val steps: Int = 0,
) {
    val arPerStepMs: Long
        get() = if (steps > 0) arMs / steps else 0L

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

    /** Parts of [arMs]: backbone decode step, the 16 acoustic calls, Kotlin heads + sampling. */
    var decodeMs: Long = 0L
    var acousticMs: Long = 0L
    var headsMs: Long = 0L

    /** Live progress the engine updates before each streamed slice. */
    @Volatile var liveFrames: Int = 0
    @Volatile var liveElapsedMs: Long = 0L
    @Volatile var estimatedFrames: Int = 0

    fun breakdown(): String {
        val per = if (steps > 0) arMs / steps else 0L
        val parts = if (steps > 0 && decodeMs + acousticMs + headsMs > 0L) {
            ": backbone ${decodeMs / steps} · acoustic ${acousticMs / steps} · heads ${headsMs / steps}"
        } else {
            ""
        }
        return "Văn bản ${tokenizeMs + embedMs} · Prefill $prefillMs · AR $arMs (${steps} bước, $per ms/bước$parts) · Codec $codecMs · C4 $postMs"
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
 *
 * C4 and the jitter gate run on their own thread ("AsaPost"), so the
 * generation thread goes straight on to the next frame instead of waiting
 * for the C4 pass (88 ms per sentence on the phone, and far more when the
 * cores are busy). Slices keep their order: one thread, one queue.
 */
class AmiSentencePlayer(
    private val synthesize: (String, () -> Boolean) -> FloatArray,
    private val player: PcmPlayer,
    private val cancelled: AtomicBoolean,
    private val streamSynthesize: ((String, () -> Boolean, (FloatArray) -> Unit, AmiStageTiming) -> FloatArray)? = null,
    private val clock: () -> Long = System::nanoTime,
    private val generation: Long = 0L,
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
                player.write(audio, C4FinalProcessor.SAMPLE_RATE, generation)
            }
        }
        val buffer = JitterBuffer(clock)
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
                    val post = if (streamer != null) java.util.concurrent.Executors.newSingleThreadExecutor { task ->
                        Thread(task, "AsaPost").also { it.isDaemon = true }
                    } else {
                        null
                    }
                    var postFailure: Throwable? = null
                    val raw = if (streamer != null && post != null) {
                        try {
                            streamer(sentence, { cancelled.get() }, { pcm ->
                                if (cancelled.get() || pcm.isEmpty()) return@streamer
                                val frames = stages.liveFrames
                                val elapsed = stages.liveElapsedMs
                                val estimated = stages.estimatedFrames
                                post.execute {
                                    try {
                                        if (cancelled.get()) return@execute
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
                                        streamedSamples += pcm.size
                                        buffer.hold(audio)
                                        val need = amiLeadNeededMs(frames, elapsed, estimated)
                                        if (buffer.queuedMs() + buffer.heldMs() >= need) buffer.release { queue.trySend(it) }
                                    } catch (error: Throwable) {
                                        if (postFailure == null) postFailure = error
                                    }
                                }
                            }, stages)
                        } finally {
                            // Wait for every queued slice; the buffer is ours again afterwards.
                            post.shutdown()
                            post.awaitTermination(30, java.util.concurrent.TimeUnit.SECONDS)
                        }
                    } else {
                        synthesize(sentence) { cancelled.get() }
                    }
                    postFailure?.let { throw (it as? Exception) ?: RuntimeException(it) }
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
                    timings += AmiSentenceTiming(sentence, synthMillis, audioMillis, stages.breakdown(), stages.arMs, stages.steps)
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

/**
 * Benchmark text from several timed runs of the same text with the same
 * seed: medians of time to first audio, AR ms/step and per-sentence RTF,
 * each with its min-max, a warning when runs disagree by more than 25%,
 * then the stage line of the median run. A cold model load is shown apart.
 */
internal fun amiBenchmarkSummary(tag: String, runs: List<AmiSpeakReport>, loadMs: Long?): String {
    val good = runs.filter { it.sentences.isNotEmpty() && it.timeToFirstAudioMillis >= 0L }
    if (good.isEmpty()) return tag + "Không đo được"
    fun median(values: List<Long>): Long = values.sorted()[values.size / 2]
    fun spread(values: List<Long>): String = "${values.minOrNull()}–${values.maxOrNull()}"
    val first = good.map { it.timeToFirstAudioMillis }
    val ar = good.map { it.sentences.first().arPerStepMs }
    val count = good.minOf { it.sentences.size }
    val rtfs = (0 until count).joinToString(" · ") { index ->
        val values = good.map { it.sentences[index].rtf }.sorted()
        formatRtf(values[values.size / 2])
    }
    val load = if (loadMs != null) " Nạp mô hình $loadMs ms (không tính)." else ""
    val noisy = listOf(first, ar).any { values ->
        val mid = median(values)
        mid > 0 && (values.maxOrNull()!! - values.minOrNull()!!) > mid / 4
    }
    val warning = if (noisy) " ⚠ Các lần đo lệch nhau >25% (máy nóng hoặc đang bận), nên đo lại." else ""
    val medianRun = good.sortedBy { it.sentences.first().arPerStepMs }[good.size / 2]
    val stages = medianRun.sentences.first().stages
    return tag + "Trung vị ${good.size} lần đo: Câu đầu ${median(first)} ms (${spread(first)}) · " +
        "AR ${median(ar)} ms/bước (${spread(ar)}) · RTF $rtfs (<1 là kịp đọc liền).$load$warning" +
        if (stages.isBlank()) "" else " — Lần giữa: $stages"
}
