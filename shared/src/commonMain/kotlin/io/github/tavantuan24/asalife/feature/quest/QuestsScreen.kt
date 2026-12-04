package io.github.tavantuan24.asalife.feature.quest

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.tavantuan24.asalife.app.components.AsaCard
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.app.components.vietnameseDate
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.loading_data
import io.github.tavantuan24.asalife.resources.quest_daily_earnings
import io.github.tavantuan24.asalife.resources.retry
import io.github.tavantuan24.asalife.resources.wp3_quests_title
import io.github.tavantuan24.asalife.resources.wp3_self_report
import io.github.tavantuan24.asalife.resources.wp3_tasks_empty
import io.github.tavantuan24.asalife.resources.wp3_tasks_load_error
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import io.github.tavantuan24.asalife.domain.model.PersonalGoal
import io.github.tavantuan24.asalife.feature.focus.FocusAction
import io.github.tavantuan24.asalife.feature.focus.FocusCardState
import io.github.tavantuan24.asalife.resources.goal_editor_cancel
import io.github.tavantuan24.asalife.resources.goal_editor_help
import io.github.tavantuan24.asalife.resources.goal_editor_label
import io.github.tavantuan24.asalife.resources.goal_editor_save
import io.github.tavantuan24.asalife.resources.goal_editor_title
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

@Composable
fun QuestsScreen(
    state: QuestsUiState,
    onComplete: (questId: String, attemptId: String, displayedDate: LocalDate) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onSaveGoal: ((String) -> Unit)? = null,
    focus: FocusCardState? = null,
    onFocus: (FocusAction) -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(AsaSpacing.md),
        verticalArrangement = Arrangement.spacedBy(AsaSpacing.sm),
    ) {
        Text(
            text = stringResource(Res.string.wp3_quests_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() },
        )
        when (state) {
            QuestsUiState.Loading -> {
                AsaStatusMessage(text = stringResource(Res.string.loading_data), tone = AsaMessageTone.Info)
                // Card-shaped stand-ins for today's tasks while they load.
                repeat(3) {
                    io.github.tavantuan24.asalife.app.components.AsaSkeletonBlock(
                        Modifier.fillMaxWidth().height(96.dp),
                    )
                }
            }
            QuestsUiState.Empty -> {
                Text(text = stringResource(Res.string.wp3_tasks_empty), style = MaterialTheme.typography.bodyLarge)
                AsaSecondaryButton(label = stringResource(Res.string.retry), onClick = onRetry, modifier = Modifier.fillMaxWidth())
            }
            QuestsUiState.Error -> {
                AsaStatusMessage(text = stringResource(Res.string.wp3_tasks_load_error), tone = AsaMessageTone.Error, announce = true)
                AsaSecondaryButton(label = stringResource(Res.string.retry), onClick = onRetry, modifier = Modifier.fillMaxWidth())
            }
            is QuestsUiState.Content -> QuestContent(state, onComplete, onSaveGoal, focus, onFocus)
        }
    }
}

