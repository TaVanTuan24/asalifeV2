package io.github.tavantuan24.asalife.domain.schedule

/** The lock-screen schedule line. [endMinute] null means between blocks, waiting for [nextStart]. */
data class ScheduleNowLine(
    val endMinute: Int?,
    val currentTitles: List<String>,
    val nextStart: Int?,
    val nextTitles: List<String>,
)

/** What the lock-screen line says at a minute of the day, and when it next changes. */
object ScheduleNowPolicy {
    const val LOOK_AHEAD_MINUTES = 60

    /** Null when no block runs and none starts within [LOOK_AHEAD_MINUTES]. */
    fun line(segments: List<DaySegment>, minute: Int): ScheduleNowLine? {
        val (end, current) = current(segments, minute)
        val (nextStart, next) = next(segments, minute)
        if (end != null) return ScheduleNowLine(end, current, nextStart, next)
        if (nextStart == null || nextStart - minute > LOOK_AHEAD_MINUTES) return null
        return ScheduleNowLine(null, emptyList(), nextStart, next)
    }

    /** The next minute today the line can change; null when nothing more happens today. */
    fun nextRefreshMinute(segments: List<DaySegment>, minute: Int): Int? {
        val end = current(segments, minute).first
        val nextStart = next(segments, minute).first
        return listOfNotNull(end, nextStart, nextStart?.minus(LOOK_AHEAD_MINUTES)).filter { it > minute }.minOrNull()
    }

    // A block ending exactly at [minute] is over, so back-to-back blocks hand over at the boundary.
    private fun current(segments: List<DaySegment>, minute: Int): Pair<Int?, List<String>> {
        val running = segments.filter { minute >= it.startMinute && minute < it.endMinute }
        val end = running.minOfOrNull { it.endMinute } ?: return null to emptyList()
        return end to running.filter { it.endMinute == end }.map { it.title }.sorted()
    }

    private fun next(segments: List<DaySegment>, minute: Int): Pair<Int?, List<String>> {
        val start = segments.filter { it.startMinute > minute }.minOfOrNull { it.startMinute } ?: return null to emptyList()
        return start to segments.filter { it.startMinute == start }.map { it.title }.sorted()
    }
}
