package io.github.tavantuan24.asalife.server

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import org.slf4j.LoggerFactory

data class LlmTurn(
    val role: String,
    val content: String,
)

interface LlmProvider {
    suspend fun complete(messages: List<LlmTurn>, maxTokens: Int = ServerConfig.DEFAULT_MAX_TOKENS): String
}

class ProviderUnconfigured : Exception("provider_unconfigured")

class ProviderFailed(message: String) : Exception(message)

class OpenAiCompatibleClient(
    private val http: HttpClient,
    private val baseUrl: String,
    private val model: String,
    private val apiKey: String,
) : LlmProvider {
    private val log = LoggerFactory.getLogger(OpenAiCompatibleClient::class.java)

    override suspend fun complete(messages: List<LlmTurn>, maxTokens: Int): String {
        if (apiKey.isBlank()) throw ProviderUnconfigured()
        val root = baseUrl.trim().trimEnd('/')
        val response = try {
            http.post("$root/chat/completions") {
                header(HttpHeaders.Authorization, "Bearer $apiKey")
                contentType(ContentType.Application.Json)
                setBody(completionRequest(model, messages, maxTokens))
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            throw ProviderFailed(redact(error.message ?: "provider_io"))
        }
        if (!response.status.isSuccess()) {
            throw ProviderFailed("provider_" + response.status.value)
        }
        val body = try {
            response.body<CompletionResponse>()
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            throw ProviderFailed(redact(error.message ?: "provider_body"))
        }
        val text = completionText(body)
        if (body.choices.firstOrNull()?.finishReason == "length") {
            log.warn("provider finish_reason=length; the reply may have been cut off")
            if (text.isEmpty()) throw ProviderFailed("truncated")
        }
        if (text.isEmpty()) throw ProviderFailed("empty_completion")
        return text
    }

    private fun redact(message: String): String {
        val hidden = if (apiKey.isBlank()) message else message.replace(apiKey, "redacted")
        return hidden.take(180)
    }

    companion object {
        fun httpClient(): HttpClient = HttpClient(io.ktor.client.engine.cio.CIO) {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true })
            }
            install(HttpTimeout) {
                requestTimeoutMillis = ServerConfig.PROVIDER_TIMEOUT_MILLIS
                connectTimeoutMillis = 10_000
                socketTimeoutMillis = ServerConfig.PROVIDER_TIMEOUT_MILLIS
            }
            expectSuccess = false
        }
    }
}

private fun completionRequest(model: String, messages: List<LlmTurn>, maxTokens: Int): CompletionRequest =
    CompletionRequest(
        model = model,
        messages = messages.map { CompletionMessage(it.role, it.content) },
        stream = false,
        maxTokens = maxTokens,
    )

internal fun completionRequestJson(
    model: String,
    messages: List<LlmTurn>,
    maxTokens: Int = ServerConfig.DEFAULT_MAX_TOKENS,
): String =
    Json.encodeToString(completionRequest(model, messages, maxTokens))

@Serializable
private data class CompletionRequest(
    val model: String,
    val messages: List<CompletionMessage>,
    val stream: Boolean,
    @SerialName("max_tokens")
    val maxTokens: Int,
)

@Serializable
private data class CompletionMessage(
    val role: String,
    val content: String,
)

@Serializable
internal data class CompletionResponse(
    val choices: List<CompletionChoice> = emptyList(),
)

@Serializable
internal data class CompletionChoice(
    val message: CompletionResponseMessage? = null,
    val text: String? = null,
    @SerialName("finish_reason")
    val finishReason: String? = null,
)

@Serializable
internal data class CompletionResponseMessage(
    val role: String? = null,
    val content: String? = null,
    @SerialName("reasoning_content")
    val reasoningContent: String? = null,
    val reasoning: String? = null,
    val text: String? = null,
)

internal val providerResponseJson = Json { ignoreUnknownKeys = true }

/**
 * The answer is message.content (or the legacy text fields). reasoning_content is the model's draft
 * thinking, so it is used only when the model finished normally and some providers put the whole
 * answer there. On finish_reason=length it is half-done thinking and is never shown.
 */
internal fun completionText(response: CompletionResponse): String {
    val choice = response.choices.firstOrNull() ?: return ""
    val message = choice.message
    val candidates = buildList {
        add(message?.content)
        add(message?.text)
        add(choice.text)
        if (choice.finishReason != "length") {
            add(message?.reasoningContent)
            add(message?.reasoning)
        }
    }
    return candidates.map { it?.trim().orEmpty() }.firstOrNull { it.isNotEmpty() }.orEmpty()
}

internal fun decodeCompletionResponse(body: String): CompletionResponse =
    providerResponseJson.decodeFromString(CompletionResponse.serializer(), body)

internal fun completionTextFromProviderBody(body: String): String =
    completionText(decodeCompletionResponse(body))
