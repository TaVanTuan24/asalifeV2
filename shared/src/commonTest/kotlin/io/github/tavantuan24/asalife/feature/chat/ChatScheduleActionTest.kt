package io.github.tavantuan24.asalife.feature.chat

import io.github.tavantuan24.asalife.data.remote.ChatActionDto
import io.github.tavantuan24.asalife.data.remote.ChatReplyDto
import io.github.tavantuan24.asalife.domain.schedule.InterpretOutcome
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterpreter
import io.github.tavantuan24.asalife.data.remote.toChatMessageOrNull
import io.github.tavantuan24.asalife.data.remote.toChatRequest
import io.github.tavantuan24.asalife.domain.chat.ChatActionApplier
import io.github.tavantuan24.asalife.domain.chat.ChatActionCard
import io.github.tavantuan24.asalife.domain.chat.ChatActionOutcome
import io.github.tavantuan24.asalife.domain.chat.ChatScheduleAction
import io.github.tavantuan24.asalife.domain.chat.chatActionCard
import io.github.tavantuan24.asalife.domain.chat.chatScheduleRefs
import io.github.tavantuan24.asalife.domain.chat.resolveChatScheduleAction
import io.github.tavantuan24.asalife.domain.repository.MemoryScheduleRepository
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.time.TimeZoneProvider
import io.github.tavantuan24.asalife.domain.usecase.RescheduleAllAlarmsUseCase
import io.github.tavantuan24.asalife.feature.alarm.FakeAlarmRepository
import io.github.tavantuan24.asalife.feature.alarm.FakePermissions
import io.github.tavantuan24.asalife.feature.alarm.NoScheduler
import io.github.tavantuan24.asalife.feature.schedule.ScheduleViewModel
import io.github.tavantuan24.asalife.platform.CompanionContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

@OptIn(ExperimentalCoroutinesApi::class)
class ChatScheduleActionTest {
    // Monday and Wednesday, 08:30–12:00.
    private val work = ScheduleInterval(id = "rule-1", title = "Làm việc", category = ScheduleCategory.WORK, weekdaysMask = 1 or 4, startMinute = 510, endMinute = 720)
    private val dated = ScheduleInterval(id = "rule-2", title = "Khám", category = ScheduleCategory.HEALTH, startMinute = 600, endMinute = 660, localDate = "2026-12-02")

    @Test
    fun onlyWeeklyBlocksAreSent_byRefNotId() {
        val refs = chatScheduleRefs(listOf(dated, work))
        assertEquals(listOf("s1"), refs.map { it.ref }, "a dated row is not part of the week grid")
        val request = context.copy(schedule = refs).toChatRequest("install-0001", "dời lịch")
        val sent = request.schedule!!.single()
        assertEquals(listOf("s1", "Làm việc", "WORK", listOf("MONDAY", "WEDNESDAY"), "08:30", "12:00"), listOf(sent.ref, sent.title, sent.category, sent.days, sent.start, sent.end))
        assertTrue("rule-1" !in request.toString(), "the id stays on the phone")
    }

    @Test
    fun actionsResolveOnlyWhenTheEditorWouldAcceptThem() {
        val refs = chatScheduleRefs(listOf(work))
        fun resolve(type: String, ref: String? = null, title: String? = null, category: String? = null, days: List<String>? = null, start: String? = null, end: String? = null, date: String? = null) =
            resolveChatScheduleAction(type, ref, title, category, days, start, end, date, refs)
        val gym = resolve("schedule.add", title = "Gym", category = "HEALTH", days = listOf("TUESDAY"), start = "18:00", end = "19:00")
        assertEquals(ScheduleInterval(title = "Gym", category = ScheduleCategory.HEALTH, weekdaysMask = 2, startMinute = 1080, endMinute = 1140), (gym as ChatScheduleAction.Add).block)
        val moved = resolve("schedule.update", ref = "s1", start = "09:00", end = "12:30") as ChatScheduleAction.Update
        assertEquals(work.copy(startMinute = 540, endMinute = 750), moved.block)
        assertEquals(ChatScheduleAction.Skip(refs.single(), LocalDate(2026, 12, 7)), resolve("schedule.skip", ref = "s1", date = "2026-12-07"))
        assertEquals(ChatScheduleAction.Delete(refs.single()), resolve("schedule.delete", ref = "s1"))
        assertNull(resolve("schedule.add", title = "Chạy", category = "HEALTH", days = listOf("MONDAY"), start = "05:30", end = "06:30"), "outside 07:00–22:00")
        assertNull(resolve("schedule.add", title = "Gym", category = "HEALTH", days = emptyList(), start = "18:00", end = "19:00"), "no day")
        assertNull(resolve("schedule.update", ref = "s1", start = "08:30"), "no change")
        assertNull(resolve("schedule.update", ref = "s1", end = "08:00"), "end before start")
        assertNull(resolve("schedule.update", ref = "s9", start = "09:00"), "unknown ref")
        assertNull(resolve("schedule.skip", ref = "s1", date = "2026-12-08"), "the block is not on that Tuesday")
        assertNull(resolve("schedule.add", title = "Gym", category = "SPORT", days = listOf("MONDAY"), start = "18:00", end = "19:00"), "unknown category")

        val reply = ChatReplyDto("r1", "assistant", "Dời nha", 1L, ChatActionDto(type = "schedule.update", ref = "s1", start = "09:00", end = "12:30"))
        assertEquals(moved, reply.toChatMessageOrNull(schedule = refs)!!.action)
        assertNull(reply.toChatMessageOrNull()!!.action, "an action on a block that was not sent is dropped")
    }

