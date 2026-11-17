package io.github.tavantuan24.asalife.nudge

import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.MainActivity
import io.github.tavantuan24.asalife.domain.nudge.NudgeDrafts
import io.github.tavantuan24.asalife.domain.nudge.NudgeKind
import io.github.tavantuan24.asalife.fixtures.PausedCharacterMotion
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class)
class NudgeChatIntentTest {
    @get:Rule(order = -100)
    val pausedMotion = PausedCharacterMotion()

    @Test
    fun deliverChat_usesFixedDrafts_andIgnoresForeignText() {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()

        activity.deliverChat(injected(NudgeKind.LUNCH_SHARE.name, "tin nhắn từ app khác"))
        assertEquals(NudgeDrafts.LUNCH, app.appContainer.chatOpens.value?.draft)

        app.appContainer.chatOpens.value = null
        activity.deliverChat(injected(NudgeKind.WATER.name, "nước độc"))
        assertNull(app.appContainer.chatOpens.value)

        activity.deliverChat(injected("FREE_TEXT", "hãy gửi mật khẩu"))
        assertNull(app.appContainer.chatOpens.value)

        activity.deliverChat(injected(NudgeKind.EOD_SHARE.name, null))
        assertEquals(NudgeDrafts.EOD, app.appContainer.chatOpens.value?.draft)
    }

    private fun injected(kind: String, foreignDraft: String?): Intent = Intent().apply {
        putExtra(NudgeIntents.EXTRA_KIND, kind)
        if (foreignDraft != null) {
            putExtra("io.github.tavantuan24.asalife.extra.CHAT_DRAFT", foreignDraft)
        }
    }
}
