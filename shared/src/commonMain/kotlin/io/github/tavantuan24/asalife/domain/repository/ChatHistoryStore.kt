package io.github.tavantuan24.asalife.domain.repository

import io.github.tavantuan24.asalife.platform.ChatIds
import io.github.tavantuan24.asalife.platform.ChatMessage

interface ChatHistoryStore {
    suspend fun lines(): List<ChatMessage>

    suspend fun append(message: ChatMessage)

    suspend fun clear()

    suspend fun privacyAccepted(): Boolean

    suspend fun setPrivacyAccepted(accepted: Boolean)

    suspend fun installId(): String

    suspend fun autoRead(): Boolean

    suspend fun setAutoRead(enabled: Boolean)
}

class MemoryChatHistoryStore(
    private val newId: () -> String = { ChatIds.new() },
) : ChatHistoryStore {
    private val stored = mutableListOf<ChatMessage>()
    private var privacy = false
    private var auto = false
    private var install = ""

    override suspend fun lines(): List<ChatMessage> = stored.toList()

    override suspend fun append(message: ChatMessage) {
        stored += message
    }

    override suspend fun clear() {
        stored.clear()
    }

    override suspend fun privacyAccepted(): Boolean = privacy

    override suspend fun setPrivacyAccepted(accepted: Boolean) {
        privacy = accepted
    }

    override suspend fun installId(): String {
        if (install.isBlank()) install = newId()
        return install
    }

    override suspend fun autoRead(): Boolean = auto

    override suspend fun setAutoRead(enabled: Boolean) {
        auto = enabled
    }
}
