package io.github.tavantuan24.asalife.asahome.engine

import android.os.Bundle
import android.os.Message

/** Messenger framing between the ":asahome" engine process and the main process. */
internal object BridgeIpc {
    const val MSG_ENVELOPE = 1
    const val MSG_REGISTER = 2
    const val KEY_JSON = "json"

    fun envelope(json: String): Message = Message.obtain(null, MSG_ENVELOPE).apply {
        data = Bundle().apply { putString(KEY_JSON, json) }
    }

    fun jsonOf(msg: Message): String? = msg.data?.getString(KEY_JSON)
}
