package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.domain.model.CompleteQuestResult
import io.github.tavantuan24.asalife.domain.alarm.ClaimAlarmRewardResult
import io.github.tavantuan24.asalife.domain.model.AlarmDraft
import io.github.tavantuan24.asalife.domain.model.SaveAlarmResult
import io.github.tavantuan24.asalife.domain.model.PurchaseResult
import io.github.tavantuan24.asalife.domain.usecase.DailyQuestPolicy
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.minus
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class RewardIdempotencyTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() {
        fixture.close()
    }

    @Test
    fun tenSequentialAndConcurrentCalls_payOneRewardPerQuestAndDate() = runBlocking {
        suspend fun scenario() {
            fixture.resetFile()
            val (database, userId) = fixture.seededDatabase()
            val snapshot = fixture.prepare(database, userId)
            val quest = fixture.attempt(database, userId, "wake", snapshot.localDate)
            val sequential = (1..10).map {
                fixture.quests(database).complete(userId, "wake", snapshot.localDate, quest.attempt.id)
            }
            assertEquals(1, sequential.count { it is CompleteQuestResult.Awarded })
            assertEquals(9, sequential.count { it is CompleteQuestResult.AlreadyClaimed })
            assertEquals(80L, database.walletDao().balance(userId))
            assertEquals(1, database.rewardCount(userId))
            database.close()
            fixture.resetFile()
            val (raced, racedUser) = fixture.seededDatabase()
            val racedSnapshot = fixture.prepare(raced, racedUser)
            val racedQuest = fixture.attempt(raced, racedUser, "wake", racedSnapshot.localDate)
            val ready = CompletableDeferred<Unit>()
            val started = AtomicInteger()
            val results = (1..10).map {
                async(Dispatchers.IO) {
                    started.incrementAndGet()
                    ready.await()
                    fixture.quests(raced).complete(racedUser, "wake", racedSnapshot.localDate, racedQuest.attempt.id)
                }
            }
            while (started.get() < 10) yield()
            ready.complete(Unit)
            val racedResults = results.awaitAll()
            assertEquals(1, racedResults.count { it is CompleteQuestResult.Awarded })
            assertEquals(9, racedResults.count { it is CompleteQuestResult.AlreadyClaimed })
            assertEquals(80L, raced.walletDao().balance(racedUser))
            assertEquals(1, raced.rewardCount(racedUser))
            val key = DailyQuestPolicy.rewardKey(racedUser, "wake", racedSnapshot.localDate, 1)
            assertEquals(1, raced.walletDao().history(racedUser).count { it.idempotencyKey == key })
        }
        scenario()
    }

    @Test
    fun differentConnections_racingSameClaim_payOnce() = runBlocking {
        val (first, userId) = fixture.seededDatabase()
        val snapshot = fixture.prepare(first, userId)
        val quest = fixture.attempt(first, userId, "wake", snapshot.localDate)
        val second = fixture.open()
        val ready = CompletableDeferred<Unit>()
        val started = AtomicInteger()
        val results = listOf(first, second, first, second).map { database ->
            async(Dispatchers.IO) {
                started.incrementAndGet()
                ready.await()
                fixture.quests(database).complete(userId, "wake", snapshot.localDate, quest.attempt.id)
            }
        }
        while (started.get() < 4) yield()
        ready.complete(Unit)
        val finished = results.awaitAll()
        assertEquals(1, finished.count { it is CompleteQuestResult.Awarded })
        assertTrue(finished.all { it is CompleteQuestResult.Awarded || it is CompleteQuestResult.AlreadyClaimed })
        assertEquals(80L, second.walletDao().balance(userId))
        assertEquals(1, second.rewardCount(userId))
    }

    @OptIn(ExperimentalUuidApi::class)
    @Test
    fun allThreeQuests_stopAtHundredDailyAndGiftIsSeparate() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        val wake = fixture.claim(database, userId, "wake")
        val start = fixture.claim(database, userId, "start_day")
        val goal = fixture.claim(database, userId, "personal_goal")
        assertTrue(wake is CompleteQuestResult.Awarded && wake.amount == 30L)
        assertTrue(start is CompleteQuestResult.Awarded && start.amount == 20L)
        assertTrue(goal is CompleteQuestResult.Awarded && goal.amount == 50L)
        assertEquals(150L, database.walletDao().balance(userId))
        assertEquals(100L, database.walletDao().history(userId).filter { it.type == "REWARD" }.sumOf { it.amountSigned })
        val bought = fixture.shop(database).purchase(userId, "accessory_beret", Uuid.random().toString())
        assertTrue(bought is PurchaseResult.Purchased)
        assertEquals(70L, database.walletDao().balance(userId))
        val date = fixture.time.snapshot().localDate
        listOf("wake", "start_day", "personal_goal").forEach { questId ->
            val quest = fixture.attempt(database, userId, questId, date)
            val again = fixture.quests(database).complete(userId, questId, date, quest.attempt.id)
            assertTrue(again is CompleteQuestResult.AlreadyClaimed)
        }
        assertEquals(70L, database.walletDao().balance(userId))
        assertEquals(3, database.rewardCount(userId))
        assertEquals(1, database.walletDao().history(userId).count { it.type == "GIFT" })
    }

    @Test
    fun rewardInsertOrProgressFailure_rollsBackAndRetryPaysOnce() = runBlocking {
        suspend fun phase(trigger: String, drop: String) {
            fixture.resetFile()
            val (database, userId) = fixture.seededDatabase()
            val snapshot = fixture.prepare(database, userId)
            val quest = fixture.attempt(database, userId, "wake", snapshot.localDate)
            database.exec(trigger)
            val before = database.walletDao().history(userId)
            try {
                fixture.quests(database).complete(userId, "wake", snapshot.localDate, quest.attempt.id)
                fail("write should abort")
            } catch (expected: Exception) {
                val detail = generateSequence(expected as Throwable?) { it.cause }.joinToString(" | ") { it.message.orEmpty() }
                assertTrue(detail.contains("blocked"), detail)
            }
            assertEquals(before, database.walletDao().history(userId))
            assertEquals("AVAILABLE", database.questDao().findAttempt(quest.attempt.id)?.status)
            database.exec(drop)
            val awarded = fixture.quests(database).complete(userId, "wake", snapshot.localDate, quest.attempt.id)
            assertTrue(awarded is CompleteQuestResult.Awarded)
            val replay = fixture.quests(database).complete(userId, "wake", snapshot.localDate, quest.attempt.id)
            assertTrue(replay is CompleteQuestResult.AlreadyClaimed)
            assertEquals(80L, database.walletDao().balance(userId))
            assertEquals(1, database.rewardCount(userId))
        }
        phase(
            """
            CREATE TRIGGER abort_reward BEFORE INSERT ON wallet_transactions
            WHEN NEW.type = 'REWARD'
            BEGIN
                SELECT RAISE(ABORT, 'reward blocked');
            END
            """.trimIndent(),
            "DROP TRIGGER abort_reward",
        )
        phase(
            """
            CREATE TRIGGER abort_claim BEFORE UPDATE ON quest_progress
            BEGIN
                SELECT RAISE(ABORT, 'claim blocked');
            END
            """.trimIndent(),
            "DROP TRIGGER abort_claim",
        )
    }

    @Test
    fun eitherSurfaceOrAlarmWake_paysOnceAcrossReopen() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        val awarded = fixture.claim(database, userId, "wake")
        assertTrue(awarded is CompleteQuestResult.Awarded)
        database.close()
        val reopened = fixture.open()
        val again = fixture.claim(reopened, userId, "wake")
        assertTrue(again is CompleteQuestResult.AlreadyClaimed)
        val alarms = RoomAlarmRepository(reopened, fixture.time)
        val saved = alarms.upsert(AlarmDraft(hour = 8, minute = 0)) as SaveAlarmResult.Saved
        val now = Instant.fromEpochMilliseconds(fixture.epochMillis)
        val session = alarms.beginRinging(saved.alarm.id, Instant.fromEpochMilliseconds(fixture.epochMillis + 3_600_000), now, true)
            ?: error("session was not created")
        val dismissed = alarms.dismissAndClaim(session.sessionId)
        assertTrue(dismissed is ClaimAlarmRewardResult.AlreadyClaimed)
        assertEquals(1, reopened.rewardCount(userId))
        assertEquals(80L, reopened.walletDao().balance(userId))
    }

    @Test
    fun invalidOrDisabledQuestAndStaleAttempt_awardNothing() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        val snapshot = fixture.prepare(database, userId)
        val quest = fixture.attempt(database, userId, "wake", snapshot.localDate)
        val before = database.walletDao().history(userId)
        assertTrue(
            fixture.quests(database).complete("missing-user", "wake", snapshot.localDate, quest.attempt.id)
                is CompleteQuestResult.InvalidAttempt,
        )
        assertTrue(
            fixture.quests(database).complete(userId, "missing-quest", snapshot.localDate, quest.attempt.id)
                is CompleteQuestResult.InvalidAttempt ||
                fixture.quests(database).complete(userId, "missing-quest", snapshot.localDate, quest.attempt.id)
                    is CompleteQuestResult.InvalidQuest,
        )
        val stale = snapshot.localDate.minus(1, DateTimeUnit.DAY)
        assertTrue(
            fixture.quests(database).complete(userId, "wake", stale, quest.attempt.id) is CompleteQuestResult.DayChanged,
        )
        assertTrue(
            fixture.quests(database).complete(userId, "wake", snapshot.localDate, "not-an-attempt")
                is CompleteQuestResult.InvalidAttempt,
        )
        database.exec("UPDATE quest_definitions SET enabled = 0 WHERE id = 'start_day'")
        val start = fixture.attempt(database, userId, "start_day", snapshot.localDate)
        assertTrue(
            fixture.quests(database).complete(userId, "start_day", snapshot.localDate, start.attempt.id)
                is CompleteQuestResult.InvalidQuest,
        )
        database.exec("UPDATE quest_definitions SET enabled = 1, rewardAmount = 0 WHERE id = 'start_day'")
        assertTrue(
            fixture.quests(database).complete(userId, "start_day", snapshot.localDate, start.attempt.id)
                is CompleteQuestResult.InvalidQuest,
        )
        database.exec("UPDATE quest_definitions SET rewardAmount = -5 WHERE id = 'start_day'")
        assertTrue(
            fixture.quests(database).complete(userId, "start_day", snapshot.localDate, start.attempt.id)
                is CompleteQuestResult.InvalidQuest,
        )
        database.exec("UPDATE quest_definitions SET rewardAmount = ${Long.MAX_VALUE} WHERE id = 'start_day'")
        try {
            fixture.quests(database).complete(userId, "start_day", snapshot.localDate, start.attempt.id)
            fail("overflow should not award")
        } catch (expected: Exception) {
            if (expected is kotlinx.coroutines.CancellationException) throw expected
        }
        assertEquals(before, database.walletDao().history(userId))
        assertEquals(50L, database.walletDao().balance(userId))
    }
}
