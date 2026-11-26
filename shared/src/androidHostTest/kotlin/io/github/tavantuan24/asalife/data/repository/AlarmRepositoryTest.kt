package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.domain.alarm.AlarmLimits
import io.github.tavantuan24.asalife.domain.model.AlarmDraft
import io.github.tavantuan24.asalife.domain.model.AsaWakeUp
import io.github.tavantuan24.asalife.domain.model.SaveAlarmResult
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AlarmRepositoryTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun eleventhAlarm_isRejectedByTheRepository_andRowsSurviveReopen() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        val repository = RoomAlarmRepository(database, fixture.time)
        repeat(AlarmLimits.MAX_ALARMS) { index ->
            val saved = repository.upsert(AlarmDraft(label = "A$index", hour = index, minute = 0))
            assertIs<SaveAlarmResult.Saved>(saved)
        }
        val rejected = repository.upsert(AlarmDraft(label = "extra", hour = 11, minute = 0))
        assertEquals(SaveAlarmResult.LimitReached, rejected)
        assertEquals(AlarmLimits.MAX_ALARMS, repository.count())
        val first = repository.list().first()
        repository.setEnabled(first.id, false)
        assertEquals(false, repository.find(first.id)?.enabled)
        database.close()
        val reopened = fixture.open()
        val again = RoomAlarmRepository(reopened, fixture.time)
        assertEquals(AlarmLimits.MAX_ALARMS, again.count())
        assertEquals(userId, again.list().first().userId)
        again.delete(again.list().first { !it.enabled }.id)
        assertIs<SaveAlarmResult.Saved>(again.upsert(AlarmDraft(label = "replacement", hour = 12, minute = 15)))
        assertEquals(AlarmLimits.MAX_ALARMS, again.count())
        assertTrue(again.list().any { it.label == "replacement" })
    }

    @Test
    fun suppliedCreateId_retriesSameAlarmAcrossReopen() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        val repository = RoomAlarmRepository(database, fixture.time)
        val first = repository.upsert(AlarmDraft(id = "stable-alarm", label = "Dậy", hour = 7, minute = 5))
        val saved = assertIs<SaveAlarmResult.Saved>(first)
        assertEquals("stable-alarm", saved.alarm.id)
        val createdAt = saved.alarm.createdAt
        val editedAt = saved.alarm.createdOrEditedAt
        repeat(3) {
            val again = assertIs<SaveAlarmResult.Saved>(
                repository.upsert(AlarmDraft(id = "stable-alarm", label = "Dậy", hour = 7, minute = 5, enabled = true)),
            )
            assertEquals("stable-alarm", again.alarm.id)
            assertEquals(createdAt, again.alarm.createdAt)
            assertEquals(editedAt, again.alarm.createdOrEditedAt)
        }
        assertEquals(1, repository.count())
        database.close()
        val reopened = fixture.open()
        val again = RoomAlarmRepository(reopened, fixture.time)
        fixture.epochMillis += 60_000
        val edited = assertIs<SaveAlarmResult.Saved>(
            again.upsert(AlarmDraft(id = "stable-alarm", label = "Dậy muộn", hour = 8, minute = 5)),
        )
        assertEquals("stable-alarm", edited.alarm.id)
        assertEquals(createdAt, edited.alarm.createdAt)
        assertTrue(edited.alarm.createdOrEditedAt > editedAt)
        assertEquals(userId, edited.alarm.userId)
        assertEquals(1, again.count())
        repeat(AlarmLimits.MAX_ALARMS - 1) { index ->
            assertIs<SaveAlarmResult.Saved>(again.upsert(AlarmDraft(label = "extra$index", hour = index, minute = 1)))
        }
        assertEquals(SaveAlarmResult.LimitReached, again.upsert(AlarmDraft(id = "eleventh", label = "nope", hour = 11, minute = 0)))
        assertEquals(AlarmLimits.MAX_ALARMS, again.count())
    }

    @Test
    fun asaWakeUp_isOptInPerAlarm_andSettingsSurviveReopen() = runBlocking {
        val (database, _) = fixture.seededDatabase()
        val repository = RoomAlarmRepository(database, fixture.time)
        val withVoice = AsaWakeUp(enabled = true, weatherCity = "Đà Nẵng")
        val wake = assertIs<SaveAlarmResult.Saved>(repository.upsert(AlarmDraft(asaWakeUp = withVoice))).alarm
        val ordinary = assertIs<SaveAlarmResult.Saved>(repository.upsert(AlarmDraft(hour = 8))).alarm
        repository.setEnabled(wake.id, false)
        repository.setEnabled(wake.id, true)
        database.close()

        val reopened = RoomAlarmRepository(fixture.open(), fixture.time)
        assertEquals(withVoice, reopened.find(wake.id)?.asaWakeUp)
        assertEquals(AsaWakeUp(), reopened.find(ordinary.id)?.asaWakeUp)
        reopened.upsert(AlarmDraft(id = wake.id, asaWakeUp = withVoice.copy(enabled = false)))
        assertEquals(withVoice.copy(enabled = false), reopened.find(wake.id)?.asaWakeUp)
    }

    @Test
    fun challengeFlag_isSaved_andSurvivesToggleAndEdit() = runBlocking {
        val (database, _) = fixture.seededDatabase()
        val repository = RoomAlarmRepository(database, fixture.time)
        val saved = assertIs<SaveAlarmResult.Saved>(repository.upsert(AlarmDraft(label = "Dậy", hour = 6, minute = 30, dismissChallenge = true))).alarm
        assertEquals(true, saved.dismissChallenge)
        repository.setEnabled(saved.id, false)
        repository.setEnabled(saved.id, true)
        assertEquals(true, repository.find(saved.id)?.dismissChallenge)
        repository.upsert(AlarmDraft(id = saved.id, label = "Dậy", hour = 6, minute = 30, dismissChallenge = false))
        assertEquals(false, repository.find(saved.id)?.dismissChallenge)
        assertEquals(false, assertIs<SaveAlarmResult.Saved>(repository.upsert(AlarmDraft(label = "Thuốc", hour = 8, minute = 0))).alarm.dismissChallenge)
    }
}
