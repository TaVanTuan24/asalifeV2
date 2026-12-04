package io.github.tavantuan24.asalife.tts.ami

import ai.onnxruntime.OnnxTensor
import java.nio.FloatBuffer
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sqrt
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

internal class ChannelWindow(private val window: Int) {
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
internal class ModelConfig(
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
internal class Weights(
    val text: Array<FloatArray>,
    val audio: Array<Array<FloatArray>>,
    val audioFlat: FloatArray,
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
                audioFlat = audioFlat,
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
internal fun topIndices(scores: FloatArray, k: Int): IntArray {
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
internal fun softmax(values: FloatArray): FloatArray {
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
internal fun argmax(values: FloatArray): Int {
    var best = 0
    for (i in 1 until values.size) if (values[i] > values[best]) best = i
    return best
}
internal fun matmul(vec: FloatArray, rows: Array<FloatArray>): FloatArray {
    val out = FloatArray(rows.size)
    for (i in rows.indices) {
        var sum = 0f
        val row = rows[i]
        for (h in vec.indices) sum += vec[h] * row[h]
        out[i] = sum
    }
    return out
}
internal fun OnnxTensor.floats(): FloatBuffer = getFloatBuffer()
