package io.github.tavantuan24.asalife.server

import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json

class ScheduleInterpretTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun sampleSentence_usesClockTimeAndSplitsLunch_evenWhenTheModelGuessesDurations() = testApplication {
        val provider = RecordingScheduleProvider(
            """{"events":[{"title":"Work","category":"WORK","weekdays":["MONDAY"],"start":"08:30","end":"14:30"},{"title":"Lunch","category":"MEAL","weekdays":["MONDAY"],"start":"12:45","end":"14:45"}]}""",
        )
        val database = tempDatabase()
        application { installChat(chatHandler(database, provider), providerConfigured = true, schedule = scheduleHandler(database, provider)) }
        val response = client.post("/v1/schedule/interpret") {
            contentType(ContentType.Application.Json)
            setBody("""{"installId":"install-0001","text":"work Mon-Fri 8:30 to 6h, lunch 12:45 to 2h"}""")
        }
        assertEquals(HttpStatusCode.OK, response.status)
        val body = response.bodyAsText()
        val parsed = json.decodeFromString<ScheduleInterpretResponse>(body)
        assertEquals(listOf("08:30", "12:45", "14:00"), parsed.events.map { it.start })
        assertEquals(listOf("12:45", "14:00", "18:00"), parsed.events.map { it.end })
        assertEquals(listOf("WORK", "MEAL", "WORK"), parsed.events.map { it.category })
        assertFalse(body.contains("14:30"))
        assertFalse(body.contains("14:45"))
        assertTrue(provider.prompts.single().none { it.content.contains("Asa") })
        assertTrue(database.recent("install-0001", 20).isEmpty())
    }

    @Test
    fun malformedModelJson_withoutAConfidentPhrase_doesNotSucceed() = testApplication {
        val provider = RecordingScheduleProvider("{not json")
        val database = tempDatabase()
        application { installChat(chatHandler(database, provider), providerConfigured = true, schedule = scheduleHandler(database, provider)) }
        val response = client.post("/v1/schedule/interpret") {
            contentType(ContentType.Application.Json)
            setBody("""{"installId":"install-0001","text":"maybe sometime"}""")
        }
        assertEquals(HttpStatusCode.UnprocessableEntity, response.status)
        assertTrue(database.recent("install-0001", 20).isEmpty())
    }

    private fun scheduleHandler(database: ChatDatabase, provider: LlmProvider) =
        ScheduleHandler(RateLimiter(database, 10, 10), provider, testConfig())

    private fun chatHandler(database: ChatDatabase, provider: LlmProvider) =
        ChatHandler(database, RateLimiter(database, 10, 10), provider, testConfig())

    private fun testConfig() = ServerConfig(
        providerBaseUrl = "https://example.invalid/v1",
        providerModel = "test-model",
        providerApiKey = "test-key",
        databasePath = "unused",
        port = 8080,
        bindHost = "127.0.0.1",
        installLimitPerDay = 10,
        ipLimitPerDay = 10,
        maxMessageChars = 2000,
        maxContextMessages = 24,
        maxStoredMessages = 200,
    )

    private fun tempDatabase(): ChatDatabase {
        val file = Files.createTempFile("asalife-schedule", ".db").toFile()
        file.deleteOnExit()
        return ChatDatabase(file.absolutePath)
    }
}

private class RecordingScheduleProvider(private val reply: String) : LlmProvider {
    val prompts = mutableListOf<List<LlmTurn>>()

    override suspend fun complete(messages: List<LlmTurn>): String {
        prompts += messages
        return reply
    }
}
