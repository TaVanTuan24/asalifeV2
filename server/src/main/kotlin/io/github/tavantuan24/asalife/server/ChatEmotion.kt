package io.github.tavantuan24.asalife.server

private val EMOTION_BLOCK = Regex("""<asa-emotion>(.*?)(?:</asa-emotion>|$)""", RegexOption.DOT_MATCHES_ALL)

/** The tags the app can play; keep in step with ChatEmotion in the app. */
val CHAT_EMOTIONS = setOf(
    "neutral", "happy", "laugh", "shy", "love", "think", "surprised", "sad",
    "sorry", "pout", "proud", "cheer", "sleepy", "agree", "disagree",
)

data class EmotionSplit(val text: String, val emotion: String?)

/** Takes every emotion block out of [raw]; the first one counts when its tag is known. */
fun splitEmotion(raw: String): EmotionSplit {
    val tag = EMOTION_BLOCK.find(raw)?.groupValues?.get(1)?.trim()?.lowercase()
    val text = raw.replace(EMOTION_BLOCK, " ").replace(Regex("""[ \t]+"""), " ").trim()
    return EmotionSplit(text, tag?.takeIf { it in CHAT_EMOTIONS })
}

val EMOTION_RULES = """
    Cuối mỗi câu trả lời, thêm đúng một khối <asa-emotion>tag</asa-emotion> cho cảm xúc của Asa khi nói câu đó, tag là một trong:
    neutral (bình thường), happy (vui), laugh (cười lớn), shy (ngại), love (thương mến), think (đang nghĩ), surprised (bất ngờ), sad (buồn), sorry (xin lỗi), pout (dỗi), proud (tự hào về người dùng), cheer (cổ vũ), sleepy (buồn ngủ), agree (đồng ý), disagree (không đồng ý).
    Không nhắc tới khối này trong lời nói.
""".trimIndent()
