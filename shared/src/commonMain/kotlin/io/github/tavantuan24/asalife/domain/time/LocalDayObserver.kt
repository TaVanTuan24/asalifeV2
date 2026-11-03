package io.github.tavantuan24.asalife.domain.time

import io.github.tavantuan24.asalife.domain.usecase.DailyQuestPolicy
import kotlin.coroutines.coroutineContext
import kotlin.time.Instant
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.selects.select

class LocalDayObserver(
    private val time: TimeEnvironment,
) {
    fun nextLocalMidnight(snapshot: TimeSnapshot): Instant = DailyQuestPolicy.nextLocalMidnight(snapshot)

    fun observe(refreshEvents: Flow<Unit>): Flow<TimeSnapshot> = flow {
        while (coroutineContext.isActive) {
            val snapshot = time.snapshot()
            emit(snapshot)
            val midnight = nextLocalMidnight(snapshot)
            val millis = (midnight - time.clock.now()).inWholeMilliseconds
            if (millis > 0) {
                awaitDelayOrRefresh(millis, refreshEvents)
            }
        }
    }

    private suspend fun awaitDelayOrRefresh(millis: Long, refreshEvents: Flow<Unit>) {
        coroutineScope {
            val refresh = async { refreshEvents.first() }
            val wait = async { delay(millis) }
            select {
                refresh.onAwait { wait.cancel() }
                wait.onAwait { refresh.cancel() }
            }
        }
    }
}
