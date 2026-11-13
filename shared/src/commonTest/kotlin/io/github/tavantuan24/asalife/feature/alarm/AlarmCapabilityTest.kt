package io.github.tavantuan24.asalife.feature.alarm

import io.github.tavantuan24.asalife.platform.AlarmPermissionSnapshot
import kotlin.test.Test
import kotlin.test.assertEquals

class AlarmCapabilityTest {
    @Test
    fun exactAndNotificationsBothDenied_isSilent_otherwiseLimitedOrOk() {
        val all = AlarmPermissionSnapshot(true, true, true, true)
        assertEquals(AlarmCapability.SILENT, alarmCapability(AlarmPermissionSnapshot()))
        assertEquals(AlarmCapability.SILENT, alarmCapability(all.copy(exactGranted = false, notificationsEnabled = false)))
        // Either one alone still lets the alarm alert: exact starts the ring service, notifications carry the fallback.
        assertEquals(AlarmCapability.LIMITED, alarmCapability(all.copy(exactGranted = false)))
        assertEquals(AlarmCapability.LIMITED, alarmCapability(all.copy(notificationsEnabled = false)))
        assertEquals(AlarmCapability.LIMITED, alarmCapability(all.copy(fullScreenIntentAllowed = false)))
        assertEquals(AlarmCapability.OK, alarmCapability(all.copy(batteryUnrestricted = false)))
        assertEquals(AlarmCapability.OK, alarmCapability(all))
    }
}
