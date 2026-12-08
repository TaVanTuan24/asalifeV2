package io.github.tavantuan24.asalife.platform

enum class UnsupportedReason {
    PLATFORM_UNSUPPORTED,
    NOT_IN_SPRINT,
}

data class AlarmRule(
    val id: String,
    val hour: Int,
    val minute: Int,
    val weekdays: Int,
    val enabled: Boolean,
    val speechAssetKey: String,
    val asaWakeUp: Boolean = false,
)

sealed interface ScheduleResult {
    data class Unsupported(val reason: UnsupportedReason) : ScheduleResult

    data object MissingConsent : ScheduleResult

    data class Success(
        val alarmId: String,
        val capability: AlarmCapability,
        val triggerAtEpochMillis: Long?,
    ) : ScheduleResult

    data class Failure(val detail: String) : ScheduleResult
}

sealed interface AlarmCapability {
    data class Unavailable(val reason: UnsupportedReason) : AlarmCapability

    data object Exact : AlarmCapability

    data object Inexact : AlarmCapability
}

sealed interface OverlayResult {
    data class Unsupported(val reason: UnsupportedReason) : OverlayResult

    data object MissingConsent : OverlayResult

    data object Success : OverlayResult

    data class Failure(val detail: String) : OverlayResult
}

sealed interface SpeechResult {
    data class Unsupported(val reason: UnsupportedReason) : SpeechResult

    data object Success : SpeechResult

    data class Failure(val detail: String) : SpeechResult
}

data class ChatMessage(
    val id: String,
    val role: String,
    val content: String,
    val createdAtEpochMillis: Long,
    /** A change Asa offers with this reply. Kept in memory only: history stores the text. */
    val action: io.github.tavantuan24.asalife.domain.chat.ChatAction? = null,
    /** Memory changes Asa made with this reply; in memory only, applied once after the line is saved. */
    val memory: List<io.github.tavantuan24.asalife.domain.chat.ChatMemoryOp> = emptyList(),
    /** The server's emotion tag, in memory only; null when it sent none Asa knows. */
    val emotion: io.github.tavantuan24.asalife.domain.chat.ChatEmotion? = null,
)

data class CompanionContext(
    val displayName: String,
    val coinBalance: Long,
    val equippedAssetKey: String?,
    val todaySummary: String,
    val gender: String? = null,
    val ageYears: Int? = null,
    val occupation: String? = null,
    val workSchedule: String? = null,
    val localTimeIso: String? = null,
    /** The user's alarms, for online chat only; null where the gateway cannot offer changes. */
    val alarms: List<io.github.tavantuan24.asalife.domain.chat.ChatAlarmRef>? = null,
    /** The weekly schedule blocks, same rule as [alarms]. */
    val schedule: List<io.github.tavantuan24.asalife.domain.chat.ChatScheduleRef>? = null,
    val personality: String? = null,
    val personalityCustom: String? = null,
    /** What Asa remembers; null where chat cannot save memories. Sent only with online chat. */
    val memory: List<io.github.tavantuan24.asalife.domain.chat.ChatMemoryRef>? = null,
    val summary: io.github.tavantuan24.asalife.domain.chat.ChatSummary? = null,
)

sealed interface ChatResult {
    data class Unsupported(val reason: UnsupportedReason) : ChatResult

    data class Success(val message: ChatMessage) : ChatResult

    data class OfflineFallback(val message: ChatMessage) : ChatResult

    data class Failure(val detail: String) : ChatResult
}
