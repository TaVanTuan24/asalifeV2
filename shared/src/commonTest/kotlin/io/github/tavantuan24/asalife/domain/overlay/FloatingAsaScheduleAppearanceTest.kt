package io.github.tavantuan24.asalife.domain.overlay

import io.github.tavantuan24.asalife.domain.alarm.WeekdayMask
import io.github.tavantuan24.asalife.domain.schedule.DaySegment
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate

class FloatingAsaScheduleAppearanceTest {
    private val monday = LocalDate(2026, 6, 15)

    @Test
    fun wakeBeforeWork_isPajamaSleepy() {
        val work = listOf(block(ScheduleCategory.WORK, hm(9), hm(17)))
        val atSix = resolve(hm(6), work)
        assertEquals(FloatingAsaSlot.WAKE, atSix.slot)
        assertEquals(FloatingAsaOutfit.PAJAMA, atSix.outfit)
        assertEquals(FloatingAsaMotion.SLEEPY, atSix.motion)
        assertFalse(atSix.glassesForced)
        val justBefore = resolve(hm(8, 59), work)
        assertEquals(FloatingAsaMotion.SLEEPY, justBefore.motion)
        assertEquals(FloatingAsaOutfit.PAJAMA, justBefore.outfit)
    }

    @Test
    fun alarmFiring_andEarlyAlarm_wakeOutOfNightSleep() {
        val firing = resolve(hm(4), emptyList(), wakeAlarmMinute = hm(7), alarmFiring = true)
        assertEquals(FloatingAsaSlot.WAKE, firing.slot)
        assertEquals(FloatingAsaMotion.SLEEPY, firing.motion)
        assertEquals(FloatingAsaOutfit.PAJAMA, firing.outfit)
        assertEquals(FloatingAsaSlot.NIGHT, resolve(hm(5, 29), emptyList(), wakeAlarmMinute = hm(5, 30)).slot)
        val atAlarm = resolve(hm(5, 30), emptyList(), wakeAlarmMinute = hm(5, 30))
        assertEquals(FloatingAsaSlot.WAKE, atAlarm.slot)
        assertEquals(FloatingAsaMotion.SLEEPY, atAlarm.motion)
        assertEquals(FloatingAsaSlot.WAKE, resolve(hm(7, 50), emptyList(), wakeAlarmMinute = hm(5, 30)).slot)
    }

    @Test
    fun wakeAlarmDuringWork_doesNotReplaceOffice() {
        val work = listOf(block(ScheduleCategory.WORK, hm(9), hm(17)))
        val during = resolve(hm(9, 5), work, wakeAlarmMinute = hm(9), alarmFiring = true)
        assertEquals(FloatingAsaSlot.WORK, during.slot)
        assertEquals(FloatingAsaOutfit.OFFICE, during.outfit)
        assertEquals(FloatingAsaMotion.TYPING, during.motion)
        assertTrue(during.glassesForced)
    }

    @Test
    fun workStudyAndMeeting_areOfficeTypingWithForcedGlasses() {
        listOf(ScheduleCategory.WORK, ScheduleCategory.STUDY, ScheduleCategory.MEETING).forEach { category ->
            val appearance = resolve(hm(10), listOf(block(category, hm(9), hm(12))), equippedGlasses = false)
            assertEquals(FloatingAsaSlot.WORK, appearance.slot, category.name)
            assertEquals(FloatingAsaOutfit.OFFICE, appearance.outfit, category.name)
            assertEquals(FloatingAsaMotion.TYPING, appearance.motion, category.name)
            assertTrue(appearance.glassesForced, category.name)
            assertTrue(appearance.wearGlasses, category.name)
        }
    }

    @Test
    fun lunchSplit_eatsTheFirstThirdThenNapsInOffice() {
        val meal = listOf(block(ScheduleCategory.MEAL, hm(12), hm(13)))
        assertEquals(hm(12, 20), FloatingAsaScheduleAppearance.mealEatEnd(hm(12), hm(13)))
        val eating = resolve(hm(12, 19), meal)
        val napping = resolve(hm(12, 20), meal)
        assertEquals(FloatingAsaSlot.MEAL_EAT, eating.slot)
        assertEquals(FloatingAsaMotion.EATING, eating.motion)
        assertEquals(FloatingAsaOutfit.OFFICE, eating.outfit)
        assertFalse(eating.glassesForced)
        assertEquals(FloatingAsaSlot.MEAL_NAP, napping.slot)
        assertEquals(FloatingAsaMotion.NAP, napping.motion)
        assertEquals(FloatingAsaOutfit.OFFICE, napping.outfit)
        assertNotEquals(FloatingAsaOutfit.PAJAMA, napping.outfit)
        val fortyFive = listOf(block(ScheduleCategory.MEAL, hm(12), hm(12, 45)))
        assertEquals(FloatingAsaMotion.EATING, resolve(hm(12, 14), fortyFive).motion)
        assertEquals(FloatingAsaMotion.NAP, resolve(hm(12, 15), fortyFive).motion)
    }

