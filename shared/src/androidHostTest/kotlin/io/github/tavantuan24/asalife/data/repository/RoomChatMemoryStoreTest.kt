package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.domain.chat.ChatMemoryKind
import io.github.tavantuan24.asalife.domain.chat.ChatMemoryOp
import io.github.tavantuan24.asalife.domain.repository.ChatMemoryStore
import io.github.tavantuan24.asalife.feature.chat.ChatMemoryStoreContract
import kotlin.test.assertTrue
import kotlin.test.fail
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class RoomChatMemoryStoreTest : ChatMemoryStoreContract() {
    private val fixture = FileDatabaseFixture()
    private var next = 0

    @After
    fun tearDown() = fixture.close()

    private var opened: io.github.tavantuan24.asalife.data.local.AsaLifeDatabase? = null

    override fun newStore(): ChatMemoryStore {
        val database = fixture.open().also { opened = it }
        return RoomChatMemoryStore(database, newId = { "mem-" + next++ })
    }

    override suspend fun seedChatLine(id: String, createdAt: Long) {
        opened!!.chatDao().insert(io.github.tavantuan24.asalife.data.local.entity.ChatMessageEntity(id, "user", "tin", createdAt))
    }

    @Test
    fun saveSummaryRefusesWhenTheCoveredLineIsGone() = runBlocking {
        val store = newStore()
        seedChatLine("kept", 1L)
        assertTrue(store.saveSummary(null, io.github.tavantuan24.asalife.domain.chat.ChatSummary("có", 1L, "kept"), emptyList(), 1L))
        store.clearSummary()
        kotlin.test.assertFalse(store.saveSummary(null, io.github.tavantuan24.asalife.domain.chat.ChatSummary("đã xóa", 2L, "gone"), emptyList(), 2L))
        kotlin.test.assertNull(store.summary())
    }

    @Test
    fun applyIsOneTransaction() = runBlocking {
        val database = fixture.open()
        val store = RoomChatMemoryStore(database, newId = { "mem-" + next++ })
        database.exec(
            """
            CREATE TRIGGER abort_second_memory BEFORE INSERT ON chat_memories
            WHEN (SELECT COUNT(*) FROM chat_memories) >= 1
            BEGIN
                SELECT RAISE(ABORT, 'memory insert blocked');
            END
            """.trimIndent(),
        )
        try {
            store.apply(listOf(ChatMemoryOp.Add(ChatMemoryKind.LIKE, "trà"), ChatMemoryOp.Add(ChatMemoryKind.GOAL, "chạy")), "msg-1", 1L)
            fail("second insert should abort")
        } catch (expected: Exception) {
            val detail = generateSequence(expected as Throwable?) { it.cause }.joinToString(" | ") { it.message.orEmpty() }
            assertTrue(detail.contains("memory insert blocked"), detail)
        }
        assertTrue(store.list().isEmpty())
    }
}
