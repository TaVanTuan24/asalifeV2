package io.github.tavantuan24.asalife.feature.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.domain.schedule.DaySegment
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday
import io.github.tavantuan24.asalife.domain.schedule.formatMinute
import io.github.tavantuan24.asalife.domain.schedule.segmentsOn
import io.github.tavantuan24.asalife.domain.schedule.weekDates
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.schedule_add
import io.github.tavantuan24.asalife.resources.schedule_agenda
import io.github.tavantuan24.asalife.resources.schedule_cancel
import io.github.tavantuan24.asalife.resources.schedule_confirm_add
import io.github.tavantuan24.asalife.resources.schedule_confirm_replace
import io.github.tavantuan24.asalife.resources.schedule_conflict
import io.github.tavantuan24.asalife.resources.schedule_empty
import io.github.tavantuan24.asalife.resources.schedule_interpret
import io.github.tavantuan24.asalife.resources.schedule_next_week
import io.github.tavantuan24.asalife.resources.schedule_overnight
import io.github.tavantuan24.asalife.resources.schedule_phrase
import io.github.tavantuan24.asalife.resources.schedule_preview
import io.github.tavantuan24.asalife.resources.schedule_previous_week
import io.github.tavantuan24.asalife.resources.schedule_title
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

private val hourHeight = 48.dp
private val columnWidth = 84.dp
private val gutterWidth = 52.dp

@Composable
fun ScheduleScreen(
    state: ScheduleUiState,
    onShiftWeek: (Int) -> Unit,
    onBeginAdd: () -> Unit,
    onBeginEdit: (String) -> Unit,
    onEdit: (ScheduleEditor) -> Unit,
    onDismissEditor: () -> Unit,
    onSaveEditor: () -> Unit,
    onDelete: (String) -> Unit,
    onSkipDate: (String, String) -> Unit,
    onPhrase: (String) -> Unit,
    onInterpret: () -> Unit,
    onEditPreview: (Int, ScheduleInterval) -> Unit,
    onCancelPreview: () -> Unit,
    onConfirmPreview: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val agenda = LocalDensity.current.fontScale >= 1.3f || talkBackEnabled()
    val days = weekDates(state.weekStart)
    Column(
        modifier.fillMaxSize().padding(12.dp).testTag("schedule_root"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(Res.string.schedule_title), style = MaterialTheme.typography.headlineSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { onShiftWeek(-1) }, modifier = Modifier.testTag("schedule_previous_week")) {
                Text(stringResource(Res.string.schedule_previous_week))
            }
            Text("${days.first().dayOfMonth}/${days.first().monthNumber} – ${days.last().dayOfMonth}/${days.last().monthNumber}")
            TextButton(onClick = { onShiftWeek(1) }, modifier = Modifier.testTag("schedule_next_week")) {
                Text(stringResource(Res.string.schedule_next_week))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onBeginAdd, modifier = Modifier.testTag("schedule_add")) {
                Text(stringResource(Res.string.schedule_add))
            }
            Button(onClick = onInterpret, enabled = !state.asking, modifier = Modifier.testTag("schedule_interpret")) {
                Text(stringResource(Res.string.schedule_interpret))
            }
        }
        OutlinedTextField(
            value = state.phrase,
            onValueChange = onPhrase,
            modifier = Modifier.fillMaxWidth().testTag("schedule_phrase"),
            label = { Text(stringResource(Res.string.schedule_phrase)) },
            minLines = 2,
        )
        if (state.message != null) {
            Text(state.message, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("schedule_message"))
        }
        if (state.rules.isEmpty() && state.ready) {
            Text(stringResource(Res.string.schedule_empty), modifier = Modifier.testTag("schedule_empty"))
        }
        if (agenda) {
            Agenda(days, state.rules, onBeginEdit, onSkipDate)
        } else {
            WeekGrid(days, state.rules, onBeginEdit)
        }
    }
    state.editor?.let { editor ->
        EditorDialog(editor, onEdit, onDismissEditor, onSaveEditor, onDelete)
    }
    state.preview?.let { preview ->
        PreviewDialog(preview, onEditPreview, onCancelPreview, onConfirmPreview)
    }
}

