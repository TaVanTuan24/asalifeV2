package io.github.tavantuan24.asalife.domain.time

import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

fun interface TimeZoneProvider {
    fun current(): TimeZone
}

data class TimeSnapshot(
    val instant: Instant,
    val zone: TimeZone,
    val localDate: LocalDate,
)

class TimeEnvironment(
    val clock: Clock,
    val timeZoneProvider: TimeZoneProvider,
) {
    fun snapshot(): TimeSnapshot {
        val instant = clock.now()
        val zone = timeZoneProvider.current()
        return TimeSnapshot(
            instant = instant,
            zone = zone,
            localDate = instant.toLocalDateTime(zone).date,
        )
    }
}
