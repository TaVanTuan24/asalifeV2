package io.github.tavantuan24.asalife.feature.quest

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.domain.model.DailyQuest
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.action_processing
import io.github.tavantuan24.asalife.resources.coin_balance
import io.github.tavantuan24.asalife.resources.loading_data
import io.github.tavantuan24.asalife.resources.quest_complete
import io.github.tavantuan24.asalife.resources.quest_complete_description
import io.github.tavantuan24.asalife.resources.quest_completed_today
import io.github.tavantuan24.asalife.resources.quest_daily_earnings
import io.github.tavantuan24.asalife.resources.quest_limit_reached
import io.github.tavantuan24.asalife.resources.quest_not_started
import io.github.tavantuan24.asalife.resources.quest_reward
import io.github.tavantuan24.asalife.resources.quest_self_report
import io.github.tavantuan24.asalife.resources.quest_self_report_explanation
import io.github.tavantuan24.asalife.resources.quests_empty
import io.github.tavantuan24.asalife.resources.quests_error
import io.github.tavantuan24.asalife.resources.quests_local_day
import io.github.tavantuan24.asalife.resources.quests_today
import io.github.tavantuan24.asalife.resources.retry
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
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(Res.string.quests_today),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        when (state) {
            QuestsUiState.Loading -> {
                CircularProgressIndicator()
                Text(stringResource(Res.string.loading_data), style = MaterialTheme.typography.bodyLarge)
            }
            QuestsUiState.Empty -> {
                Text(stringResource(Res.string.quests_empty), style = MaterialTheme.typography.bodyLarge)
                RetryButton(onRetry)
            }
            QuestsUiState.Error -> {
                Text(stringResource(Res.string.quests_error), style = MaterialTheme.typography.bodyLarge)
                RetryButton(onRetry)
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
    Text(
        text = stringResource(Res.string.quests_local_day, state.date.toString(), state.zoneId),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onBackground,
    )
    Text(
        text = stringResource(Res.string.coin_balance, state.balance.toString()),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.testTag("coin_balance"),
    )
    Text(
        text = stringResource(
            Res.string.quest_daily_earnings,
            state.dailyEarned.toString(),
            state.dailyMaximum.toString(),
        ),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onBackground,
    )
    Text(
        text = stringResource(Res.string.quest_self_report_explanation),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    state.message?.let { message ->
        Text(text = message, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
    }
    state.quests.forEach { quest ->
        QuestRow(
            quest = quest,
            busy = state.busyQuestId == quest.definition.id,
            enabled = quest.canComplete && state.busyQuestId == null,
            onComplete = {
                onComplete(quest.definition.id, quest.attempt.id, state.date)
            },
        )
    }
}

@Composable
private fun QuestRow(
    quest: DailyQuest,
    busy: Boolean,
    enabled: Boolean,
    onComplete: () -> Unit,
) {
    val description = stringResource(Res.string.quest_complete_description, quest.definition.title)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("quest_${quest.definition.id}"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(text = quest.definition.title, style = MaterialTheme.typography.titleMedium)
        Text(text = stringResource(Res.string.quest_reward, quest.definition.rewardAmount.toString()))
        Text(text = stringResource(Res.string.quest_self_report))
        if (!quest.completedToday && !quest.limitReached) {
            Text(text = stringResource(Res.string.quest_not_started))
        }
        if (quest.completedToday) {
            Text(text = stringResource(Res.string.quest_completed_today))
        }
        if (quest.limitReached) {
            Text(text = stringResource(Res.string.quest_limit_reached))
        }
        Button(
            onClick = onComplete,
            enabled = enabled,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("complete_${quest.definition.id}")
                .semantics { contentDescription = description },
        ) {
            Text(
                if (busy) {
                    stringResource(Res.string.action_processing)
                } else {
                    stringResource(Res.string.quest_complete)
                },
            )
        }
    }
}

@Composable
private fun RetryButton(onRetry: () -> Unit) {
    Button(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(stringResource(Res.string.retry))
    }
}
