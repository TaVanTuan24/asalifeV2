package io.github.tavantuan24.asalife.alarm

import android.app.AlarmManager
import android.content.Context
import android.content.ComponentName
import android.content.BroadcastReceiver
import android.app.Activity
import android.content.Intent
import android.os.Looper
import android.os.UserManager
import io.github.tavantuan24.asalife.domain.alarm.AlarmPhase
import io.github.tavantuan24.asalife.domain.alarm.AlarmSessionStateMachine
import io.github.tavantuan24.asalife.domain.alarm.ClaimAlarmRewardResult
import io.github.tavantuan24.asalife.domain.alarm.DirectBootAlarm
import io.github.tavantuan24.asalife.domain.alarm.DirectBootEventKind
import io.github.tavantuan24.asalife.domain.alarm.DirectBootSchedule
import io.github.tavantuan24.asalife.domain.alarm.formatClock
import io.github.tavantuan24.asalife.domain.model.AlarmDraft
import io.github.tavantuan24.asalife.domain.model.SaveAlarmResult
import io.github.tavantuan24.asalife.backup.RestoreMarker
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.concurrent.CountDownLatch
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(org.robolectric.RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class)
class AlarmBootTest {
    /** It drives the real ringing activity, whose breathing glow never ends outside a Compose rule. */
    @get:org.junit.Rule
    val pausedMotion = io.github.tavantuan24.asalife.fixtures.PausedCharacterMotion()

    @Test
    fun lockedBootAndQuickBoot_rearmWithoutOpeningTheDatabase() = runBlocking {
        val app = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
        shadowOf(app.getSystemService(UserManager::class.java)).setUserUnlocked(false)
        val trigger = Clock.System.now() + 60.minutes
        DirectBootStore(app).write(
            DirectBootSchedule(
                alarms = listOf(
                    DirectBootAlarm(
                        id = "alarm-1",
                        label = "Dậy",
                        hour = trigger.toLocalDateTime(TimeZone.currentSystemDefault()).hour,
                        minute = trigger.toLocalDateTime(TimeZone.currentSystemDefault()).minute,
                        weekdays = 127,
                        enabled = true,
                        triggerEpochMillis = trigger.toEpochMilliseconds(),
                        speechAssetKey = "voice_wakeup_greeting",
                        editedEpochMillis = 0L,
                        snoozeUntilEpochMillis = null,
                        snoozeOriginEpochMillis = null,
                        snoozeCount = 0,
                    ),
                ),
                events = emptyList(),
            ),
        )
        deliver(app, Intent.ACTION_LOCKED_BOOT_COMPLETED)
        assertTrue(shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms.isNotEmpty())
        assertEquals(null, app.databaseDir)
        deliver(app, "android.intent.action.QUICKBOOT_POWERON")
        assertTrue(shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms.isNotEmpty())
        assertEquals(null, app.databaseDir)
    }

    @Test
    fun restoredBackup_recordsOldMissesWithoutNotifying() = runBlocking {
        val app = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
        app.ownedContainer.profileRepository.initialize()
        app.ownedContainer.alarmRepository.upsert(AlarmDraft(hour = 7, minute = 0, weekdays = 127))
        app.publishReschedule()
        app.epochMillis += 3 * 24 * 60 * 60 * 1000L
        RestoreMarker.mark(app)
        app.publishReschedule()
        val notifications = shadowOf(app.getSystemService(android.app.NotificationManager::class.java))
        assertTrue(app.ownedContainer.database.alarmDao().missKeys().isNotEmpty())
        assertTrue(notifications.allNotifications.isEmpty())
        assertFalse(RestoreMarker.consume(app))
        app.publishReschedule()
        assertTrue(notifications.allNotifications.isEmpty())
    }

    @Test
    fun missedWithoutRestore_stillNotifies() = runBlocking {
        val app = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
        app.ownedContainer.profileRepository.initialize()
        app.ownedContainer.alarmRepository.upsert(AlarmDraft(hour = 7, minute = 0, weekdays = 127))
        app.publishReschedule()
        app.epochMillis += 3 * 24 * 60 * 60 * 1000L
        app.publishReschedule()
        val notifications = shadowOf(app.getSystemService(android.app.NotificationManager::class.java))
        assertTrue(notifications.allNotifications.isNotEmpty())
    }

