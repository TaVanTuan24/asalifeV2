package io.github.tavantuan24.asalife.feature.quest

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.feature.home.vietnameseDate
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.loading_data
import io.github.tavantuan24.asalife.resources.quest_daily_earnings
import io.github.tavantuan24.asalife.resources.retry
import io.github.tavantuan24.asalife.resources.wp3_quests_progress
import io.github.tavantuan24.asalife.resources.wp3_quests_title
import io.github.tavantuan24.asalife.resources.wp3_self_report
import io.github.tavantuan24.asalife.resources.wp3_tasks_empty
import io.github.tavantuan24.asalife.resources.wp3_tasks_load_error
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

@Composable
fun QuestsScreen(
    state: QuestsUiState,
    onComplete: (questId: String, attemptId: String, displayedDate: LocalDate) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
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
            }
            QuestsUiState.Empty -> {
                Text(text = stringResource(Res.string.wp3_tasks_empty), style = MaterialTheme.typography.bodyLarge)
                AsaSecondaryButton(label = stringResource(Res.string.retry), onClick = onRetry, modifier = Modifier.fillMaxWidth())
            }
            QuestsUiState.Error -> {
                AsaStatusMessage(text = stringResource(Res.string.wp3_tasks_load_error), tone = AsaMessageTone.Error, announce = true)
                AsaSecondaryButton(label = stringResource(Res.string.retry), onClick = onRetry, modifier = Modifier.fillMaxWidth())
            }
            is QuestsUiState.Content -> QuestContent(state, onComplete)
        }
    }
}

@Composable
private fun QuestContent(
    state: QuestsUiState.Content,
    onComplete: (questId: String, attemptId: String, displayedDate: LocalDate) -> Unit,
) {
    val done = state.quests.count { it.completedToday }
    Text(
        text = stringResource(Res.string.wp3_quests_progress, done.toString(), state.quests.size.toString()),
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground,
    )
    Text(
        text = vietnameseDate(state.date),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface,
    )
    Text(
        text = stringResource(Res.string.quest_daily_earnings, state.earnedToday.toString(), state.maxToday.toString()),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag("quest_today_coins"),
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
    state.quests.forEach { quest ->
        val id = quest.definition.id
        QuestRow(
            quest = quest,
            busy = state.busyQuestId == id,
            enabled = quest.canComplete && state.busyQuestId == null,
            errorMessage = if (state.actionErrorQuestId == id) state.message else null,
            onComplete = { onComplete(id, quest.attempt.id, state.date) },
        )
    }
    Text(
        text = stringResource(Res.string.wp3_self_report),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
