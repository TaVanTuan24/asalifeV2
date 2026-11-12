package io.github.tavantuan24.asalife.feature.schedule

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selectableGroup
import androidx.compose.ui.semantics.semantics
import io.github.tavantuan24.asalife.app.components.AsaChoiceChip
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.TimeScreenScaffold
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday
import io.github.tavantuan24.asalife.feature.home.CloseOnBack
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.schedule_title
import io.github.tavantuan24.asalife.resources.wp4_add_schedule
import io.github.tavantuan24.asalife.resources.wp4_day
import io.github.tavantuan24.asalife.resources.wp4_load_failed
import io.github.tavantuan24.asalife.resources.wp4_loading
import io.github.tavantuan24.asalife.resources.wp4_preference_unsaved
import io.github.tavantuan24.asalife.resources.wp4_week
import io.github.tavantuan24.asalife.resources.wp4_window
import io.github.tavantuan24.asalife.resources.retry
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalLayoutApi::class)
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
    onViewChange: (ScheduleView) -> Unit = {},
    onDayChange: (ScheduleWeekday) -> Unit = {},
    onRetry: () -> Unit = {},
    onShowAddMethods: () -> Unit = {},
    onCloseAddMethods: () -> Unit = {},
    onAcceptPhraseConsent: () -> Unit = {},
    onDeclinePhraseConsent: () -> Unit = {},
    onConfirmAmbiguity: (Int) -> Unit = {},
    onRequestReplace: () -> Unit = {},
    onCancelReplace: () -> Unit = {},
) {
    val overlay = state.editor != null || state.addMethodsOpen || state.sheetOpen || state.phraseConsentOpen || state.preview != null
    CloseOnBack(enabled = overlay) {
        when {
            state.replaceConfirmationOpen -> onCancelReplace()
            state.preview != null -> onCancelPreview()
            state.phraseConsentOpen -> onDeclinePhraseConsent()
            state.sheetOpen -> onCloseAi()
            state.addMethodsOpen -> onCloseAddMethods()
            state.editor != null -> Unit
        }
    }
    when {
        state.editor != null -> ScheduleEditorScreen(
            editor = state.editor,
            saving = state.saving,
            deleting = state.deleting,
            operationError = state.message,
            onEdit = onEdit,
            onSave = onSaveEditor,
            onBack = onDismissEditor,
            onDelete = onDelete,
            modifier = modifier,
        )
        state.preview != null && state.replaceConfirmationOpen -> ScheduleReplaceConfirmation(
            affectedRules = state.preview.replacementSnapshot.ifEmpty {
                state.rules.filter { it.id in state.preview.conflicts }
            },
            saving = state.saving,
            onConfirm = { onConfirmPreview(true) },
            onCancel = onCancelReplace,
        )
        state.preview != null -> SchedulePreviewScreen(
            preview = state.preview,
            existingRules = state.rules,
            saving = state.saving,
            error = state.message,
            onEdit = onEditPreview,
            onConfirmAmbiguity = onConfirmAmbiguity,
            onSaveKeepingExisting = { onConfirmPreview(false) },
            onRequestReplace = onRequestReplace,
            onBack = onCancelPreview,
            modifier = modifier,
        )
        state.phraseConsentOpen -> SchedulePhraseConsent(
            onAccept = onAcceptPhraseConsent,
            onDecline = onBeginAdd,
            onBack = onDeclinePhraseConsent,
        )
        state.sheetOpen && state.interpretationAvailable -> SchedulePhraseSheet(
            phrase = state.phrase,
            asking = state.asking,
            error = state.message,
            onPhrase = onPhrase,
            onInterpret = onInterpret,
            onManual = onBeginAdd,
            onClose = onCloseAi,
        )
        state.addMethodsOpen -> ScheduleAddMethodSheet(
            interpretationAvailable = state.interpretationAvailable,
            onManual = onBeginAdd,
            onPhrase = onOpenAi,
            onClose = onCloseAddMethods,
        )
        else -> ScheduleBody(
            state = state,
            onBack = onBack,
            onBeginEdit = onBeginEdit,
            onViewChange = onViewChange,
            onDayChange = onDayChange,
            onRetry = onRetry,
            onShowAddMethods = onShowAddMethods,
            modifier = modifier,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduleBody(
    state: ScheduleUiState,
    onBack: () -> Unit,
    onBeginEdit: (String) -> Unit,
    onViewChange: (ScheduleView) -> Unit,
    onDayChange: (ScheduleWeekday) -> Unit,
    onRetry: () -> Unit,
    onShowAddMethods: () -> Unit,
    modifier: Modifier,
) {
    val content = remember(state.rules) { scheduleContent(state.rules) }
    val dayState = rememberLazyListState()
    val weekState = rememberLazyListState()
    TimeScreenScaffold(
        title = stringResource(Res.string.schedule_title),
        onBack = onBack,
        modifier = modifier.testTag("schedule_root"),
        backTag = "schedule_back",
        actions = {
            AsaPrimaryButton(
                label = stringResource(Res.string.wp4_add_schedule),
                onClick = onShowAddMethods,
                modifier = Modifier.fillMaxWidth().testTag("schedule_add"),
            )
        },
    ) { padding ->
        LazyColumn(
            state = if (state.view == ScheduleView.Day) dayState else weekState,
            contentPadding = padding,
            modifier = Modifier.fillMaxSize().padding(horizontal = AsaSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AsaSpacing.sm),
        ) {
            item {
                FlowRow(
                    modifier = Modifier.fillMaxWidth().semantics { selectableGroup() },
                    horizontalArrangement = Arrangement.spacedBy(AsaSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(AsaSpacing.sm),
                ) {
                    AsaChoiceChip(
                        label = stringResource(Res.string.wp4_day),
                        selected = state.view == ScheduleView.Day,
                        onClick = { onViewChange(ScheduleView.Day) },
                        modifier = Modifier.testTag("schedule_view_day"),
                    )
                    AsaChoiceChip(
                        label = stringResource(Res.string.wp4_week),
                        selected = state.view == ScheduleView.Week,
                        onClick = { onViewChange(ScheduleView.Week) },
                        modifier = Modifier.testTag("schedule_view_week"),
                    )
                }
            }
            item {
                Text(stringResource(Res.string.wp4_window), style = MaterialTheme.typography.bodyMedium)
            }
            if (state.preferenceWarning) {
                item {
                    AsaStatusMessage(stringResource(Res.string.wp4_preference_unsaved), AsaMessageTone.Info, announce = true)
                }
            }
            if (state.loadError) {
                item {
                    Column {
                        AsaStatusMessage(stringResource(Res.string.wp4_load_failed), AsaMessageTone.Error, announce = true, modifier = Modifier.testTag("schedule_load_error"))
                        AsaPrimaryButton(stringResource(Res.string.retry), onRetry, Modifier.testTag("schedule_retry"))
                    }
                }
            }
            if (!state.ready && !state.loadError) {
                item { Text(stringResource(Res.string.wp4_loading), modifier = Modifier.testTag("schedule_loading")) }
            }
            if (state.view == ScheduleView.Day) {
                item {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(AsaSpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(AsaSpacing.sm),
                        modifier = Modifier.semantics { selectableGroup() },
                    ) {
                        ScheduleWeekday.entries.forEach { day ->
                            AsaChoiceChip(
                                label = scheduleWeekdayShort(day),
                                selected = day == state.selectedDay,
                                onClick = { onDayChange(day) },
                                modifier = Modifier
                                    .semantics { contentDescription = scheduleWeekdayLong(day) }
                                    .testTag("schedule_day_" + day.name),
                            )
                        }
                    }
                }
                item { ScheduleDayList(content, state.selectedDay, onBeginEdit) }
            } else {
                item { ScheduleWeekList(content, onBeginEdit) }
            }
            if (state.message != null && state.editor == null && state.preview == null) {
                item {
                    AsaStatusMessage(scheduleMessage(state.message), AsaMessageTone.Error, announce = true, modifier = Modifier.testTag("schedule_save_error"))
                }
            }
        }
    }
}
