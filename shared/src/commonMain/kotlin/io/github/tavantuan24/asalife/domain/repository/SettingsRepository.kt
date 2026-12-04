package io.github.tavantuan24.asalife.domain.repository

import io.github.tavantuan24.asalife.domain.focus.FocusSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

interface SettingsRepository {
    fun observeSound(userId: String): Flow<Boolean?>

    suspend fun setSoundEnabled(userId: String, enabled: Boolean)

    fun observeCharacterRenderMode(userId: String): Flow<String?>

    suspend fun setCharacterRenderMode(userId: String, mode: String)

    suspend fun onboardingComplete(userId: String): Boolean = true

    suspend fun setOnboardingComplete(userId: String, complete: Boolean) = Unit

    fun observeProfileIncomplete(userId: String): Flow<Boolean?> = flowOf(false)

    suspend fun setProfileIncomplete(userId: String, incomplete: Boolean) = Unit

    fun observeNudgesEnabled(userId: String): Flow<Boolean?> = flowOf(false)

    suspend fun nudgesEnabled(userId: String): Boolean = false

    suspend fun setNudgesEnabled(userId: String, enabled: Boolean) = Unit

    fun observeNudgeFrequency(userId: String): Flow<String?> = flowOf(null)

    suspend fun nudgeFrequency(userId: String): String? = null

    suspend fun setNudgeFrequency(userId: String, frequency: String) = Unit

    fun observeChatPersonality(userId: String): Flow<String?> = flowOf(null)

    suspend fun chatPersonality(userId: String): String? = null

    suspend fun setChatPersonality(userId: String, personality: String) = Unit

    fun observeChatPersonalityCustom(userId: String): Flow<String?> = flowOf(null)

    suspend fun chatPersonalityCustom(userId: String): String? = null

    suspend fun setChatPersonalityCustom(userId: String, custom: String) = Unit

    fun observeScheduleReminderMinutes(userId: String): Flow<Int?> = flowOf(0)

    suspend fun scheduleReminderMinutes(userId: String): Int = 0

    suspend fun setScheduleReminderMinutes(userId: String, minutes: Int) = Unit

    fun observeScheduleNowOnLock(userId: String): Flow<Boolean> = flowOf(false)

    suspend fun scheduleNowOnLock(userId: String): Boolean = false

    suspend fun setScheduleNowOnLock(userId: String, on: Boolean) = Unit

    fun observeFocusSession(userId: String): Flow<FocusSession?> = flowOf(null)

    suspend fun focusSession(userId: String): FocusSession? = null

    /** Null clears the session. */
    suspend fun setFocusSession(userId: String, session: FocusSession?) = Unit

    fun observePlannerSection(userId: String): Flow<String?> = flowOf(null)

    suspend fun setPlannerSection(userId: String, section: String) = Unit

    // shortcut: nothing reads the Day/Week view since the week grid; drop these with the scheduleView column in a migration.
    fun observeScheduleView(userId: String): Flow<String?> = flowOf(null)

    suspend fun setScheduleView(userId: String, view: String) = Unit

    fun observeThemeChoice(userId: String): Flow<String?> = flowOf(null)

    suspend fun setThemeChoice(userId: String, choice: String) = Unit
}
