package io.github.tavantuan24.asalife.alarm

import android.content.Context
import io.github.tavantuan24.asalife.app.AppContainer
import io.github.tavantuan24.asalife.domain.alarm.DirectBootCodec
import io.github.tavantuan24.asalife.domain.alarm.DirectBootSchedule
import io.github.tavantuan24.asalife.domain.usecase.ApplyDirectBootJournalUseCase
import java.io.File

class DirectBootStore(context: Context) {
    private val file: File = File(
        context.createDeviceProtectedStorageContext().filesDir,
        "direct-boot-alarms.txt",
    )

    fun read(): DirectBootSchedule {
        if (!file.exists()) return DirectBootSchedule.empty
        return runCatching { DirectBootCodec.decode(file.readText()) }
            .getOrDefault(DirectBootSchedule.empty)
    }

    fun write(schedule: DirectBootSchedule) {
        file.parentFile?.mkdirs()
        file.writeText(DirectBootCodec.encode(schedule))
    }
}

suspend fun reconcileDirectBoot(context: Context, container: AppContainer) {
    val repository = container.alarmRepository ?: return
    val claim = container.claimAlarmReward ?: return
    val store = DirectBootStore(context)
    val schedule = store.read()
    if (schedule.events.isEmpty()) return
    ApplyDirectBootJournalUseCase(repository, claim, container.timeEnvironment).invoke(schedule)
}

suspend fun mirrorDirectBoot(context: Context, container: AppContainer, keepEvents: Boolean) {
    val repository = container.alarmRepository ?: return
    val store = DirectBootStore(context)
    val fresh = DirectBootSchedule.fromRoom(repository.list(), repository.snoozedSessions())
    val events = if (keepEvents) store.read().events else emptyList()
    store.write(fresh.copy(events = events))
}
