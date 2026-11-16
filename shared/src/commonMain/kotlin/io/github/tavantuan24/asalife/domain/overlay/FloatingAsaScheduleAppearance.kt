package io.github.tavantuan24.asalife.domain.overlay

import io.github.tavantuan24.asalife.domain.alarm.WeekdayMask
import io.github.tavantuan24.asalife.domain.schedule.DaySegment
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import kotlinx.datetime.LocalDate

/**
 * What the floating chibi bubble wears and plays. Home, Shop, and Live2D do not read this.
 *
 * Clock rhythm when [DaySegment]s for the local day are empty (minutes, local time):
 * - 22:00–06:00 pajama sleep. A wake alarm earlier than 06:00 ends sleep at that minute.
 * - 06:00–08:00 pajama sleepy, or from that earlier alarm through 08:00.
 * - 08:00–12:00 and 13:00–17:00 office typing, glasses forced on.
 * - 12:00–13:00 office lunch: the first third eats, the rest naps. Under 15 minutes, eat only.
 * - 17:00–22:00 casual, drinking from a cup.
 *
 * A saved schedule for today replaces that rhythm. Work, study, and meeting are office typing.
 * A meal stays in office clothes. Empty minutes before the first of those blocks stay sleepy.
 * Empty minutes after it has started, until 22:00, are the casual evening drink. Health and
 * daytime rest stay casual idle. Night and overnight rest sleep.
 */
object FloatingAsaScheduleClock {
    const val MINUTES_PER_DAY = 24 * 60
    const val NIGHT_START = 22 * 60
    const val DEFAULT_WAKE = 6 * 60
    const val FALLBACK_WORK_START = 8 * 60
    const val FALLBACK_LUNCH_START = 12 * 60
    const val FALLBACK_LUNCH_END = 13 * 60
    const val FALLBACK_DAY_END = 17 * 60
    const val MEAL_NAP_MIN_DURATION = 15
    const val ALARM_AROUND_MINUTES = 10
    const val MORNING_ALARM_BEFORE = 12 * 60
}

enum class FloatingAsaOutfit { DEFAULT, PAJAMA, OFFICE }

enum class FloatingAsaMotion { IDLE, SLEEPY, SLEEPING, TYPING, EATING, NAP, DRINKING }

enum class FloatingAsaSlot {
    WAKE,
    WORK,
    MEAL_EAT,
    MEAL_NAP,
    EVENING,
    NIGHT,
    HEALTH,
    REST_DAY,
    REST_NIGHT,
}

data class FloatingAsaAppearance(
    val slot: FloatingAsaSlot,
    val outfit: FloatingAsaOutfit,
    val motion: FloatingAsaMotion,
    val glassesForced: Boolean,
    val wearBeret: Boolean,
    val wearGlasses: Boolean,
    val ignoresShopOutfit: Boolean = true,
)

data class WakeAlarmInput(
    val id: String,
    val minuteOfDay: Int,
    val weekdays: Int,
    val enabled: Boolean,
)

data class WakeAlarmChoice(
    val id: String,
    val minuteOfDay: Int,
)

object FloatingAsaScheduleAppearance {
    fun selectWakeAlarm(alarms: List<WakeAlarmInput>, date: LocalDate): WakeAlarmChoice? {
        val morning = alarms.filter { alarm ->
            alarm.enabled &&
                alarm.minuteOfDay in 0 until FloatingAsaScheduleClock.MORNING_ALARM_BEFORE &&
                (alarm.weekdays == 0 || WeekdayMask.matches(date, alarm.weekdays))
        }
        val chosen = morning.minWithOrNull(compareBy<WakeAlarmInput> { it.minuteOfDay }.thenBy { it.id })
            ?: return null
        return WakeAlarmChoice(chosen.id, chosen.minuteOfDay)
    }

    fun resolveAppearance(
        nowMinute: Int,
        segments: List<DaySegment>,
        wakeAlarmMinute: Int?,
        equippedBeret: Boolean,
        equippedGlasses: Boolean,
        alarmFiring: Boolean = false,
    ): FloatingAsaAppearance {
        val minute = nowMinute.floorMod(FloatingAsaScheduleClock.MINUTES_PER_DAY)
        val wakeBoundary = sleepEndMinute(wakeAlarmMinute)
        val base = if (segments.isEmpty()) {
            fallback(minute, wakeBoundary)
        } else {
            scheduled(minute, segments, wakeBoundary)
        }
        val woken = if (shouldWake(minute, wakeAlarmMinute, alarmFiring) && base.slot !in busySlots) {
            wake(equippedBeret, equippedGlasses)
        } else {
            base
        }
        return woken.copy(
            wearBeret = equippedBeret,
            wearGlasses = woken.glassesForced || equippedGlasses,
        )
    }

