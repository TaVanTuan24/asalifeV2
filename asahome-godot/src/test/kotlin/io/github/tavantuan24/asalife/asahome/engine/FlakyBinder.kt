package io.github.tavantuan24.asalife.asahome.engine

import android.os.DeadObjectException
import android.os.IBinder
import android.os.IInterface
import android.os.Message
import android.os.Parcel
import android.os.RemoteException
import java.io.FileDescriptor

/**
 * A remote binder (no local interface, so Messenger goes through the IMessenger proxy) whose
 * transact succeeds [okCalls] times and then throws. Delivered envelopes are decoded back.
 */
internal class FlakyBinder(var okCalls: Int, val error: () -> RemoteException = { DeadObjectException() }) : IBinder {
    /** Round F: fail the next [failNext] calls while staying alive (a transient binder error). */
    var failNext = 0
    var aliveAlways = false
    var withReplyTo = 0
    var calls = 0
    val got = mutableListOf<String>()
    var registers = 0
    override fun transact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
        calls++
        if (failNext > 0) { failNext--; throw DeadObjectException() }
        if (okCalls <= 0) throw error()
        okCalls--
        data.setDataPosition(0)
        data.enforceInterface("android.os.IMessenger")
        if (data.readInt() != 0) {
            val m = Message.CREATOR.createFromParcel(data)
            if (m.replyTo != null) withReplyTo++
            if (m.what == BridgeIpc.MSG_REGISTER) registers++ else BridgeIpc.jsonOf(m)?.let { got += it }
        }
        return true
    }
    override fun getInterfaceDescriptor(): String = "android.os.IMessenger"
    override fun pingBinder(): Boolean = aliveAlways || okCalls > 0
    override fun isBinderAlive(): Boolean = aliveAlways || okCalls > 0
    override fun queryLocalInterface(descriptor: String): IInterface? = null
    override fun dump(fd: FileDescriptor, args: Array<out String>?) = Unit
    override fun dumpAsync(fd: FileDescriptor, args: Array<out String>?) = Unit
    override fun linkToDeath(recipient: IBinder.DeathRecipient, flags: Int) = Unit
    override fun unlinkToDeath(recipient: IBinder.DeathRecipient, flags: Int): Boolean = true
}
