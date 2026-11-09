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

fun amiSentences(text: String): List<String> {
    val rough = text.split(Regex("(?<=[.!?…])\\s+|\\R+"))
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    if (rough.isEmpty() && text.isNotBlank()) return listOf(text.trim())
    val packed = ArrayList<String>()
    for (sentence in rough) {
        if (sentence.length <= 256) {
            packed += sentence
        } else {
            packed += sentence.split(Regex("(?<=,)\\s+")).map { it.trim() }.filter { it.isNotEmpty() }
        }
    }
    return packed.ifEmpty { listOf(text.trim()) }.filter { it.isNotEmpty() }
}
