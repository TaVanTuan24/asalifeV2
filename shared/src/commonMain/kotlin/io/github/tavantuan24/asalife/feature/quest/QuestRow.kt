package io.github.tavantuan24.asalife.feature.quest

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import io.github.tavantuan24.asalife.app.components.AsaMotionSpec
import io.github.tavantuan24.asalife.app.components.rememberMotionOn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import io.github.tavantuan24.asalife.app.components.AsaInfoHint
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.components.AsaTextButton
import io.github.tavantuan24.asalife.app.theme.AsaDesign
import io.github.tavantuan24.asalife.app.theme.AsaShapes
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.domain.focus.FocusPolicy
import io.github.tavantuan24.asalife.domain.model.DailyQuest
import io.github.tavantuan24.asalife.app.components.CheckGlyph
import io.github.tavantuan24.asalife.app.components.SunGlyph
import io.github.tavantuan24.asalife.app.components.TargetGlyph
import io.github.tavantuan24.asalife.app.components.TomatoGlyph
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
    /** The one task we nudge toward; only it gets the filled button. */
    suggested: Boolean = true,
    onEditGoal: (() -> Unit)? = null,
    /** The focus task's timer controls; that task never shows "Hoàn thành". */
    focusControls: (@Composable () -> Unit)? = null,
) {
    val isFocus = quest.definition.id == FocusPolicy.QUEST_ID
    val title = questDisplayTitle(quest)
    val hint = questDisplayHint(quest)
    val completed = quest.completedToday
    val blocked = !completed && !quest.canComplete && !busy && !isFocus
    val motionOn = rememberMotionOn()
    AsaCard(modifier = modifier.fillMaxWidth().testTag("quest_" + quest.definition.id)) {
        Row(horizontalArrangement = Arrangement.spacedBy(AsaSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
            QuestGlyph(quest.definition.id)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AsaSpacing.xxs)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (!completed && hint != null) AsaInfoHint(hint)
                }
                AnimatedVisibility(
                    visible = completed,
                    enter = fadeIn(AsaMotionSpec.spec(motionOn)) + expandVertically(AsaMotionSpec.spec(motionOn)),
                    exit = fadeOut(AsaMotionSpec.spec(motionOn, AsaMotionSpec.QUICK)) + shrinkVertically(AsaMotionSpec.spec(motionOn)),
                ) {
                    Text(
                        text = stringResource(Res.string.wp3_done),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AsaDesign.colors.success.foreground,
                        modifier = Modifier.testTag("quest_done_" + quest.definition.id),
                    )
                }
            }
            // Done: the "+N xu" chip floats up and away while the check pops in on a spring.
            AnimatedContent(
                targetState = completed,
                contentAlignment = Alignment.Center,
                transitionSpec = {
                    if (!motionOn) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else if (targetState) {
                        scaleIn(spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.4f) + fadeIn(tween(AsaMotionSpec.QUICK)) togetherWith
                            slideOutVertically(tween(AsaMotionSpec.GENTLE + 150, easing = AsaMotionSpec.Easing)) { -it * 2 } +
                            fadeOut(tween(AsaMotionSpec.GENTLE + 150)) using
                            // Unclipped, so the chip can rise above the row as it leaves.
                            SizeTransform(clip = false)
                    } else {
                        fadeIn(tween(AsaMotionSpec.STANDARD)) togetherWith fadeOut(tween(AsaMotionSpec.QUICK))
                    }
                },
                label = "quest_reward",
            ) { done ->
            if (done) {
                // The success pair is the one AsaColorContrastTest checks (onForeground on foreground).
                Box(
                    Modifier.size(44.dp).background(AsaDesign.colors.success.foreground, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    CheckGlyph(AsaDesign.colors.success.onForeground, Modifier.size(24.dp).testTag("quest_check_" + quest.definition.id))
                }
            } else {
                Text(
                    text = stringResource(Res.string.wp3_reward, quest.definition.rewardAmount.toString()),
                    style = MaterialTheme.typography.labelMedium,
                    color = AsaDesign.colors.warning.onContainer,
                    modifier = Modifier
                        .background(AsaDesign.colors.warning.container, AsaShapes.chip)
                        .padding(horizontal = AsaSpacing.xs, vertical = AsaSpacing.xxs),
                )
            }
            }
        }
        if (onEditGoal != null || !completed || (isFocus && focusControls != null)) {
            Spacer(Modifier.height(AsaSpacing.sm))
        }
        if (onEditGoal != null) {
            AsaTextButton(
                label = stringResource(if (quest.customTitle == null) Res.string.goal_set else Res.string.goal_change),
                onClick = onEditGoal,
                modifier = Modifier.testTag("edit_goal"),
            )
        }
        when {
            completed -> if (isFocus) focusControls?.invoke()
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
                val label = if (errorMessage == null) stringResource(Res.string.wp3_complete) else stringResource(Res.string.retry)
                val tagged = Modifier.fillMaxWidth().testTag("complete_" + quest.definition.id)
                if (suggested || busy || errorMessage != null) {
                    AsaPrimaryButton(
                        label = label,
                        onClick = onComplete,
                        modifier = tagged,
                        enabled = enabled && !busy,
                        loading = busy,
                        loadingLabel = stringResource(Res.string.wp3_saving),
                    )
                } else {
                    AsaSecondaryButton(label = label, onClick = onComplete, modifier = tagged, enabled = enabled)
                }
            }
        }
    }
}

@Composable
private fun QuestGlyph(questId: String) {
    val tile = when (questId) {
        "wake" -> AsaDesign.colors.warning.container
        "start_day", FocusPolicy.QUEST_ID -> AsaDesign.colors.error.container
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    Box(Modifier.size(44.dp).background(tile, TileShape), contentAlignment = Alignment.Center) {
        when (questId) {
            "wake" -> SunGlyph(AsaDesign.colors.warning.onContainer, Modifier.size(24.dp))
            "start_day", FocusPolicy.QUEST_ID -> TomatoGlyph(MaterialTheme.colorScheme.error, Modifier.size(24.dp))
            else -> TargetGlyph(MaterialTheme.colorScheme.primary, Modifier.size(24.dp))
        }
    }
}

private val TileShape = RoundedCornerShape(14.dp)
