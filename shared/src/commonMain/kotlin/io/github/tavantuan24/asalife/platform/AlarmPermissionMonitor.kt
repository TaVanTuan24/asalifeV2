package io.github.tavantuan24.asalife.platform

data class AlarmPermissionSnapshot(
    val exactGranted: Boolean = false,
    val notificationsEnabled: Boolean = false,
    val fullScreenIntentAllowed: Boolean = false,
    val batteryUnrestricted: Boolean = false,
)

interface AlarmPermissionMonitor {
    fun current(): AlarmPermissionSnapshot

    fun openExactAlarmSettings()

    fun openNotificationSettings()

    fun openFullScreenIntentSettings()

    fun openBatterySettings()

    fun requestNotifications()
}

object UnavailableAlarmPermissionMonitor : AlarmPermissionMonitor {
    override fun current(): AlarmPermissionSnapshot = AlarmPermissionSnapshot()

    override fun openExactAlarmSettings() = Unit

    override fun openNotificationSettings() = Unit

    override fun openFullScreenIntentSettings() = Unit

    override fun openBatterySettings() = Unit

    override fun requestNotifications() = Unit
}
