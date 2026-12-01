package io.github.tavantuan24.asalife.data.remote

import io.github.tavantuan24.asalife.domain.model.CompleteQuestResult
import io.github.tavantuan24.asalife.domain.model.DailyQuest
import io.github.tavantuan24.asalife.domain.model.Gender
import io.github.tavantuan24.asalife.domain.model.HomeSnapshot
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.QuestRepository
import io.github.tavantuan24.asalife.domain.repository.SettingsRepository
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.time.TimeSnapshot
import io.github.tavantuan24.asalife.domain.time.TimeZoneProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

class RepositoryChatContextLoaderTest {
    @Test
    fun bangkokClock_addsLocalTime_andKeepsOutfitName() = runTest {
        val context = loader().load()
        assertEquals("Bộ đồ ngủ", context.equippedAssetKey)
        assertEquals(12L, context.coinBalance)
        assertEquals("FEMALE", context.gender)
        assertEquals(21, context.ageYears)
        assertEquals("sinh viên", context.occupation)
        assertEquals("ca sáng", context.workSchedule)
        assertEquals("2026-11-06T13:00:00+07:00", context.localTimeIso)
        assertEquals("Chưa hoàn thành nhiệm vụ hôm nay.", context.todaySummary)
        assertNull(context.personality)
        assertNull(context.personalityCustom)
    }

    @Test
    fun personality_sendsOnlyTheSelectedTone_andOmitsBlankCustom() = runTest {
        var saved: String? = "CHEERFUL"
        var custom = "Gọi mình là cậu"
        val loader = loader(object : SettingsRepository {
            override fun observeSound(userId: String) = flowOf(true)
            override suspend fun setSoundEnabled(userId: String, enabled: Boolean) = Unit
            override fun observeCharacterRenderMode(userId: String) = flowOf(null)
            override suspend fun setCharacterRenderMode(userId: String, mode: String) = Unit
            override suspend fun chatPersonality(userId: String) = saved
            override suspend fun chatPersonalityCustom(userId: String) = custom
        })
        assertNull(loader.load().personality)
        saved = "UNKNOWN"
        assertNull(loader.load().personality)
        saved = "GENTLE"
        val preset = loader.load()
        assertEquals("GENTLE", preset.personality)
        assertNull(preset.personalityCustom)
        saved = "CUSTOM"
        val customized = loader.load()
        assertEquals("CUSTOM", customized.personality)
        assertEquals(custom, customized.personalityCustom)
        custom = "   "
        val blank = loader.load()
        assertNull(blank.personality)
        assertNull(blank.personalityCustom)
    }

    @Test
    fun loadsMemoryAndSummary() = runTest {
        val store = io.github.tavantuan24.asalife.domain.repository.MemoryChatMemoryStore(newId = { "mem-1" })
        store.apply(listOf(io.github.tavantuan24.asalife.domain.chat.ChatMemoryOp.Add(io.github.tavantuan24.asalife.domain.chat.ChatMemoryKind.LIKE, "thích trà")), null, 1L)
        store.saveSummary(null, io.github.tavantuan24.asalife.domain.chat.ChatSummary("tóm tắt", 5L, "m5"), emptyList(), 2L)
        val loaded = loader(memory = store).load()
        assertEquals(listOf("m1" to "thích trà"), loaded.memory!!.map { it.ref to it.memory.text })
        assertEquals("tóm tắt", loaded.summary!!.text)
        assertNull(loader().load().memory)
    }

    private fun loader(
        settings: SettingsRepository? = null,
        memory: io.github.tavantuan24.asalife.domain.repository.ChatMemoryStore? = null,
    ): RepositoryChatContextLoader {
        val profile = UserProfile(
            id = "user",
            displayName = "Lan",
            preferredMode = "UNSET",
            createdAt = 1L,
            gender = Gender.FEMALE,
            ageYears = 21,
            occupation = "sinh viên",
            workSchedule = "ca sáng",
        )
        return RepositoryChatContextLoader(
            profiles = object : ProfileRepository {
                override suspend fun initialize(): UserProfile = profile
                override fun observeHome(): Flow<HomeSnapshot?> = flowOf(
                    HomeSnapshot(
                        profile = profile,
                        coinBalance = 12L,
                        equippedOutfitName = "Bộ đồ ngủ",
                        equippedOutfitAssetKey = "outfit_pajama",
                    ),
                )
            },
            quests = object : QuestRepository {
                override suspend fun prepareDay(userId: String): TimeSnapshot = TimeSnapshot(
                    instant = Instant.parse("2026-11-06T06:00:00Z"),
                    zone = TimeZone.of("Asia/Bangkok"),
                    localDate = LocalDate(2026, 11, 6),
                )
                override fun observeDay(userId: String, date: LocalDate): Flow<List<DailyQuest>> = flowOf(emptyList())
                override suspend fun complete(
                    userId: String,
                    questId: String,
                    displayedDate: LocalDate,
                    attemptId: String,
                ): CompleteQuestResult = error("unused")
            },
            time = TimeEnvironment(
                clock = object : Clock {
                    override fun now(): Instant = Instant.parse("2026-11-06T06:00:00Z")
                },
                timeZoneProvider = TimeZoneProvider { TimeZone.of("Asia/Bangkok") },
            ),
            settings = settings,
            memory = memory,
        )
    }
}
