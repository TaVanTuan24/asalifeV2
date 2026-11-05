package io.github.tavantuan24.asalife.alarm

object AlarmIntents {
    const val ACTION_FIRE = "io.github.tavantuan24.asalife.alarm.FIRE"
    const val ACTION_SNOOZE_FIRE = "io.github.tavantuan24.asalife.alarm.SNOOZE_FIRE"
    const val ACTION_SNOOZE = "io.github.tavantuan24.asalife.alarm.SNOOZE"
    const val ACTION_DISMISS = "io.github.tavantuan24.asalife.alarm.DISMISS"
    const val ACTION_TIMEOUT = "io.github.tavantuan24.asalife.alarm.TIMEOUT"
    const val EXTRA_ALARM_ID = "alarmId"
    const val EXTRA_SCHEDULED_AT = "scheduledAt"
    const val CHANNEL_ALARM = "alarm"
    const val CHANNEL_FALLBACK = "alarm_fallback"
    const val CHANNEL_MISSED = "alarm_missed"
    const val NOTIFICATION_ID = 4100
}
