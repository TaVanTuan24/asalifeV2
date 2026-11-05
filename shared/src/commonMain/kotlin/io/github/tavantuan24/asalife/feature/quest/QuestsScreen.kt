package io.github.tavantuan24.asalife.feature.quest

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.art.artDrawable
import io.github.tavantuan24.asalife.domain.model.DailyQuest
import io.github.tavantuan24.asalife.feature.home.SunGlyph
import io.github.tavantuan24.asalife.feature.home.TargetGlyph
import io.github.tavantuan24.asalife.feature.home.TomatoGlyph
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.action_processing
import io.github.tavantuan24.asalife.resources.coin_icon_description
import io.github.tavantuan24.asalife.resources.loading_data
import io.github.tavantuan24.asalife.resources.quest_complete
import io.github.tavantuan24.asalife.resources.quest_complete_description
import io.github.tavantuan24.asalife.resources.quest_completed_today
import io.github.tavantuan24.asalife.resources.quest_daily_earnings
import io.github.tavantuan24.asalife.resources.quest_done
import io.github.tavantuan24.asalife.resources.quest_limit_reached
import io.github.tavantuan24.asalife.resources.quest_not_started
import io.github.tavantuan24.asalife.resources.quest_reward_chip
import io.github.tavantuan24.asalife.resources.quest_self_report
import io.github.tavantuan24.asalife.resources.quest_self_report_explanation
import io.github.tavantuan24.asalife.resources.quests_empty
import io.github.tavantuan24.asalife.resources.quests_error
import io.github.tavantuan24.asalife.resources.quests_local_day
import io.github.tavantuan24.asalife.resources.quests_today
import io.github.tavantuan24.asalife.resources.retry
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width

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
            style = MaterialTheme.typography.headlineMedium,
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
    DailyCoinHeader(state.earnedToday, state.maxToday)
    Text(
        text = stringResource(Res.string.quests_local_day, state.date.toString(), state.zoneId),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    state.message?.let { message ->
        Text(text = message, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
    }
    state.quests.forEach { quest ->
        QuestCard(
            quest = quest,
            busy = state.busyQuestId == quest.definition.id,
            enabled = quest.canComplete && state.busyQuestId == null,
            onComplete = { onComplete(quest.definition.id, quest.attempt.id, state.date) },
        )
    }
    Text(
        text = stringResource(Res.string.quest_self_report_explanation),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun DailyCoinHeader(earned: Long, max: Long) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(artDrawable("icon_asa_coin_256")),
                contentDescription = stringResource(Res.string.coin_icon_description),
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(Res.string.quest_daily_earnings, earned.toString(), max.toString()),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.testTag("quest_today_coins"),
            )
        }
    }
}

@Composable
private fun QuestCard(
    quest: DailyQuest,
    busy: Boolean,
    enabled: Boolean,
    onComplete: () -> Unit,
) {
    val description = stringResource(Res.string.quest_complete_description, quest.definition.title)
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("quest_${quest.definition.id}"),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            QuestArt(quest.definition.id)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = quest.definition.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(
                        text = stringResource(Res.string.quest_reward_chip, quest.definition.rewardAmount.toString()),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                Text(text = stringResource(Res.string.quest_self_report), style = MaterialTheme.typography.bodySmall)
                if (!quest.completedToday && !quest.limitReached) {
                    Text(text = stringResource(Res.string.quest_not_started), style = MaterialTheme.typography.bodyMedium)
                }
                if (quest.completedToday) {
                    Text(text = stringResource(Res.string.quest_completed_today), style = MaterialTheme.typography.bodyMedium)
                }
                if (quest.limitReached) {
                    Text(text = stringResource(Res.string.quest_limit_reached), style = MaterialTheme.typography.bodyMedium)
                }
                val label = when {
                    busy -> stringResource(Res.string.action_processing)
                    quest.completedToday -> stringResource(Res.string.quest_done)
                    !enabled -> stringResource(Res.string.quest_not_started)
                    else -> stringResource(Res.string.quest_complete)
                }
                Button(
                    onClick = onComplete,
                    enabled = enabled,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("complete_${quest.definition.id}")
                        .semantics { contentDescription = description },
                    colors = ButtonDefaults.buttonColors(),
                ) {
                    Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            QuestProgressRing(completed = quest.completedToday)
        }
    }
}

@Composable
private fun QuestArt(questId: String) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(72.dp)) {
        Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
            when (questId) {
                "wake" -> SunGlyph(MaterialTheme.colorScheme.primary)
                "start_day" -> TomatoGlyph(MaterialTheme.colorScheme.error)
                else -> TargetGlyph(MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun RetryButton(onRetry: () -> Unit) {
    Button(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(stringResource(Res.string.retry))
    }
}
