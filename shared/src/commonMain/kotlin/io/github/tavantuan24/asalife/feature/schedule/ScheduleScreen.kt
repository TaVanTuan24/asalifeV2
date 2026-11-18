package io.github.tavantuan24.asalife.feature.schedule

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.components.TimeScreenScaffold
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday
import io.github.tavantuan24.asalife.domain.schedule.TEMPLATE_END_MINUTE
import io.github.tavantuan24.asalife.domain.schedule.TEMPLATE_START_MINUTE
import io.github.tavantuan24.asalife.feature.home.CloseOnBack
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.retry
import io.github.tavantuan24.asalife.resources.schedule_ai_fill
import io.github.tavantuan24.asalife.resources.schedule_title
import io.github.tavantuan24.asalife.resources.wp4_load_failed
import io.github.tavantuan24.asalife.resources.wp4_loading
import io.github.tavantuan24.asalife.resources.wp4_manual
import io.github.tavantuan24.asalife.resources.wp4_phrase_unavailable
import io.github.tavantuan24.asalife.resources.wp4_preference_unsaved
import io.github.tavantuan24.asalife.resources.wp4_window
import org.jetbrains.compose.resources.stringResource

@Composable
fun ScheduleScreen(
    state: ScheduleUiState,
    onBack: () -> Unit,
    onBeginAdd: (ScheduleWeekday?, Int?, Int?) -> Unit,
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
    onRetry: () -> Unit = {},
    onAcceptPhraseConsent: () -> Unit = {},
    onDeclinePhraseConsent: () -> Unit = {},
    onConfirmAmbiguity: (Int) -> Unit = {},
    onRequestReplace: () -> Unit = {},
    onCancelReplace: () -> Unit = {},
) {
    val overlay = state.editor != null || state.sheetOpen || state.phraseConsentOpen || state.preview != null
    CloseOnBack(enabled = overlay) {
        when {
            state.replaceConfirmationOpen -> onCancelReplace()
            state.preview != null -> onCancelPreview()
            state.phraseConsentOpen -> onDeclinePhraseConsent()
            state.sheetOpen -> onCloseAi()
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
            onDecline = { onBeginAdd(null, null, null) },
            onBack = onDeclinePhraseConsent,
        )
        state.sheetOpen && state.interpretationAvailable -> SchedulePhraseSheet(
            phrase = state.phrase,
            asking = state.asking,
            error = state.message,
            onPhrase = onPhrase,
            onInterpret = onInterpret,
            onManual = { onBeginAdd(null, null, null) },
            onClose = onCloseAi,
        )
        else -> ScheduleBody(
            state = state,
            onBack = onBack,
            onBeginEdit = onBeginEdit,
            onBeginAdd = onBeginAdd,
            onOpenAi = onOpenAi,
            onRetry = onRetry,
            modifier = modifier,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ScheduleBody(
    state: ScheduleUiState,
    onBack: () -> Unit,
    onBeginEdit: (String) -> Unit,
    onBeginAdd: (ScheduleWeekday?, Int?, Int?) -> Unit,
    onOpenAi: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier,
) {
    val content = remember(state.rules) { scheduleContent(state.rules) }
    val blocks = remember(state.rules) { gridBlocks(state.rules) }
    val today = state.selectedDay.takeIf { it in GRID_DAYS }
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    LaunchedEffect(Unit) {
        val now = state.nowMinute ?: return@LaunchedEffect
        if (now in TEMPLATE_START_MINUTE until TEMPLATE_END_MINUTE) {
            // One hour early: the pinned day header covers the top row.
            val hours = ((now - TEMPLATE_START_MINUTE) / 60 - 1).coerceAtLeast(0)
            val offset = with(density) { (GridHourHeight * hours).roundToPx() }
            listState.scrollToItem(GRID_ITEM_INDEX, offset)
        }
    }
    TimeScreenScaffold(
        title = stringResource(Res.string.schedule_title),
        onBack = onBack,
        modifier = modifier.testTag("schedule_root"),
        backTag = "schedule_back",
        actions = {
            AsaPrimaryButton(
                label = stringResource(Res.string.schedule_ai_fill),
                onClick = onOpenAi,
                enabled = state.interpretationAvailable,
                modifier = Modifier.fillMaxWidth().testTag("schedule_ai_fill"),
            )
            AsaSecondaryButton(
                label = stringResource(Res.string.wp4_manual),
                onClick = { onBeginAdd(null, null, null) },
                modifier = Modifier.fillMaxWidth().testTag("schedule_add_manual"),
            )
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            // Padding, not contentPadding: a sticky header pins to the viewport top, which must sit below the title.
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = AsaSpacing.md).testTag("schedule_list"),
            verticalArrangement = Arrangement.spacedBy(AsaSpacing.sm),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(AsaSpacing.sm)) {
                    Text(stringResource(Res.string.wp4_window), style = MaterialTheme.typography.bodyMedium)
                    if (!state.interpretationAvailable) {
                        Text(stringResource(Res.string.wp4_phrase_unavailable), style = MaterialTheme.typography.bodyMedium)
                    }
                    if (state.preferenceWarning) {
                        AsaStatusMessage(stringResource(Res.string.wp4_preference_unsaved), AsaMessageTone.Info, announce = true)
                    }
                    if (state.loadError) {
                        AsaStatusMessage(stringResource(Res.string.wp4_load_failed), AsaMessageTone.Error, announce = true, modifier = Modifier.testTag("schedule_load_error"))
                        AsaPrimaryButton(stringResource(Res.string.retry), onRetry, Modifier.testTag("schedule_retry"))
                    }
                    if (!state.ready && !state.loadError) {
                        Text(stringResource(Res.string.wp4_loading), modifier = Modifier.testTag("schedule_loading"))
                    }
                }
            }
            stickyHeader { ScheduleWeekHeader(today) }
            item {
                ScheduleWeekGrid(
                    blocks = blocks,
                    today = today,
                    onBlock = { onBeginEdit(it.intervalId) },
                    onEmpty = { day, start, end -> onBeginAdd(day, start, end) },
                )
            }
            item { LegacyScheduleSection(content.outsideWindow, content.dated, onBeginEdit) }
            if (state.message != null && state.editor == null && state.preview == null) {
                item {
                    AsaStatusMessage(scheduleMessage(state.message), AsaMessageTone.Error, announce = true, modifier = Modifier.testTag("schedule_save_error"))
                }
            }
        }
    }
}

// Item order in ScheduleBody: status block, sticky header, grid.
private const val GRID_ITEM_INDEX = 2
