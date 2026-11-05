package io.github.tavantuan24.asalife.feature.overlay

import io.github.tavantuan24.asalife.domain.model.HomeSnapshot
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.domain.overlay.BubbleEdge
import io.github.tavantuan24.asalife.domain.overlay.BubbleSize
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaPhase
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaState
import io.github.tavantuan24.asalife.domain.repository.OverlayPreferences
import io.github.tavantuan24.asalife.domain.repository.OverlayPreferencesRepository
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.platform.OverlayController
import io.github.tavantuan24.asalife.platform.OverlayPermissionMonitor
import io.github.tavantuan24.asalife.platform.OverlayPermissionSnapshot
import io.github.tavantuan24.asalife.platform.OverlayResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class FloatingAsaViewModelTest {
    @Test
    fun toggleWithoutPermission_opensConsentOnce_andLaterKeepsTheBubbleOff() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val harness = Harness(canDraw = false, notifications = true)
            val viewModel = harness.viewModel()
            advanceUntilIdle()
            viewModel.onToggle(true)
            advanceUntilIdle()
            assertEquals(1, harness.consentOpens)
            assertTrue(viewModel.state.value.awaitingConsent)
            assertFalse(viewModel.state.value.enabled)
            assertEquals(false, harness.preferences.enabled)
            viewModel.onConsentLater()
            advanceUntilIdle()
            assertFalse(viewModel.state.value.awaitingConsent)
            assertTrue(viewModel.state.value.missingPermission)
            viewModel.onResume()
            advanceUntilIdle()
            assertEquals(1, harness.consentOpens)
            assertEquals(0, harness.notificationRequests)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun returningWithPermission_enablesTheBubble_andADeniedNotificationStillLeavesItOn() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val harness = Harness(canDraw = false, notifications = false)
            val viewModel = harness.viewModel()
            advanceUntilIdle()
            viewModel.onToggle(true)
            advanceUntilIdle()
            harness.canDraw = true
            viewModel.onResume()
            advanceUntilIdle()
            assertTrue(viewModel.state.value.enabled)
            assertTrue(harness.preferences.enabled)
            assertEquals(1, harness.notificationRequests)
            assertTrue(viewModel.state.value.notificationsBlocked)
            assertEquals(FloatingAsaPhase.SHOWN, harness.overlay.states.value.phase)
            viewModel.onResume()
            advanceUntilIdle()
            assertEquals(1, harness.notificationRequests)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun close_setsThePreferenceOff() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val harness = Harness(canDraw = true, notifications = true)
            val viewModel = harness.viewModel()
            advanceUntilIdle()
            viewModel.onToggle(true)
            advanceUntilIdle()
            viewModel.onToggle(false)
            advanceUntilIdle()
            assertFalse(harness.preferences.enabled)
            assertEquals(FloatingAsaPhase.OFF, harness.overlay.states.value.phase)
        } finally {
            Dispatchers.resetMain()
        }
    }
}

private class Harness(
    var canDraw: Boolean,
    var notifications: Boolean,
) {
    var preferences = OverlayPreferences()
    var consentOpens = 0
    var notificationRequests = 0
    val overlay = FakeOverlay()
    private val stored = MutableStateFlow(preferences)

    fun viewModel(): FloatingAsaViewModel = FloatingAsaViewModel(
        profiles = object : ProfileRepository {
            override suspend fun initialize(): UserProfile = UserProfile("user", "Bạn", "UNSET", 0L)
            override fun observeHome(): Flow<HomeSnapshot?> = MutableStateFlow(null)
        },
        preferences = object : OverlayPreferencesRepository {
            override fun observe(userId: String): Flow<OverlayPreferences> = stored
            override suspend fun read(userId: String): OverlayPreferences = preferences
            override suspend fun setEnabled(userId: String, enabled: Boolean) {
                preferences = preferences.copy(enabled = enabled)
                stored.value = preferences
            }
            override suspend fun setPlacement(
                userId: String,
                size: BubbleSize,
                xFraction: Float,
                yFraction: Float,
            ) {
                preferences = preferences.copy(size = size, xFraction = xFraction, yFraction = yFraction)
                stored.value = preferences
            }
        },
        overlay = overlay.also { it.permitted = { canDraw } },
        permissions = object : OverlayPermissionMonitor {
            override fun current(): OverlayPermissionSnapshot = OverlayPermissionSnapshot(canDraw, notifications)
            override fun openOverlaySettings() = Unit
            override fun requestNotifications() {
                notificationRequests += 1
            }
        },
    ).also { model ->
        // Count consent navigation separately from the machine.
        CoroutineScope(Dispatchers.Unconfined).launch {
            model.openConsent.collect { consentOpens += 1 }
        }
    }
}

private class FakeOverlay : OverlayController {
    var permitted: () -> Boolean = { true }
    val states = MutableStateFlow(FloatingAsaState())
    override fun isAvailable(): Boolean = true
    override fun state(): Flow<FloatingAsaState> = states
    override suspend fun enable(): OverlayResult {
        if (!permitted()) {
            states.value = FloatingAsaState(phase = FloatingAsaPhase.NEEDS_CONSENT)
            return OverlayResult.MissingConsent
        }
        states.value = FloatingAsaState(phase = FloatingAsaPhase.SHOWN)
        return OverlayResult.Success
    }
    override suspend fun disable() {
        states.value = FloatingAsaState()
    }
}
