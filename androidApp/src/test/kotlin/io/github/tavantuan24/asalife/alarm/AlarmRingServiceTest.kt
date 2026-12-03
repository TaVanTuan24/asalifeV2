package io.github.tavantuan24.asalife.alarm

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.os.Looper
import io.github.tavantuan24.asalife.domain.alarm.AlarmPhase
import io.github.tavantuan24.asalife.domain.alarm.AlarmSessionStateMachine
import io.github.tavantuan24.asalife.domain.model.AlarmDraft
import io.github.tavantuan24.asalife.domain.model.AsaWakeUp
import io.github.tavantuan24.asalife.domain.model.SaveAlarmResult
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import java.io.File
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowMediaPlayer
import org.robolectric.shadows.util.DataSource

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class)
class AlarmRingServiceTest {
    @After
    fun reset() = runBlocking<Unit> {
        // A command still inside AlarmActions holds this process-wide lock; leaving it held hangs later tests.
        pumpMainUntil { !AlarmCoordination.mutex.isLocked }
        AlarmRingingNow.clearAll()
        AsaBriefingNow.hush()
    }

    @Test
    fun staleDismissSnoozeAndTimeout_leaveNewOccurrencePlaying() = runBlocking<Unit> {
        val app = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
        app.ownedContainer.profileRepository.initialize()
        val id = (app.ownedContainer.alarmRepository.upsert(AlarmDraft(hour = 7, minute = 0, weekdays = 127)) as SaveAlarmResult.Saved).alarm.id
        val first = app.epochMillis + 60 * 60 * 1000L
        val second = first + 24 * 60 * 60 * 1000L
        val controller = Robolectric.buildService(AlarmRingService::class.java, command(app, AlarmIntents.ACTION_FIRE, id, first)).create()
        controller.startCommand(0, 1)
        val service = controller.get()
        pumpMainUntil { phase(app, id, first) == AlarmPhase.RINGING }
        pumpMainUntil { service.playingOccurrence(id) == first }
        service.onStartCommand(command(app, AlarmIntents.ACTION_DISMISS, id, first), 0, 2)
        pumpMainUntil { phase(app, id, first) == AlarmPhase.DISMISSED && service.playingOccurrence(id) == null }

        service.onStartCommand(command(app, AlarmIntents.ACTION_FIRE, id, second), 0, 3)
        pumpMainUntil { phase(app, id, second) == AlarmPhase.RINGING && service.playingOccurrence(id) == second }
        assertEquals(listOf(second), timeouts(app, id))
        val ringingNotice = shadowOf(service).lastForegroundNotification
        assertEquals(Notification.CATEGORY_ALARM, ringingNotice?.category)

        // Late commands for the first occurrence, e.g. an old notification action or its AlarmManager timeout.
        service.onStartCommand(command(app, AlarmIntents.ACTION_DISMISS, id, first), 0, 4)
        service.onStartCommand(command(app, AlarmIntents.ACTION_SNOOZE, id, first), 0, 5)
        service.onStartCommand(command(app, AlarmIntents.ACTION_TIMEOUT, id, first), 0, 6)
        settle()

        assertEquals(second, service.playingOccurrence(id))
        assertEquals(AlarmRingingNow.Ring(id, second), AlarmRingingNow.current())
        assertEquals(AlarmPhase.RINGING, phase(app, id, second))
        assertEquals(AlarmPhase.DISMISSED, phase(app, id, first))
        assertEquals(listOf(second), timeouts(app, id))
        assertTrue(shadowOf(service).lastForegroundNotification === ringingNotice)

        // The current occurrence's own command still works.
        service.onStartCommand(command(app, AlarmIntents.ACTION_DISMISS, id, second), 0, 7)
        pumpMainUntil { phase(app, id, second) == AlarmPhase.DISMISSED && service.playingOccurrence(id) == null }
        assertNull(AlarmRingingNow.current())
        assertTrue(timeouts(app, id).isEmpty())
        controller.destroy()
    }

    @Test
    fun repeatedFireDuringAsaRing_keepsTheCurrentRingingSession() = runBlocking<Unit> {
        val app = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
        app.ownedContainer.profileRepository.initialize()
        val draft = AlarmDraft(hour = 7, minute = 0, weekdays = 127, asaWakeUp = AsaWakeUp(enabled = true))
        val alarm = (app.ownedContainer.alarmRepository.upsert(draft) as SaveAlarmResult.Saved).alarm
        val at = app.epochMillis + 60 * 60 * 1000L
        val fire = command(app, AlarmIntents.ACTION_FIRE, alarm.id, at)
        val controller = Robolectric.buildService(AlarmRingService::class.java, fire).create()
        controller.startCommand(0, 1)
        val service = controller.get()
        pumpMainUntil { service.playingOccurrence(alarm.id) == at }

        val notification = shadowOf(service).lastForegroundNotification
        service.onStartCommand(fire, 0, 2)
        settle()
        assertTrue(shadowOf(service).lastForegroundNotification === notification)
        assertEquals(at, service.playingOccurrence(alarm.id))

        service.onStartCommand(command(app, AlarmIntents.ACTION_DISMISS, alarm.id, at), 0, 3)
        pumpMainUntil { phase(app, alarm.id, at) == AlarmPhase.DISMISSED }
        assertNull(service.playingOccurrence(alarm.id))
        controller.destroy()
    }

