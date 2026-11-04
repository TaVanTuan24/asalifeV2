package io.github.tavantuan24.asalife.alarm

import android.app.AlarmManager
import android.content.Intent
import android.os.UserManager
import io.github.tavantuan24.asalife.domain.alarm.AlarmPhase
import io.github.tavantuan24.asalife.domain.alarm.AlarmSessionStateMachine
import io.github.tavantuan24.asalife.domain.alarm.ClaimAlarmRewardResult
import io.github.tavantuan24.asalife.domain.alarm.DirectBootAlarm
import io.github.tavantuan24.asalife.domain.alarm.DirectBootEventKind
import io.github.tavantuan24.asalife.domain.alarm.DirectBootSchedule
import io.github.tavantuan24.asalife.domain.model.AlarmDraft
import io.github.tavantuan24.asalife.domain.model.SaveAlarmResult
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(org.robolectric.RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class)
class AlarmBootTest {
    @Test
    fun lockedBootAndQuickBoot_rearmWithoutOpeningTheDatabase() {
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

    private fun deliver(app: TestAsaLifeApplication, action: String) {
        AlarmEventReceiver().onReceive(app, Intent(action))
        val deadline = System.nanoTime() + 5_000_000_000L
        while (System.nanoTime() < deadline) {
            shadowOf(app.mainLooper).idle()
            if (shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms.isNotEmpty()) return
            Thread.sleep(20)
        }
    }
}
