package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow

class RoomSettingsRepository(
    private val database: AsaLifeDatabase,
) : SettingsRepository {
    override fun observeSound(userId: String): Flow<Boolean?> = database.settingsDao().observeSound(userId)

    override suspend fun setSoundEnabled(userId: String, enabled: Boolean) {
        database.settingsDao().setSound(userId, enabled)
    }
}
