package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class ChatInstallIdTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun concurrentInstallId_storesOneValue() = runBlocking {
        val database = fixture.open()
        val userId = fixture.repository(database).initialize().id
        val minted = AtomicInteger()
        val store = RoomChatHistoryStore(
            database = database,
            userId = { userId },
            newId = { "install-" + minted.incrementAndGet() },
        )
        val ids = withTimeout(20_000) {
            coroutineScope {
                List(12) {
                    async(Dispatchers.IO) { store.installId() }
                }.awaitAll()
            }
        }
        assertEquals(1, minted.get())
        assertEquals(setOf(ids.first()), ids.toSet())
        assertEquals(ids.first(), database.settingsDao().installId(userId))
    }
}
