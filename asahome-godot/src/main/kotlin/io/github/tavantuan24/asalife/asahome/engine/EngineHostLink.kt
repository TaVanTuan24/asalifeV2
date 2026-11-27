package io.github.tavantuan24.asalife.asahome.engine

import android.os.DeadObjectException
import android.os.Message
import android.os.Messenger
import android.os.RemoteException

/**
 * Review r3: the engine-process end of the host connection, outside the Godot activity so it can
 * be unit tested. Owns the ordered outbox, the register handshake, the send/flush loop and the
 * rebind backoff. Everything runs on the main thread.
 *
 * The flush only loops while a host is connected and the outbox is not empty, sends the head and
 * removes it only after a successful send, and stops at the first failure (the r2 loop requeued
 * the failed message and spun forever).
 */
internal class EngineHostLink(
    private val replies: Messenger,
    private val maxQueued: Int = MAX_QUEUED,
    private val rebind: () -> Boolean,
    private val postDelayed: (Long, () -> Unit) -> Unit,
    private val onReconnected: (dropped: Int) -> Unit,
    private val log: (String) -> Unit = {},
    /** Review r4: a message the host could not take (not a dead host) was dropped: ask for a resync. */
    private val onPoison: () -> Unit = {},
) {
    var host: Messenger? = null
        private set
    val outbox = ArrayDeque<String>()
    var dropped = 0
        private set
    var everConnected = false
        private set
    var rebindAttempt = 0
        private set
    var rebindPending = false
        private set
    var destroyed = false
        private set
    var rebinds = 0
        private set
    /** Review r4: messages dropped because the host refused them (e.g. TransactionTooLarge). */
    var poisoned = 0
        private set

    fun connected(messenger: Messenger) {
        if (destroyed) return
        host = messenger
        try {
            messenger.send(Message.obtain(null, BridgeIpc.MSG_REGISTER).apply { replyTo = replies })
        } catch (e: RemoteException) {
            host = null
            scheduleRebind("register failed: ${e.javaClass.simpleName}")
            return
        }
        rebindAttempt = 0
        flush()
        if (everConnected || dropped > 0) {
            // The main-process host restarted or rebound (or messages were lost before the first
            // connection): the engine asks for a full resync.
            onReconnected(dropped)
            dropped = 0
        }
        everConnected = true
    }

    fun disconnected() {
        host = null
    }

    /** The binding is dead (host crashed for good, app updated, null binding): bind again with backoff. */
    fun bindingDied(why: String) {
        host = null
        scheduleRebind(why)
    }

    /** Sends [json] now if possible, after anything already queued, so order is always kept. */
    fun deliver(json: String) {
        if (destroyed) return
        if (host == null || outbox.isNotEmpty()) {
            enqueue(json)
            if (host != null) flush()
            return
        }
        val target = host ?: return
        try {
            transmit(target, json)
        } catch (e: DeadObjectException) {
            BridgeOutbox.requeueFront(outbox, json, maxQueued)
            failed(e)
        } catch (e: RemoteException) {
            poison(e)
        }
    }

    /**
     * Returns true when the outbox was emptied. Review r4: only DeadObjectException means the host
     * is gone (keep the head, rebind); any other RemoteException (TransactionTooLarge included)
     * drops that one message, counts it, asks for a resync and goes on with the rest.
     */
    fun flush(): Boolean = BridgeOutbox.flushOrDrop(outbox, { host }) { target, json ->
        try {
            transmit(target, json)
            BridgeOutbox.Sent.OK
        } catch (e: DeadObjectException) {
            failed(e)
            BridgeOutbox.Sent.STOP
        } catch (e: RemoteException) {
            poison(e)
            BridgeOutbox.Sent.DROP
        }
    }

    /** Round E: DeadObjectException on a binder that still pings (sent again, no rebind). */
    var liveRetries = 0
        private set

    /**
     * Round E: sends [json] in 64 KB parts ([BridgeIpc.messages]). A DeadObjectException while the
     * host binder is still alive and answers a ping is retried once in place; only a really dead
     * binder throws on to the rebind path.
     */
    private fun transmit(target: Messenger, json: String) {
        val parts = BridgeIpc.messages(json)
        var i = 0
        var retried = false
        while (i < parts.size) {
            try {
                target.send(parts[i])
                i++
            } catch (e: DeadObjectException) {
                if (!retried && HostSend.alive(target)) {
                    retried = true
                    liveRetries++
                    log("host send hit DeadObject but the binder is alive, retrying once")
                    continue
                }
                throw e
            }
        }
    }

    private fun poison(e: RemoteException) {
        poisoned++
        log("host refused a message (${e.javaClass.simpleName}), dropped it (#$poisoned), resync asked")
        runCatching { onPoison() }
    }

    fun destroy() {
        destroyed = true
        host = null
        outbox.clear()
    }

    private fun enqueue(json: String) {
        if (outbox.size < maxQueued) {
            outbox.addLast(json)
        } else {
            // Never drop silently: the engine resyncs on reconnect (host.reconnected.dropped).
            dropped++
            log("outbox full ($maxQueued), dropped engine message #$dropped")
        }
    }

    private fun failed(e: RemoteException) {
        log("host send failed (${if (e is DeadObjectException) "dead" else e.javaClass.simpleName}), ${outbox.size} kept for resend")
        host = null
        scheduleRebind("send failed")
    }

    fun scheduleRebind(why: String) {
        if (destroyed || rebindPending) return
        rebindPending = true
        val delay = BridgeBackoff.delayMs(rebindAttempt++)
        log("rebinding host in $delay ms ($why)")
        postDelayed(delay) {
            rebindPending = false
            if (destroyed) return@postDelayed
            rebinds++
            val ok = runCatching { rebind() }.getOrDefault(false)
            if (!ok) scheduleRebind("bind refused")
        }
    }

    companion object {
        const val MAX_QUEUED = 64
    }
}
