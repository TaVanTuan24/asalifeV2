package io.github.tavantuan24.asalife.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp

fun createAndroidChatHttpClient(): HttpClient = HttpClient(OkHttp) {
    installChatDefaults()
}

class AndroidChatClients {
    private var client: HttpClient? = null

    fun get(): HttpClient {
        val existing = client
        if (existing != null) return existing
        return createAndroidChatHttpClient().also { client = it }
    }

    fun close() {
        client?.close()
        client = null
    }
}
