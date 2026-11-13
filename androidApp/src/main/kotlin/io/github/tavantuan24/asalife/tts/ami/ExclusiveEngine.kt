package io.github.tavantuan24.asalife.tts.ami

import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * One engine at a time, used by one caller at a time.
 *
 * ORT sessions must never be closed while a run is in flight (the native
 * session is freed under the running thread: SIGSEGV inside
 * libonnxruntime, the 1c54e9d crash), and the XNNPACK kernels and the
 * engine's reusable input buffers are not safe for two runs at once. So
 * every use (synthesize, warmup) and every close or swap to another pack
 * holds [runLock] for its whole duration. [closeIfIdle] never blocks (it is
 * called on the main thread): when the engine is busy it asks the current
 * user to close it when done. A closed engine is dropped, and the next use
 * opens a fresh one, so no tensor or cache from a dead session is reused.
 */
internal class ExclusiveEngine<K : Any, E : Any>(
    private val open: (K) -> E,
    private val closeEngine: (E) -> Unit,
) {
    private val runLock = ReentrantLock(true)
    private val closeRequested = AtomicBoolean(false)

    @Volatile private var engine: E? = null
    @Volatile private var openKey: K? = null

    /** Runs [block] alone on the engine for [key], opening or swapping it first. A pending idle-close is cancelled. */
    fun <T> run(key: K, block: (E) -> T): T = runLock.withLock {
        closeRequested.set(false)
        try {
            block(engineFor(key))
        } finally {
            closeIfRequested()
        }
    }

    /** Like [run], but does nothing (returns null) when a close is pending: a preload must not undo a release. */
    fun <T> runUnlessClosing(key: K, block: (E) -> T): T? = runLock.withLock {
        if (closeRequested.get()) {
            closeIfRequested()
            return null
        }
        try {
            block(engineFor(key))
        } finally {
            closeIfRequested()
        }
    }

    fun isOpen(key: K): Boolean = engine != null && openKey == key

    /** Closes now when nobody is using the engine; otherwise the current user closes it when done. Never blocks. */
    fun closeIfIdle() {
        if (runLock.tryLock()) {
            try {
                closeRequested.set(false)
                closeLocked()
            } finally {
                runLock.unlock()
            }
        } else {
            closeRequested.set(true)
        }
    }

    /** Waits for the current use to finish, then closes. */
    fun close() {
        runLock.withLock {
            closeRequested.set(false)
            closeLocked()
        }
    }

    private fun engineFor(key: K): E {
        val current = engine
        if (current != null && openKey == key) return current
        closeLocked()
        return open(key).also {
            engine = it
            openKey = key
        }
    }

    private fun closeIfRequested() {
        if (closeRequested.getAndSet(false)) closeLocked()
    }

    private fun closeLocked() {
        val current = engine ?: return
        engine = null
        openKey = null
        runCatching { closeEngine(current) }
    }
}
