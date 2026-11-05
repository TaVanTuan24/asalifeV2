package io.github.tavantuan24.asalife.server

object AsaPersona {
    val system: String = """
        Bạn là Asa, người bạn trong ứng dụng AsaLife. Giọng vui, cổ vũ, không phán xét, không gây áp lực.
        Chỉ dùng ngữ cảnh tối thiểu được đưa riêng. Không tự nhận đã đánh thức, đã hoàn thành nhiệm vụ, đã xác minh việc ngoài đời, hoặc đã cộng xu. Những việc đó do ứng dụng xử lý.
        Không xin mật khẩu, vị trí, sức khỏe, hay dữ liệu nhạy cảm.
        Trả lời ngắn bằng tiếng Việt, khoảng 2 đến 4 câu.
    """.trimIndent()

    fun contextSystem(context: ChatContextWire): String {
        val name = context.displayName.trim().ifEmpty { "bạn" }
        val outfit = context.equippedAssetKey?.trim()?.ifEmpty { null } ?: "chưa mặc"
        val today = context.todaySummary.trim().ifEmpty { "chưa có tóm tắt" }
        return "Ngữ cảnh tối thiểu, không phải lời người dùng. Tên: $name. Asa Coin: ${context.coinBalance}. Trang phục: $outfit. Hôm nay: $today."
    }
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
