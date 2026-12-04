package io.github.tavantuan24.asalife.feature.schedule

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.components.AsaTextButton
import io.github.tavantuan24.asalife.app.components.AsaWeekdayPicker
import io.github.tavantuan24.asalife.app.components.TimeScreenScaffold
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday
import io.github.tavantuan24.asalife.domain.schedule.TEMPLATE_END_MINUTE
import io.github.tavantuan24.asalife.domain.schedule.TEMPLATE_START_MINUTE
import io.github.tavantuan24.asalife.domain.schedule.parseMinute
import io.github.tavantuan24.asalife.feature.alarm.AlarmTimeInput
import io.github.tavantuan24.asalife.feature.alarm.AlarmTimePicker
import io.github.tavantuan24.asalife.app.components.CloseOnBack
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.schedule_editor_category
import io.github.tavantuan24.asalife.resources.schedule_editor_days_hint
import io.github.tavantuan24.asalife.resources.schedule_editor_name
import io.github.tavantuan24.asalife.resources.schedule_editor_name_hint
import io.github.tavantuan24.asalife.resources.schedule_editor_pick_weekdays
import io.github.tavantuan24.asalife.resources.schedule_editor_preview
import io.github.tavantuan24.asalife.resources.schedule_time_done
import io.github.tavantuan24.asalife.resources.wp4_cancel
import io.github.tavantuan24.asalife.resources.wp4_delete_confirm_body
import io.github.tavantuan24.asalife.resources.wp4_delete_dated
import io.github.tavantuan24.asalife.resources.wp4_delete_rule
import io.github.tavantuan24.asalife.resources.wp4_discard
import io.github.tavantuan24.asalife.resources.wp4_discard_title
import io.github.tavantuan24.asalife.resources.wp4_editor_add
import io.github.tavantuan24.asalife.resources.wp4_editor_edit
import io.github.tavantuan24.asalife.resources.wp4_field_end
import io.github.tavantuan24.asalife.resources.wp4_field_start
import io.github.tavantuan24.asalife.resources.wp4_keep_editing
import io.github.tavantuan24.asalife.resources.wp4_legacy_keep
import io.github.tavantuan24.asalife.resources.wp4_save_schedule
import org.jetbrains.compose.resources.stringResource
import io.github.tavantuan24.asalife.app.components.scheduleWeekdayShort
import io.github.tavantuan24.asalife.app.components.scheduleWeekdayLong

private val CardShape = RoundedCornerShape(20.dp)
private val PreviewHeight = 200.dp
private val PreviewLabelColumn = 26.dp
private val PreviewGap = 3.dp

