package io.github.tavantuan24.asalife

import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.assertTrue
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class)
class DatabaseShutdownTest {
    @Test
    fun deleteDatabaseDir_doesNotLeakClosedPoolIntoTheNextIdle() {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        val database = app.ownedContainer.database
        val started = CountDownLatch(1)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        scope.launch {
            started.countDown()
            while (isActive) {
                database.profileDao().findProfile()
            }
        }
        assertTrue(started.await(5, TimeUnit.SECONDS))
        app.deleteDatabaseDir()
        scope.cancel()
        ShadowLooper.idleMainLooper(100, TimeUnit.MILLISECONDS)
    }

    @Test
    fun observeSound_closeDuringQuery_doesNotCrashNativeSqlite() {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        repeat(8) {
            val database = app.ownedContainer.database
            val userId = runBlocking { database.profileDao().findProfile()!!.id }
            val started = CountDownLatch(4)
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            repeat(4) {
                scope.launch {
                    started.countDown()
                    while (isActive) {
                        try {
                            database.settingsDao().observeSound(userId).first()
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Throwable) {
                            break
                        }
                    }
                }
            }
            assertTrue(started.await(5, TimeUnit.SECONDS))
            app.deleteDatabaseDir()
            scope.cancel()
            runBlocking { withTimeout(5_000) { scope.coroutineContext[Job]!!.join() } }
        }
        assertTrue(runBlocking { app.ownedContainer.database.profileDao().findProfile() != null })
    }
}
