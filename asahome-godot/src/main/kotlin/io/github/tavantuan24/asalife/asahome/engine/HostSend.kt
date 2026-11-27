package io.github.tavantuan24.asalife.asahome.engine

import android.os.DeadObjectException
import android.os.Messenger
import android.os.RemoteException

/** Review r3: host → engine send policy (unit tested): size guard, dead vs transient errors, logged drops. */
internal object HostSend {
    enum class Outcome { SENT, NO_ENGINE, TOO_LARGE, DEAD, ERROR }

    /**
     * Binder transactions share a 1 MB buffer per process; a scene.load must stay well below it.
     * Bigger envelopes are dropped (and logged) instead of failing the whole transaction.
     * Review r4: the Bundle carries the JSON as a UTF-16 String (2 bytes per char), so the limit is
     * in chars: 200 K chars is about 400 KB in total. Round E: and it travels in 64 KB chunks.
     */
    const val MAX_ENVELOPE_BYTES = 200_000

    /** Round E: sends that hit DeadObjectException on a binder that still answered a ping. */
    @Volatile
    var liveRetries = 0
        private set

    fun send(target: Messenger?, envelope: BridgeEnvelope, log: (String) -> Unit): Outcome {
        if (target == null) {
            log("no engine registered, dropped ${envelope.type}")
            return Outcome.NO_ENGINE
        }
        val json = envelope.encode()
        val chars = json.length
        if (chars > MAX_ENVELOPE_BYTES) {
            log("envelope too large ($chars chars > $MAX_ENVELOPE_BYTES), dropped ${envelope.type}")
            return Outcome.TOO_LARGE
        }
        return sendJson(target, json, envelope.type, log)
    }

    /** Sends [json] (chunked over [BridgeIpc.MAX_TXN_CHARS]); a DeadObject on a live binder is retried once. */
    fun sendJson(target: Messenger, json: String, type: String, log: (String) -> Unit): Outcome {
        val parts = BridgeIpc.messages(json)
        var i = 0
        var retried = false
        while (i < parts.size) {
            try {
                target.send(parts[i])
                i++
            } catch (e: DeadObjectException) {
                if (!retried && alive(target)) {
                    // Round E: a DeadObjectException with a binder that still pings is transient
                    // (e.g. the other side was busy): try the same part once more, no rebind.
                    retried = true
                    liveRetries++
                    log("dead object but binder alive, retrying ${type} once")
                    continue
                }
                log("engine process is gone, dropped $type")
                return Outcome.DEAD
            } catch (e: RemoteException) {
                log("send failed (${e.javaClass.simpleName}), dropped $type")
                return Outcome.ERROR
            }
        }
        return Outcome.SENT
    }

    fun alive(target: Messenger): Boolean = runCatching {
        val b = target.binder
        b.isBinderAlive && b.pingBinder()
    }.getOrDefault(false)
}
