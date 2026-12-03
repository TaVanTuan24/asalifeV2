package io.github.tavantuan24.asalife.domain.overlay

/**
 * Pure overlay session. Illegal events are ignored and reported to [log].
 * Opening the app ([FloatingAsaEvent.AppForeground]) clears a manual hide and
 * keeps the bubble hidden until the process is in the background again.
 * A manual hide with no intervening open stays hidden across [FloatingAsaEvent.AppBackground].
 */
object FloatingAsaStateMachine {
    fun shouldShowBubble(state: FloatingAsaState): Boolean =
        (state.phase == FloatingAsaPhase.SHOWN || state.phase == FloatingAsaPhase.HIDDEN) &&
            !state.userHidden &&
            !state.appForeground &&
            !state.screenOff

    fun reduce(
        state: FloatingAsaState,
        event: FloatingAsaEvent,
        log: (String) -> Unit = {},
    ): FloatingAsaTransition {
        val transition = apply(state, event)
        if (transition is FloatingAsaTransition.Ignored) {
            log("FloatingAsa ignored $event: ${transition.reason}")
        }
        return transition
    }

    private fun apply(state: FloatingAsaState, event: FloatingAsaEvent): FloatingAsaTransition =
        when (event) {
            FloatingAsaEvent.UserEnable -> enable(state)
            FloatingAsaEvent.ConsentGranted -> onlyFrom(
                state,
                FloatingAsaPhase.NEEDS_CONSENT,
                "not waiting for consent",
            ) {
                state.copy(phase = FloatingAsaPhase.STARTING, banner = FloatingAsaBanner.NONE)
            }
            FloatingAsaEvent.ConsentDenied -> onlyFrom(
                state,
                FloatingAsaPhase.NEEDS_CONSENT,
                "not waiting for consent",
            ) {
                state.copy(
                    phase = FloatingAsaPhase.OFF,
                    banner = FloatingAsaBanner.MISSING_PERMISSION,
                    failureReason = null,
                )
            }
            FloatingAsaEvent.ServiceStarted -> onlyFrom(
                state,
                FloatingAsaPhase.STARTING,
                "not starting",
            ) {
                state.copy(phase = FloatingAsaPhase.HIDDEN, banner = FloatingAsaBanner.NONE, failureReason = null)
            }
            FloatingAsaEvent.WindowAttached -> if (shouldShowBubble(state)) {
                FloatingAsaTransition.Moved(state.copy(phase = FloatingAsaPhase.SHOWN))
            } else {
                FloatingAsaTransition.Ignored(state, "window cannot be shown")
            }
            FloatingAsaEvent.WindowDetached -> onlyFrom(state, FloatingAsaPhase.SHOWN, "window already hidden") {
                state.copy(phase = FloatingAsaPhase.HIDDEN)
            }
            FloatingAsaEvent.AppForeground -> flags(
                state,
                appForeground = true,
                userHidden = false,
            )
            FloatingAsaEvent.AppBackground -> flags(state, appForeground = false)
            FloatingAsaEvent.UserHide -> when (state.phase) {
                FloatingAsaPhase.SHOWN, FloatingAsaPhase.HIDDEN ->
                    FloatingAsaTransition.Moved(settle(state.copy(userHidden = true)))
                else -> FloatingAsaTransition.Ignored(state, "not showing")
            }
            FloatingAsaEvent.UserShow -> when (state.phase) {
                FloatingAsaPhase.SHOWN, FloatingAsaPhase.HIDDEN ->
                    FloatingAsaTransition.Moved(settle(state.copy(userHidden = false)))
                else -> FloatingAsaTransition.Ignored(state, "not showing")
            }
            FloatingAsaEvent.UserClose -> close(state)
            FloatingAsaEvent.PermissionRevoked -> revoked(state)
            FloatingAsaEvent.ScreenOff -> flags(state, screenOff = true)
            FloatingAsaEvent.UserPresent -> flags(state, screenOff = false)
            FloatingAsaEvent.ServiceKilled -> killed(state)
            is FloatingAsaEvent.StartFailed -> failed(state, event.reason)
        }

