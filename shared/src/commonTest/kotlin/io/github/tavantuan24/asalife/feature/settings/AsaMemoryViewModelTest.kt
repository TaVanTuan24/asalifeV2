package io.github.tavantuan24.asalife.feature.settings

import io.github.tavantuan24.asalife.domain.chat.ChatMemoryKind
import io.github.tavantuan24.asalife.domain.chat.ChatMemoryOp
import io.github.tavantuan24.asalife.domain.chat.ChatSummary
import io.github.tavantuan24.asalife.domain.repository.MemoryChatMemoryStore
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class AsaMemoryViewModelTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun seeded(): MemoryChatMemoryStore {
        var next = 0
        val store = MemoryChatMemoryStore(newId = { "mem-" + next++ })
        store.apply(
            listOf(
                ChatMemoryOp.Add(ChatMemoryKind.LIKE, "thích trà"),
                ChatMemoryOp.Add(ChatMemoryKind.CALL_USER, "anh Tuấn"),
                ChatMemoryOp.Add(ChatMemoryKind.LIKE, "mê mèo"),
            ),
            "msg-1",
            1L,
        )
        return store
    }

    @Test
    fun groupsByKindInOrder() = runTest {
        val viewModel = AsaMemoryViewModel(seeded(), clock = { 5L })
        advanceUntilIdle()
        val state = viewModel.state.value
        assertFalse(state.loading)
        assertEquals(listOf(ChatMemoryKind.CALL_USER, ChatMemoryKind.LIKE), state.groups.map { it.first })
        assertEquals(listOf("thích trà", "mê mèo"), state.groups[1].second.map { it.text })
    }

    @Test
    fun editSavesAndClearsSource() = runTest {
        val store = seeded()
        val viewModel = AsaMemoryViewModel(store, clock = { 5L })
        advanceUntilIdle()
        viewModel.edit("mem-0", "thích trà đào")
        advanceUntilIdle()
        val row = store.list().first { it.id == "mem-0" }
        assertEquals("thích trà đào", row.text)
        assertNull(row.sourceMessageId)
        assertEquals("thích trà đào", viewModel.state.value.groups[1].second.first().text)
    }

    @Test
    fun editRejectsBlank() = runTest {
        val store = seeded()
        val viewModel = AsaMemoryViewModel(store, clock = { 5L })
        advanceUntilIdle()
        viewModel.edit("mem-0", "   ")
        advanceUntilIdle()
        assertEquals("thích trà", store.list().first { it.id == "mem-0" }.text)
    }

    @Test
    fun deleteRemovesOne() = runTest {
        val store = seeded()
        val viewModel = AsaMemoryViewModel(store, clock = { 5L })
        advanceUntilIdle()
        viewModel.delete("mem-1")
        advanceUntilIdle()
        assertEquals(listOf("mem-0", "mem-2"), store.list().map { it.id })
        assertEquals(listOf(ChatMemoryKind.LIKE), viewModel.state.value.groups.map { it.first })
    }

    @Test
    fun clearAllEmpties() = runTest {
        val store = seeded()
        val viewModel = AsaMemoryViewModel(store, clock = { 5L })
        advanceUntilIdle()
        viewModel.clearAll()
        advanceUntilIdle()
        assertTrue(store.list().isEmpty())
        assertTrue(viewModel.state.value.groups.isEmpty())
    }

    @Test
    fun showsSummaryText() = runTest {
        val store = seeded()
        store.saveSummary(null, ChatSummary("Người dùng hay chạy bộ.", 3L, "x"), emptyList(), 1L)
        val viewModel = AsaMemoryViewModel(store, clock = { 5L })
        advanceUntilIdle()
        assertEquals("Người dùng hay chạy bộ.", viewModel.state.value.summary)
    }
}
