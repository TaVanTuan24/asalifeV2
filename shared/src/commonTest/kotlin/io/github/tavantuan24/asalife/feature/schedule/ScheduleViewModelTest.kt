package io.github.tavantuan24.asalife.feature.schedule

import io.github.tavantuan24.asalife.domain.schedule.InterpretOutcome
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterpreter
import io.github.tavantuan24.asalife.domain.repository.MemoryScheduleRepository
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.time.TimeZoneProvider
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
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
            val viewModel = model(store, failingInterpreter())
            advanceUntilIdle()
            viewModel.setPhrase("work Mon-Fri 8:30 to 6h, lunch 12:45 to 2h")
            viewModel.interpret()
            viewModel.acceptPhraseConsent()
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
            val viewModel = model(store, readyInterpreter())
            advanceUntilIdle()
            viewModel.setPhrase("work Mon-Fri 8:30 to 6h")
            viewModel.interpret()
            viewModel.acceptPhraseConsent()
            advanceUntilIdle()
            assertEquals(0, store.writes)
            val ends = viewModel.state.value.preview?.events?.map { it.endMinute }
            assertEquals(listOf(12 * 60 + 45, 14 * 60, 18 * 60), ends)
            viewModel.cancelPreview()
            assertEquals(0, store.writes)
            viewModel.interpret()
            viewModel.acceptPhraseConsent()
            advanceUntilIdle()
            viewModel.confirmPreview(replaceConflicts = false)
            advanceUntilIdle()
            assertEquals(1, store.writes)
            assertEquals(3, store.list("user").size)

            viewModel.beginAdd()
            viewModel.edit(
                ScheduleEditor(
                    title = "Đọc sách",
                    start = "21:00",
                    end = "02:00",
                    weekdaysMask = ScheduleWeekday.MONDAY.bit,
                ),
            )
            viewModel.saveEditor()
            advanceUntilIdle()
            assertEquals(1, store.writes)
            assertTrue(store.list("user").none { it.title == "Đọc sách" })
            assertEquals("window", viewModel.state.value.editor?.error)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun malformedDraft_isRejectedBeforeAWrite() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val store = MemoryScheduleRepository()
            val viewModel = model(store, oversizedInterpreter())
            advanceUntilIdle()
            viewModel.setPhrase("something vague")
            viewModel.interpret()
            viewModel.acceptPhraseConsent()
            advanceUntilIdle()
            assertEquals("json", viewModel.state.value.message)
            assertEquals(0, store.writes)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun datedOrOutsidePreview_doesNotWrite() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val store = MemoryScheduleRepository()
            val existing = ScheduleInterval(
                id = "kept",
                title = "Ca đêm",
                category = ScheduleCategory.REST,
                weekdaysMask = ScheduleWeekday.MONDAY.bit,
                startMinute = 22 * 60,
                endMinute = 23 * 60,
            )
            store.save("user", existing)
            val before = store.writes
            val viewModel = model(store, outsideInterpreter())
            advanceUntilIdle()
            assertEquals("Ca đêm", viewModel.state.value.rules.single().title)
            viewModel.openAi()
            viewModel.setPhrase("đêm muộn")
            viewModel.interpret()
            viewModel.acceptPhraseConsent()
            advanceUntilIdle()
            viewModel.confirmPreview(replaceConflicts = true)
            advanceUntilIdle()
            assertEquals(before, store.writes)
            assertEquals("window", viewModel.state.value.message)
            assertEquals(listOf("Ca đêm"), store.list("user").map { it.title })

            val datedStore = MemoryScheduleRepository()
            val datedModel = model(datedStore, datedInterpreter())
            advanceUntilIdle()
            datedModel.setPhrase("một ngày")
            datedModel.interpret()
            datedModel.acceptPhraseConsent()
            advanceUntilIdle()
            datedModel.confirmPreview(replaceConflicts = false)
            advanceUntilIdle()
            assertEquals(0, datedStore.writes)
            assertEquals("dated", datedModel.state.value.message)
            assertTrue(datedStore.list("user").isEmpty())
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun fixedTime() = TimeEnvironment(
        clock = object : Clock {
            override fun now(): Instant = Instant.parse("2026-11-11T00:00:00Z")
        },
        timeZoneProvider = TimeZoneProvider { TimeZone.of("Asia/Saigon") },
    )

    private fun model(
        store: MemoryScheduleRepository,
        interpreter: ScheduleInterpreter,
    ) = ScheduleViewModel(
        { "user" },
        store,
        interpreter,
        fixedTime(),
        interpretationAvailable = true,
    )

    private fun failingInterpreter() = object : ScheduleInterpreter {
        override suspend fun interpret(text: String) = InterpretOutcome.Failed("offline")
    }

    private fun oversizedInterpreter() = object : ScheduleInterpreter {
        override suspend fun interpret(text: String) = InterpretOutcome.Failed("json")
    }

    private fun outsideInterpreter() = object : ScheduleInterpreter {
        override suspend fun interpret(text: String) = InterpretOutcome.Draft(
            listOf(
                ScheduleInterval(
                    title = "Khuya",
                    category = ScheduleCategory.REST,
                    weekdaysMask = ScheduleWeekday.MONDAY.bit,
                    startMinute = 22 * 60,
                    endMinute = 23 * 60,
                ),
            ),
            null,
        )
    }

    private fun datedInterpreter() = object : ScheduleInterpreter {
        override suspend fun interpret(text: String) = InterpretOutcome.Draft(
            listOf(
                ScheduleInterval(
                    title = "Một buổi",
                    category = ScheduleCategory.STUDY,
                    weekdaysMask = 0,
                    startMinute = 9 * 60,
                    endMinute = 10 * 60,
                    localDate = "2026-03-03",
                ),
            ),
            null,
        )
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
