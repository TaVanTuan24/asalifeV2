package io.github.tavantuan24.asalife.data.repository

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.domain.model.CompleteQuestResult
import io.github.tavantuan24.asalife.domain.usecase.DailyQuestPolicy
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toInstant
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class DailyQuestBoundaryTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() {
        fixture.close()
    }

    @Test
    fun midnightInEachZone_oldAttemptIsRejectedNewDateCanClaim() = runBlocking {
        data class Boundary(val zone: String, val midnightUtc: String, val previousDate: String, val nextDate: String)
        val cases = listOf(
            Boundary("UTC", "2026-11-04T00:00:00Z", "2026-11-03", "2026-11-04"),
            Boundary("Asia/Saigon", "2026-11-03T17:00:00Z", "2026-11-03", "2026-11-04"),
            Boundary("America/Los_Angeles", "2026-11-04T08:00:00Z", "2026-11-03", "2026-11-04"),
        )
        cases.forEach { boundary ->
            fixture.resetFile()
            fixture.zoneId = boundary.zone
            val midnight = Instant.parse(boundary.midnightUtc)
            fixture.epochMillis = midnight.toEpochMilliseconds() - 1_000L
            val (database, userId) = fixture.seededDatabase()
            val before = fixture.claim(database, userId, "wake")
            assertTrue(before is CompleteQuestResult.Awarded, boundary.zone)
            assertEquals(boundary.previousDate, fixture.time.snapshot().localDate.toString())
            val oldAttempt = fixture.attempt(database, userId, "wake", LocalDate.parse(boundary.previousDate))
            fixture.epochMillis = midnight.toEpochMilliseconds()
            val stale = fixture.quests(database).complete(userId, "wake", oldAttempt.attempt.localDate, oldAttempt.attempt.id)
            assertTrue(stale is CompleteQuestResult.DayChanged, boundary.zone)
            val fresh = fixture.claim(database, userId, "wake")
            assertTrue(fresh is CompleteQuestResult.Awarded, boundary.zone)
            assertEquals(boundary.nextDate, fixture.time.snapshot().localDate.toString())
            assertEquals(2, database.rewardCount(userId))
            assertEquals(110L, database.walletDao().balance(userId))
        }
    }

    @Test
    fun dstSpringAndFall_doNotResetWithinSameLocalDate() = runBlocking {
        fixture.zoneId = "America/Los_Angeles"
        fixture.epochMillis = Instant.parse("2026-03-08T09:59:59Z").toEpochMilliseconds()
        val (database, userId) = fixture.seededDatabase()
        val first = fixture.claim(database, userId, "wake")
        assertTrue(first is CompleteQuestResult.Awarded)
        assertEquals(LocalDate.parse("2026-03-08"), fixture.time.snapshot().localDate)
        fixture.epochMillis = Instant.parse("2026-03-08T10:00:00Z").toEpochMilliseconds()
        val sameMorning = fixture.claim(database, userId, "wake")
        assertTrue(sameMorning is CompleteQuestResult.AlreadyClaimed)
        fixture.epochMillis = Instant.parse("2026-11-01T08:30:00Z").toEpochMilliseconds()
        val fallFirst = fixture.claim(database, userId, "wake")
        assertTrue(fallFirst is CompleteQuestResult.Awarded)
        fixture.epochMillis = Instant.parse("2026-11-01T09:30:00Z").toEpochMilliseconds()
        val repeatedHour = fixture.claim(database, userId, "wake")
        assertTrue(repeatedHour is CompleteQuestResult.AlreadyClaimed)
        val nextMidnight = LocalDate.parse("2026-11-02").atStartOfDayIn(TimeZone.of("America/Los_Angeles"))
        fixture.epochMillis = nextMidnight.toEpochMilliseconds()
        val nextDay = fixture.claim(database, userId, "wake")
        assertTrue(nextDay is CompleteQuestResult.Awarded)
        assertEquals(3, database.rewardCount(userId))
    }

    @Test
    fun zoneRevisitAndClockRollback_doNotPayClaimedDateAgain() = runBlocking {
        fixture.zoneId = "UTC"
        fixture.epochMillis = Instant.parse("2026-11-03T18:00:00Z").toEpochMilliseconds()
        val (database, userId) = fixture.seededDatabase()
        val utcClaim = fixture.claim(database, userId, "wake")
        assertTrue(utcClaim is CompleteQuestResult.Awarded)
        val november3 = fixture.attempt(database, userId, "wake", LocalDate.parse("2026-11-03"))
        fixture.zoneId = "Asia/Saigon"
        val saigonClaim = fixture.claim(database, userId, "wake")
        assertTrue(saigonClaim is CompleteQuestResult.Awarded)
        assertEquals(LocalDate.parse("2026-11-04"), fixture.time.snapshot().localDate)
        val november4 = fixture.attempt(database, userId, "wake", LocalDate.parse("2026-11-04"))
        fixture.zoneId = "UTC"
        val back = fixture.quests(database).complete(userId, "wake", november3.attempt.localDate, november3.attempt.id)
        assertTrue(back is CompleteQuestResult.AlreadyClaimed)
        fixture.zoneId = "Asia/Saigon"
        val again = fixture.quests(database).complete(userId, "wake", november4.attempt.localDate, november4.attempt.id)
        assertTrue(again is CompleteQuestResult.AlreadyClaimed)
        fixture.epochMillis = Instant.parse("2026-11-03T12:00:00Z").toEpochMilliseconds()
        fixture.zoneId = "UTC"
        val rolled = fixture.quests(database).complete(userId, "wake", november3.attempt.localDate, november3.attempt.id)
        assertTrue(rolled is CompleteQuestResult.AlreadyClaimed)
        database.close()
        val reopened = fixture.open()
        val key = DailyQuestPolicy.rewardKey(userId, "wake", LocalDate.parse("2026-11-03"), 1)
        val replay = fixture.quests(reopened).complete(userId, "wake", november3.attempt.localDate, november3.attempt.id)
        assertTrue(replay is CompleteQuestResult.AlreadyClaimed)
        assertEquals(1, reopened.walletDao().history(userId).count { it.idempotencyKey == key })
        assertEquals(2, reopened.rewardCount(userId))
    }

    @Test
    fun waitingWriterAcrossMidnight_usesSnapshotAfterLock() = runBlocking {
        fixture.zoneId = "Asia/Saigon"
        val midnight = Instant.parse("2026-11-03T17:00:00Z")
        fixture.epochMillis = midnight.toEpochMilliseconds() - 60_000L
        val holder = fixture.open()
        val worker = fixture.open()
        val userId = fixture.repository(worker).initialize().id
        val snapshot = fixture.prepare(worker, userId)
        val quest = fixture.attempt(worker, userId, "wake", snapshot.localDate)
        val release = CompletableDeferred<Unit>()
        val held = CompletableDeferred<Unit>()
        val holderJob = async(Dispatchers.IO) {
            holder.useWriterConnection { connection ->
                connection.immediateTransaction {
                    held.complete(Unit)
                    release.await()
                }
            }
        }
        held.await()
        val resultJob = async(Dispatchers.IO) {
            fixture.quests(worker).complete(userId, "wake", quest.attempt.localDate, quest.attempt.id)
        }
        delay(300)
        fixture.epochMillis = midnight.toEpochMilliseconds()
        release.complete(Unit)
        val result = resultJob.await()
        holderJob.await()
        assertTrue(result is CompleteQuestResult.DayChanged)
        assertEquals(0, worker.rewardCount(userId))
        assertEquals(50L, worker.walletDao().balance(userId))
    }
}

private fun utc(year: Int, month: Int, day: Int, hour: Int, minute: Int): Instant =
    LocalDateTime(year, month, day, hour, minute).toInstant(TimeZone.UTC)
