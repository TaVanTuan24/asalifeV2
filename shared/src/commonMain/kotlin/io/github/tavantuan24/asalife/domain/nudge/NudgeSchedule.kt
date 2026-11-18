package io.github.tavantuan24.asalife.domain.nudge

/**
 * Content kinds only. Lunch and end-of-day are not clock windows.
 * The next fire time is a random gap plus cooldown and weekly cap.
 */
enum class NudgeKind {
    WATER,
    LUNCH_SHARE,
    EOD_SHARE,
}

/** How often Asa may send a note. RARE is the original pace and the default. */
enum class NudgeFrequency(val minGapMillis: Long, val maxGapMillis: Long, val maxPerWeek: Int) {
    RARE(18L * HOUR_MILLIS, 72L * HOUR_MILLIS, 3),
    DAILY(20L * HOUR_MILLIS, 28L * HOUR_MILLIS, 7),
    ;

    companion object {
        fun fromStored(value: String?): NudgeFrequency = entries.firstOrNull { it.name == value } ?: RARE
    }
}

private const val HOUR_MILLIS: Long = 60L * 60L * 1000L

data class NudgeMemory(
    val lastWaterAtMillis: Long = 0L,
    val lastLunchAtMillis: Long = 0L,
    val lastEodAtMillis: Long = 0L,
    val weekWindowStartMillis: Long = 0L,
    val weekCount: Int = 0,
)

data class NudgePlan(
    val kind: NudgeKind,
    val delayMillis: Long,
    val fireAtMillis: Long,
)

interface NudgeRandom {
    /** Long in `[origin, bound)`. */
    fun nextLong(origin: Long, bound: Long): Long

    /** Int in `[0, bound)`. */
    fun nextInt(bound: Int): Int
}

object NudgeDrafts {
    const val LUNCH = "Trưa nay mình ăn …, kể với Asa nhé."
    const val EOD = "Hôm nay của mình …"

    fun forKind(kind: NudgeKind): String? = when (kind) {
        NudgeKind.WATER -> null
        NudgeKind.LUNCH_SHARE -> LUNCH
        NudgeKind.EOD_SHARE -> EOD
    }
}

object NudgeSchedule {
    const val UNIQUE_WORK = "asa_nudge_next"
    const val MIN_GAP_MILLIS: Long = 18L * 60L * 60L * 1000L
    const val MAX_GAP_MILLIS: Long = 72L * 60L * 60L * 1000L
    const val WATER_COOLDOWN_MILLIS: Long = 48L * 60L * 60L * 1000L
    const val SHARE_COOLDOWN_MILLIS: Long = 24L * 60L * 60L * 1000L
    const val WEEK_MILLIS: Long = 7L * 24L * 60L * 60L * 1000L
    const val MAX_PER_WEEK = 3

    fun plan(
        nowMillis: Long,
        memory: NudgeMemory,
        random: NudgeRandom,
        frequency: NudgeFrequency = NudgeFrequency.RARE,
    ): NudgePlan {
        val gap = random.nextLong(frequency.minGapMillis, frequency.maxGapMillis + 1L)
        var fireAt = nowMillis + gap
        fireAt = pushForWeekCap(memory, fireAt, frequency.maxPerWeek)
        val eligible = NudgeKind.entries.filter { ready(memory, it, fireAt) }
        val kind = if (eligible.isNotEmpty()) {
            eligible[random.nextInt(eligible.size)]
        } else {
            val soonest = NudgeKind.entries.minWith(
                compareBy<NudgeKind> { lastOf(memory, it) + cooldown(it) }.thenBy { it.ordinal },
            )
            val readyAt = lastOf(memory, soonest) + cooldown(soonest)
            if (readyAt > fireAt) fireAt = readyAt
            fireAt = pushForWeekCap(memory, fireAt, frequency.maxPerWeek)
            soonest
        }
        return NudgePlan(kind = kind, delayMillis = fireAt - nowMillis, fireAtMillis = fireAt)
    }

    fun canPost(
        memory: NudgeMemory,
        kind: NudgeKind,
        nowMillis: Long,
        frequency: NudgeFrequency = NudgeFrequency.RARE,
    ): Boolean {
        if (weekOpen(memory, nowMillis) && memory.weekCount >= frequency.maxPerWeek) return false
        return ready(memory, kind, nowMillis)
    }

    fun record(memory: NudgeMemory, kind: NudgeKind, atMillis: Long): NudgeMemory {
        val rolled = if (memory.weekWindowStartMillis == 0L || atMillis >= memory.weekWindowStartMillis + WEEK_MILLIS) {
            memory.copy(weekWindowStartMillis = atMillis, weekCount = 0)
        } else {
            memory
        }
        val counted = rolled.copy(weekCount = rolled.weekCount + 1)
        return when (kind) {
            NudgeKind.WATER -> counted.copy(lastWaterAtMillis = atMillis)
            NudgeKind.LUNCH_SHARE -> counted.copy(lastLunchAtMillis = atMillis)
            NudgeKind.EOD_SHARE -> counted.copy(lastEodAtMillis = atMillis)
        }
    }

    private fun pushForWeekCap(memory: NudgeMemory, fireAt: Long, maxPerWeek: Int): Long {
        if (memory.weekWindowStartMillis > 0L &&
            memory.weekCount >= maxPerWeek &&
            fireAt < memory.weekWindowStartMillis + WEEK_MILLIS
        ) {
            return memory.weekWindowStartMillis + WEEK_MILLIS
        }
        return fireAt
    }

    private fun weekOpen(memory: NudgeMemory, nowMillis: Long): Boolean =
        memory.weekWindowStartMillis > 0L && nowMillis < memory.weekWindowStartMillis + WEEK_MILLIS

    private fun ready(memory: NudgeMemory, kind: NudgeKind, atMillis: Long): Boolean {
        val last = lastOf(memory, kind)
        return last == 0L || atMillis - last >= cooldown(kind)
    }

    private fun lastOf(memory: NudgeMemory, kind: NudgeKind): Long = when (kind) {
        NudgeKind.WATER -> memory.lastWaterAtMillis
        NudgeKind.LUNCH_SHARE -> memory.lastLunchAtMillis
        NudgeKind.EOD_SHARE -> memory.lastEodAtMillis
    }

    private fun cooldown(kind: NudgeKind): Long = when (kind) {
        NudgeKind.WATER -> WATER_COOLDOWN_MILLIS
        NudgeKind.LUNCH_SHARE, NudgeKind.EOD_SHARE -> SHARE_COOLDOWN_MILLIS
    }
}
