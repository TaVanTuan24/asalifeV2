package io.github.tavantuan24.asalife.platform

data class OverlayPermissionSnapshot(
    val canDrawOverlays: Boolean = false,
    val notificationsEnabled: Boolean = false,
)

interface OverlayPermissionMonitor {
    fun current(): OverlayPermissionSnapshot

    fun openOverlaySettings()

    fun requestNotifications()
}

object UnavailableOverlayPermissionMonitor : OverlayPermissionMonitor {
    override fun current(): OverlayPermissionSnapshot = OverlayPermissionSnapshot()

    override fun openOverlaySettings() = Unit

    override fun requestNotifications() = Unit
}
