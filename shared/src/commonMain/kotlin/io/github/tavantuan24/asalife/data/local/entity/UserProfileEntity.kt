package io.github.tavantuan24.asalife.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_profiles")
data class UserProfileEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val preferredMode: String,
    val createdAt: Long,
    val gender: String? = null,
    val ageYears: Int? = null,
    val occupation: String? = null,
    val workSchedule: String? = null,
    @ColumnInfo(defaultValue = "0")
    val nameProvided: Boolean = false,
)