    @Test
    fun shortMeal_onlyEats() {
        val meal = listOf(block(ScheduleCategory.MEAL, hm(12), hm(12, 14)))
        assertEquals(hm(12, 14), FloatingAsaScheduleAppearance.mealEatEnd(hm(12), hm(12, 14)))
        assertEquals(FloatingAsaMotion.EATING, resolve(hm(12, 13), meal).motion)
        assertEquals(FloatingAsaOutfit.OFFICE, resolve(hm(12, 13), meal).outfit)
        val fifteen = listOf(block(ScheduleCategory.MEAL, hm(12), hm(12, 15)))
        assertEquals(FloatingAsaMotion.EATING, resolve(hm(12, 4), fifteen).motion)
        assertEquals(FloatingAsaMotion.NAP, resolve(hm(12, 5), fifteen).motion)
    }

    @Test
    fun eveningAfterLastWork_andMiddayGap_areCasualDrinking() {
        val day = listOf(
            block(ScheduleCategory.WORK, hm(9), hm(12)),
            block(ScheduleCategory.WORK, hm(14), hm(17)),
        )
        val gap = resolve(hm(13), day, equippedGlasses = true)
        val evening = resolve(hm(17), day, equippedGlasses = false)
        assertEquals(FloatingAsaSlot.EVENING, gap.slot)
        assertEquals(FloatingAsaOutfit.DEFAULT, gap.outfit)
        assertEquals(FloatingAsaMotion.DRINKING, gap.motion)
        assertFalse(gap.glassesForced)
        assertTrue(gap.wearGlasses)
        assertEquals(FloatingAsaSlot.EVENING, evening.slot)
        assertEquals(FloatingAsaMotion.DRINKING, evening.motion)
        assertFalse(evening.wearGlasses)
        assertEquals(FloatingAsaSlot.EVENING, resolve(hm(21, 59), day).slot)
    }

    @Test
    fun nightAfter2200_isPajamaSleep() {
        val day = listOf(block(ScheduleCategory.WORK, hm(9), hm(17)))
        val before = resolve(hm(21, 59), day)
        val atNight = resolve(hm(22), day)
        val beforeDawn = resolve(hm(5, 59), day)
        assertEquals(FloatingAsaSlot.EVENING, before.slot)
        assertEquals(FloatingAsaSlot.NIGHT, atNight.slot)
        assertEquals(FloatingAsaOutfit.PAJAMA, atNight.outfit)
        assertEquals(FloatingAsaMotion.SLEEPING, atNight.motion)
        assertEquals(FloatingAsaSlot.NIGHT, beforeDawn.slot)
        assertEquals(FloatingAsaMotion.SLEEPING, beforeDawn.motion)
    }

    @Test
    fun emptySchedule_followsClockFallback() {
        assertEquals(FloatingAsaMotion.SLEEPING, resolve(hm(22)).motion)
        assertEquals(FloatingAsaOutfit.PAJAMA, resolve(hm(23, 30)).outfit)
        assertEquals(FloatingAsaMotion.SLEEPING, resolve(hm(5, 59)).motion)
        assertEquals(FloatingAsaMotion.SLEEPY, resolve(hm(6)).motion)
        assertEquals(FloatingAsaMotion.SLEEPY, resolve(hm(7, 59)).motion)
        val morningWork = resolve(hm(8), equippedGlasses = false)
        assertEquals(FloatingAsaMotion.TYPING, morningWork.motion)
        assertEquals(FloatingAsaOutfit.OFFICE, morningWork.outfit)
        assertTrue(morningWork.glassesForced)
        assertEquals(FloatingAsaMotion.TYPING, resolve(hm(11, 59)).motion)
        assertEquals(FloatingAsaMotion.EATING, resolve(hm(12)).motion)
        assertEquals(FloatingAsaMotion.EATING, resolve(hm(12, 19)).motion)
        assertEquals(FloatingAsaMotion.NAP, resolve(hm(12, 20)).motion)
        assertEquals(FloatingAsaOutfit.OFFICE, resolve(hm(12, 40)).outfit)
        assertEquals(FloatingAsaMotion.TYPING, resolve(hm(13)).motion)
        assertEquals(FloatingAsaMotion.TYPING, resolve(hm(16, 59)).motion)
        val evening = resolve(hm(17))
        assertEquals(FloatingAsaMotion.DRINKING, evening.motion)
        assertEquals(FloatingAsaOutfit.DEFAULT, evening.outfit)
        assertFalse(evening.glassesForced)
    }

