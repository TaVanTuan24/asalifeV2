package io.github.tavantuan24.asalife.asahome.engine

import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.Test

/** Review r4: the engine activity asks for the runtime permission the host action needs. */
class EnginePermissionsTest {
    private fun ui(action: String, extra: String = "") =
        """{"v":1,"id":"e1","type":"event.ui","payload":{"action":"$action"$extra}}"""

    @Test
    fun invitesOn_android13_needsNotifications_saveOn8to9_needsStorage() {
        assertEquals(EnginePermissions.POST_NOTIFICATIONS, EnginePermissions.needed(ui("INVITES_SET", ",\"on\":true"), 33))
        assertNull(EnginePermissions.needed(ui("INVITES_SET", ",\"on\":true"), 32), "before 13 notifications need no prompt")
        assertNull(EnginePermissions.needed(ui("INVITES_SET", ",\"on\":false"), 34), "turning off never asks")
        assertEquals(EnginePermissions.WRITE_EXTERNAL_STORAGE, EnginePermissions.needed(ui("PHOTO_SAVE", ",\"path\":\"x\""), 28))
        assertEquals(EnginePermissions.WRITE_EXTERNAL_STORAGE, EnginePermissions.needed(ui("PHOTO_SAVE"), 26))
        assertNull(EnginePermissions.needed(ui("PHOTO_SAVE"), 29), "MediaStore on 10+ needs nothing")
        assertNull(EnginePermissions.needed(ui("CARE"), 34))
        assertNull(EnginePermissions.needed("""{"type":"event.perf","payload":{}}""", 34))
        assertNull(EnginePermissions.needed("not json event.ui", 34))
    }
}

/** Round E: order behind a prompt, and a second gated message gets its own prompt. */
class PermissionGateTest {
    private fun ui(id: String, action: String, extra: String = "") =
        """{"v":1,"id":"$id","type":"event.ui","payload":{"action":"$action"$extra}}"""

    @Test
    fun heldMessagesKeepOrder_secondGatedMessagePromptsAgain() {
        val sent = mutableListOf<String>()
        val asks = mutableListOf<String>()
        val gate = PermissionGate(
            needed = { EnginePermissions.needed(it, 34) },
            granted = { false },
            ask = { asks += it; true },
            send = { sent += it },
        )
        val a = ui("a", "CARE")
        val inv1 = ui("i1", "INVITES_SET", ",\"on\":true")
        val b = ui("b", "PET")
        val inv2 = ui("i2", "INVITES_SET", ",\"on\":true")
        val c = ui("c", "TEA")
        gate.deliver(a)
        gate.deliver(inv1)
        gate.deliver(b)
        gate.deliver(inv2)
        gate.deliver(c)
        assertEquals(listOf(a), sent, "everything after the gated message waits")
        assertEquals(1, asks.size)
        gate.onResult()
        assertEquals(listOf(a, inv1, b), sent, "after the answer: the held one, then in order up to the next gated one")
        assertEquals(2, asks.size, "the second gated message prompts again")
        gate.onResult()
        assertEquals(listOf(a, inv1, b, inv2, c), sent)
        assertEquals(0, gate.waiting)
        // could not ask: goes through at once, order kept
        val sent2 = mutableListOf<String>()
        val g2 = PermissionGate({ EnginePermissions.needed(it, 34) }, { false }, { false }, { sent2 += it })
        g2.deliver(inv1); g2.deliver(b)
        assertEquals(listOf(inv1, b), sent2)
        // granted: never asks
        val sent3 = mutableListOf<String>()
        val g3 = PermissionGate({ EnginePermissions.needed(it, 34) }, { true }, { error("no prompt") }, { sent3 += it })
        g3.deliver(inv1); g3.deliver(a)
        assertEquals(listOf(inv1, a), sent3)
    }
}