    /**
     * Milliseconds until the minute-based appearance changes. Alarm ringing is not
     * included; the overlay polls that on its own.
     */
    fun millisUntilChange(
        nowMinute: Int,
        second: Int,
        millisIntoSecond: Int,
        segments: List<DaySegment>,
        wakeAlarmMinute: Int?,
        equippedBeret: Boolean,
        equippedGlasses: Boolean,
        alarmFiring: Boolean = false,
    ): Long {
        val minute = nowMinute.floorMod(FloatingAsaScheduleClock.MINUTES_PER_DAY)
        val current = resolveAppearance(minute, segments, wakeAlarmMinute, equippedBeret, equippedGlasses, alarmFiring)
        var steps = 1
        while (steps <= FloatingAsaScheduleClock.MINUTES_PER_DAY) {
            val nextMinute = (minute + steps) % FloatingAsaScheduleClock.MINUTES_PER_DAY
            val next = resolveAppearance(nextMinute, segments, wakeAlarmMinute, equippedBeret, equippedGlasses, alarmFiring)
            if (next.slot != current.slot || next.outfit != current.outfit || next.motion != current.motion || next.glassesForced != current.glassesForced) {
                val into = second.coerceIn(0, 59) * 1000L + millisIntoSecond.coerceIn(0, 999)
                return (steps * 60_000L - into).coerceAtLeast(0L)
            }
            steps++
        }
        return 60_000L
    }

    fun mealEatEnd(startMinute: Int, endMinute: Int): Int {
        val duration = (endMinute - startMinute).coerceAtLeast(0)
        if (duration < FloatingAsaScheduleClock.MEAL_NAP_MIN_DURATION) return endMinute
        return startMinute + duration / 3
    }

    private val busySlots = setOf(FloatingAsaSlot.WORK, FloatingAsaSlot.MEAL_EAT, FloatingAsaSlot.MEAL_NAP)

    private fun sleepEndMinute(wakeAlarmMinute: Int?): Int {
        val alarm = wakeAlarmMinute?.takeIf { it in 0 until FloatingAsaScheduleClock.MORNING_ALARM_BEFORE }
        return if (alarm != null && alarm < FloatingAsaScheduleClock.DEFAULT_WAKE) {
            alarm
        } else {
            FloatingAsaScheduleClock.DEFAULT_WAKE
        }
    }

    private fun shouldWake(minute: Int, wakeAlarmMinute: Int?, alarmFiring: Boolean): Boolean {
        if (alarmFiring) return true
        val alarm = wakeAlarmMinute ?: return false
        val start = alarm.floorMod(FloatingAsaScheduleClock.MINUTES_PER_DAY)
        val end = (start + FloatingAsaScheduleClock.ALARM_AROUND_MINUTES).coerceAtMost(FloatingAsaScheduleClock.MINUTES_PER_DAY)
        return minute in start until end
    }

    private fun fallback(minute: Int, wakeBoundary: Int): FloatingAsaAppearance {
        val night = isNight(minute, wakeBoundary)
        val slot = when {
            night -> FloatingAsaSlot.NIGHT
            minute < FloatingAsaScheduleClock.FALLBACK_WORK_START -> FloatingAsaSlot.WAKE
            minute < FloatingAsaScheduleClock.FALLBACK_LUNCH_START -> FloatingAsaSlot.WORK
            minute < FloatingAsaScheduleClock.FALLBACK_LUNCH_END -> {
                val eatEnd = mealEatEnd(FloatingAsaScheduleClock.FALLBACK_LUNCH_START, FloatingAsaScheduleClock.FALLBACK_LUNCH_END)
                if (minute < eatEnd) FloatingAsaSlot.MEAL_EAT else FloatingAsaSlot.MEAL_NAP
            }
            minute < FloatingAsaScheduleClock.FALLBACK_DAY_END -> FloatingAsaSlot.WORK
            minute < FloatingAsaScheduleClock.NIGHT_START -> FloatingAsaSlot.EVENING
            else -> FloatingAsaSlot.NIGHT
        }
        return pose(slot, equippedBeret = false, equippedGlasses = false)
    }

