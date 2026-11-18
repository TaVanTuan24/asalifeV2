package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.domain.repository.CHAT_CONSENT_VERSION
import io.github.tavantuan24.asalife.domain.repository.ChatPreferences
import io.github.tavantuan24.asalife.data.remote.ChatContextLoader
import io.github.tavantuan24.asalife.feature.chat.ChatMode
import io.github.tavantuan24.asalife.feature.chat.ChatPreferencesStatus
import io.github.tavantuan24.asalife.feature.chat.ChatViewModel
import io.github.tavantuan24.asalife.platform.ChatMessage
import io.github.tavantuan24.asalife.platform.ChatResult
import io.github.tavantuan24.asalife.platform.CompanionChatGateway
import io.github.tavantuan24.asalife.platform.CompanionContext
import io.github.tavantuan24.asalife.platform.SpeechEngine
import io.github.tavantuan24.asalife.platform.SpeechResult
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.robolectric.shadows.ShadowLooper
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class ChatPreferencesStoreTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun newInstall_isOfflineWithAutoReadOff() = runBlocking {
        val database = fixture.open()
        val userId = fixture.repository(database).initialize().id
        val store = RoomChatHistoryStore(database, { userId }, { "install-1" })
        assertEquals(ChatPreferences(), store.chatPreferences())
        assertFalse(store.chatPreferences().consented)
        assertFalse(store.autoRead())
        assertFalse(database.settingsDao().find(userId)!!.nudgesEnabled)
    }

    @Test
    fun preferencesRoundTrip() = runBlocking {
        val database = fixture.open()
        val userId = fixture.repository(database).initialize().id
        val store = RoomChatHistoryStore(database, { userId }, { "install-1" })
        val chosen = ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION, shareProfile = true)
        store.setChatPreferences(chosen)
        assertEquals(chosen, store.chatPreferences())
        // A fresh store over the same file reads the saved choice.
        assertEquals(chosen, RoomChatHistoryStore(database, { userId }, { "install-2" }).chatPreferences())
        store.setChatPreferences(chosen.copy(online = false))
        assertEquals(chosen.copy(online = false), store.chatPreferences())
    }

    @Test
    fun savedPrivacyChoice_survivesNewStoreAndViewModel() {
        val chosen = ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION, shareProfile = true)
        val userId = runBlocking {
            val database = fixture.open()
            val id = fixture.repository(database).initialize().id
            RoomChatHistoryStore(database, { id }, { "install-1" }).setChatPreferences(chosen)
            id
        }
        fixture.closeDatabases()
        val reopened = fixture.open()
        val store = RoomChatHistoryStore(reopened, { userId }, { "install-2" })
        assertEquals(chosen, runBlocking { store.chatPreferences() })
        val viewModel = ChatViewModel(
            history = store,
            contextLoader = ChatContextLoader {
                CompanionContext(displayName = "Bạn", coinBalance = 0L, equippedAssetKey = null, todaySummary = "Chưa có tóm tắt nhiệm vụ.")
            },
            gateway = object : CompanionChatGateway {
                override suspend fun reply(messages: List<ChatMessage>, context: CompanionContext): ChatResult =
                    ChatResult.Failure("offline")
            },
            speech = object : SpeechEngine {
                override suspend fun speak(text: String): SpeechResult = SpeechResult.Success
                override fun stop() = Unit
            },
            deleteRemote = { false },
            onlineAvailable = true,
        )
        val deadline = System.nanoTime() + 5_000_000_000L
        while (viewModel.state.value.preferencesStatus == ChatPreferencesStatus.LOADING && System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(20, TimeUnit.MILLISECONDS)
        }
        assertEquals(ChatPreferencesStatus.SAVED, viewModel.state.value.preferencesStatus)
        assertEquals(ChatMode.ONLINE, viewModel.state.value.mode)
        assertTrue(viewModel.state.value.onlineSelected)
        assertTrue(viewModel.state.value.shareProfile)
        assertTrue(viewModel.state.value.consentGiven)
        assertEquals(chosen, runBlocking { store.chatPreferences() })
    }
}