@Composable
private fun QuestContent(
    state: QuestsUiState.Content,
    onComplete: (questId: String, attemptId: String, displayedDate: LocalDate) -> Unit,
    onSaveGoal: ((String) -> Unit)?,
    focus: FocusCardState?,
    onFocus: (FocusAction) -> Unit,
) {
    var editingGoal by rememberSaveable { mutableStateOf<String?>(null) }
    // Results up to this request belong to an editor that is gone; they never close the open one.
    var goalHandled by rememberSaveable { mutableStateOf(state.goalSave?.request ?: 0) }
    val goalSave = state.goalSave
    LaunchedEffect(goalSave) {
        // A new view model (after process death) counts requests from 1 again; nothing older survives it.
        if (goalSave != null && goalSave.request < goalHandled) goalHandled = 0
        if (goalSave == null || goalSave.request <= goalHandled) return@LaunchedEffect
        if (goalSave.status == GoalSaveStatus.SAVED && editingGoal == goalSave.text) {
            goalHandled = goalSave.request
            editingGoal = null
        }
    }
    if (state.week.isNotEmpty()) {
        WeekReview(week = state.week, streak = state.streak, perDay = state.quests.size)
    }
    QuestHero(
        done = state.quests.count { it.completedToday },
        total = state.quests.size,
        date = vietnameseDate(state.date),
        coins = stringResource(Res.string.quest_daily_earnings, state.earnedToday.toString(), state.maxToday.toString()),
    )
    val banner = state.message
    if (banner != null && state.actionErrorQuestId == null) {
        val tone = when (banner) {
            QuestMessages.DAY_CHANGED -> AsaMessageTone.Info
            QuestMessages.ACTION_ERROR -> AsaMessageTone.Error
            else -> AsaMessageTone.Success
        }
        AsaStatusMessage(text = banner, tone = tone, announce = true)
    }
    val suggestedId = suggestedQuest(state.quests, state.busyQuestId, state.actionErrorQuestId)?.definition?.id
    state.quests.forEach { quest ->
        val id = quest.definition.id
        QuestRow(
            quest = quest,
            suggested = id == suggestedId,
            busy = state.busyQuestId == id,
            enabled = quest.canComplete && state.busyQuestId == null,
            errorMessage = if (state.actionErrorQuestId == id) state.message else null,
            onComplete = { onComplete(id, quest.attempt.id, state.date) },
            onEditGoal = if (onSaveGoal != null && id == PersonalGoal.QUEST_ID && editingGoal == null) {
                {
                    goalHandled = state.goalSave?.request ?: 0
                    editingGoal = quest.customTitle.orEmpty()
                }
            } else {
                null
            },
            focusControls = focus?.let { card -> { FocusControls(card, onFocus) } },
        )
        val draft = editingGoal
        if (draft != null && onSaveGoal != null && id == PersonalGoal.QUEST_ID) {
            val saving = goalSave?.status == GoalSaveStatus.SAVING
            GoalEditor(
                draft = draft,
                saving = saving,
                failed = goalSave != null && goalSave.request > goalHandled &&
                    goalSave.status == GoalSaveStatus.FAILED && goalSave.text == draft,
                onDraftChange = { editingGoal = it.take(PersonalGoal.MAX_LENGTH) },
                onSave = { if (!saving) onSaveGoal(draft) },
                onCancel = { editingGoal = null },
            )
        }
    }
    Text(
        text = stringResource(Res.string.wp3_self_report),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun GoalEditor(
    draft: String,
    saving: Boolean,
    failed: Boolean,
    onDraftChange: (String) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    AsaCard(modifier = Modifier.fillMaxWidth().testTag("goal_editor")) {
        Text(
            text = stringResource(Res.string.goal_editor_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        OutlinedTextField(
            value = draft,
            onValueChange = onDraftChange,
            label = { Text(stringResource(Res.string.goal_editor_label)) },
            singleLine = true,
            supportingText = { Text("${draft.length}/${PersonalGoal.MAX_LENGTH}") },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onSave() }),
            modifier = Modifier.fillMaxWidth().testTag("goal_input"),
        )
        Text(
            text = stringResource(Res.string.goal_editor_help),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (failed) {
            // The text above is still the unsaved goal; Lưu tries it again.
            AsaStatusMessage(
                text = QuestMessages.ACTION_ERROR,
                tone = AsaMessageTone.Error,
                announce = true,
                modifier = Modifier.testTag("goal_error"),
            )
        }
        AsaPrimaryButton(
            label = stringResource(Res.string.goal_editor_save),
            onClick = onSave,
            enabled = !saving,
            loading = saving,
            modifier = Modifier.fillMaxWidth().testTag("goal_save"),
        )
        AsaSecondaryButton(
            label = stringResource(Res.string.goal_editor_cancel),
            onClick = onCancel,
            modifier = Modifier.fillMaxWidth().testTag("goal_cancel"),
        )
    }
}