    @Test
    fun realSchedule_overridesFallbackWhenWorkStartsLate() {
        val late = listOf(block(ScheduleCategory.WORK, hm(9), hm(17)))
        val duringFallbackOffice = resolve(hm(8, 30), late, equippedGlasses = false)
        assertEquals(FloatingAsaSlot.WAKE, duringFallbackOffice.slot)
        assertEquals(FloatingAsaMotion.SLEEPY, duringFallbackOffice.motion)
        assertFalse(duringFallbackOffice.glassesForced)
        val started = resolve(hm(9), late, equippedGlasses = false)
        assertEquals(FloatingAsaMotion.TYPING, started.motion)
        assertTrue(started.glassesForced)
        assertEquals(FloatingAsaMotion.TYPING, resolve(hm(8), emptyList()).motion)
    }

    @Test
    fun overnightRest_isPajamaSleep_andDayRestIsCasual() {
        val overnight = listOf(block(ScheduleCategory.REST, 0, hm(6), overnightTail = true))
        val asleep = resolve(hm(1), overnight)
        assertEquals(FloatingAsaSlot.REST_NIGHT, asleep.slot)
        assertEquals(FloatingAsaOutfit.PAJAMA, asleep.outfit)
        assertEquals(FloatingAsaMotion.SLEEPING, asleep.motion)
        val eveningRest = listOf(block(ScheduleCategory.REST, hm(21), hm(23)))
        val dayPart = resolve(hm(21, 30), eveningRest)
        val nightPart = resolve(hm(22, 30), eveningRest)
        assertEquals(FloatingAsaSlot.REST_DAY, dayPart.slot)
        assertEquals(FloatingAsaOutfit.DEFAULT, dayPart.outfit)
        assertEquals(FloatingAsaMotion.IDLE, dayPart.motion)
        assertNotEquals(FloatingAsaMotion.SLEEPING, dayPart.motion)
        assertEquals(FloatingAsaSlot.REST_NIGHT, nightPart.slot)
        assertEquals(FloatingAsaMotion.SLEEPING, nightPart.motion)
    }

    @Test
    fun healthDuringDay_isCasualIdle() {
        val health = listOf(block(ScheduleCategory.HEALTH, hm(10), hm(11)))
        val during = resolve(hm(10, 15), health, equippedGlasses = false)
        assertEquals(FloatingAsaSlot.HEALTH, during.slot)
        assertEquals(FloatingAsaOutfit.DEFAULT, during.outfit)
        assertEquals(FloatingAsaMotion.IDLE, during.motion)
        assertFalse(during.glassesForced)
        assertEquals(FloatingAsaSlot.EVENING, resolve(hm(9), health).slot)
        val beforeWork = listOf(
            block(ScheduleCategory.HEALTH, hm(10), hm(11)),
            block(ScheduleCategory.WORK, hm(14), hm(16)),
        )
        assertEquals(FloatingAsaSlot.WAKE, resolve(hm(9), beforeWork).slot)
        assertEquals(FloatingAsaSlot.HEALTH, resolve(hm(10, 30), beforeWork).slot)
        assertEquals(FloatingAsaSlot.WAKE, resolve(hm(12), beforeWork).slot)
        assertEquals(FloatingAsaSlot.WORK, resolve(hm(14), beforeWork).slot)
    }

    @Test
    fun twentyTwoHundred_isTheNightBoundary() {
        assertEquals(FloatingAsaSlot.EVENING, resolve(21 * 60 + 59).slot)
        assertEquals(FloatingAsaSlot.NIGHT, resolve(22 * 60).slot)
        val work = listOf(block(ScheduleCategory.STUDY, hm(8), hm(16)))
        assertEquals(FloatingAsaMotion.DRINKING, resolve(21 * 60 + 59, work).motion)
        assertEquals(FloatingAsaMotion.SLEEPING, resolve(22 * 60, work).motion)
    }