@Composable
private fun WeekGrid(
    days: List<LocalDate>,
    rules: List<ScheduleInterval>,
    onBeginEdit: (String) -> Unit,
) {
    val vertical = rememberScrollState()
    val horizontal = rememberScrollState()
    val density = LocalDensity.current
    LaunchedEffect(Unit) {
        vertical.scrollTo(with(density) { (hourHeight * 6).roundToPx() })
    }
    Column(Modifier.testTag("schedule_grid")) {
        Row {
            Box(Modifier.width(gutterWidth))
            Row(Modifier.horizontalScroll(horizontal)) {
                days.forEach { day ->
                    Text(
                        shortDay(day),
                        modifier = Modifier.width(columnWidth).padding(4.dp).testTag("schedule_day_${day.dayOfWeek.name}"),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
        Row(Modifier.verticalScroll(vertical)) {
            Column(Modifier.width(gutterWidth)) {
                repeat(24) { hour ->
                    Text(
                        hour.toString().padStart(2, '0') + ":00",
                        modifier = Modifier.height(hourHeight).testTag("schedule_hour_$hour"),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
            Row(Modifier.horizontalScroll(horizontal)) {
                days.forEach { day ->
                    DayColumn(day, segmentsOn(day, rules), onBeginEdit)
                }
            }
        }
    }
}

@Composable
private fun DayColumn(
    day: LocalDate,
    segments: List<DaySegment>,
    onBeginEdit: (String) -> Unit,
) {
    Box(
        Modifier
            .width(columnWidth)
            .height(hourHeight * 24)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
    ) {
        segments.forEach { segment ->
            val top = hourHeight * (segment.startMinute / 60f)
            val height = (hourHeight * ((segment.endMinute - segment.startMinute) / 60f)).coerceAtLeast(22.dp)
            val spoken = "${dayHeader(day)} ${segment.title} ${formatMinute(segment.startMinute)}–${formatMinute(segment.endMinute)}"
            Text(
                text = segment.title,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier
                    .offset(y = top)
                    .padding(horizontal = 2.dp)
                    .fillMaxWidth()
                    .heightIn(min = height)
                    .clip(RoundedCornerShape(8.dp))
                    .background(categoryColor(segment.category))
                    .clickable { onBeginEdit(segment.intervalId) }
                    .padding(4.dp)
                    .semantics { contentDescription = spoken }
                    .testTag("schedule_event_${segment.intervalId}_${day}"),
            )
        }
    }
}

@Composable
private fun Agenda(
    days: List<LocalDate>,
    rules: List<ScheduleInterval>,
    onBeginEdit: (String) -> Unit,
    onSkipDate: (String, String) -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).testTag("schedule_agenda"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        days.forEach { day ->
            Text(dayHeader(day), style = MaterialTheme.typography.titleMedium)
            val segments = segmentsOn(day, rules)
            if (segments.isEmpty()) {
                Text(stringResource(Res.string.schedule_empty))
            }
            segments.forEach { segment ->
                val spoken = "${dayHeader(day)}, ${segment.title}, ${formatMinute(segment.startMinute)} đến ${formatMinute(segment.endMinute)}"
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(categoryColor(segment.category))
                        .clickable { onBeginEdit(segment.intervalId) }
                        .padding(12.dp)
                        .semantics { contentDescription = spoken },
                ) {
                    Text("${formatMinute(segment.startMinute)}–${formatMinute(segment.endMinute)}  ${segment.title}")
                    Text(categoryLabel(segment.category), style = MaterialTheme.typography.bodyMedium)
                    if (segment.overnightTail) Text(stringResource(Res.string.schedule_overnight))
                    TextButton(onClick = { onSkipDate(segment.intervalId, day.toString()) }) {
                        Text(stringResource(Res.string.schedule_agenda))
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorDialog(
    editor: ScheduleEditor,
    onEdit: (ScheduleEditor) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onDelete: (String) -> Unit,
) {
    val overnight = run {
        val start = io.github.tavantuan24.asalife.domain.schedule.parseMinute(editor.start)
        val end = io.github.tavantuan24.asalife.domain.schedule.parseMinute(editor.end)
        start != null && end != null && end in 1 until start
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(onClick = onSave, modifier = Modifier.testTag("schedule_save")) { Text("Lưu") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.schedule_cancel)) }
        },
        title = { Text(if (editor.id.isBlank()) "Thêm việc" else "Sửa việc") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(editor.title, { onEdit(editor.copy(title = it)) }, label = { Text("Tên") }, modifier = Modifier.testTag("schedule_editor_title"))
                OutlinedTextField(editor.start, { onEdit(editor.copy(start = it)) }, label = { Text("Bắt đầu") }, modifier = Modifier.testTag("schedule_editor_start"))
                OutlinedTextField(editor.end, { onEdit(editor.copy(end = it)) }, label = { Text("Kết thúc") }, modifier = Modifier.testTag("schedule_editor_end"))
                OutlinedTextField(
                    editor.date,
                    { onEdit(editor.copy(date = it)) },
                    label = { Text("Ngày riêng (yyyy-MM-dd), để trống nếu lặp tuần") },
                    modifier = Modifier.testTag("schedule_editor_date"),
                )
                if (overnight) Text(stringResource(Res.string.schedule_overnight))
                if (editor.error != null) Text(editor.error, color = MaterialTheme.colorScheme.error)
                if (editor.id.isNotBlank()) {
                    TextButton(onClick = { onDelete(editor.id) }, modifier = Modifier.testTag("schedule_delete")) {
                        Text("Xóa cả lịch")
                    }
                }
            }
        },
    )
}

@Composable
private fun PreviewDialog(
    preview: SchedulePreview,
    onEdit: (Int, ScheduleInterval) -> Unit,
    onCancel: () -> Unit,
    onConfirm: (Boolean) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        confirmButton = {
            Button(onClick = { onConfirm(false) }, modifier = Modifier.testTag("schedule_confirm_add")) {
                Text(stringResource(Res.string.schedule_confirm_add))
            }
        },
        dismissButton = {
            Column {
                if (preview.conflicts.isNotEmpty()) {
                    TextButton(onClick = { onConfirm(true) }, modifier = Modifier.testTag("schedule_confirm_replace")) {
                        Text(stringResource(Res.string.schedule_confirm_replace))
                    }
                }
                TextButton(onClick = onCancel, modifier = Modifier.testTag("schedule_preview_cancel")) {
                    Text(stringResource(Res.string.schedule_cancel))
                }
            }
        },
        title = { Text(stringResource(Res.string.schedule_preview)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                preview.note?.let { Text(it) }
                if (preview.events.any { it.ambiguous }) {
                    Text("Đây là giờ đề xuất. Sửa trước khi lưu.")
                }
                if (preview.conflicts.isNotEmpty()) {
                    Text(stringResource(Res.string.schedule_conflict), modifier = Modifier.testTag("schedule_conflict"))
                }
                preview.events.forEachIndexed { index, event ->
                    val label = "${event.title} ${formatMinute(event.startMinute)}–${formatMinute(event.endMinute)}"
                    Text(label, modifier = Modifier.testTag("schedule_preview_$index"))
                    OutlinedTextField(
                        value = formatMinute(event.startMinute),
                        onValueChange = { text ->
                            val start = io.github.tavantuan24.asalife.domain.schedule.parseMinute(text) ?: return@OutlinedTextField
                            onEdit(index, event.copy(startMinute = start))
                        },
                        label = { Text("Bắt đầu") },
                    )
                }
            }
        },
    )
}

@Composable
private fun categoryColor(category: ScheduleCategory): Color = when (category) {
    ScheduleCategory.WORK -> MaterialTheme.colorScheme.primaryContainer
    ScheduleCategory.STUDY -> MaterialTheme.colorScheme.secondaryContainer
    ScheduleCategory.HEALTH -> MaterialTheme.colorScheme.tertiaryContainer
    ScheduleCategory.MEAL -> MaterialTheme.colorScheme.surfaceVariant
    ScheduleCategory.MEETING -> MaterialTheme.colorScheme.primaryContainer
    ScheduleCategory.REST -> MaterialTheme.colorScheme.surfaceVariant
}

private fun categoryLabel(category: ScheduleCategory): String = when (category) {
    ScheduleCategory.WORK -> "Công việc"
    ScheduleCategory.STUDY -> "Học tập"
    ScheduleCategory.HEALTH -> "Sức khỏe"
    ScheduleCategory.MEAL -> "Ăn uống"
    ScheduleCategory.MEETING -> "Cuộc họp"
    ScheduleCategory.REST -> "Nghỉ ngơi"
}

private fun shortDay(day: LocalDate): String = when (day.dayOfWeek) {
    kotlinx.datetime.DayOfWeek.MONDAY -> "T2"
    kotlinx.datetime.DayOfWeek.TUESDAY -> "T3"
    kotlinx.datetime.DayOfWeek.WEDNESDAY -> "T4"
    kotlinx.datetime.DayOfWeek.THURSDAY -> "T5"
    kotlinx.datetime.DayOfWeek.FRIDAY -> "T6"
    kotlinx.datetime.DayOfWeek.SATURDAY -> "T7"
    kotlinx.datetime.DayOfWeek.SUNDAY -> "CN"
}

private fun dayHeader(day: LocalDate): String = when (day.dayOfWeek) {
    kotlinx.datetime.DayOfWeek.MONDAY -> "Thứ Hai ${day.dayOfMonth}"
    kotlinx.datetime.DayOfWeek.TUESDAY -> "Thứ Ba ${day.dayOfMonth}"
    kotlinx.datetime.DayOfWeek.WEDNESDAY -> "Thứ Tư ${day.dayOfMonth}"
    kotlinx.datetime.DayOfWeek.THURSDAY -> "Thứ Năm ${day.dayOfMonth}"
    kotlinx.datetime.DayOfWeek.FRIDAY -> "Thứ Sáu ${day.dayOfMonth}"
    kotlinx.datetime.DayOfWeek.SATURDAY -> "Thứ Bảy ${day.dayOfMonth}"
    kotlinx.datetime.DayOfWeek.SUNDAY -> "Chủ nhật ${day.dayOfMonth}"
}
