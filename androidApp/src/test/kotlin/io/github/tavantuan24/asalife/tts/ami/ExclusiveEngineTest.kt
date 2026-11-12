package io.github.tavantuan24.asalife.tts.ami

import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertTrue
import org.junit.Test

class ExclusiveEngineTest {
    private class FakeEngine(val id: Int, val key: String) {
        @Volatile var closed = false
        var warm = false
        val caches = ArrayList<String>()
    }

    private val active = AtomicInteger(0)
    private val maxActive = AtomicInteger(0)
    private val opened = AtomicInteger(0)
    private val errors = Collections.synchronizedList(ArrayList<String>())

    private fun gate() = ExclusiveEngine<String, FakeEngine>(
        open = { key -> FakeEngine(opened.incrementAndGet(), key) },
        closeEngine = { engine ->
            if (active.get() != 0) errors += "closed while a run was in flight"
            engine.closed = true
        },
    )

    /** Stands in for an ORT run: fails the test if it overlaps another run or touches a closed engine. */
    private fun fakeRun(engine: FakeEngine, millis: Long = 2) {
        val now = active.incrementAndGet()
        maxActive.accumulateAndGet(now) { a, b -> maxOf(a, b) }
        if (engine.closed) errors += "run on a closed engine ${engine.id}"
        Thread.sleep(millis)
        if (engine.closed) errors += "engine ${engine.id} closed during the run"
        active.decrementAndGet()
    }

    @Test
    fun runsNeverOverlap_andNeverMeetAClose() {
        val gate = gate()
        val pool = Executors.newFixedThreadPool(8)
        val start = CountDownLatch(1)
        repeat(200) { index ->
            pool.execute {
                start.await()
                when (index % 5) {
                    0 -> gate.run("v1") { fakeRun(it) }                    // synthesize
                    1 -> gate.runUnlessClosing("v1") { fakeRun(it) }       // preload warmup
                    2 -> gate.closeIfIdle()                                // background release / trim
                    3 -> gate.close()                                      // voice switch
                    else -> gate.run("fast") { fakeRun(it) }               // other pack: swap
                }
            }
        }
        start.countDown()
        pool.shutdown()
        assertTrue(pool.awaitTermination(30, TimeUnit.SECONDS))
        assertEquals(emptyList(), errors.toList())
        assertEquals(1, maxActive.get())
    }

    @Test
    fun concurrentPreloadAndSynthesize_areSerialized() {
        val gate = gate()
        val order = Collections.synchronizedList(ArrayList<String>())
        val inWarmup = CountDownLatch(1)
        val preload = Thread {
            gate.runUnlessClosing("v1") { engine ->
                order += "warmup-start"
                inWarmup.countDown()
                fakeRun(engine, 50)
                engine.warm = true
                order += "warmup-end"
            }
        }
        preload.start()
        assertTrue(inWarmup.await(2, TimeUnit.SECONDS))
        gate.run("v1") { engine ->
            order += "speak"
            assertTrue(engine.warm)
            fakeRun(engine)
        }
        preload.join()
        assertEquals(listOf("warmup-start", "warmup-end", "speak"), order.toList())
    }

    @Test
    fun closeIfIdle_whileBusy_closesWhenTheRunEnds_andTheNextRunStartsClean() {
        val gate = gate()
        var first: FakeEngine? = null
        val running = CountDownLatch(1)
        val release = CountDownLatch(1)
        val worker = Thread {
            gate.run("v1") { engine ->
                first = engine
                engine.caches += "kv"
                running.countDown()
                release.await(2, TimeUnit.SECONDS)
                fakeRun(engine)
            }
        }
        worker.start()
        assertTrue(running.await(2, TimeUnit.SECONDS))
        gate.closeIfIdle() // must not block and must not close under the run
        assertFalse(first!!.closed)
        release.countDown()
        worker.join()
        assertTrue(first!!.closed)
        assertFalse(gate.isOpen("v1"))
        gate.run("v1") { engine ->
            assertNotSame(first, engine)
            assertTrue(engine.caches.isEmpty())
            assertFalse(engine.warm)
        }
        assertEquals(emptyList(), errors.toList())
    }

    @Test
    fun closeIfIdle_whenIdle_closesAtOnce_andWarmupAfterReloadStartsClean() {
        val gate = gate()
        var first: FakeEngine? = null
        gate.runUnlessClosing("v1") { first = it; it.warm = true }
        gate.closeIfIdle()
        assertTrue(first!!.closed)
        assertFalse(gate.isOpen("v1"))
        val warmed = gate.runUnlessClosing("v1") { engine ->
            assertNotSame(first, engine)
            assertFalse(engine.warm)
            engine.warm = true
            "warmed"
        }
        assertEquals("warmed", warmed)
        assertEquals(2, opened.get())
    }

    @Test
    fun swappingPacks_closesTheOldEngineFirst() {
        val gate = gate()
        var v1: FakeEngine? = null
        gate.run("v1") { v1 = it }
        gate.run("fast") { engine ->
            assertTrue(v1!!.closed)
            assertEquals("fast", engine.key)
        }
        assertTrue(gate.isOpen("fast"))
        assertFalse(gate.isOpen("v1"))
    }

    @Test
    fun failedOpen_leavesNothingOpen_andThrowsToTheCaller() {
        val gate = ExclusiveEngine<String, FakeEngine>(open = { throw IllegalStateException("bad pack") }, closeEngine = {})
        val result = runCatching { gate.run("v1") { } }
        assertTrue(result.isFailure)
        assertFalse(gate.isOpen("v1"))
    }
}
