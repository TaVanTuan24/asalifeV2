package io.github.tavantuan24.asalife.server

import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test

class ServerConfigTest {
    @Test
    fun bindHost_defaultsToLoopback() {
        val config = ServerConfig.fromEnv(emptyMap())
        assertEquals("127.0.0.1", config.bindHost)
        assertEquals(8080, config.port)
        assertEquals(ServerConfig.DEFAULT_MAX_TOKENS, config.maxTokens)
    }

    @Test
    fun bindHost_usesExplicitValue() {
        val config = ServerConfig.fromEnv(mapOf("BIND_HOST" to " 0.0.0.0 "))
        assertEquals("0.0.0.0", config.bindHost)
    }

    @Test
    fun maxTokens_readsEnvAndCapsToContextWindowMinusReserve() {
        val fromEnv = ServerConfig.fromEnv(mapOf("ASALIFE_LLM_MAX_TOKENS" to " 8192 "))
        assertEquals(8192, fromEnv.maxTokens)
        val tooHigh = ServerConfig.fromEnv(mapOf("ASALIFE_LLM_MAX_TOKENS" to "1048576"))
        assertEquals(ServerConfig.DEFAULT_MAX_TOKENS, tooHigh.maxTokens)
        val invalid = ServerConfig.fromEnv(mapOf("ASALIFE_LLM_MAX_TOKENS" to "0"))
        assertEquals(1, invalid.maxTokens)
    }

    @Test
    fun completionBody_setsMaxTokens() {
        val json = completionRequestJson("deepseek-ai/DeepSeek-V4.1-Flash", listOf(LlmTurn("user", "chào")))
        assertTrue(json.contains("\"max_tokens\":${ServerConfig.DEFAULT_MAX_TOKENS}"))
        assertTrue(json.contains("\"stream\":false"))
        val custom = completionRequestJson(
            "deepseek-ai/DeepSeek-V4.1-Flash",
            listOf(LlmTurn("user", "chào")),
            maxTokens = 1024,
        )
        assertTrue(custom.contains("\"max_tokens\":1024"))
    }
}
