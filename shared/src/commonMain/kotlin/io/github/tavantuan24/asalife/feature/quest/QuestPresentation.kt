package io.github.tavantuan24.asalife.feature.quest

import androidx.compose.runtime.Composable
import io.github.tavantuan24.asalife.domain.model.DailyQuest
import io.github.tavantuan24.asalife.domain.model.QuestDefinition
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.wp3_quest_personal_goal
import io.github.tavantuan24.asalife.resources.wp3_quest_personal_goal_hint
import io.github.tavantuan24.asalife.resources.wp3_quest_start_day
import io.github.tavantuan24.asalife.resources.wp3_quest_start_day_hint
import io.github.tavantuan24.asalife.resources.wp3_quest_wake
import io.github.tavantuan24.asalife.resources.wp3_quest_wake_hint
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private val seededOrder = listOf("wake", "start_day", "personal_goal")

internal fun questTitleResource(questId: String): StringResource? = when (questId) {
    "wake" -> Res.string.wp3_quest_wake
    "start_day" -> Res.string.wp3_quest_start_day
    "personal_goal" -> Res.string.wp3_quest_personal_goal
    else -> null
}

internal fun questHintResource(questId: String): StringResource? = when (questId) {
    "wake" -> Res.string.wp3_quest_wake_hint
    "start_day" -> Res.string.wp3_quest_start_day_hint
    "personal_goal" -> Res.string.wp3_quest_personal_goal_hint
    else -> null
}

@Composable
internal fun questDisplayTitle(definition: QuestDefinition): String {
    val resource = questTitleResource(definition.id)
    return if (resource == null) definition.title else stringResource(resource)
}

@Composable
internal fun questDisplayHint(definition: QuestDefinition): String? {
    val resource = questHintResource(definition.id)
    return if (resource == null) null else stringResource(resource)
}

internal fun suggestedQuest(
    quests: List<DailyQuest>,
    busyQuestId: String? = null,
    actionErrorQuestId: String? = null,
): DailyQuest? {
    fun unfinished(id: String?): DailyQuest? =
        quests.firstOrNull { it.definition.id == id && !it.completedToday && it.canComplete }
    unfinished(busyQuestId)?.let { return it }
    unfinished(actionErrorQuestId)?.let { return it }
    val open = quests.filter { !it.completedToday && it.canComplete }
    seededOrder.firstNotNullOfOrNull { id -> open.firstOrNull { it.definition.id == id } }?.let { return it }
    return open.filter { it.definition.id !in seededOrder }.minByOrNull { it.definition.id }
}
