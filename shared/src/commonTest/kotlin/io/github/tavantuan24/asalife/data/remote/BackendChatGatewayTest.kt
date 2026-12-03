package io.github.tavantuan24.asalife.data.remote

import io.github.tavantuan24.asalife.platform.ChatMessage
import io.github.tavantuan24.asalife.platform.ChatResult
import io.github.tavantuan24.asalife.platform.CompanionContext
import io.github.tavantuan24.asalife.platform.ScriptedCompanionChatGateway
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class BackendChatGatewayTest {
    private val context = CompanionContext("Bạn", 12L, null, "Chưa hoàn thành nhiệm vụ hôm nay.")
    private val messages = listOf(ChatMessage("u1", "user", "chào Asa", 1L))

    @Test
    fun success_mapsReplyDto() = runTest {
        var calls = 0
        val client = HttpClient(
            MockEngine {
                calls += 1
                respond(
                    content = """{"id":"srv-1","role":"assistant","content":"Chào bạn","createdAtEpochMillis":99}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf("Content-Type", "application/json"),
                )
            },
        ) { installChatDefaults() }
        val gateway = BackendChatGateway(
            clientProvider = { client },
            baseUrl = "http://example.test",
            fallback = ScriptedCompanionChatGateway(ids = { "local" }, clock = { 2L }),
            installId = { "install-0001" },
        )
        val result = gateway.reply(messages, context) as ChatResult.Success
        assertEquals(1, calls)
        assertEquals("srv-1", result.message.id)
        assertEquals("Chào bạn", result.message.content)
        assertEquals(99L, result.message.createdAtEpochMillis)
    }

    @Test
    fun report_postsReplyWithAppKey() = runTest {
        var path = ""
        var key: String? = null
        var body = ""
        val client = HttpClient(
            MockEngine { request ->
                path = request.url.encodedPath
                key = request.headers[CHAT_APP_KEY_HEADER]
                body = (request.body as io.ktor.http.content.TextContent).text
                respond("""{"reported":true}""", HttpStatusCode.OK, headersOf("Content-Type", "application/json"))
            },
        ) { installChatDefaults(appKey = "k-123") }
        val gateway = BackendChatGateway(
            clientProvider = { client },
            baseUrl = "https://example.test",
            fallback = ScriptedCompanionChatGateway(ids = { "local" }, clock = { 2L }),
            installId = { "install-0001" },
        )
        assertTrue(gateway.report("câu xấu"))
        assertEquals("/v1/chat/report", path)
        assertEquals("k-123", key)
        assertTrue(body.contains("\"installId\":\"install-0001\""))
        assertTrue(body.contains("câu xấu"))
    }

    @Test
    fun postsHistoryFromTheTranscript() = runTest {
        var body = ""
        val client = HttpClient(
            MockEngine { request ->
                body = (request.body as io.ktor.http.content.TextContent).text
                respond(
                    content = """{"id":"srv-1","role":"assistant","content":"Dạ","createdAtEpochMillis":99}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf("Content-Type", "application/json"),
                )
            },
        ) { installChatDefaults() }
        val gateway = BackendChatGateway(
            clientProvider = { client },
            baseUrl = "http://example.test",
            fallback = ScriptedCompanionChatGateway(ids = { "local" }, clock = { 2L }),
            installId = { "install-0001" },
        )
        val transcript = listOf(
            ChatMessage("u0", "user", "hôm qua mình chạy bộ", 1L),
            ChatMessage("a0", "assistant", "Giỏi quá", 2L),
            ChatMessage("u1", "user", "chào Asa", 3L),
        )
        gateway.reply(transcript, context.copy(memory = emptyList()))
        assertTrue(body.contains("\"history\":[{\"role\":\"user\",\"content\":\"hôm qua mình chạy bộ\"},{\"role\":\"assistant\",\"content\":\"Giỏi quá\"}]"), body)
        assertTrue(body.contains("\"memory\":[]"), body)
    }

    @Test
    fun providerFailure_usesScriptedFallback() = runTest {
        var calls = 0
        val client = HttpClient(
            MockEngine {
                calls += 1
                respond(
                    content = """{"error":"provider_failed"}""",
                    status = HttpStatusCode.BadGateway,
                    headers = headersOf("Content-Type", "application/json"),
                )
            },
        ) { installChatDefaults() }
        val gateway = BackendChatGateway(
            clientProvider = { client },
            baseUrl = "http://example.test/",
            fallback = ScriptedCompanionChatGateway(ids = { "local-1" }, clock = { 3L }),
            installId = { "install-0001" },
        )
        val result = gateway.reply(messages, context) as ChatResult.OfflineFallback
        assertEquals(1, calls)
        assertEquals("local-1", result.message.id)
        assertTrue(result.message.content.contains("12 xu"))
        assertTrue(result.message.content.lowercase().contains("ngoại tuyến"))
        val skipped = BackendChatGateway(
            clientProvider = { error("client should stay closed") },
            baseUrl = "",
            fallback = ScriptedCompanionChatGateway(ids = { "local-2" }, clock = { 4L }),
            installId = { "install-0001" },
        )
        val offline = skipped.reply(messages, context) as ChatResult.OfflineFallback
        assertEquals("local-2", offline.message.id)
    }
}
