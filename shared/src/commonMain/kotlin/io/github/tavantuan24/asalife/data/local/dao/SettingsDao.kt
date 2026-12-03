package io.github.tavantuan24.asalife.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.github.tavantuan24.asalife.data.local.entity.AppSettingsEntity
import io.github.tavantuan24.asalife.data.local.entity.OverlayPreferenceRow
import kotlinx.coroutines.flow.Flow

@Dao
interface SettingsDao {
    @Query("SELECT * FROM app_settings WHERE userId = :userId LIMIT 1")
    suspend fun find(userId: String): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(settings: AppSettingsEntity)

    @Query("SELECT COUNT(*) FROM app_settings")
    suspend fun count(): Int

    @Query("SELECT soundEnabled FROM app_settings WHERE userId = :userId")
    fun observeSound(userId: String): Flow<Boolean?>

    @Query("UPDATE app_settings SET soundEnabled = :enabled WHERE userId = :userId")
    suspend fun setSound(userId: String, enabled: Boolean): Int

    @Query("SELECT characterRenderMode FROM app_settings WHERE userId = :userId")
    fun observeCharacterRenderMode(userId: String): Flow<String?>

    @Query("UPDATE app_settings SET characterRenderMode = :mode WHERE userId = :userId")
    suspend fun setCharacterRenderMode(userId: String, mode: String)

    @Query("SELECT installId FROM app_settings WHERE userId = :userId")
    suspend fun installId(userId: String): String?

    @Query("UPDATE app_settings SET installId = :installId WHERE userId = :userId")
    suspend fun setInstallId(userId: String, installId: String)

    @Query("SELECT chatPrivacyAccepted FROM app_settings WHERE userId = :userId")
    suspend fun chatPrivacyAccepted(userId: String): Boolean?

    @Query("UPDATE app_settings SET chatPrivacyAccepted = :accepted WHERE userId = :userId")
    suspend fun setChatPrivacyAccepted(userId: String, accepted: Boolean)

    @Query("SELECT chatOnline FROM app_settings WHERE userId = :userId")
    suspend fun chatOnline(userId: String): Boolean?

    @Query("SELECT chatConsentVersion FROM app_settings WHERE userId = :userId")
    suspend fun chatConsentVersion(userId: String): Int?

    @Query("SELECT chatShareProfile FROM app_settings WHERE userId = :userId")
    suspend fun chatShareProfile(userId: String): Boolean?

    @Query(
        "UPDATE app_settings SET chatOnline = :online, chatConsentVersion = :consentVersion, " +
            "chatShareProfile = :shareProfile WHERE userId = :userId",
    )
    suspend fun setChatPreferences(userId: String, online: Boolean, consentVersion: Int, shareProfile: Boolean)

    @Query("SELECT themeChoice FROM app_settings WHERE userId = :userId")
    fun observeThemeChoice(userId: String): Flow<String?>

    @Query("UPDATE app_settings SET themeChoice = :choice WHERE userId = :userId")
    suspend fun setThemeChoice(userId: String, choice: String)

    @Query("SELECT ttsAutoRead FROM app_settings WHERE userId = :userId")
    suspend fun ttsAutoRead(userId: String): Boolean?

    @Query("UPDATE app_settings SET ttsAutoRead = :enabled WHERE userId = :userId")
    suspend fun setTtsAutoRead(userId: String, enabled: Boolean)

    @Query("SELECT onboardingComplete FROM app_settings WHERE userId = :userId")
    suspend fun onboardingComplete(userId: String): Boolean?

    @Query("UPDATE app_settings SET onboardingComplete = :complete WHERE userId = :userId")
    suspend fun setOnboardingComplete(userId: String, complete: Boolean)

    @Query("SELECT profileIncomplete FROM app_settings WHERE userId = :userId")
    fun observeProfileIncomplete(userId: String): Flow<Boolean?>

    @Query("UPDATE app_settings SET profileIncomplete = :incomplete WHERE userId = :userId")
    suspend fun setProfileIncomplete(userId: String, incomplete: Boolean)

    @Query("SELECT nudgesEnabled FROM app_settings WHERE userId = :userId")
    suspend fun nudgesEnabled(userId: String): Boolean?

    @Query("SELECT nudgesEnabled FROM app_settings WHERE userId = :userId")
    fun observeNudgesEnabled(userId: String): Flow<Boolean?>

    @Query("UPDATE app_settings SET nudgesEnabled = :enabled WHERE userId = :userId")
    suspend fun setNudgesEnabled(userId: String, enabled: Boolean)

    @Query("SELECT nudgeFrequency FROM app_settings WHERE userId = :userId")
    suspend fun nudgeFrequency(userId: String): String?

    @Query("SELECT nudgeFrequency FROM app_settings WHERE userId = :userId")
    fun observeNudgeFrequency(userId: String): Flow<String?>

    @Query("UPDATE app_settings SET nudgeFrequency = :frequency WHERE userId = :userId")
    suspend fun setNudgeFrequency(userId: String, frequency: String)

