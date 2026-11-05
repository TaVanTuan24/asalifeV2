package io.github.tavantuan24.asalife.server

import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty

fun main() {
    val config = ServerConfig.fromEnv()
    val database = ChatDatabase(config.databasePath)
    val handler = ChatHandler(
        database = database,
        limiter = RateLimiter(database, config.installLimitPerDay, config.ipLimitPerDay),
        provider = OpenAiCompatibleClient(
            http = OpenAiCompatibleClient.httpClient(),
            baseUrl = config.providerBaseUrl,
            model = config.providerModel,
            apiKey = config.providerApiKey,
        ),
        config = config,
    )
    embeddedServer(Netty, port = config.port, host = "0.0.0.0") {
        installChat(handler, config.providerConfigured)
    }.start(wait = true)
}
