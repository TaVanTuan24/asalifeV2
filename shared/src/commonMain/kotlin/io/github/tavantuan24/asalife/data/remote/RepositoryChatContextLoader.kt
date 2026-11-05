package io.github.tavantuan24.asalife.data.remote

import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.QuestRepository
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.platform.CompanionContext
import kotlinx.coroutines.flow.first

fun interface ChatContextLoader {
    suspend fun load(): CompanionContext
}

class RepositoryChatContextLoader(
    private val profiles: ProfileRepository,
    private val quests: QuestRepository,
    private val time: TimeEnvironment,
) : ChatContextLoader {
    override suspend fun load(): CompanionContext {
        val profile = profiles.initialize()
        quests.prepareDay(profile.id)
        val home = profiles.observeHome().first()
        val day = quests.observeDay(profile.id, time.snapshot().localDate).first()
        val done = day.filter { it.completedToday }.map { it.definition.title }
        val summary = if (done.isEmpty()) {
            "Chưa hoàn thành nhiệm vụ hôm nay."
        } else {
            "Đã hoàn thành: " + done.joinToString(", ")
        }
        return CompanionContext(
            displayName = profile.displayName,
            coinBalance = home?.coinBalance ?: 0L,
            equippedAssetKey = home?.equippedOutfitName ?: home?.equippedOutfitAssetKey,
            todaySummary = summary,
        )
    }
}
