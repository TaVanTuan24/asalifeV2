package io.github.tavantuan24.asalife.asahome.projects

import io.github.tavantuan24.asalife.domain.model.WalletTransaction
import kotlinx.datetime.LocalDate

/** Progression facts read from the existing ledger. */
data class ProgressionSnapshot(
    val lifetimeEarned: Long = 0L,
    val questCompletions: Map<String, Int> = emptyMap(),
    val activeDays: Int = 0,
    val longestStreakDays: Int = 0,
    val completedProjectIds: Set<String> = emptySet(),
) {
    fun completions(questId: String): Int = questCompletions[questId] ?: 0
}

object ProgressionCalculator {
    /** `RoomQuestRepository.REWARD_TYPE` / `QUEST_SOURCE`; alarm wake rewards use the same pair. */
    const val REWARD_TYPE = "REWARD"
    const val QUEST_SOURCE = "QUEST"

    fun fromLedger(
        transactions: List<WalletTransaction>,
        completedProjectIds: Set<String> = emptySet(),
    ): ProgressionSnapshot {
        val rewards = transactions.filter { it.type == REWARD_TYPE && it.amountSigned > 0L }
        val questRewards = rewards.filter { it.sourceType == QUEST_SOURCE }
        val completions = questRewards
            .mapNotNull { tx -> tx.questId?.let { it to tx.localDate } }
            .distinct()
            .groupingBy { it.first }
            .eachCount()
        val days = questRewards
            .mapNotNull { it.localDate?.let(::parseDateOrNull) }
            .distinct()
            .sorted()
        return ProgressionSnapshot(
            lifetimeEarned = rewards.fold(0L) { acc, tx -> saturatingAdd(acc, tx.amountSigned) },
            questCompletions = completions,
            activeDays = days.size,
            longestStreakDays = longestStreak(days),
            completedProjectIds = completedProjectIds,
        )
    }

    internal fun longestStreak(sortedDistinctDays: List<LocalDate>): Int {
        if (sortedDistinctDays.isEmpty()) return 0
        var best = 1
        var run = 1
        for (i in 1 until sortedDistinctDays.size) {
            val gap = sortedDistinctDays[i].toEpochDays() - sortedDistinctDays[i - 1].toEpochDays()
            run = if (gap == 1L) run + 1 else 1
            if (run > best) best = run
        }
        return best
    }

    private fun parseDateOrNull(text: String): LocalDate? = runCatching { LocalDate.parse(text) }.getOrNull()

    private fun saturatingAdd(a: Long, b: Long): Long = if (b > 0 && a > Long.MAX_VALUE - b) Long.MAX_VALUE else a + b
}

/** One unmet requirement with current progress, for "3/7 ngày" style UI. */
data class RequirementProgress(val requirement: UnlockRequirement, val current: Long, val target: Long) {
    val met: Boolean get() = current >= target
}

object UnlockRules {
    fun progress(requirement: UnlockRequirement, snapshot: ProgressionSnapshot): RequirementProgress = when (requirement) {
        is UnlockRequirement.LifetimeEarned -> RequirementProgress(requirement, snapshot.lifetimeEarned, requirement.coins)
        is UnlockRequirement.QuestCompletions ->
            RequirementProgress(requirement, snapshot.completions(requirement.questId).toLong(), requirement.count.toLong())
        is UnlockRequirement.ActiveDays -> RequirementProgress(
            requirement,
            if (requirement.legacyStreak > 0 && snapshot.longestStreakDays >= requirement.legacyStreak) maxOf(snapshot.activeDays.toLong(), requirement.days.toLong()) else snapshot.activeDays.toLong(),
            requirement.days.toLong(),
        )
        is UnlockRequirement.StreakDays ->
            RequirementProgress(requirement, snapshot.longestStreakDays.toLong(), requirement.days.toLong())
        is UnlockRequirement.ProjectCompleted ->
            RequirementProgress(requirement, if (requirement.projectId in snapshot.completedProjectIds) 1L else 0L, 1L)
    }

    fun evaluate(requirements: List<UnlockRequirement>, snapshot: ProgressionSnapshot): List<RequirementProgress> =
        requirements.map { progress(it, snapshot) }

    fun unmet(requirements: List<UnlockRequirement>, snapshot: ProgressionSnapshot): List<RequirementProgress> =
        evaluate(requirements, snapshot).filterNot { it.met }

    fun isUnlocked(requirements: List<UnlockRequirement>, snapshot: ProgressionSnapshot): Boolean =
        unmet(requirements, snapshot).isEmpty()
}
