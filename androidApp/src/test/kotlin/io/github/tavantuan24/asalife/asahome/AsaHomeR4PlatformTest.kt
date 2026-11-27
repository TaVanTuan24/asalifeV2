package io.github.tavantuan24.asalife.asahome

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import io.github.tavantuan24.asalife.asahome.w3.AsaHomeInviteWorker
import io.github.tavantuan24.asalife.asahome.w3.AsaHomeWidgetProvider
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Review round 4 TECH 5: background jobs (invite one-time job, commit, widget clock/unlock). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class AsaHomeR4PlatformTest {
    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun infos(name: String) = WorkManager.getInstance(app).getWorkInfosForUniqueWork(name).get()

    @Test
    fun invites_oneTimeJob_replacesTheOld3hPeriod_keepNeverDoubles() {
        val wm = WorkManager.getInstance(app)
        // an install from round 3 still has the periodic job
        wm.enqueueUniquePeriodicWork(
            AsaHomeInviteWorker.LEGACY_PERIODIC, ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<AsaHomeInviteWorker>(3, TimeUnit.HOURS).build(),
        )
        AsaHomeInviteWorker.setEnabled(app, true)
        assertTrue(infos(AsaHomeInviteWorker.LEGACY_PERIODIC).all { it.state == WorkInfo.State.CANCELLED }, "the 3 h period is gone")
        val next = infos(AsaHomeInviteWorker.WORK).single()
        assertEquals(WorkInfo.State.ENQUEUED, next.state)
        assertTrue(next.periodicityInfo == null, "a one-time job, not a period")
        assertTrue(next.initialDelayMillis >= 15 * 60_000L, "aimed at a window, never a tight loop (${next.initialDelayMillis} ms)")
        AsaHomeInviteWorker.setEnabled(app, true)
        assertEquals(1, infos(AsaHomeInviteWorker.WORK).count { it.state == WorkInfo.State.ENQUEUED }, "KEEP: one job")
        AsaHomeInviteWorker.setEnabled(app, false)
        assertEquals(0, infos(AsaHomeInviteWorker.WORK).count { it.state == WorkInfo.State.ENQUEUED })
    }

    @Test
    fun invites_countIsCommittedSynchronously() {
        val prefs = app.getSharedPreferences("asahome_invites", Context.MODE_PRIVATE)
        assertTrue(AsaHomeInviteWorker.recordSent(prefs, "2026-11-27", 2, 1234L), "commit() reports it reached disk")
        val fresh = app.getSharedPreferences("asahome_invites", Context.MODE_PRIVATE)
        assertEquals(2, fresh.getInt("count", 0))
        assertEquals(1234L, fresh.getLong("last", 0L))
    }

    @Test
    fun widget_clockOrZoneChange_reaimsMidnight_unlockWatchOnce() {
        AsaHomeWidgetProvider().onReceive(app, Intent(Intent.ACTION_TIMEZONE_CHANGED))
        assertEquals(WorkInfo.State.ENQUEUED, infos(AsaHomeWidgetProvider.MIDNIGHT_WORK).single().state, "zone change re-arms the midnight redraw")
        AsaHomeWidgetProvider().onReceive(app, Intent(Intent.ACTION_TIME_CHANGED))
        assertEquals(1, infos(AsaHomeWidgetProvider.MIDNIGHT_WORK).count { it.state == WorkInfo.State.ENQUEUED }, "REPLACE: still one job")
        assertTrue(Intent.ACTION_TIME_CHANGED in AsaHomeWidgetProvider.CLOCK_ACTIONS && Intent.ACTION_TIMEZONE_CHANGED in AsaHomeWidgetProvider.CLOCK_ACTIONS)
        AsaHomeWidgetProvider.watchUnlock(app)
        assertFalse(AsaHomeWidgetProvider.watchUnlock(app), "registered once per process")
        assertTrue(shadowOf(app).registeredReceivers.any { it.intentFilter.hasAction(Intent.ACTION_USER_PRESENT) }, "unlock redraws the widget")
    }

    @Test
    fun manifest_widgetListensForClockChanges_storageOnlyOn8to9() {
        val manifest = java.io.File("src/main/AndroidManifest.xml").readText()
        assertTrue("android.intent.action.TIME_SET" in manifest && "android.intent.action.TIMEZONE_CHANGED" in manifest)
        assertTrue(Regex("WRITE_EXTERNAL_STORAGE\"\\s+android:maxSdkVersion=\"28\"").containsMatchIn(manifest), "legacy storage only up to Android 9")
        assertTrue("android.permission.POST_NOTIFICATIONS" in manifest)
    }
}
