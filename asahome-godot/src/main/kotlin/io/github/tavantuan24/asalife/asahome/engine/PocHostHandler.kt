package io.github.tavantuan24.asalife.asahome.engine

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlin.time.TimeSource

/**
 * Wave 0 handler: answers engine.ready with host.hello (read-only coin balance)
 * and a host.ping, then checks the engine.pong echo. Never writes app data.
 */
class PocHostHandler(
    private val coinBalance: suspend () -> Long?,
    private val onResult: (PocResult) -> Unit,
    private val newId: () -> String,
) : AsaHomeHostHandler {
    private var pendingNonce: String? = null
    private var pendingId: String? = null
    private var sentAt: TimeSource.Monotonic.ValueTimeMark? = null

    override suspend fun onEngineMessage(envelope: BridgeEnvelope): List<BridgeEnvelope> =
        when (envelope.type) {
            "engine.ready" -> {
                val nonce = newId()
                val ping = BridgeEnvelope(newId(), "host.ping", buildJsonObject { put("nonce", JsonPrimitive(nonce)) })
                pendingNonce = nonce
                pendingId = ping.id
                sentAt = TimeSource.Monotonic.markNow()
                val balance = coinBalance()
                val hello = BridgeEnvelope(
                    newId(),
                    "host.hello",
                    buildJsonObject {
                        put("protocol", JsonPrimitive(BridgeEnvelope.PROTOCOL_VERSION))
                        put("coins", if (balance == null) JsonPrimitive(-1) else JsonPrimitive(balance))
                        put("authoritative", JsonPrimitive("kotlin"))
                    },
                    replyTo = envelope.id,
                )
                listOf(hello, ping)
            }
            "engine.pong" -> {
                val nonce = (envelope.payload["nonce"] as? JsonPrimitive)?.contentOrNull
                val ok = envelope.replyTo == pendingId && nonce != null && nonce == pendingNonce
                val ms = sentAt?.elapsedNow()?.inWholeMilliseconds ?: -1
                onResult(if (ok) PocResult.RoundTripOk(ms) else PocResult.Mismatch(envelope.encode()))
                pendingNonce = null
                listOf(BridgeEnvelope(newId(), "host.ack", JsonObject(mapOf("ok" to JsonPrimitive(ok), "rttMs" to JsonPrimitive(ms))), envelope.id))
            }
            "engine.error" -> {
                onResult(PocResult.EngineError(envelope.payload.toString()))
                emptyList()
            }
            else -> emptyList()
        }
}

sealed interface PocResult {
    data class RoundTripOk(val millis: Long) : PocResult
    data class Mismatch(val raw: String) : PocResult
    data class EngineError(val detail: String) : PocResult
}
