package io.github.tavantuan24.asalife.domain.nudge

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NudgeScheduleTest {
    @Test
    fun delay_staysInside18To72Hours_whenNothingBlocksIt() {
        val now = 1_700_000_000_000L
        val min = NudgeSchedule.plan(now, NudgeMemory(), FixedRandom(NudgeSchedule.MIN_GAP_MILLIS, 0))
        val max = NudgeSchedule.plan(now, NudgeMemory(), FixedRandom(NudgeSchedule.MAX_GAP_MILLIS, 2))
        assertEquals(NudgeSchedule.MIN_GAP_MILLIS, min.delayMillis)
        assertEquals(NudgeKind.WATER, min.kind)
        assertEquals(NudgeSchedule.MAX_GAP_MILLIS, max.delayMillis)
        assertEquals(NudgeKind.EOD_SHARE, max.kind)
        assertTrue(min.delayMillis >= NudgeSchedule.MIN_GAP_MILLIS)
        assertTrue(max.delayMillis <= NudgeSchedule.MAX_GAP_MILLIS)
    }

    @Test
    fun sameGap_doesNotDependOnTimeOfDay() {
        val morning = 1_700_000_000_000L
        val evening = morning + 13L * 60L * 60L * 1000L
        val early = NudgeSchedule.plan(morning, NudgeMemory(), FixedRandom(NudgeSchedule.MIN_GAP_MILLIS + 5L, 1))
        val late = NudgeSchedule.plan(evening, NudgeMemory(), FixedRandom(NudgeSchedule.MIN_GAP_MILLIS + 5L, 1))
        assertEquals(early.delayMillis, late.delayMillis)
        assertEquals(early.kind, late.kind)
        assertEquals(evening - morning, late.fireAtMillis - early.fireAtMillis)
        assertEquals(NudgeKind.LUNCH_SHARE, early.kind)
    }

    @Test
    fun waterCooldown_skipsWaterUntil48Hours() {
        val now = 5_000_000_000_000L
        val memory = NudgeMemory(lastWaterAtMillis = now - 10L * 60L * 60L * 1000L)
        val plan = NudgeSchedule.plan(now, memory, FixedRandom(NudgeSchedule.MIN_GAP_MILLIS, 0))
        assertEquals(NudgeKind.LUNCH_SHARE, plan.kind)
        assertFalse(NudgeSchedule.canPost(memory, NudgeKind.WATER, now + NudgeSchedule.MIN_GAP_MILLIS))
        assertTrue(NudgeSchedule.canPost(memory, NudgeKind.WATER, memory.lastWaterAtMillis + NudgeSchedule.WATER_COOLDOWN_MILLIS))
        assertFalse(NudgeSchedule.canPost(memory, NudgeKind.WATER, memory.lastWaterAtMillis + NudgeSchedule.WATER_COOLDOWN_MILLIS - 1L))
    }

    @Test
    fun shareCooldown_is24Hours() {
        val now = 5_000_000_000_000L
        val memory = NudgeMemory(
            lastLunchAtMillis = now,
            lastEodAtMillis = now,
            lastWaterAtMillis = 0L,
        )
        val plan = NudgeSchedule.plan(now, memory, FixedRandom(NudgeSchedule.MIN_GAP_MILLIS, 0))
        assertEquals(NudgeKind.WATER, plan.kind)
        assertFalse(NudgeSchedule.canPost(memory, NudgeKind.LUNCH_SHARE, now + NudgeSchedule.SHARE_COOLDOWN_MILLIS - 1L))
        assertTrue(NudgeSchedule.canPost(memory, NudgeKind.EOD_SHARE, now + NudgeSchedule.SHARE_COOLDOWN_MILLIS))
    }

    @Test
    fun weekCap_pushesTheNextFireToTheWindowEnd() {
        val start = 8_000_000_000_000L
        var memory = NudgeMemory()
        repeat(3) { index ->
            memory = NudgeSchedule.record(memory, NudgeKind.LUNCH_SHARE, start + index * NudgeSchedule.SHARE_COOLDOWN_MILLIS)
        }
        assertEquals(3, memory.weekCount)
        assertEquals(start, memory.weekWindowStartMillis)
        val now = start + 2 * NudgeSchedule.SHARE_COOLDOWN_MILLIS
        val plan = NudgeSchedule.plan(now, memory, FixedRandom(NudgeSchedule.MIN_GAP_MILLIS, 0))
        assertTrue(plan.fireAtMillis >= memory.weekWindowStartMillis + NudgeSchedule.WEEK_MILLIS)
        assertTrue(plan.delayMillis >= NudgeSchedule.MIN_GAP_MILLIS)
        assertFalse(NudgeSchedule.canPost(memory, plan.kind, now + NudgeSchedule.MIN_GAP_MILLIS))
        assertTrue(NudgeSchedule.canPost(memory, NudgeKind.WATER, memory.weekWindowStartMillis + NudgeSchedule.WEEK_MILLIS))
    }

    @Test
    fun kinds_areContentOnly() {
        assertEquals(listOf(NudgeKind.WATER, NudgeKind.LUNCH_SHARE, NudgeKind.EOD_SHARE), NudgeKind.entries)
        assertEquals(null, NudgeDrafts.forKind(NudgeKind.WATER))
        assertEquals("Trưa nay mình ăn …, kể với Asa nhé.", NudgeDrafts.LUNCH)
        assertEquals("Hôm nay của mình …", NudgeDrafts.EOD)
        assertTrue(NudgeKind.entries.none { it.name.contains("PROFILE") })
    }
}

