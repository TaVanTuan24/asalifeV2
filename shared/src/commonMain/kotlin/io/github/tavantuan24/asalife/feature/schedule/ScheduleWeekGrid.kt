package io.github.tavantuan24.asalife.feature.schedule

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday
import io.github.tavantuan24.asalife.domain.schedule.TEMPLATE_END_MINUTE
import io.github.tavantuan24.asalife.domain.schedule.TEMPLATE_START_MINUTE
import io.github.tavantuan24.asalife.domain.schedule.formatMinute
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.schedule_grid_block_desc
import io.github.tavantuan24.asalife.resources.schedule_grid_draft
import org.jetbrains.compose.resources.stringResource

internal val GridHourHeight = 56.dp
private val GridTimeColumn = 32.dp
private val GridMinTouch = 48.dp
/** Day columns never get narrower than a touch target; on a narrow phone the days scroll sideways. */
@Composable
private fun gridDayMinWidth(): Dp = if (LocalDensity.current.fontScale >= 1.6f) 64.dp else 48.dp
private const val GRID_HOURS = (TEMPLATE_END_MINUTE - TEMPLATE_START_MINUTE) / 60

private fun minutesToDp(minutes: Int): Dp = GridHourHeight * minutes / 60

/** True where seven days would be narrower than a touch target; the header and body then scroll sideways. */
private fun gridDaysScroll(rowWidth: Dp, minWidth: Dp): Boolean = (rowWidth - GridTimeColumn) / GRID_DAYS.size < minWidth

/**
 * Header and body decide from the same row width, so their columns line up. Where the days fit,
 * nothing changes (equal weights, no extra scroll container, so scroll-to-node still reaches the
 * screen's list); where they do not, each day is 48dp and the days scroll on [scroll].
 */
private fun Modifier.gridDaysRow(scrolls: Boolean, scroll: ScrollState): Modifier =
    if (scrolls) horizontalScroll(scroll) else this

private fun androidx.compose.foundation.layout.RowScope.gridDay(scrolls: Boolean, minWidth: Dp): Modifier =
    if (scrolls) Modifier.width(minWidth) else Modifier.weight(1f)

/** One label line per ~18 minutes of block height (56dp per hour, ~16dp per labelSmall line). */
internal fun gridTitleLines(durationMinutes: Int): Int = (durationMinutes / 18).coerceIn(1, 6)

/** Pass the grid's [scroll] so the day names move with the columns when the days scroll sideways. */
@Composable
fun ScheduleWeekHeader(today: ScheduleWeekday?, modifier: Modifier = Modifier, scroll: ScrollState = rememberScrollState()) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
    val minWidth = gridDayMinWidth()
    val scrolls = gridDaysScroll(maxWidth, minWidth)
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(vertical = 8.dp),
    ) {
        Spacer(Modifier.width(GridTimeColumn))
        Row(Modifier.weight(1f).gridDaysRow(scrolls, scroll).testTag("schedule_grid_header_days")) {
        GRID_DAYS.forEach { day ->
            val isToday = day == today
            Box(
                gridDay(scrolls, minWidth)
                    .semantics { heading(); contentDescription = scheduleWeekdayLong(day) }
                    .testTag("schedule_grid_header_" + day.name),
                contentAlignment = Alignment.Center,
            ) {
                // Today is a filled pill, so it is told apart by shape as well as color.
                Text(
                    text = scheduleWeekdayShort(day),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                    color = if (isToday) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = if (isToday) {
                        Modifier
                            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(percent = 50))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    } else {
                        Modifier
                    },
                )
            }
        }
        }
    }
    }
}

