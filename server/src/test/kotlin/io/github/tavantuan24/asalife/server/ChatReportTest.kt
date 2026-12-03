package io.github.tavantuan24.asalife.server

import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import java.nio.file.Files
import kotlin.test.assertEquals
import org.junit.Test

class ChatReportTest {
    private val reportJson = """{"installId":"install-0001","content":"câu trả lời xấu","reason":"offensive"}"""

    @Test
    fun report_isSaved() = testApplication {
        val database = tempDatabase()
        application { installChat(chat(database), providerConfigured = true, reports = ReportHandler(database, RateLimiter(database, 10, 10))) }
        val response = client.post("/v1/chat/report") { contentType(ContentType.Application.Json); setBody(reportJson) }
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        assertEquals(1L, database.reportCount())
    }

    @Test
    fun report_rejectsEmptyContent() = testApplication {
        val database = tempDatabase()
        application { installChat(chat(database), providerConfigured = true, reports = ReportHandler(database, RateLimiter(database, 10, 10))) }
        val response = client.post("/v1/chat/report") {
            contentType(ContentType.Application.Json)
            setBody("""{"installId":"install-0001","content":"   "}""")
        }
        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertEquals(0L, database.reportCount())
    }

    @Test
    fun appKey_isRequiredExceptOnHealth() = testApplication {
        val database = tempDatabase()
        application {
            installChat(chat(database), providerConfigured = true, reports = ReportHandler(database, RateLimiter(database, 10, 10)), appKey = "k-123")
        }
        assertEquals(HttpStatusCode.OK, client.get("/v1/health").status)
        val missing = client.post("/v1/chat/report") { contentType(ContentType.Application.Json); setBody(reportJson) }
        assertEquals(HttpStatusCode.Unauthorized, missing.status)
        val wrong = client.post("/v1/chat/report") { header(APP_KEY_HEADER, "nope"); contentType(ContentType.Application.Json); setBody(reportJson) }
        assertEquals(HttpStatusCode.Unauthorized, wrong.status)
        val ok = client.post("/v1/chat/report") { header(APP_KEY_HEADER, "k-123"); contentType(ContentType.Application.Json); setBody(reportJson) }
        assertEquals(HttpStatusCode.OK, ok.status)
        assertEquals(1L, database.reportCount())
    }

    @Test
    fun trustProxy_limitsByForwardedIp() = testApplication {
        val database = tempDatabase()
        // ip limit 1: two different forwarded clients both pass, the same one twice is blocked.
        application { installChat(chat(database), providerConfigured = true, reports = ReportHandler(database, RateLimiter(database, 10, 1)), trustProxy = true) }
        suspend fun send(ip: String, install: String) = client.post("/v1/chat/report") {
            header("X-Forwarded-For", ip)
            contentType(ContentType.Application.Json)
            setBody("""{"installId":"$install","content":"x"}""")
        }.status
        assertEquals(HttpStatusCode.OK, send("203.0.113.1", "install-0001"))
        assertEquals(HttpStatusCode.OK, send("203.0.113.2", "install-0002"))
        assertEquals(HttpStatusCode.TooManyRequests, send("203.0.113.1", "install-0003"))
    }

    @Test
    fun forwardedIp_isIgnoredWithoutTrustProxy() = testApplication {
        val database = tempDatabase()
        application { installChat(chat(database), providerConfigured = true, reports = ReportHandler(database, RateLimiter(database, 10, 1))) }
        suspend fun send(ip: String, install: String) = client.post("/v1/chat/report") {
            header("X-Forwarded-For", ip)
            contentType(ContentType.Application.Json)
            setBody("""{"installId":"$install","content":"x"}""")
        }.status
        assertEquals(HttpStatusCode.OK, send("203.0.113.1", "install-0001"))
        assertEquals(HttpStatusCode.TooManyRequests, send("203.0.113.2", "install-0002"))
    }

    private fun chat(database: ChatDatabase) = ChatHandler(
        database,
        RateLimiter(database, 10, 10),
        object : LlmProvider {
            override suspend fun complete(messages: List<LlmTurn>, maxTokens: Int) = "Chào bạn"
        },
        ServerConfig.fromEnv(mapOf("PROVIDER_API_KEY" to "test-key")),
    )

    private fun tempDatabase(): ChatDatabase {
        val file = Files.createTempFile("asalife-report", ".db").toFile().apply { deleteOnExit() }
        return ChatDatabase(file.absolutePath)
    }
}
