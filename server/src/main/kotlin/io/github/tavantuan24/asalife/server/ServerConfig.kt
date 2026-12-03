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
) {
    val providerConfigured: Boolean get() = providerApiKey.isNotBlank()

    companion object {
        const val DEFAULT_BASE_URL = "https://api.inference.wandb.ai/v1"
        const val DEFAULT_MODEL = "deepseek-ai/DeepSeek-V4.1-Flash"
        const val DEFAULT_BIND_HOST = "127.0.0.1"

        /**
         * WandB DeepSeek-V4.1-Flash context / documented max output: 1,048,576 tokens
         * (official W&B model page: 1M context; models.dev / providers.dev: max output 1,048,576).
         * A live POST with max_tokens=1048576 was rejected: prompt + max_tokens must fit
         * in that window (HTTP 400 context_length, limit=1048576, actual=1048613).
         * Reserve 128K for the prompt so chat/history/memory still fit.
         */
        const val PROVIDER_CONTEXT_WINDOW = 1_048_576
        const val INPUT_TOKEN_RESERVE = 131_072
        const val DEFAULT_MAX_TOKENS = PROVIDER_CONTEXT_WINDOW - INPUT_TOKEN_RESERVE

        fun resolvedMaxTokens(requested: Int): Int =
            requested.coerceIn(1, PROVIDER_CONTEXT_WINDOW - INPUT_TOKEN_RESERVE)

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
            )
        }
    }
}
