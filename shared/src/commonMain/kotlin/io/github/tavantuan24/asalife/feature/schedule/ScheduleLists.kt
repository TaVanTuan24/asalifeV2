package io.github.tavantuan24.asalife.feature.schedule

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.app.theme.Wp4Layout
import io.github.tavantuan24.asalife.domain.schedule.DaySegment
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday
import io.github.tavantuan24.asalife.domain.schedule.formatMinute
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.wp4_dated_note
import io.github.tavantuan24.asalife.resources.wp4_day_empty
import io.github.tavantuan24.asalife.resources.wp4_outside_note
import io.github.tavantuan24.asalife.resources.wp4_overnight
import io.github.tavantuan24.asalife.resources.wp4_week_empty_day
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ScheduleDayList(
    content: ScheduleContentUi,
    selectedDay: ScheduleWeekday,
    onEdit: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val day = content.days.first { it.day == selectedDay }
    Column(
        modifier.fillMaxWidth().testTag("schedule_day_list"),
        verticalArrangement = Arrangement.spacedBy(Wp4Layout.rowGap),
    ) {
        Text(
            text = scheduleWeekdayLong(selectedDay),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        if (day.segments.isEmpty()) {
            Text(
                text = stringResource(Res.string.wp4_day_empty, scheduleWeekdayLong(selectedDay)),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.testTag("schedule_empty"),
            )
        }
        day.segments.forEach { segment ->
            ScheduleIntervalRow(segment, selectedDay, onEdit)
        }
        LegacyScheduleSection(content.outsideWindow, content.dated, onEdit)
    }
}

@Composable
internal fun ScheduleWeekList(
    content: ScheduleContentUi,
    onEdit: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxWidth().testTag("schedule_week_list"),
        verticalArrangement = Arrangement.spacedBy(Wp4Layout.sectionGap),
    ) {
        content.days.forEach { day ->
            Column(verticalArrangement = Arrangement.spacedBy(Wp4Layout.rowGap)) {
                Text(
                    text = scheduleWeekdayLong(day.day),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() }.testTag("schedule_day_" + day.day.name),
                )
                if (day.segments.isEmpty()) {
                    Text(
                        text = stringResource(Res.string.wp4_week_empty_day),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                day.segments.forEach { segment ->
                    ScheduleIntervalRow(segment, day.day, onEdit)
                }
            }
        }
        LegacyScheduleSection(content.outsideWindow, content.dated, onEdit)
    }
}

@Composable
internal fun ScheduleIntervalRow(
    segment: DaySegment,
    day: ScheduleWeekday,
    onEdit: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = scheduleCategoryColors(segment.category)
    val label = scheduleCategoryLabel(segment.category)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onEdit(segment.intervalId) }
            .testTag("schedule_event_" + segment.intervalId + "_" + day.name),
        shape = RoundedCornerShape(20.dp),
        color = colors.container,
        contentColor = colors.content,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(Modifier.padding(Wp4Layout.rowPadding), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = formatMinute(segment.startMinute) + "–" + formatMinute(segment.endMinute),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(text = segment.title, style = MaterialTheme.typography.titleMedium)
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
internal fun LegacyScheduleSection(
    outsideWindow: List<ScheduleInterval>,
    dated: List<ScheduleInterval>,
    onEdit: (String) -> Unit,
) {
    if (outsideWindow.isEmpty() && dated.isEmpty()) return
    Column(
        Modifier.fillMaxWidth().testTag("schedule_legacy_section"),
        verticalArrangement = Arrangement.spacedBy(AsaSpacing.sm),
    ) {
        if (outsideWindow.isNotEmpty()) {
            Text(
                text = stringResource(Res.string.wp4_outside_note),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            outsideWindow.forEach { rule -> LegacyScheduleRow(rule, onEdit) }
        }
        if (dated.isNotEmpty()) {
            dated.forEach { rule -> LegacyScheduleRow(rule, onEdit) }
        }
    }
}

@Composable
private fun LegacyScheduleRow(rule: ScheduleInterval, onEdit: (String) -> Unit) {
    val overnight = rule.endMinute < rule.startMinute
    val whenText = if (!rule.localDate.isNullOrBlank()) {
        stringResource(Res.string.wp4_dated_note, legacyDateLabel(rule.localDate))
    } else {
        ScheduleWeekday.fromMask(rule.weekdaysMask).joinToString(" ") { scheduleWeekdayShort(it) }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onEdit(rule.id) }
            .padding(vertical = 8.dp)
            .testTag("schedule_legacy_" + rule.id),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(rule.title, style = MaterialTheme.typography.titleMedium)
        Text(
            formatMinute(rule.startMinute) + "–" + formatMinute(rule.endMinute) + " · " + whenText,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (overnight) {
            Text(stringResource(Res.string.wp4_overnight), style = MaterialTheme.typography.bodyMedium)
        }
        if (rule.localDate.isNullOrBlank()) {
            Text(stringResource(Res.string.wp4_outside_note), style = MaterialTheme.typography.bodySmall)
        }
    }
}
