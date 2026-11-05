package io.github.tavantuan24.asalife.overlay

import io.github.tavantuan24.asalife.domain.overlay.BubbleQuickAction
import io.github.tavantuan24.asalife.domain.overlay.BubbleQuickActions
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaGreeting
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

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
}
