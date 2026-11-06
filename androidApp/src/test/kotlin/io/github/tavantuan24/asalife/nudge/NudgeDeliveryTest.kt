package io.github.tavantuan24.asalife.nudge

import android.app.Notification
import android.app.NotificationManager
import io.github.tavantuan24.asalife.domain.nudge.NudgeDrafts
import io.github.tavantuan24.asalife.domain.nudge.NudgeKind
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class NudgeDeliveryTest {
    @Test
    fun deniedNotifications_postNothing() {
        val context = RuntimeEnvironment.getApplication()
        shadowOf(context.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(false)
        assertFalse(NudgeNotifier(context).post(NudgeKind.WATER))
        assertNull(shadowOf(context.getSystemService(NotificationManager::class.java)).getNotification(8_100))
    }

    @Test
    fun grantedShare_usesReminderChannelWithoutFullScreen() {
        val context = RuntimeEnvironment.getApplication()
        val manager = context.getSystemService(NotificationManager::class.java)
        shadowOf(manager).setNotificationsEnabled(true)
        assertTrue(NudgeNotifier(context).post(NudgeKind.LUNCH_SHARE))
        val posted = shadowOf(manager).getNotification(8_100 + NudgeKind.LUNCH_SHARE.ordinal)
        assertEquals(Notification.CATEGORY_REMINDER, posted.category)
        assertNull(posted.fullScreenIntent)
        val channel = manager.getNotificationChannel(NudgeIntents.CHANNEL_ID)
        assertEquals(NotificationManager.IMPORTANCE_DEFAULT, channel.importance)
    }

    @Test
    fun shareIntents_carryDrafts_andWaterDoesNot() {
        val context = RuntimeEnvironment.getApplication()
        val lunch = NudgeIntents.viewIntent(context, NudgeKind.LUNCH_SHARE)
        assertTrue(lunch.getBooleanExtra(NudgeIntents.EXTRA_OPEN_CHAT, false))
        assertEquals(NudgeDrafts.LUNCH, lunch.getStringExtra(NudgeIntents.EXTRA_CHAT_DRAFT))
        val eod = NudgeIntents.viewIntent(context, NudgeKind.EOD_SHARE)
        assertEquals("Hôm nay của mình …", eod.getStringExtra(NudgeIntents.EXTRA_CHAT_DRAFT))
        val water = NudgeIntents.viewIntent(context, NudgeKind.WATER)
        assertFalse(water.hasExtra(NudgeIntents.EXTRA_OPEN_CHAT))
        assertFalse(water.hasExtra(NudgeIntents.EXTRA_CHAT_DRAFT))
        val pending = NudgeIntents.contentPending(context, NudgeKind.EOD_SHARE)
        assertEquals(NudgeDrafts.EOD, shadowOf(pending).savedIntent.getStringExtra(NudgeIntents.EXTRA_CHAT_DRAFT))
    }

    @Test
    fun nudgeSources_doNotScheduleExactAlarms_orRemindAboutTheForm() {
        val nudge = File("src/main/kotlin/io/github/tavantuan24/asalife/nudge")
            .walk()
            .filter { it.extension == "kt" }
            .joinToString("\n") { it.readText() }
        assertFalse(nudge.contains("setExact"))
        assertFalse(nudge.contains("AlarmManager"))
        assertFalse(nudge.contains("SCHEDULE_EXACT_ALARM"))
        val onboarding = File("../shared/src/commonMain/kotlin/io/github/tavantuan24/asalife/feature/onboarding")
            .walk()
            .filter { it.extension == "kt" }
            .joinToString("\n") { it.readText() }
        assertFalse(onboarding.contains("Notification"))
        assertFalse(onboarding.contains("WorkManager"))
    }
}
