package io.github.tavantuan24.asalife.feature.schedule

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaTextButton
import io.github.tavantuan24.asalife.app.components.TimeScreenScaffold
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday
import io.github.tavantuan24.asalife.domain.schedule.formatMinute
import io.github.tavantuan24.asalife.domain.schedule.parseMinute
import io.github.tavantuan24.asalife.domain.schedule.templateBlockReason
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.wp4_ambiguity_ok
import io.github.tavantuan24.asalife.resources.wp4_ambiguous
import io.github.tavantuan24.asalife.resources.wp4_cancel
import io.github.tavantuan24.asalife.resources.wp4_field_end
import io.github.tavantuan24.asalife.resources.wp4_field_start
import io.github.tavantuan24.asalife.resources.wp4_keep_existing
import io.github.tavantuan24.asalife.resources.wp4_preview_title
import io.github.tavantuan24.asalife.resources.wp4_replace_body
import io.github.tavantuan24.asalife.resources.wp4_replace_confirm
import io.github.tavantuan24.asalife.resources.wp4_review_replace
import org.jetbrains.compose.resources.stringResource
import io.github.tavantuan24.asalife.app.components.scheduleWeekdayLong

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SchedulePreviewScreen(
    preview: SchedulePreview,
    existingRules: List<ScheduleInterval>,
    saving: Boolean,
    error: String?,
    onEdit: (Int, ScheduleInterval) -> Unit,
    onConfirmAmbiguity: (Int) -> Unit,
    onSaveKeepingExisting: () -> Unit,
    onRequestReplace: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var invalidFields by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(emptySet<String>()) }
    val rawInvalid = invalidFields.isNotEmpty()
    val validationError = error != null && error != "save_failed"
    val blocked = preview.events.firstNotNullOfOrNull(::templateBlockReason) != null || validationError || rawInvalid
    val ambiguous = preview.events.withIndex().any { (index, event) ->
        event.ambiguous && index !in preview.confirmedAmbiguities
    }
    val canWrite = !blocked && !ambiguous && !saving
    val scope = rememberCoroutineScope()
    val rowRequesters = remember(preview.events.size) { List(preview.events.size) { BringIntoViewRequester() } }
    TimeScreenScaffold(
        title = stringResource(Res.string.wp4_preview_title),
        onBack = onBack,
        modifier = modifier,
        backTag = "schedule_preview_back",
        actions = {
            AsaPrimaryButton(
                label = stringResource(Res.string.wp4_keep_existing),
                onClick = onSaveKeepingExisting,
                enabled = canWrite,
                loading = saving,
                modifier = Modifier.fillMaxWidth().testTag("schedule_confirm_add"),
            )
            if (preview.conflicts.isNotEmpty()) {
                AsaSecondaryButton(
                    label = stringResource(Res.string.wp4_review_replace),
                    onClick = onRequestReplace,
                    enabled = canWrite,
                    modifier = Modifier.fillMaxWidth().testTag("schedule_replace_review"),
                )
            }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(AsaSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AsaSpacing.sm),
        ) {
            preview.note?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
            if (error != null) {
                AsaStatusMessage(scheduleMessage(error), AsaMessageTone.Error, announce = true, modifier = Modifier.testTag("schedule_preview_blocked"))
            }
            val gridScroll = rememberScrollState()
            ScheduleWeekHeader(today = null, scroll = gridScroll)
            ScheduleWeekGrid(
                blocks = previewGridBlocks(existingRules, preview),
                today = null,
                onBlock = { block ->
                    val index = block.draftIndex ?: return@ScheduleWeekGrid
                    scope.launch { rowRequesters.getOrNull(index)?.bringIntoView() }
                },
                onEmpty = null,
                scroll = gridScroll,
            )
            preview.events.forEachIndexed { index, event ->
                PreviewRow(
                    index,
                    event,
                    preview.confirmedAmbiguities.contains(index),
                    onEdit,
                    onConfirmAmbiguity,
                    onRawValidity = { field, valid ->
                        val key = index.toString() + ":" + field
                        invalidFields = if (valid) invalidFields - key else invalidFields + key
                    },
                    modifier = Modifier.bringIntoViewRequester(rowRequesters[index]),
                )
            }
            if (preview.conflicts.isNotEmpty()) {
                Text(stringResource(Res.string.wp4_replace_body), modifier = Modifier.testTag("schedule_conflict"))
                existingRules.filter { it.id in preview.conflicts }.forEach { rule ->
                    Text(ruleSummary(rule), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun PreviewRow(
    index: Int,
    event: ScheduleInterval,
    confirmed: Boolean,
    onEdit: (Int, ScheduleInterval) -> Unit,
    onConfirmAmbiguity: (Int) -> Unit,
    onRawValidity: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var startText by rememberSaveable(index, event.id) { mutableStateOf(formatMinute(event.startMinute)) }
    var endText by rememberSaveable(index, event.id) { mutableStateOf(formatMinute(event.endMinute)) }
    // The raw text survives recreation but the parent's validity set does not, so report it again from the text.
    androidx.compose.runtime.LaunchedEffect(startText, endText) {
        onRawValidity("start", parseMinute(startText) != null)
        onRawValidity("end", parseMinute(endText) != null)
    }
    Column(modifier.fillMaxWidth().testTag("schedule_preview_" + index), verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs)) {
        Text(event.title, style = MaterialTheme.typography.titleMedium)
        Text(ruleSummary(event), style = MaterialTheme.typography.bodyMedium)
        OutlinedTextField(
            value = startText,
            onValueChange = { text ->
                startText = text
                val start = parseMinute(text) ?: return@OutlinedTextField
                onEdit(index, event.copy(startMinute = start))
            },
            label = { Text(stringResource(Res.string.wp4_field_start)) },
            modifier = Modifier.fillMaxWidth().testTag("schedule_preview_start_" + index),
        )
        OutlinedTextField(
            value = endText,
            onValueChange = { text ->
                endText = text
                val end = parseMinute(text) ?: return@OutlinedTextField
                onEdit(index, event.copy(endMinute = end))
            },
            label = { Text(stringResource(Res.string.wp4_field_end)) },
            modifier = Modifier.fillMaxWidth().testTag("schedule_preview_end_" + index),
        )
        if (event.ambiguous && !confirmed) {
            Text(stringResource(Res.string.wp4_ambiguous), color = MaterialTheme.colorScheme.error)
            AsaSecondaryButton(
                label = stringResource(Res.string.wp4_ambiguity_ok),
                onClick = { onConfirmAmbiguity(index) },
                modifier = Modifier.testTag("schedule_ambiguity_" + index),
            )
        }
    }
}

@Composable
internal fun ScheduleReplaceConfirmation(
    affectedRules: List<ScheduleInterval>,
    saving: Boolean,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    TimeScreenScaffold(
        title = stringResource(Res.string.wp4_review_replace),
        onBack = onCancel,
        backTag = "schedule_replace_back",
        actions = {
            AsaTextButton(
                label = stringResource(Res.string.wp4_cancel),
                onClick = onCancel,
                enabled = !saving,
                modifier = Modifier.fillMaxWidth().testTag("schedule_replace_cancel"),
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(AsaSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AsaSpacing.sm),
        ) {
            Text(stringResource(Res.string.wp4_replace_body), style = MaterialTheme.typography.bodyLarge)
            affectedRules.forEach { rule ->
                Text(ruleSummary(rule), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.testTag("schedule_replace_" + rule.id))
            }
            AsaPrimaryButton(
                label = stringResource(Res.string.wp4_replace_confirm),
                onClick = onConfirm,
                enabled = !saving && affectedRules.isNotEmpty(),
                loading = saving,
                modifier = Modifier.fillMaxWidth().testTag("schedule_replace_confirm"),
            )
        }
    }
}

@Composable
private fun ruleSummary(rule: ScheduleInterval): String {
    val whenText = if (!rule.localDate.isNullOrBlank()) {
        legacyDateLabel(rule.localDate)
    } else {
        ScheduleWeekday.fromMask(rule.weekdaysMask).joinToString(" ") { scheduleWeekdayLong(it) }.ifBlank { "một lần" }
    }
    return rule.title + " · " + whenText + " · " + formatMinute(rule.startMinute) + "–" + formatMinute(rule.endMinute)
}
