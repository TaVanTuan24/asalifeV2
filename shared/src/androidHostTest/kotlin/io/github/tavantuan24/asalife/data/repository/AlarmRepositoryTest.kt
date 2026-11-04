package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.domain.alarm.AlarmLimits
import io.github.tavantuan24.asalife.domain.model.AlarmDraft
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
}
