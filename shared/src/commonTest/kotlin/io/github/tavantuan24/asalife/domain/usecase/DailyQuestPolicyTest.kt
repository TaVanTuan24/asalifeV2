package io.github.tavantuan24.asalife.domain.usecase

import io.github.tavantuan24.asalife.domain.model.DailyQuest
import io.github.tavantuan24.asalife.domain.model.QuestAttempt
import io.github.tavantuan24.asalife.domain.model.QuestStatus
import io.github.tavantuan24.asalife.domain.time.TimeSnapshot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

class DailyQuestPolicyTest {
    @Test
    fun seededQuests_havePrdRewardsAndOneClaimPerDay() {
        val quests = DailyQuestPolicy.seededQuests
        assertEquals(listOf("wake", "start_day", "personal_goal", "focus"), quests.map { it.id })
        assertEquals(listOf(30L, 20L, 50L, 40L), quests.map { it.rewardAmount })
        assertEquals(listOf(1, 1, 1, 1), quests.map { it.dailyLimit })
        assertTrue(quests.all { it.enabled })
        assertEquals(140L, quests.sumOf { it.rewardAmount * it.dailyLimit })
        assertEquals(DailyQuestPolicy.DAILY_REWARD_BUDGET, 140L)
        assertEquals(DailyQuestPolicy.FUTURE_FIVE_QUEST_DAILY_BUDGET, 240L)
        assertEquals(240L, 30L + 20L + 40L * 3 + 50L + 20L)
    }

    @Test
    fun singleClaim_projectsAvailableCompletedAndDailyLimit() {
        val definition = DailyQuestPolicy.seededQuests.first { it.id == "wake" }
        val available = DailyQuest(
            definition = definition,
            attempt = QuestAttempt("a", "wake", LocalDate.parse("2026-11-03"), 1, QuestStatus.AVAILABLE),
            claimedCount = 0,
            earnedAmount = 0L,
        )
        assertFalse(available.completedToday)
        assertFalse(available.limitReached)
        assertTrue(available.canComplete)
        val claimed = available.copy(
            attempt = available.attempt.copy(status = QuestStatus.CLAIMED),
            claimedCount = 1,
            earnedAmount = 30L,
        )
        assertTrue(claimed.completedToday)
        assertTrue(claimed.limitReached)
        assertFalse(claimed.canComplete)
    }

    @Test
    fun rewardKey_includesUserQuestDateAttemptButNotZone() {
        val date = LocalDate.parse("2026-11-03")
        val key = DailyQuestPolicy.rewardKey("user", "wake", date, 1)
        assertEquals("reward:user:wake:2026-11-03:1", key)
        assertEquals(key, DailyQuestPolicy.rewardKey("user", "wake", date, 1))
        assertNotEquals(key, DailyQuestPolicy.rewardKey("other", "wake", date, 1))
        assertNotEquals(key, DailyQuestPolicy.rewardKey("user", "start_day", date, 1))
        assertNotEquals(key, DailyQuestPolicy.rewardKey("user", "wake", date.plus(1, DateTimeUnit.DAY), 1))
        assertNotEquals(key, DailyQuestPolicy.rewardKey("user", "wake", date, 2))
        assertFalse(key.contains("Saigon") || key.contains("UTC") || key.contains("Los_Angeles"))
    }

    @Test
    fun nextMidnight_usesCalendarAcrossDstAndSaigon() {
        val la = TimeZone.of("America/Los_Angeles")
        val spring = DailyQuestPolicy.nextLocalMidnight(snapshot(utc(2026, 3, 8, 9, 59), la))
        assertEquals(LocalDate.parse("2026-03-09").atStartOfDayIn(la), spring)
        assertEquals(23.hours, LocalDate.parse("2026-03-09").atStartOfDayIn(la) - LocalDate.parse("2026-03-08").atStartOfDayIn(la))
        val fallStart = LocalDate.parse("2026-11-01").atStartOfDayIn(la)
        val fallEnd = LocalDate.parse("2026-11-02").atStartOfDayIn(la)
        assertEquals(25.hours, fallEnd - fallStart)
        val saigon = TimeZone.of("Asia/Saigon")
        val midnight = DailyQuestPolicy.nextLocalMidnight(snapshot(Instant.parse("2026-11-03T16:00:00Z"), saigon))
        assertEquals(Instant.parse("2026-11-03T17:00:00Z"), midnight)
    }

    @Test
    fun calendarBoundaries_handleMonthYearAndLeapDay() {
        assertEquals(LocalDate.parse("2026-02-01"), LocalDate.parse("2026-01-31").plus(1, DateTimeUnit.DAY))
        assertEquals(LocalDate.parse("2026-01-01"), LocalDate.parse("2025-12-31").plus(1, DateTimeUnit.DAY))
        assertEquals(LocalDate.parse("2024-03-01"), LocalDate.parse("2024-02-29").plus(1, DateTimeUnit.DAY))
        assertEquals(LocalDate.parse("2025-03-01"), LocalDate.parse("2025-02-28").plus(1, DateTimeUnit.DAY))
        val utc = TimeZone.UTC
        val leapMidnight = DailyQuestPolicy.nextLocalMidnight(snapshot(utc(2024, 2, 29, 12, 0), utc))
        assertEquals(Instant.parse("2024-03-01T00:00:00Z"), leapMidnight)
    }

    private fun snapshot(instant: Instant, zone: TimeZone) = TimeSnapshot(
        instant = instant,
        zone = zone,
        localDate = instant.toLocalDateTime(zone).date,
    )

    private fun utc(year: Int, month: Int, day: Int, hour: Int, minute: Int): Instant =
        LocalDateTime(year, month, day, hour, minute).toInstant(TimeZone.UTC)
}
