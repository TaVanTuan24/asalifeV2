package io.github.tavantuan24.asalife.feature.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.domain.schedule.DaySegment
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday
import io.github.tavantuan24.asalife.domain.schedule.TEMPLATE_END_MINUTE
import io.github.tavantuan24.asalife.domain.schedule.TEMPLATE_START_MINUTE
import io.github.tavantuan24.asalife.domain.schedule.formatMinute
import io.github.tavantuan24.asalife.domain.schedule.isFixedWeeklyTemplate
import io.github.tavantuan24.asalife.domain.schedule.parseMinute
import io.github.tavantuan24.asalife.domain.schedule.templateBlockReason
import io.github.tavantuan24.asalife.domain.schedule.templateSegments
import io.github.tavantuan24.asalife.feature.home.CloseOnBack
import io.github.tavantuan24.asalife.feature.home.PlusGlyph
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.schedule_add
import io.github.tavantuan24.asalife.resources.schedule_ai
import io.github.tavantuan24.asalife.resources.schedule_ai_hint
import io.github.tavantuan24.asalife.resources.schedule_back
import io.github.tavantuan24.asalife.resources.schedule_cancel
import io.github.tavantuan24.asalife.resources.schedule_confirm_add
import io.github.tavantuan24.asalife.resources.schedule_confirm_replace
import io.github.tavantuan24.asalife.resources.schedule_conflict
import io.github.tavantuan24.asalife.resources.schedule_empty
import io.github.tavantuan24.asalife.resources.schedule_fixed
import io.github.tavantuan24.asalife.resources.schedule_interpret
import io.github.tavantuan24.asalife.resources.schedule_legacy_dated
import io.github.tavantuan24.asalife.resources.schedule_legacy_outside
import io.github.tavantuan24.asalife.resources.schedule_preview
import io.github.tavantuan24.asalife.resources.schedule_send
import io.github.tavantuan24.asalife.resources.schedule_title
import org.jetbrains.compose.resources.stringResource

private val gutterWidth = 36.dp
private val dayStartHour = TEMPLATE_START_MINUTE / 60
private val dayEndHour = TEMPLATE_END_MINUTE / 60
private const val HOUR_SPAN = 16

@Composable
fun ScheduleScreen(
    state: ScheduleUiState,
    onBack: () -> Unit,
    onBeginAdd: () -> Unit,
    onBeginEdit: (String) -> Unit,
    onEdit: (ScheduleEditor) -> Unit,
    onDismissEditor: () -> Unit,
    onSaveEditor: () -> Unit,
    onDelete: (String) -> Unit,
    onOpenAi: () -> Unit,
    onCloseAi: () -> Unit,
    onPhrase: (String) -> Unit,
    onInterpret: () -> Unit,
    onEditPreview: (Int, ScheduleInterval) -> Unit,
    onCancelPreview: () -> Unit,
    onConfirmPreview: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val agenda = LocalDensity.current.fontScale >= 1.3f || talkBackEnabled()
    val weekly = state.rules.filter(::isFixedWeeklyTemplate)
    val outside = state.rules.filter { it.localDate.isNullOrBlank() && !isFixedWeeklyTemplate(it) }
    val dated = state.rules.filter { !it.localDate.isNullOrBlank() }
    CloseOnBack(enabled = state.sheetOpen, onBack = onCloseAi)
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).testTag("schedule_root")) {
        Column(Modifier.fillMaxSize().padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 64.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack, modifier = Modifier.testTag("schedule_back")) {
                    Text(stringResource(Res.string.schedule_back))
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(Res.string.schedule_title), style = MaterialTheme.typography.titleLarge)
                    Text(
                        stringResource(Res.string.schedule_fixed),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                TextButton(onClick = onBeginAdd, modifier = Modifier.testTag("schedule_add")) {
                    Text(stringResource(Res.string.schedule_add))
                }
            }
            if (weekly.isEmpty() && state.ready) {
                Text(
                    stringResource(Res.string.schedule_empty),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp).testTag("schedule_empty"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (agenda) {
                Agenda(weekly, onBeginEdit, Modifier.weight(1f))
            } else {
                WeekGrid(weekly, onBeginEdit, Modifier.weight(1f))
            }
            Legend()
            if (outside.isNotEmpty() || dated.isNotEmpty()) {
                LegacyNotes(outside, dated, onBeginEdit)
            }
        }
        AiButton(onOpenAi, Modifier.align(Alignment.BottomEnd).padding(12.dp))
    }
    state.editor?.let { EditorDialog(it, onEdit, onDismissEditor, onSaveEditor, onDelete) }
    if (state.sheetOpen) {
        AiSheet(state, onPhrase, onInterpret, onCloseAi)
    }
    state.preview?.let { PreviewDialog(it, state.message, onEditPreview, onCancelPreview, onConfirmPreview) }
}

