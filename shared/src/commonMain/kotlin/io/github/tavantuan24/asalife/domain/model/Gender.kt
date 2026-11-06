package io.github.tavantuan24.asalife.domain.model

enum class Gender {
    MALE,
    FEMALE,
    OTHER,
    PREFER_NOT,
    ;

    companion object {
        fun fromStored(value: String?): Gender? =
            entries.firstOrNull { it.name == value }
    }
}
