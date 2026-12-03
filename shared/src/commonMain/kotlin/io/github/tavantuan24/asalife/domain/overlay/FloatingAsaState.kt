package io.github.tavantuan24.asalife.domain.overlay

enum class FloatingAsaPhase {
    OFF,
    NEEDS_CONSENT,
    STARTING,
    SHOWN,
    HIDDEN,
    REVOKED,
    FAILED,
}

enum class FloatingAsaBanner {
    NONE,
    MISSING_PERMISSION,
    REVOKED,
    NOTIFICATIONS_BLOCKED,
    START_FAILED,
}

data class FloatingAsaState(
    val phase: FloatingAsaPhase = FloatingAsaPhase.OFF,
    val userHidden: Boolean = false,
    val appForeground: Boolean = false,
    val screenOff: Boolean = false,
    val failureReason: String? = null,
    val banner: FloatingAsaBanner = FloatingAsaBanner.NONE,
)

sealed interface FloatingAsaEvent {
    data object UserEnable : FloatingAsaEvent

    data object ConsentGranted : FloatingAsaEvent

    data object ConsentDenied : FloatingAsaEvent

    data object ServiceStarted : FloatingAsaEvent

    data object WindowAttached : FloatingAsaEvent

    data object WindowDetached : FloatingAsaEvent

    data object AppForeground : FloatingAsaEvent

    data object AppBackground : FloatingAsaEvent

    data object UserHide : FloatingAsaEvent

    /** Clears a manual hide. Used by the “Hiện lại” notification and by opening the app. */
    data object UserShow : FloatingAsaEvent

    data object UserClose : FloatingAsaEvent

    data object PermissionRevoked : FloatingAsaEvent

    data object ScreenOff : FloatingAsaEvent

    data object UserPresent : FloatingAsaEvent

    data object ServiceKilled : FloatingAsaEvent

    data class StartFailed(val reason: String) : FloatingAsaEvent
}

sealed interface FloatingAsaTransition {
    val state: FloatingAsaState

    data class Moved(override val state: FloatingAsaState) : FloatingAsaTransition

    data class Ignored(override val state: FloatingAsaState, val reason: String) : FloatingAsaTransition
}
