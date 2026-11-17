package io.github.tavantuan24.asalife.data.remote

import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday
import io.github.tavantuan24.asalife.domain.schedule.SCHEDULE_PHRASE_MAX
import io.github.tavantuan24.asalife.domain.schedule.parseMinute
import io.github.tavantuan24.asalife.domain.schedule.splitWorkAroundMeals
import io.github.tavantuan24.asalife.domain.schedule.validateDraft
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

interface ScheduleInterpreter {
    suspend fun interpret(text: String): InterpretOutcome
}

sealed interface InterpretOutcome {
    data class Draft(val events: List<ScheduleInterval>, val note: String?) : InterpretOutcome

    data class Failed(val reason: String) : InterpretOutcome
}

class UnavailableScheduleInterpreter : ScheduleInterpreter {
    override suspend fun interpret(text: String): InterpretOutcome = InterpretOutcome.Failed("offline")
}

class HttpScheduleInterpreter(
    private val clientProvider: () -> HttpClient,
    private val baseUrl: String,
    private val installId: suspend () -> String,
) : ScheduleInterpreter {
    private val root = baseUrl.trim().trimEnd('/')
    private val json = Json { ignoreUnknownKeys = false; isLenient = false; explicitNulls = false }

    override suspend fun interpret(text: String): InterpretOutcome {
        val phrase = text.trim()
        if (phrase.isEmpty() || phrase.length > SCHEDULE_PHRASE_MAX || root.isEmpty()) return InterpretOutcome.Failed("request")
        return try {
            val response = clientProvider().post("$root/v1/schedule/interpret") {
                contentType(ContentType.Application.Json)
                setBody(InterpretRequest(installId = installId(), text = phrase))
            }
            val body = response.bodyAsText()
            if (body.length > MAX_INTERPRET_BODY) return InterpretOutcome.Failed("size")
            if (response.status.value !in 200..299) return InterpretOutcome.Failed("http_${response.status.value}")
            decodeDraft(body)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: HttpRequestTimeoutException) {
            InterpretOutcome.Failed("timeout")
        } catch (_: ConnectTimeoutException) {
            InterpretOutcome.Failed("timeout")
        } catch (_: SocketTimeoutException) {
            InterpretOutcome.Failed("timeout")
        } catch (_: Exception) {
            InterpretOutcome.Failed("offline")
        }
    }

    fun decodeDraft(body: String): InterpretOutcome {
        if (body.length > MAX_INTERPRET_BODY) return InterpretOutcome.Failed("size")
        val parsed = try {
            json.decodeFromString<InterpretResponse>(body)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return InterpretOutcome.Failed("json")
        }
        if (parsed.events.size > 32) return InterpretOutcome.Failed("size")
        val events = parsed.events.map { event ->
            val category = runCatching { ScheduleCategory.valueOf(event.category) }.getOrNull()
                ?: return InterpretOutcome.Failed("category")
            val start = parseMinute(event.start) ?: return InterpretOutcome.Failed("time")
            val end = parseMinute(event.end) ?: return InterpretOutcome.Failed("time")
            val days = event.weekdays.map { name ->
                runCatching { ScheduleWeekday.valueOf(name) }.getOrNull() ?: return InterpretOutcome.Failed("day")
            }.toSet()
            ScheduleInterval(
                title = event.title,
                category = category,
                weekdaysMask = ScheduleWeekday.maskOf(days),
                startMinute = start,
                endMinute = end,
                localDate = event.date,
                ambiguous = event.ambiguous,
            )
        }
        val split = splitWorkAroundMeals(events)
        validateDraft(split)?.let { return InterpretOutcome.Failed(it) }
        return InterpretOutcome.Draft(split, parsed.note)
    }
}

private const val MAX_INTERPRET_BODY = 16 * 1024

@Serializable
data class InterpretRequest(
    val installId: String,
    val text: String,
)

@Serializable
data class InterpretResponse(
    val events: List<InterpretEvent>,
    val note: String? = null,
)

@Serializable
data class InterpretEvent(
    val title: String,
    val category: String,
    val weekdays: List<String> = emptyList(),
    val date: String? = null,
    val start: String,
    val end: String,
    val ambiguous: Boolean = false,
)
