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
    /** Round F TECH 3: one cap for both sides (= BridgeEnvelope.MAX_WIRE_CHARS = Kotlin MAX_WIRE_CHARS). */
    const val MAX_ENVELOPE_BYTES = BridgeEnvelope.MAX_WIRE_CHARS

    /** Round F TECH 1: backoff between resends of a transient (binder alive) failure. */
    val RETRY_MS = longArrayOf(50L, 200L, 800L)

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
                // Round F TECH 1: DEAD only when the binder is really gone; else a transient ERROR
                // (the registration stays and the caller retries with backoff).
                if (alive(target)) {
                    log("send failed on a live binder, ${type} will be retried")
                    return Outcome.ERROR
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

    /**
     * Round F TECH 1: [send] with resends after [RETRY_MS] (50 / 200 / 800 ms) while the outcome is a
     * transient ERROR. [sleep] is a suspending delay, so the caller's order (one message at a time)
     * holds while waiting. NO_ENGINE / TOO_LARGE / DEAD are final.
     */
    suspend fun sendWithBackoff(
        attempt: () -> Outcome,
        sleep: suspend (Long) -> Unit,
        log: (String) -> Unit = {},
    ): Outcome {
        var out = attempt()
        var i = 0
        while (out == Outcome.ERROR && i < RETRY_MS.size) {
            sleep(RETRY_MS[i])
            i++
            backoffRetries++
            log("resend #$i after ${RETRY_MS[i - 1]} ms")
            out = attempt()
        }
        return out
    }

    @Volatile
    var backoffRetries = 0
        private set

    fun alive(target: Messenger): Boolean = runCatching {
        val b = target.binder
        b.isBinderAlive && b.pingBinder()
    }.getOrDefault(false)
}
