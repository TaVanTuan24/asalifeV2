package io.github.tavantuan24.asalife.platform

interface CompanionChatGateway {
    suspend fun reply(messages: List<ChatMessage>, context: CompanionContext): ChatResult
}
