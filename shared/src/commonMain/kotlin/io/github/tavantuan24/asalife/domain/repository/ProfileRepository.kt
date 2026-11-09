package io.github.tavantuan24.asalife.domain.repository

import io.github.tavantuan24.asalife.domain.model.HomeSnapshot
import io.github.tavantuan24.asalife.domain.model.ProfileDraft
import io.github.tavantuan24.asalife.domain.model.ProfilePatch
import io.github.tavantuan24.asalife.domain.model.ProfileSaveResult
import io.github.tavantuan24.asalife.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

interface ProfileRepository {
    suspend fun initialize(): UserProfile

    fun observeHome(): Flow<HomeSnapshot?>

    fun observeProfile(): Flow<UserProfile?> = emptyFlow()

    suspend fun saveProfile(draft: ProfileDraft, finishOnboarding: Boolean): ProfileSaveResult =
        ProfileSaveResult.Rejected(emptySet())

    suspend fun saveProfilePatch(patch: ProfilePatch, finishOnboarding: Boolean): ProfileSaveResult =
        ProfileSaveResult.Rejected(emptySet())

    suspend fun skipOnboarding() = Unit
}
