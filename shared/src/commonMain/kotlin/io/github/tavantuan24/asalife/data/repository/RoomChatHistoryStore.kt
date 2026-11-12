package io.github.tavantuan24.asalife.data.repository

import androidx.room.PooledConnection
import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.entity.ChatMessageEntity
import io.github.tavantuan24.asalife.domain.repository.ChatHistoryStore
import io.github.tavantuan24.asalife.domain.repository.ChatPreferences
import io.github.tavantuan24.asalife.platform.ChatMessage

class RoomChatHistoryStore(
    private val database: AsaLifeDatabase,
    private val userId: suspend () -> String,
    private val newId: () -> String,
) : ChatHistoryStore {
    override suspend fun lines(): List<ChatMessage> =
        database.chatDao().all().map { row ->
            ChatMessage(
                id = row.id,
                role = row.role,
                content = row.content,
                createdAtEpochMillis = row.createdAt,
            )
        }

    override suspend fun append(message: ChatMessage) {
        database.chatDao().insert(
            ChatMessageEntity(
                id = message.id,
                role = message.role,
                content = message.content,
                createdAt = message.createdAtEpochMillis,
            ),
        )
    }

    override suspend fun clear() {
        database.chatDao().clear()
    }

    override suspend fun privacyAccepted(): Boolean =
        database.settingsDao().chatPrivacyAccepted(userId()) == true

    override suspend fun setPrivacyAccepted(accepted: Boolean) {
        database.settingsDao().setChatPrivacyAccepted(userId(), accepted)
    }

    override suspend fun installId(): String {
        val user = userId()
        return database.useWriterConnection { transactor ->
            transactor.immediateTransaction {
                val existing = readInstallId(user)
                if (existing.isNotEmpty()) {
                    existing
                } else {
                    val created = newId()
                    val claimed = claimBlankInstallId(user, created)
                    if (claimed == 1) created else readInstallId(user).ifEmpty { created }
                }
            }
        }
    }

    override suspend fun chatPreferences(): ChatPreferences {
        val user = userId()
        val dao = database.settingsDao()
        return ChatPreferences(
            online = dao.chatOnline(user) == true,
            consentVersion = dao.chatConsentVersion(user) ?: 0,
            shareProfile = dao.chatShareProfile(user) == true,
        )
    }

    override suspend fun setChatPreferences(preferences: ChatPreferences) {
        database.settingsDao().setChatPreferences(
            userId(),
            preferences.online,
            preferences.consentVersion,
            preferences.shareProfile,
        )
    }

    override suspend fun autoRead(): Boolean =
        database.settingsDao().ttsAutoRead(userId()) == true

    override suspend fun setAutoRead(enabled: Boolean) {
        database.settingsDao().setTtsAutoRead(userId(), enabled)
    }

    private suspend fun PooledConnection.readInstallId(user: String): String =
        usePrepared("SELECT installId FROM app_settings WHERE userId = ?") { statement ->
            statement.bindText(1, user)
            if (statement.step()) statement.getText(0).trim() else ""
        }

    private suspend fun PooledConnection.claimBlankInstallId(user: String, created: String): Int {
        usePrepared(
            "UPDATE app_settings SET installId = ? WHERE userId = ? AND TRIM(installId) = ''",
        ) { statement ->
            statement.bindText(1, created)
            statement.bindText(2, user)
            statement.step()
        }
        return usePrepared("SELECT changes()") { statement ->
            check(statement.step())
            statement.getLong(0).toInt()
        }
    }
}
