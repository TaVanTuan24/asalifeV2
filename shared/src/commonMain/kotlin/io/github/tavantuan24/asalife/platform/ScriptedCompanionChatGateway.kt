package io.github.tavantuan24.asalife.platform

import kotlin.time.Clock

class ScriptedCompanionChatGateway(
    private val ids: () -> String = { ChatIds.new() },
    private val clock: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) : CompanionChatGateway {
    override suspend fun reply(messages: List<ChatMessage>, context: CompanionContext): ChatResult {
        val userText = messages.lastOrNull { it.role == "user" }?.content.orEmpty()
        return ChatResult.Success(
            ChatMessage(
                id = ids(),
                role = "assistant",
                content = scriptedReply(userText, context),
                createdAtEpochMillis = clock(),
            ),
        )
    }
}

fun scriptedReply(userText: String, context: CompanionContext): String {
    // The name Asa was asked to use wins over the profile name, offline too.
    val remembered = context.memory?.firstOrNull { it.memory.kind == io.github.tavantuan24.asalife.domain.chat.ChatMemoryKind.CALL_USER }
    val name = remembered?.memory?.text ?: context.displayName.trim().ifEmpty { "bạn" }
    val coins = "Bạn đang có ${context.coinBalance} xu."
    val outfit = context.equippedAssetKey?.trim()?.takeIf { it.isNotEmpty() }?.let { " Trang phục hiện tại: $it." }.orEmpty()
    val today = context.todaySummary.trim().ifEmpty { "Hôm nay chưa có tóm tắt nhiệm vụ." }
    val normalized = userText.lowercase()
    val lead = when {
        normalized.contains("chào") || normalized.contains("hello") ->
            "Chào $name. Mình là Asa và mình đang trả lời ngoại tuyến."
        normalized.contains("xu") || normalized.contains("coin") ->
            "Mình không tự cộng xu."
        normalized.contains("nhiệm vụ") || normalized.contains("quest") ->
            "Mình không đánh dấu nhiệm vụ và không xác minh giúp bạn."
        else ->
            "Mình nghe rồi, $name. Đây là câu trả lời có sẵn trên máy."
    }
    return "$lead $coins$outfit $today"
}
