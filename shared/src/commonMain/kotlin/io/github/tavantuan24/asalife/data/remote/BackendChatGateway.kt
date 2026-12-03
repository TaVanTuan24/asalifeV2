package io.github.tavantuan24.asalife.data.remote

import io.github.tavantuan24.asalife.platform.ChatMessage
import io.github.tavantuan24.asalife.platform.ChatResult
import io.github.tavantuan24.asalife.platform.CompanionChatGateway
import io.github.tavantuan24.asalife.platform.CompanionContext
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlin.coroutines.cancellation.CancellationException

class BackendChatGateway(
    private val clientProvider: () -> HttpClient,
    private val baseUrl: String,
    private val fallback: CompanionChatGateway,
    private val installId: suspend () -> String,
) : CompanionChatGateway {
    private val root: String = baseUrl.trim().trimEnd('/')

    override suspend fun reply(messages: List<ChatMessage>, context: CompanionContext): ChatResult {
        val user = messages.lastOrNull { it.role == "user" }?.content?.trim().orEmpty()
        if (user.isEmpty() || root.isEmpty()) return offline(messages, context)
        return try {
            val id = installId()
            val response = clientProvider().post("$root/v1/chat") {
                contentType(ContentType.Application.Json)
                setBody(context.toChatRequest(id, user, messages))
            }
            if (response.status.value !in 200..299) return offline(messages, context)
            val message = response.body<ChatReplyDto>().toChatMessageOrNull(context.alarms.orEmpty(), context.schedule.orEmpty(), context.memory.orEmpty()) ?: return offline(messages, context)
            ChatResult.Success(message)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            offline(messages, context)
        }
    }

    /** Folds old turns into the kept summary; null on any failure, so the cursor stays put. */
    suspend fun summarize(request: SummarizeRequestDto): SummarizeReplyDto? {
        if (root.isEmpty()) return null
        return try {
            val response = clientProvider().post("$root/v1/chat/summarize") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }
            if (response.status.value !in 200..299) null else response.body<SummarizeReplyDto>()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }

    /** Sends a reply the user reported (Play AI-content policy); true once the server saved it. */
    suspend fun report(content: String): Boolean {
        if (root.isEmpty() || content.isBlank()) return false
        return try {
            val response = clientProvider().post("$root/v1/chat/report") {
                contentType(ContentType.Application.Json)
                setBody(ReportRequestDto(installId(), content))
            }
            response.status.value in 200..299
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
    }

    suspend fun deleteHistory(id: String): Boolean {
        if (root.isEmpty() || id.isBlank()) return false
        return try {
            val response = clientProvider().delete("$root/v1/chat/history") {
                contentType(ContentType.Application.Json)
                setBody(DeleteHistoryRequestDto(id))
            }
            response.status.value in 200..299
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
    }

    private suspend fun offline(messages: List<ChatMessage>, context: CompanionContext): ChatResult {
        return when (val result = fallback.reply(messages, context)) {
            is ChatResult.Success -> ChatResult.OfflineFallback(result.message)
            is ChatResult.OfflineFallback -> result
            is ChatResult.Failure -> result
            is ChatResult.Unsupported -> result
        }
    }
}
