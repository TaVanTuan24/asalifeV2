package io.github.tavantuan24.asalife.asahome.engine

import android.app.Service
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Main-process end of the bridge. The engine process binds here; every engine
 * message is decoded, handed to [handlerFactory] and the replies are sent back.
 */
class AsaHomeHostService : Service() {
    // Round F TECH 2: engine messages run on the process-wide app scope, so the service going away
    // (the engine unbinding at exit) never cancels a write half way; repo writes are NonCancellable.
    private val scope = appScope
    // Round G TECH 1: everything else this service starts (the outfit watch, the invites read) lives
    // on its own scope and is cancelled in onDestroy, so opening the room again never stacks loops.
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    @Volatile
    private var engine: Messenger? = null
    private lateinit var handler: AsaHomeHostHandler
    private val fromEngine = BridgeIpc.Reassembler()

    private val incoming = Messenger(
        object : Handler(Looper.getMainLooper()) {
            override fun handleMessage(msg: Message) {
                // Round F TECH 1: adopt replyTo from any engine message (a lost REGISTER, a re-created
                // engine Messenger), not only from MSG_REGISTER.
                msg.replyTo?.let { if (it != engine) { engine = it; adopted++ } }
                when (msg.what) {
                    BridgeIpc.MSG_REGISTER -> Unit
                    BridgeIpc.MSG_ENVELOPE, BridgeIpc.MSG_CHUNK -> fromEngine.accept(msg)?.let(::onEngineJson)
                }
            }
        },
    )

    override fun onCreate() {
        super.onCreate()
        // The app installs the real handler (AsaHomeEngineEntry). Without it the engine gets no
        // scene and stays on its empty state; nothing is ever written.
        handler = handlerFactory?.invoke(this) ?: AsaHomeHostHandler { envelope ->
            Log.w(TAG, "no host handler installed; ignoring ${envelope.type}")
            emptyList()
        }
    }

    override fun onBind(intent: Intent?): IBinder = incoming.binder

    private fun onEngineJson(json: String) {
        when (val decoded = BridgeEnvelope.decode(json)) {
            is DecodeResult.Rejected -> Log.w(TAG, "rejected engine message: ${decoded.code}")
            // One engine message at a time, in arrival order, so replies (request.result → scene.patch)
            // never interleave with a later request or resync.
            is DecodeResult.Ok -> scope.launch {
                ordered.withLock {
                    Log.i(TAG, "engine -> ${decoded.envelope.type}")
                    val t0 = android.os.SystemClock.elapsedRealtime()
                    // r2: the session reads/writes Room and life.json; keep that off the main thread.
                    val replies = withContext(Dispatchers.IO + NonCancellable) { handler.onEngineMessage(decoded.envelope) }
                    if (decoded.envelope.type == "engine.ready") {
                        Log.i(AsaHomeEntryTrace.TAG, "host built ${replies.map { it.type }} in ${android.os.SystemClock.elapsedRealtime() - t0} ms")
                    }
                    replies.forEach { if (!sendRetrying(it)) handler.onUndelivered(it) }
                }
            }
        }
    }

    /**
     * Unsolicited host → engine message (e.g. SET_OUTFIT when the schedule block changes).
     * Round H TECH 5: it goes through the same process-wide [ordered] queue as the replies, with
     * [sendRetrying], so a push can never overtake (or interleave with) a reply being sent.
     * [onResult] runs on the main thread with whether it was SENT.
     */
    fun pushToEngine(envelope: BridgeEnvelope, onResult: (Boolean) -> Unit = {}): Job = scope.launch {
        val sent = ordered.withLock { sendRetrying(envelope) }
        onResult(sent)
    }

    /** Round F TECH 1: a transient failure (live binder) is resent after 50 / 200 / 800 ms, in order. */
    private suspend fun sendRetrying(envelope: BridgeEnvelope): Boolean {
        val outcome = HostSend.sendWithBackoff({ HostSend.send(engine, envelope) { Log.w(TAG, it) } }, { delay(it) }) { Log.w(TAG, it) }
        if (outcome == HostSend.Outcome.DEAD) engine = null
        return outcome == HostSend.Outcome.SENT
    }

    @Volatile
    var adopted = 0
        private set

    /** Work tied to this service's lifetime: runs on [serviceScope], cancelled in [onDestroy]. */
    fun launchOnHost(block: suspend () -> Unit): Job {
        val job = serviceScope.launch { block() }
        liveHostJobs.incrementAndGet()
        job.invokeOnCompletion { liveHostJobs.decrementAndGet() }
        return job
    }

    /** Round G TECH 1 (tests): this service's live launchOnHost jobs. */
    val hostJobs: Int get() = serviceScope.coroutineContext[Job]?.children?.count { it.isActive } ?: 0

    override fun onDestroy() {
        // Round F TECH 2: the app scope is never cancelled: queued engine messages (ops sent just
        // before EXIT) still finish there. Round G TECH 1: this service's own work (launchOnHost) is.
        serviceScope.cancel()
        engine = null
        super.onDestroy()
    }

    companion object {
        const val TAG = "AsaHomeHost"

        /** Set by the app (main process) to supply the real handler (AsaHomeHostSession on Room). */
        @Volatile
        var handlerFactory: ((AsaHomeHostService) -> AsaHomeHostHandler)? = null

        /**
         * Round H TECH 5: one queue per process. A second service instance (the engine rebinding
         * while the old one is still finishing a reply) waits here instead of racing it.
         */
        val ordered = Mutex()

        /** Round F TECH 2: process-wide scope for engine messages (outlives one service instance). */
        val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

        /** Round G TECH 1: launchOnHost jobs still running across every service instance (leak check). */
        val liveHostJobs = java.util.concurrent.atomic.AtomicInteger(0)
    }
}
