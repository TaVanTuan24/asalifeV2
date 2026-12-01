package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.dao.FocusRow
import io.github.tavantuan24.asalife.domain.focus.FocusSession
import io.github.tavantuan24.asalife.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomSettingsRepository(
    private val database: AsaLifeDatabase,
) : SettingsRepository {
    override fun observeSound(userId: String): Flow<Boolean?> = database.settingsDao().observeSound(userId)

    override suspend fun setSoundEnabled(userId: String, enabled: Boolean) {
        database.settingsDao().setSound(userId, enabled)
    }

    override fun observeCharacterRenderMode(userId: String): Flow<String?> =
        database.settingsDao().observeCharacterRenderMode(userId)

    override suspend fun setCharacterRenderMode(userId: String, mode: String) {
        database.settingsDao().setCharacterRenderMode(userId, mode)
    }

    override suspend fun onboardingComplete(userId: String): Boolean =
        database.settingsDao().onboardingComplete(userId) == true

    override suspend fun setOnboardingComplete(userId: String, complete: Boolean) {
        database.settingsDao().setOnboardingComplete(userId, complete)
    }

    override fun observeProfileIncomplete(userId: String): Flow<Boolean?> =
        database.settingsDao().observeProfileIncomplete(userId)

    override suspend fun setProfileIncomplete(userId: String, incomplete: Boolean) {
        database.settingsDao().setProfileIncomplete(userId, incomplete)
    }

    override fun observeNudgesEnabled(userId: String): Flow<Boolean?> =
        database.settingsDao().observeNudgesEnabled(userId)

    override suspend fun nudgesEnabled(userId: String): Boolean =
        database.settingsDao().nudgesEnabled(userId) == true

    override suspend fun setNudgesEnabled(userId: String, enabled: Boolean) {
        database.settingsDao().setNudgesEnabled(userId, enabled)
    }

    override fun observeNudgeFrequency(userId: String): Flow<String?> =
        database.settingsDao().observeNudgeFrequency(userId)

    override suspend fun nudgeFrequency(userId: String): String? =
        database.settingsDao().nudgeFrequency(userId)

    override suspend fun setNudgeFrequency(userId: String, frequency: String) {
        database.settingsDao().setNudgeFrequency(userId, frequency)
    }

    override fun observeChatPersonality(userId: String): Flow<String?> =
        database.settingsDao().observeChatPersonality(userId)

    override suspend fun chatPersonality(userId: String): String? =
        database.settingsDao().chatPersonality(userId)

    override suspend fun setChatPersonality(userId: String, personality: String) {
        database.settingsDao().setChatPersonality(userId, personality)
    }

    override fun observeChatPersonalityCustom(userId: String): Flow<String?> =
        database.settingsDao().observeChatPersonalityCustom(userId)

    override suspend fun chatPersonalityCustom(userId: String): String? =
        database.settingsDao().chatPersonalityCustom(userId)

    override suspend fun setChatPersonalityCustom(userId: String, custom: String) {
        database.settingsDao().setChatPersonalityCustom(userId, custom)
    }

    override fun observeScheduleReminderMinutes(userId: String): Flow<Int?> =
        database.settingsDao().observeScheduleReminderMinutes(userId)

    override suspend fun scheduleReminderMinutes(userId: String): Int =
        database.settingsDao().scheduleReminderMinutes(userId) ?: 0

    override suspend fun setScheduleReminderMinutes(userId: String, minutes: Int) {
        database.settingsDao().setScheduleReminderMinutes(userId, minutes)
    }

    override fun observeScheduleNowOnLock(userId: String): Flow<Boolean> =
        database.settingsDao().observeScheduleNowOnLock(userId).map { it ?: false }

    override suspend fun scheduleNowOnLock(userId: String): Boolean =
        database.settingsDao().scheduleNowOnLock(userId) ?: false

    override suspend fun setScheduleNowOnLock(userId: String, on: Boolean) {
        database.settingsDao().setScheduleNowOnLock(userId, on)
    }

    override fun observeFocusSession(userId: String): Flow<FocusSession?> =
        database.settingsDao().observeFocus(userId).map { it?.toSession() }

    override suspend fun focusSession(userId: String): FocusSession? =
        database.settingsDao().focus(userId)?.toSession()

    override suspend fun setFocusSession(userId: String, session: FocusSession?) {
        database.settingsDao().setFocus(userId, session?.startedAtMillis, session?.elapsedMillis ?: 0L, session?.running == true)
    }

    override fun observePlannerSection(userId: String) = database.settingsDao().observePlannerSection(userId)

    override suspend fun setPlannerSection(userId: String, section: String) {
        require(section == "Schedule" || section == "Alarms") { "invalid planner section" }
        if (database.settingsDao().setPlannerSection(userId, section) == 0) {
            error("preference write failed")
        }
    }

    override fun observeScheduleView(userId: String) = database.settingsDao().observeScheduleView(userId)

    override suspend fun setScheduleView(userId: String, view: String) {
        require(view == "Day" || view == "Week") { "invalid schedule view" }
        if (database.settingsDao().setScheduleView(userId, view) == 0) {
            error("preference write failed")
        }
    }

    override fun observeThemeChoice(userId: String): Flow<String?> =
        database.settingsDao().observeThemeChoice(userId)

    override suspend fun setThemeChoice(userId: String, choice: String) {
        database.settingsDao().setThemeChoice(userId, choice)
    }
}

private fun FocusRow.toSession(): FocusSession? =
    focusStartedAt?.let { FocusSession(it, focusElapsedMs, focusRunning) }
