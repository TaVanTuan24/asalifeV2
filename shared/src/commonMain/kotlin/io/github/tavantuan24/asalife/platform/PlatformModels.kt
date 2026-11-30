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
)

sealed interface ChatResult {
    data class Unsupported(val reason: UnsupportedReason) : ChatResult

    data class Success(val message: ChatMessage) : ChatResult

    data class OfflineFallback(val message: ChatMessage) : ChatResult

    data class Failure(val detail: String) : ChatResult
}
