package io.github.tavantuan24.asalife.feature.schedule

import io.github.tavantuan24.asalife.data.remote.InterpretOutcome
import io.github.tavantuan24.asalife.data.remote.ScheduleInterpreter
import io.github.tavantuan24.asalife.domain.repository.MemoryScheduleRepository
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class ScheduleViewModelTest {
    @Test
    fun previewFailureAndCancel_doNotWrite() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val store = MemoryScheduleRepository()
            val viewModel = ScheduleViewModel({ "user" }, store, failingInterpreter(), { LocalDate(2026, 1, 5) })
            advanceUntilIdle()
            viewModel.setPhrase("work Mon-Fri 8:30 to 6h, lunch 12:45 to 2h")
            viewModel.interpret()
            advanceUntilIdle()
            assertNull(viewModel.state.value.preview)
            viewModel.cancelPreview()
            assertEquals(0, store.writes)
            assertTrue(store.list("user").isEmpty())
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun confirm_isTheOnlyPreviewWrite_andManualSaveWorksOffline() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val store = MemoryScheduleRepository()
            val viewModel = ScheduleViewModel({ "user" }, store, readyInterpreter(), { LocalDate(2026, 1, 5) })
            advanceUntilIdle()
            viewModel.setPhrase("work Mon-Fri 8:30 to 6h")
            viewModel.interpret()
            advanceUntilIdle()
            assertEquals(0, store.writes)
            val ends = viewModel.state.value.preview?.events?.map { it.endMinute }
            assertEquals(listOf(12 * 60 + 45, 14 * 60, 18 * 60), ends)
            viewModel.cancelPreview()
            assertEquals(0, store.writes)
            viewModel.interpret()
            advanceUntilIdle()
            viewModel.confirmPreview(replaceConflicts = false)
            advanceUntilIdle()
            assertEquals(1, store.writes)
            assertEquals(3, store.list("user").size)

            viewModel.beginAdd()
            viewModel.edit(ScheduleEditor(title = "Đọc sách", start = "21:00", end = "02:00", date = "2026-01-06", weekdaysMask = 0))
            viewModel.saveEditor()
            advanceUntilIdle()
            assertTrue(store.list("user").any { it.title == "Đọc sách" && it.endMinute == 2 * 60 })
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun malformedDraft_isRejectedBeforeAWrite() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val store = MemoryScheduleRepository()
            val viewModel = ScheduleViewModel({ "user" }, store, oversizedInterpreter(), { LocalDate(2026, 1, 5) })
            advanceUntilIdle()
            viewModel.setPhrase("something vague")
            viewModel.interpret()
            advanceUntilIdle()
            assertEquals("json", viewModel.state.value.message)
            assertEquals(0, store.writes)
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun failingInterpreter() = object : ScheduleInterpreter {
        override suspend fun interpret(text: String) = InterpretOutcome.Failed("offline")
    }

    private fun oversizedInterpreter() = object : ScheduleInterpreter {
        override suspend fun interpret(text: String) = InterpretOutcome.Failed("json")
    }

    private fun readyInterpreter() = object : ScheduleInterpreter {
        override suspend fun interpret(text: String): InterpretOutcome {
            val mask = ScheduleWeekday.maskOf(
                setOf(
                    ScheduleWeekday.MONDAY,
                    ScheduleWeekday.TUESDAY,
                    ScheduleWeekday.WEDNESDAY,
                    ScheduleWeekday.THURSDAY,
                    ScheduleWeekday.FRIDAY,
                ),
            )
            val spanning = ScheduleInterval("w", "Công việc", ScheduleCategory.WORK, mask, 8 * 60 + 30, 18 * 60)
            val lunch = ScheduleInterval("l", "Ăn trưa", ScheduleCategory.MEAL, mask, 12 * 60 + 45, 14 * 60)
            return InterpretOutcome.Draft(io.github.tavantuan24.asalife.domain.schedule.splitWorkAroundMeals(listOf(spanning, lunch)), null)
        }
    }
}