    @Test
    fun asaKeepsTalkingAfterAStop_untilHushed() = runBlocking<Unit> {
        val (app, id, at) = voicedAlarm()
        val controller = Robolectric.buildService(AlarmRingService::class.java, command(app, AlarmIntents.ACTION_FIRE, id, at)).create()
        controller.startCommand(0, 1)
        val service = controller.get()
        pumpMainUntil { service.playingOccurrence(id) == at }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(2_100))
        pumpMainUntil { AsaBriefingNow.speaking.value }

        service.onStartCommand(command(app, AlarmIntents.ACTION_DISMISS, id, at), 0, 2)
        pumpMainUntil { phase(app, id, at) == AlarmPhase.DISMISSED && service.playingOccurrence(id) == null }
        settle()
        assertTrue(AsaBriefingNow.speaking.value, "the briefing goes on after the stop")

        AsaBriefingNow.hush()
        pumpMainUntil { !AsaBriefingNow.speaking.value }
        controller.destroy()
    }

    @Test
    fun snoozeEndsAsasTalk() = runBlocking<Unit> {
        val (app, id, at) = voicedAlarm()
        val controller = Robolectric.buildService(AlarmRingService::class.java, command(app, AlarmIntents.ACTION_FIRE, id, at)).create()
        controller.startCommand(0, 1)
        val service = controller.get()
        pumpMainUntil { service.playingOccurrence(id) == at }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(2_100))
        pumpMainUntil { AsaBriefingNow.speaking.value }

        service.onStartCommand(command(app, AlarmIntents.ACTION_SNOOZE, id, at), 0, 2)
        pumpMainUntil { phase(app, id, at) == AlarmPhase.SNOOZED && !AsaBriefingNow.speaking.value }
        controller.destroy()
    }

    @Test
    fun aRingDuringWorkIsAReminder_andOneBeforeTheDayStartsWakes() = runBlocking<Unit> {
        assertTrue(ringsAsReminder(workStart = 8 * 60), "9:00 inside an 8:00–17:00 work block")
        assertTrue(!ringsAsReminder(workStart = 10 * 60), "9:00 before a 10:00 start is a wake-up")
    }

    /** Rings an Asa alarm at 9:00 on Monday 2026-11-30 in Saigon, with work from [workStart] to 17:00. */
    private suspend fun ringsAsReminder(workStart: Int): Boolean {
        val app = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
        app.zoneId = "Asia/Saigon"
        app.epochMillis = Instant.parse("2026-11-30T01:00:00Z").toEpochMilliseconds()
        val (_, id, at) = voicedAlarm()
        val userId = app.ownedContainer.profileRepository.initialize().id
        app.ownedContainer.container.scheduleRepository.list(userId).forEach {
            app.ownedContainer.container.scheduleRepository.delete(userId, it.id)
        }
        app.ownedContainer.container.scheduleRepository.save(
            userId,
            ScheduleInterval(title = "Làm việc", category = ScheduleCategory.WORK, weekdaysMask = 31, startMinute = workStart, endMinute = 17 * 60),
        )
        val controller = Robolectric.buildService(AlarmRingService::class.java, command(app, AlarmIntents.ACTION_FIRE, id, at)).create()
        controller.startCommand(0, 1)
        val service = controller.get()
        pumpMainUntil { service.playingOccurrence(id) == at }
        val reminder = AsaBriefingNow.isReminder(id, at)
        service.onStartCommand(command(app, AlarmIntents.ACTION_DISMISS, id, at), 0, 2)
        pumpMainUntil { phase(app, id, at) == AlarmPhase.DISMISSED }
        AsaBriefingNow.hush()
        controller.destroy()
        return reminder
    }

    /** An Asa alarm with the generic greeting already made by the Ami voice: a long clip, so it is still playing. */
    private suspend fun voicedAlarm(): Triple<TestAsaLifeApplication, String, Long> {
        val app = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
        app.ownedContainer.profileRepository.initialize()
        val draft = AlarmDraft(hour = 7, minute = 0, weekdays = 127, asaWakeUp = AsaWakeUp(enabled = true))
        val id = (app.ownedContainer.alarmRepository.upsert(draft) as SaveAlarmResult.Saved).alarm.id
        val clip = File(File(app.createDeviceProtectedStorageContext().filesDir, "asa-wake-up"), "greeting-v3.wav")
        clip.parentFile?.mkdirs()
        clip.writeBytes(ByteArray(100))
        ShadowMediaPlayer.addMediaInfo(DataSource.toDataSource(clip.absolutePath), ShadowMediaPlayer.MediaInfo(60_000, 0))
        return Triple(app, id, app.epochMillis + 60 * 60 * 1000L)
    }

    @Test
    fun overlappingAlarms_dismissingLatest_keepsEarlierPlayingThenFinalDismissStopsAll() = runBlocking<Unit> {
        val app = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
        shadowOf(app.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(false)
        app.ownedContainer.profileRepository.initialize()
        val earlier = (app.ownedContainer.alarmRepository.upsert(AlarmDraft(hour = 7, minute = 0, weekdays = 127)) as SaveAlarmResult.Saved).alarm.id
        val latest = (app.ownedContainer.alarmRepository.upsert(AlarmDraft(hour = 7, minute = 5, weekdays = 127)) as SaveAlarmResult.Saved).alarm.id
        val earlierAt = app.epochMillis + 60 * 60 * 1000L
        val latestAt = earlierAt + 5 * 60 * 1000L
        val controller = Robolectric.buildService(AlarmRingService::class.java, command(app, AlarmIntents.ACTION_FIRE, earlier, earlierAt)).create()
        controller.startCommand(0, 1)
        val service = controller.get()
        pumpMainUntil { phase(app, earlier, earlierAt) == AlarmPhase.RINGING }
        pumpMainUntil { service.playingOccurrence(earlier) == earlierAt }
        service.onStartCommand(command(app, AlarmIntents.ACTION_FIRE, latest, latestAt), 0, 2)
        pumpMainUntil { service.playingOccurrence(latest) == latestAt }
        assertEquals(AlarmRingingNow.Ring(latest, latestAt), AlarmRingingNow.current())

        // Real dismiss of the latest ring, the way its ringing screen sends it.
        service.onStartCommand(command(app, AlarmIntents.ACTION_DISMISS, latest, latestAt), 0, 3)
        pumpMainUntil { phase(app, latest, latestAt) == AlarmPhase.DISMISSED && service.playingOccurrence(latest) == null }
        assertEquals(earlierAt, service.playingOccurrence(earlier))
        assertEquals(AlarmPhase.RINGING, phase(app, earlier, earlierAt))
        assertEquals(AlarmRingingNow.Ring(earlier, earlierAt), AlarmRingingNow.current())
        assertEquals(listOf(earlierAt), timeouts(app, earlier))

        service.onStartCommand(command(app, AlarmIntents.ACTION_DISMISS, earlier, earlierAt), 0, 4)
        pumpMainUntil { phase(app, earlier, earlierAt) == AlarmPhase.DISMISSED && shadowOf(service).isStoppedBySelf }
        assertNull(service.playingOccurrence(earlier))
        assertNull(AlarmRingingNow.current())
        assertTrue(timeouts(app, earlier).isEmpty())
        controller.destroy()
    }

    private fun command(app: TestAsaLifeApplication, action: String, id: String, at: Long) =
        Intent(app, AlarmRingService::class.java).apply {
            this.action = action
            putExtra(AlarmIntents.EXTRA_ALARM_ID, id)
            putExtra(AlarmIntents.EXTRA_SCHEDULED_AT, at)
        }

    private suspend fun phase(app: TestAsaLifeApplication, id: String, at: Long): AlarmPhase? =
        app.ownedContainer.alarmRepository.findSession(
            AlarmSessionStateMachine.sessionId(id, Instant.fromEpochMilliseconds(at)),
        )?.phase

    /** Scheduled times of the pending ring timeouts for [id]. */
    private fun timeouts(app: TestAsaLifeApplication, id: String): List<Long> {
        val manager = app.getSystemService(AlarmManager::class.java)
        return shadowOf(manager).scheduledAlarms.mapNotNull { scheduled ->
            val intent = scheduled.operation?.let { shadowOf(it).savedIntent } ?: return@mapNotNull null
            if (intent.action != AlarmIntents.ACTION_TIMEOUT) return@mapNotNull null
            if (intent.getStringExtra(AlarmIntents.EXTRA_ALARM_ID) != id) return@mapNotNull null
            intent.getLongExtra(AlarmIntents.EXTRA_SCHEDULED_AT, 0L)
        }
    }

    /** Lets ignored commands finish any work they would have queued. */
    private fun settle() {
        val looper = shadowOf(Looper.getMainLooper())
        repeat(10) {
            looper.idleFor(Duration.ofMillis(50))
            Thread.sleep(20)
        }
    }

    private suspend fun pumpMainUntil(condition: suspend () -> Boolean) {
        val looper = shadowOf(Looper.getMainLooper())
        val deadline = System.nanoTime() + 20_000_000_000L
        while (!condition() && System.nanoTime() < deadline) {
            looper.idleFor(Duration.ofMillis(50))
            if (!condition()) Thread.sleep(20)
        }
        if (!condition()) error("condition not reached; " + diagnose())
    }

    /** Service and tracker state for a condition that never came true. */
    private fun diagnose(): String {
        val app = RuntimeEnvironment.getApplication()
        val notifications = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications
        return "coordinationLocked=" + AlarmCoordination.mutex.isLocked +
            " tracker=" + AlarmRingingNow.current() +
            " notifications=" + notifications.map { it.category + ":" + it.extras.getCharSequence(Notification.EXTRA_TEXT) } +
            " unlocked=" + app.deviceUserUnlocked()
    }
}
