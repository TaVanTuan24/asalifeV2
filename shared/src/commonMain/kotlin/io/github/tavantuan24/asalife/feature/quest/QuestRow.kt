package io.github.tavantuan24.asalife.feature.quest

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.components.AsaCard
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.components.AsaTextButton
import io.github.tavantuan24.asalife.app.theme.AsaDesign
import io.github.tavantuan24.asalife.app.theme.AsaShapes
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.domain.focus.FocusPolicy
import io.github.tavantuan24.asalife.domain.model.DailyQuest
import io.github.tavantuan24.asalife.feature.home.CheckGlyph
import io.github.tavantuan24.asalife.feature.home.SunGlyph
import io.github.tavantuan24.asalife.feature.home.TargetGlyph
import io.github.tavantuan24.asalife.feature.home.TomatoGlyph
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.goal_change
import io.github.tavantuan24.asalife.resources.goal_set
import io.github.tavantuan24.asalife.resources.retry
import io.github.tavantuan24.asalife.resources.wp3_complete
import io.github.tavantuan24.asalife.resources.wp3_done
import io.github.tavantuan24.asalife.resources.wp3_reward
import io.github.tavantuan24.asalife.resources.wp3_saving
import io.github.tavantuan24.asalife.resources.wp3_unavailable
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun QuestRow(
    quest: DailyQuest,
    busy: Boolean,
    enabled: Boolean,
    errorMessage: String?,
    onComplete: () -> Unit,
    modifier: Modifier = Modifier,
    onEditGoal: (() -> Unit)? = null,
    /** The focus task's timer controls; that task never shows "Hoàn thành". */
    focusControls: (@Composable () -> Unit)? = null,
) {
    val isFocus = quest.definition.id == FocusPolicy.QUEST_ID
    val title = questDisplayTitle(quest)
    val hint = questDisplayHint(quest)
    val completed = quest.completedToday
    val blocked = !completed && !quest.canComplete && !busy && !isFocus
    AsaCard(modifier = modifier.fillMaxWidth().testTag("quest_" + quest.definition.id)) {
        Row(horizontalArrangement = Arrangement.spacedBy(AsaSpacing.sm), verticalAlignment = Alignment.Top) {
            QuestGlyph(quest.definition.id)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                if (hint != null) {
                    Text(text = hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    text = stringResource(Res.string.wp3_reward, quest.definition.rewardAmount.toString()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (onEditGoal != null) {
            AsaTextButton(
                label = stringResource(if (quest.customTitle == null) Res.string.goal_set else Res.string.goal_change),
                onClick = onEditGoal,
                modifier = Modifier.testTag("edit_goal"),
            )
        }
        when {
            // The success pair is the one AsaColorContrastTest checks for "task done".
            completed -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AsaDesign.colors.success.container, AsaShapes.chip)
                        .padding(horizontal = AsaSpacing.sm, vertical = AsaSpacing.xs)
                        .testTag("quest_done_" + quest.definition.id),
                    horizontalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CheckGlyph(AsaDesign.colors.success.onContainer, Modifier.size(18.dp).testTag("quest_check_" + quest.definition.id))
                    Text(
                        text = stringResource(Res.string.wp3_done),
                        style = MaterialTheme.typography.bodyLarge,
                        color = AsaDesign.colors.success.onContainer,
                    )
                }
                if (isFocus) focusControls?.invoke()
            }
            isFocus -> focusControls?.invoke()
            blocked -> Text(
                text = stringResource(Res.string.wp3_unavailable),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> {
                if (errorMessage != null) {
                    AsaStatusMessage(
                        text = errorMessage,
                        tone = AsaMessageTone.Error,
                        announce = true,
                        modifier = Modifier.testTag("quest_error_" + quest.definition.id),
                    )
                }
                AsaPrimaryButton(
                    label = if (errorMessage == null) stringResource(Res.string.wp3_complete) else stringResource(Res.string.retry),
                    onClick = onComplete,
                    modifier = Modifier.fillMaxWidth().testTag("complete_" + quest.definition.id),
                    enabled = enabled && !busy,
                    loading = busy,
                    loadingLabel = stringResource(Res.string.wp3_saving),
                )
            }
        }
    }
}

@Composable
private fun QuestGlyph(questId: String) {
    val color = MaterialTheme.colorScheme.primary
    when (questId) {
        "wake" -> SunGlyph(color, Modifier.size(24.dp))
        "start_day", FocusPolicy.QUEST_ID -> TomatoGlyph(MaterialTheme.colorScheme.error, Modifier.size(24.dp))
        else -> TargetGlyph(color, Modifier.size(24.dp))
    }
}
