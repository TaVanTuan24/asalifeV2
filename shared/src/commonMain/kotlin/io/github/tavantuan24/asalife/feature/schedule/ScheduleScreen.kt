package io.github.tavantuan24.asalife.feature.schedule

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaChoiceChip
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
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
import io.github.tavantuan24.asalife.resources.schedule_title
import io.github.tavantuan24.asalife.resources.schedule_no_rules
import io.github.tavantuan24.asalife.resources.wp4_add_schedule
import io.github.tavantuan24.asalife.resources.wp4_day
import io.github.tavantuan24.asalife.resources.wp4_week
import io.github.tavantuan24.asalife.resources.wp4_day_empty
import io.github.tavantuan24.asalife.resources.wp4_load_failed
import io.github.tavantuan24.asalife.resources.wp4_loading
import io.github.tavantuan24.asalife.resources.wp4_preference_unsaved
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
    onView: (ScheduleView) -> Unit = {},
    onDay: (ScheduleWeekday) -> Unit = {},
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
            onView = onView,
            onDay = onDay,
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
    onView: (ScheduleView) -> Unit,
    onDay: (ScheduleWeekday) -> Unit,
) {
    val content = remember(state.rules) { scheduleContent(state.rules) }
    val blocks = remember(state.rules) { gridBlocks(state.rules) }
    val weekly = remember(state.rules) { weeklyRulesInOrder(state.rules) }
    val gridScroll = rememberScrollState()
    val today = state.today
    val week = state.view == ScheduleView.Week
    val dayRules = weekly.filter { it.weekdaysMask and state.selectedDay.bit != 0 }
    val empty = state.ready && !state.loadError && (if (week) state.rules.isEmpty() else dayRules.isEmpty())
    val addSchedule = { if (state.interpretationAvailable) onOpenAi() else onBeginAdd(null, null, null) }
    val nowCard = remember(content, today, state.nowMinute, state.ready, week, state.selectedDay) {
        val minute = state.nowMinute
        if (minute == null || !state.ready || (!week && state.selectedDay != today)) null
        else nowOrNext(content.days.firstOrNull { it.day == today }?.segments.orEmpty(), minute)
    }
    val dayListState = rememberLazyListState()
    val weekListState = rememberLazyListState()
    val density = LocalDensity.current
    LaunchedEffect(week, empty, state.ready) {
        if (!week || !state.ready || empty || weekListState.firstVisibleItemIndex != 0 || weekListState.firstVisibleItemScrollOffset != 0) return@LaunchedEffect
        val now = state.nowMinute ?: return@LaunchedEffect
        if (now in TEMPLATE_START_MINUTE until TEMPLATE_END_MINUTE) {
            // One hour early: the pinned day header covers the top row.
            val hours = ((now - TEMPLATE_START_MINUTE) / 60 - 1).coerceAtLeast(0)
            val offset = with(density) { (GridHourHeight * hours).roundToPx() }
            weekListState.scrollToItem(GRID_ITEM_INDEX, offset)
        }
    }
    TimeScreenScaffold(
        title = stringResource(Res.string.schedule_title),
        onBack = onBack,
        modifier = modifier.testTag("schedule_root"),
        backTag = "schedule_back",
        actions = if (empty) {
            {
                AsaPrimaryButton(
                    label = stringResource(Res.string.wp4_add_schedule),
                    onClick = addSchedule,
                    modifier = Modifier.fillMaxWidth().testTag("schedule_add"),
                )
            }
        } else {
            null
        },
    ) { padding ->
      Box(Modifier.fillMaxSize().padding(padding)) {
       Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.padding(horizontal = AsaSpacing.md, vertical = AsaSpacing.xs),
            horizontalArrangement = Arrangement.spacedBy(AsaSpacing.sm),
        ) {
            AsaChoiceChip(label = stringResource(Res.string.wp4_day), selected = !week, onClick = { onView(ScheduleView.Day) }, modifier = Modifier.testTag("schedule_view_day"))
            AsaChoiceChip(label = stringResource(Res.string.wp4_week), selected = week, onClick = { onView(ScheduleView.Week) }, modifier = Modifier.testTag("schedule_view_week"))
        }
        if (nowCard != null) {
            ScheduleNowCard(
                item = nowCard,
                onOpen = onBeginEdit,
                modifier = Modifier.padding(start = AsaSpacing.md, end = AsaSpacing.md, bottom = AsaSpacing.sm),
            )
        }
        LazyColumn(
            state = if (week) weekListState else dayListState,
            // Padding, not contentPadding: a sticky header pins to the viewport top, which must sit below the title.
            modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = AsaSpacing.md).testTag("schedule_list"),
            verticalArrangement = Arrangement.spacedBy(AsaSpacing.sm),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(AsaSpacing.sm)) {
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
            if (week && empty) item {
                Text(stringResource(Res.string.schedule_no_rules))
            }
            if (week) {
                stickyHeader { ScheduleWeekHeader(today, scroll = gridScroll) }
                item {
                    ScheduleWeekGrid(
                        blocks = blocks,
                        today = today,
                        onBlock = { onBeginEdit(it.intervalId) },
                        onEmpty = { day, start, end -> onBeginAdd(day, start, end) },
                        scroll = gridScroll,
                    )
                }
                item { WeeklyScheduleList(weekly, onBeginEdit) }
            } else if (!week) {
                item {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
                        verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
                    ) {
                        GRID_DAYS.forEach { day ->
                            AsaChoiceChip(
                                label = scheduleWeekdayShort(day),
                                selected = state.selectedDay == day,
                                onClick = { onDay(day) },
                                modifier = Modifier.semantics { contentDescription = scheduleWeekdayLong(day) }.testTag("schedule_day_" + day.name),
                            )
                        }
                    }
                }
                item { WeeklyScheduleList(dayRules, onBeginEdit, showHeading = false) }
            }
            if (!week && empty) item {
                Text(stringResource(Res.string.wp4_day_empty, scheduleWeekdayLong(state.selectedDay)))
            }
            item { LegacyScheduleSection(content.outsideWindow, content.dated, onBeginEdit) }
            if (state.message != null && state.editor == null && state.preview == null) {
                item {
                    AsaStatusMessage(scheduleMessage(state.message), AsaMessageTone.Error, announce = true, modifier = Modifier.testTag("schedule_save_error"))
                }
            }
            // Room under the last row so the add button never hides it.
            if (!empty) item { Spacer(Modifier.height(88.dp)) }
        }
       }
        if (!empty) ScheduleAddFab(
            onClick = addSchedule,
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(AsaSpacing.md),
        )
      }
    }
}

// Item order in ScheduleBody: status block, sticky header, grid.
private const val GRID_ITEM_INDEX = 2
