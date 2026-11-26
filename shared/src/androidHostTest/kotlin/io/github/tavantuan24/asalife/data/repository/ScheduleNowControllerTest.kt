package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.domain.repository.MemoryScheduleRepository
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.ScheduleNowLine
import io.github.tavantuan24.asalife.feature.schedule.ScheduleNowController
import io.github.tavantuan24.asalife.platform.ScheduleNowNotifier
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.time.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class ScheduleNowControllerTest {
    private val fixture = FileDatabaseFixture()
    private val zone = TimeZone.of("Asia/Ho_Chi_Minh")
    private val schedule = MemoryScheduleRepository()
    private val calls = mutableListOf<Any?>()
    private val notifier = object : ScheduleNowNotifier {
        override fun post(line: ScheduleNowLine?, refreshAt: Instant) {
            calls += line to refreshAt
        }

        override fun stop() {
            calls += "stop"
        }
    }

    private fun at(hour: Int, minute: Int, day: Int = 26) = LocalDateTime(2026, 11, day, hour, minute).toInstant(zone)

    @Before
    fun setUp() {
        fixture.zoneId = "Asia/Ho_Chi_Minh"
        fixture.epochMillis = at(13, 20).toEpochMilliseconds()
    }

    @After
    fun tearDown() = fixture.close()

    private fun controller(database: AsaLifeDatabase, consent: io.github.tavantuan24.asalife.platform.NotificationConsent? = null) = ScheduleNowController(
        profiles = fixture.repository(database),
        settings = RoomSettingsRepository(database),
        schedule = schedule,
        time = fixture.time,
        notifier = notifier,
        consent = consent,
    )

    @Test
    fun off_stops() = runBlocking {
        val (database, _) = fixture.seededDatabase()
        val c = controller(database)
        assertFalse(c.observeEnabled().first())
        c.refresh()
        assertEquals(listOf<Any?>("stop"), calls)
    }

    @Test
    fun on_postsLineAndBoundary_offStopsAgain() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        schedule.save(userId, ScheduleInterval(id = "hoc", title = "Học", category = ScheduleCategory.STUDY, startMinute = 780, endMinute = 825, localDate = "2026-11-26"))
        val c = controller(database)
        c.setEnabled(true)
        assertTrue(c.observeEnabled().first())
        assertEquals(ScheduleNowLine(825, listOf("Học"), null, emptyList()) to at(13, 45), calls.last())
        c.setEnabled(false)
        assertEquals("stop", calls.last())
    }

    @Test
    fun on_nothingToday_postsNullUntilMidnight() = runBlocking {
        val (database, _) = fixture.seededDatabase()
        controller(database).setEnabled(true)
        assertEquals(null to at(0, 0, day = 27), calls.last())
    }

    // Berlin falls back on 2026-10-25: midnight + 14 h is 13:00 local, an hour before the block ends.
    @Test
    fun dstDay_refreshesAtTheLocalBoundary() = runBlocking {
        val berlin = TimeZone.of("Europe/Berlin")
        fixture.zoneId = "Europe/Berlin"
        fixture.epochMillis = LocalDateTime(2026, 10, 25, 13, 20).toInstant(berlin).toEpochMilliseconds()
        val (database, userId) = fixture.seededDatabase()
        schedule.save(userId, ScheduleInterval(id = "hoc", title = "Học", category = ScheduleCategory.STUDY, startMinute = 780, endMinute = 840, localDate = "2026-10-25"))
        controller(database).setEnabled(true)
        assertEquals(ScheduleNowLine(840, listOf("Học"), null, emptyList()) to LocalDateTime(2026, 10, 25, 14, 0).toInstant(berlin), calls.last())
    }

    // The line is standing, so a yes to the prompt must draw it now, not at the next boundary.
    @Test
    fun grantingThePrompt_drawsTheLineAgain() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        schedule.save(userId, ScheduleInterval(id = "hoc", title = "Học", category = ScheduleCategory.STUDY, startMinute = 780, endMinute = 825, localDate = "2026-11-26"))
        val consent = object : io.github.tavantuan24.asalife.platform.NotificationConsent {
            override fun granted() = false
            override fun canPrompt() = true
            override fun request(onResult: (Boolean) -> Unit) = onResult(true)
        }
        controller(database, consent).setEnabled(true)
        assertEquals(2, calls.count { it is Pair<*, *> })
    }
}
