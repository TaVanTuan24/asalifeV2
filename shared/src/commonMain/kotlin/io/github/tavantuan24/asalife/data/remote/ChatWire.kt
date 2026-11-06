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
    val gender: String? = null,
    val ageYears: Int? = null,
    val occupation: String? = null,
    val workSchedule: String? = null,
    val localTimeIso: String? = null,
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
    gender = gender?.trim()?.ifEmpty { null },
    ageYears = ageYears,
    occupation = occupation?.trim()?.ifEmpty { null },
    workSchedule = workSchedule?.trim()?.ifEmpty { null },
    localTimeIso = localTimeIso?.trim()?.ifEmpty { null },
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
