package io.github.tavantuan24.asalife.data.remote

import io.github.tavantuan24.asalife.domain.chat.AsaPersonality
import io.github.tavantuan24.asalife.domain.chat.ChatAlarmRef
import io.github.tavantuan24.asalife.domain.chat.ChatScheduleRef
import io.github.tavantuan24.asalife.domain.chat.resolveChatAlarmAction
import io.github.tavantuan24.asalife.domain.chat.resolveChatScheduleAction
import io.github.tavantuan24.asalife.domain.schedule.formatMinute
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
    val alarms: List<ChatAlarmDto>? = null,
    val schedule: List<ChatScheduleDto>? = null,
    val personality: String? = null,
    val personalityCustom: String? = null,
)

/** A weekly schedule block by its short ref; the id never leaves the phone. */
@Serializable
data class ChatScheduleDto(
    val ref: String,
    val title: String,
    val category: String,
    val days: List<String>,
    val start: String,
    val end: String,
)

/** An alarm by its short ref; the id never leaves the phone. */
@Serializable
data class ChatAlarmDto(
    val ref: String,
    val label: String,
    val time: String,
    val days: List<String>,
    val enabled: Boolean,
)

@Serializable
data class ChatActionDto(
    val type: String,
    val ref: String? = null,
    val time: String? = null,
    val days: List<String>? = null,
    val label: String? = null,
    val enabled: Boolean? = null,
    val title: String? = null,
    val category: String? = null,
    val start: String? = null,
    val end: String? = null,
    val date: String? = null,
)

@Serializable
data class ChatReplyDto(
    val id: String,
    val role: String,
    val content: String,
    val createdAtEpochMillis: Long,
    val action: ChatActionDto? = null,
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
    personality = personality,
    personalityCustom = personalityCustom?.trim()?.take(AsaPersonality.CUSTOM_MAX),
    alarms = alarms?.map { alarm ->
        ChatAlarmDto(
            ref = alarm.ref,
            label = alarm.label,
            time = alarm.hour.toString().padStart(2, '0') + ":" + alarm.minute.toString().padStart(2, '0'),
            days = DAY_NAMES.filterIndexed { index, _ -> alarm.weekdays and (1 shl index) != 0 },
            enabled = alarm.enabled,
        )
    },
    schedule = schedule?.map { block ->
        ChatScheduleDto(
            ref = block.ref,
            title = block.interval.title,
            category = block.interval.category.name,
            days = DAY_NAMES.filterIndexed { index, _ -> block.interval.weekdaysMask and (1 shl index) != 0 },
            start = formatMinute(block.interval.startMinute),
            end = formatMinute(block.interval.endMinute),
        )
    },
)

private val DAY_NAMES = listOf("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY")

/** [alarms] and [schedule] are the refs sent with this turn; an action on anything else is dropped. */
fun ChatReplyDto.toChatMessageOrNull(
    alarms: List<ChatAlarmRef> = emptyList(),
    schedule: List<ChatScheduleRef> = emptyList(),
): ChatMessage? {
    if (id.isBlank() || content.isBlank() || role != "assistant") return null
    return ChatMessage(
        id = id,
        role = role,
        content = content,
        createdAtEpochMillis = createdAtEpochMillis,
        action = action?.let {
            if (it.type.startsWith("schedule.")) {
                resolveChatScheduleAction(it.type, it.ref, it.title, it.category, it.days, it.start, it.end, it.date, schedule)
            } else {
                resolveChatAlarmAction(it.type, it.ref, it.time, it.days, it.label, it.enabled, alarms)
            }
        },
    )
}
