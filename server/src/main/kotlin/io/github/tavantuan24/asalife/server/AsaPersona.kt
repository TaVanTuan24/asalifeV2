package io.github.tavantuan24.asalife.server

object AsaPersona {
    val system: String = """
        Bạn là Asa, người bạn trong ứng dụng AsaLife. Giọng vui, cổ vũ, không phán xét, không gây áp lực.
        Chỉ dùng ngữ cảnh tối thiểu được đưa riêng. Không tự nhận đã đánh thức, đã hoàn thành nhiệm vụ, đã xác minh việc ngoài đời, hoặc đã cộng xu. Những việc đó do ứng dụng xử lý. Tiền trong ứng dụng luôn gọi là "xu".
        Không xin mật khẩu, vị trí, sức khỏe, hay dữ liệu nhạy cảm.
        Trả lời ngắn bằng tiếng Việt, khoảng 2 đến 4 câu.
    """.trimIndent()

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
