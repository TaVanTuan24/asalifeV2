package io.github.tavantuan24.asalife.server

import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty

fun main() {
    val config = ServerConfig.fromEnv()
    val database = ChatDatabase(config.databasePath)
    database.purgeMessages()
    val provider = OpenAiCompatibleClient(
        http = OpenAiCompatibleClient.httpClient(),
        baseUrl = config.providerBaseUrl,
        model = config.providerModel,
        apiKey = config.providerApiKey,
    )
    val limiter = RateLimiter(database, config.installLimitPerDay, config.ipLimitPerDay)
    val handler = ChatHandler(
        database = database,
        limiter = limiter,
        provider = provider,
        config = config,
    )
    val schedule = ScheduleHandler(limiter, provider, config)
    val summarize = SummarizeHandler(limiter, provider, config)
    val reports = ReportHandler(database, limiter)
    warnIfExposed(config)
    embeddedServer(Netty, port = config.port, host = config.bindHost) {
        installChat(handler, config.providerConfigured, schedule, summarize, reports, config.appKey, config.trustProxy)
    }.start(wait = true)
}

internal fun warnIfExposed(config: ServerConfig) {
    val host = config.bindHost
    val loopback = host == "127.0.0.1" || host.equals("localhost", ignoreCase = true) || host == "::1"
    if (loopback) return
    System.err.println(
        "BIND_HOST=$host is not loopback. This server has no authentication. " +
            "Do not publish port ${config.port} to 0.0.0.0/0 while a provider key is set. " +
            "Use BIND_HOST=127.0.0.1 with an SSH tunnel, or a security group limited to a tester IP. " +
            "TLS is not in this sprint.",
    )
}
