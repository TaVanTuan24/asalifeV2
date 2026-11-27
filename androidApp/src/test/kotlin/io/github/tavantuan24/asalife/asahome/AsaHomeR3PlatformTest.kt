package io.github.tavantuan24.asalife.asahome

import android.Manifest
import android.app.Application
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import io.github.tavantuan24.asalife.asahome.w3.AsaHomeInviteWorker
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Review round 3: invites come back when notifications are allowed again; "Mở cài đặt" opens the right page. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class AsaHomeR3PlatformTest {
    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
    }

    private fun enqueued() = WorkManager.getInstance(app).getWorkInfosForUniqueWork(AsaHomeInviteWorker.WORK).get()
        .count { it.state == WorkInfo.State.ENQUEUED }

    @Test
    fun resync_reschedulesOnlyWhenInvitesOnAndAllowed_neverTwice() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        AsaHomeInviteWorker.setEnabled(app, true)
        assertEquals(0, enqueued(), "blocked: no worker")
        assertFalse(AsaHomeInviteWorker.resync(app, invitesOn = true), "still blocked")
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertFalse(AsaHomeInviteWorker.resync(app, invitesOn = false), "invites off: nothing")
        assertEquals(0, enqueued())
        assertTrue(AsaHomeInviteWorker.resync(app, invitesOn = true), "re-allowed: scheduled again")
        assertEquals(1, enqueued())
        AsaHomeInviteWorker.resync(app, invitesOn = true)
        assertEquals(1, enqueued(), "KEEP: never a second worker")
    }

    @Test
    fun openSettings_opensThisAppsNotificationSettings() {
        AsaHomeInviteWorker.openSettings(app)
        val i = shadowOf(app).nextStartedActivity
        assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, i.action)
        assertEquals(app.packageName, i.getStringExtra(Settings.EXTRA_APP_PACKAGE))
    }
}
