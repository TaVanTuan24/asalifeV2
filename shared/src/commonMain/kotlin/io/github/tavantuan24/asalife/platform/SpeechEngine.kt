package io.github.tavantuan24.asalife.platform

interface SpeechEngine {
    suspend fun speak(text: String): SpeechResult

    fun stop()

    /** True while Asa's voice is audible; [speak] may return before playback ends. False where unknown. */
    fun isSpeaking(): Boolean = false
}
