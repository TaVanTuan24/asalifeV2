package io.github.tavantuan24.asalife.domain.chat

enum class AsaPersonality {
    CHEERFUL,
    GENTLE,
    PLAYFUL,
    CALM,
    COACH,
    CUSTOM;

    companion object {
        const val CUSTOM_MAX = 300

        fun fromStored(value: String?): AsaPersonality = entries.firstOrNull { it.name == value } ?: CHEERFUL
    }
}
