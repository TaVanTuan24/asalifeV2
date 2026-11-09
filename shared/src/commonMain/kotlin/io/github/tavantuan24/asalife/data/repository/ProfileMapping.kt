package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.entity.NudgeStateEntity
import io.github.tavantuan24.asalife.data.local.entity.UserProfileEntity
import io.github.tavantuan24.asalife.domain.model.Gender
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.domain.nudge.NudgeMemory

internal fun UserProfileEntity.toDomain(): UserProfile = UserProfile(
    id = id,
    displayName = displayName,
    preferredMode = preferredMode,
    createdAt = createdAt,
    gender = Gender.fromStored(gender),
    ageYears = ageYears,
    occupation = occupation,
    workSchedule = workSchedule,
    nameProvided = nameProvided,
)

internal fun NudgeStateEntity.toMemory(): NudgeMemory = NudgeMemory(
    lastWaterAtMillis = lastWaterAt,
    lastLunchAtMillis = lastLunchAt,
    lastEodAtMillis = lastEodAt,
    weekWindowStartMillis = weekWindowStart,
    weekCount = weekCount,
)

internal fun NudgeMemory.toEntity(userId: String): NudgeStateEntity = NudgeStateEntity(
    userId = userId,
    lastWaterAt = lastWaterAtMillis,
    lastLunchAt = lastLunchAtMillis,
    lastEodAt = lastEodAtMillis,
    weekWindowStart = weekWindowStartMillis,
    weekCount = weekCount,
)
