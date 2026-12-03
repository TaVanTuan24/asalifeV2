package io.github.tavantuan24.asalife.overlay

import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaEvent
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaPhase
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class)
class ForegroundVisibilityTest {
    @Test
    fun processStartHides_processStopShows_andAManualHideStaysHidden() {
        val app = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
        val hub = app.floatingAsaHub
        hub.reset()
        val visibility = FloatingAsaForegroundController(hub)
        hub.reduce(FloatingAsaEvent.UserEnable)
        hub.reduce(FloatingAsaEvent.ConsentGranted)
        hub.reduce(FloatingAsaEvent.ServiceStarted)
        hub.reduce(FloatingAsaEvent.WindowAttached)
        assertEquals(FloatingAsaPhase.SHOWN, hub.state.value.phase)
        visibility.onProcessStart()
        assertFalse(visibility.shouldAttach(permitted = true))
        visibility.onProcessStop()
        assertTrue(visibility.shouldAttach(permitted = true))
        assertEquals(FloatingAsaPhase.HIDDEN, hub.state.value.phase)
        hub.reduce(FloatingAsaEvent.WindowAttached)
        assertEquals(FloatingAsaPhase.SHOWN, hub.state.value.phase)
        visibility.onUserHide()
        visibility.onProcessStop()
        assertFalse(visibility.shouldAttach(permitted = true))
        assertEquals(FloatingAsaPhase.HIDDEN, hub.state.value.phase)
        visibility.onProcessStart()
        visibility.onProcessStop()
        assertTrue(visibility.shouldAttach(permitted = true))
    }
}
