package io.github.tavantuan24.asalife.server

import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.respond
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.utils.io.cancel
import io.ktor.utils.io.readBuffer
import kotlinx.coroutines.CancellationException
import kotlinx.io.readByteArray
import kotlinx.serialization.json.Json

internal const val MAX_REQUEST_BODY_BYTES = 64 * 1024

private val requestJson = Json { ignoreUnknownKeys = true; explicitNulls = false }

fun Application.installChat(
    handler: ChatHandler,
    providerConfigured: Boolean,
    schedule: ScheduleHandler? = null,
    summarize: SummarizeHandler? = null,
) {
    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true; explicitNulls = false })
    }
    routing {
        get("/v1/health") {
            call.respond(HealthResponse(status = "ok", providerConfigured = providerConfigured))
        }
        post("/v1/chat") {
            when (val body = call.readLimitedBody()) {
                LimitedBody.TooLarge -> call.respondTooLarge()
                is LimitedBody.Bytes -> {
                    val request = decodeBody<ChatRequest>(body.bytes)
                    when (val outcome = handler.chat(request, call.clientIp())) {
                        is ChatOutcome.Ok -> call.respond(outcome.reply)
                        is ChatOutcome.Rejected -> call.respond(HttpStatusCode.fromValue(outcome.status), outcome.error)
                    }
                }
            }
        }
        post("/v1/schedule/interpret") {
            val scheduleHandler = schedule
            if (scheduleHandler == null) {
                call.respond(HttpStatusCode.ServiceUnavailable, ErrorResponse(error = "provider_unconfigured"))
                return@post
            }
            when (val body = call.readLimitedBody()) {
                LimitedBody.TooLarge -> call.respondTooLarge()
                is LimitedBody.Bytes -> {
                    val request = decodeBody<ScheduleInterpretRequest>(body.bytes)
                    when (val outcome = scheduleHandler.interpret(request, call.clientIp())) {
                        is ScheduleOutcome.Ok -> call.respond(outcome.body)
                        is ScheduleOutcome.Rejected -> call.respond(HttpStatusCode.fromValue(outcome.status), outcome.error)
                    }
                }
            }
        }
        post("/v1/chat/summarize") {
            val summarizeHandler = summarize
            if (summarizeHandler == null) {
                call.respond(HttpStatusCode.ServiceUnavailable, ErrorResponse(error = "provider_unconfigured"))
                return@post
            }
            when (val body = call.readLimitedBody()) {
                LimitedBody.TooLarge -> call.respondTooLarge()
                is LimitedBody.Bytes -> {
                    val request = decodeBody<SummarizeRequest>(body.bytes)
                    when (val outcome = summarizeHandler.summarize(request, call.clientIp())) {
                        is SummarizeOutcome.Ok -> call.respond(outcome.body)
                        is SummarizeOutcome.Rejected -> call.respond(HttpStatusCode.fromValue(outcome.status), outcome.error)
                    }
                }
            }
        }
        delete("/v1/chat/history") {
            when (val body = call.readLimitedBody()) {
                LimitedBody.TooLarge -> call.respondTooLarge()
                is LimitedBody.Bytes -> {
                    val request = decodeBody<DeleteHistoryRequest>(body.bytes)
                    when (val outcome = handler.delete(request, call.clientIp())) {
                        DeleteOutcome.Deleted -> call.respond(DeleteHistoryResponse(deleted = true))
                        is DeleteOutcome.Rejected -> call.respond(
                            HttpStatusCode.fromValue(outcome.status),
                            outcome.error,
                        )
                    }
                }
            }
        }
    }
}

private sealed interface LimitedBody {
    class Bytes(val bytes: ByteArray) : LimitedBody

    data object TooLarge : LimitedBody
}

/**
 * Rejects a declared Content-Length above the cap before the body is read.
 * A missing or short Content-Length still stops after [MAX_REQUEST_BODY_BYTES]
 * bytes, and those bytes are not parsed.
 */
private suspend fun ApplicationCall.readLimitedBody(): LimitedBody {
    val declared = request.headers[HttpHeaders.ContentLength]?.toLongOrNull()
    if (declared != null && declared > MAX_REQUEST_BODY_BYTES) {
        return LimitedBody.TooLarge
    }
    val channel = receiveChannel()
    val bytes = channel.readBuffer(MAX_REQUEST_BODY_BYTES + 1L).use { source ->
        source.readByteArray()
    }
    if (bytes.size > MAX_REQUEST_BODY_BYTES) {
        channel.cancel(null)
        return LimitedBody.TooLarge
    }
    return LimitedBody.Bytes(bytes)
}

private suspend fun ApplicationCall.respondTooLarge() {
    respond(HttpStatusCode.PayloadTooLarge, ErrorResponse(error = "payload_too_large"))
}

private inline fun <reified T> decodeBody(bytes: ByteArray): T? {
    if (bytes.isEmpty()) return null
    return try {
        requestJson.decodeFromString<T>(bytes.decodeToString())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }
}

internal fun ApplicationCall.clientIp(): String =
    request.local.remoteHost.ifBlank { "unknown" }.take(80)