    @Test
    fun lockedRingAndDismiss_payOnceAfterUnlock() = runBlocking {
        val app = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
        app.ownedContainer.profileRepository.initialize()
        val saved = app.ownedContainer.alarmRepository.upsert(
            AlarmDraft(hour = 7, minute = 0, weekdays = 127),
        ) as SaveAlarmResult.Saved
        mirrorDirectBoot(app, app.appContainer, keepEvents = false)
        val scheduledAt = app.epochMillis + 60 * 60 * 1000L
        shadowOf(app.getSystemService(UserManager::class.java)).setUserUnlocked(false)
        val started = AlarmActions.beginRing(app, saved.alarm.id, scheduledAt, resume = false)
        assertNotNull(started)
        AlarmActions.dismiss(app, saved.alarm.id, scheduledAt)
        val journal = DirectBootStore(app).read()
        assertTrue(journal.events.any { it.kind == DirectBootEventKind.FIRED })
        assertTrue(journal.events.any { it.kind == DirectBootEventKind.DISMISSED })
        assertEquals(null, app.ownedContainer.alarmRepository.findSession(
            AlarmSessionStateMachine.sessionId(saved.alarm.id, kotlin.time.Instant.fromEpochMilliseconds(scheduledAt)),
        ))
        shadowOf(app.getSystemService(UserManager::class.java)).setUserUnlocked(true)
        app.publishReschedule()
        val session = app.ownedContainer.alarmRepository.findSession(
            AlarmSessionStateMachine.sessionId(saved.alarm.id, kotlin.time.Instant.fromEpochMilliseconds(scheduledAt)),
        )
        assertEquals(AlarmPhase.DISMISSED, session?.phase)
        assertEquals(true, session?.rewardClaimed)
        assertIs<ClaimAlarmRewardResult.AlreadyClaimed>(
            app.ownedContainer.claimAlarmReward.dismiss(session!!.sessionId),
        )
        app.publishReschedule()
        assertEquals(AlarmPhase.DISMISSED, app.ownedContainer.alarmRepository.findSession(session.sessionId)?.phase)
        assertEquals(true, app.ownedContainer.alarmRepository.findSession(session.sessionId)?.rewardClaimed)
    }

    @Test
    fun unlockThenImmediateDismiss_paysOnce() = runBlocking {
        val app = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
        app.epochMillis = Clock.System.now().toEpochMilliseconds()
        val profile = app.ownedContainer.profileRepository.initialize()
        val saved = app.ownedContainer.alarmRepository.upsert(
            AlarmDraft(label = "Dậy đi học", hour = 7, minute = 0, weekdays = 127),
        ) as SaveAlarmResult.Saved
        mirrorDirectBoot(app, app.appContainer, keepEvents = false)
        val scheduledAt = app.epochMillis + 60 * 60 * 1000L
        shadowOf(app.getSystemService(UserManager::class.java)).setUserUnlocked(false)
        val started = AlarmActions.beginRing(app, saved.alarm.id, scheduledAt, resume = false)
        assertNotNull(started)
        assertEquals(AlarmActions.GENERIC_TITLE, started.label)
        assertEquals(false, started.showLabel)
        assertTrue(started.clock.isNotEmpty())
        assertFalse(started.label.contains("Dậy"))
        shadowOf(app.getSystemService(UserManager::class.java)).setUserUnlocked(true)
        AlarmActions.dismiss(app, saved.alarm.id, scheduledAt)
        val session = app.ownedContainer.alarmRepository.findSession(
            AlarmSessionStateMachine.sessionId(saved.alarm.id, Instant.fromEpochMilliseconds(scheduledAt)),
        )
        assertEquals(AlarmPhase.DISMISSED, session?.phase)
        assertEquals(true, session?.rewardClaimed)
        assertIs<ClaimAlarmRewardResult.AlreadyClaimed>(
            app.ownedContainer.claimAlarmReward.dismiss(session!!.sessionId),
        )
        assertTrue(DirectBootStore(app).read().events.isEmpty())
        assertEquals(80L, app.ownedContainer.database.walletDao().balance(profile.id))
    }

    @Test
    fun dismissWhileSnoozed_cancelsTheSnoozePendingIntent() = runBlocking {
        val app = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
        app.ownedContainer.profileRepository.initialize()
        val saved = app.ownedContainer.alarmRepository.upsert(
            AlarmDraft(hour = 7, minute = 0, weekdays = 127),
        ) as SaveAlarmResult.Saved
        val scheduledAt = app.epochMillis + 60 * 60 * 1000L
        assertNotNull(AlarmActions.beginRing(app, saved.alarm.id, scheduledAt, resume = false))
        AlarmActions.snooze(app, saved.alarm.id, scheduledAt)
        assertTrue(pendingActions(app).contains(AlarmIntents.ACTION_SNOOZE_FIRE))
        AlarmActions.dismiss(app, saved.alarm.id, scheduledAt)
        assertFalse(pendingActions(app).contains(AlarmIntents.ACTION_SNOOZE_FIRE))
        val session = app.ownedContainer.alarmRepository.findSession(
            AlarmSessionStateMachine.sessionId(saved.alarm.id, Instant.fromEpochMilliseconds(scheduledAt)),
        )
        assertEquals(AlarmPhase.DISMISSED, session?.phase)
        assertEquals(true, session?.rewardClaimed)
    }

