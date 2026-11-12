package io.github.tavantuan24.asalife.overlay

import io.github.tavantuan24.asalife.art.AssetCatalog
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaAppearance
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaScheduleAppearance
import io.github.tavantuan24.asalife.domain.overlay.WakeAlarmInput
import io.github.tavantuan24.asalife.domain.repository.AlarmRepository
import io.github.tavantuan24.asalife.domain.repository.CompanionRepository
import io.github.tavantuan24.asalife.domain.repository.ScheduleRepository
import io.github.tavantuan24.asalife.domain.schedule.segmentsOn
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.datetime.toLocalDateTime

/**
 * Keeps the floating bubble's outfit and motion on the local schedule.
 * Refreshes when the schedule, wardrobe, or alarm list changes, when a wake
 * alarm is ringing, and when the clock crosses the next appearance minute.
 */
class FloatingAsaScheduleMonitor(
    private val schedule: ScheduleRepository,
    private val equipment: CompanionRepository,
    private val alarms: AlarmRepository,
    private val time: TimeEnvironment,
    private val onAppearance: (FloatingAsaAppearance) -> Unit,
) {
    suspend fun run(userId: String) {
        combine(
            schedule.observe(userId),
            equipment.observeEquipment(userId),
            alarms.observe(),
        ) { rules, worn, alarmList ->
            Triple(rules, worn, alarmList)
        }.collectLatest { (rules, worn, alarmList) ->
            while (coroutineContext.isActive) {
                val snapshot = time.snapshot()
                val local = snapshot.instant.toLocalDateTime(snapshot.zone)
                val minute = local.hour * 60 + local.minute
                val segments = segmentsOn(local.date, rules)
                val wake = FloatingAsaScheduleAppearance.selectWakeAlarm(
                    alarmList.map { alarm ->
                        WakeAlarmInput(
                            id = alarm.id,
                            minuteOfDay = alarm.hour * 60 + alarm.minute,
                            weekdays = alarm.weekdays,
                            enabled = alarm.enabled,
                        )
                    },
                    local.date,
                )
                val ringing = withContext(Dispatchers.IO) {
                    alarms.ringingSessions().map { it.alarmId }.toSet()
                }
                val appearance = FloatingAsaScheduleAppearance.resolveAppearance(
                    nowMinute = minute,
                    segments = segments,
                    wakeAlarmMinute = wake?.minuteOfDay,
                    equippedBeret = worn.accessoryAssetKey == AssetCatalog.BERET_ACCESSORY,
                    equippedGlasses = worn.eyewearAssetKey == AssetCatalog.GLASSES_ACCESSORY,
                    alarmFiring = wake != null && wake.id in ringing,
                )
                withContext(Dispatchers.Main.immediate) { onAppearance(appearance) }
                val millisIntoSecond = (snapshot.instant.toEpochMilliseconds() % 1000L).toInt()
                val untilChange = FloatingAsaScheduleAppearance.millisUntilChange(
                    nowMinute = minute,
                    second = local.second,
                    millisIntoSecond = millisIntoSecond,
                    segments = segments,
                    wakeAlarmMinute = wake?.minuteOfDay,
                    equippedBeret = appearance.wearBeret,
                    equippedGlasses = worn.eyewearAssetKey == AssetCatalog.GLASSES_ACCESSORY,
                    alarmFiring = wake != null && wake.id in ringing,
                )
                delay(untilChange.coerceIn(1_000L, POLL_MILLIS))
            }
        }
    }

    private companion object {
        const val POLL_MILLIS = 15_000L
    }
}
