package io.github.tavantuan24.asalife.feature.quest

import io.github.tavantuan24.asalife.domain.model.DailyQuest
import io.github.tavantuan24.asalife.domain.model.QuestAttempt
import io.github.tavantuan24.asalife.domain.model.QuestDefinition
import io.github.tavantuan24.asalife.domain.model.QuestStatus
import io.github.tavantuan24.asalife.domain.usecase.DailyQuestPolicy
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.wp3_quest_personal_goal
import io.github.tavantuan24.asalife.resources.wp3_quest_start_day
import io.github.tavantuan24.asalife.resources.wp3_quest_wake
import io.github.tavantuan24.asalife.resources.wp3_quest_wake_hint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.datetime.LocalDate

class QuestPresentationTest {
    @Test
    fun seededIds_showApprovedCopyWithoutChangingDefinitions() {
        val seeded = DailyQuestPolicy.seededQuests
        assertEquals(listOf("wake", "start_day", "personal_goal", "focus"), seeded.map { it.id })
        assertEquals(listOf("Thức dậy", "Bắt đầu ngày làm việc hoặc học tập", "Hoàn thành mục tiêu cá nhân", "Tập trung 25 phút"), seeded.map { it.title })
        assertEquals(listOf(30L, 20L, 50L, 40L), seeded.map { it.rewardAmount })
        assertEquals(Res.string.wp3_quest_wake, questTitleResource("wake"))
        assertEquals(Res.string.wp3_quest_start_day, questTitleResource("start_day"))
        assertEquals(Res.string.wp3_quest_personal_goal, questTitleResource("personal_goal"))
        assertEquals(Res.string.wp3_quest_wake_hint, questHintResource("wake"))
        assertEquals("Thức dậy", seeded.first().title)
    }

    @Test
    fun suggestion_keepsBusyOrFailedTaskThenUsesStableOrder() {
        val quests = listOf(quest("personal_goal", 50), quest("start_day", 20), quest("wake", 30))
        assertEquals("wake", suggestedQuest(quests)?.definition?.id)
        assertEquals("start_day", suggestedQuest(quests, busyQuestId = "start_day")?.definition?.id)
        assertEquals("personal_goal", suggestedQuest(quests, actionErrorQuestId = "personal_goal")?.definition?.id)
        assertEquals("wake", suggestedQuest(quests, busyQuestId = "missing")?.definition?.id)
    }

    @Test
    fun completedAndUnclaimableTasks_areNotSuggested() {
        val done = quest("wake", 30, claimed = true)
        val blocked = quest("start_day", 20, status = "BLOCKED")
        assertNull(suggestedQuest(listOf(done, blocked)))
        assertNull(suggestedQuest(listOf(done), busyQuestId = "wake", actionErrorQuestId = "wake"))
        assertEquals("personal_goal", suggestedQuest(listOf(done, blocked, quest("personal_goal", 50)))?.definition?.id)
    }

    @Test
    fun unknownIds_keepStoredTitleAndStableFallbackOrder() {
        val zeta = quest("zeta", 10, title = "Giữ nguyên zeta")
        val alpha = quest("alpha", 10, title = "Giữ nguyên alpha")
        assertNull(questTitleResource("zeta"))
        assertNull(questHintResource("alpha"))
        assertEquals("Giữ nguyên zeta", zeta.definition.title)
        assertEquals("alpha", suggestedQuest(listOf(zeta, alpha))?.definition?.id)
        assertEquals("zeta", suggestedQuest(listOf(zeta, alpha), busyQuestId = "zeta")?.definition?.id)
    }

    private fun quest(
        id: String,
        reward: Long,
        title: String = id,
        claimed: Boolean = false,
        status: String = if (claimed) QuestStatus.CLAIMED else QuestStatus.AVAILABLE,
    ) = DailyQuest(
        definition = QuestDefinition(id, title, "CUSTOM", reward, 1, true),
        attempt = QuestAttempt("attempt-$id", id, LocalDate(2026, 11, 10), 1, status),
        claimedCount = if (claimed) 1 else 0,
        earnedAmount = if (claimed) reward else 0L,
    )
}
