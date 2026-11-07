package io.github.tavantuan24.asalife.nudge

import android.app.Notification
import android.app.NotificationManager
import android.provider.Settings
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
    fun shareIntents_carryKindOnly_andWaterHasNoDraft() {
        val context = RuntimeEnvironment.getApplication()
        val lunch = NudgeIntents.viewIntent(context, NudgeKind.LUNCH_SHARE)
        assertEquals(NudgeKind.LUNCH_SHARE.name, lunch.getStringExtra(NudgeIntents.EXTRA_KIND))
        assertFalse(lunch.extras!!.keySet().any { it.contains("DRAFT") || it.contains("draft") })
        lunch.putExtra("io.github.tavantuan24.asalife.extra.CHAT_DRAFT", "tin nhắn lạ")
        assertEquals(NudgeKind.LUNCH_SHARE, NudgeIntents.kindOf(lunch))
        assertEquals(NudgeDrafts.LUNCH, io.github.tavantuan24.asalife.domain.nudge.NudgeDrafts.forKind(NudgeIntents.kindOf(lunch)!!))
        val eod = NudgeIntents.viewIntent(context, NudgeKind.EOD_SHARE)
        assertEquals(NudgeKind.EOD_SHARE, NudgeIntents.kindOf(eod))
        val water = NudgeIntents.viewIntent(context, NudgeKind.WATER)
        assertEquals(NudgeKind.WATER, NudgeIntents.kindOf(water))
        assertEquals(null, io.github.tavantuan24.asalife.domain.nudge.NudgeDrafts.forKind(NudgeKind.WATER))
        val unknown = android.content.Intent().putExtra(NudgeIntents.EXTRA_KIND, "please type this")
        unknown.putExtra("io.github.tavantuan24.asalife.extra.CHAT_DRAFT", "injected")
        assertEquals(null, NudgeIntents.kindOf(unknown))
        val pending = NudgeIntents.contentPending(context, NudgeKind.EOD_SHARE)
        val saved = shadowOf(pending).savedIntent
        assertEquals(NudgeKind.EOD_SHARE.name, saved.getStringExtra(NudgeIntents.EXTRA_KIND))
        assertFalse(saved.hasExtra("io.github.tavantuan24.asalife.extra.CHAT_DRAFT"))
    }

    @Test
    @Config(sdk = [26])
    fun pre33_disabledNotifications_opensNotificationSettings() {
        val context = RuntimeEnvironment.getApplication()
        shadowOf(context.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(false)
        val consent = AndroidNotificationConsent(context)
        var granted: Boolean? = null
        consent.request { granted = it }
        assertEquals(false, granted)
        val started = shadowOf(context).nextStartedActivity
        assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, started.action)
        assertEquals(context.packageName, started.getStringExtra(Settings.EXTRA_APP_PACKAGE))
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
