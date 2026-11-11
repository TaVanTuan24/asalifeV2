package io.github.tavantuan24.asalife.tts.ami

import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.util.Log
import io.github.tavantuan24.asalife.feature.settings.AmiVoiceQuality
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.LongBuffer
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

/**
 * VieNeu-TTS v3 Turbo ONNX loop (vieneu 3.8.3 `OnnxV3LiteEngine`), fp32, no watermark.
 * Sessions use graph optimization ALL. Intra-op threads follow the big-core
 * cluster. XNNPACK is tried first and CPU is the fallback. NNAPI stays off
 * unless the debug preference asks for it.
 */
class OnnxAmiEngine private constructor(
    private val env: OrtEnvironment,
    private val prefill: OrtSession,
    private val decode: OrtSession,
    private val acoustic: OrtSession,
    private val codec: OrtSession,
    private val codecSpec: CodecStreamSpec,
    private val text: VietnameseSpeechText,
    private val tokenizer: PhonemeTokenizer,
    private val weights: Weights,
    private val cfg: ModelConfig,
    private val anchor: FloatArray,
    private val threads: Int,
    private val provider: String,
    private val heads: OrtSession? = null,
) {
    /** Audio head tables as ORT inputs, one [1024, hidden] view per channel over a direct buffer. */
    private val headTables: Array<OnnxTensor>? = heads?.let {
        runCatching {
            val vocab = weights.audioVocab.toLong()
            Array(cfg.nVq) { channel ->
                val view = weights.audioFlat.duplicate()
                view.position(channel * weights.audioVocab * cfg.hidden)
                val slice = view.slice()
                slice.limit(weights.audioVocab * cfg.hidden)
                OnnxTensor.createTensor(env, slice, longArrayOf(vocab, cfg.hidden.toLong()))
            }
        }.onFailure { error -> Log.w(TAG, "ami head tables unavailable, using kotlin heads", error) }.getOrNull()
    }
    private val textTable: OnnxTensor? = heads?.let {
        runCatching {
            val rows = weights.text.size
            val buffer = ByteBuffer.allocateDirect(rows * cfg.hidden * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
            for (row in weights.text) buffer.put(row)
            buffer.rewind()
            OnnxTensor.createTensor(env, buffer, longArrayOf(rows.toLong(), cfg.hidden.toLong()))
        }.getOrNull()
    }
    private var warmed = false
    val isWarm: Boolean get() = warmed

    fun synthesize(
        text: String,
        cancelled: () -> Boolean = { false },
        random: Random = Random.Default,
        onPcm: ((FloatArray) -> Unit)? = null,
        timing: AmiStageTiming? = null,
    ): FloatArray {
        if (cancelled()) return FloatArray(0)
        var mark = System.nanoTime()
        val phonemes = this.text.phonemize(text)
        if (phonemes.isBlank()) throw IllegalStateException("empty phonemes")
        val phoneIds = tokenizer.encode(phonemes)
        timing?.tokenizeMs = elapsedMs(mark)
        mark = System.nanoTime()
        val rows = promptRows(phoneIds)
        val embeds = embed(rows, anchor)
        timing?.embedMs = elapsedMs(mark)
        mark = System.nanoTime()
        val prompt = prefill(embeds)
        timing?.prefillMs = elapsedMs(mark)
        var hidden = prompt.hidden
        var kv = prompt.kv
        val history = Array(cfg.nVq) { ChannelWindow(64) }
        val frames = ArrayList<IntArray>()
        val limit = min(300, maxFrames(phonemes))
        timing?.estimatedFrames = min(limit, estimatedFrames(phonemes))
        val stream = CodecStream()
        val pieces = ArrayList<FloatArray>()
        var decodedFrames = 0
        var codecNs = 0L
        val arStarted = System.nanoTime()
        try {
            fun flush(upTo: Int) {
                if (upTo <= decodedFrames) return
                val t0 = System.nanoTime()
                val pcm = stream.decode(frames.subList(decodedFrames, upTo))
                codecNs += System.nanoTime() - t0
                decodedFrames = upTo
                if (pcm.isEmpty()) return
                pieces += pcm
                if (onPcm != null && !cancelled()) {
                    timing?.liveFrames = frames.size
                    timing?.liveElapsedMs = elapsedMs(arStarted)
                    onPcm(pcm)
                }
            }
            for (step in 0 until limit) {
                if (cancelled()) return FloatArray(0)
                val frame = acousticFrame(hidden, history, random)
                frames += frame.codes
                if (onPcm != null) {
                    val pending = frames.size - decodedFrames
                    val due = if (decodedFrames == 0) FIRST_STREAM_FRAMES else STREAM_CHUNK_FRAMES
                    if (frame.eos || pending >= due) flush(frames.size)
                }
                if (frame.eos) break
                val slot = IntArray(cfg.nVq + 1) { cfg.audioPad }
                slot[0] = cfg.speechStart
                for (channel in frame.codes.indices) slot[channel + 1] = frame.codes[channel]
                val stepEmbed = embed(arrayOf(slot), anchor)
                val next = decode(stepEmbed, prompt.promptLength + step, kv)
                kv.close()
                kv = next.kv
                hidden = next.hidden
            }
            if (frames.isEmpty()) throw IllegalStateException("no audio frames")
            while (decodedFrames < frames.size) {
                flush(min(frames.size, decodedFrames + MAX_CODEC_CHUNK))
            }
            val codecMs = codecNs / 1_000_000L
            timing?.codecMs = codecMs
            timing?.arMs = (elapsedMs(arStarted) - codecMs).coerceAtLeast(0L)
            timing?.steps = frames.size
            Log.i(TAG, "ami frames=${frames.size} provider=$provider threads=$threads codec_ms=$codecMs")
            val total = pieces.sumOf { it.size }
            val full = FloatArray(total)
            var at = 0
            for (piece in pieces) {
                piece.copyInto(full, at)
                at += piece.size
            }
            return full
        } finally {
            kv.close()
            stream.close()
        }
    }

    fun warmup() {
        runCatching {
            val token = FloatArray(cfg.hidden * 2)
            weights.text[cfg.speechStart].copyInto(token, cfg.hidden)
            val dummy = FloatArray(cfg.hidden * 3)
            for (row in 0 until 3) {
                val textRow = weights.text[if (row == 0) cfg.styleId else if (row == 1) cfg.textStart else cfg.textEnd]
                textRow.copyInto(dummy, row * cfg.hidden)
                for (h in 0 until cfg.hidden) dummy[row * cfg.hidden + h] += anchor[h]
            }
            val prompt = prefill(dummy)
            prompt.kv.use { kv ->
                acousticFrame(prompt.hidden, Array(cfg.nVq) { ChannelWindow(64) }, Random.Default)
                val step = embed(arrayOf(IntArray(cfg.nVq + 1) { cfg.audioPad }.also { it[0] = cfg.speechStart }), anchor)
                decode(step, prompt.promptLength, kv).kv.close()
            }
            CodecStream().use { it.decode(List(FIRST_STREAM_FRAMES) { IntArray(cfg.nVq) }) }
            warmed = true
        }.onFailure { error -> Log.w(TAG, "ami warmup failed", error) }
    }

    fun close() {
        prefill.close()
        decode.close()
        acoustic.close()
        codec.close()
        headTables?.forEach { runCatching { it.close() } }
        textTable?.let { runCatching { it.close() } }
        heads?.let { runCatching { it.close() } }
        codecInitial?.values?.forEach { it.close() }
        codecInitial = null
    }

    private fun promptRows(phoneIds: IntArray): Array<IntArray> {
        val textIds = IntArray(phoneIds.size + 3)
        textIds[0] = cfg.styleId
        textIds[1] = cfg.textStart
        phoneIds.copyInto(textIds, 2)
        textIds[textIds.lastIndex] = cfg.textEnd
        return Array(textIds.size) { index ->
            IntArray(cfg.nVq + 1) { cfg.audioPad }.also { it[0] = textIds[index] }
        }
    }

    private fun embed(rows: Array<IntArray>, anchor: FloatArray): FloatArray {
        val hidden = cfg.hidden
        val out = FloatArray(rows.size * hidden)
        for (rowIndex in rows.indices) {
            val base = rowIndex * hidden
            val textRow = weights.text[rows[rowIndex][0]]
            for (h in 0 until hidden) out[base + h] = textRow[h]
            for (channel in 0 until cfg.nVq) {
                val id = rows[rowIndex][channel + 1]
                if (id == cfg.audioPad) continue
                val audio = weights.audio[channel][id]
                for (h in 0 until hidden) out[base + h] += audio[h]
            }
            for (h in 0 until hidden) out[base + h] += anchor[h]
        }
        return out
    }

    private fun prefill(embeds: FloatArray): CacheStep {
        val steps = embeds.size / cfg.hidden
        val input = tensor(embeds, longArrayOf(1, steps.toLong(), cfg.hidden.toLong()), "prefill_emb")
        val result = try {
            prefill.run(mapOf("inputs_embeds" to input))
        } finally {
            input.close()
        }
        return try {
            CacheStep(lastTime(result[0] as OnnxTensor), KvState.of(result, cfg.layers), steps)
        } catch (error: Throwable) {
            result.close()
            throw error
        }
    }

    /**
     * One backbone step. The previous step's KV outputs are fed straight back
     * in, so the growing cache is never copied into Kotlin arrays and back
     * (about 2.5-4.7 ms per step on the box at 170 positions, and garbage
     * the phone's GC has to chase). The caller closes the old [KvState].
     */
    private fun decode(embeds: FloatArray, position: Int, kv: KvState): CacheStep {
        val input = tensor(embeds, longArrayOf(1, 1, cfg.hidden.toLong()), "decode_emb")
        val positions = longTensor(longArrayOf(position.toLong()), longArrayOf(1, 1), "decode_pos")
        val feeds = HashMap<String, OnnxTensor>(2 + 2 * cfg.layers)
        feeds["inputs_embeds"] = input
        feeds["position_ids"] = positions
        for (index in 0 until cfg.layers) {
            feeds["past_k_$index"] = kv.keys[index]
            feeds["past_v_$index"] = kv.values[index]
        }
        val result = try {
            decode.run(feeds)
        } finally {
            input.close()
            positions.close()
        }
        return try {
            CacheStep(vector(result[0] as OnnxTensor), KvState.of(result, cfg.layers), 0)
        } catch (error: Throwable) {
            result.close()
            throw error
        }
    }

    private fun acousticFrame(hidden: FloatArray, history: Array<ChannelWindow>, random: Random): AcousticFrame {
        val cond = hidden
        val start = weights.text[cfg.speechStart]
        val token = FloatArray(cfg.hidden * 2)
        cond.copyInto(token, 0)
        start.copyInto(token, cfg.hidden)
        val emptyShape = longArrayOf(1, cfg.localHeads.toLong(), 0, cfg.localHeadDim.toLong())
        val emptyK = tensor(FloatArray(0), emptyShape, "apk0")
        val emptyV = tensor(FloatArray(0), emptyShape, "apv0")
        var out = try {
            acousticStep(token, longArrayOf(0, 1), emptyK, emptyV)
        } finally {
            emptyK.close()
            emptyV.close()
        }
        try {
            val slot0 = out.slice(0)
            val codes = IntArray(cfg.nVq)
            codes[0] = sampleChannel(out.slice(1), 0, history, random)
            for (channel in 1 until cfg.nVq) {
                val emb = weights.audio[channel - 1][codes[channel - 1]]
                val next = acousticStep(emb, longArrayOf((channel + 1).toLong()), out.keys, out.values)
                out.close()
                out = next
                codes[channel] = sampleChannel(out.slice(0), channel, history, random)
            }
            val eos = argmax(textLogits(slot0)) == cfg.speechEnd
            return AcousticFrame(codes, eos)
        } finally {
            out.close()
        }
    }

    private fun acousticStep(token: FloatArray, positions: LongArray, pastK: OnnxTensor, pastV: OnnxTensor): AcousticOut {
        val steps = positions.size
        val input = tensor(token, longArrayOf(1, steps.toLong(), cfg.hidden.toLong()), "ac_emb")
        val ids = longTensor(positions, longArrayOf(1, steps.toLong()), "ac_pos")
        val result = try {
            acoustic.run(mapOf("token_emb" to input, "position_ids" to ids, "past_k_0" to pastK, "past_v_0" to pastV))
        } finally {
            input.close()
            ids.close()
        }
        return try {
            val raw = (result[0] as OnnxTensor).floats()
            val data = FloatArray(raw.remaining())
            raw.get(data)
            AcousticOut(result, data, result[1] as OnnxTensor, result[2] as OnnxTensor, cfg.hidden)
        } catch (error: Throwable) {
            result.close()
            throw error
        }
    }

    /** Logits of one audio channel: ORT Gemm when available (NEON, multithreaded), else the Kotlin loop. */
    private fun headLogits(vec: FloatArray, channel: Int): FloatArray {
        val session = heads
        val tables = headTables
        if (session != null && tables != null) {
            val input = tensor(vec, longArrayOf(1, cfg.hidden.toLong()), "head_vec")
            try {
                session.run(mapOf("vec" to input, "table" to tables[channel])).use { result ->
                    (result[0] as OnnxTensor).floats().get(logitsScratch, 0, weights.audioVocab)
                }
                return logitsScratch
            } finally {
                input.close()
            }
        }
        val vocab = weights.audioVocab
        val hidden = cfg.hidden
        val logits = logitsScratch
        val table = weights.audioFlat
        var off = channel * vocab * hidden
        for (id in 0 until vocab) {
            var a0 = 0f
            var a1 = 0f
            var a2 = 0f
            var a3 = 0f
            var h = 0
            while (h < hidden - 3) {
                a0 += vec[h] * table.get(off + h)
                a1 += vec[h + 1] * table.get(off + h + 1)
                a2 += vec[h + 2] * table.get(off + h + 2)
                a3 += vec[h + 3] * table.get(off + h + 3)
                h += 4
            }
            while (h < hidden) {
                a0 += vec[h] * table.get(off + h)
                h += 1
            }
            logits[id] = (a0 + a1) + (a2 + a3)
            off += hidden
        }
        return logits
    }

    private fun textLogits(vec: FloatArray): FloatArray {
        val session = heads
        val table = textTable
        if (session != null && table != null) {
            val input = tensor(vec, longArrayOf(1, cfg.hidden.toLong()), "head_vec")
            try {
                session.run(mapOf("vec" to input, "table" to table)).use { result ->
                    val out = (result[0] as OnnxTensor).floats()
                    return FloatArray(out.remaining()).also { out.get(it) }
                }
            } finally {
                input.close()
            }
        }
        return matmul(vec, weights.text)
    }

    private fun sampleChannel(vec: FloatArray, channel: Int, history: Array<ChannelWindow>, random: Random): Int {
        val logits = headLogits(vec, channel)
        val code = sample(logits, history[channel].codes(), random)
        history[channel].add(code)
        return code
    }

    private fun sample(logits: FloatArray, previous: IntArray, random: Random): Int {
        val scores = scoresScratch
        logits.copyInto(scores)
        if (previous.isNotEmpty()) {
            for (id in previous) {
                val value = scores[id]
                scores[id] = if (value < 0f) value * 1.2f else value / 1.2f
            }
        }
        for (i in scores.indices) scores[i] = scores[i] / 0.8f
        val top = topIndices(scores, 25)
        val probs = softmax(FloatArray(top.size) { scores[top[it]] })
        var keep = 0.0
        var passed = false
        for (i in probs.indices) {
            if (passed) probs[i] = 0f
            keep += probs[i]
            if (!passed && keep - probs[i] >= 0.95f) {
                probs[i] = 0f
                passed = true
            }
        }
        var sum = 0.0
        for (p in probs) sum += p
        if (sum <= 0.0) return top[0]
        var cursor = random.nextDouble() * sum
        for (i in probs.indices) {
            cursor -= probs[i]
            if (cursor <= 0.0) return top[i]
        }
        return top[top.lastIndex]
    }

    /**
     * MOSS streaming decoder (decode_step). Each call decodes only the new
     * frames and threads the attention caches through, so a sentence costs
     * O(frames) instead of re-decoding the whole prefix. Bit-exact with
     * decode_full. The previous run's outputs feed the next run directly.
     */
    private inner class CodecStream : AutoCloseable {
        private var state: Map<String, OnnxTensor> = initialCodecState()
        private var owner: OrtSession.Result? = null

        fun decode(frames: List<IntArray>): FloatArray {
            if (frames.isEmpty()) return FloatArray(0)
            val time = frames.size
            val codes = IntArray(time * cfg.nVq)
            for (t in frames.indices) {
                for (c in 0 until cfg.nVq) codes[t * cfg.nVq + c] = frames[t][c]
            }
            val codesTensor = intTensor(codes, longArrayOf(1, time.toLong(), cfg.nVq.toLong()))
            val lengthTensor = intTensor(intArrayOf(time), longArrayOf(1))
            val result = try {
                val feeds = HashMap<String, OnnxTensor>(state)
                feeds["audio_codes"] = codesTensor
                feeds["audio_code_lengths"] = lengthTensor
                codec.run(feeds)
            } finally {
                codesTensor.close()
                lengthTensor.close()
            }
            val next = HashMap<String, OnnxTensor>()
            for ((input, output) in codecSpec.links) {
                next[input] = result.get(output).get() as OnnxTensor
            }
            val audio = result.get("audio").get() as OnnxTensor
            val lengths = result.get("audio_lengths").get() as OnnxTensor
            val valid = (lengths.value as IntArray)[0]
            val shape = audio.info.shape
            val data = audio.floats()
            val channels = if (shape.size >= 3) shape[1].toInt() else 1
            val length = if (shape.size >= 3) shape[2].toInt() else data.remaining() / channels
            val count = valid.coerceIn(0, length)
            val mono = FloatArray(count)
            for (channel in 0 until channels) {
                val base = channel * length
                for (sample in 0 until count) mono[sample] += data.get(base + sample)
            }
            if (channels > 1) for (sample in 0 until count) mono[sample] /= channels
            owner?.close()
            owner = result
            state = next
            return mono
        }

        override fun close() {
            owner?.close()
            owner = null
        }
    }

    private var codecInitial: Map<String, OnnxTensor>? = null

    private fun initialCodecState(): Map<String, OnnxTensor> {
        codecInitial?.let { return it }
        val created = HashMap<String, OnnxTensor>()
        for (entry in codecSpec.inputs) {
            val count = entry.shape.fold(1L) { acc, d -> acc * d }.toInt()
            val buffer = ByteBuffer.allocateDirect(count * 4).order(ByteOrder.nativeOrder())
            if (entry.fill != 0) {
                val ints = buffer.asIntBuffer()
                for (i in 0 until count) ints.put(i, entry.fill)
            }
            buffer.rewind()
            val type = if (entry.isFloat) OnnxJavaType.FLOAT else OnnxJavaType.INT32
            created[entry.name] = OnnxTensor.createTensor(env, buffer, entry.shape, type)
        }
        codecInitial = created
        return created
    }


    private val floatBuffers = HashMap<String, ByteBuffer>()
    private val longBuffers = HashMap<String, ByteBuffer>()
    private val intBuffers = HashMap<String, ByteBuffer>()
    private val logitsScratch = FloatArray(1024)
    private val scoresScratch = FloatArray(1024)

    private fun floatBuf(key: String, bytes: Int): ByteBuffer {
        val current = floatBuffers[key]
        if (current != null && current.capacity() >= bytes) {
            current.clear()
            current.limit(bytes)
            return current
        }
        val created = ByteBuffer.allocateDirect(bytes).order(ByteOrder.LITTLE_ENDIAN)
        floatBuffers[key] = created
        created.limit(bytes)
        return created
    }

    private fun tensor(data: FloatArray, shape: LongArray, key: String = "f${data.size}"): OnnxTensor {
        val buffer = floatBuf(key, data.size * 4)
        buffer.asFloatBuffer().put(data)
        buffer.rewind()
        buffer.limit(data.size * 4)
        return OnnxTensor.createTensor(env, buffer, shape, OnnxJavaType.FLOAT)
    }

    private fun longTensor(data: LongArray, shape: LongArray, key: String = "l${data.size}"): OnnxTensor {
        val bytes = data.size * 8
        val current = longBuffers[key]
        val buffer = if (current != null && current.capacity() >= bytes) {
            current.clear()
            current.limit(bytes)
            current
        } else {
            ByteBuffer.allocateDirect(bytes).order(ByteOrder.LITTLE_ENDIAN).also { longBuffers[key] = it }
        }
        buffer.asLongBuffer().put(data)
        buffer.rewind()
        buffer.limit(bytes)
        return OnnxTensor.createTensor(env, buffer, shape, OnnxJavaType.INT64)
    }

    private fun intTensor(data: IntArray, shape: LongArray): OnnxTensor {
        val bytes = data.size * 4
        val key = "i${data.size}"
        val current = intBuffers[key]
        val buffer = if (current != null && current.capacity() >= bytes) {
            current.clear()
            current.limit(bytes)
            current
        } else {
            ByteBuffer.allocateDirect(bytes).order(ByteOrder.LITTLE_ENDIAN).also { intBuffers[key] = it }
        }
        buffer.asIntBuffer().put(data)
        buffer.rewind()
        buffer.limit(bytes)
        return OnnxTensor.createTensor(env, buffer, shape, OnnxJavaType.INT32)
    }

    private fun vector(tensor: OnnxTensor): FloatArray {
        val buffer = tensor.floats()
        val out = FloatArray(cfg.hidden)
        buffer.position(buffer.limit() - cfg.hidden)
        buffer.get(out)
        return out
    }

    private fun lastTime(tensor: OnnxTensor): FloatArray = vector(tensor)

    private class CacheStep(val hidden: FloatArray, val kv: KvState, val promptLength: Int)

    /** Backbone cache: the outputs of the run that produced it, kept open and fed to the next run. */
    private class KvState(
        private val owner: OrtSession.Result,
        val keys: List<OnnxTensor>,
        val values: List<OnnxTensor>,
    ) : AutoCloseable {
        override fun close() = owner.close()

        companion object {
            fun of(result: OrtSession.Result, layers: Int) = KvState(
                result,
                List(layers) { result[1 + it] as OnnxTensor },
                List(layers) { result[1 + layers + it] as OnnxTensor },
            )
        }
    }

    private class AcousticOut(
        private val owner: OrtSession.Result,
        private val raw: FloatArray,
        val keys: OnnxTensor,
        val values: OnnxTensor,
        private val hidden: Int,
    ) : AutoCloseable {
        fun slice(time: Int): FloatArray = raw.copyOfRange(time * hidden, (time + 1) * hidden)
        override fun close() = owner.close()
    }

    private class AcousticFrame(val codes: IntArray, val eos: Boolean)

    companion object {
        private const val TAG = "AmiOnnx"
        internal const val FIRST_STREAM_FRAMES = 4
        internal const val STREAM_CHUNK_FRAMES = 4
        private const val MAX_CODEC_CHUNK = 25

        private fun elapsedMs(started: Long): Long = (System.nanoTime() - started) / 1_000_000L

        fun deviceThreads(): Int {
            val processors = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
            val freqs = (0 until processors).map { index ->
                runCatching {
                    File("/sys/devices/system/cpu/cpu$index/cpufreq/cpuinfo_max_freq").readText().trim().toLong()
                }.getOrDefault(0L)
            }
            return amiIntraOpThreads(freqs, processors)
        }

        fun load(
            context: Context,
            packDir: File,
            providerName: String = "xnnpack",
            spinning: Boolean = false,
        ): OnnxAmiEngine {
            val env = OrtEnvironment.getEnvironment()
            val threads = deviceThreads()
            val requested = providerName.ifBlank { "xnnpack" }
            val opened = try {
                openSessions(env, packDir, threads, requested, spinning)
            } catch (error: Exception) {
                if (requested == "cpu") throw error
                Log.w(TAG, "ort provider $requested failed, using cpu", error)
                openSessions(env, packDir, threads, "cpu", spinning)
            }
            val heads = runCatching {
                val model = context.assets.open("ami/heads_gemm.onnx").use { it.readBytes() }
                val options = OrtSession.SessionOptions()
                options.setIntraOpNumThreads(threads)
                options.setInterOpNumThreads(1)
                options.addConfigEntry("session.intra_op.allow_spinning", if (spinning) "1" else "0")
                env.createSession(model, options)
            }.onFailure { error -> Log.w(TAG, "ami head gemm unavailable", error) }.getOrNull()
            val cfg = ModelConfig.read(File(packDir, "config.json").readText())
            val weights = Weights.read(Npy.readNpz(File(packDir, "vieneu_v3_heads.npz").readBytes()), cfg)
            val centroid = context.assets.open("ami/c4_centroid.f32").readBytes()
            val speaker = FloatArray(192)
            ByteBuffer.wrap(centroid).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(speaker)
            val text = VietnameseSpeechText.load(context.assets.open("ami/vi_lexicon.tsv").bufferedReader().readText())
            val tokenizer = PhonemeTokenizer.parse(File(packDir, "tokenizer.json").readText())
            Log.i(TAG, "loaded ami onnx provider=${opened.provider} spin=$spinning threads=$threads heads=${heads != null}")
            return OnnxAmiEngine(
                env = env,
                prefill = opened.sessions[0],
                decode = opened.sessions[1],
                acoustic = opened.sessions[2],
                codec = opened.sessions[3],
                codecSpec = CodecStreamSpec.read(File(packDir, "codec_browser_onnx_meta.json").readText()),
                text = text,
                tokenizer = tokenizer,
                weights = weights,
                cfg = cfg,
                anchor = weights.anchor(speaker),
                threads = threads,
                provider = if (spinning) "${opened.provider}+spin" else opened.provider,
                heads = heads,
            )
        }

        /**
         * Milliseconds for one generation frame (one decode step plus the 16
         * acoustic calls) with the given ORT setup, on dummy inputs. Used once
         * per pack and device to pick between XNNPACK (spinning off, as ORT
         * recommends for it) and the plain CPU provider with spinning off or
         * on. Which is fastest depends on the phone, so the phone decides.
         */
        fun measureFrameMs(packDir: File, provider: String, spinning: Boolean, frames: Int = 16): Double {
            val env = OrtEnvironment.getEnvironment()
            val threads = deviceThreads()
            val (options, _) = sessionOptions(threads, provider, spinning)
            val decode = env.createSession(File(packDir, "vieneu_decode_step.onnx").absolutePath, options)
            try {
                val acoustic = env.createSession(File(packDir, "vieneu_acoustic_cached.onnx").absolutePath, options)
                try {
                    return timeFrames(env, decode, acoustic, frames)
                } finally {
                    acoustic.close()
                }
            } finally {
                decode.close()
            }
        }

        private fun timeFrames(env: OrtEnvironment, decode: OrtSession, acoustic: OrtSession, frames: Int): Double {
            fun shapeOf(session: OrtSession, name: String): LongArray =
                (session.inputInfo.getValue(name).info as ai.onnxruntime.TensorInfo).shape
            fun floats(shape: LongArray): OnnxTensor {
                val count = shape.fold(1L) { acc, dim -> acc * dim }.toInt()
                val buffer = ByteBuffer.allocateDirect(count * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
                return OnnxTensor.createTensor(env, buffer, shape)
            }
            fun longs(values: LongArray, shape: LongArray): OnnxTensor = OnnxTensor.createTensor(
                env,
                ByteBuffer.allocateDirect(values.size * 8).order(ByteOrder.nativeOrder()).asLongBuffer().put(values).also { it.rewind() },
                shape,
            )
            val embShape = shapeOf(decode, "inputs_embeds")
            val hidden = embShape.last()
            val layers = decode.inputNames.count { it.startsWith("past_k_") }
            val kvShape = shapeOf(decode, "past_k_0").also { it[2] = 0 }
            val localShape = shapeOf(acoustic, "past_k_0").also { it[2] = 0 }
            val emptyKv = floats(kvShape)
            val emptyLocal = floats(localShape)
            var kv: OrtSession.Result? = null
            val times = ArrayList<Double>(frames)
            try {
                for (frame in 0 until frames + 3) {
                    val started = System.nanoTime()
                    var local: OrtSession.Result? = null
                    for (channel in 0 until 16) {
                        val steps = if (channel == 0) 2L else 1L
                        val token = floats(longArrayOf(1, steps, hidden))
                        val ids = longs(if (channel == 0) longArrayOf(0, 1) else longArrayOf(channel + 1L), longArrayOf(1, steps))
                        val pastK = local?.get(1) as OnnxTensor? ?: emptyLocal
                        val pastV = local?.get(2) as OnnxTensor? ?: emptyLocal
                        val next = acoustic.run(mapOf("token_emb" to token, "position_ids" to ids, "past_k_0" to pastK, "past_v_0" to pastV))
                        token.close()
                        ids.close()
                        local?.close()
                        local = next
                    }
                    local?.close()
                    val emb = floats(longArrayOf(1, 1, hidden))
                    val pos = longs(longArrayOf(frame.toLong()), longArrayOf(1, 1))
                    val feeds = HashMap<String, OnnxTensor>()
                    feeds["inputs_embeds"] = emb
                    feeds["position_ids"] = pos
                    for (index in 0 until layers) {
                        feeds["past_k_$index"] = kv?.get(1 + index) as OnnxTensor? ?: emptyKv
                        feeds["past_v_$index"] = kv?.get(1 + layers + index) as OnnxTensor? ?: emptyKv
                    }
                    val next = decode.run(feeds)
                    emb.close()
                    pos.close()
                    kv?.close()
                    kv = next
                    if (frame >= 3) times += (System.nanoTime() - started) / 1e6
                }
            } finally {
                kv?.close()
                emptyKv.close()
                emptyLocal.close()
            }
            return times.sorted()[times.size / 2]
        }

        private fun sessionOptions(threads: Int, requested: String, spinning: Boolean): Pair<OrtSession.SessionOptions, String> {
            val options = OrtSession.SessionOptions()
            options.setIntraOpNumThreads(threads)
            options.setInterOpNumThreads(1)
            options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            // Spinning keeps the pool threads awake between the ~17 small ORT calls
            // of every frame instead of parking and waking them each time.
            options.addConfigEntry("session.intra_op.allow_spinning", if (spinning) "1" else "0")
            val provider = applyProvider(options, requested, threads)
            return options to provider
        }

        private fun openSessions(
            env: OrtEnvironment,
            packDir: File,
            threads: Int,
            requested: String,
            spinning: Boolean,
        ): OpenedSessions {
            val (backboneOptions, provider) = sessionOptions(threads, requested, spinning)
            val backboneNames = listOf(
                "vieneu_prefill.onnx",
                "vieneu_decode_step.onnx",
                "vieneu_acoustic_cached.onnx",
            )
            val sessions = ArrayList<OrtSession>(4)
            try {
                for (name in backboneNames) {
                    sessions += env.createSession(File(packDir, name).absolutePath, backboneOptions)
                }
                sessions += env.createSession(File(packDir, "moss_audio_tokenizer_decode_step.onnx").absolutePath, backboneOptions)
            } catch (error: Exception) {
                sessions.forEach { runCatching { it.close() } }
                throw error
            }
            return OpenedSessions(sessions, provider)
        }

        private fun applyProvider(options: OrtSession.SessionOptions, name: String, threads: Int): String {
            return try {
                when (name) {
                    "xnnpack" -> {
                        options.addXnnpack(mapOf("intra_op_num_threads" to threads.toString()))
                        "xnnpack"
                    }
                    "nnapi" -> {
                        options.addNnapi()
                        "nnapi"
                    }
                    else -> "cpu"
                }
            } catch (error: Exception) {
                Log.w(TAG, "ort provider $name unavailable, using cpu", error)
                "cpu"
            }
        }
    }
}

private class OpenedSessions(val sessions: List<OrtSession>, val provider: String)

internal fun amiIntraOpThreads(maxFreqKHz: List<Long>, processors: Int): Int {
    val cpus = processors.coerceAtLeast(1)
    val positive = maxFreqKHz.filter { it > 0L }
    if (positive.size < 2 || positive.distinct().size <= 1) {
        return min(4, max(1, cpus / 2))
    }
    val slowest = positive.minOrNull() ?: return min(4, max(1, cpus / 2))
    val big = positive.count { it >= (slowest * 1.2).toLong() }
    return big.coerceIn(1, cpus)
}

private class ChannelWindow(private val window: Int) {
    private val seen = HashMap<Int, Int>()
    private val order = ArrayDeque<Int>()

    fun add(code: Int) {
        seen[code] = (seen[code] ?: 0) + 1
        if (window > 0) {
            order.addLast(code)
            if (order.size > window) {
                val old = order.removeFirst()
                val count = seen[old] ?: 0
                if (count <= 1) seen.remove(old) else seen[old] = count - 1
            }
        }
    }

    fun codes(): IntArray = seen.keys.toIntArray()
}

private class ModelConfig(
    val nVq: Int,
    val hidden: Int,
    val layers: Int,
    val localHeads: Int,
    val localHeadDim: Int,
    val audioPad: Int,
    val textStart: Int,
    val textEnd: Int,
    val speechStart: Int,
    val speechEnd: Int,
    val styleId: Int,
) {
    companion object {
        fun read(json: String): ModelConfig {
            val root = Json.parseToJsonElement(json).jsonObject
            fun num(name: String) = root.getValue(name).jsonPrimitive.int
            val hidden = num("hidden_size")
            val heads = root["local_num_attention_heads"]?.jsonPrimitive?.int ?: 8
            return ModelConfig(
                nVq = num("n_vq"),
                hidden = hidden,
                layers = num("num_hidden_layers"),
                localHeads = heads,
                localHeadDim = hidden / heads,
                audioPad = num("audio_pad_token_id"),
                textStart = num("text_prompt_start_token_id"),
                textEnd = num("text_prompt_end_token_id"),
                speechStart = num("speech_generation_start_token_id"),
                speechEnd = num("speech_generation_end_token_id"),
                styleId = root["default_style_token_id"]?.jsonPrimitive?.int ?: 16,
            )
        }
    }
}

private class Weights(
    val text: Array<FloatArray>,
    val audio: Array<Array<FloatArray>>,
    /** Direct (off-heap) copy of audio_emb, shared with ORT for the head Gemm. */
    val audioFlat: FloatBuffer,
    val audioVocab: Int,
    val xvecW: Array<FloatArray>,
    val xvecB: FloatArray,
    val lnW: FloatArray,
    val lnB: FloatArray,
    val lnEps: Float,
) {
    fun anchor(speaker: FloatArray): FloatArray {
        val hidden = xvecB.size
        val projected = FloatArray(hidden)
        for (row in 0 until hidden) {
            var sum = xvecB[row]
            val weights = xvecW[row]
            for (column in speaker.indices) sum += speaker[column] * weights[column]
            projected[row] = sum
        }
        var mean = 0f
        for (v in projected) mean += v
        mean /= projected.size
        var variance = 0f
        for (v in projected) {
            val d = v - mean
            variance += d * d
        }
        variance /= projected.size
        val scale = 1f / sqrt(variance + lnEps)
        return FloatArray(hidden) { index -> ((projected[index] - mean) * scale) * lnW[index] + lnB[index] }
    }

    companion object {
        fun read(npz: Map<String, NpyArray>, cfg: ModelConfig): Weights {
            fun matrix(name: String, rows: Int, cols: Int): Array<FloatArray> {
                val flat = npz.getValue(name).floats
                return Array(rows) { row -> flat.copyOfRange(row * cols, (row + 1) * cols) }
            }
            val audioFlat = npz.getValue("audio_emb").floats
            val audio = Array(cfg.nVq) { channel ->
                Array(1024) { id ->
                    val start = (channel * 1024 + id) * cfg.hidden
                    audioFlat.copyOfRange(start, start + cfg.hidden)
                }
            }
            return Weights(
                text = matrix("text_emb", npz.getValue("text_emb").shape[0], cfg.hidden),
                audio = audio,
                audioFlat = ByteBuffer.allocateDirect(audioFlat.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().also {
                    it.put(audioFlat)
                    it.rewind()
                },
                audioVocab = 1024,
                xvecW = matrix("xvec_w", cfg.hidden, 192),
                xvecB = npz.getValue("xvec_b").floats,
                lnW = npz.getValue("xvec_ln_w").floats,
                lnB = npz.getValue("xvec_ln_b").floats,
                lnEps = npz.getValue("xvec_ln_eps").floats[0],
            )
        }
    }
}

private fun topIndices(scores: FloatArray, k: Int): IntArray {
    val ids = IntArray(k) { -1 }
    val best = FloatArray(k) { Float.NEGATIVE_INFINITY }
    for (i in scores.indices) {
        val score = scores[i]
        if (score <= best[k - 1]) continue
        var at = k - 1
        while (at > 0 && score > best[at - 1]) {
            best[at] = best[at - 1]
            ids[at] = ids[at - 1]
            at -= 1
        }
        best[at] = score
        ids[at] = i
    }
    return ids
}

private fun softmax(values: FloatArray): FloatArray {
    var max = Float.NEGATIVE_INFINITY
    for (v in values) if (v > max) max = v
    var sum = 0.0
    val out = FloatArray(values.size)
    for (i in values.indices) {
        val e = exp((values[i] - max).toDouble())
        out[i] = e.toFloat()
        sum += e
    }
    for (i in out.indices) out[i] = (out[i] / sum).toFloat()
    return out
}

private fun argmax(values: FloatArray): Int {
    var best = 0
    for (i in 1 until values.size) if (values[i] > values[best]) best = i
    return best
}

private fun matmul(vec: FloatArray, rows: Array<FloatArray>): FloatArray {
    val out = FloatArray(rows.size)
    for (i in rows.indices) {
        var sum = 0f
        val row = rows[i]
        for (h in vec.indices) sum += vec[h] * row[h]
        out[i] = sum
    }
    return out
}

private fun OnnxTensor.floats(): FloatBuffer = getFloatBuffer()

/** Install root of the "Ami nhanh" int8 pack (kept from the debug int8 test so it is not re-downloaded). */
const val AMI_FAST_DIR = "ami-voice-int8"
internal val AMI_FAST_LEGACY_VERSIONS = setOf("app_offline_pack_int8_test")

/**
 * Pack the engine loads: the fast pack when the user chose it and it is
 * installed, otherwise v1. Choosing fast before it is downloaded keeps the
 * natural voice instead of dropping to the system voice.
 */
fun amiInstalledDir(context: Context): File {
    val app = context.applicationContext
    val prefs = app.getSharedPreferences("ami_voice", Context.MODE_PRIVATE)
    val fast = File(File(app.filesDir, AMI_FAST_DIR), "installed")
    if (amiQualityFrom(prefs) == AmiVoiceQuality.FAST && File(fast, "READY").isFile) return fast
    return File(File(app.filesDir, "ami-voice"), "installed")
}

object AmiEngines {
    private val lock = Any()
    private var engine: OnnxAmiEngine? = null
    private var loadedFrom: String? = null
    private var inUse = 0
    private var closeRequested = false

    fun synthesize(
        context: Context,
        text: String,
        cancelled: () -> Boolean,
        onPcm: ((FloatArray) -> Unit)? = null,
        timing: AmiStageTiming? = null,
    ): FloatArray {
        val current = synchronized(lock) {
            inUse += 1
            closeRequested = false
            load(context)
        }
        return try {
            current.synthesize(text, cancelled, onPcm = onPcm, timing = timing)
        } finally {
            synchronized(lock) {
                inUse -= 1
                if (closeRequested && inUse == 0) closeLocked()
            }
        }
    }

    fun preload(context: Context) {
        val dir = amiInstalledDir(context)
        if (!File(dir, "READY").isFile) return
        var held = false
        val engine = try {
            synchronized(lock) {
                if (closeRequested) return
                inUse += 1
                held = true
                load(context)
            }
        } catch (error: Exception) {
            if (held) {
                synchronized(lock) {
                    inUse -= 1
                    if (closeRequested && inUse == 0) closeLocked()
                }
            }
            throw error
        }
        try {
            if (!engine.isWarm) engine.warmup()
        } finally {
            synchronized(lock) {
                inUse -= 1
                if (closeRequested && inUse == 0) closeLocked()
            }
        }
    }

    /** Benchmark note: which ORT setup the tuning picked and the per-frame times it measured. */
    fun profileNote(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences("ami_voice", Context.MODE_PRIVATE)
        val key = amiProfileKey(amiInstalledDir(context))
        val chosen = prefs.getString(key, null) ?: return ""
        return " · ORT $chosen (${prefs.getString("${key}_ms", "")} ms/khung)"
    }

    /** True when sessions for the currently selected pack are already open. */
    fun isLoaded(context: Context): Boolean = synchronized(lock) {
        engine != null && loadedFrom == amiInstalledDir(context).absolutePath
    }

    fun closeIfIdle() {
        synchronized(lock) {
            if (inUse > 0) {
                closeRequested = true
                return
            }
            closeLocked()
        }
    }

    fun close() {
        synchronized(lock) {
            closeRequested = false
            closeLocked()
        }
    }

    private fun load(context: Context): OnnxAmiEngine {
        val dir = amiInstalledDir(context)
        val path = dir.absolutePath
        val current = engine
        if (current != null && loadedFrom == path) return current
        current?.close()
        val prefs = context.applicationContext.getSharedPreferences("ami_voice", Context.MODE_PRIVATE)
        val stored = prefs.getString("ort_provider", null)
        val (provider, spinning) = if (stored == "cpu" || stored == "nnapi" || stored == "xnnpack") {
            stored to prefs.getBoolean("ort_spin", false)
        } else {
            tunedProfile(prefs, dir)
        }
        return OnnxAmiEngine.load(context.applicationContext, dir, provider, spinning).also {
            engine = it
            loadedFrom = path
        }
    }

    /**
     * Picks, once per pack and device, the fastest of XNNPACK, CPU and
     * CPU with spinning, by timing 16 dummy frames of each (about a second
     * or two per setup, once). Same fp32 model in every case; only
     * rounding-level differences, so the voice keeps its character.
     */
    private fun tunedProfile(prefs: android.content.SharedPreferences, dir: File): Pair<String, Boolean> {
        val key = amiProfileKey(dir)
        prefs.getString(key, null)?.let { saved -> return amiProfileFrom(saved) }
        val measured = LinkedHashMap<String, Double?>()
        for (profile in AMI_PROFILES) {
            val (provider, spinning) = amiProfileFrom(profile)
            measured[profile] = runCatching { OnnxAmiEngine.measureFrameMs(dir, provider, spinning) }
                .onFailure { Log.w("AmiOnnx", "tune $profile failed", it) }.getOrNull()
        }
        val chosen = amiChooseProfile(measured)
        val note = measured.entries.joinToString(" ") { (name, ms) -> "$name=${ms?.let { "%.1f".format(it) } ?: "-"}" }
        Log.i("AmiOnnx", "ort tune ${dir.parentFile?.name}: $note -> $chosen")
        prefs.edit()
            .putString(key, chosen)
            .putString("${key}_ms", note)
            .apply()
        return amiProfileFrom(chosen)
    }

    private fun closeLocked() {
        engine?.close()
        engine = null
        loadedFrom = null
    }
}

internal const val AMI_PROFILE_XNNPACK = "xnnpack"
internal const val AMI_PROFILE_CPU = "cpu"
internal const val AMI_PROFILE_CPU_SPIN = "cpu_spin"
internal val AMI_PROFILES = listOf(AMI_PROFILE_XNNPACK, AMI_PROFILE_CPU, AMI_PROFILE_CPU_SPIN)

internal fun amiProfileKey(dir: File): String = "ort_profile_v1_${dir.parentFile?.name ?: dir.name}"

/**
 * The fastest measured setup, but another setup must beat XNNPACK (the
 * setup used so far) by 5% to replace it; a failed measurement never wins.
 */
internal fun amiChooseProfile(measuredMs: Map<String, Double?>): String {
    val base = measuredMs[AMI_PROFILE_XNNPACK]
    val best = measuredMs.entries
        .filter { it.value != null }
        .minByOrNull { it.value!! } ?: return AMI_PROFILE_XNNPACK
    if (base == null || best.key == AMI_PROFILE_XNNPACK) return best.key
    return if (best.value!! < base * 0.95) best.key else AMI_PROFILE_XNNPACK
}

/** Provider name and whether intra-op threads spin, for a saved profile. */
internal fun amiProfileFrom(saved: String): Pair<String, Boolean> = when (saved) {
    AMI_PROFILE_CPU_SPIN -> "cpu" to true
    AMI_PROFILE_CPU -> "cpu" to false
    else -> "xnnpack" to false
}

/** Typical length: about 3.3 frames per syllable, padded so gating stays safe. */
internal fun estimatedFrames(phonemes: String): Int {
    val syllables = syllableCount(phonemes)
    return max(1, ceil(3.6 * syllables).toInt() + 2)
}

private fun syllableCount(phonemes: String): Int {
    val stripped = Regex("<\\|emotion_\\d+\\|>|</?en>").replace(phonemes, "")
    val vowels = "aeiouyæɐɑɒɔəɘɛɜɤɯɵøœʉʊʌɪɨ"
    var syllables = 0
    for (token in stripped.split(' ')) {
        if (token.isBlank()) continue
        var groups = 0
        var inVowel = false
        var consonant = true
        for (ch in token) {
            if (ch in vowels) {
                if (!inVowel && consonant) groups += 1
                inVowel = true
                consonant = false
            } else if (ch !in "ːˈˌ" && !ch.isDigit()) {
                inVowel = false
                consonant = true
            }
        }
        syllables += if (groups == 0) 1 else groups
    }
    return max(1, syllables)
}

private fun maxFrames(phonemes: String): Int {
    val stripped = Regex("<\\|emotion_\\d+\\|>|</?en>").replace(phonemes, "")
    val cap = 24 + ceil(2.0 * stripped.length).toInt()
    val vowels = "aeiouyæɐɑɒɔəɘɛɜɤɯɵøœʉʊʌɪɨ"
    var syllables = 0
    for (token in stripped.split(' ')) {
        if (token.isBlank()) continue
        var groups = 0
        var inVowel = false
        var consonant = true
        for (ch in token) {
            if (ch in vowels) {
                if (!inVowel && consonant) groups += 1
                inVowel = true
                consonant = false
            } else if (ch !in "ːˈˌ" && !ch.isDigit()) {
                inVowel = false
                consonant = true
            }
        }
        syllables += if (groups == 0) 1 else groups
    }
    syllables = max(1, syllables)
    val limited = if (!phonemes.contains("<|emotion_") && syllables <= 4 && stripped.length <= 24 * syllables) {
        min(cap, 13 + 5 * (syllables - 1))
    } else {
        cap
    }
    return max(1, min(300, limited))
}


internal class CodecStreamSpec(
    val inputs: List<Entry>,
    val links: List<Pair<String, String>>,
) {
    class Entry(val name: String, val shape: LongArray, val isFloat: Boolean, val fill: Int)

    companion object {
        fun read(json: String): CodecStreamSpec {
            val root = Json.parseToJsonElement(json).jsonObject
            val spec = root.getValue("streaming_decode").jsonObject
            val inputs = ArrayList<Entry>()
            val links = ArrayList<Pair<String, String>>()
            fun shape(value: kotlinx.serialization.json.JsonElement): LongArray =
                value.jsonArray.map { it.jsonPrimitive.long }.toLongArray()
            for (element in spec.getValue("transformer_offsets").jsonArray) {
                val item = element.jsonObject
                val name = item.getValue("input_name").jsonPrimitive.content
                inputs += Entry(name, shape(item.getValue("shape")), isFloat = false, fill = 0)
                links += name to item.getValue("output_name").jsonPrimitive.content
            }
            for (element in spec.getValue("attention_caches").jsonArray) {
                val item = element.jsonObject
                fun name(key: String) = item.getValue(key).jsonPrimitive.content
                inputs += Entry(name("offset_input_name"), shape(item.getValue("offset_shape")), isFloat = false, fill = 0)
                inputs += Entry(name("cached_keys_input_name"), shape(item.getValue("cache_shape")), isFloat = true, fill = 0)
                inputs += Entry(name("cached_values_input_name"), shape(item.getValue("cache_shape")), isFloat = true, fill = 0)
                inputs += Entry(name("cached_positions_input_name"), shape(item.getValue("positions_shape")), isFloat = false, fill = -1)
                links += name("offset_input_name") to name("offset_output_name")
                links += name("cached_keys_input_name") to name("cached_keys_output_name")
                links += name("cached_values_input_name") to name("cached_values_output_name")
                links += name("cached_positions_input_name") to name("cached_positions_output_name")
            }
            require(inputs.isNotEmpty()) { "streaming_decode has no state" }
            return CodecStreamSpec(inputs, links)
        }
    }
}