    @Test
    fun theCardSaysWhatWillBeSaved() {
        val ref = chatScheduleRefs(listOf(work)).single()
        assertEquals("Thêm vào lịch", chatActionCard(ChatScheduleAction.Add(work.copy(id = ""))).title)
        val moved = chatActionCard(ChatScheduleAction.Update(ref, work.copy(startMinute = 540)))
        assertEquals("Sửa lịch", moved.title)
        assertEquals("08:30–12:00 · T2, T4 · Làm việc (Công việc) → 09:00–12:00 · T2, T4 · Làm việc (Công việc)", moved.detail)
        assertEquals("Xoá khỏi lịch", chatActionCard(ChatScheduleAction.Delete(ref)).title)
        val skip = chatActionCard(ChatScheduleAction.Skip(ref, LocalDate(2026, 12, 7)))
        assertEquals("Nghỉ một buổi" to "T2 07/12 · 08:30–12:00 · Làm việc", skip.title to skip.detail)
        assertEquals("09:00–12:00" to "08:30–12:00", moved.time to moved.previousTime)
        assertEquals("T2 07/12 · Làm việc", skip.meta)
        assertEquals(ChatActionCard.Kind.SCHEDULE, skip.kind)
    }

    @Test
    fun luuSavesThroughTheScheduleRepository() = runTest {
        val store = MemoryScheduleRepository()
        val alarms = FakeAlarmRepository()
        val applier = ChatActionApplier(alarms, RescheduleAllAlarmsUseCase(alarms, NoScheduler), NoScheduler, FakePermissions(), store, userId = { "user" })
        assertEquals(ChatActionOutcome.SAVED, applier.apply(ChatScheduleAction.Add(work.copy(id = ""))))
        val saved = store.list("user").single()
        assertTrue(saved.id.isNotBlank())
        val ref = chatScheduleRefs(store.list("user")).single()
        assertEquals(ChatActionOutcome.SAVED, applier.apply(ChatScheduleAction.Update(ref, ref.interval.copy(startMinute = 540))))
        assertEquals(540, store.list("user").single().startMinute)
        assertEquals(ChatActionOutcome.SAVED, applier.apply(ChatScheduleAction.Skip(ref, LocalDate(2026, 12, 7))))
        assertEquals(setOf("2026-12-07"), store.list("user").single().exceptionDates)
        assertEquals(ChatActionOutcome.SAVED, applier.apply(ChatScheduleAction.Delete(ref)))
        assertTrue(store.list("user").isEmpty())
        assertEquals(ChatActionOutcome.GONE, applier.apply(ChatScheduleAction.Skip(ref, LocalDate(2026, 12, 7))))
        store.failNext = true
        assertEquals(ChatActionOutcome.FAILED, applier.apply(ChatScheduleAction.Add(work.copy(id = ""))))
    }

    @Test
    fun suaOpensTheEditorFilledButUnsaved() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val store = MemoryScheduleRepository()
            store.save("user", work)
            val writes = store.writes
            val viewModel = ScheduleViewModel(
                { "user" },
                store,
                object : ScheduleInterpreter {
                    override suspend fun interpret(text: String) = InterpretOutcome.Failed("offline")
                },
                TimeEnvironment(
                    clock = object : Clock {
                        override fun now(): Instant = Instant.parse("2026-12-01T00:00:00Z")
                    },
                    timeZoneProvider = TimeZoneProvider { TimeZone.of("Asia/Saigon") },
                ),
            )
            advanceUntilIdle()
            val ref = chatScheduleRefs(store.list("user")).single()
            viewModel.editFromChat(ChatScheduleAction.Update(ref, work.copy(startMinute = 540, title = "Làm sớm")))
            val editor = viewModel.state.value.editor!!
            assertEquals(listOf("rule-1", "Làm sớm", "09:00", "12:00"), listOf(editor.id, editor.title, editor.start, editor.end))
            viewModel.dismissEditor()
            viewModel.editFromChat(ChatScheduleAction.Add(ScheduleInterval(title = "Gym", category = ScheduleCategory.HEALTH, weekdaysMask = 2, startMinute = 1080, endMinute = 1140)))
            val added = viewModel.state.value.editor!!
            assertTrue(added.creating)
            assertEquals(listOf("Gym", "18:00", "19:00"), listOf(added.title, added.start, added.end))
            assertEquals(2, added.weekdaysMask)
            advanceUntilIdle()
            assertEquals(writes, store.writes, "opening the editor saves nothing")
        } finally {
            Dispatchers.resetMain()
        }
    }

    private val context = CompanionContext(displayName = "Bạn", coinBalance = 0L, equippedAssetKey = null, todaySummary = "")
}
