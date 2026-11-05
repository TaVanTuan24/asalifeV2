package io.github.tavantuan24.asalife.feature.chat

import io.github.tavantuan24.asalife.platform.ChatMessage

data class ChatPanelState(
    val lines: List<ChatMessage> = emptyList(),
    val draft: String = "",
    val sending: Boolean = false,
    val privacyPrompt: Boolean = false,
    val pendingSend: Boolean = false,
    val autoRead: Boolean = false,
    val speakingId: String? = null,
    val notice: ChatNotice? = null,
    val canRetry: Boolean = false,
)

enum class ChatNotice {
    OFFLINE,
    TTS_UNAVAILABLE,
    DELETE_FAILED,
    SEND_FAILED,
}
