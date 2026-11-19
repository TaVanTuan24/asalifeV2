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

    override suspend fun replaceLine(previousId: String, message: ChatMessage) {
        database.useWriterConnection { connection ->
            connection.immediateTransaction {
                if (previousId == message.id && chatLineExists(message.id)) {
                    updateChatLine(message)
                } else {
                    if (previousId != message.id) deleteChatLine(previousId)
                    insertChatLine(message)
                }
            }
        }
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
        return database.useWriterConnection { connection ->
            connection.immediateTransaction { readChatPreferences(user) }
        }
    }

    override suspend fun setChatPreferences(preferences: ChatPreferences) {
        val user = userId()
        database.useWriterConnection { connection ->
            connection.immediateTransaction {
                usePrepared(
                    "UPDATE app_settings SET chatOnline = ?, chatConsentVersion = ?, chatShareProfile = ? WHERE userId = ?",
                ) { statement ->
                    statement.bindLong(1, if (preferences.online) 1L else 0L)
                    statement.bindLong(2, preferences.consentVersion.toLong())
                    statement.bindLong(3, if (preferences.shareProfile) 1L else 0L)
                    statement.bindText(4, user)
                    statement.step()
                }
                val changed = usePrepared("SELECT changes()") { statement ->
                    check(statement.step())
                    statement.getLong(0).toInt()
                }
                if (changed != 1) error("chat_preferences_not_saved")
            }
        }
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

    private suspend fun PooledConnection.readChatPreferences(user: String): ChatPreferences =
        usePrepared(
            "SELECT chatOnline, chatConsentVersion, chatShareProfile FROM app_settings WHERE userId = ?",
        ) { statement ->
            statement.bindText(1, user)
            if (!statement.step()) {
                ChatPreferences()
            } else {
                ChatPreferences(
                    online = statement.getLong(0) != 0L,
                    consentVersion = statement.getLong(1).toInt(),
                    shareProfile = statement.getLong(2) != 0L,
                )
            }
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

    private suspend fun PooledConnection.chatLineExists(id: String): Boolean =
        usePrepared("SELECT id FROM chat_messages WHERE id = ?") { statement ->
            statement.bindText(1, id)
            statement.step()
        }

    private suspend fun PooledConnection.deleteChatLine(id: String) {
        usePrepared("DELETE FROM chat_messages WHERE id = ?") { statement ->
            statement.bindText(1, id)
            statement.step()
        }
    }

    private suspend fun PooledConnection.updateChatLine(message: ChatMessage) {
        usePrepared("UPDATE chat_messages SET role = ?, content = ?, createdAt = ? WHERE id = ?") { statement ->
            statement.bindText(1, message.role)
            statement.bindText(2, message.content)
            statement.bindLong(3, message.createdAtEpochMillis)
            statement.bindText(4, message.id)
            statement.step()
        }
    }

    private suspend fun PooledConnection.insertChatLine(message: ChatMessage) {
        usePrepared(
            "INSERT INTO chat_messages (id, role, content, createdAt) VALUES (?, ?, ?, ?)",
        ) { statement ->
            statement.bindText(1, message.id)
            statement.bindText(2, message.role)
            statement.bindText(3, message.content)
            statement.bindLong(4, message.createdAtEpochMillis)
            statement.step()
        }
    }
}
