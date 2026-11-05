package io.github.tavantuan24.asalife.domain.repository

import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    fun observeSound(userId: String): Flow<Boolean?>

    suspend fun setSoundEnabled(userId: String, enabled: Boolean)

    fun observeCharacterRenderMode(userId: String): Flow<String?>

    suspend fun setCharacterRenderMode(userId: String, mode: String)
}
