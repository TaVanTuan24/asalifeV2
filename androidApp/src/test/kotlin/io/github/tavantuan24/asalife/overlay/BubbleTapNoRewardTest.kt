package io.github.tavantuan24.asalife.overlay

import android.content.Intent
import android.os.Looper
import io.github.tavantuan24.asalife.domain.overlay.BubbleQuickAction
import io.github.tavantuan24.asalife.domain.overlay.BubbleQuickActions
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaEvent
import io.github.tavantuan24.asalife.feature.overlay.FloatingAsaGreeting
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSettings

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class)
class BubbleTapNoRewardTest {
    @Test
    fun tapsAndQuickActions_doNotChangeWalletTransactionsOrBalance() = runBlocking {
        val app = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
        val profile = app.ownedContainer.profileRepository.initialize()
        val beforeCount = app.ownedContainer.database.walletDao().count()
        val beforeBalance = app.ownedContainer.database.walletDao().balance(profile.id)
        val greeting = FloatingAsaGreeting()
        repeat(12) { greeting.onTap() }
        BubbleQuickAction.entries.forEach { action ->
            BubbleQuickActions.perform(action)
        }
        assertEquals(beforeCount, app.ownedContainer.database.walletDao().count())
        assertEquals(beforeBalance, app.ownedContainer.database.walletDao().balance(profile.id))
    }

    @Test
    fun serviceBubbleTapAndQuickActions_doNotChangeWalletTransactionsOrBalance() {
        runBlocking {
            ShadowSettings.setCanDrawOverlays(true)
            val app = RuntimeEnvironment.getApplication() as TestAsaLifeApplication
            val profile = app.ownedContainer.profileRepository.initialize()
            val beforeCount = app.ownedContainer.database.walletDao().count()
            val beforeBalance = app.ownedContainer.database.walletDao().balance(profile.id)
            app.floatingAsaHub.reset()
            app.floatingAsaHub.reduce(FloatingAsaEvent.UserEnable)
            app.floatingAsaHub.reduce(FloatingAsaEvent.ConsentGranted)
            val controller = Robolectric.buildService(FloatingAsaService::class.java, Intent(app, FloatingAsaService::class.java))
                .create()
            controller.startCommand(0, 1)
            shadowOf(Looper.getMainLooper()).idle()
            val service = controller.get()
            repeat(12) { service.onBubbleTap() }
            BubbleQuickAction.entries.forEach { service.onQuickAction(it) }
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(beforeCount, app.ownedContainer.database.walletDao().count())
            assertEquals(beforeBalance, app.ownedContainer.database.walletDao().balance(profile.id))
            controller.destroy()
        }
    }
}
