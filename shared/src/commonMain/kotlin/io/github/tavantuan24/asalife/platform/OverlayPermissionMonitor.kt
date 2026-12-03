package io.github.tavantuan24.asalife.platform

data class OverlayPermissionSnapshot(
    val canDrawOverlays: Boolean = false,
    val notificationsEnabled: Boolean = false,
)

enum class OverlayPermissionResult { GRANTED, DENIED, UNAVAILABLE }

interface OverlayPermissionMonitor {
    fun current(): OverlayPermissionSnapshot

    suspend fun requestOverlayPermission(): OverlayPermissionResult

    fun requestNotifications()
}

object UnavailableOverlayPermissionMonitor : OverlayPermissionMonitor {
    override fun current(): OverlayPermissionSnapshot = OverlayPermissionSnapshot()

    override suspend fun requestOverlayPermission() = OverlayPermissionResult.UNAVAILABLE

    override fun requestNotifications() = Unit
}
