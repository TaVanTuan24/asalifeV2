package io.github.tavantuan24.asalife.data.remote

import io.github.tavantuan24.asalife.domain.chat.AsaPersonality
import io.github.tavantuan24.asalife.domain.chat.chatAlarmRefs
import io.github.tavantuan24.asalife.domain.chat.chatMemoryRefs
import io.github.tavantuan24.asalife.domain.repository.ChatMemoryStore
import io.github.tavantuan24.asalife.domain.chat.chatScheduleRefs
import io.github.tavantuan24.asalife.domain.repository.ScheduleRepository
import io.github.tavantuan24.asalife.domain.repository.AlarmRepository
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.QuestRepository
import io.github.tavantuan24.asalife.domain.repository.SettingsRepository
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.time.toOffsetDateTime
import io.github.tavantuan24.asalife.platform.CompanionContext
import kotlinx.coroutines.flow.first

fun interface ChatContextLoader {
    suspend fun load(): CompanionContext
}

class RepositoryChatContextLoader(
    private val profiles: ProfileRepository,
    private val quests: QuestRepository,
    private val time: TimeEnvironment,
    /** Lets online chat offer alarm changes; null keeps chat to talk only. */
    private val alarms: AlarmRepository? = null,
    /** Lets online chat offer schedule changes; null keeps chat to talk only. */
    private val schedule: ScheduleRepository? = null,
    private val settings: SettingsRepository? = null,
    /** Lets chat use and change what Asa remembers; null keeps chat without memory. */
    private val memory: ChatMemoryStore? = null,
) : ChatContextLoader {
    override suspend fun load(): CompanionContext {
        val profile = profiles.initialize()
        quests.prepareDay(profile.id)
        val home = profiles.observeHome().first()
        val snapshot = time.snapshot()
        val day = quests.observeDay(profile.id, snapshot.localDate).first()
        val done = day.filter { it.completedToday }.map { it.definition.title }
        val summary = if (done.isEmpty()) {
            "Chưa hoàn thành nhiệm vụ hôm nay."
        } else {
            "Đã hoàn thành: " + done.joinToString(", ")
        }
        val personality = AsaPersonality.fromStored(settings?.chatPersonality(profile.id))
        val custom = if (personality == AsaPersonality.CUSTOM) {
            settings?.chatPersonalityCustom(profile.id)?.takeIf { it.isNotBlank() }
        } else null
        val personalityKey = when (personality) {
            AsaPersonality.CHEERFUL -> null
            AsaPersonality.CUSTOM -> custom?.let { personality.name }
            else -> personality.name
        }
        return CompanionContext(
            displayName = profile.displayName,
            coinBalance = home?.coinBalance ?: 0L,
            equippedAssetKey = home?.equippedOutfitName ?: home?.equippedOutfitAssetKey,
            todaySummary = summary,
            gender = profile.gender?.name,
            ageYears = profile.ageYears,
            occupation = profile.occupation?.trim()?.ifEmpty { null },
            workSchedule = profile.workSchedule?.trim()?.ifEmpty { null },
            localTimeIso = snapshot.toOffsetDateTime(),
            alarms = alarms?.let { repository -> chatAlarmRefs(repository.list()) },
            schedule = schedule?.let { repository -> chatScheduleRefs(repository.list(profile.id)) },
            personality = personalityKey,
            personalityCustom = custom,
            memory = memory?.let { store -> chatMemoryRefs(store.list()) },
            summary = memory?.summary(),
        )
    }
}