    @Test
    fun shopOutfit_isIgnored_beretStays_glassesFollowShopOutsideWork() {
        val work = resolve(
            hm(10),
            listOf(block(ScheduleCategory.WORK, hm(9), hm(12))),
            equippedBeret = true,
            equippedGlasses = false,
        )
        assertTrue(work.ignoresShopOutfit)
        assertEquals(FloatingAsaOutfit.OFFICE, work.outfit)
        assertTrue(work.wearBeret)
        assertTrue(work.glassesForced)
        assertTrue(work.wearGlasses)
        val evening = resolve(hm(18), listOf(block(ScheduleCategory.WORK, hm(9), hm(12))), equippedBeret = true, equippedGlasses = false)
        assertEquals(FloatingAsaOutfit.DEFAULT, evening.outfit)
        assertTrue(evening.wearBeret)
        assertFalse(evening.glassesForced)
        assertFalse(evening.wearGlasses)
        val withShopGlasses = resolve(hm(18), listOf(block(ScheduleCategory.WORK, hm(9), hm(12))), equippedGlasses = true)
        assertTrue(withShopGlasses.wearGlasses)
        assertFalse(withShopGlasses.glassesForced)
        val lunch = resolve(hm(12, 10), listOf(block(ScheduleCategory.MEAL, hm(12), hm(13))), equippedBeret = true, equippedGlasses = false)
        assertTrue(lunch.wearBeret)
        assertFalse(lunch.wearGlasses)
    }

    @Test
    fun selectWakeAlarm_usesTheEarliestMorningAlarmThatOccursToday() {
        val alarms = listOf(
            WakeAlarmInput("late", hm(9), weekdays = 0, enabled = true),
            WakeAlarmInput("early", hm(6, 30), weekdays = WeekdayMask.MONDAY, enabled = true),
            WakeAlarmInput("night", hm(22), weekdays = 0, enabled = true),
            WakeAlarmInput("off", hm(5), weekdays = 0, enabled = false),
            WakeAlarmInput("tuesday", hm(5, 15), weekdays = WeekdayMask.TUESDAY, enabled = true),
        )
        val chosen = FloatingAsaScheduleAppearance.selectWakeAlarm(alarms, monday)
        assertEquals("early", chosen?.id)
        assertEquals(hm(6, 30), chosen?.minuteOfDay)
        val tuesday = FloatingAsaScheduleAppearance.selectWakeAlarm(alarms, LocalDate(2026, 6, 16))
        assertEquals("tuesday", tuesday?.id)
    }

    @Test
    fun appearanceChangesAtTheMealSplitAndTheNextHour() {
        val meal = listOf(block(ScheduleCategory.MEAL, hm(12), hm(13)))
        assertEquals(60_000L, FloatingAsaScheduleAppearance.millisUntilChange(hm(12, 19), 0, 0, meal, null, false, false))
        assertEquals(50_000L, FloatingAsaScheduleAppearance.millisUntilChange(hm(12, 19), 10, 0, meal, null, false, false))
        assertEquals(30_000L, FloatingAsaScheduleAppearance.millisUntilChange(hm(7, 59), 30, 0, emptyList(), null, false, false))
        val late = listOf(block(ScheduleCategory.WORK, hm(9), hm(17)))
        assertEquals(30_000L, FloatingAsaScheduleAppearance.millisUntilChange(hm(8, 59), 30, 0, late, null, false, false))
    }

    private fun resolve(
        minute: Int,
        segments: List<DaySegment> = emptyList(),
        wakeAlarmMinute: Int? = null,
        equippedBeret: Boolean = false,
        equippedGlasses: Boolean = false,
        alarmFiring: Boolean = false,
    ): FloatingAsaAppearance = FloatingAsaScheduleAppearance.resolveAppearance(
        nowMinute = minute,
        segments = segments,
        wakeAlarmMinute = wakeAlarmMinute,
        equippedBeret = equippedBeret,
        equippedGlasses = equippedGlasses,
        alarmFiring = alarmFiring,
    )

    private fun block(category: ScheduleCategory, start: Int, end: Int, overnightTail: Boolean = false) = DaySegment(
        intervalId = category.name + start,
        title = category.name,
        category = category,
        startMinute = start,
        endMinute = end,
        overnightTail = overnightTail,
    )

    private fun hm(hour: Int, minute: Int = 0) = hour * 60 + minute
}
