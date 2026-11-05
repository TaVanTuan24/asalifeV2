package io.github.tavantuan24.asalife.overlay

import android.content.Intent
import android.os.Looper
import io.github.tavantuan24.asalife.alarm.AlarmEventReceiver
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class)
class NoBubbleAutoStartTest {
    @Test
    fun bootAndPackageReplaced_doNotStartTheBubbleEvenWhenItIsEnabled() = runBlocking {
        val app = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
        val profile = app.ownedContainer.profileRepository.initialize()
        app.ownedContainer.overlayPreferences.setEnabled(profile.id, true)
        val shadow = shadowOf(app)
        listOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
        ).forEach { action ->
            AlarmEventReceiver().onReceive(app, Intent(action))
            shadowOf(Looper.getMainLooper()).idle()
        }
        val started = generateSequence { shadow.nextStartedService }.toList()
        assertTrue(started.none { it.component?.className == FloatingAsaService::class.java.name })
    }
}