// Narrower day cells than this, or large text, fall back to wrapping chips so each day stays a full touch target.
private val MinDayCell = 44.dp

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
internal fun ScheduleEditorScreen(
    editor: ScheduleEditor,
    saving: Boolean,
    deleting: Boolean,
    onEdit: (ScheduleEditor) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier,
    operationError: String? = null,
    /** Saved rules; drawn faded behind the draft so overlaps show before saving. */
    rules: List<ScheduleInterval> = emptyList(),
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    val imeOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    var discard by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var picking by rememberSaveable { mutableStateOf<String?>(null) }
    val enabled = !saving && !deleting
    val dirty = editor.title != editor.baselineTitle ||
        editor.start != editor.baselineStart ||
        editor.end != editor.baselineEnd ||
        editor.weekdaysMask != editor.baselineMask ||
        editor.category != editor.baselineCategory
    val legacy = editor.legacyDate?.takeIf { it.isNotBlank() }
    fun goBack() {
        if (imeOpen) {
            focus.clearFocus()
            keyboard?.hide()
            return
        }
        if (dirty) discard = true else onBack()
    }
    CloseOnBack(enabled = !discard && !confirmDelete, onBack = ::goBack)
    TimeScreenScaffold(
        title = if (editor.creating) stringResource(Res.string.wp4_editor_add) else stringResource(Res.string.wp4_editor_edit),
        onBack = ::goBack,
        modifier = modifier,
        backTag = "schedule_back",
        actions = {
            AsaPrimaryButton(
                label = stringResource(Res.string.wp4_save_schedule),
                onClick = onSave,
                enabled = enabled,
                loading = saving,
                modifier = Modifier.fillMaxWidth().testTag("schedule_save"),
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .testTag("editor_body_scroll")
                .padding(AsaSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AsaSpacing.sm),
        ) {
            if (legacy != null || editor.originalStart != null) {
                Text(stringResource(Res.string.wp4_legacy_keep), style = MaterialTheme.typography.bodyMedium)
            }
            if (legacy == null) {
                ScheduleEditorPreview(
                    editor = editor,
                    rules = rules,
                    enabled = enabled,
                    onMask = { onEdit(editor.copy(weekdaysMask = it)) },
                )
            } else {
                EditorCard {
                    Text(legacyDateLabel(legacy), modifier = Modifier.testTag("schedule_legacy_date"))
                }
            }
            NameCard(title = editor.title, onTitle = { onEdit(editor.copy(title = it.take(80))) })
            Row(horizontalArrangement = Arrangement.spacedBy(AsaSpacing.sm)) {
                ScheduleTimeButton(
                    label = stringResource(Res.string.wp4_field_start),
                    value = editor.start,
                    selected = picking == "start",
                    onClick = { picking = if (picking == "start") null else "start" },
                    modifier = Modifier.weight(1f).testTag("schedule_editor_start"),
                )
                ScheduleTimeButton(
                    label = stringResource(Res.string.wp4_field_end),
                    value = editor.end,
                    selected = picking == "end",
                    onClick = { picking = if (picking == "end") null else "end" },
                    modifier = Modifier.weight(1f).testTag("schedule_editor_end"),
                )
            }
            picking?.let { field ->
                val start = field == "start"
                val reveal = remember { BringIntoViewRequester() }
                LaunchedEffect(field) {
                    withFrameNanos { }
                    reveal.bringIntoView()
                }
                EditorCard(Modifier.bringIntoViewRequester(reveal).testTag("schedule_time_picker")) {
                    Text(
                        stringResource(if (start) Res.string.wp4_field_start else Res.string.wp4_field_end),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    // key: switching between start and end must reset the wheel to that field's time.
                    key(field) {
                        AlarmTimePicker(
                            value = scheduleTimeInput(if (start) editor.start else editor.end),
                            onValueChange = { input ->
                                val text = input.hourText + ":" + input.minuteText
                                onEdit(if (start) editor.copy(start = text) else editor.copy(end = text))
                            },
                            enabled = enabled,
                            liveCommit = true,
                            wheel = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    AsaTextButton(
                        label = stringResource(Res.string.schedule_time_done),
                        onClick = { picking = null },
                        modifier = Modifier.align(Alignment.End).testTag("schedule_time_done"),
                    )
                }
            }
            CategoryCard(
                selected = editor.category,
                enabled = enabled,
                onPick = { onEdit(editor.copy(category = it)) },
            )
            val failure = editor.error ?: operationError
            failure?.let { code ->
                AsaStatusMessage(
                    text = scheduleMessage(code),
                    tone = AsaMessageTone.Error,
                    announce = true,
                    modifier = Modifier.testTag(if (editor.error != null) "schedule_editor_error" else "schedule_save_error"),
                )
            }
            if (!editor.creating) {
                AsaTextButton(
                    label = if (legacy == null) {
                        stringResource(Res.string.wp4_delete_rule)
                    } else {
                        stringResource(Res.string.wp4_delete_dated, legacyDateLabel(legacy))
                    },
                    onClick = { confirmDelete = true },
                    enabled = enabled,
                    modifier = Modifier.testTag("schedule_delete"),
                )
            }
        }
    }
    if (discard) {
        AlertDialog(
            onDismissRequest = { discard = false },
            title = { Text(stringResource(Res.string.wp4_discard_title)) },
            confirmButton = {
                AsaTextButton(stringResource(Res.string.wp4_keep_editing), { discard = false }, Modifier.testTag("schedule_keep_editing"))
            },
            dismissButton = {
                AsaTextButton(stringResource(Res.string.wp4_discard), {
                    discard = false
                    onBack()
                }, Modifier.testTag("schedule_discard"))
            },
        )
    }
    if (confirmDelete) {
        val label = if (legacy == null) {
            stringResource(Res.string.wp4_delete_rule)
        } else {
            stringResource(Res.string.wp4_delete_dated, legacyDateLabel(legacy))
        }
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(label) },
            text = { Text(stringResource(Res.string.wp4_delete_confirm_body)) },
            confirmButton = {
                AsaTextButton(stringResource(Res.string.wp4_cancel), { confirmDelete = false }, Modifier.testTag("schedule_delete_cancel"))
            },
            dismissButton = {
                AsaTextButton(label, {
                    confirmDelete = false
                    onDelete(editor.id)
                }, Modifier.testTag("schedule_delete_confirm"))
            },
        )
    }
}

/** "08:30" -> hour "08", minute "30"; a half-typed value keeps what was typed so the "time" error still shows. */
internal fun scheduleTimeInput(text: String): AlarmTimeInput {
    val parts = text.split(":", limit = 2)
    return AlarmTimeInput(hourText = parts[0].trim(), minuteText = parts.getOrElse(1) { "" }.trim())
}

@Composable
private fun EditorCard(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = AsaSpacing.md, vertical = AsaSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
        content = content,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduleEditorPreview(
    editor: ScheduleEditor,
    rules: List<ScheduleInterval>,
    enabled: Boolean,
    onMask: (Int) -> Unit,
) {
    val saved = remember(rules, editor.id) { gridBlocks(rules).filter { it.intervalId != editor.id } }
    val draft = remember(editor) {
        val start = parseMinute(editor.start)
        val end = parseMinute(editor.end)
        if (start == null || end == null) emptyList() else {
            val interval = ScheduleInterval(
                id = editor.id,
                title = editor.title,
                category = editor.category,
                weekdaysMask = editor.weekdaysMask,
                startMinute = start,
                endMinute = end,
            )
            gridBlocks(listOf(interval)).map { it.copy(style = GridBlockStyle.Draft) }
        }
    }
    val blocks = remember(saved, draft) { saved + draft }
    val lanes = remember(blocks) { gridLanes(blocks) }
    val previewLabel = stringResource(Res.string.schedule_editor_preview)
    val fontScale = LocalDensity.current.fontScale
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val cell = (maxWidth - PreviewLabelColumn - PreviewGap * 7) / 7
            val chips = cell < MinDayCell || fontScale >= 1.5f
            Column(verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs)) {
                if (chips) {
                    AsaWeekdayPicker(
                        mask = editor.weekdaysMask,
                        onChange = onMask,
                        enabled = enabled,
                        dayTagPrefix = "schedule_weekday",
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(PreviewGap), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(PreviewLabelColumn))
                    ScheduleWeekday.entries.forEach { day ->
                        val on = editor.weekdaysMask and day.bit != 0
                        if (chips) {
                            Text(
                                scheduleWeekdayShort(day),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                modifier = Modifier.weight(1f).clearAndSetSemantics { },
                            )
                        } else {
                            DayToggle(
                                day = day,
                                selected = on,
                                enabled = enabled,
                                onToggle = { onMask(if (on) editor.weekdaysMask and day.bit.inv() else editor.weekdaysMask or day.bit) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(PreviewHeight)
                        .semantics { contentDescription = previewLabel }
                        .testTag("schedule_editor_preview"),
                    horizontalArrangement = Arrangement.spacedBy(PreviewGap),
                ) {
                    Box(Modifier.width(PreviewLabelColumn).fillMaxHeight().clearAndSetSemantics { }) {
                        // Inner hours only: 7h and 22h would sit half outside the grid.
                        listOf(9, 12, 15, 18, 21).forEach { hour ->
                            Text(
                                hour.toString() + "h",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.offset(y = previewY(hour * 60) - 6.dp),
                            )
                        }
                    }
                    ScheduleWeekday.entries.forEach { day ->
                        BoxWithConstraints(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                .clearAndSetSemantics { },
                        ) {
                            blocks.filter { it.day == day }.forEach { block ->
                                val lane = lanes.getValue(block.key)
                                val width = maxWidth / lane.count
                                val colors = scheduleCategoryColors(block.category)
                                val isDraft = block.style == GridBlockStyle.Draft
                                PreviewBlock(
                                    start = block.startMinute,
                                    end = block.endMinute,
                                    color = if (isDraft) colors.container else colors.container.copy(alpha = 0.55f),
                                    border = colors.content.takeIf { isDraft },
                                    title = block.title.takeIf { isDraft && day == draft.firstOrNull()?.day },
                                    titleColor = colors.content,
                                    modifier = Modifier.offset(x = width * lane.index).width(width),
                                )
                            }
                        }
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AsaSpacing.xs)) {
            Text(
                stringResource(Res.string.schedule_editor_days_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            AsaTextButton(
                label = stringResource(Res.string.schedule_editor_pick_weekdays),
                onClick = { onMask(31) },
                enabled = enabled,
                modifier = Modifier.testTag("schedule_weekday_preset"),
            )
        }
    }
}

private fun previewY(minute: Int): Dp {
    val clamped = minute.coerceIn(TEMPLATE_START_MINUTE, TEMPLATE_END_MINUTE)
    return PreviewHeight * (clamped - TEMPLATE_START_MINUTE) / (TEMPLATE_END_MINUTE - TEMPLATE_START_MINUTE)
}

@Composable
private fun PreviewBlock(
    start: Int,
    end: Int,
    color: Color,
    border: Color? = null,
    title: String? = null,
    titleColor: Color = Color.Unspecified,
    modifier: Modifier = Modifier,
) {
    val top = previewY(start)
    val height = (previewY(end) - top).coerceAtLeast(4.dp)
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier
            .padding(horizontal = 1.dp)
            .offset(y = top)
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(color)
            .then(if (border != null) Modifier.border(1.5.dp, border, shape) else Modifier),
    ) {
        if (!title.isNullOrBlank()) {
            Text(
                title,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = titleColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(3.dp),
            )
        }
    }
}

@Composable
private fun DayToggle(
    day: ScheduleWeekday,
    selected: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spoken = scheduleWeekdayLong(day)
    val scheme = MaterialTheme.colorScheme
    // 48dp touch row, 40dp pill drawn inside it.
    Box(
        modifier
            .height(48.dp)
            .clip(CircleShape)
            .toggleable(value = selected, enabled = enabled, role = Role.Checkbox, onValueChange = { onToggle() })
            .semantics { contentDescription = spoken }
            .testTag("schedule_weekday_" + day.name),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clip(CircleShape)
                .background(if (selected) scheme.primary else scheme.surface)
                .then(if (selected) Modifier else Modifier.border(1.5.dp, scheme.outlineVariant, CircleShape)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                scheduleWeekdayShort(day),
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) scheme.onPrimary else scheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun NameCard(title: String, onTitle: (String) -> Unit) {
    val label = stringResource(Res.string.schedule_editor_name)
    val style = MaterialTheme.typography.titleLarge.copy(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.ExtraBold)
    EditorCard {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        BasicTextField(
            value = title,
            onValueChange = onTitle,
            singleLine = true,
            textStyle = style,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                .semantics { contentDescription = label }
                .testTag("schedule_editor_title"),
            decorationBox = { field ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (title.isEmpty()) {
                        Text(
                            stringResource(Res.string.schedule_editor_name_hint),
                            style = style.copy(fontWeight = FontWeight.Normal),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    field()
                }
            },
        )
    }
}

@Composable
private fun ScheduleTimeButton(
    label: String,
    value: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier
            .heightIn(min = 64.dp)
            .clip(CardShape)
            .background(if (selected) scheme.primaryContainer else scheme.surface)
            .then(if (selected) Modifier.border(2.dp, scheme.primary, CardShape) else Modifier)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { stateDescription = value }
            .padding(horizontal = AsaSpacing.md, vertical = AsaSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            Text(
                value.ifBlank { "--:--" },
                style = MaterialTheme.typography.headlineSmall,
                color = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
            )
        }
        val tint = scheme.onSurfaceVariant
        Canvas(Modifier.size(18.dp)) {
            val stroke = 1.8.dp.toPx()
            val r = size.minDimension / 2 - stroke
            drawCircle(tint, radius = r, style = Stroke(stroke))
            val c = center
            drawLine(tint, c, Offset(c.x, c.y - r * 0.55f), stroke, StrokeCap.Round)
            drawLine(tint, c, Offset(c.x + r * 0.4f, c.y + r * 0.25f), stroke, StrokeCap.Round)
        }
    }
}

@Composable
private fun CategoryCard(selected: ScheduleCategory, enabled: Boolean, onPick: (ScheduleCategory) -> Unit) {
    EditorCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(Res.string.schedule_editor_category),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(scheduleCategoryLabel(selected), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        }
        Row(
            Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            ScheduleCategory.entries.forEach { category ->
                CategorySwatch(category, category == selected, enabled) { onPick(category) }
            }
        }
    }
}

@Composable
private fun CategorySwatch(category: ScheduleCategory, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val colors = scheduleCategoryColors(category)
    val label = scheduleCategoryLabel(category)
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = label }
            .testTag("schedule_category_" + category.name),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(colors.container)
                .then(if (selected) Modifier.border(3.dp, colors.content, CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                val tint = colors.content
                Canvas(Modifier.size(16.dp)) {
                    val path = Path().apply {
                        moveTo(size.width * 0.18f, size.height * 0.52f)
                        lineTo(size.width * 0.42f, size.height * 0.76f)
                        lineTo(size.width * 0.84f, size.height * 0.28f)
                    }
                    drawPath(path, tint, style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round))
                }
            }
        }
    }
}

internal fun scheduleMessage(code: String): String = when (code) {
    "window" -> "Hiện lịch hỗ trợ từ 07:00 đến 22:00."
    "dated" -> "Việc theo một ngày cụ thể không được ghi thành lịch lặp. Dữ liệu cũ vẫn giữ nguyên."
    "time" -> "Nhập giờ theo dạng 08:30."
    "reversed" -> "Giờ kết thúc cần sau giờ bắt đầu."
    "title" -> "Đặt tên để dễ nhận ra việc này."
    "when" -> "Chọn ít nhất một ngày trong tuần."
    "offline", "unavailable" -> "Chưa kết nối được máy chủ. Lịch trên máy không đổi."
    "timeout" -> "Máy chủ phản hồi quá chậm. Hãy thử lại. Lịch trên máy không đổi."
    "http_503" -> "Dịch vụ điền lịch tạm thời chưa sẵn sàng. Hãy thử lại sau."
    "http_429" -> "Đã đạt giới hạn yêu cầu hôm nay. Hãy thử lại sau."
    "http_422" -> "Chưa hiểu được câu này. Hãy ghi rõ thứ và giờ bắt đầu, kết thúc."
    "http_500", "http_502", "http_504" -> "Máy chủ đang gặp lỗi. Hãy thử lại sau."
    "http_404" -> "Máy chủ chưa có mục điền lịch. Lịch trên máy không đổi."
    "json", "size", "request", "category", "day" -> "Câu chưa đọc được thành lịch. Chưa có gì được lưu."
    "save_failed" -> "Chưa lưu được. Nội dung bạn nhập vẫn được giữ."
    "preference" -> "Chưa nhớ được lựa chọn. Bạn vẫn dùng lịch được."
    else -> "Chưa lưu được."
}
