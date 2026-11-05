package io.github.tavantuan24.asalife.live2d

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Wait budget and flags for dropping a Live2D window and stopping its GL thread.
 *
 * The main thread waits at most [releaseWaitMs] in total for the whole release.
 * A second [shutdownAndWait] does not wait. [isStopped] becomes true only when
 * the render thread has exited. If a drop times out, the SurfaceTexture stays
 * owned by [retainUntilDropped] until the GL thread has destroyed the EGL
 * window and then runs that release.
 */
internal class Live2DReleaseCoordinator(
    private val releaseWaitMs: Long = RELEASE_WAIT_MS,
    private val nanoTime: () -> Long = System::nanoTime,
    private val awaitLatch: (CountDownLatch, Long) -> Boolean = { latch, waitMs ->
        if (waitMs <= 0L) latch.count == 0L else latch.await(waitMs, TimeUnit.MILLISECONDS)
    },
) {
    private val lock = Any()
    private var dropSurface = false
    private var dropLatch: CountDownLatch? = null
    private var dropSettled = false
    private var quit = false
    private var shutdownLatch: CountDownLatch? = null
    private var shutdownWaitConsumed = false
    private var stopped = false
    private var budgetDeadlineNanos = UNSET
    private var deferredRelease: (() -> Unit)? = null

    fun isStopped(): Boolean = synchronized(lock) { stopped }

    fun isQuit(): Boolean = synchronized(lock) { quit }

    fun pollAction(): ReleaseAction? = synchronized(lock) {
        if (quit) return ReleaseAction.QUIT
        if (dropSurface) return ReleaseAction.DROP_WINDOW
        null
    }

    /**
     * Asks the GL thread to destroy the current window.
     * True only after that drop has finished or the thread has exited.
     */
    fun dropWindowAndWait(wake: () -> Unit = {}): Boolean {
        val latch = synchronized(lock) {
            if (stopped) return true
            dropSurface = true
            dropSettled = false
            CountDownLatch(1).also { dropLatch = it }
        }
        wake()
        awaitWithinBudget(latch)
        return synchronized(lock) { stopped || dropSettled }
    }

    /**
     * False means this coordinator now owns [release] and will run it after the
     * window is destroyed. True means the drop already finished, so the caller
     * may let the framework release the texture.
     */
    fun retainUntilDropped(release: () -> Unit): Boolean = synchronized(lock) {
        if (stopped || dropSettled) return true
        deferredRelease = release
        false
    }

    /**
     * Requests thread exit. The second call returns without waiting.
     * A call on the render thread never waits, so it cannot deadlock.
     */
    fun shutdownAndWait(onRenderThread: Boolean, wake: () -> Unit = {}): Boolean {
        val latch = synchronized(lock) {
            if (stopped || shutdownWaitConsumed) return stopped
            quit = true
            if (!onRenderThread) shutdownWaitConsumed = true
            shutdownLatch ?: CountDownLatch(1).also { shutdownLatch = it }
        }
        wake()
        if (onRenderThread) return false
        awaitWithinBudget(latch)
        return synchronized(lock) { stopped }
    }

    /** GL thread, after the EGL window is destroyed. */
    fun onWindowDestroyed() {
        val release = synchronized(lock) {
            dropSurface = false
            dropSettled = true
            dropLatch?.countDown()
            dropLatch = null
            takeRelease()
        }
        runCatching { release?.invoke() }
    }

    /** GL thread, once [run] has left its loop and released EGL. */
    fun onThreadExited() {
        val release = synchronized(lock) {
            stopped = true
            quit = false
            dropSurface = false
            dropSettled = true
            dropLatch?.countDown()
            dropLatch = null
            shutdownLatch?.countDown()
            shutdownLatch = null
            takeRelease()
        }
        runCatching { release?.invoke() }
    }

    private fun takeRelease(): (() -> Unit)? {
        val pending = deferredRelease
        deferredRelease = null
        return pending
    }

    private fun awaitWithinBudget(latch: CountDownLatch): Boolean {
        val waitMs = synchronized(lock) { remainingMs() }
        return awaitLatch(latch, waitMs)
    }

    private fun remainingMs(): Long {
        val now = nanoTime()
        if (budgetDeadlineNanos == UNSET) {
            budgetDeadlineNanos = now + releaseWaitMs.coerceAtLeast(0L) * 1_000_000L
        }
        val remainNs = budgetDeadlineNanos - now
        if (remainNs <= 0L) return 0L
        return remainNs / 1_000_000L
    }

    private companion object {
        const val UNSET = Long.MIN_VALUE
    }
}

internal enum class ReleaseAction { DROP_WINDOW, QUIT }

internal const val RELEASE_WAIT_MS = 500L
