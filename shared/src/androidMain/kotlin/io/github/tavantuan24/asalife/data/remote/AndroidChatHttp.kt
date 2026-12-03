package io.github.tavantuan24.asalife.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp

fun createAndroidChatHttpClient(appKey: String = ""): HttpClient = HttpClient(OkHttp) {
    installChatDefaults(appKey)
}

class AndroidChatClients(private val appKey: String = "") {
    private var client: HttpClient? = null

    fun get(): HttpClient {
        val existing = client
        if (existing != null) return existing
        return createAndroidChatHttpClient(appKey).also { client = it }
    }

    fun close() {
        client?.close()
        client = null
    }
}
