package io.github.tavantuan24.asalife.asahome.engine

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * One bridge message, protocol v1. See docs/asahome/ASAHOME_API_CONTRACT.md.
 * The wire form is a single JSON object: {"v":1,"id":"...","type":"...","replyTo":"...","payload":{...}}.
 */
data class BridgeEnvelope(
    val id: String,
    val type: String,
    val payload: JsonObject = JsonObject(emptyMap()),
    val replyTo: String? = null,
    val v: Int = PROTOCOL_VERSION,
) {
    fun encode(): String = buildJsonObject {
        put("v", JsonPrimitive(v))
        put("id", JsonPrimitive(id))
        put("type", JsonPrimitive(type))
        if (replyTo != null) put("replyTo", JsonPrimitive(replyTo))
        put("payload", payload)
    }.toString()

    companion object {
        const val PROTOCOL_VERSION = 1
        const val MAX_WIRE_CHARS = 256 * 1024

        private val json = Json { ignoreUnknownKeys = true }

        fun decode(text: String): DecodeResult {
            if (text.length > MAX_WIRE_CHARS) return DecodeResult.Rejected("too_large")
            val element: JsonElement = try {
                json.parseToJsonElement(text)
            } catch (_: Exception) {
                return DecodeResult.Rejected("not_an_object")
            }
            val obj = element as? JsonObject ?: return DecodeResult.Rejected("not_an_object")
            val version = (obj["v"] as? JsonPrimitive)?.intOrNull
            if (version != PROTOCOL_VERSION) return DecodeResult.Rejected("unsupported_version")
            val id = (obj["id"] as? JsonPrimitive)?.takeIf { it.isString }?.content
            val type = (obj["type"] as? JsonPrimitive)?.takeIf { it.isString }?.content
            if (id.isNullOrBlank() || type.isNullOrBlank()) return DecodeResult.Rejected("missing_fields")
            val payload = when (val raw = obj["payload"]) {
                null -> JsonObject(emptyMap())
                is JsonObject -> raw
                else -> return DecodeResult.Rejected("payload_not_object")
            }
            val replyTo = (obj["replyTo"] as? JsonPrimitive)?.takeIf { it.isString }?.jsonPrimitive?.content
            return DecodeResult.Ok(BridgeEnvelope(id, type, payload, replyTo, version))
        }
    }
}

sealed interface DecodeResult {
    data class Ok(val envelope: BridgeEnvelope) : DecodeResult
    data class Rejected(val code: String) : DecodeResult
}
