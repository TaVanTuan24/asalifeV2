package io.github.tavantuan24.asalife.platform

interface SpeechEngine {
    suspend fun speak(text: String): SpeechResult

    fun stop()
}
