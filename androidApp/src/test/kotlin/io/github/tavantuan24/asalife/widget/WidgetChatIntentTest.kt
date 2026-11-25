package io.github.tavantuan24.asalife.widget

import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.MainActivity
import io.github.tavantuan24.asalife.fixtures.PausedCharacterMotion
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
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
}
