package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.domain.model.DayStreak
import kotlin.test.assertEquals
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class WeekReviewTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun week_countsClaimedTasksPerLocalDay_withZerosAndNothingOlder() = runBlocking {
        fixture.zoneId = "Asia/Saigon"
        val day = 24L * 60L * 60L * 1000L
        val noon = Instant.parse("2026-11-17T05:00:00Z").toEpochMilliseconds()
        fixture.epochMillis = noon - 8 * day
        val (database, userId) = fixture.seededDatabase()
        fixture.claim(database, userId, "wake") // 2026-11-09: outside the window.
        fixture.epochMillis = noon - 2 * day
        fixture.claim(database, userId, "wake")
        fixture.claim(database, userId, "start_day")
        fixture.epochMillis = noon
        fixture.claim(database, userId, "personal_goal")
        val week = fixture.quests(database).observeWeek(userId, LocalDate.parse("2026-11-17")).first()
        assertEquals((11..17).map { LocalDate.parse("2026-11-$it") }, week.map { it.date })
        assertEquals(listOf(0, 0, 0, 0, 2, 0, 1), week.map { it.done })
        database.close()
    }

    @Test
    fun streak_readsEveryClaimedDay_notOnlyTheWeek() = runBlocking {
        fixture.zoneId = "Asia/Saigon"
        val day = 24L * 60L * 60L * 1000L
        val noon = Instant.parse("2026-11-17T05:00:00Z").toEpochMilliseconds()
        fixture.epochMillis = noon - 12 * day
        val (database, userId) = fixture.seededDatabase()
        // 2026-11-05..07: three days in a row, older than the 7-day window.
        for (back in 12 downTo 10) {
            fixture.epochMillis = noon - back * day
            fixture.claim(database, userId, "wake")
        }
        // 2026-11-15..16, then nothing yet today.
        for (back in 2 downTo 1) {
            fixture.epochMillis = noon - back * day
            fixture.claim(database, userId, "wake")
            fixture.claim(database, userId, "start_day")
        }
        val streak = fixture.quests(database).observeStreak(userId, LocalDate.parse("2026-11-17")).first()
        assertEquals(DayStreak(current = 2, best = 3), streak)
        database.close()
    }
}
