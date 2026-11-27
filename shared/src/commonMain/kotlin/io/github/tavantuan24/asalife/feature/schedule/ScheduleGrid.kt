package io.github.tavantuan24.asalife.feature.schedule

import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday
import io.github.tavantuan24.asalife.domain.schedule.TEMPLATE_END_MINUTE
import io.github.tavantuan24.asalife.domain.schedule.TEMPLATE_START_MINUTE
import io.github.tavantuan24.asalife.domain.schedule.conflictingIds
import io.github.tavantuan24.asalife.domain.schedule.isFixedWeeklyTemplate
import io.github.tavantuan24.asalife.domain.schedule.templateSegments

internal val GRID_DAYS: List<ScheduleWeekday> = ScheduleWeekday.entries

enum class GridBlockStyle { Saved, Faded, Draft, DraftConflict }

data class GridBlock(
    val key: String,
    val intervalId: String,
    val draftIndex: Int?,
    val day: ScheduleWeekday,
    val startMinute: Int,
    val endMinute: Int,
    val title: String,
    val category: ScheduleCategory,
    val style: GridBlockStyle,
    val ambiguous: Boolean = false,
)

internal data class GridLane(val index: Int, val count: Int)

internal fun gridBlocks(rules: List<ScheduleInterval>): List<GridBlock> = savedBlocks(rules, GridBlockStyle.Saved)

internal fun previewGridBlocks(rules: List<ScheduleInterval>, preview: SchedulePreview): List<GridBlock> {
    val drafts = preview.events.withIndex().filter { isFixedWeeklyTemplate(it.value) }.flatMap { (index, event) ->
        val conflict = conflictingIds(rules, listOf(event)).any { it in preview.conflicts }
        GRID_DAYS.filter { event.weekdaysMask and it.bit != 0 }.map { day ->
            GridBlock(
                key = "draft${index}_${day.name}",
                intervalId = "",
                draftIndex = index,
                day = day,
                startMinute = event.startMinute,
                endMinute = event.endMinute,
                title = event.title,
                category = event.category,
                style = if (conflict) GridBlockStyle.DraftConflict else GridBlockStyle.Draft,
                ambiguous = event.ambiguous,
            )
        }
    }
    return savedBlocks(rules, GridBlockStyle.Faded) + drafts
}

/** Overlapping blocks on one day share the column side by side; touching endpoints do not overlap. */
internal fun gridLanes(blocks: List<GridBlock>): Map<String, GridLane> {
    val result = mutableMapOf<String, GridLane>()
    blocks.groupBy { it.day }.values.forEach { day ->
        val sorted = day.sortedWith(compareBy({ it.startMinute }, { it.endMinute }))
        var cluster = mutableListOf<Pair<GridBlock, Int>>()
        val laneEnds = mutableListOf<Int>()
        var clusterEnd = Int.MIN_VALUE
        fun flush() {
            cluster.forEach { (block, lane) -> result[block.key] = GridLane(lane, laneEnds.size) }
            cluster = mutableListOf()
            laneEnds.clear()
        }
        sorted.forEach { block ->
            if (block.startMinute >= clusterEnd) flush()
            val lane = laneEnds.indexOfFirst { it <= block.startMinute }.takeIf { it >= 0 } ?: laneEnds.size
            if (lane == laneEnds.size) laneEnds += block.endMinute else laneEnds[lane] = block.endMinute
            cluster += block to lane
            clusterEnd = laneEnds.max()
        }
        flush()
    }
    return result
}

/**
 * Minutes from each block's start to the next block on its day that starts at or after its end
 * (or the window end). A short block's touch area may grow into that gap only, so it never
 * covers a neighbour.
 */
internal fun gridTouchRoomMinutes(blocks: List<GridBlock>): Map<String, Int> =
    blocks.groupBy { it.day }.values.flatMap { day ->
        day.map { block ->
            val next = day.filter { it.startMinute >= block.endMinute }.minOfOrNull { it.startMinute } ?: TEMPLATE_END_MINUTE
            block.key to (next - block.startMinute)
        }
    }.toMap()

/** Every weekly rule on the grid, in reading order: first day, then start time, title, id. */
internal fun weeklyRulesInOrder(rules: List<ScheduleInterval>): List<ScheduleInterval> =
    rules
        .filter { it.localDate.isNullOrBlank() && isFixedWeeklyTemplate(it) }
        .sortedWith(
            compareBy(
                { rule -> ScheduleWeekday.fromMask(rule.weekdaysMask).minOfOrNull { it.ordinal } ?: Int.MAX_VALUE },
                { it.startMinute },
                { it.title },
                { it.id },
            ),
        )

/** The whole hour under a tap, as minutes since midnight, kept inside the grid window. */
internal fun gridSlot(offsetMinutes: Int): Pair<Int, Int> {
    val last = TEMPLATE_END_MINUTE - TEMPLATE_START_MINUTE - 1
    val start = (TEMPLATE_START_MINUTE + offsetMinutes.coerceIn(0, last)) / 60 * 60
    return start to minOf(start + 60, TEMPLATE_END_MINUTE)
}

private fun savedBlocks(rules: List<ScheduleInterval>, style: GridBlockStyle): List<GridBlock> =
    GRID_DAYS.flatMap { day ->
        templateSegments(day, rules).map {
            GridBlock(
                key = it.intervalId + "_" + day.name,
                intervalId = it.intervalId,
                draftIndex = null,
                day = day,
                startMinute = it.startMinute,
                endMinute = it.endMinute,
                title = it.title,
                category = it.category,
                style = style,
            )
        }
    }
