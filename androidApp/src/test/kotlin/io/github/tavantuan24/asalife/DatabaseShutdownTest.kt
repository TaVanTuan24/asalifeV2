package io.github.tavantuan24.asalife

import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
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
}
