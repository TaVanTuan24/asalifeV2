package io.github.tavantuan24.asalife.domain.time

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

class TimeEnvironmentTest {
    @Test
    fun snapshot_mapsInstantToEachLocalCalendarDate() {
        val evening = utc(2024, 6, 1, 18, 30)
        assertEquals(LocalDate(2024, 6, 1), date(evening, "UTC"))
        assertEquals(LocalDate(2024, 6, 2), date(evening, "Asia/Saigon"))
        assertEquals(LocalDate(2024, 6, 1), date(evening, "America/Los_Angeles"))

        val early = utc(2024, 6, 1, 6, 30)
        assertEquals(LocalDate(2024, 6, 1), date(early, "UTC"))
        assertEquals(LocalDate(2024, 6, 1), date(early, "Asia/Saigon"))
        assertEquals(LocalDate(2024, 5, 31), date(early, "America/Los_Angeles"))
    }

    @Test
    fun snapshot_usesNewZoneAfterProviderChanges() {
        val instant = utc(2024, 6, 1, 18, 30)
        val clock = FixedClock(instant)
        val zones = MutableZone(TimeZone.UTC)
        val environment = TimeEnvironment(clock, zones)
        assertEquals(LocalDate(2024, 6, 1), environment.snapshot().localDate)
        zones.zone = TimeZone.of("Asia/Saigon")
        val changed = environment.snapshot()
        assertEquals(instant, changed.instant)
        assertEquals(LocalDate(2024, 6, 2), changed.localDate)
        assertEquals(TimeZone.of("Asia/Saigon"), changed.zone)
    }

    @Test
    fun snapshot_handlesLeapDayAndYearBoundary() {
        val leap = utc(2024, 2, 29, 0, 30)
        assertEquals(LocalDate(2024, 2, 29), date(leap, "UTC"))
        assertEquals(LocalDate(2024, 2, 28), date(leap, "America/Los_Angeles"))
        val newYear = utc(2024, 1, 1, 0, 30)
        assertEquals(LocalDate(2024, 1, 1), date(newYear, "UTC"))
        assertEquals(LocalDate(2024, 1, 1), date(newYear, "Asia/Saigon"))
        assertEquals(LocalDate(2023, 12, 31), date(newYear, "America/Los_Angeles"))
    }

    @Test
    fun snapshot_handlesDstTransitionWithoutAdding24Hours() {
        val zone = TimeZone.of("America/Los_Angeles")
        val beforeSpring = utc(2024, 3, 10, 9, 30)
        val afterSpring = utc(2024, 3, 10, 10, 30)
        assertEquals(LocalDate(2024, 3, 10), date(beforeSpring, "America/Los_Angeles"))
        assertEquals(1, beforeSpring.toLocalDateTime(zone).hour)
        assertEquals(LocalDate(2024, 3, 10), date(afterSpring, "America/Los_Angeles"))
        assertEquals(3, afterSpring.toLocalDateTime(zone).hour)
        val dayBeforeSpring = utc(2024, 3, 9, 10, 30)
        val plusDay = Instant.fromEpochSeconds(dayBeforeSpring.epochSeconds + 24 * 60 * 60)
        assertEquals(LocalDate(2024, 3, 10), date(plusDay, "America/Los_Angeles"))
        assertEquals(3, plusDay.toLocalDateTime(zone).hour)

        val beforeFall = utc(2024, 11, 3, 8, 30)
        val afterFall = utc(2024, 11, 3, 9, 30)
        assertEquals(LocalDate(2024, 11, 3), date(beforeFall, "America/Los_Angeles"))
        assertEquals(LocalDate(2024, 11, 3), date(afterFall, "America/Los_Angeles"))
        assertEquals(1, beforeFall.toLocalDateTime(zone).hour)
        assertEquals(1, afterFall.toLocalDateTime(zone).hour)
    }

    @Test
    fun snapshot_readsClockAndZoneExactlyOnce() {
        val instant = utc(2024, 6, 1, 12, 0)
        val clock = FixedClock(instant)
        val zones = MutableZone(TimeZone.of("Asia/Saigon"))
        val snapshot = TimeEnvironment(clock, zones).snapshot()
        assertEquals(1, clock.reads)
        assertEquals(1, zones.reads)
        assertEquals(instant, snapshot.instant)
        assertEquals(TimeZone.of("Asia/Saigon"), snapshot.zone)
        assertEquals(LocalDate(2024, 6, 1), snapshot.localDate)
    }

    private fun date(instant: Instant, zoneId: String): LocalDate {
        val environment = TimeEnvironment(FixedClock(instant), MutableZone(TimeZone.of(zoneId)))
        return environment.snapshot().localDate
    }

    private fun utc(year: Int, month: Int, day: Int, hour: Int, minute: Int): Instant =
        LocalDateTime(year, month, day, hour, minute).toInstant(TimeZone.UTC)

    private class FixedClock(private val instant: Instant) : Clock {
        var reads: Int = 0
        override fun now(): Instant {
            reads += 1
            return instant
        }
    }

    private class MutableZone(var zone: TimeZone) : TimeZoneProvider {
        var reads: Int = 0
        override fun current(): TimeZone {
            reads += 1
            return zone
        }
    }
}
