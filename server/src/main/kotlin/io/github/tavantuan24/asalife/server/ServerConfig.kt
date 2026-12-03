package io.github.tavantuan24.asalife.server

data class ServerConfig(
    val providerBaseUrl: String,
    val providerModel: String,
    val providerApiKey: String,
    val databasePath: String,
    val port: Int,
    val bindHost: String,
    val installLimitPerDay: Int,
    val ipLimitPerDay: Int,
    val maxMessageChars: Int,
    val maxTokens: Int = DEFAULT_MAX_TOKENS,
    /** Shared key the app sends in [APP_KEY_HEADER]; blank leaves every route open. */
    val appKey: String = "",
    /** Behind a local reverse proxy (Caddy), take the client IP from X-Forwarded-For. */
    val trustProxy: Boolean = false,
) {
    val providerConfigured: Boolean get() = providerApiKey.isNotBlank()

    companion object {
        const val DEFAULT_BASE_URL = "https://api.inference.wandb.ai/v1"
        const val DEFAULT_MODEL = "deepseek-ai/DeepSeek-V4.1-Flash"
        const val DEFAULT_BIND_HOST = "127.0.0.1"

        /**
         * DeepSeek counts reasoning tokens against max_tokens. The old 256-400 caps were used up by
         * reasoning, which left content null. 4096 leaves room for reasoning plus a long answer and
         * still finishes inside PROVIDER_TIMEOUT_MILLIS. The hard limit bounds cost per call.
         */
        const val DEFAULT_MAX_TOKENS = 4_096
        const val MAX_TOKENS_LIMIT = 16_384

        /** Below the app's 60 s chat timeout, so the app gets a 502 instead of timing out first. */
        const val PROVIDER_TIMEOUT_MILLIS = 55_000L

        fun resolvedMaxTokens(requested: Int): Int = requested.coerceIn(1, MAX_TOKENS_LIMIT)

        fun fromEnv(env: Map<String, String> = System.getenv()): ServerConfig {
            val key = env["PROVIDER_API_KEY"]?.trim().orEmpty().ifBlank {
                env["ASALIFE_LLM_API_KEY"]?.trim().orEmpty()
            }
            val requested = env["ASALIFE_LLM_MAX_TOKENS"]?.trim()?.toIntOrNull() ?: DEFAULT_MAX_TOKENS
            return ServerConfig(
                providerBaseUrl = env["PROVIDER_BASE_URL"]?.trim().orEmpty().ifBlank { DEFAULT_BASE_URL },
                providerModel = env["PROVIDER_MODEL"]?.trim().orEmpty().ifBlank { DEFAULT_MODEL },
                providerApiKey = key,
                databasePath = env["DATABASE_PATH"]?.trim().orEmpty().ifBlank { "asalife-chat.db" },
                port = env["PORT"]?.toIntOrNull()?.takeIf { it in 1..65535 } ?: 8080,
                bindHost = env["BIND_HOST"]?.trim().orEmpty().ifBlank { DEFAULT_BIND_HOST },
                installLimitPerDay = env["RATE_LIMIT_INSTALL_PER_DAY"]?.toIntOrNull()?.coerceAtLeast(1) ?: 500,
                ipLimitPerDay = env["RATE_LIMIT_IP_PER_DAY"]?.toIntOrNull()?.coerceAtLeast(1) ?: 2000,
                maxMessageChars = 2_000,
                maxTokens = resolvedMaxTokens(requested),
                appKey = env["ASALIFE_APP_KEY"]?.trim().orEmpty(),
                trustProxy = env["TRUST_PROXY"]?.trim().equals("true", ignoreCase = true),
            )
        }
    }
}
