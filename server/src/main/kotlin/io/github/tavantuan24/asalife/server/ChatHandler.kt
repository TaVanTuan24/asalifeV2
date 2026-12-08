package io.github.tavantuan24.asalife.server

import java.util.UUID
import kotlinx.coroutines.CancellationException

sealed interface ChatOutcome {
    data class Ok(val reply: ChatReply) : ChatOutcome

    data class Rejected(val status: Int, val error: ErrorResponse) : ChatOutcome
}

sealed interface DeleteOutcome {
    data object Deleted : DeleteOutcome

    data class Rejected(val status: Int, val error: ErrorResponse) : DeleteOutcome
}

class ChatHandler(
    private val database: ChatDatabase,
    private val limiter: RateLimiter,
    private val provider: LlmProvider,
    private val config: ServerConfig,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val ids: () -> String = { UUID.randomUUID().toString() },
) {
    suspend fun chat(request: ChatRequest?, ip: String): ChatOutcome {
        val parsed = request ?: return bad("body")
        if (!validInstallId(parsed.installId)) return bad("installId")
        val message = parsed.message.replace("\u0000", "").trim()
        if (message.isEmpty() || message.length > config.maxMessageChars) return bad("message")
        when (val decision = limiter.acquire(parsed.installId, ip)) {
            is RateDecision.Blocked -> return ChatOutcome.Rejected(
                429,
                ErrorResponse(error = "rate_limited", scope = decision.scope),
            )
            RateDecision.Allowed -> Unit
        }
        if (!config.providerConfigured) {
            return ChatOutcome.Rejected(503, ErrorResponse(error = "provider_unconfigured"))
        }
        val offersActions = parsed.alarms != null || parsed.schedule != null
        val memory = memoryPrompt(parsed.memory, parsed.summary)
        val turns = buildList {
            add(LlmTurn("system", AsaPersona.system))
            AsaPersona.toneSystem(parsed.personality, parsed.personalityCustom)?.let { add(LlmTurn("system", it)) }
            add(LlmTurn("system", AsaPersona.contextSystem(parsed.context)))
            memory?.let { add(LlmTurn("system", it)) }
            add(LlmTurn("system", EMOTION_RULES))
            if (offersActions) add(LlmTurn("system", actionPrompt(parsed.alarms, parsed.schedule)))
            addAll(historyTurns(parsed.history))
            add(LlmTurn("user", message))
        }
        val raw = try {
            provider.complete(turns, config.maxTokens)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: ProviderUnconfigured) {
            return ChatOutcome.Rejected(503, ErrorResponse(error = "provider_unconfigured"))
        } catch (error: ProviderFailed) {
            return ChatOutcome.Rejected(502, ErrorResponse(error = "provider_failed", detail = error.message))
        }
        // Nothing is stored: the phone keeps the transcript, memories and summary.
        val split = splitAction(raw.trim(), parsed.alarms, parsed.schedule)
        val remembered = splitMemory(split.text, parsed.memory)
        val felt = splitEmotion(remembered.text)
        val content = moderateAssistantReply(felt.text)
        if (content.isEmpty()) {
            return ChatOutcome.Rejected(502, ErrorResponse(error = "provider_failed", detail = "empty_completion"))
        }
        return ChatOutcome.Ok(
            ChatReply(
                id = ids(),
                role = "assistant",
                content = content,
                createdAtEpochMillis = clock(),
                action = split.action,
                memory = remembered.ops.ifEmpty { null },
                emotion = felt.emotion,
            ),
        )
    }

    fun delete(request: DeleteHistoryRequest?, ip: String): DeleteOutcome {
        val parsed = request ?: return DeleteOutcome.Rejected(400, ErrorResponse(error = "invalid_request", detail = "body"))
        if (!validInstallId(parsed.installId)) {
            return DeleteOutcome.Rejected(400, ErrorResponse(error = "invalid_request", detail = "installId"))
        }
        when (val decision = limiter.acquire(parsed.installId, ip)) {
            is RateDecision.Blocked -> return DeleteOutcome.Rejected(
                429,
                ErrorResponse(error = "rate_limited", scope = decision.scope),
            )
            RateDecision.Allowed -> Unit
        }
        database.deleteHistory(parsed.installId)
        return DeleteOutcome.Deleted
    }

    private fun bad(detail: String) = ChatOutcome.Rejected(
        400,
        ErrorResponse(error = "invalid_request", detail = detail),
    )
}