@Composable
private fun WeekGrid(
    rules: List<ScheduleInterval>,
    onBeginEdit: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()
    val line = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    BoxWithConstraints(modifier.fillMaxWidth().testTag("schedule_grid")) {
        val header = 28.dp
        val hourHeight = ((maxHeight - header) / HOUR_SPAN).coerceAtLeast(28.dp)
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().height(header), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(gutterWidth))
                ScheduleWeekday.entries.forEach { day ->
                    Text(
                        shortDay(day),
                        modifier = Modifier.weight(1f).testTag("schedule_day_${day.name}"),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                }
            }
            Row(Modifier.weight(1f).verticalScroll(scroll).fillMaxWidth()) {
                Box(Modifier.width(gutterWidth).height(hourHeight * HOUR_SPAN)) {
                    for (hour in dayStartHour..dayEndHour) {
                        val y = hourHeight * (hour - dayStartHour) - if (hour == dayEndHour) 12.dp else 0.dp
                        Text(
                            hour.toString().padStart(2, '0') + ":00",
                            modifier = Modifier
                                .offset(y = y)
                                .testTag("schedule_hour_$hour"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                ScheduleWeekday.entries.forEach { day ->
                    DayColumn(
                        day,
                        templateSegments(day, rules),
                        line,
                        hourHeight,
                        onBeginEdit,
                        Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun DayColumn(
    day: ScheduleWeekday,
    segments: List<DaySegment>,
    line: Color,
    hourHeight: Dp,
    onBeginEdit: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .height(hourHeight * HOUR_SPAN)
            .border(0.5.dp, line),
    ) {
        for (hour in 0 until HOUR_SPAN) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .offset(y = hourHeight * hour)
                    .background(line),
            )
        }
        segments.forEach { segment ->
            val top = hourHeight * ((segment.startMinute - TEMPLATE_START_MINUTE) / 60f)
            val height = (hourHeight * ((segment.endMinute - segment.startMinute) / 60f)).coerceAtLeast(22.dp)
            val colors = categoryColors(segment.category)
            val spoken = "${shortDay(day)} ${segment.title} ${formatMinute(segment.startMinute)} đến ${formatMinute(segment.endMinute)} ${categorySpoken(segment.category)}"
            Column(
                Modifier
                    .offset(y = top)
                    .padding(horizontal = 1.dp)
                    .fillMaxWidth()
                    .heightIn(min = height)
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.first)
                    .clickable { onBeginEdit(segment.intervalId) }
                    .padding(horizontal = 2.dp, vertical = 1.dp)
                    .semantics { contentDescription = spoken }
                    .testTag("schedule_event_${segment.intervalId}_${day.name}"),
            ) {
                val minutes = segment.endMinute - segment.startMinute
                Text(
                    segment.title,
                    color = colors.second,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = if (minutes >= 120) 2 else 3,
                    overflow = TextOverflow.Ellipsis,
                )
                if (minutes >= 120) {
                    Text(
                        formatMinute(segment.startMinute),
                        color = colors.second,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                    )
                    Text(
                        formatMinute(segment.endMinute),
                        color = colors.second,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun Agenda(
    rules: List<ScheduleInterval>,
    onBeginEdit: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).testTag("schedule_agenda"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ScheduleWeekday.entries.forEach { day ->
            Text(longDay(day), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            val segments = templateSegments(day, rules)
            if (segments.isEmpty()) {
                Text(stringResource(Res.string.schedule_empty), style = MaterialTheme.typography.bodyMedium)
            }
            segments.forEach { segment ->
                val colors = categoryColors(segment.category)
                val spoken = "${longDay(day)}, ${segment.title}, ${formatMinute(segment.startMinute)} đến ${formatMinute(segment.endMinute)}, ${categoryLabel(segment.category)}"
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.first)
                        .clickable { onBeginEdit(segment.intervalId) }
                        .padding(12.dp)
                        .semantics { contentDescription = spoken }
                        .testTag("schedule_event_${segment.intervalId}_${day.name}"),
                ) {
                    Text(
                        "${formatMinute(segment.startMinute)}–${formatMinute(segment.endMinute)}  ${segment.title}",
                        color = colors.second,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(categorySpoken(segment.category), color = colors.second, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Legend() {
    FlowRow(
        Modifier.fillMaxWidth().padding(top = 6.dp).testTag("schedule_legend"),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ScheduleCategory.entries.forEach { category ->
            val colors = categoryColors(category)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(colors.first).border(1.dp, colors.second, CircleShape))
                Text(
                    categoryLabel(category),
                    modifier = Modifier.padding(start = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun LegacyNotes(
    outside: List<ScheduleInterval>,
    dated: List<ScheduleInterval>,
    onBeginEdit: (String) -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().heightIn(max = 120.dp).verticalScroll(rememberScrollState()).padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (outside.isNotEmpty()) {
            Text(stringResource(Res.string.schedule_legacy_outside), style = MaterialTheme.typography.labelMedium)
            outside.forEach { rule -> LegacyRow(rule, onBeginEdit) }
        }
        if (dated.isNotEmpty()) {
            Text(stringResource(Res.string.schedule_legacy_dated), style = MaterialTheme.typography.labelMedium)
            dated.forEach { rule -> LegacyRow(rule, onBeginEdit) }
        }
    }
}

@Composable
private fun LegacyRow(rule: ScheduleInterval, onBeginEdit: (String) -> Unit) {
    val whenText = rule.localDate ?: weekdayNames(rule.weekdaysMask)
    Text(
        "${rule.title} ${formatMinute(rule.startMinute)}–${formatMinute(rule.endMinute)} · $whenText",
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable { onBeginEdit(rule.id) }
            .padding(vertical = 4.dp)
            .testTag("schedule_legacy_${rule.id}"),
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun AiButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = stringResource(Res.string.schedule_ai)
    Surface(
        modifier = modifier
            .size(48.dp)
            .testTag("schedule_ai")
            .semantics { contentDescription = label }
            .clickable(role = Role.Button, onClick = onClick),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shadowElevation = 3.dp,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            PlusGlyph(MaterialTheme.colorScheme.onPrimary)
        }
    }
}

@Composable
private fun AiSheet(
    state: ScheduleUiState,
    onPhrase: (String) -> Unit,
    onInterpret: () -> Unit,
    onClose: () -> Unit,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    val close = {
        focus.clearFocus()
        keyboard?.hide()
        onClose()
    }
    Box(
        Modifier
            .fillMaxSize()
            .imePadding()
            .background(Color.Black.copy(alpha = 0.35f))
            .clickable(onClick = close)
            .testTag("schedule_ai_sheet"),
    ) {
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(MaterialTheme.colorScheme.surface)
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(stringResource(Res.string.schedule_ai), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(Res.string.schedule_ai_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = state.phrase,
                    onValueChange = onPhrase,
                    modifier = Modifier.fillMaxWidth().testTag("schedule_phrase"),
                    label = { Text(stringResource(Res.string.schedule_ai)) },
                    minLines = 2,
                    maxLines = 4,
                )
                if (state.asking) {
                    CircularProgressIndicator(Modifier.size(24.dp).testTag("schedule_ai_loading"))
                }
                if (state.message != null) {
                    Text(scheduleMessage(state.message), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("schedule_message"))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = close, modifier = Modifier.testTag("schedule_ai_cancel")) {
                    Text(stringResource(Res.string.schedule_cancel))
                }
                Button(
                    onClick = {
                        focus.clearFocus()
                        keyboard?.hide()
                        onInterpret()
                    },
                    enabled = !state.asking && state.phrase.isNotBlank(),
                    modifier = Modifier.testTag("schedule_interpret"),
                ) {
                    Text(stringResource(Res.string.schedule_send))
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
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(onClick = onSave, modifier = Modifier.testTag("schedule_save")) { Text("Lưu") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.schedule_cancel)) }
        },
        title = { Text(if (editor.id.isBlank()) "Thêm việc lặp" else "Sửa việc") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (editor.legacyDate == null) {
                        "Lịch này lặp mỗi tuần vào các thứ đã chọn."
                    } else {
                        "Việc một ngày ${editor.legacyDate}. Không đổi thành lịch lặp."
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    editor.title,
                    { onEdit(editor.copy(title = it)) },
                    label = { Text("Tên") },
                    modifier = Modifier.testTag("schedule_editor_title"),
                )
                OutlinedTextField(
                    editor.start,
                    { onEdit(editor.copy(start = it)) },
                    label = { Text("Bắt đầu") },
                    modifier = Modifier.testTag("schedule_editor_start"),
                )
                OutlinedTextField(
                    editor.end,
                    { onEdit(editor.copy(end = it)) },
                    label = { Text("Kết thúc") },
                    modifier = Modifier.testTag("schedule_editor_end"),
                )
                if (editor.legacyDate == null) {
                    WeekdayToggles(editor.weekdaysMask) { mask -> onEdit(editor.copy(weekdaysMask = mask)) }
                } else {
                    Text(editor.legacyDate, modifier = Modifier.testTag("schedule_legacy_date"))
                }
                CategoryPicker(editor.category) { onEdit(editor.copy(category = it)) }
                if (editor.error != null) {
                    Text(scheduleMessage(editor.error), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("schedule_editor_error"))
                }
                if (editor.id.isNotBlank()) {
                    TextButton(onClick = { onDelete(editor.id) }, modifier = Modifier.testTag("schedule_delete")) {
                        Text("Xóa việc này")
                    }
                }
            }
        },
    )
}

@Composable
private fun WeekdayToggles(mask: Int, onChange: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
        ScheduleWeekday.entries.forEach { day ->
            val selected = mask and day.bit != 0
            val colors = if (selected) {
                MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
            }
            Text(
                shortDay(day),
                color = colors.second,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.first)
                    .clickable {
                        val next = if (selected) mask and day.bit.inv() else mask or day.bit
                        onChange(next)
                    }
                    .padding(vertical = 8.dp)
                    .testTag("schedule_weekday_${day.name}"),
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
private fun CategoryPicker(selected: ScheduleCategory, onSelect: (ScheduleCategory) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ScheduleCategory.entries.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { category ->
                    val colors = categoryColors(category)
                    Text(
                        categoryLabel(category),
                        color = colors.second,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (category == selected) colors.first else MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { onSelect(category) }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("schedule_category_${category.name}"),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewDialog(
    preview: SchedulePreview,
    message: String?,
    onEdit: (Int, ScheduleInterval) -> Unit,
    onCancel: () -> Unit,
    onConfirm: (Boolean) -> Unit,
) {
    val blocked = preview.events.firstNotNullOfOrNull(::templateBlockReason)
    AlertDialog(
        onDismissRequest = onCancel,
        confirmButton = {
            Button(onClick = { onConfirm(false) }, modifier = Modifier.testTag("schedule_confirm_add")) {
                Text(stringResource(Res.string.schedule_confirm_add))
            }
        },
        dismissButton = {
            Column {
                if (preview.conflicts.isNotEmpty() && blocked == null) {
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
                Text("Giờ dưới đây là đề xuất. Lưu chỉ khi bạn xác nhận.")
                if (preview.events.any { it.ambiguous }) {
                    Text("Đây là giờ đề xuất. Sửa trước khi lưu.")
                }
                if (blocked != null || message != null) {
                    Text(
                        scheduleMessage(message ?: blocked ?: "window"),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("schedule_preview_blocked"),
                    )
                }
                if (preview.conflicts.isNotEmpty()) {
                    Text(stringResource(Res.string.schedule_conflict), modifier = Modifier.testTag("schedule_conflict"))
                }
                preview.events.forEachIndexed { index, event ->
                    val days = event.localDate ?: weekdayNames(event.weekdaysMask)
                    Text(
                        "${event.title} ${formatMinute(event.startMinute)}–${formatMinute(event.endMinute)} · $days",
                        modifier = Modifier.testTag("schedule_preview_$index"),
                    )
                    OutlinedTextField(
                        value = formatMinute(event.startMinute),
                        onValueChange = { text ->
                            val start = parseMinute(text) ?: return@OutlinedTextField
                            onEdit(index, event.copy(startMinute = start))
                        },
                        label = { Text("Bắt đầu") },
                    )
                    OutlinedTextField(
                        value = formatMinute(event.endMinute),
                        onValueChange = { text ->
                            val end = parseMinute(text) ?: return@OutlinedTextField
                            onEdit(index, event.copy(endMinute = end))
                        },
                        label = { Text("Kết thúc") },
                    )
                }
            }
        },
    )
}

@Composable
private fun categoryColors(category: ScheduleCategory): Pair<Color, Color> {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val light = when (category) {
        ScheduleCategory.WORK -> Color(0xFFE6DEFF) to Color(0xFF241448)
        ScheduleCategory.STUDY -> Color(0xFFD9ECFF) to Color(0xFF102033)
        ScheduleCategory.HEALTH -> Color(0xFFDDF5E4) to Color(0xFF10301A)
        ScheduleCategory.MEAL -> Color(0xFFFFE6CC) to Color(0xFF3F2410)
        ScheduleCategory.MEETING -> Color(0xFFF3D9FF) to Color(0xFF2A1848)
        ScheduleCategory.REST -> Color(0xFFFFF3C4) to Color(0xFF3A3010)
    }
    val night = when (category) {
        ScheduleCategory.WORK -> Color(0xFF4C3A7A) to Color(0xFFE6DEFF)
        ScheduleCategory.STUDY -> Color(0xFF1E3A5F) to Color(0xFFD9ECFF)
        ScheduleCategory.HEALTH -> Color(0xFF1C4A32) to Color(0xFFDDF5E4)
        ScheduleCategory.MEAL -> Color(0xFF5C3A1E) to Color(0xFFFFE6CC)
        ScheduleCategory.MEETING -> Color(0xFF4A2A62) to Color(0xFFF3D9FF)
        ScheduleCategory.REST -> Color(0xFF4A3E16) to Color(0xFFFFF3C4)
    }
    return if (dark) night else light
}

private fun categoryLabel(category: ScheduleCategory): String = when (category) {
    ScheduleCategory.WORK -> "Việc"
    ScheduleCategory.STUDY -> "Học"
    ScheduleCategory.HEALTH -> "Khỏe"
    ScheduleCategory.MEAL -> "Ăn"
    ScheduleCategory.MEETING -> "Họp"
    ScheduleCategory.REST -> "Nghỉ"
}

private fun categorySpoken(category: ScheduleCategory): String = when (category) {
    ScheduleCategory.WORK -> "Công việc"
    ScheduleCategory.STUDY -> "Học tập"
    ScheduleCategory.HEALTH -> "Sức khỏe"
    ScheduleCategory.MEAL -> "Ăn uống"
    ScheduleCategory.MEETING -> "Cuộc họp"
    ScheduleCategory.REST -> "Nghỉ ngơi"
}

private fun shortDay(day: ScheduleWeekday): String = when (day) {
    ScheduleWeekday.MONDAY -> "T2"
    ScheduleWeekday.TUESDAY -> "T3"
    ScheduleWeekday.WEDNESDAY -> "T4"
    ScheduleWeekday.THURSDAY -> "T5"
    ScheduleWeekday.FRIDAY -> "T6"
    ScheduleWeekday.SATURDAY -> "T7"
    ScheduleWeekday.SUNDAY -> "CN"
}

private fun longDay(day: ScheduleWeekday): String = when (day) {
    ScheduleWeekday.MONDAY -> "Thứ Hai"
    ScheduleWeekday.TUESDAY -> "Thứ Ba"
    ScheduleWeekday.WEDNESDAY -> "Thứ Tư"
    ScheduleWeekday.THURSDAY -> "Thứ Năm"
    ScheduleWeekday.FRIDAY -> "Thứ Sáu"
    ScheduleWeekday.SATURDAY -> "Thứ Bảy"
    ScheduleWeekday.SUNDAY -> "Chủ nhật"
}

private fun weekdayNames(mask: Int): String =
    ScheduleWeekday.fromMask(mask).joinToString(" ") { shortDay(it) }.ifBlank { "chưa chọn thứ" }

private fun scheduleMessage(code: String): String = when (code) {
    "window" -> "Chỉ lưu việc từ 06:00 đến 22:00. Giờ ngoài khoảng này chưa được lưu."
    "dated" -> "Việc theo một ngày cụ thể không được ghi thành lịch lặp. Dữ liệu cũ vẫn giữ nguyên."
    "time" -> "Giờ không hợp lệ."
    "title" -> "Hãy nhập tên, tối đa 40 ký tự."
    "when" -> "Hãy chọn ít nhất một thứ."
    "offline", "unavailable" -> "Chưa kết nối được máy chủ. Lịch trên máy không đổi."
    "timeout" -> "Máy chủ phản hồi quá chậm. Hãy thử lại. Lịch trên máy không đổi."
    "http_503" -> "Dịch vụ điền lịch tạm thời chưa sẵn sàng. Hãy thử lại sau."
    "http_429" -> "Đã đạt giới hạn yêu cầu hôm nay. Hãy thử lại sau."
    "http_422" -> "Chưa hiểu được câu này. Hãy ghi rõ thứ và giờ bắt đầu, kết thúc."
    "http_500", "http_502", "http_504" -> "Máy chủ đang gặp lỗi. Hãy thử lại sau."
    "http_404" -> "Máy chủ chưa có mục điền lịch. Lịch trên máy không đổi."
    "json", "size", "request", "category", "day" -> "Câu chưa đọc được thành lịch. Chưa có gì được lưu."
    "save_failed" -> "Không lưu được. Dữ liệu cũ vẫn nguyên."
    else -> "Chưa lưu được."
}
