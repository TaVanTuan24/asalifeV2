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
        val history = database.recent(parsed.installId, config.maxContextMessages)
        val offersActions = parsed.alarms != null || parsed.schedule != null
        val turns = buildList {
            add(LlmTurn("system", AsaPersona.system))
            AsaPersona.toneSystem(parsed.personality, parsed.personalityCustom)?.let { add(LlmTurn("system", it)) }
            add(LlmTurn("system", AsaPersona.contextSystem(parsed.context)))
            if (offersActions) add(LlmTurn("system", actionPrompt(parsed.alarms, parsed.schedule)))
            history.forEach { add(LlmTurn(it.role, it.content)) }
            add(LlmTurn("user", message))
        }
        val raw = try {
            if (!offersActions) provider.complete(turns) else provider.complete(turns, ACTION_MAX_TOKENS)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: ProviderUnconfigured) {
            return ChatOutcome.Rejected(503, ErrorResponse(error = "provider_unconfigured"))
        } catch (error: ProviderFailed) {
            return ChatOutcome.Rejected(502, ErrorResponse(error = "provider_failed", detail = error.message))
        }
        // History keeps only the spoken text; the action goes back to the app once.
        val split = splitAction(raw.trim(), parsed.alarms, parsed.schedule)
        val content = moderateAssistantReply(split.text)
        if (content.isEmpty()) {
            return ChatOutcome.Rejected(502, ErrorResponse(error = "provider_failed", detail = "empty_completion"))
        }
        val now = clock()
        val userTurn = StoredTurn(ids(), "user", message, now)
        val assistantTurn = StoredTurn(ids(), "assistant", content, now + 1)
        database.append(parsed.installId, userTurn, config.maxStoredMessages)
        database.append(parsed.installId, assistantTurn, config.maxStoredMessages)
        return ChatOutcome.Ok(
            ChatReply(
                id = assistantTurn.id,
                role = "assistant",
                content = content,
                createdAtEpochMillis = assistantTurn.createdAtEpochMillis,
                action = split.action,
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
