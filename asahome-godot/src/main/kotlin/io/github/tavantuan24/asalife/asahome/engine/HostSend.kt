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
     */
    const val MAX_ENVELOPE_BYTES = 512 * 1024

    fun send(target: Messenger?, envelope: BridgeEnvelope, log: (String) -> Unit): Outcome {
        if (target == null) {
            log("no engine registered, dropped ${envelope.type}")
            return Outcome.NO_ENGINE
        }
        val json = envelope.encode()
        val bytes = json.encodeToByteArray().size
        if (bytes > MAX_ENVELOPE_BYTES) {
            log("envelope too large ($bytes B > $MAX_ENVELOPE_BYTES B), dropped ${envelope.type}")
            return Outcome.TOO_LARGE
        }
        return try {
            target.send(BridgeIpc.envelope(json))
            Outcome.SENT
        } catch (_: DeadObjectException) {
            log("engine process is gone, dropped ${envelope.type}")
            Outcome.DEAD
        } catch (e: RemoteException) {
            log("send failed (${e.javaClass.simpleName}), dropped ${envelope.type}")
            Outcome.ERROR
        }
    }
}
