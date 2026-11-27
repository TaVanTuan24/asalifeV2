package io.github.tavantuan24.asalife.asahome.engine

/**
 * Main-process handler for engine messages. Kotlin is authoritative: the handler
 * validates every request and is the only code allowed to touch the wallet or Room.
 * Returns the envelopes to send back to the engine.
 */
fun interface AsaHomeHostHandler {
    suspend fun onEngineMessage(envelope: BridgeEnvelope): List<BridgeEnvelope>

    /** Round G TECH 4: a reply that was not SENT (dead engine or retries spent). Default: ignore. */
    fun onUndelivered(envelope: BridgeEnvelope) {}
}
