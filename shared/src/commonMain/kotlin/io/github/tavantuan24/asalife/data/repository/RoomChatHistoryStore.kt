package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.entity.ChatMessageEntity
import io.github.tavantuan24.asalife.domain.repository.ChatHistoryStore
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
        val id = userId()
        val existing = database.settingsDao().installId(id)?.trim().orEmpty()
        if (existing.isNotEmpty()) return existing
        val created = newId()
        database.settingsDao().setInstallId(id, created)
        return created
    }

    override suspend fun autoRead(): Boolean =
        database.settingsDao().ttsAutoRead(userId()) == true

    override suspend fun setAutoRead(enabled: Boolean) {
        database.settingsDao().setTtsAutoRead(userId(), enabled)
    }
}
