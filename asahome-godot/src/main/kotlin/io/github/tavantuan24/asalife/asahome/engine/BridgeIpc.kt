package io.github.tavantuan24.asalife.asahome.engine

import android.os.Bundle
import android.os.Message

/**
 * Messenger framing between the ":asahome" engine process and the main process.
 *
 * Round E: one binder transaction carries at most [MAX_TXN_CHARS] chars of JSON (64 KB as UTF-16).
 * A bigger envelope (a full scene.load) is cut into [MSG_CHUNK] parts that [Reassembler] joins
 * on the other side, so no single transaction comes near the 1 MB shared binder buffer.
 */
internal object BridgeIpc {
    const val MSG_ENVELOPE = 1
    const val MSG_REGISTER = 2
    const val MSG_CHUNK = 3
    const val KEY_JSON = "json"
    const val KEY_ID = "cid"
    const val KEY_INDEX = "ci"
    const val KEY_COUNT = "cn"

    /** 64 KB per transaction: Strings travel as UTF-16, 2 bytes per char. */
    const val MAX_TXN_BYTES = 64 * 1024
    const val MAX_TXN_CHARS = MAX_TXN_BYTES / 2

    fun envelope(json: String, replyTo: android.os.Messenger? = null): Message = Message.obtain(null, MSG_ENVELOPE).apply {
        data = Bundle().apply { putString(KEY_JSON, json) }
        this.replyTo = replyTo
    }

    fun jsonOf(msg: Message): String? = msg.data?.getString(KEY_JSON)

    private var chunkSeq = 0L

    /** The messages for [json]: one envelope when it fits, else ordered chunks (never a split surrogate pair). */
    fun messages(json: String, maxChars: Int = MAX_TXN_CHARS, replyTo: android.os.Messenger? = null): List<Message> {
        // Round F TECH 1: every engine message carries replyTo, so the host can (re)adopt it anytime.
        if (json.length <= maxChars) return listOf(envelope(json, replyTo))
        val parts = split(json, maxChars)
        val id = synchronized(this) { ++chunkSeq }
        return parts.mapIndexed { i, part ->
            Message.obtain(null, MSG_CHUNK).apply {
                this.replyTo = replyTo
                data = Bundle().apply {
                    putLong(KEY_ID, id)
                    putInt(KEY_INDEX, i)
                    putInt(KEY_COUNT, parts.size)
                    putString(KEY_JSON, part)
                }
            }
        }
    }

    fun split(json: String, maxChars: Int): List<String> {
        require(maxChars >= 2)
        val out = ArrayList<String>()
        var i = 0
        while (i < json.length) {
            var end = minOf(json.length, i + maxChars)
            if (end < json.length && Character.isHighSurrogate(json[end - 1])) end--
            out += json.substring(i, end)
            i = end
        }
        return out
    }

    /**
     * Joins [MSG_CHUNK] parts back into envelopes. Parts of one id arrive in order on one
     * Messenger; a part out of order, a new id before the old one finished, or more than
     * [maxChars] in total drops that envelope (counted) instead of delivering garbage.
     */
    class Reassembler(private val maxChars: Int = HostSend.MAX_ENVELOPE_BYTES) {
        private var id = -1L
        private var next = 0
        private var count = 0
        private val buf = StringBuilder()
        var dropped = 0
            private set
        var joined = 0
            private set

        /** Returns the whole JSON when [msg] completes an envelope (or is a plain envelope), else null. */
        fun accept(msg: Message): String? {
            if (msg.what == MSG_ENVELOPE) return jsonOf(msg)
            if (msg.what != MSG_CHUNK) return null
            val d = msg.data ?: return null
            val cid = d.getLong(KEY_ID, -1L)
            val ci = d.getInt(KEY_INDEX, -1)
            val cn = d.getInt(KEY_COUNT, 0)
            val part = d.getString(KEY_JSON) ?: return reset(true)
            if (ci == 0) {
                if (id != -1L) dropped++
                id = cid; next = 0; count = cn; buf.setLength(0)
            }
            if (cid != id || ci != next || cn != count || cn <= 0) return reset(true)
            buf.append(part)
            if (buf.length > maxChars) return reset(true)
            next++
            if (next < count) return null
            val out = buf.toString()
            joined++
            reset(false)
            return out
        }

        private fun reset(drop: Boolean): String? {
            if (drop && id != -1L) dropped++
            id = -1L; next = 0; count = 0; buf.setLength(0)
            return null
        }
    }
}
