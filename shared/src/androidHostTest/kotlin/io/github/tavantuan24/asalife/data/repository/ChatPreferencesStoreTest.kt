package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.domain.repository.CHAT_CONSENT_VERSION
import io.github.tavantuan24.asalife.domain.repository.ChatPreferences
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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
}
