package io.github.tavantuan24.asalife.alarm

import android.content.ComponentName
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import android.content.pm.ServiceInfo
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class)
class AlarmManifestTest {
    @Test
    fun manifest_asksForExactAlarmConsent_andHasNoWorkaroundPermissions() {
        val context = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        val manager = context.packageManager
        val permissions = manager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions
            ?.toSet()
            .orEmpty()
        assertTrue(permissions.contains("android.permission.SCHEDULE_EXACT_ALARM"))
        assertTrue(permissions.contains("android.permission.POST_NOTIFICATIONS"))
        assertTrue(permissions.contains("android.permission.USE_FULL_SCREEN_INTENT"))
        assertTrue(permissions.contains("android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK"))
        assertFalse(permissions.contains("android.permission.FOREGROUND_SERVICE_SYSTEM_EXEMPTED"))
        assertFalse(permissions.contains("android.permission.USE_EXACT_ALARM"))
        assertTrue(permissions.contains("android.permission.INTERNET"))
        assertFalse(permissions.contains("android.permission.RECORD_AUDIO"))
        assertTrue(permissions.contains("android.permission.SYSTEM_ALERT_WINDOW"))
        assertTrue(permissions.contains("android.permission.FOREGROUND_SERVICE_SPECIAL_USE"))
        assertFalse(permissions.contains("android.permission.BIND_ACCESSIBILITY_SERVICE"))
        val service = manager.getServiceInfo(ComponentName(context, AlarmRingService::class.java), PackageManager.GET_META_DATA)
        assertEqualsForeground(service.foregroundServiceType)
        assertTrue(service.directBootAware)
        val receiver = manager.getReceiverInfo(ComponentName(context, AlarmReceiver::class.java), 0)
        assertFalse(receiver.exported)
        assertTrue(receiver.directBootAware)
        val events = manager.getReceiverInfo(ComponentName(context, AlarmEventReceiver::class.java), PackageManager.GET_META_DATA)
        assertNotNull(events)
        assertFalse(events.exported)
        assertTrue(events.directBootAware)
        val activity = manager.getActivityInfo(ComponentName(context, AlarmRingingActivity::class.java), 0)
        assertFalse(activity.exported)
        assertTrue(activity.directBootAware)
    }

    private fun assertEqualsForeground(type: Int) {
        assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK, type)
        assertEquals(0, type and ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED)
    }
}
