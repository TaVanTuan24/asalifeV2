package io.github.tavantuan24.asalife.tts.ami

import java.text.Normalizer

/**
 * Lexicon lookup after a small Vietnamese normalizer. Pronunciations come from
 * sea-g2p 0.9.1 (Apache-2.0): one syllable per line, `word<TAB>phonemes`.
 * Unknown words are left as written so the BPE tokenizer still has something to encode.
 */
class VietnameseSpeechText(private val lexicon: Map<String, String>) {
    fun phonemize(text: String): String {
        val normalized = expandNumbers(Normalizer.normalize(text, Normalizer.Form.NFC).lowercase())
        val tokens = Regex("\\p{L}+|\\p{N}+|[.!?…,;:]").findAll(normalized).map { it.value }.toList()
        return tokens.joinToString(" ") { token ->
            when {
                token.length == 1 && token[0] in ".!?…,;:" -> token
                else -> lexicon[token] ?: token
            }
        }.replace(Regex("\\s+([.!?…,;:])"), "$1")
    }

    private fun expandNumbers(text: String): String {
        val decimal = Regex("(\\d+)[.](\\d+)").replace(text) { match ->
            cardinal(match.groupValues[1]) + " chấm " + match.groupValues[2].map { digitWord(it) }.joinToString(" ")
        }
        return Regex("\\d+").replace(decimal) { cardinal(it.value) }
    }

    private fun digitWord(ch: Char): String = when (ch) {
        '0' -> "không"
        '1' -> "một"
        '2' -> "hai"
        '3' -> "ba"
        '4' -> "bốn"
        '5' -> "năm"
        '6' -> "sáu"
        '7' -> "bảy"
        '8' -> "tám"
        '9' -> "chín"
        else -> ch.toString()
    }

    private fun cardinal(raw: String): String {
        val numbers = raw.trimStart('0').ifEmpty { return "không" }
        val groups = ArrayList<String>()
        var index = numbers.length
        while (index > 0) {
            val start = maxOf(0, index - 3)
            groups += numbers.substring(start, index)
            index -= 3
        }
        val suffixes = arrayOf("", " nghìn", " triệu", " tỷ")
        val parts = ArrayList<String>()
        for ((groupIndex, group) in groups.withIndex()) {
            if (group.all { it == '0' }) continue
            val words = hundreds(group)
            if (words.isEmpty()) continue
            val suffix = suffixes[groupIndex % 4]
            val ty = " tỷ".repeat(groupIndex / 4)
            parts += words + suffix + ty
        }
        return if (parts.isEmpty()) "không" else parts.asReversed().joinToString(" ")
    }

    private fun hundreds(raw: String): String {
        if (raw.isEmpty() || raw == "000") return ""
        val padded = raw.padStart(3, '0')
        val hundreds = padded[0]
        val tens = padded[1]
        val units = padded[2]
        val parts = ArrayList<String>()
        if (hundreds != '0') parts += digitWord(hundreds) + " trăm"
        else if (raw.length == 3) parts += "không trăm"
        if (tens == '0') {
            if (units != '0' && (hundreds != '0' || raw.length == 3)) parts += "lẻ"
        } else if (tens == '1') {
            parts += "mười"
        } else {
            parts += digitWord(tens) + " mươi"
        }
        if (units != '0') {
            parts += when {
                units == '1' && tens != '0' && tens != '1' -> "mốt"
                units == '5' && tens != '0' -> "lăm"
                else -> digitWord(units)
            }
        }
        return parts.joinToString(" ")
    }

    companion object {
        fun load(text: String): VietnameseSpeechText {
            val map = HashMap<String, String>(24_000)
            text.lineSequence().forEach { line ->
                val tab = line.indexOf('\t')
                if (tab <= 0) return@forEach
                map[line.substring(0, tab)] = line.substring(tab + 1)
            }
            return VietnameseSpeechText(map)
        }
    }
}

private const val AMI_CLAUSE_LIMIT = 96

/** [streaming] splits the first sentence early so live speech starts sooner; a clip rendered ahead keeps it whole. */
fun amiSentences(text: String, streaming: Boolean = true): List<String> {
    val prepared = text.trim().replace(Regex("\\.{3,}"), "…")
    if (prepared.isEmpty()) return emptyList()
    val rough = prepared.split(Regex("(?<=[.!?…])\\s+|\\R+"))
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    val packed = ArrayList<String>()
    for (sentence in rough.ifEmpty { listOf(prepared) }) {
        packed += capClause(sentence)
    }
    val parts = packed.filter { it.isNotEmpty() }.ifEmpty { listOf(prepared) }
    return if (streaming) splitFirstChunkEarly(parts) else parts
}

internal const val AMI_FIRST_CHUNK_WORDS = 4
internal const val AMI_FIRST_CHUNK_MIN_WORDS = 7

internal fun splitFirstChunkEarly(parts: List<String>): List<String> {
    if (parts.isEmpty()) return parts
    val first = parts[0]
    val comma = first.split(Regex("(?<=[,;:])\\s+"), limit = 2).map { it.trim() }.filter { it.isNotEmpty() }
    if (comma.size == 2 && comma[0].split(Regex("\\s+")).size >= 2) {
        return listOf(comma[0], comma[1]) + parts.drop(1)
    }
    val words = first.split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.size >= AMI_FIRST_CHUNK_MIN_WORDS) {
        val head = words.take(AMI_FIRST_CHUNK_WORDS).joinToString(" ")
        val tail = words.drop(AMI_FIRST_CHUNK_WORDS).joinToString(" ")
        if (head.isNotEmpty() && tail.isNotEmpty()) {
            return listOf(head, tail) + parts.drop(1)
        }
    }
    return parts
}

private fun capClause(sentence: String): List<String> {
    if (sentence.length <= AMI_CLAUSE_LIMIT) return listOf(sentence)
    val pieces = sentence.split(Regex("(?<=[,;:])\\s+")).map { it.trim() }.filter { it.isNotEmpty() }
    if (pieces.size <= 1) return splitWords(sentence)
    val out = ArrayList<String>()
    val buffer = StringBuilder()
    for (piece in pieces) {
        if (piece.length > AMI_CLAUSE_LIMIT) {
            if (buffer.isNotEmpty()) {
                out += buffer.toString()
                buffer.clear()
            }
            out += splitWords(piece)
            continue
        }
        val next = if (buffer.isEmpty()) piece.length else buffer.length + 1 + piece.length
        if (buffer.isNotEmpty() && next > AMI_CLAUSE_LIMIT) {
            out += buffer.toString()
            buffer.clear()
        }
        if (buffer.isNotEmpty()) buffer.append(' ')
        buffer.append(piece)
    }
    if (buffer.isNotEmpty()) out += buffer.toString()
    return out.ifEmpty { listOf(sentence) }
}

private fun splitWords(sentence: String): List<String> {
    val words = sentence.split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.size <= 1) return listOf(sentence)
    val out = ArrayList<String>()
    val buffer = StringBuilder()
    for (word in words) {
        if (buffer.isNotEmpty() && buffer.length + 1 + word.length > AMI_CLAUSE_LIMIT) {
            out += buffer.toString()
            buffer.clear()
        }
        if (buffer.isNotEmpty()) buffer.append(' ')
        buffer.append(word)
    }
    if (buffer.isNotEmpty()) out += buffer.toString()
    return out
}
