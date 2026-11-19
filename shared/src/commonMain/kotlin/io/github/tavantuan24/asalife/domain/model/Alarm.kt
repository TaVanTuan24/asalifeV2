package io.github.tavantuan24.asalife.domain.model

import io.github.tavantuan24.asalife.domain.alarm.AlarmLimits
import io.github.tavantuan24.asalife.platform.AlarmRule
import kotlin.time.Instant

data class Alarm(
    val id: String,
    val userId: String,
    val label: String,
    val hour: Int,
    val minute: Int,
    val weekdays: Int,
    val enabled: Boolean,
    val speechAssetKey: String,
    val createdAt: Instant,
    val createdOrEditedAt: Instant,
    val scheduledTriggerAt: Instant?,
    /** Stop needs three taps on Asa; the ringing notice has no stop action. */
    val dismissChallenge: Boolean = false,
) {
    fun toRule(): AlarmRule = AlarmRule(
        id = id,
        hour = hour,
        minute = minute,
        weekdays = weekdays,
        enabled = enabled,
        speechAssetKey = speechAssetKey,
    )
}

data class AlarmDraft(
    val id: String? = null,
    val label: String = AlarmLimits.DEFAULT_LABEL,
    val hour: Int = 7,
    val minute: Int = 0,
    val weekdays: Int = 0,
    val enabled: Boolean = true,
    val dismissChallenge: Boolean = false,
)

sealed interface SaveAlarmResult {
    data class Saved(val alarm: Alarm) : SaveAlarmResult

    data object LimitReached : SaveAlarmResult

    data object Invalid : SaveAlarmResult

    data object MissingProfile : SaveAlarmResult
}
