package io.github.tavantuan24.asalife.asahome.projects

import io.github.tavantuan24.asalife.asahome.catalog.StyleSurface

/** The six renovation kinds from the user spec (t257u). */
enum class ProjectKind { EXPAND_ROOM, FLOOR, WALLPAPER, BALCONY, EXTRA_ROOM, FURNITURE_UPGRADE }

/** What a completed project changes. Effects are derived from completed project rows; nothing else is written. */
sealed interface ProjectEffect {
    /** Grows the room toward +x/+y so every existing placement keeps valid coordinates. */
    data class ExpandRoom(val roomId: String, val addWidth: Int, val addHeight: Int) : ProjectEffect

    /** Makes a room with `unlockedByDefault = false` usable (balcony, extra room). */
    data class UnlockRoom(val roomId: String) : ProjectEffect

    /** Makes a wallpaper or floor style available for the rooms of the project's house. */
    data class UnlockStyle(val styleId: String, val surface: StyleSurface) : ProjectEffect

    /** Puts upgraded furniture variants into the shop (`FurnitureDef.requiresProjectId`). */
    data class UnlockFurniture(val furnitureIds: List<String>) : ProjectEffect
}

/**
 * A progression condition tied to existing AsaLife activity. Everything is derived from the
 * existing coin ledger (`wallet_transactions`): quests (wake via alarm, start_day, personal_goal)
 * write `type=REWARD, sourceType=QUEST, questId, localDate` rows. No new tracking table.
 */
sealed interface UnlockRequirement {
    /** Total coins ever earned from quests/alarm rewards (spending does not reduce it). */
    data class LifetimeEarned(val coins: Long) : UnlockRequirement

    /** Number of days a given daily quest was completed (`wake`, `start_day`, `personal_goal`). */
    data class QuestCompletions(val questId: String, val count: Int) : UnlockRequirement

    /**
     * Distinct local days with at least one completed quest. Review round J (G5): the streak gates became
     * active-day gates (about 1.5x the old streak); [legacyStreak] keeps a gate met for anyone whose
     * longest streak already met the old one, so nobody loses a room they could build.
     */
    data class ActiveDays(val days: Int, val legacyStreak: Int = 0) : UnlockRequirement

    /** Longest run of consecutive local days with at least one completed quest. */
    data class StreakDays(val days: Int) : UnlockRequirement

    /** Another renovation project must be completed first. */
    data class ProjectCompleted(val projectId: String) : UnlockRequirement
}

data class ProjectDef(
    /** Globally unique (schema: unique `(userId, projectDefId)`), so it embeds the house id. */
    val id: String,
    val houseId: String,
    val kind: ProjectKind,
    val name: String,
    val cost: Long,
    /** Build time between StartProject and CompleteProject; 0 = can be completed at once. */
    val durationMinutes: Long,
    val requirements: List<UnlockRequirement>,
    val effects: List<ProjectEffect>,
    val enabled: Boolean = true,
) {
    val durationMillis: Long get() = durationMinutes * 60_000L
}
