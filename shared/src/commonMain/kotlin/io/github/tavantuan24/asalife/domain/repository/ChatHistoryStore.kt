package io.github.tavantuan24.asalife.domain.repository

import io.github.tavantuan24.asalife.platform.ChatIds
import io.github.tavantuan24.asalife.platform.ChatMessage

interface ChatHistoryStore {
    suspend fun lines(): List<ChatMessage>

    suspend fun append(message: ChatMessage)

    /**
     * Replaces one saved line and leaves every other line in place.
     * The same id updates that row. A different id removes only [previousId], then stores [message].
     * A failed write keeps the previous transcript.
     */
    suspend fun replaceLine(previousId: String, message: ChatMessage)

    suspend fun clear()

    suspend fun privacyAccepted(): Boolean

    suspend fun setPrivacyAccepted(accepted: Boolean)

    suspend fun installId(): String

    suspend fun autoRead(): Boolean

    suspend fun setAutoRead(enabled: Boolean)

    /** Online opt-in; stores without persistence stay offline. */
    suspend fun chatPreferences(): ChatPreferences = ChatPreferences()

    suspend fun setChatPreferences(preferences: ChatPreferences) = Unit
}

/** Offline unless the user chose online after accepting [CHAT_CONSENT_VERSION]. */
data class ChatPreferences(
    val online: Boolean = false,
    val consentVersion: Int = 0,
    val shareProfile: Boolean = false,
) {
    val consented: Boolean get() = consentVersion >= CHAT_CONSENT_VERSION
}

/**
 * Recorded when the user chooses online. There is no consent dialog any more (owner's choice), so it
 * stays at 1: anyone who chose online before keeps it, and nobody is asked again.
 */
const val CHAT_CONSENT_VERSION = 1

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

    override suspend fun replaceLine(previousId: String, message: ChatMessage) {
        if (previousId == message.id) {
            val index = stored.indexOfFirst { it.id == message.id }
            if (index >= 0) stored[index] = message else stored += message
            return
        }
        val index = stored.indexOfFirst { it.id == previousId }
        if (index >= 0) stored.removeAt(index)
        val duplicate = stored.indexOfFirst { it.id == message.id }
        if (duplicate >= 0) {
            stored[duplicate] = message
        } else if (index >= 0) {
            stored.add(index, message)
        } else {
            stored += message
        }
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

    private var chat = ChatPreferences()

    override suspend fun chatPreferences(): ChatPreferences = chat

    override suspend fun setChatPreferences(preferences: ChatPreferences) {
        chat = preferences
    }
}
