package io.github.tavantuan24.asalife.asahome.engine

import android.app.Service
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.RemoteException
import android.util.Log
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Main-process end of the bridge. The engine process binds here; every engine
 * message is decoded, handed to [handlerFactory] and the replies are sent back.
 */
class AsaHomeHostService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var engine: Messenger? = null
    private lateinit var handler: AsaHomeHostHandler

    private val incoming = Messenger(
        object : Handler(Looper.getMainLooper()) {
            override fun handleMessage(msg: Message) {
                when (msg.what) {
                    BridgeIpc.MSG_REGISTER -> engine = msg.replyTo
                    BridgeIpc.MSG_ENVELOPE -> BridgeIpc.jsonOf(msg)?.let(::onEngineJson)
                }
            }
        },
    )

    override fun onCreate() {
        super.onCreate()
        handler = handlerFactory?.invoke(this) ?: PocHostHandler(
            coinBalance = { null },
            onResult = ::report,
            newId = { UUID.randomUUID().toString() },
        )
    }

    override fun onBind(intent: Intent?): IBinder = incoming.binder

    private fun onEngineJson(json: String) {
        when (val decoded = BridgeEnvelope.decode(json)) {
            is DecodeResult.Rejected -> Log.w(TAG, "rejected engine message: ${decoded.code}")
            is DecodeResult.Ok -> scope.launch {
                Log.i(TAG, "engine -> ${decoded.envelope.type}")
                handler.onEngineMessage(decoded.envelope).forEach { send(it) }
            }
        }
    }

    private fun send(envelope: BridgeEnvelope) {
        val target = engine ?: return
        try {
            target.send(BridgeIpc.envelope(envelope.encode()))
        } catch (_: RemoteException) {
            engine = null
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    fun report(result: PocResult) {
        lastResult = result
        Log.i(TAG, "PoC result: $result")
        val text = when (result) {
            is PocResult.RoundTripOk -> "AsaHome PoC: Kotlin ↔ Godot OK (${result.millis} ms)"
            is PocResult.Mismatch -> "AsaHome PoC: reply mismatch"
            is PocResult.EngineError -> "AsaHome PoC: engine error ${result.detail}"
        }
        Toast.makeText(applicationContext, text, Toast.LENGTH_SHORT).show()
    }

    companion object {
        const val TAG = "AsaHomePoC"

        /** Set by the app (main process) to supply a real handler, e.g. one that reads the coin balance. */
        @Volatile
        var handlerFactory: ((AsaHomeHostService) -> AsaHomeHostHandler)? = null

        @Volatile
        var lastResult: PocResult? = null
            private set
    }
}
