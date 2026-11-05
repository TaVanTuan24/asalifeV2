package io.github.tavantuan24.asalife.alarm

import android.content.Context
import android.util.AtomicFile
import io.github.tavantuan24.asalife.app.AppContainer
import io.github.tavantuan24.asalife.domain.alarm.DirectBootCodec
import io.github.tavantuan24.asalife.domain.alarm.DirectBootEvent
import io.github.tavantuan24.asalife.domain.alarm.DirectBootSchedule
import io.github.tavantuan24.asalife.domain.usecase.ApplyDirectBootJournalUseCase
import java.io.File
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * One lock for [publishReschedule](io.github.tavantuan24.asalife.AsaLifeApplication.publishReschedule)
 * and every unlocked [AlarmActions] call. Direct Boot file access uses
 * [DirectBootStore]'s own lock, and that lock is never taken first.
 */
object AlarmCoordination {
    val mutex = Mutex()
}

class DirectBootStore(context: Context) {
    private val atomic = AtomicFile(
        File(context.createDeviceProtectedStorageContext().filesDir, FILE_NAME),
    )

    suspend fun read(): DirectBootSchedule = gate.withLock { readLocked() }

    suspend fun write(schedule: DirectBootSchedule) {
        gate.withLock { writeLocked(schedule) }
    }

    suspend fun update(transform: (DirectBootSchedule) -> DirectBootSchedule): DirectBootSchedule =
        gate.withLock {
            val next = transform(readLocked())
            writeLocked(next)
            next
        }

    private fun readLocked(): DirectBootSchedule {
        if (!atomic.baseFile.exists()) return DirectBootSchedule.empty
        return runCatching { DirectBootCodec.decode(atomic.readFully().decodeToString()) }
            .getOrDefault(DirectBootSchedule.empty)
    }

    private fun writeLocked(schedule: DirectBootSchedule) {
        atomic.baseFile.parentFile?.mkdirs()
        val output = atomic.startWrite()
        try {
            output.write(DirectBootCodec.encode(schedule).encodeToByteArray())
            output.flush()
            atomic.finishWrite(output)
        } catch (error: Exception) {
            atomic.failWrite(output)
            throw error
        }
    }

    companion object {
        private const val FILE_NAME = "direct-boot-alarms.txt"
        private val gate = Mutex()
    }
}

/**
 * Applies the device-protected journal. Callers that already hold
 * [AlarmCoordination.mutex] use [reconcileHoldingLock]. The journal events
 * stay on disk when apply fails.
 */
suspend fun reconcileDirectBoot(context: Context, container: AppContainer): Boolean =
    AlarmCoordination.mutex.withLock { reconcileHoldingLock(context, container) }

internal suspend fun reconcileHoldingLock(context: Context, container: AppContainer): Boolean {
    val store = DirectBootStore(context)
    val schedule = store.read()
    if (schedule.events.isEmpty()) return true
    val repository = container.alarmRepository ?: return false
    val claim = container.claimAlarmReward ?: return false
    ApplyDirectBootJournalUseCase(repository, claim, container.timeEnvironment).invoke(schedule)
    store.update { current ->
        current.copy(events = current.events.filterNot { event -> schedule.events.any { it.sameAs(event) } })
    }
    return true
}

suspend fun mirrorDirectBoot(context: Context, container: AppContainer, keepEvents: Boolean) {
    val repository = container.alarmRepository ?: return
    val store = DirectBootStore(context)
    val fresh = DirectBootSchedule.fromRoom(repository.list(), repository.snoozedSessions())
    val events = if (keepEvents) store.read().events else emptyList()
    store.write(fresh.copy(events = events))
    if (context.deviceUserUnlocked()) {
        runCatching { AlarmRinger(context).warmDeviceProtectedAudio() }
    }
}

private fun DirectBootEvent.sameAs(other: DirectBootEvent): Boolean =
    key == other.key &&
        alarmId == other.alarmId &&
        scheduledAtEpochMillis == other.scheduledAtEpochMillis &&
        kind == other.kind &&
        atEpochMillis == other.atEpochMillis
