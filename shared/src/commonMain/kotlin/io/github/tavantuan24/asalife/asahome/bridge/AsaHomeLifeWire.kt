package io.github.tavantuan24.asalife.asahome.bridge

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * Round F TECH 3: life on the wire. `life.update` carries a revisioned top-level delta
 * ({rev, base, delta, removed}); the engine applies it only on top of [base] (its current rev), and
 * asks for a resync otherwise. [apply] is the same merge in Kotlin (tests, tools).
 */
object AsaHomeLifeWire {
    /** Top-level keys of [new] that differ from [old] (with their new values), and the removed keys. */
    fun diff(old: JsonObject, new: JsonObject): Pair<JsonObject, List<String>> {
        val delta = new.filter { (k, v) -> old[k] != v }
        val removed = old.keys.filter { it !in new }.sorted()
        return JsonObject(delta) to removed
    }

    /** Applies a life.update payload to [base] at revision [rev]; null when it does not fit (resync). */
    fun apply(base: JsonObject?, rev: Long, payload: JsonObject): Pair<JsonObject, Long>? {
        payload["life"]?.let { l -> return (l as JsonObject) to (payload["lifeRev"]?.jsonPrimitive?.longOrNull ?: rev + 1) }
        val d = payload["delta"] as? JsonObject ?: return null
        if (base == null || payload["base"]?.jsonPrimitive?.longOrNull != rev) return null
        val removed = (payload["removed"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
        val merged = (base - removed.toSet()) + d
        return JsonObject(merged) to (payload["rev"]?.jsonPrimitive?.longOrNull ?: return null)
    }

    /** Approximate envelope size in chars (payload JSON + the envelope fields). */
    fun wireChars(m: HostMessage): Int = m.payload.toString().length + m.type.length + (m.replyTo?.length ?: 0) + 64

    /** Review round J T4: list length kept per array when a life is trimmed to fit the wire cap. */
    const val TRIM_LIST = 24
    /** Review round J T4: longest string kept in a trimmed life. */
    const val TRIM_TEXT = 400

    /**
     * Review round J T4: a life summarised to fit the wire cap: every list (treats, souvenirs, history,
     * album, memories...) keeps its last [TRIM_LIST] items at any depth (with `<key>Trimmed` = dropped
     * count next to it) and long strings are cut to [TRIM_TEXT]. Deterministic; `trimmed` = true.
     */
    fun trim(life: JsonObject, keep: Int = TRIM_LIST): JsonObject =
        JsonObject((trimObj(life, keep) as JsonObject) + ("trimmed" to JsonPrimitive(true)))

    private fun trimObj(e: JsonElement, keep: Int): JsonElement = when (e) {
        is JsonObject -> {
            val out = LinkedHashMap<String, JsonElement>()
            for ((k, v) in e) {
                if (v is JsonArray && v.size > keep) {
                    out[k] = JsonArray(v.takeLast(keep).map { trimObj(it, keep) })
                    out["${k}Trimmed"] = JsonPrimitive(v.size - keep)
                } else out[k] = trimObj(v, keep)
            }
            JsonObject(out)
        }
        is JsonArray -> JsonArray(e.takeLast(keep).map { trimObj(it, keep) })
        is JsonPrimitive -> if (e.isString && e.content.length > TRIM_TEXT) JsonPrimitive(e.content.take(TRIM_TEXT)) else e
        else -> e
    }

    @Suppress("unused")
    private fun JsonElement.str(): String? = (this as? JsonPrimitive)?.contentOrNull
}