    @Query("SELECT chatPersonality FROM app_settings WHERE userId = :userId")
    fun observeChatPersonality(userId: String): Flow<String?>

    @Query("SELECT chatPersonality FROM app_settings WHERE userId = :userId")
    suspend fun chatPersonality(userId: String): String?

    @Query("UPDATE app_settings SET chatPersonality = :personality WHERE userId = :userId")
    suspend fun setChatPersonality(userId: String, personality: String)

    @Query("SELECT chatPersonalityCustom FROM app_settings WHERE userId = :userId")
    fun observeChatPersonalityCustom(userId: String): Flow<String?>

    @Query("SELECT chatPersonalityCustom FROM app_settings WHERE userId = :userId")
    suspend fun chatPersonalityCustom(userId: String): String?

    @Query("UPDATE app_settings SET chatPersonalityCustom = :custom WHERE userId = :userId")
    suspend fun setChatPersonalityCustom(userId: String, custom: String)

    @Query("SELECT scheduleReminderMinutes FROM app_settings WHERE userId = :userId")
    suspend fun scheduleReminderMinutes(userId: String): Int?

    @Query("SELECT scheduleReminderMinutes FROM app_settings WHERE userId = :userId")
    fun observeScheduleReminderMinutes(userId: String): Flow<Int?>

    @Query("UPDATE app_settings SET scheduleReminderMinutes = :minutes WHERE userId = :userId")
    suspend fun setScheduleReminderMinutes(userId: String, minutes: Int)

    @Query("SELECT scheduleNowOnLock FROM app_settings WHERE userId = :userId")
    suspend fun scheduleNowOnLock(userId: String): Boolean?

    @Query("SELECT scheduleNowOnLock FROM app_settings WHERE userId = :userId")
    fun observeScheduleNowOnLock(userId: String): Flow<Boolean?>

    @Query("UPDATE app_settings SET scheduleNowOnLock = :on WHERE userId = :userId")
    suspend fun setScheduleNowOnLock(userId: String, on: Boolean)

    @Query("SELECT focusStartedAt, focusElapsedMs, focusRunning FROM app_settings WHERE userId = :userId")
    fun observeFocus(userId: String): Flow<FocusRow?>

    @Query("SELECT focusStartedAt, focusElapsedMs, focusRunning FROM app_settings WHERE userId = :userId")
    suspend fun focus(userId: String): FocusRow?

    @Query("UPDATE app_settings SET focusStartedAt = :startedAt, focusElapsedMs = :elapsedMs, focusRunning = :running WHERE userId = :userId")
    suspend fun setFocus(userId: String, startedAt: Long?, elapsedMs: Long, running: Boolean)

    @Query("SELECT plannerSection FROM app_settings WHERE userId = :userId")
    fun observePlannerSection(userId: String): Flow<String?>

    @Query("UPDATE app_settings SET plannerSection = :section WHERE userId = :userId")
    suspend fun setPlannerSection(userId: String, section: String): Int

    @Query("SELECT personalGoal FROM app_settings WHERE userId = :userId")
    fun observePersonalGoal(userId: String): Flow<String?>

    @Query("UPDATE app_settings SET personalGoal = :goal WHERE userId = :userId")
    suspend fun setPersonalGoal(userId: String, goal: String): Int

    @Query("SELECT scheduleView FROM app_settings WHERE userId = :userId")
    fun observeScheduleView(userId: String): Flow<String?>

    @Query("UPDATE app_settings SET scheduleView = :view WHERE userId = :userId")
    suspend fun setScheduleView(userId: String, view: String): Int

    @Query(
        """
        SELECT floatingAsaEnabled, bubbleSize, bubbleEdge, bubbleYFraction, bubbleXFraction
        FROM app_settings WHERE userId = :userId
        """,
    )
    fun observeOverlay(userId: String): Flow<OverlayPreferenceRow?>

    @Query(
        """
        SELECT floatingAsaEnabled, bubbleSize, bubbleEdge, bubbleYFraction, bubbleXFraction
        FROM app_settings WHERE userId = :userId
        """,
    )
    suspend fun overlay(userId: String): OverlayPreferenceRow?

    @Query("UPDATE app_settings SET floatingAsaEnabled = :enabled WHERE userId = :userId")
    suspend fun setFloatingAsaEnabled(userId: String, enabled: Boolean)

    @Query("UPDATE app_settings SET bubbleSize = :size WHERE userId = :userId")
    suspend fun setBubbleSize(userId: String, size: String)

    @Query("UPDATE app_settings SET bubbleXFraction = :xFraction, bubbleYFraction = :yFraction WHERE userId = :userId")
    suspend fun setBubblePosition(userId: String, xFraction: Double, yFraction: Double)
}

data class FocusRow(
    val focusStartedAt: Long?,
    val focusElapsedMs: Long,
    val focusRunning: Boolean,
)
