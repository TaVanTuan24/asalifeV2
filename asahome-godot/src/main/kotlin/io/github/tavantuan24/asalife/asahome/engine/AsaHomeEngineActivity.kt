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

    private val replies = Messenger(
        object : Handler(Looper.getMainLooper()) {
            override fun handleMessage(msg: Message) {
                if (msg.what == BridgeIpc.MSG_ENVELOPE) {
                    BridgeIpc.jsonOf(msg)?.let { json -> plugin?.postToEngine(json) }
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
            while (outbox.isNotEmpty()) deliver(outbox.removeFirst())
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            host = null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        bindService(Intent(this, AsaHomeHostService::class.java), connection, Context.BIND_AUTO_CREATE)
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
        val target = host
        if (target == null) {
            if (outbox.size < MAX_QUEUED) outbox.addLast(json)
            return
        }
        try {
            target.send(BridgeIpc.envelope(json))
        } catch (error: RemoteException) {
            Log.w(AsaHomeHostService.TAG, "host gone", error)
            host = null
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
    }
}
