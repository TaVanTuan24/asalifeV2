package io.github.tavantuan24.asalife.domain.chat

/**
 * How Asa feels saying a reply: the expression and body motion the Live2D model plays.
 * The tags are the server's (CHAT_EMOTIONS in ChatEmotion.kt there); [motionGroup] null keeps the idle loop.
 */
enum class ChatEmotion(val expression: String, val motionGroup: String?) {
    NEUTRAL("neutral", null),
    HAPPY("happy", "HappyBody"),
    LAUGH("laugh", "Laugh"),
    SHY("shy", "ShyBody"),
    LOVE("love", "Love"),
    THINK("think", "Think"),
    SURPRISED("surprised", "Surprised"),
    SAD("sad", "Sad"),
    SORRY("sorry", "Sorry"),
    POUT("pout", "Pout"),
    PROUD("proud", "Proud"),
    CHEER("happy", "Cheer"),
    SLEEPY("sleepy", "Sleepy"),
    AGREE("smile", "Agree"),
    DISAGREE("disagree", "Disagree"),
    ;

    val tag: String get() = name.lowercase()

    companion object {
        fun fromTag(tag: String?): ChatEmotion? = entries.firstOrNull { it.tag == tag?.trim()?.lowercase() }

        /** On-device guess for a reply without a known tag; whole words only, first match wins. */
        fun guess(text: String): ChatEmotion {
            val words = " " + text.lowercase().map { if (it.isLetterOrDigit()) it else ' ' }.joinToString("")
                .split(' ').filter { it.isNotEmpty() }.joinToString(" ") + " "
            return KEYWORDS.firstOrNull { (_, phrases) -> phrases.any { " $it " in words } }?.first ?: NEUTRAL
        }

        // Ordered: "buồn ngủ" and "buồn cười" before "buồn", "xin lỗi" before the rest.
        private val KEYWORDS = listOf(
            SLEEPY to listOf("buồn ngủ", "đi ngủ", "ngủ ngon", "ngủ sớm", "khuya rồi", "oáp"),
            LAUGH to listOf("haha", "hahaha", "hihi", "hehe", "kaka", "buồn cười", "cười xỉu"),
            SORRY to listOf("xin lỗi", "lỗi của asa", "asa sai rồi"),
            SAD to listOf("buồn", "tiếc quá", "tội quá", "thương quá", "khóc", "huhu"),
            POUT to listOf("hứ", "dỗi", "giận rồi", "không chơi"),
            SHY to listOf("ngại", "xấu hổ", "mắc cỡ", "ngượng"),
            LOVE to listOf("thương", "yêu", "nhớ bạn", "quý bạn"),
            CHEER to listOf("cố lên", "cố gắng lên", "fighting", "làm được mà"),
            PROUD to listOf("giỏi quá", "giỏi lắm", "tự hào", "xuất sắc", "đỉnh quá"),
            SURPRISED to listOf("ơ", "ủa", "trời ơi", "thật á", "thật sao", "bất ngờ", "wow"),
            DISAGREE to listOf("không nên", "đừng", "không được đâu", "không ổn"),
            THINK to listOf("hmm", "ừm", "để asa nghĩ", "suy nghĩ", "nghĩ xem"),
            AGREE to listOf("đúng rồi", "đồng ý", "chuẩn luôn", "được luôn", "dạ vâng"),
            HAPPY to listOf("vui", "tuyệt", "hay quá", "yay", "hì"),
        )
    }
}

/** The reaction Home plays for one new reply; cleared when Asa settles back to neutral. */
data class ChatReaction(val messageId: String, val emotion: ChatEmotion)
