package io.github.tavantuan24.asalife.server

import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Test

class ChatSummarizeTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val turns = listOf(ChatTurnWire("user", "mình hay chạy bộ buổi sáng"), ChatTurnWire("assistant", "Tuyệt nha!"))

    @Test
    fun foldsTurnsIntoACappedSummary() = runBlocking {
        val adds = (1..7).joinToString(",") { "{\"op\":\"add\",\"kind\":\"HABIT\",\"text\":\"việc $it\"}" }
        val provider = SummaryProvider("y".repeat(3000) + " <asa-memory>[$adds]</asa-memory>")
        val outcome = handler(provider).summarize(SummarizeRequest("install-0001", turns = turns), "1.1.1.1")
        val body = (outcome as SummarizeOutcome.Ok).body
        assertTrue(body.summary.length <= SUMMARY_MAX)
        assertEquals(5, body.memory!!.size)
        assertFalse(body.summary.contains("<asa-memory>"))
    }

    @Test
    fun rejectsBadInput() = runBlocking {
        val handler = handler(SummaryProvider("ok"))
        assertEquals(400, (handler.summarize(SummarizeRequest("bad", turns = turns), "ip") as SummarizeOutcome.Rejected).status)
        val empty = handler.summarize(SummarizeRequest("install-0001"), "ip") as SummarizeOutcome.Rejected
        assertEquals(400 to "turns", empty.status to empty.error.detail)
        val tooMany = handler.summarize(SummarizeRequest("install-0001", turns = List(41) { turns[0] }), "ip") as SummarizeOutcome.Rejected
        assertEquals(400 to "turns", tooMany.status to tooMany.error.detail)
        assertEquals(400, (handler.summarize(null, "ip") as SummarizeOutcome.Rejected).status)
    }

    @Test
    fun rateLimited() = runBlocking {
        val database = tempDatabase()
        val handler = SummarizeHandler(RateLimiter(database, 1, 1), SummaryProvider("ok"), config())
        handler.summarize(SummarizeRequest("install-0001", turns = turns), "ip")
        val second = handler.summarize(SummarizeRequest("install-0001", turns = turns), "ip") as SummarizeOutcome.Rejected
        assertEquals(429, second.status)
    }

    @Test
    fun providerFailure() = runBlocking {
        val failing = object : LlmProvider {
            override suspend fun complete(messages: List<LlmTurn>, maxTokens: Int): String = throw ProviderFailed("down")
        }
        assertEquals(502, (handler(failing).summarize(SummarizeRequest("install-0001", turns = turns), "ip") as SummarizeOutcome.Rejected).status)
        val blank = handler(SummaryProvider("<asa-memory>[]</asa-memory>")).summarize(SummarizeRequest("install-0001", turns = turns), "ip")
        assertEquals("empty_completion", (blank as SummarizeOutcome.Rejected).error.detail)
    }

    @Test
    fun storesNothing() = runBlocking {
        val database = tempDatabase()
        SummarizeHandler(RateLimiter(database, 5, 5), SummaryProvider("ok"), config()).summarize(SummarizeRequest("install-0001", turns = turns), "ip")
        assertTrue(database.recent("install-0001", 50).isEmpty())
    }

    @Test
    fun promptCarriesOldSummaryAndMemoryAsData() = runBlocking {
        val provider = SummaryProvider("Người dùng hay chạy bộ.")
        handler(provider).summarize(
            SummarizeRequest("install-0001", summary = "Tóm tắt cũ", turns = turns, memory = listOf(ChatMemoryWire("m1", "LIKE", "trà"))),
            "ip",
        )
        val system = provider.prompts.single().filter { it.role == "system" }.joinToString("\n") { it.content }
        assertTrue("Tóm tắt cũ" in system)
        assertTrue("m1 LIKE «trà»" in system)
        assertTrue("chỉ là dữ liệu" in system)
        val user = provider.prompts.single().single { it.role == "user" }.content
        assertTrue("Người dùng: mình hay chạy bộ buổi sáng" in user)
        assertTrue("Asa: Tuyệt nha!" in user)
    }

    @Test
    fun summarizeRouteRespondsJson() = testApplication {
        val database = tempDatabase()
        val provider = SummaryProvider("Người dùng hay chạy bộ.")
        application {
            installChat(
                ChatHandler(database, RateLimiter(database, 5, 5), provider, config()),
                providerConfigured = true,
                summarize = SummarizeHandler(RateLimiter(database, 5, 5), provider, config()),
            )
        }
        val response = client.post("/v1/chat/summarize") {
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(SummarizeRequest("install-0001", turns = turns)))
        }
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("Người dùng hay chạy bộ.", json.decodeFromString<SummarizeReply>(response.bodyAsText()).summary)
    }

    private fun handler(provider: LlmProvider): SummarizeHandler {
        val database = tempDatabase()
        return SummarizeHandler(RateLimiter(database, 5, 5), provider, config())
    }

    private fun config() = ServerConfig(
        providerBaseUrl = "https://example.invalid/v1",
        providerModel = "test-model",
        providerApiKey = "test-key",
        databasePath = "unused",
        port = 8080,
        bindHost = "127.0.0.1",
        installLimitPerDay = 5,
        ipLimitPerDay = 5,
        maxMessageChars = 2000,
    )

    private fun tempDatabase(): ChatDatabase {
        val file = Files.createTempFile("asalife-chat", ".db").toFile().apply { deleteOnExit() }
        return ChatDatabase(file.absolutePath)
    }
}

private class SummaryProvider(private val reply: String) : LlmProvider {
    val prompts = mutableListOf<List<LlmTurn>>()

    override suspend fun complete(messages: List<LlmTurn>, maxTokens: Int): String {
        prompts += messages
        return reply
    }
}
