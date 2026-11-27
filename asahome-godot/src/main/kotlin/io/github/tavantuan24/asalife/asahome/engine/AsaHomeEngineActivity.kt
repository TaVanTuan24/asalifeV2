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
        onQueueChanged = { refreshQueued() },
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
        pausedAt = clock()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        pausedAt = -1L
        lowFromBackground = false
        // round M tech P2 1: a LOW_MEMORY still queued from the background never runs after the return
        if (main.hasCallbacks(backgroundLow)) backgroundLowCancelled++
        main.removeCallbacks(backgroundLow)
        postLifecycle("RESUMED")
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // Round K TECH 4: only real memory pressure; UI_HIDDEN (every background), BACKGROUND and
        // MODERATE no longer count (onLowMemory stays).
        if (isLowMemory(level)) postLifecycle("LOW_MEMORY")
        else if (level == TRIM_MEMORY_BACKGROUND && trimLevelsGone(android.os.Build.VERSION.SDK_INT)) onBackgroundTrim()
    }

    /**
     * Round L tech P3 1 / round M tech P2 1: from Android 14 (API 34) RUNNING_LOW / RUNNING_CRITICAL
     * / COMPLETE are no longer delivered, so TRIM_MEMORY_BACKGROUND (the room is backgrounded and the
     * process is on the LRU list) counts as LOW_MEMORY. It is posted right away (as a main-thread
     * runnable, not 30 s later, when the process may already be gone), debounced: once per
     * background stay and not again within [LOW_DEBOUNCE_MS]. onResume removes a runnable that has
     * not run yet, so an overdue one never frees the strips the user is coming back to.
     */
    private var pausedAt = -1L
    private var lowFromBackground = false
    private var lastBackgroundLow = Long.MIN_VALUE / 2
    internal var clock: () -> Long = { android.os.SystemClock.elapsedRealtime() }
    private val backgroundLow = Runnable { maybeBackgroundLow() }
    internal var backgroundLowCancelled = 0   // tests

    private fun onBackgroundTrim() {
        if (pausedAt < 0 || lowFromBackground) return
        if (clock() - lastBackgroundLow < LOW_DEBOUNCE_MS) return
        main.removeCallbacks(backgroundLow)
        // review round N tech P2 3: a short grace (a quick shop / settings round trip comes back
        // within it and keeps its strips); onResume cancels it
        main.postDelayed(backgroundLow, BACKGROUND_FLUSH_DELAY_MS)
    }

    private fun maybeBackgroundLow() {
        if (pausedAt < 0 || lowFromBackground) return
        lowFromBackground = true
        lastBackgroundLow = clock()
        postLifecycle("LOW_MEMORY")
    }

    @Deprecated("Still delivered on older devices")
    override fun onLowMemory() {
        @Suppress("DEPRECATION")
        super.onLowMemory()
        postLifecycle("LOW_MEMORY")
    }

    /**
     * Tests: the app.lifecycle states posted to the engine, in order. Round L tech P3 3: capped to
     * the last [LIFECYCLE_KEEP] (a room left open for days does not grow it).
     */
    internal val lifecyclePosted = ArrayDeque<String>()

    private fun postLifecycle(state: String) {
        lifecyclePosted.addLast(state)
        while (lifecyclePosted.size > LIFECYCLE_KEEP) lifecyclePosted.removeFirst()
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
        val created = AsaHomeBridgePlugin(engine, ::fromEngine, ::exitBacklog)
        plugin = created
        return setOf(created)
    }

    /**
     * Render thread: an engine message. Round K TECH 3: it goes on [fromRender] (lock-free) and a
     * main-thread post drains the queue in order into the gate / link; onDestroy drains whatever is
     * left before it flushes, so nothing is lost when the pending posts are removed.
     */
    internal fun fromEngine(json: String) {
        posted.incrementAndGet()
        fromRender.add(json)
        main.post { drainFromRender() }
    }

    private val fromRender = java.util.concurrent.ConcurrentLinkedQueue<String>()

    /** Main thread: everything the render thread queued so far, in order. */
    internal fun drainFromRender(): Int {
        var n = 0
        while (true) {
            val json = fromRender.poll() ?: break
            try { deliver(json) } finally { posted.decrementAndGet() }
            n++
        }
        return n
    }

    /**
     * Round H TECH 2: what the engine's exit still waits for, read from the render thread without
     * touching main-thread state: posts not yet handed over + [queued], an atomic copy of
     * gate.waiting + link.outbox.size kept up to date on the main thread.
     */
    internal fun exitBacklog(): Int = posted.get() + queued.get()

    private fun refreshQueued() {
        queued.set(gate.waiting + link.outbox.size)
    }

    /** Review r4 + round E: messages wait (in order) behind a runtime permission prompt. */
    private val gate = PermissionGate(
        needed = { json -> EnginePermissions.needed(json, android.os.Build.VERSION.SDK_INT) },
        granted = { perm -> checkSelfPermission(perm) == android.content.pm.PackageManager.PERMISSION_GRANTED },
        ask = { perm -> runCatching { requestPermissions(arrayOf(perm), EnginePermissions.REQUEST) }.isSuccess },
        send = { json -> link.deliver(json) },
        // Round K TECH 2: a full gate dropped a message: the engine resyncs
        onOverflow = { dropped -> gateResyncs++; postToEngine("host.reconnected", JsonObject(mapOf("dropped" to JsonPrimitive(dropped), "reason" to JsonPrimitive("gate")))) },
    )
    /** Tests: host.reconnected posts for a gate overflow. */
    internal var gateResyncs = 0
        private set

    private val posted = java.util.concurrent.atomic.AtomicInteger(0)
    private val queued = java.util.concurrent.atomic.AtomicInteger(0)

    private fun deliver(json: String) {
        if (tracing) traceType("engine", json)
        gate.deliver(json)
        refreshQueued()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != EnginePermissions.REQUEST) return
        // Granted or not, the host decides (invites stay off without permission; save says why).
        gate.onResult()
        refreshQueued()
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

    /**
     * Round L tech P3 4, the exit-with-permission-prompt edge: when the room is left while a runtime
     * permission prompt (POST_NOTIFICATIONS for INVITES_SET, WRITE_EXTERNAL_STORAGE for PHOTO_SAVE)
     * is still open, the gated message and everything the engine sent after it (its EXIT included)
     * are held in [gate]. The engine does not get host.exit_ok, so it quits after its EXIT_MAX_S
     * (3 s) fallback; onDestroy below flushes the link but NOT the gate: those messages waited for
     * an answer the user never gave, so they are dropped on purpose (invites stay off, the photo is
     * not saved: the safe outcome). Nothing else is lost: the life itself lives on the host, and the
     * next open starts with a full scene.load. [exitBacklog] counts the held messages, so the
     * engine's exit wait sees them (it does not report "drained" while a prompt holds them).
     */
    override fun onDestroy() {
        // Review r3 (exit leaks): stop the link and drop the plugin before Godot tears down, so a
        // late host reply or rebind cannot touch a dead engine.
        // Round F TECH 2: whatever is still queued goes out first (ops sent just before exit).
        // Round K TECH 3: first the render thread's messages whose posts are still pending (the
        // removeCallbacksAndMessages below would drop them) go into the gate and the link.
        drainFromRender()
        link.flushBeforeDestroy()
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

        /** Round K TECH 4: the trim levels that mean memory pressure (not UI_HIDDEN / background). */
        @Suppress("DEPRECATION")
        internal fun isLowMemory(level: Int): Boolean = level == TRIM_MEMORY_RUNNING_LOW ||
            level == TRIM_MEMORY_RUNNING_CRITICAL || level == TRIM_MEMORY_COMPLETE
        const val MAIN_PACK_PATH = "res://asahome/asahome.pck"
        /** Review round N tech P2 3: BACKGROUND waits this long before it flushes (LOW_MEMORY). */
        const val BACKGROUND_FLUSH_DELAY_MS = 5_000L
        const val LOW_DEBOUNCE_MS = 60_000L
        const val LIFECYCLE_KEEP = 32

        /** Round L tech P3 1: API 34+ stopped delivering the RUNNING_* / COMPLETE trim levels. */
        internal fun trimLevelsGone(sdk: Int): Boolean = sdk >= 34

        fun intent(context: Context): Intent = Intent(context, AsaHomeEngineActivity::class.java)
            .putExtra(AsaHomeEntryTrace.EXTRA_TAP_ELAPSED, android.os.SystemClock.elapsedRealtime())
    }
}
