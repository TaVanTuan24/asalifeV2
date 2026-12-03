package io.github.tavantuan24.asalife.data.remote

import io.ktor.client.HttpClientConfig
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

fun HttpClientConfig<*>.installChatDefaults() {
    install(ContentNegotiation) {
        json(
            Json {
                ignoreUnknownKeys = true
                explicitNulls = false
            },
        )
    }
    install(HttpTimeout) {
        // Above the server's 55 s provider timeout so a slow reply arrives as a 502, not a cut-off.
        requestTimeoutMillis = 60_000
        connectTimeoutMillis = 8_000
        socketTimeoutMillis = 60_000
    }
    expectSuccess = false
}
