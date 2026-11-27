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
    /** Round H TECH 2: the outbox size may have changed (called on the main thread). */
    private val onQueueChanged: () -> Unit = {},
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

    /** Round K TECH 1: drops while connected; the resync is asked as soon as the outbox drains. */
    var resyncs = 0
        private set
    private var connecting = false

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
        connecting = true
        try { flush() } finally { connecting = false }
        if (everConnected || dropped > 0) {
            // The main-process host restarted or rebound (or messages were lost before the first
            // connection): the engine asks for a full resync.
            resyncs++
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
        try { deliverNow(json) } finally { onQueueChanged() }
    }

    private fun deliverNow(json: String) {
        if (destroyed) return
        if (host == null || outbox.isNotEmpty()) {
            enqueue(json)
            if (host != null) flush()
            return
        }
        val target = host ?: return
        try {
            transmit(target, json)
            transientAttempt = 0
        } catch (e: TransientSend) {
            requeue(json)
            retryLater()
        } catch (e: DeadObjectException) {
            requeue(json)
            failed(e)
        } catch (e: RemoteException) {
            poison(e)
        }
    }

    /** Round F TECH 1: a send failed on a binder that is still alive: keep it queued, retry later. */
    internal class TransientSend(cause: DeadObjectException) : RemoteException(cause.message)

    var transientAttempt = 0
        private set
    var transientRetries = 0
        private set
    private var retryPending = false

    /** 50 / 200 / 800 ms ([HostSend.RETRY_MS]); after that the host is treated as gone (rebind). */
    private fun retryLater() {
        if (retryPending || destroyed) return
        if (transientAttempt >= HostSend.RETRY_MS.size) {
            transientAttempt = 0
            failed(DeadObjectException("still failing after ${HostSend.RETRY_MS.size} resends"))
            return
        }
        val delay = HostSend.RETRY_MS[transientAttempt++]
        retryPending = true
        log("host send failed on a live binder, resend in $delay ms")
        postDelayed(delay) {
            retryPending = false
            if (destroyed) return@postDelayed
            transientRetries++
            if (host != null) flush()
        }
    }

    /**
     * Returns true when the outbox was emptied. Review r4: only DeadObjectException means the host
     * is gone (keep the head, rebind); any other RemoteException (TransactionTooLarge included)
     * drops that one message, counts it, asks for a resync and goes on with the rest.
     */
    fun flush(): Boolean = try {
        val empty = flushNow()
        if (empty) resyncAfterDrain()
        empty
    } finally { onQueueChanged() }

    /**
     * Round K TECH 1: messages were dropped while a host was connected (outbox overflow during a
     * slow host): once the outbox has drained the engine is told to resync now, not only at the
     * next [connected].
     */
    private fun resyncAfterDrain() {
        if (connecting || destroyed || host == null || !everConnected || dropped == 0) return
        val n = dropped
        dropped = 0
        resyncs++
        log("outbox drained after $n dropped message(s): resync asked")
        runCatching { onReconnected(n) }
    }

    private fun requeue(json: String) {
        val lost = BridgeOutbox.requeueFront(outbox, json, maxQueued)
        if (lost > 0) {
            dropped += lost
            log("outbox full ($maxQueued) on requeue, dropped the newest message (#$dropped)")
        }
    }

    private fun flushNow(): Boolean = BridgeOutbox.flushOrDrop(outbox, { host }) { target, json ->
        try {
            transmit(target, json)
            transientAttempt = 0
            BridgeOutbox.Sent.OK
        } catch (e: TransientSend) {
            retryLater()
            BridgeOutbox.Sent.STOP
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
        val parts = BridgeIpc.messages(json, replyTo = replies)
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
                // Round F TECH 1: still alive after the in-place retry: back off, do not rebind.
                if (HostSend.alive(target)) throw TransientSend(e)
                throw e
            }
        }
    }

    private fun poison(e: RemoteException) {
        poisoned++
        log("host refused a message (${e.javaClass.simpleName}), dropped it (#$poisoned), resync asked")
        runCatching { onPoison() }
    }

    /** Round F TECH 2: onDestroy sends what is still queued (best effort) before [destroy]. */
    fun flushBeforeDestroy(): Boolean = if (destroyed) false else runCatching { flush() }.getOrDefault(false)

    fun destroy() {
        destroyed = true
        host = null
        outbox.clear()
        onQueueChanged()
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
