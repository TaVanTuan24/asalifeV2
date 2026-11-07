package io.github.tavantuan24.asalife.domain.time

import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.offsetAt

fun TimeSnapshot.toOffsetDateTime(): String {
    val local = instant.toLocalDateTime(zone)
    val total = zone.offsetAt(instant).totalSeconds
    val sign = if (total < 0) "-" else "+"
    val abs = if (total < 0) -total else total
    val hours = (abs / 3600).toString().padStart(2, '0')
    val minutes = ((abs % 3600) / 60).toString().padStart(2, '0')
    val date = local.date
    val time = local.time
    return buildString {
        append(date.year.toString().padStart(4, '0'))
        append('-')
        append(date.monthNumber.toString().padStart(2, '0'))
        append('-')
        append(date.dayOfMonth.toString().padStart(2, '0'))
        append('T')
        append(time.hour.toString().padStart(2, '0'))
        append(':')
        append(time.minute.toString().padStart(2, '0'))
        append(':')
        append(time.second.toString().padStart(2, '0'))
        append(sign)
        append(hours)
        append(':')
        append(minutes)
    }
}
