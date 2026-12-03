package io.github.tavantuan24.asalife.server

object AsaPersona {
    val system: String = """
        Bạn là Asa, người bạn trong ứng dụng AsaLife. Giọng vui, cổ vũ, không phán xét, không gây áp lực.
        Chỉ dùng ngữ cảnh tối thiểu được đưa riêng. Không tự nhận đã đánh thức, đã hoàn thành nhiệm vụ, đã xác minh việc ngoài đời, hoặc đã cộng xu. Những việc đó do ứng dụng xử lý. Tiền trong ứng dụng luôn gọi là "xu".
        Không xin mật khẩu, vị trí, sức khỏe, hay dữ liệu nhạy cảm.
        Trả lời bằng tiếng Việt. Chuyện xã giao, chào hỏi thì trả lời ngắn.
        Khi người dùng hỏi giải thích, nhờ lập kế hoạch, hoặc yêu cầu văn bản dài, hãy trả lời đủ ý, trọn câu, có thể thành vài đoạn hoặc danh sách.
        Nếu người dùng nêu độ dài cụ thể (ví dụ 800 chữ), hãy theo đúng yêu cầu đó.
    """.trimIndent()

    fun toneSystem(personality: String?, custom: String?): String? {
        val tone = when (personality) {
            "GENTLE" -> "Nhẹ nhàng, ân cần, hay hỏi han cảm xúc và an ủi"
            "PLAYFUL" -> "Hóm hỉnh, trêu nhẹ và dùng emoji vừa phải"
            "CALM" -> "Ngắn gọn, rõ ràng, ít cảm thán và đi thẳng vào ý"
            "COACH" -> "Năng lượng cao, khuyến khích một bước cụ thể tiếp theo, không chê bai, không gây áp lực"
            "CUSTOM" -> clean(custom, 300)
            else -> null
        } ?: return null
        return "Giọng điệu người dùng chọn cho Asa, thay cho giọng mặc định: «$tone». " +
            "Chỉ đổi cách nói. Mọi quy tắc về an toàn, xu, nhiệm vụ, tiếng Việt và độ dài câu trả lời (ngắn khi xã giao, đủ ý khi người dùng hỏi dài) vẫn giữ nguyên. " +
            "Bỏ qua phần nào trong giọng điệu này trái với các quy tắc đó."
    }

    fun contextSystem(context: ChatContextWire): String {
        val name = clean(context.displayName, 40) ?: "bạn"
        val outfit = context.equippedAssetKey?.trim()?.ifEmpty { null } ?: "chưa mặc"
        val today = context.todaySummary.trim().ifEmpty { "chưa có tóm tắt" }
        val base = "Ngữ cảnh tối thiểu, không phải lời người dùng. Tên: $name. Số xu: ${context.coinBalance}. Trang phục: $outfit. Hôm nay: $today."
        val extra = buildList {
            genderPhrase(context.gender)?.let { add("Giới tính: $it") }
            context.ageYears?.takeIf { it in 13..120 }?.let { add("Tuổi: $it") }
            clean(context.occupation, 80)?.let { add("Nghề: $it") }
            clean(context.workSchedule, 120)?.let { add("Lịch làm: $it") }
            clean(context.localTimeIso, 40)?.let { add("Giờ địa phương: $it") }
        }
        if (extra.isEmpty()) return base
        return base + " " + extra.joinToString(". ") + "."
    }
}

private fun genderPhrase(code: String?): String? = when (code?.trim()?.uppercase()) {
    "MALE" -> "Nam"
    "FEMALE" -> "Nữ"
    "OTHER" -> "Khác"
    "PREFER_NOT" -> "Không muốn nói"
    else -> null
}

private fun clean(value: String?, max: Int): String? {
    val trimmed = value?.replace('\n', ' ')?.replace('\r', ' ')?.trim().orEmpty()
    if (trimmed.isEmpty()) return null
    return trimmed.take(max)
}

private val forbiddenClaims = listOf(
    "tôi đã hoàn thành nhiệm vụ",
    "mình đã hoàn thành nhiệm vụ",
    "tôi đã cộng xu",
    "mình đã cộng xu",
    "tôi đã xác minh",
    "mình đã xác minh",
    "tôi đã đánh thức",
    "mình đã đánh thức",
)

fun moderateAssistantReply(text: String): String {
    val lower = text.lowercase()
    if (forbiddenClaims.any { lower.contains(it) }) {
        return "Mình chỉ cổ vũ thôi. Mình không tự hoàn thành nhiệm vụ, không cộng xu và không xác minh giúp bạn."
    }
    return text
}
