package io.github.tavantuan24.asalife.overlay

import io.github.tavantuan24.asalife.art.AssetCatalog
import io.github.tavantuan24.asalife.domain.model.Alarm
import io.github.tavantuan24.asalife.domain.model.CompanionEquipment
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaAppearance
import io.github.tavantuan24.asalife.domain.overlay.FloatingAsaScheduleAppearance
import io.github.tavantuan24.asalife.domain.overlay.WakeAlarmInput
import io.github.tavantuan24.asalife.domain.repository.AlarmRepository
import io.github.tavantuan24.asalife.domain.repository.CompanionRepository
import io.github.tavantuan24.asalife.domain.repository.ScheduleRepository
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.segmentsOn
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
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
    /** AsaHome A1: same tick plus milliseconds until the appearance changes. */
    private val onTimedAppearance: ((FloatingAsaAppearance, Long) -> Unit)? = null,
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
                val (appearance, untilChange) = resolve(rules, worn, alarmList)
                withContext(Dispatchers.Main.immediate) {
                    onAppearance(appearance)
                    onTimedAppearance?.invoke(appearance, untilChange)
                }
                delay(untilChange.coerceIn(1_000L, POLL_MILLIS))
            }
        }
    }

    /**
     * One-shot appearance for now (AsaHome, vc20): the same rule the bubble follows, read once from
     * the current schedule, wardrobe and alarms. Does not call [onAppearance].
     */
    suspend fun current(userId: String): FloatingAsaAppearance =
        resolve(schedule.observe(userId).first(), equipment.observeEquipment(userId).first(), alarms.observe().first()).first

    /** AsaHome A1: the appearance now plus milliseconds until it changes (the block's time left). */
    suspend fun currentWithRemaining(userId: String): Pair<FloatingAsaAppearance, Long> =
        resolve(schedule.observe(userId).first(), equipment.observeEquipment(userId).first(), alarms.observe().first())

    private suspend fun resolve(
        rules: List<ScheduleInterval>,
        worn: CompanionEquipment,
        alarmList: List<Alarm>,
    ): Pair<FloatingAsaAppearance, Long> {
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
        return appearance to untilChange
    }

    private companion object {
        const val POLL_MILLIS = 15_000L
    }
}
