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
    }

    @Test
    fun bindHost_usesExplicitValue() {
        val config = ServerConfig.fromEnv(mapOf("BIND_HOST" to " 0.0.0.0 "))
        assertEquals("0.0.0.0", config.bindHost)
    }

    @Test
    fun completionBody_setsMaxTokens() {
        val json = completionRequestJson("deepseek-ai/DeepSeek-V4.1-Flash", listOf(LlmTurn("user", "chào")))
        assertTrue(json.contains("\"max_tokens\":256"))
        assertTrue(json.contains("\"stream\":false"))
    }
}