    @Test
    fun lockedRingingUi_showsTheTimeAndHidesTheLabel() = runBlocking {
        val app = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
        shadowOf(app.getSystemService(UserManager::class.java)).setUserUnlocked(false)
        val trigger = Clock.System.now() + 60.minutes
        val local = trigger.toLocalDateTime(TimeZone.currentSystemDefault())
        DirectBootStore(app).write(
            DirectBootSchedule(
                alarms = listOf(
                    DirectBootAlarm(
                        id = "alarm-1",
                        label = "Dậy đi học",
                        hour = local.hour,
                        minute = local.minute,
                        weekdays = 127,
                        enabled = true,
                        triggerEpochMillis = trigger.toEpochMilliseconds(),
                        speechAssetKey = "voice_wakeup_greeting",
                        editedEpochMillis = 0L,
                        snoozeUntilEpochMillis = null,
                        snoozeOriginEpochMillis = null,
                        snoozeCount = 1,
                    ),
                ),
                events = emptyList(),
            ),
        )
        val state = AlarmRingingActivity.lockedRingingUi(app, "alarm-1", trigger.toEpochMilliseconds())
        assertEquals(AlarmActions.GENERIC_TITLE, state.label)
        assertEquals(formatClock(local.hour, local.minute), state.clock)
        assertEquals(1, state.snoozeCount)
        assertEquals(false, state.empty)
        assertEquals(null, app.databaseDir)
        val intent = Intent(app, AlarmRingingActivity::class.java).apply {
            putExtra(AlarmIntents.EXTRA_ALARM_ID, "alarm-1")
            putExtra(AlarmIntents.EXTRA_SCHEDULED_AT, trigger.toEpochMilliseconds())
        }
        Robolectric.buildActivity(AlarmRingingActivity::class.java, intent).setup()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
        assertEquals(null, app.databaseDir)
    }

    @Test
    fun chime_isCopiedIntoDeviceProtectedStorage() = runBlocking {
        val app = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
        AlarmRinger(app).warmDeviceProtectedAudio()
        val copied = File(app.createDeviceProtectedStorageContext().filesDir, "alarm_chime_loop_16s.ogg")
        assertTrue(copied.isFile && copied.length() > 0L)
        assertFalse(File(app.cacheDir, "alarm_chime_loop_16s.ogg").exists())
    }

    @Test
    fun frameworkBroadcast_finishesWithoutUncaughtException() {
        val app = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
        val uncaught = java.util.Collections.synchronizedList(mutableListOf<Throwable>())
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, error -> uncaught += error }
        // Static process state: earlier deliveries in this class already marked it.
        AlarmProcessStart.backgroundComponent = false
        try {
            // Unlocked boot: the receiver opens Room and reschedules on its own IO coroutine.
            deliver(app, Intent.ACTION_BOOT_COMPLETED)
            deliver(app, Intent.ACTION_TIME_CHANGED)
            // The manifest receiver itself ran (the final receiver alone would not mark the process).
            assertTrue(AlarmProcessStart.backgroundComponent, "AlarmEventReceiver received the broadcast")
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(previous)
            AlarmProcessStart.backgroundComponent = false
        }
        assertEquals(emptyList(), uncaught.map { it.toString() })
    }

    private fun pendingActions(app: TestAsaLifeApplication): List<String> {
        val manager = app.getSystemService(AlarmManager::class.java)
        return shadowOf(manager).scheduledAlarms.mapNotNull { scheduled ->
            val operation = scheduled.operation ?: return@mapNotNull null
            shadowOf(operation).savedIntent?.action
        }
    }

    /**
     * Delivers [action] the way the framework does: an ordered broadcast to the manifest receiver, so
     * goAsync() returns a real PendingResult. The final receiver runs only after that result finishes.
     */
    private fun deliver(app: TestAsaLifeApplication, action: String) {
        val finished = CountDownLatch(1)
        val intent = Intent(action).setComponent(ComponentName(app, AlarmEventReceiver::class.java))
        app.sendOrderedBroadcast(intent, null, object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = finished.countDown()
        }, null, Activity.RESULT_OK, null, null)
        val deadline = System.nanoTime() + 20_000_000_000L
        while (System.nanoTime() < deadline) {
            shadowOf(app.mainLooper).idle()
            if (finished.await(20, TimeUnit.MILLISECONDS)) break
        }
        assertEquals(0L, finished.count, action + " did not finish its PendingResult")
        shadowOf(app.mainLooper).idle()
    }
}
