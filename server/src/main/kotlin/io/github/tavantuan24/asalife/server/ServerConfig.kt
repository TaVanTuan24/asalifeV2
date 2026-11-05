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
    val maxContextMessages: Int,
    val maxStoredMessages: Int,
) {
    val providerConfigured: Boolean get() = providerApiKey.isNotBlank()

    companion object {
        const val DEFAULT_BASE_URL = "https://api.inference.wandb.ai/v1"
        const val DEFAULT_MODEL = "deepseek-ai/DeepSeek-V4.1-Flash"
        const val DEFAULT_BIND_HOST = "127.0.0.1"

        fun fromEnv(env: Map<String, String> = System.getenv()): ServerConfig {
            val key = env["PROVIDER_API_KEY"]?.trim().orEmpty().ifBlank {
                env["ASALIFE_LLM_API_KEY"]?.trim().orEmpty()
            }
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
                maxContextMessages = 24,
                maxStoredMessages = 200,
            )
        }
    }
}
