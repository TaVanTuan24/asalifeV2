package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.platform.ChatMessage
import kotlin.test.assertEquals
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
class ChatHistoryReplaceTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun fallbackReplace_failureRollsBackAndReopenKeepsUnrelatedLines() = runBlocking {
        val older = ChatMessage("older", "user", "cũ", 1L)
        val olderReply = ChatMessage("older-a", "assistant", "ừ", 2L)
        val user = ChatMessage("user-1", "user", "chào", 10L)
        val fallback = ChatMessage("fb-1", "assistant", "ngoại tuyến", 11L)
        val original = listOf(older, olderReply, user, fallback)
        val userId = seed(original)

        val blocked = fixture.open()
        val blockedStore = store(blocked, userId)
        blocked.exec(
            """
            CREATE TRIGGER abort_chat_insert BEFORE INSERT ON chat_messages
            BEGIN
                SELECT RAISE(ABORT, 'chat insert blocked');
            END
            """.trimIndent(),
        )
        try {
            blockedStore.replaceLine("fb-1", ChatMessage("srv-1", "assistant", "online lại", 99L))
            fail("insert should abort")
        } catch (expected: Exception) {
            val detail = generateSequence(expected as Throwable?) { it.cause }.joinToString(" | ") { it.message.orEmpty() }
            assertTrue(detail.contains("chat insert blocked"), detail)
        }
        assertEquals(original, blockedStore.lines())
        blocked.close()

        val afterInsertFailure = fixture.open()
        val afterInsertStore = store(afterInsertFailure, userId)
        assertEquals(original, afterInsertStore.lines())
        afterInsertFailure.exec(
            """
            CREATE TRIGGER abort_chat_update BEFORE UPDATE ON chat_messages
            BEGIN
                SELECT RAISE(ABORT, 'chat update blocked');
            END
            """.trimIndent(),
        )
        try {
            afterInsertStore.replaceLine("fb-1", fallback.copy(content = "đã đổi"))
            fail("update should abort")
        } catch (expected: Exception) {
            val detail = generateSequence(expected as Throwable?) { it.cause }.joinToString(" | ") { it.message.orEmpty() }
            assertTrue(detail.contains("chat update blocked"), detail)
        }
        afterInsertFailure.close()

        val still = fixture.open()
        val stillStore = store(still, userId)
        assertEquals(original, stillStore.lines())
        still.exec("DROP TRIGGER abort_chat_insert")
        still.exec("DROP TRIGGER abort_chat_update")
        stillStore.replaceLine("fb-1", fallback.copy(content = "vẫn ngoại tuyến"))
        assertEquals(original.map { if (it.id == "fb-1") fallback.copy(content = "vẫn ngoại tuyến") else it }, stillStore.lines())
        stillStore.replaceLine("fb-1", ChatMessage("srv-1", "assistant", "online lại", 99L))
        still.close()

        val reopened = fixture.open()
        val saved = store(reopened, userId).lines()
        assertEquals(listOf("older", "older-a", "user-1", "srv-1"), saved.map { it.id })
        assertEquals(listOf("cũ", "ừ", "chào", "online lại"), saved.map { it.content })
        assertTrue(saved.none { it.id == "fb-1" })
    }

    private suspend fun seed(lines: List<ChatMessage>): String {
        val database = fixture.open()
        val userId = fixture.repository(database).initialize().id
        val history = store(database, userId)
        lines.forEach { history.append(it) }
        assertEquals(lines, history.lines())
        database.close()
        return userId
    }

    private fun store(database: AsaLifeDatabase, userId: String) =
        RoomChatHistoryStore(database, { userId }, { "install-new" })
}
