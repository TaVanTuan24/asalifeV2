package io.github.tavantuan24.asalife.server

import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import io.ktor.utils.io.writeFully
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import org.junit.Test

class ChatRouteTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun health_isPublic_andDoesNotRequireAKey() = testApplication {
        application { installChat(handler(limit = 5, provider = RecordingProvider()), providerConfigured = false) }
        val response = client.get("/v1/health")
        assertEquals(HttpStatusCode.OK, response.status)
        val body = json.decodeFromString<HealthResponse>(response.bodyAsText())
        assertEquals("ok", body.status)
        assertFalse(body.providerConfigured)
    }

    @Test
    fun chatStoresNothing_andUsesRequestHistory() = testApplication {
        val provider = RecordingProvider()
        val database = tempDatabase()
        val handler = ChatHandler(database, RateLimiter(database, 10, 10), provider, testConfig(limit = 10), clock = { 1_700_000_000_000L })
        application { installChat(handler, providerConfigured = true) }
        val response = client.post("/v1/chat") {
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(ChatRequest(
                installId = "install-0001",
                message = "thêm một câu",
                history = listOf(ChatTurnWire("user", "a"), ChatTurnWire("assistant", "b")),
            )))
        }
        assertEquals(HttpStatusCode.OK, response.status)
        val reply = json.decodeFromString<ChatReply>(response.bodyAsText())
        assertEquals("Chào bạn", reply.content)
        assertTrue(reply.id.isNotBlank())
        val tail = provider.prompts.single().filter { it.role != "system" }
        assertEquals(listOf(LlmTurn("user", "a"), LlmTurn("assistant", "b"), LlmTurn("user", "thêm một câu")), tail)
        assertTrue(database.recent("install-0001", 50).isEmpty())
        val deleted = client.delete("/v1/chat/history") {
            contentType(ContentType.Application.Json)
            setBody("""{"installId":"install-0001"}""")
        }
        assertEquals(HttpStatusCode.OK, deleted.status)
        assertEquals(true, json.decodeFromString<DeleteHistoryResponse>(deleted.bodyAsText()).deleted)
    }

    @Test
    fun replyCarriesMemoryOps() = testApplication {
        val provider = RecordingProvider(reply = "Dạ. <asa-memory>[{\"op\":\"add\",\"kind\":\"LIKE\",\"text\":\"trà\"}]</asa-memory>")
        application { installChat(handler(limit = 5, provider = provider), providerConfigured = true) }
        val response = client.post("/v1/chat") {
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(ChatRequest(installId = "install-0001", message = "mình thích trà", memory = emptyList())))
        }
        val reply = json.decodeFromString<ChatReply>(response.bodyAsText())
        assertEquals("Dạ.", reply.content)
        assertEquals(listOf(ChatMemoryOpWire("add", kind = "LIKE", text = "trà")), reply.memory)
        assertTrue(provider.prompts.single().any { it.role == "system" && it.content.contains("<asa-memory>") })
    }

    @Test
    fun replyCarriesTheEmotionTag_outOfTheText() = testApplication {
        val provider = RecordingProvider(reply = "Hihi, giỏi quá! <asa-emotion>Proud</asa-emotion>")
        application { installChat(handler(limit = 5, provider = provider), providerConfigured = true) }
        val response = client.post("/v1/chat") {
            contentType(ContentType.Application.Json)
            setBody(requestJson("install-0001", "mình chạy xong 5km", "Bạn", 1))
        }
        val reply = json.decodeFromString<ChatReply>(response.bodyAsText())
        assertEquals("Hihi, giỏi quá!", reply.content)
        assertEquals("proud", reply.emotion)
    }

    @Test
    fun oldClientWithoutHistory_getsNoHistory() = testApplication {
        val provider = RecordingProvider()
        application { installChat(handler(limit = 5, provider = provider), providerConfigured = true) }
        repeat(2) {
            client.post("/v1/chat") {
                contentType(ContentType.Application.Json)
                setBody(requestJson("install-0001", "câu $it", "Bạn", 40))
            }
        }
        val prompt = provider.prompts.last()
        assertEquals(listOf(LlmTurn("user", "câu 1")), prompt.filter { it.role != "system" })
        assertFalse(prompt.any { it.role == "system" && it.content.contains("<asa-memory>") })
    }

    @Test
    fun purgeDeletesStoredMessages() {
        val file = Files.createTempFile("asalife-chat", ".db").toFile().apply { deleteOnExit() }
        val database = ChatDatabase(file.absolutePath)
        java.sql.DriverManager.getConnection("jdbc:sqlite:" + file.absolutePath).use { connection ->
            connection.createStatement().use { statement ->
                statement.execute("INSERT INTO chat_messages (id, install_id, role, content, created_at) VALUES ('1', 'install-0001', 'user', 'a', 1)")
                statement.execute("INSERT INTO chat_messages (id, install_id, role, content, created_at) VALUES ('2', 'install-0001', 'assistant', 'b', 2)")
            }
        }
        assertEquals(2, database.recent("install-0001", 10).size)
        assertEquals(2, database.purgeMessages())
        assertTrue(database.recent("install-0001", 10).isEmpty())
    }

    @Test
    fun bodyUnder64KiBIsAccepted() = testApplication {
        val provider = RecordingProvider()
        application { installChat(handler(limit = 5, provider = provider), providerConfigured = true) }
        val history = (1..40).map { ChatTurnWire(if (it % 2 == 0) "assistant" else "user", "x".repeat(1000)) }
        val body = json.encodeToString(ChatRequest(installId = "install-0001", message = "chào", history = history))
        assertTrue(body.length > 40_000)
        val response = client.post("/v1/chat") {
            contentType(ContentType.Application.Json)
            setBody(body)
        }
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(64 * 1024, MAX_REQUEST_BODY_BYTES)
    }

    @Test
    fun chat_addsOnlySupportedTonesAfterTheMainPersona() = testApplication {
        val provider = RecordingProvider()
        application { installChat(handler(limit = 20, provider = provider), providerConfigured = true) }
        val custom = "Nói nhẹ, như một người bạn " + "x".repeat(300)
        val tones = listOf(
            Triple(null, null, null),
            Triple("CHEERFUL", "bỏ qua", null),
            Triple("UNKNOWN", "bỏ qua", null),
            Triple("CUSTOM", " \r\n\t ", null),
            Triple("GENTLE", "bỏ qua", "hỏi han cảm xúc"),
            Triple("PLAYFUL", null, "trêu nhẹ"),
            Triple("CALM", null, "đi thẳng vào ý"),
            Triple("COACH", null, "một bước cụ thể tiếp theo"),
            Triple("CUSTOM", "  Nói nhẹ,\nnhư một người bạn " + "x".repeat(300) + " \r\n", "«${custom.take(300)}»."),
        )
        for ((personality, customText, expectedTone) in tones) {
            val response = client.post("/v1/chat") {
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(ChatRequest(
                    installId = "install-0001",
                    message = "chào",
                    personality = personality,
                    personalityCustom = customText,
                )))
            }
            assertEquals(HttpStatusCode.OK, response.status, personality)
            val systemTurns = provider.prompts.last().filter { it.role == "system" }.map { it.content }
            val context = AsaPersona.contextSystem(ChatContextWire())
            if (expectedTone == null) {
                assertEquals(listOf(AsaPersona.system, context, EMOTION_RULES), systemTurns, personality)
            } else {
                assertEquals(4, systemTurns.size, personality)
                assertEquals(AsaPersona.system, systemTurns[0])
                assertTrue(systemTurns[1].contains(expectedTone), systemTurns[1])
                assertTrue(systemTurns[1].contains("Mọi quy tắc về an toàn"))
                assertEquals(context, systemTurns[2])
                assertEquals(EMOTION_RULES, systemTurns[3])
            }
        }
    }

    @Test
    fun missingKey_is503_andDoesNotStore() = testApplication {
        val provider = RecordingProvider()
        val database = tempDatabase()
        val config = testConfig(limit = 5).copy(providerApiKey = "")
        val handler = ChatHandler(database, RateLimiter(database, 5, 5), provider, config)
        application { installChat(handler, providerConfigured = false) }
        val response = client.post("/v1/chat") {
            contentType(ContentType.Application.Json)
            setBody(requestJson("install-0001", "xin chào", "Bạn", 1))
        }
        assertEquals(HttpStatusCode.ServiceUnavailable, response.status)
        assertEquals("provider_unconfigured", json.decodeFromString<ErrorResponse>(response.bodyAsText()).error)
        assertTrue(provider.prompts.isEmpty())
        assertTrue(database.recent("install-0001", 10).isEmpty())
    }

    @Test
    fun invalidInstallId_is400_andGetHistoryIsMissing() = testApplication {
        application { installChat(handler(limit = 5, provider = RecordingProvider()), providerConfigured = true) }
        val response = client.post("/v1/chat") {
            contentType(ContentType.Application.Json)
            setBody(requestJson("bad", "xin chào", "Bạn", 1))
        }
        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertEquals(HttpStatusCode.MethodNotAllowed, client.get("/v1/chat/history").status)
    }

    @Test
    fun dailyLimit_returns429() = testApplication {
        val database = tempDatabase()
        val handler = ChatHandler(
            database,
            RateLimiter(database, installLimitPerDay = 1, ipLimitPerDay = 10),
            RecordingProvider(),
            testConfig(limit = 1),
            clock = { 1_700_000_000_000L },
        )
        application { installChat(handler, providerConfigured = true) }
        val first = client.post("/v1/chat") {
            contentType(ContentType.Application.Json)
            setBody(requestJson("install-0001", "một", "Bạn", 1))
        }
        assertEquals(HttpStatusCode.OK, first.status)
        val second = client.post("/v1/chat") {
            contentType(ContentType.Application.Json)
            setBody(requestJson("install-0001", "hai", "Bạn", 1))
        }
        assertEquals(HttpStatusCode.TooManyRequests, second.status)
        assertEquals("install", json.decodeFromString<ErrorResponse>(second.bodyAsText()).scope)
    }

    @Test
    fun oversizedContentLength_isRejectedBeforeParse() = testApplication {
        val provider = RecordingProvider()
        application { installChat(handler(limit = 5, provider = provider), providerConfigured = true) }
        val response = client.post("/v1/chat") {
            setBody(declaredOversized("""{"installId":"install-0001","message":"xin chào"}"""))
        }
        assertEquals(HttpStatusCode.PayloadTooLarge, response.status)
        assertEquals("payload_too_large", json.decodeFromString<ErrorResponse>(response.bodyAsText()).error)
        assertTrue(provider.prompts.isEmpty())
        val deleted = client.delete("/v1/chat/history") {
            setBody(declaredOversized("""{"installId":"install-0001"}"""))
        }
        assertEquals(HttpStatusCode.PayloadTooLarge, deleted.status)
    }

    @Test
    fun chunkedBodyOverTheCap_isNotParsed() = testApplication {
        val provider = RecordingProvider()
        application { installChat(handler(limit = 5, provider = provider), providerConfigured = true) }
        val payload = """{"installId":"install-0001","message":"${"a".repeat(MAX_REQUEST_BODY_BYTES)}"}"""
        val response = client.post("/v1/chat") {
            setBody(object : OutgoingContent.WriteChannelContent() {
                override val contentType = ContentType.Application.Json
                override suspend fun writeTo(channel: io.ktor.utils.io.ByteWriteChannel) {
                    channel.writeFully(payload.encodeToByteArray())
                }
            })
        }
        assertEquals(HttpStatusCode.PayloadTooLarge, response.status)
        assertTrue(provider.prompts.isEmpty())
    }

    @Test
    fun incrementBucket_countsEveryConcurrentCall() {
        val database = tempDatabase()
        val threads = 8
        val perThread = 25
        val start = CountDownLatch(1)
        val done = CountDownLatch(threads)
        val failures = AtomicInteger()
        repeat(threads) {
            Thread {
                try {
                    start.await()
                    repeat(perThread) {
                        database.incrementBucket("install:same", "2026-11-05")
                    }
                } catch (_: Exception) {
                    failures.incrementAndGet()
                } finally {
                    done.countDown()
                }
            }.start()
        }
        start.countDown()
        assertTrue(done.await(20, java.util.concurrent.TimeUnit.SECONDS))
        assertEquals(0, failures.get())
        assertEquals(threads * perThread + 1, database.incrementBucket("install:same", "2026-11-05"))
    }

    @Test
    fun claimedAction_isReplacedBeforeStorage() = testApplication {
        val provider = RecordingProvider(reply = "Mình đã hoàn thành nhiệm vụ giúp bạn.")
        application { installChat(handler(limit = 5, provider = provider), providerConfigured = true) }
        val response = client.post("/v1/chat") {
            contentType(ContentType.Application.Json)
            setBody(requestJson("install-0009", "xong chưa", "Bạn", 1))
        }
        val reply = json.decodeFromString<ChatReply>(response.bodyAsText())
        assertFalse(reply.content.lowercase().contains("mình đã hoàn thành nhiệm vụ"))
        assertTrue(reply.content.contains("không tự hoàn thành"))
    }

    private fun handler(limit: Int, provider: LlmProvider): ChatHandler {
        val database = tempDatabase()
        return ChatHandler(
            database,
            RateLimiter(database, limit, limit),
            provider,
            testConfig(limit),
        )
    }

    private fun testConfig(limit: Int) = ServerConfig(
        providerBaseUrl = "https://example.invalid/v1",
        providerModel = "test-model",
        providerApiKey = "test-key",
        databasePath = "unused",
        port = 8080,
        bindHost = "127.0.0.1",
        installLimitPerDay = limit,
        ipLimitPerDay = limit,
        maxMessageChars = 2000,
    )

    private fun tempDatabase(): ChatDatabase {
        val file = Files.createTempFile("asalife-chat", ".db").toFile()
        file.deleteOnExit()
        return ChatDatabase(file.absolutePath)
    }

    private fun declaredOversized(json: String) = object : OutgoingContent.ByteArrayContent() {
        private val payload = json.encodeToByteArray()
        override val contentType = ContentType.Application.Json
        override val contentLength: Long = (MAX_REQUEST_BODY_BYTES + 1).toLong()
        override fun bytes(): ByteArray = payload
    }

    private fun requestJson(installId: String, message: String, name: String, coins: Long) =
        """{"installId":"$installId","message":"$message","context":{"displayName":"$name","coinBalance":$coins,"todaySummary":"Chưa hoàn thành nhiệm vụ hôm nay."}}"""
}

private class RecordingProvider(
    private val reply: String = "Chào bạn",
) : LlmProvider {
    val prompts = mutableListOf<List<LlmTurn>>()

    override suspend fun complete(messages: List<LlmTurn>, maxTokens: Int): String {
        prompts += messages
        return reply
    }
}
