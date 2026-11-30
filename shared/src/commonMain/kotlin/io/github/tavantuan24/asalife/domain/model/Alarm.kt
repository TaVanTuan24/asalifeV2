package io.github.tavantuan24.asalife.domain.model

import io.github.tavantuan24.asalife.domain.alarm.AlarmLimits
import io.github.tavantuan24.asalife.platform.AlarmRule
import kotlin.time.Instant

data class AsaWakeUp(val enabled: Boolean = false, val weatherCity: String = "") {
    companion object {
        const val MAX_CITY_LENGTH = 80
    }
}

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
    val asaWakeUp: AsaWakeUp = AsaWakeUp(),
) {
    fun toRule(): AlarmRule = AlarmRule(
        id = id,
        hour = hour,
        minute = minute,
        weekdays = weekdays,
        enabled = enabled,
        speechAssetKey = speechAssetKey,
        asaWakeUp = asaWakeUp.enabled,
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
    val asaWakeUp: AsaWakeUp = AsaWakeUp(),
)

sealed interface SaveAlarmResult {
    data class Saved(val alarm: Alarm) : SaveAlarmResult

    data object LimitReached : SaveAlarmResult

    data object Invalid : SaveAlarmResult

    data object MissingProfile : SaveAlarmResult
}
