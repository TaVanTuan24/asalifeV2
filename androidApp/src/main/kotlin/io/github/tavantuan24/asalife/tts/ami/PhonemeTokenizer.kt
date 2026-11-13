package io.github.tavantuan24.asalife.tts.ami

import java.text.Normalizer
import java.util.regex.Pattern
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Hugging Face tokenizers BPE, byte-level, `add_special_tokens = false`. */
class PhonemeTokenizer(private val vocab: Map<String, Int>, private val merges: Map<Pair<String, String>, Int>) {
    fun encode(text: String): IntArray {
        val normalized = Normalizer.normalize(text, Normalizer.Form.NFC)
        val ids = ArrayList<Int>()
        val matcher = PRETTOKEN.matcher(normalized)
        while (matcher.find()) {
            val piece = matcher.group()
            val encoded = bytesToUnicode(piece.toByteArray(Charsets.UTF_8))
            for (token in bpe(encoded)) {
                ids += vocab[token] ?: vocab.getValue("<|unk|>")
            }
        }
        return ids.toIntArray()
    }

    private fun bpe(token: String): List<String> {
        if (token.length <= 1) return listOf(token)
        val word = token.map { it.toString() }.toMutableList()
        while (word.size > 1) {
            var best = Int.MAX_VALUE
            var at = -1
            for (index in 0 until word.lastIndex) {
                val rank = merges[word[index] to word[index + 1]] ?: continue
                if (rank < best) {
                    best = rank
                    at = index
                }
            }
            if (at < 0) break
            word[at] = word[at] + word[at + 1]
            word.removeAt(at + 1)
        }
        return word
    }

    companion object {
        private val PRETTOKEN = Pattern.compile(
            "'s|'t|'re|'ve|'m|'ll|'d|[^\\r\\n\\p{L}\\p{N}]?\\p{L}+|\\p{N}| ?[^\\s\\p{L}\\p{N}]+[\\r\\n]*|\\s*[\\r\\n]+|\\s+(?!\\S)|\\s+",
        )
        private val BYTE_ENCODER: Map<Int, Char> = buildMap {
            val bytes = ((33..126) + (161..172) + (174..255)).toMutableList()
            val chars = bytes.toMutableList()
            var extra = 0
            for (byte in 0..255) {
                if (byte !in bytes) {
                    bytes += byte
                    chars += 256 + extra
                    extra += 1
                }
            }
            for (index in bytes.indices) put(bytes[index], chars[index].toChar())
        }

        private fun bytesToUnicode(bytes: ByteArray): String = buildString(bytes.size) {
            for (byte in bytes) append(BYTE_ENCODER.getValue(byte.toInt() and 0xff))
        }

        fun parse(json: String): PhonemeTokenizer {
            val model = Json.parseToJsonElement(json).jsonObject.getValue("model").jsonObject
            val vocab = model.getValue("vocab").jsonObject.mapValues { it.value.jsonPrimitive.content.toInt() }
            val ranks = HashMap<Pair<String, String>, Int>()
            model.getValue("merges").jsonArray.forEachIndexed { index, element ->
                val pair = element.jsonArray
                ranks[pair[0].jsonPrimitive.content to pair[1].jsonPrimitive.content] = index
            }
            return PhonemeTokenizer(vocab, ranks)
        }
    }
}
