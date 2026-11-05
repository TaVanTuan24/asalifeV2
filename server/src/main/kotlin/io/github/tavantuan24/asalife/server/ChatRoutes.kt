package io.github.tavantuan24.asalife.server

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json

fun Application.installChat(handler: ChatHandler, providerConfigured: Boolean) {
    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true; explicitNulls = false })
    }
    routing {
        get("/v1/health") {
            call.respond(HealthResponse(status = "ok", providerConfigured = providerConfigured))
        }
        post("/v1/chat") {
            val request = call.receiveOrNull<ChatRequest>()
            when (val outcome = handler.chat(request, call.clientIp())) {
                is ChatOutcome.Ok -> call.respond(outcome.reply)
                is ChatOutcome.Rejected -> call.respond(HttpStatusCode.fromValue(outcome.status), outcome.error)
            }
        }
        delete("/v1/chat/history") {
            val request = call.receiveOrNull<DeleteHistoryRequest>()
            when (val outcome = handler.delete(request, call.clientIp())) {
                DeleteOutcome.Deleted -> call.respond(DeleteHistoryResponse(deleted = true))
                is DeleteOutcome.Rejected -> call.respond(HttpStatusCode.fromValue(outcome.status), outcome.error)
            }
        }
    }
}

private suspend inline fun <reified T> ApplicationCall.receiveOrNull(): T? =
    try {
        receive<T>()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }

internal fun ApplicationCall.clientIp(): String =
    request.local.remoteHost.ifBlank { "unknown" }.take(80)
