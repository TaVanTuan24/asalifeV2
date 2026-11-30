package io.github.tavantuan24.asalife

import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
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
        runBlocking { database.profileDao().findProfile() }
        val driver = assertNotNull(app.hostDriver)
        val events = Collections.synchronizedList(mutableListOf<String>())
        val held = CountDownLatch(1)
        val release = CountDownLatch(1)
        // Hold every statement once the app's own collectors start querying.
        driver.beforeStep = {
            if (held.count > 0L) events += "query held"
            held.countDown()
            release.await(10, TimeUnit.SECONDS)
        }
        driver.afterStep = { events += "query done" }
        app.startUnlockedWork()
        assertTrue(held.await(5, TimeUnit.SECONDS), "an app-owned collector queries")
        val observer = assertNotNull(app.reminderObserver)
        // Room already waits for a statement in flight; the owned job itself must also be over.
        val runningAtClose = Collections.synchronizedList(mutableListOf<Boolean>())
        driver.onClose = {
            runningAtClose += !observer.isCompleted
            events += "closed"
        }
        val releaser = thread(name = "release-held-query") {
            // Close must cancel the collector first and then wait for its query: the pool stays open.
            val deadline = System.nanoTime() + 5_000_000_000L
            while (!observer.isCancelled && System.nanoTime() < deadline) Thread.yield()
            events += if (observer.isCancelled && "closed" !in events) "released while open" else "close did not wait"
            release.countDown()
        }
        events += "close requested"
        app.deleteDatabaseDir()
        releaser.join(10_000)

        assertTrue(runningAtClose.isNotEmpty() && runningAtClose.none { it }, "the reminder collector was still running at close: $runningAtClose")
        val order = events.filter { it != "query done" }
        assertEquals(listOf("query held", "close requested", "released while open", "closed"), order.distinct().take(4), events.toString())
        assertTrue(events.lastIndexOf("query done") < events.indexOf("closed"), "a query ran after close: $events")
        // Nothing failed behind the test's back: no closed-pool work is left on the main looper.
        ShadowLooper.idleMainLooper(100, TimeUnit.MILLISECONDS)
        // A query after disposal reaches its caller as a failure instead of being absorbed.
        assertFailsWith<Throwable> { runBlocking { database.profileDao().findProfile() } }
    }
}
