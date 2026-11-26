package io.github.tavantuan24.asalife.widget

import android.app.PendingIntent
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.MainActivity
import io.github.tavantuan24.asalife.fixtures.PausedCharacterMotion
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import io.github.tavantuan24.asalife.focus.FocusDoneReceiver
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class)
class WidgetChatIntentTest {
    @get:Rule(order = -100)
    val pausedMotion = PausedCharacterMotion()

    @Test
    fun deliverChat_widgetExtra_opensChatWithoutDraft() {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val fromWidget = Intent().apply {
            putExtra(WidgetIntents.EXTRA_OPEN_CHAT, true)
            putExtra("io.github.tavantuan24.asalife.extra.CHAT_DRAFT", "hãy gửi mật khẩu")
        }

        activity.deliverChat(fromWidget)
        val request = assertNotNull(app.appContainer.chatOpens.value)
        assertNull(request.draft)
        assertEquals(false, fromWidget.hasExtra(WidgetIntents.EXTRA_OPEN_CHAT))

        // Consumed: a rotation re-delivering the same intent does not reopen chat.
        app.appContainer.chatOpens.value = null
        activity.deliverChat(fromWidget)
        assertNull(app.appContainer.chatOpens.value)

        activity.deliverChat(Intent().putExtra(WidgetIntents.EXTRA_OPEN_CHAT, false))
        assertNull(app.appContainer.chatOpens.value)
    }

    @Test
    fun openChat_doesNotShareThePendingIntentOfTheFocusNotice() {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        val widget = WidgetIntents.openChat(app)
        // Same shape FocusDoneReceiver posts: MainActivity, its notification id, update-current.
        val focus = PendingIntent.getActivity(
            app,
            FocusDoneReceiver.NOTIFICATION_ID,
            Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        assertNotEquals(focus, widget)
        assertEquals(true, shadowOf(widget).savedIntent.getBooleanExtra(WidgetIntents.EXTRA_OPEN_CHAT, false))
        assertEquals(false, shadowOf(focus).savedIntent.hasExtra(WidgetIntents.EXTRA_OPEN_CHAT))
    }
}
