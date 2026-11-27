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
    private val main = Handler(Looper.getMainLooper())
    private var killAfterDestroy = false
    private var lifecycleSeq = 0L
    private var tracing = true
    private val fromHost = BridgeIpc.Reassembler()   // until the first scene.load reached the engine

    private val replies = Messenger(
        object : Handler(Looper.getMainLooper()) {
            override fun handleMessage(msg: Message) {
                if (msg.what == BridgeIpc.MSG_ENVELOPE || msg.what == BridgeIpc.MSG_CHUNK) {
                    // Round E: a big scene.load arrives in 64 KB chunks
                    fromHost.accept(msg)?.let { json ->
                        if (tracing) traceType("host", json)
                        plugin?.postToEngine(json)
                    }
                }
            }
        },
    )

    // Review r3: connection, ordered outbox and rebind backoff live in [EngineHostLink] (unit tested).
    private val link: EngineHostLink = EngineHostLink(
        replies = replies,
        // Round E: bind the new connection before unbinding the old one (BindSwap).
        rebind = { binding.rebind() },
        postDelayed = { delay, block -> main.postDelayed(block, delay) },
        onReconnected = { dropped ->
            postToEngine("host.reconnected", JsonObject(mapOf("dropped" to JsonPrimitive(dropped))))
        },
        log = { Log.w(AsaHomeHostService.TAG, it) },
        // Review r4: a refused (poison) message was dropped: the engine asks for a full resync.
        onPoison = { postToEngine("host.reconnected", JsonObject(mapOf("dropped" to JsonPrimitive(1), "reason" to JsonPrimitive("poison")))) },
    )

    private fun connection(gen: Int): ServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            if (service == null || !binding.isCurrent(gen)) return
            link.connected(Messenger(service))
            if (link.host != null) AsaHomeEntryTrace.mark("host_connected")
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            if (binding.isCurrent(gen)) link.disconnected()
        }

        override fun onBindingDied(name: ComponentName?) {
            if (binding.isCurrent(gen)) link.bindingDied("binding died")
        }

        override fun onNullBinding(name: ComponentName?) {
            if (binding.isCurrent(gen)) link.bindingDied("null binding")
        }
    }

    private val binding: BindSwap<ServiceConnection> by lazy {
        BindSwap(
            make = ::connection,
            bind = { c -> bindService(Intent(this, AsaHomeHostService::class.java), c, Context.BIND_AUTO_CREATE) },
            unbind = { c -> unbindService(c) },
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        AsaHomeEntryTrace.begin(intent?.getLongExtra(AsaHomeEntryTrace.EXTRA_TAP_ELAPSED, 0L) ?: 0L)
        AsaHomeEntryTrace.mark("activity_create")
        // vc19: bind before Godot's own onCreate so the main-process host connects while the engine
        // initialises (messages sent before the connection are queued in [outbox] as before).
        binding.bindFirst()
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

    /** Review r4: one message waits for a runtime permission answer, then goes to the host. */
    private var heldForPermission: String? = null

    private fun deliver(json: String) {
        if (tracing) traceType("engine", json)
        val perm = EnginePermissions.needed(json, android.os.Build.VERSION.SDK_INT)
        if (perm != null && heldForPermission == null &&
            checkSelfPermission(perm) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            heldForPermission = json
            val asked = runCatching { requestPermissions(arrayOf(perm), EnginePermissions.REQUEST) }.isSuccess
            if (asked) return
            heldForPermission = null
        }
        link.deliver(json)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != EnginePermissions.REQUEST) return
        // Granted or not, the host decides (invites stay off without permission; save says why).
        heldForPermission?.let(link::deliver)
        heldForPermission = null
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
        // Review r3 (exit leaks): stop the link and drop the plugin before Godot tears down, so a
        // late host reply or rebind cannot touch a dead engine.
        link.destroy()
        plugin = null
        main.removeCallbacksAndMessages(null)
        binding.release()
        super.onDestroy()
        if (killAfterDestroy || isFinishing) {
            main.post { Process.killProcess(Process.myPid()) }
        }
    }

    companion object {
        const val MAIN_PACK_ARG = "--main-pack"
        const val MAIN_PACK_PATH = "res://asahome/asahome.pck"

        fun intent(context: Context): Intent = Intent(context, AsaHomeEngineActivity::class.java)
            .putExtra(AsaHomeEntryTrace.EXTRA_TAP_ELAPSED, android.os.SystemClock.elapsedRealtime())
    }
}
