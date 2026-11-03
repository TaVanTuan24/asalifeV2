package io.github.tavantuan24.asalife.data.local

sealed interface DatabaseOpenResult {
    data class Ready(val database: AsaLifeDatabase) : DatabaseOpenResult

    data class Unsupported(val reason: String) : DatabaseOpenResult
}
