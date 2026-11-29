package io.github.tavantuan24.asalife.feature.schedule

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import io.github.tavantuan24.asalife.app.components.AsaChoiceChip
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.components.AsaTextButton
import io.github.tavantuan24.asalife.app.components.AsaWeekdayPicker
import io.github.tavantuan24.asalife.app.components.TimeScreenScaffold
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.feature.alarm.AlarmTimeInput
import io.github.tavantuan24.asalife.feature.alarm.AlarmTimePicker
import io.github.tavantuan24.asalife.feature.alarm.parseAlarmHour
import io.github.tavantuan24.asalife.feature.alarm.parseAlarmMinute
import io.github.tavantuan24.asalife.app.theme.Wp4Layout
import io.github.tavantuan24.asalife.resources.schedule_apply_time
import io.github.tavantuan24.asalife.feature.home.CloseOnBack
import io.github.tavantuan24.asalife.resources.Res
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
import io.github.tavantuan24.asalife.resources.wp4_field_title
import io.github.tavantuan24.asalife.resources.wp4_keep_editing
import io.github.tavantuan24.asalife.resources.wp4_legacy_keep
import io.github.tavantuan24.asalife.resources.wp4_repeat_weekly
import io.github.tavantuan24.asalife.resources.wp4_save_schedule
import io.github.tavantuan24.asalife.resources.wp4_weekday_preset
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalLayoutApi::class)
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
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    val imeOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    var discard by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var picking by rememberSaveable { mutableStateOf<String?>(null) }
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
    CloseOnBack(enabled = picking == null && !discard && !confirmDelete, onBack = ::goBack)
    TimeScreenScaffold(
        title = if (editor.creating) stringResource(Res.string.wp4_editor_add) else stringResource(Res.string.wp4_editor_edit),
        onBack = ::goBack,
        modifier = modifier,
        backTag = "schedule_back",
        actions = {
            AsaPrimaryButton(
                label = stringResource(Res.string.wp4_save_schedule),
                onClick = onSave,
                enabled = !saving && !deleting,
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
            Text(stringResource(Res.string.wp4_repeat_weekly) + " · 07:00–22:00", style = MaterialTheme.typography.bodyMedium)
            if (legacy != null || editor.originalStart != null) {
                Text(stringResource(Res.string.wp4_legacy_keep), style = MaterialTheme.typography.bodyMedium)
            }
            OutlinedTextField(
                value = editor.title,
                onValueChange = { onEdit(editor.copy(title = it.take(80))) },
                label = { Text(stringResource(Res.string.wp4_field_title)) },
                modifier = Modifier.fillMaxWidth().testTag("schedule_editor_title"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(AsaSpacing.sm)) {
                ScheduleTimeButton(
                    label = stringResource(Res.string.wp4_field_start),
                    value = editor.start,
                    selected = picking == "start",
                    onClick = { if (!saving && !deleting) picking = "start" },
                    modifier = Modifier.weight(1f).testTag("schedule_editor_start"),
                )
                ScheduleTimeButton(
                    label = stringResource(Res.string.wp4_field_end),
                    value = editor.end,
                    selected = picking == "end",
                    onClick = { if (!saving && !deleting) picking = "end" },
                    modifier = Modifier.weight(1f).testTag("schedule_editor_end"),
                )
            }
            if (legacy == null) {
                AsaWeekdayPicker(
                    mask = editor.weekdaysMask,
                    onChange = { onEdit(editor.copy(weekdaysMask = it)) },
                    enabled = !saving && !deleting,
                    dayTagPrefix = "schedule_weekday",
                )
                AsaTextButton(
                    label = stringResource(Res.string.wp4_weekday_preset),
                    onClick = { onEdit(editor.copy(weekdaysMask = 31)) },
                    enabled = !saving && !deleting,
                    modifier = Modifier.testTag("schedule_weekday_preset"),
                )
            } else {
                Text(legacyDateLabel(legacy), modifier = Modifier.testTag("schedule_legacy_date"))
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(AsaSpacing.sm), verticalArrangement = Arrangement.spacedBy(AsaSpacing.sm)) {
                ScheduleCategory.entries.forEach { category ->
                    AsaChoiceChip(
                        label = scheduleCategoryLabel(category),
                        selected = editor.category == category,
                        onClick = { onEdit(editor.copy(category = category)) },
                        modifier = Modifier.testTag("schedule_category_" + category.name),
                    )
                }
            }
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
                    enabled = !saving && !deleting,
                    modifier = Modifier.testTag("schedule_delete"),
                )
            }
        }
    }
    picking?.let { field ->
        key(editor.id, field) {
            val start = field == "start"
            ScheduleTimeDialog(
                label = stringResource(if (start) Res.string.wp4_field_start else Res.string.wp4_field_end),
                initial = scheduleTimeInput(if (start) editor.start else editor.end),
                onDismiss = { picking = null },
                onApply = { time ->
                    onEdit(if (start) editor.copy(start = time) else editor.copy(end = time))
                    picking = null
                },
            )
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
@Composable
private fun ScheduleTimeDialog(
    label: String,
    initial: AlarmTimeInput,
    onDismiss: () -> Unit,
    onApply: (String) -> Unit,
) {
    var hour by rememberSaveable { mutableStateOf(initial.hourText) }
    var minute by rememberSaveable { mutableStateOf(initial.minuteText) }
    val valid = parseAlarmHour(hour) != null && parseAlarmMinute(minute) != null
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                val numericOnly = maxHeight < 540.dp ||
                    LocalDensity.current.fontScale >= Wp4Layout.compactFontScale || talkBackEnabled()
                Column(Modifier.fillMaxSize().imePadding().padding(AsaSpacing.md)) {
                    Text(label, style = MaterialTheme.typography.titleLarge)
                    Column(
                        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = AsaSpacing.sm),
                    ) {
                        AlarmTimePicker(
                            value = AlarmTimeInput(hour, minute),
                            onValueChange = {
                                hour = it.hourText
                                minute = it.minuteText
                            },
                            liveCommit = true,
                            numericOnly = numericOnly,
                            modifier = Modifier.testTag("schedule_time_picker"),
                        )
                    }
                    AsaPrimaryButton(
                        label = stringResource(Res.string.schedule_apply_time),
                        onClick = { onApply(hour.padStart(2, '0') + ":" + minute.padStart(2, '0')) },
                        enabled = valid,
                        modifier = Modifier.fillMaxWidth().testTag("schedule_apply_time"),
                    )
                    AsaTextButton(stringResource(Res.string.wp4_cancel), onDismiss, Modifier.testTag("schedule_cancel_time"))
                }
            }
        }
    }
}

internal fun scheduleTimeInput(text: String): AlarmTimeInput {
    val parts = text.split(":", limit = 2)
    return AlarmTimeInput(hourText = parts[0].trim(), minuteText = parts.getOrElse(1) { "" }.trim())
}

@Composable
private fun ScheduleTimeButton(
    label: String,
    value: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val border = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    Column(
        modifier
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(if (selected) 2.dp else 1.dp, border, RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { stateDescription = value }
            .padding(horizontal = AsaSpacing.md, vertical = AsaSpacing.sm),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value.ifBlank { "--:--" }, style = MaterialTheme.typography.headlineSmall)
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
