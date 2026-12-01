package io.github.tavantuan24.asalife.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

@Entity(
    tableName = "app_settings",
    foreignKeys = [
        ForeignKey(
            entity = UserProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onUpdate = ForeignKey.NO_ACTION,
            onDelete = ForeignKey.NO_ACTION,
        ),
    ],
)
data class AppSettingsEntity(
    @PrimaryKey val userId: String,
    val onboardingComplete: Boolean,
    val soundEnabled: Boolean,
    val themeChoice: String,
    @ColumnInfo(defaultValue = "0")
    val floatingAsaEnabled: Boolean = false,
    @ColumnInfo(defaultValue = "'M'")
    val bubbleSize: String = "M",
    @ColumnInfo(defaultValue = "'RIGHT'")
    val bubbleEdge: String = "RIGHT",
    @ColumnInfo(defaultValue = "0.5")
    val bubbleYFraction: Double = 0.5,
    @ColumnInfo(defaultValue = "-1")
    val bubbleXFraction: Double = -1.0,
    @ColumnInfo(defaultValue = "'LIVE2D'")
    val characterRenderMode: String = "LIVE2D",
    @ColumnInfo(defaultValue = "''")
    val installId: String = "",
    @ColumnInfo(defaultValue = "0")
    val chatPrivacyAccepted: Boolean = false,
    @ColumnInfo(defaultValue = "0")
    val ttsAutoRead: Boolean = false,
    @ColumnInfo(defaultValue = "0")
    val profileIncomplete: Boolean = false,
    @ColumnInfo(defaultValue = "0")
    val nudgesEnabled: Boolean = false,
    @ColumnInfo(defaultValue = "'Schedule'")
    val plannerSection: String = "Schedule",
    @ColumnInfo(defaultValue = "'Day'")
    val scheduleView: String = "Day",
    @ColumnInfo(defaultValue = "0")
    val chatOnline: Boolean = false,
    @ColumnInfo(defaultValue = "0")
    val chatConsentVersion: Int = 0,
    @ColumnInfo(defaultValue = "0")
    val chatShareProfile: Boolean = false,
    @ColumnInfo(defaultValue = "''")
    val personalGoal: String = "",
    @ColumnInfo(defaultValue = "'RARE'")
    val nudgeFrequency: String = "RARE",
    val focusStartedAt: Long? = null,
    @ColumnInfo(defaultValue = "0")
    val focusElapsedMs: Long = 0L,
    @ColumnInfo(defaultValue = "0")
    val focusRunning: Boolean = false,
    @ColumnInfo(defaultValue = "0")
    val scheduleReminderMinutes: Int = 0,
    @ColumnInfo(defaultValue = "0")
    val scheduleNowOnLock: Boolean = false,
    @ColumnInfo(defaultValue = "'CHEERFUL'")
    val chatPersonality: String = "CHEERFUL",
    @ColumnInfo(defaultValue = "''")
    val chatPersonalityCustom: String = "",
)
