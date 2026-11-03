package io.github.tavantuan24.asalife.domain.repository

import io.github.tavantuan24.asalife.domain.model.HomeSnapshot
import io.github.tavantuan24.asalife.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow

interface ProfileRepository {
    suspend fun initialize(): UserProfile

    fun observeHome(): Flow<HomeSnapshot?>
}
