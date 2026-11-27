package io.github.tavantuan24.asalife.asahome

import androidx.core.app.NotificationManagerCompat
import io.github.tavantuan24.asalife.asahome.w3.AsaHomeInviteWorker
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Test

/** Round F TECH: invites need the permission, app notifications on, and the asahome_invites channel not blocked. */
class AsaHomeR6PlatformTest {
    @Test
    fun canNotify_checksTheInvitesChannel() {
        assertTrue(AsaHomeInviteWorker.notifyAllowed(true, true, NotificationManagerCompat.IMPORTANCE_DEFAULT))
        assertTrue(AsaHomeInviteWorker.notifyAllowed(true, true, null), "channel not created yet: allowed (it is created on first post)")
        assertFalse(AsaHomeInviteWorker.notifyAllowed(true, true, NotificationManagerCompat.IMPORTANCE_NONE), "a blocked channel blocks invites")
        assertFalse(AsaHomeInviteWorker.notifyAllowed(false, true, NotificationManagerCompat.IMPORTANCE_DEFAULT))
        assertFalse(AsaHomeInviteWorker.notifyAllowed(true, false, NotificationManagerCompat.IMPORTANCE_DEFAULT))
        assertTrue(AsaHomeInviteWorker.CHANNEL_ID == "asahome_invites")
    }
}
