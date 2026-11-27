package io.github.tavantuan24.asalife.asahome.engine

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Review r4: runtime permissions the room needs before the host can act. The engine activity is the
 * only foreground activity while the room is open, so it asks, then forwards the held message.
 *  - invites turned on, Android 13+: POST_NOTIFICATIONS
 *  - "Lưu vào máy", Android 8-9: WRITE_EXTERNAL_STORAGE (MediaStore needs nothing on 10+)
 */
internal object EnginePermissions {
    const val POST_NOTIFICATIONS = "android.permission.POST_NOTIFICATIONS"
    const val WRITE_EXTERNAL_STORAGE = "android.permission.WRITE_EXTERNAL_STORAGE"
    const val REQUEST = 8_310

    fun needed(json: String, sdk: Int): String? {
        if ("event.ui" !in json) return null
        val o = runCatching { Json.parseToJsonElement(json).jsonObject }.getOrNull() ?: return null
        if (o["type"]?.jsonPrimitive?.contentOrNull != "event.ui") return null
        val p = o["payload"] as? JsonObject ?: return null
        return when (p["action"]?.jsonPrimitive?.contentOrNull) {
            "INVITES_SET" -> POST_NOTIFICATIONS.takeIf { sdk >= 33 && p["on"]?.jsonPrimitive?.booleanOrNull == true }
            "PHOTO_SAVE" -> WRITE_EXTERNAL_STORAGE.takeIf { sdk in 26..28 }
            else -> null
        }
    }
}

/**
 * Round E: messages behind a permission prompt. While a prompt is open every later engine message
 * waits behind the held one (order kept). After the answer the held message goes on (granted or
 * not, the host decides); a second gated message in the queue gets its own prompt.
 */
internal class PermissionGate(
    private val needed: (String) -> String?,
    private val granted: (String) -> Boolean,
    private val ask: (String) -> Boolean,
    private val send: (String) -> Unit,
    /** Round F: at most this many messages wait behind a prompt (a stuck prompt cannot grow memory). */
    private val maxHeld: Int = MAX_HELD,
    /**
     * Round K TECH 2: the gate was full and dropped a message: the activity posts host.reconnected
     * (reason "gate") so the engine resyncs. Called once per overflow (again after the gate had
     * room in between), with the drops so far.
     */
    private val onOverflow: (dropped: Int) -> Unit = {},
) {
    companion object {
        const val MAX_HELD = 64
    }

    private class Held(val json: String, var asked: Boolean)
    private val held = ArrayDeque<Held>()
    var asking: String? = null
        private set
    var prompts = 0
        private set

    val waiting: Int get() = held.size

    /** Round F: messages dropped because [maxHeld] were already waiting (the host resyncs). */
    var dropped = 0
        private set
    private var overflowing = false

    /**
     * Round L tech P2 1: the engine's answer to an overflow is a request.resync, and it used to drop
     * into the same full gate. A resync bypasses the cap (at most one waits at a time: a second one
     * asks for the same snapshot) so it reaches the host once the prompt is answered.
     */
    var resyncBypassed = 0
        private set

    fun deliver(json: String) {
        if (held.size >= maxHeld && isResync(json)) {
            if (held.none { isResync(it.json) }) {
                resyncBypassed++
                held.addLast(Held(json, false))
                if (asking == null) drain()
            }
            return
        }
        if (held.size >= maxHeld) {
            dropped++
            if (!overflowing) {
                overflowing = true
                runCatching { onOverflow(dropped) }
            }
            return
        }
        overflowing = false
        held.addLast(Held(json, false))
        if (asking == null) drain()
    }

    private fun isResync(json: String): Boolean = "request.resync" in json &&
        runCatching { Json.parseToJsonElement(json).jsonObject["type"]?.jsonPrimitive?.contentOrNull == "request.resync" }.getOrDefault(false)

    /** The prompt was answered (either way). */
    fun onResult() {
        asking = null
        held.firstOrNull()?.asked = true
        drain()
    }

    private fun drain() {
        while (asking == null && held.isNotEmpty()) {
            val h = held.first()
            val p = if (h.asked) null else needed(h.json)
            if (p != null && !granted(p)) {
                asking = p
                prompts++
                if (runCatching { ask(p) }.getOrDefault(false)) return
                asking = null       // could not ask: let it through, the host decides
            }
            held.removeFirst()
            send(h.json)
        }
    }
}
