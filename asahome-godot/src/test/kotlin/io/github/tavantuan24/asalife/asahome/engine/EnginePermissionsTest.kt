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
