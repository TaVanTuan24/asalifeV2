package io.github.tavantuan24.asalife.domain.overlay

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class FloatingAsaStateMachineTest {
    @Test
    fun enableConsentAndService_showTheBubble() {
        var state = FloatingAsaState()
        state = move(state, FloatingAsaEvent.UserEnable)
        assertEquals(FloatingAsaPhase.NEEDS_CONSENT, state.phase)
        state = move(state, FloatingAsaEvent.ConsentGranted)
        assertEquals(FloatingAsaPhase.STARTING, state.phase)
        state = move(state, FloatingAsaEvent.ServiceStarted)
        assertEquals(FloatingAsaPhase.HIDDEN, state.phase)
        state = move(state, FloatingAsaEvent.WindowAttached)
        assertEquals(FloatingAsaPhase.SHOWN, state.phase)
        assertTrue(FloatingAsaStateMachine.shouldShowBubble(state))
    }

    @Test
    fun consentDenied_returnsOffWithAMissingPermissionBanner() {
        val waiting = move(FloatingAsaState(), FloatingAsaEvent.UserEnable)
        val denied = move(waiting, FloatingAsaEvent.ConsentDenied)
        assertEquals(FloatingAsaPhase.OFF, denied.phase)
        assertEquals(FloatingAsaBanner.MISSING_PERMISSION, denied.banner)
    }

    @Test
    fun foregroundHide_screenOff_andManualHide_restoreOnlyWhenEachReasonClears() {
        var state = shown()
        state = move(state, FloatingAsaEvent.AppForeground)
        assertEquals(FloatingAsaPhase.HIDDEN, state.phase)
        assertEquals(false, state.userHidden)
        state = move(state, FloatingAsaEvent.AppBackground)
        assertEquals(FloatingAsaPhase.HIDDEN, state.phase)
        assertTrue(FloatingAsaStateMachine.shouldShowBubble(state))
        state = move(state, FloatingAsaEvent.WindowAttached)
        assertEquals(FloatingAsaPhase.SHOWN, state.phase)

        state = move(state, FloatingAsaEvent.ScreenOff)
        assertEquals(FloatingAsaPhase.HIDDEN, state.phase)
        state = move(state, FloatingAsaEvent.UserPresent)
        assertEquals(FloatingAsaPhase.HIDDEN, state.phase)
        assertTrue(FloatingAsaStateMachine.shouldShowBubble(state))
        state = move(state, FloatingAsaEvent.WindowAttached)
        assertEquals(FloatingAsaPhase.SHOWN, state.phase)

        state = move(state, FloatingAsaEvent.UserHide)
        assertEquals(FloatingAsaPhase.HIDDEN, state.phase)
        state = move(state, FloatingAsaEvent.AppBackground)
        assertEquals(FloatingAsaPhase.HIDDEN, state.phase)
        state = move(state, FloatingAsaEvent.UserShow)
        assertEquals(FloatingAsaPhase.HIDDEN, state.phase)
        assertTrue(FloatingAsaStateMachine.shouldShowBubble(state))
        state = move(state, FloatingAsaEvent.WindowAttached)
        assertEquals(FloatingAsaPhase.SHOWN, state.phase)
    }

    @Test
    fun openingTheApp_clearsAManualHide_andShowsAgainOnBackground() {
        var state = move(shown(), FloatingAsaEvent.UserHide)
        state = move(state, FloatingAsaEvent.AppForeground)
        assertEquals(FloatingAsaPhase.HIDDEN, state.phase)
        assertEquals(false, state.userHidden)
        state = move(state, FloatingAsaEvent.AppBackground)
        assertEquals(FloatingAsaPhase.HIDDEN, state.phase)
        assertTrue(FloatingAsaStateMachine.shouldShowBubble(state))
        state = move(state, FloatingAsaEvent.WindowAttached)
        assertEquals(FloatingAsaPhase.SHOWN, state.phase)
    }

    @Test
    fun serviceStartedWhileForegroundOrScreenOff_staysHidden() {
        val foreground = move(
            move(move(FloatingAsaState(), FloatingAsaEvent.AppForeground), FloatingAsaEvent.UserEnable),
            FloatingAsaEvent.ConsentGranted,
        )
        assertEquals(FloatingAsaPhase.HIDDEN, move(foreground, FloatingAsaEvent.ServiceStarted).phase)
        val dark = move(
            move(move(FloatingAsaState(), FloatingAsaEvent.ScreenOff), FloatingAsaEvent.UserEnable),
            FloatingAsaEvent.ConsentGranted,
        )
        val started = move(dark, FloatingAsaEvent.ServiceStarted)
        assertEquals(FloatingAsaPhase.HIDDEN, started.phase)
        val unlocked = move(started, FloatingAsaEvent.UserPresent)
        assertEquals(FloatingAsaPhase.HIDDEN, unlocked.phase)
        assertTrue(FloatingAsaStateMachine.shouldShowBubble(unlocked))
    }

    @Test
    fun userClose_stopsFromEveryActivePhase() {
        val phases = listOf(
            shown(),
            move(shown(), FloatingAsaEvent.UserHide),
            move(FloatingAsaState(), FloatingAsaEvent.UserEnable),
            move(move(FloatingAsaState(), FloatingAsaEvent.UserEnable), FloatingAsaEvent.ConsentGranted),
            move(FloatingAsaState(), FloatingAsaEvent.PermissionRevoked),
            move(
                move(move(FloatingAsaState(), FloatingAsaEvent.UserEnable), FloatingAsaEvent.ConsentGranted),
                FloatingAsaEvent.StartFailed("blocked"),
            ),
        )
        phases.forEach { state ->
            val closed = move(state, FloatingAsaEvent.UserClose)
            assertEquals(FloatingAsaPhase.OFF, closed.phase)
            assertEquals(FloatingAsaBanner.NONE, closed.banner)
            assertEquals(false, closed.userHidden)
        }
    }

    @Test
    fun permissionRevoked_andStartFailed_areSafeTerminals() {
        val revoked = move(shown(), FloatingAsaEvent.PermissionRevoked)
        assertEquals(FloatingAsaPhase.REVOKED, revoked.phase)
        assertEquals(FloatingAsaBanner.REVOKED, revoked.banner)
        assertEquals(FloatingAsaPhase.REVOKED, move(revoked, FloatingAsaEvent.ServiceKilled).phase)
        val retry = move(revoked, FloatingAsaEvent.UserEnable)
        assertEquals(FloatingAsaPhase.NEEDS_CONSENT, retry.phase)
        assertEquals(FloatingAsaBanner.NONE, retry.banner)

        val starting = move(move(FloatingAsaState(), FloatingAsaEvent.UserEnable), FloatingAsaEvent.ConsentGranted)
        val failed = move(starting, FloatingAsaEvent.StartFailed("not allowed"))
        assertEquals(FloatingAsaPhase.FAILED, failed.phase)
        assertEquals("not allowed", failed.failureReason)
        assertEquals(FloatingAsaBanner.START_FAILED, failed.banner)
        assertEquals(FloatingAsaPhase.FAILED, move(shown(), FloatingAsaEvent.StartFailed("window")).phase)
        assertEquals(FloatingAsaPhase.OFF, move(shown(), FloatingAsaEvent.ServiceKilled).phase)
    }

    @Test
    fun outOfOrderEvents_areIgnoredAndLogged() {
        val logs = mutableListOf<String>()
        val off = FloatingAsaState()
        val events = listOf(
            FloatingAsaEvent.ConsentGranted,
            FloatingAsaEvent.ConsentDenied,
            FloatingAsaEvent.ServiceStarted,
            FloatingAsaEvent.WindowAttached,
            FloatingAsaEvent.WindowDetached,
            FloatingAsaEvent.UserHide,
            FloatingAsaEvent.UserShow,
            FloatingAsaEvent.UserClose,
            FloatingAsaEvent.StartFailed("late"),
            FloatingAsaEvent.ServiceKilled,
        )
        events.forEach { event ->
            val transition = FloatingAsaStateMachine.reduce(off, event) { logs += it }
            val ignored = assertIs<FloatingAsaTransition.Ignored>(transition)
            assertEquals(off, ignored.state)
        }
        assertEquals(events.size, logs.size)
        assertTrue(logs.all { it.contains("ignored") })
        val again = FloatingAsaStateMachine.reduce(off, FloatingAsaEvent.ConsentGranted) { logs += it }
        assertEquals(off, again.state)
    }

    @Test
    fun sameInputs_produceTheSameState() {
        val first = sequence()
        val second = sequence()
        assertEquals(first, second)
    }

    private fun sequence(): FloatingAsaState {
        val events = listOf(
            FloatingAsaEvent.ScreenOff,
            FloatingAsaEvent.UserEnable,
            FloatingAsaEvent.ConsentGranted,
            FloatingAsaEvent.ServiceStarted,
            FloatingAsaEvent.UserPresent,
            FloatingAsaEvent.UserHide,
            FloatingAsaEvent.AppForeground,
            FloatingAsaEvent.AppBackground,
            FloatingAsaEvent.UserClose,
        )
        return events.fold(FloatingAsaState()) { state, event -> move(state, event) }
    }

    private fun shown(): FloatingAsaState {
        val starting = move(move(FloatingAsaState(), FloatingAsaEvent.UserEnable), FloatingAsaEvent.ConsentGranted)
        return move(move(starting, FloatingAsaEvent.ServiceStarted), FloatingAsaEvent.WindowAttached)
    }

    private fun move(state: FloatingAsaState, event: FloatingAsaEvent): FloatingAsaState {
        val transition = FloatingAsaStateMachine.reduce(state, event)
        return assertIs<FloatingAsaTransition.Moved>(transition).state
    }
}
