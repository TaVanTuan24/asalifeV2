package io.github.tavantuan24.asalife.data.remote

import io.github.tavantuan24.asalife.platform.ChatMessage
import io.github.tavantuan24.asalife.platform.CompanionContext
import kotlinx.serialization.Serializable

@Serializable
data class CompanionContextDto(
    val displayName: String,
    val coinBalance: Long,
    val equippedAssetKey: String? = null,
    val todaySummary: String,
)

@Serializable
data class ChatRequestDto(
    val installId: String,
    val message: String,
    val context: CompanionContextDto,
)

@Serializable
data class ChatReplyDto(
    val id: String,
    val role: String,
    val content: String,
    val createdAtEpochMillis: Long,
)

@Serializable
data class DeleteHistoryRequestDto(
    val installId: String,
)

fun CompanionContext.toDto(): CompanionContextDto = CompanionContextDto(
    displayName = displayName,
    coinBalance = coinBalance,
    equippedAssetKey = equippedAssetKey,
    todaySummary = todaySummary,
)

fun CompanionContext.toChatRequest(installId: String, message: String): ChatRequestDto = ChatRequestDto(
    installId = installId,
    message = message,
    context = toDto(),
)

fun ChatReplyDto.toChatMessageOrNull(): ChatMessage? {
    if (id.isBlank() || content.isBlank() || role != "assistant") return null
    return ChatMessage(
        id = id,
        role = role,
        content = content,
        createdAtEpochMillis = createdAtEpochMillis,
    )
}