    private fun scheduled(minute: Int, segments: List<DaySegment>, wakeBoundary: Int): FloatingAsaAppearance {
        val active = segments.filter { minute >= it.startMinute && minute < it.endMinute }.minWithOrNull(
            compareBy<DaySegment> { rank(it.category) }.thenBy { it.startMinute }.thenBy { it.title },
        )
        if (active != null) {
            val slot = when (active.category) {
                ScheduleCategory.WORK, ScheduleCategory.STUDY, ScheduleCategory.MEETING -> FloatingAsaSlot.WORK
                ScheduleCategory.MEAL -> {
                    val eatEnd = mealEatEnd(active.startMinute, active.endMinute)
                    if (minute < eatEnd) FloatingAsaSlot.MEAL_EAT else FloatingAsaSlot.MEAL_NAP
                }
                ScheduleCategory.HEALTH -> FloatingAsaSlot.HEALTH
                ScheduleCategory.REST -> if (isNight(minute, wakeBoundary)) FloatingAsaSlot.REST_NIGHT else FloatingAsaSlot.REST_DAY
            }
            return pose(slot, equippedBeret = false, equippedGlasses = false)
        }
        val firstWork = segments.filter { it.category in workCategories }.minByOrNull { it.startMinute }
        val slot = when {
            isNight(minute, wakeBoundary) -> FloatingAsaSlot.NIGHT
            firstWork != null && minute < firstWork.startMinute -> FloatingAsaSlot.WAKE
            else -> FloatingAsaSlot.EVENING
        }
        return pose(slot, equippedBeret = false, equippedGlasses = false)
    }

    private fun pose(slot: FloatingAsaSlot, equippedBeret: Boolean, equippedGlasses: Boolean): FloatingAsaAppearance {
        val (outfit, motion, forced) = when (slot) {
            FloatingAsaSlot.WAKE -> Triple(FloatingAsaOutfit.PAJAMA, FloatingAsaMotion.SLEEPY, false)
            FloatingAsaSlot.WORK -> Triple(FloatingAsaOutfit.OFFICE, FloatingAsaMotion.TYPING, true)
            FloatingAsaSlot.MEAL_EAT -> Triple(FloatingAsaOutfit.OFFICE, FloatingAsaMotion.EATING, false)
            FloatingAsaSlot.MEAL_NAP -> Triple(FloatingAsaOutfit.OFFICE, FloatingAsaMotion.NAP, false)
            FloatingAsaSlot.EVENING -> Triple(FloatingAsaOutfit.DEFAULT, FloatingAsaMotion.DRINKING, false)
            FloatingAsaSlot.HEALTH, FloatingAsaSlot.REST_DAY ->
                Triple(FloatingAsaOutfit.DEFAULT, FloatingAsaMotion.IDLE, false)
            FloatingAsaSlot.NIGHT, FloatingAsaSlot.REST_NIGHT ->
                Triple(FloatingAsaOutfit.PAJAMA, FloatingAsaMotion.SLEEPING, false)
        }
        return FloatingAsaAppearance(
            slot = slot,
            outfit = outfit,
            motion = motion,
            glassesForced = forced,
            wearBeret = equippedBeret,
            wearGlasses = forced || equippedGlasses,
        )
    }

    private fun wake(equippedBeret: Boolean, equippedGlasses: Boolean): FloatingAsaAppearance =
        pose(FloatingAsaSlot.WAKE, equippedBeret, equippedGlasses)

    private fun isNight(minute: Int, wakeBoundary: Int): Boolean =
        minute >= FloatingAsaScheduleClock.NIGHT_START || minute < wakeBoundary

    private val workCategories = setOf(ScheduleCategory.WORK, ScheduleCategory.STUDY, ScheduleCategory.MEETING)

    private fun rank(category: ScheduleCategory): Int = when (category) {
        ScheduleCategory.MEAL -> 0
        ScheduleCategory.WORK, ScheduleCategory.STUDY, ScheduleCategory.MEETING -> 1
        ScheduleCategory.HEALTH -> 2
        ScheduleCategory.REST -> 3
    }

    private fun Int.floorMod(divisor: Int): Int {
        val raw = this % divisor
        return if (raw < 0) raw + divisor else raw
    }
}