@Composable
fun ScheduleWeekGrid(
    blocks: List<GridBlock>,
    today: ScheduleWeekday?,
    onBlock: (GridBlock) -> Unit,
    onEmpty: ((ScheduleWeekday, Int, Int) -> Unit)?,
    modifier: Modifier = Modifier,
    scroll: ScrollState = rememberScrollState(),
) {
    val lanes = gridLanes(blocks)
    val room = remember(blocks) { gridTouchRoomMinutes(blocks) }
    val lineColor = MaterialTheme.colorScheme.outlineVariant
    val todayColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.06f)
    BoxWithConstraints(modifier.fillMaxWidth()) {
    val minWidth = gridDayMinWidth()
    val scrolls = gridDaysScroll(maxWidth, minWidth)
    Row(Modifier.fillMaxWidth().height(GridHourHeight * GRID_HOURS).testTag("schedule_grid")) {
        Column(Modifier.width(GridTimeColumn)) {
            repeat(GRID_HOURS) { hour ->
                Text(
                    text = (TEMPLATE_START_MINUTE / 60 + hour).toString() + "h",
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    softWrap = false,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.height(GridHourHeight),
                )
            }
        }
        Row(Modifier.weight(1f).fillMaxHeight().gridDaysRow(scrolls, scroll).testTag("schedule_grid_days")) {
        GRID_DAYS.forEach { day ->
            BoxWithConstraints(
                gridDay(scrolls, minWidth)
                    .fillMaxHeight()
                    .background(if (day == today) todayColor else Color.Transparent)
                    .drawBehind {
                        val step = GridHourHeight.toPx()
                        repeat(GRID_HOURS + 1) { drawLine(lineColor, Offset(0f, it * step), Offset(size.width, it * step)) }
                        drawLine(lineColor, Offset(0f, 0f), Offset(0f, size.height))
                    }
                    .pointerInput(day, onEmpty) {
                        val callback = onEmpty ?: return@pointerInput
                        detectTapGestures { tap ->
                            val (start, end) = gridSlot((tap.y / GridHourHeight.toPx() * 60).toInt())
                            callback(day, start, end)
                        }
                    }
                    .testTag("schedule_grid_day_" + day.name),
            ) {
                blocks.filter { it.day == day }.forEach { block ->
                    val lane = lanes[block.key] ?: GridLane(0, 1)
                    val laneWidth = maxWidth / lane.count
                    val drawn = minutesToDp(block.endMinute - block.startMinute)
                    val touch = maxOf(drawn, minOf(GridMinTouch, minutesToDp(room[block.key] ?: 0)))
                    // Only a distinct 48dp box is a grid action; denser blocks open from the weekly list.
                    val actionable = touch >= GridMinTouch && laneWidth >= GridMinTouch
                    GridBlockView(
                        block = block,
                        onClick = if (actionable) ({ onBlock(block) }) else null,
                        touchHeight = touch,
                        modifier = Modifier
                            .offset(x = laneWidth * lane.index, y = minutesToDp(block.startMinute - TEMPLATE_START_MINUTE))
                            .width(laneWidth),
                    )
                }
            }
        }
        }
    }
    }
}

@Composable
private fun GridBlockView(block: GridBlock, onClick: (() -> Unit)?, touchHeight: Dp, modifier: Modifier) {
    val duration = block.endMinute - block.startMinute
    val height = minutesToDp(duration)
    val colors = scheduleCategoryColors(block.category)
    val draft = block.draftIndex != null
    val description = stringResource(
        Res.string.schedule_grid_block_desc,
        scheduleWeekdayLong(block.day),
        formatMinute(block.startMinute),
        formatMinute(block.endMinute),
        block.title,
    ) + if (draft) ", " + stringResource(Res.string.schedule_grid_draft) else ""
    val outline = when (block.style) {
        GridBlockStyle.DraftConflict -> MaterialTheme.colorScheme.error
        else -> colors.content
    }
    val tag = if (draft) "schedule_draft_${block.draftIndex}_${block.day.name}" else "schedule_event_${block.key}"
    // A short block's touch area grows to 48dp only into free time below it.
    // Without an action it still swallows taps, so they do not add an event underneath.
    Box(
        modifier
            .height(touchHeight)
            .then(
                if (onClick != null) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier.pointerInput(Unit) { detectTapGestures { } }
                },
            )
            .semantics { contentDescription = description }
            .testTag(tag),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(height)
                .padding(1.dp)
                .alpha(if (block.style == GridBlockStyle.Faded) 0.4f else 1f)
                .clip(RoundedCornerShape(6.dp))
                .background(colors.container)
                .drawBehind {
                    if (draft) {
                        drawRoundRect(
                            color = outline,
                            cornerRadius = CornerRadius(6.dp.toPx()),
                            style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))),
                        )
                    }
                }
                .padding(horizontal = 2.dp, vertical = 2.dp),
        ) {
            // Seven narrow columns: name only, as many lines as the block is tall. TalkBack still reads the times.
            Text(
                text = (if (block.ambiguous) "? " else "") + block.title,
                style = MaterialTheme.typography.labelSmall,
                color = colors.content,
                maxLines = gridTitleLines(duration),
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