class NudgeFrequencyTest {
    private val hour = 60L * 60L * 1000L
    private val now = 1_700_000_000_000L

    @Test
    fun daily_plansAbout20To28HoursAhead_andAllowsSevenAWeek() {
        val soon = NudgeSchedule.plan(now, NudgeMemory(), FixedRandom(0L, 0), NudgeFrequency.DAILY)
        val late = NudgeSchedule.plan(now, NudgeMemory(), FixedRandom(Long.MAX_VALUE, 0), NudgeFrequency.DAILY)
        assertEquals(20L * hour, soon.delayMillis)
        assertEquals(28L * hour, late.delayMillis)
        val busyWeek = NudgeMemory(weekWindowStartMillis = now - hour, weekCount = 3)
        assertFalse(NudgeSchedule.canPost(busyWeek, NudgeKind.WATER, now))
        assertTrue(NudgeSchedule.canPost(busyWeek, NudgeKind.WATER, now, NudgeFrequency.DAILY))
        assertFalse(NudgeSchedule.canPost(busyWeek.copy(weekCount = 7), NudgeKind.WATER, now, NudgeFrequency.DAILY))
    }

    @Test
    fun unknownStoredValue_fallsBackToTheOriginalPace() {
        assertEquals(NudgeFrequency.RARE, NudgeFrequency.fromStored(null))
        assertEquals(NudgeFrequency.RARE, NudgeFrequency.fromStored("HOURLY"))
        assertEquals(NudgeFrequency.DAILY, NudgeFrequency.fromStored("DAILY"))
        assertEquals(NudgeSchedule.MIN_GAP_MILLIS, NudgeFrequency.RARE.minGapMillis)
        assertEquals(NudgeSchedule.MAX_GAP_MILLIS, NudgeFrequency.RARE.maxGapMillis)
        assertEquals(NudgeSchedule.MAX_PER_WEEK, NudgeFrequency.RARE.maxPerWeek)
    }
}

private class FixedRandom(
    private val longValue: Long,
    private val intValue: Int,
) : NudgeRandom {
    override fun nextLong(origin: Long, bound: Long): Long = longValue.coerceIn(origin, bound - 1L)

    override fun nextInt(bound: Int): Int = intValue.coerceIn(0, bound - 1)
}
