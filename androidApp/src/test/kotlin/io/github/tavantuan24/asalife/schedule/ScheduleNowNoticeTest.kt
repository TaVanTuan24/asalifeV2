package io.github.tavantuan24.asalife.schedule

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.os.Looper
import io.github.tavantuan24.asalife.domain.overlay.BubbleRoutes
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.ScheduleNowLine
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class)
class ScheduleNowNoticeTest {
    private val app get() = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
    private val alarms get() = shadowOf(app.getSystemService(AlarmManager::class.java))
    private val notices get() = shadowOf(app.getSystemService(NotificationManager::class.java))
    private val notice get() = notices.getNotification(AndroidScheduleNowNotifier.NOTIFICATION_ID)
    private val refreshAlarms get() = alarms.scheduledAlarms.filter { it.operation?.let { op -> shadowOf(op).requestCode } == AndroidScheduleNowNotifier.REQUEST_CODE }

    @After
    fun tearDown() = app.deleteDatabaseDir()

    /** Thursday 2026-11-26 13:20 in Saigon, "Học tiếng Anh" 13:00–13:45 and "Đi chợ" 14:00–15:00 today. */
    private suspend fun seedLesson(): String {
        app.zoneId = "Asia/Saigon"
        app.epochMillis = Instant.parse("2026-11-26T06:20:00Z").toEpochMilliseconds()
        val userId = app.ownedContainer.profileRepository.initialize().id
        val repository = app.ownedContainer.container.scheduleRepository
        repository.save(userId, ScheduleInterval(title = "Học tiếng Anh", category = ScheduleCategory.STUDY, startMinute = 780, endMinute = 825, localDate = "2026-11-26"))
        repository.save(userId, ScheduleInterval(title = "Đi chợ", category = ScheduleCategory.entries.last(), startMinute = 840, endMinute = 900, localDate = "2026-11-26"))
        return userId
    }

    private fun waitFor(done: () -> Boolean) {
        repeat(100) {
            shadowOf(Looper.getMainLooper()).idle()
            if (done()) return
            Thread.sleep(20)
        }
    }

    @Test
    fun texts_publicAndPrivate() {
        val line = ScheduleNowLine(825, listOf("Học tiếng Anh"), 840, listOf("Đi chợ"))
        assertEquals("Lịch đến 13:45 · tiếp theo 14:00", scheduleNowPublicText(app, line))
        assertEquals("Học tiếng Anh đến 13:45 · tiếp theo Đi chợ 14:00", scheduleNowPrivateText(app, line))
        assertEquals("Lịch đến 00:00 · hết lịch hôm nay", scheduleNowPublicText(app, ScheduleNowLine(1440, listOf("Ngủ"), null, emptyList())))
        assertEquals("Ngủ đến 00:00 · hết lịch hôm nay", scheduleNowPrivateText(app, ScheduleNowLine(1440, listOf("Ngủ"), null, emptyList())))
        assertEquals("Lịch tiếp theo lúc 14:00", scheduleNowPublicText(app, ScheduleNowLine(null, emptyList(), 840, listOf("Đi chợ"))))
        assertEquals("Tiếp theo: Ăn · Đi chợ lúc 14:00", scheduleNowPrivateText(app, ScheduleNowLine(null, emptyList(), 840, listOf("Ăn", "Đi chợ"))))
    }

    @Test
    fun post_isOngoingSilentPrivate_publicVersionHasNoTitles_andSetsNonWakeupAlarm() = runBlocking<Unit> {
        seedLesson()
        assertNotNull(app.ownedContainer.container.scheduleNow).setEnabled(true)
        val n = assertNotNull(notice)
        assertEquals(AndroidScheduleNowNotifier.CHANNEL_ID, n.channelId)
        assertTrue(n.flags and Notification.FLAG_ONGOING_EVENT != 0)
        assertNull(n.sound)
        assertEquals(Notification.VISIBILITY_PRIVATE, n.visibility)
        assertEquals("Học tiếng Anh đến 13:45 · tiếp theo Đi chợ 14:00", n.extras.getCharSequence(Notification.EXTRA_TEXT).toString())
        val public = assertNotNull(n.publicVersion)
        val shown = listOfNotNull(public.extras.getCharSequence(Notification.EXTRA_TITLE), public.extras.getCharSequence(Notification.EXTRA_TEXT)).joinToString("|")
        assertTrue("Lịch đến 13:45 · tiếp theo 14:00" in shown, shown)
        assertFalse("Học" in shown || "chợ" in shown, shown)
        assertEquals(BubbleRoutes.SCHEDULE, shadowOf(n.contentIntent).savedIntent.getStringExtra(BubbleRoutes.EXTRA))
        val refresh = refreshAlarms.single()
        assertEquals(AlarmManager.RTC, refresh.type)
        // A bounded window, not set(): an inexact alarm may come an hour late.
        assertEquals(10 * 60_000L, refresh.windowLengthMs)
        assertEquals(Instant.parse("2026-11-26T06:45:00Z").toEpochMilliseconds(), refresh.triggerAtMs)
    }

    @Test
    fun notificationsOff_postsNothing_butKeepsTheAlarm() = runBlocking<Unit> {
        notices.setNotificationsEnabled(false)
        seedLesson()
        assertNotNull(app.ownedContainer.container.scheduleNow).setEnabled(true)
        assertNull(notice)
        assertEquals(1, refreshAlarms.size)
    }

    @Test
    fun turningOff_clearsNoticeAndAlarm() = runBlocking<Unit> {
        seedLesson()
        val scheduleNow = assertNotNull(app.ownedContainer.container.scheduleNow)
        scheduleNow.setEnabled(true)
        assertNotNull(notice)
        scheduleNow.setEnabled(false)
        assertNull(notice)
        assertTrue(refreshAlarms.isEmpty())
    }

    @Test
    fun refreshAlarm_firing_movesToTheNextBlock() = runBlocking<Unit> {
        seedLesson()
        assertNotNull(app.ownedContainer.container.scheduleNow).setEnabled(true)
        app.epochMillis = Instant.parse("2026-11-26T06:45:00Z").toEpochMilliseconds()
        ScheduleNowReceiver().onReceive(app, shadowOf(refreshAlarms.single().operation).savedIntent)
        waitFor { notice?.extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString() == "Tiếp theo: Đi chợ lúc 14:00" }
        assertEquals("Tiếp theo: Đi chợ lúc 14:00", notice?.extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString())
    }

    @Test
    fun scheduleEdit_refreshesNow() = runBlocking<Unit> {
        val userId = seedLesson()
        assertNotNull(app.ownedContainer.container.scheduleNow).setEnabled(true)
        val repository = app.ownedContainer.container.scheduleRepository
        repository.list(userId).forEach { repository.delete(userId, it.id) }
        waitFor { notice == null }
        assertNull(notice)
    }

    @Test
    fun publishReschedule_refreshesScheduleNow() = runBlocking<Unit> {
        seedLesson()
        assertNotNull(app.ownedContainer.container.scheduleNow).setEnabled(true)
        app.getSystemService(NotificationManager::class.java).cancelAll()
        app.publishReschedule()
        assertNotNull(notice)
    }
}