    private fun enable(state: FloatingAsaState): FloatingAsaTransition =
        when (state.phase) {
            FloatingAsaPhase.OFF, FloatingAsaPhase.REVOKED, FloatingAsaPhase.FAILED ->
                FloatingAsaTransition.Moved(
                    state.copy(
                        phase = FloatingAsaPhase.NEEDS_CONSENT,
                        userHidden = false,
                        failureReason = null,
                        banner = FloatingAsaBanner.NONE,
                    ),
                )
            else -> FloatingAsaTransition.Ignored(state, "already enabled")
        }

    private fun close(state: FloatingAsaState): FloatingAsaTransition {
        if (state.phase == FloatingAsaPhase.OFF) {
            return FloatingAsaTransition.Ignored(state, "already off")
        }
        return FloatingAsaTransition.Moved(
            state.copy(
                phase = FloatingAsaPhase.OFF,
                userHidden = false,
                failureReason = null,
                banner = FloatingAsaBanner.NONE,
            ),
        )
    }

    private fun revoked(state: FloatingAsaState): FloatingAsaTransition {
        if (state.phase == FloatingAsaPhase.REVOKED) {
            return FloatingAsaTransition.Ignored(state, "already revoked")
        }
        return FloatingAsaTransition.Moved(
            state.copy(
                phase = FloatingAsaPhase.REVOKED,
                userHidden = false,
                failureReason = null,
                banner = FloatingAsaBanner.REVOKED,
            ),
        )
    }

    private fun failed(state: FloatingAsaState, reason: String): FloatingAsaTransition {
        if (state.phase != FloatingAsaPhase.STARTING && state.phase != FloatingAsaPhase.SHOWN &&
            state.phase != FloatingAsaPhase.HIDDEN
        ) {
            return FloatingAsaTransition.Ignored(state, "no active session")
        }
        return FloatingAsaTransition.Moved(
            state.copy(
                phase = FloatingAsaPhase.FAILED,
                failureReason = reason,
                banner = FloatingAsaBanner.START_FAILED,
            ),
        )
    }

    private fun killed(state: FloatingAsaState): FloatingAsaTransition =
        when (state.phase) {
            FloatingAsaPhase.STARTING, FloatingAsaPhase.SHOWN, FloatingAsaPhase.HIDDEN ->
                FloatingAsaTransition.Moved(
                    state.copy(
                        phase = FloatingAsaPhase.OFF,
                        userHidden = false,
                        failureReason = null,
                        banner = FloatingAsaBanner.NONE,
                    ),
                )
            FloatingAsaPhase.REVOKED, FloatingAsaPhase.FAILED -> FloatingAsaTransition.Moved(state)
            else -> FloatingAsaTransition.Ignored(state, "not running")
        }

    private fun flags(
        state: FloatingAsaState,
        appForeground: Boolean = state.appForeground,
        screenOff: Boolean = state.screenOff,
        userHidden: Boolean = state.userHidden,
    ): FloatingAsaTransition = FloatingAsaTransition.Moved(
        settle(
            state.copy(
                appForeground = appForeground,
                screenOff = screenOff,
                userHidden = userHidden,
            ),
        ),
    )

    private fun settle(state: FloatingAsaState): FloatingAsaState {
        if (state.phase == FloatingAsaPhase.SHOWN && !shouldShowBubble(state)) {
            return state.copy(phase = FloatingAsaPhase.HIDDEN)
        }
        return state
    }

    private fun onlyFrom(
        state: FloatingAsaState,
        phase: FloatingAsaPhase,
        reason: String,
        next: () -> FloatingAsaState,
    ): FloatingAsaTransition =
        if (state.phase == phase) {
            FloatingAsaTransition.Moved(next())
        } else {
            FloatingAsaTransition.Ignored(state, reason)
        }
}
