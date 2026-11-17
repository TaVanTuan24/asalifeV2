package io.github.tavantuan24.asalife.feature.schedule

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday
import io.github.tavantuan24.asalife.domain.schedule.formatMinute
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.wp4_dated_note
import io.github.tavantuan24.asalife.resources.wp4_outside_note
import io.github.tavantuan24.asalife.resources.wp4_overnight
import org.jetbrains.compose.resources.stringResource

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
