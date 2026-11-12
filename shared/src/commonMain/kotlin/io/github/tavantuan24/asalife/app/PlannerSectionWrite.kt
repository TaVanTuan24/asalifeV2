package io.github.tavantuan24.asalife.app

import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Saves the chosen Planner section. Leaving Planner cancels the composition scope, so the write runs
 * NonCancellable: otherwise the old choice could come back next time. Returns false when the save failed.
 */
internal suspend fun persistPlannerSection(writes: Mutex, save: suspend () -> Unit): Boolean =
    withContext(NonCancellable) {
        writes.withLock {
            try {
                save()
                true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                false
            }
        }
    }
