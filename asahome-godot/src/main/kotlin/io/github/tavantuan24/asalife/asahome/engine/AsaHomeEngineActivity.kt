package io.github.tavantuan24.asalife.asahome.engine

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.Process
import android.os.RemoteException
import android.util.Log
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.godotengine.godot.Godot
import org.godotengine.godot.GodotActivity
import org.godotengine.godot.plugin.GodotPlugin

/**
 * Hosts the Godot engine in the ":asahome" process. Engine messages go to
 * [AsaHomeHostService] in the main process; replies come back as the
 * "host_message" signal. Messages sent before the service connects are queued.
 */
class AsaHomeEngineActivity : GodotActivity() {
    private var plugin: AsaHomeBridgePlugin? = null
    private var host: Messenger? = null
    private val outbox = ArrayDeque<String>()
    private val main = Handler(Looper.getMainLooper())
    private var killAfterDestroy = false
    private var lifecycleSeq = 0L
    private var tracing = true   // until the first scene.load reached the engine
    private var everConnected = false
    private var dropped = 0      // engine messages lost because the outbox was full (host gone too long)

    private val replies = Messenger(
        object : Handler(Looper.getMainLooper()) {
            override fun handleMessage(msg: Message) {
                if (msg.what == BridgeIpc.MSG_ENVELOPE) {
                    BridgeIpc.jsonOf(msg)?.let { json ->
                        if (tracing) traceType("host", json)
                        plugin?.postToEngine(json)
                    }
                }
            }
        },
    )

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val messenger = Messenger(service)
            host = messenger
            try {
                messenger.send(Message.obtain(null, BridgeIpc.MSG_REGISTER).apply { replyTo = replies })
            } catch (_: RemoteException) {
                host = null
                return
            }
            AsaHomeEntryTrace.mark("host_connected")
            rebindAttempt = 0
            while (outbox.isNotEmpty()) deliver(outbox.removeFirst())
            if (everConnected) {
                // Wave 1 IPC: the main-process host restarted or rebound. Tell the engine so it asks
                // for a full resync (scene + presence) instead of trusting what it last saw.
                postToEngine("host.reconnected", JsonObject(mapOf("dropped" to JsonPrimitive(dropped))))
                dropped = 0
            }
            everConnected = true
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            host = null
        }

        // r2: the binding itself is dead (host process crashed for good, or the app was updated).
        // Android will not reconnect it on its own, so drop it and bind again with backoff.
        override fun onBindingDied(name: ComponentName?) {
            host = null
            scheduleRebind("binding died")
        }

        override fun onNullBinding(name: ComponentName?) {
            host = null
            scheduleRebind("null binding")
        }
    }

    private var rebindAttempt = 0
    private var rebindPending = false
    private var destroyed = false

    private fun scheduleRebind(why: String) {
        if (destroyed || rebindPending) return
        rebindPending = true
        val delay = BridgeBackoff.delayMs(rebindAttempt++)
        Log.w(AsaHomeHostService.TAG, "rebinding host in $delay ms ($why)")
        main.postDelayed({
            rebindPending = false
            if (destroyed) return@postDelayed
            runCatching { unbindService(connection) }
            val ok = runCatching {
                bindService(Intent(this, AsaHomeHostService::class.java), connection, Context.BIND_AUTO_CREATE)
            }.getOrDefault(false)
            if (!ok) scheduleRebind("bind refused")
        }, delay)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        AsaHomeEntryTrace.begin(intent?.getLongExtra(AsaHomeEntryTrace.EXTRA_TAP_ELAPSED, 0L) ?: 0L)
        AsaHomeEntryTrace.mark("activity_create")
        // vc19: bind before Godot's own onCreate so the main-process host connects while the engine
        // initialises (messages sent before the connection are queued in [outbox] as before).
        bindService(Intent(this, AsaHomeHostService::class.java), connection, Context.BIND_AUTO_CREATE)
        super.onCreate(savedInstanceState)
        AsaHomeEntryTrace.mark("godot_created")
    }

    private fun traceType(from: String, json: String) {
        val type = AsaHomeEntryTrace.typeOf(json) ?: return
        if (type == "engine.ready" || type == "host.hello" || type == "scene.load" || type == "engine.scene_loaded") {
            AsaHomeEntryTrace.mark("$from:$type")
        }
        if (type == "engine.scene_loaded") tracing = false
    }

    // Contract §4 app.lifecycle: the host side of the engine process tells the engine to pause its
    // simulation/animation. (main.gd also reacts to Godot's own application-paused notifications.)
    override fun onPause() {
        postLifecycle("PAUSED")
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        postLifecycle("RESUMED")
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_RUNNING_LOW) postLifecycle("LOW_MEMORY")
    }

    @Deprecated("Still delivered on older devices")
    override fun onLowMemory() {
        @Suppress("DEPRECATION")
        super.onLowMemory()
        postLifecycle("LOW_MEMORY")
    }

    private fun postLifecycle(state: String) {
        postToEngine("app.lifecycle", JsonObject(mapOf("state" to JsonPrimitive(state))))
    }

    private fun postToEngine(type: String, payload: JsonObject) {
        val target = plugin ?: return
        val envelope = BridgeEnvelope(id = "h-local-${++lifecycleSeq}", type = type, payload = payload)
        runCatching { target.postToEngine(envelope.encode()) }
    }

    override fun getCommandLine(): MutableList<String> {
        val base = super.getCommandLine()
        if (MAIN_PACK_ARG !in base) {
            base.add(MAIN_PACK_ARG)
            base.add(MAIN_PACK_PATH)
        }
        return base
    }

    override fun getHostPlugins(engine: Godot): Set<GodotPlugin> {
        val created = AsaHomeBridgePlugin(engine) { json -> main.post { deliver(json) } }
        plugin = created
        return setOf(created)
    }

    private fun deliver(json: String) {
        if (tracing) traceType("engine", json)
        val target = host
        if (target == null) {
            if (outbox.size < MAX_QUEUED) {
                outbox.addLast(json)
            } else {
                // Wave 1: never drop silently. The engine resyncs on reconnect (host.reconnected.dropped).
                dropped++
                Log.e(AsaHomeHostService.TAG, "outbox full ($MAX_QUEUED), dropped engine message #$dropped: ${AsaHomeEntryTrace.typeOf(json)}")
            }
            return
        }
        try {
            target.send(BridgeIpc.envelope(json))
        } catch (error: RemoteException) {
            // r2: never lose the message. Put it back at the front so order is kept, and it is the
            // first thing delivered when the host connects again.
            Log.w(AsaHomeHostService.TAG, "host gone, message kept for resend", error)
            host = null
            BridgeOutbox.requeueFront(outbox, json, MAX_QUEUED)
            scheduleRebind("send failed")
        }
    }

    /**
     * The engine asked to quit (e.g. back on the root scene). Finish first so the
     * AsaLife activity underneath resumes, then end this engine-only process:
     * Godot cannot be restarted inside the same process.
     */
    override fun onGodotForceQuit(instance: Godot) {
        runOnUiThread {
            killAfterDestroy = true
            finish()
        }
    }

    override fun onDestroy() {
        destroyed = true
        main.removeCallbacksAndMessages(null)
        runCatching { unbindService(connection) }
        super.onDestroy()
        if (killAfterDestroy || isFinishing) {
            main.post { Process.killProcess(Process.myPid()) }
        }
    }

    companion object {
        const val MAIN_PACK_ARG = "--main-pack"
        const val MAIN_PACK_PATH = "res://asahome/asahome.pck"
        private const val MAX_QUEUED = 64

        fun intent(context: Context): Intent = Intent(context, AsaHomeEngineActivity::class.java)
            .putExtra(AsaHomeEntryTrace.EXTRA_TAP_ELAPSED, android.os.SystemClock.elapsedRealtime())
    }
}
