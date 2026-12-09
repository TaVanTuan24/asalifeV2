package io.github.tavantuan24.asalife.feature.chat

import io.github.tavantuan24.asalife.data.remote.ChatActionDto
import io.github.tavantuan24.asalife.domain.chat.ChatContextLoader
import io.github.tavantuan24.asalife.data.remote.ChatReplyDto
import io.github.tavantuan24.asalife.data.remote.toChatMessageOrNull
import io.github.tavantuan24.asalife.data.remote.toChatRequest
import io.github.tavantuan24.asalife.domain.repository.MemoryChatHistoryStore
import io.github.tavantuan24.asalife.domain.chat.ChatActionApplier
import io.github.tavantuan24.asalife.domain.chat.ChatActionOutcome
import io.github.tavantuan24.asalife.domain.chat.ChatAlarmAction
import io.github.tavantuan24.asalife.domain.chat.ChatAlarmRef
import io.github.tavantuan24.asalife.domain.chat.chatAlarmCard
import io.github.tavantuan24.asalife.domain.chat.chatAlarmRefs
import io.github.tavantuan24.asalife.domain.chat.resolveChatAlarmAction
import io.github.tavantuan24.asalife.domain.model.AlarmDraft
import io.github.tavantuan24.asalife.domain.repository.CHAT_CONSENT_VERSION
import io.github.tavantuan24.asalife.domain.repository.ChatPreferences
import io.github.tavantuan24.asalife.domain.usecase.RescheduleAllAlarmsUseCase
import io.github.tavantuan24.asalife.feature.alarm.FakeAlarmRepository
import io.github.tavantuan24.asalife.feature.alarm.FakePermissions
import io.github.tavantuan24.asalife.feature.alarm.NoScheduler
import io.github.tavantuan24.asalife.feature.alarm.sampleAlarm
import io.github.tavantuan24.asalife.platform.AlarmPermissionSnapshot
import io.github.tavantuan24.asalife.platform.ChatMessage
import io.github.tavantuan24.asalife.platform.ChatResult
import io.github.tavantuan24.asalife.platform.CompanionChatGateway
import io.github.tavantuan24.asalife.platform.CompanionContext
import io.github.tavantuan24.asalife.platform.SpeechEngine
import io.github.tavantuan24.asalife.platform.SpeechResult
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

@OptIn(ExperimentalCoroutinesApi::class)
class ChatAlarmActionTest {
    private val wake = ChatAlarmRef("a1", "alarm-1", "Dậy đi làm", 6, 30, 31, enabled = true)

    @Test
    fun serverActionsResolveOnlyAgainstTheAlarmsSent() {
        fun resolve(type: String, ref: String? = null, time: String? = null, days: List<String>? = null, label: String? = null, enabled: Boolean? = null) =
            resolveChatAlarmAction(type, ref, time, days, label, enabled, listOf(wake))
        assertEquals(ChatAlarmAction.Create("Uống thuốc", 14, 0, 0), resolve("alarm.create", time = "14:00", days = emptyList(), label = "Uống thuốc"))
        assertEquals(ChatAlarmAction.Create("Báo thức", 7, 5, 1 or 64), resolve("alarm.create", time = "07:05", days = listOf("MONDAY", "SUNDAY")))
        assertEquals(wake.let { ChatAlarmAction.Update(it, it.label, 7, 0, 31, true) }, resolve("alarm.update", ref = "a1", time = "07:00"))
        assertEquals(ChatAlarmAction.Delete(wake), resolve("alarm.delete", ref = "a1"))
        assertNull(resolve("alarm.update", ref = "a2", time = "07:00"), "unknown ref")
        assertNull(resolve("alarm.update", ref = "a1", time = "06:30"), "no change")
        assertNull(resolve("alarm.create", time = "7:00"), "bad time")
        assertNull(resolve("alarm.create", time = "07:00", days = listOf("MON")), "bad day")
        assertNull(resolve("schedule.add"), "not an alarm action")
    }

    @Test
    fun theCardIsWrittenFromWhatWillBeSaved() {
        assertEquals("Báo thức mới", chatAlarmCard(ChatAlarmAction.Create("Uống thuốc", 14, 0, 0)).title)
        assertEquals("14:00 · Một lần · Uống thuốc", chatAlarmCard(ChatAlarmAction.Create("Uống thuốc", 14, 0, 0)).detail)
        val moved = chatAlarmCard(ChatAlarmAction.Update(wake, wake.label, 7, 0, 31, true))
        assertEquals("Sửa báo thức", moved.title)
        assertEquals("06:30 · T2, T3, T4, T5, T6 · Dậy đi làm → 07:00 · T2, T3, T4, T5, T6 · Dậy đi làm", moved.detail)
        assertEquals("Tắt báo thức", chatAlarmCard(ChatAlarmAction.Update(wake, wake.label, 6, 30, 31, false)).title)
        assertEquals("Xoá báo thức", chatAlarmCard(ChatAlarmAction.Delete(wake)).title)
    }

    @Test
    fun theCardLaysOutTheBigTimeAndWhatChanged() {
        val created = chatAlarmCard(ChatAlarmAction.Create("Uống thuốc", 14, 0, 0))
        assertEquals(Triple("14:00", null, "Một lần · Uống thuốc"), Triple(created.time, created.previousTime, created.meta))
        val moved = chatAlarmCard(ChatAlarmAction.Update(wake, wake.label, 7, 0, 31, true))
        assertEquals(Triple("07:00", "06:30", "T2, T3, T4, T5, T6 · Dậy đi làm"), Triple(moved.time, moved.previousTime, moved.meta))
        val renamed = chatAlarmCard(ChatAlarmAction.Update(wake, "Dậy sớm", 6, 30, 31, true))
        assertEquals(null, renamed.previousTime, "same time: no old time")
        assertEquals("T2, T3, T4, T5, T6 · Dậy đi làm → T2, T3, T4, T5, T6 · Dậy sớm", renamed.meta)
        assertEquals(true, chatAlarmCard(ChatAlarmAction.Delete(wake)).destructive)
        assertEquals(false, created.destructive)
    }

    @Test
    fun theWireSendsRefsNotIdsAndReadsTheActionBack() {
        val refs = chatAlarmRefs(listOf(sampleAlarm("alarm-1", AlarmDraft(id = "alarm-1", label = "Dậy", hour = 6, minute = 30, weekdays = 1 or 16))))
        val request = context.copy(alarms = refs).toChatRequest("install-0001", "dời báo thức")
        val sent = request.alarms!!.single()
        assertEquals("a1", sent.ref)
        assertEquals("06:30", sent.time)
        assertEquals(listOf("MONDAY", "FRIDAY"), sent.days)
        assertTrue("alarm-1" !in request.toString(), "the id stays on the phone")
        val reply = ChatReplyDto("r1", "assistant", "Dời nha", 1L, ChatActionDto(type = "alarm.update", ref = "a1", time = "07:00"))
        assertEquals(ChatAlarmAction.Update(refs.single(), "Dậy", 7, 0, 1 or 16, true), reply.toChatMessageOrNull(refs)!!.action)
        assertNull(reply.toChatMessageOrNull(emptyList())!!.action, "an action on an alarm that was not sent is dropped")
    }

    @Test
    fun applierSavesThroughTheAlarmPathsAndAsksForExactAlarmsFirst() = runTest {
        val repo = FakeAlarmRepository()
        val permissions = FakePermissions()
        val applier = ChatActionApplier(repo, RescheduleAllAlarmsUseCase(repo, NoScheduler), NoScheduler, permissions)
        val create = ChatAlarmAction.Create("Uống thuốc", 14, 0, 0)
        assertEquals(ChatActionOutcome.NEEDS_EXACT_ALARM, applier.apply(create))
        assertEquals(0, repo.upserts)
        permissions.snapshot = AlarmPermissionSnapshot(exactGranted = true)
        assertEquals(ChatActionOutcome.SAVED, applier.apply(create))
        val saved = repo.rows.value.single()
        assertEquals("Uống thuốc" to (14 to 0), saved.label to (saved.hour to saved.minute))
        val ref = chatAlarmRefs(repo.rows.value).single()
        assertEquals(ChatActionOutcome.SAVED, applier.apply(ChatAlarmAction.Update(ref, "Uống thuốc", 15, 0, 0, true)))
        assertEquals(15, repo.rows.value.single().hour)
        assertEquals(2, permissions.notificationRequests, "each Lưu with notifications off asks for them")
        permissions.snapshot = AlarmPermissionSnapshot(exactGranted = true, notificationsEnabled = true)
        assertEquals(ChatActionOutcome.SAVED, applier.apply(ChatAlarmAction.Update(ref, "Uống thuốc", 16, 0, 0, true)))
        assertEquals(2, permissions.notificationRequests)
        assertEquals(ChatActionOutcome.SAVED, applier.apply(ChatAlarmAction.Delete(ref)))
        assertTrue(repo.rows.value.isEmpty())
        assertEquals(ChatActionOutcome.GONE, applier.apply(ChatAlarmAction.Delete(ref)))
    }

    @Test
    fun onlyLuuSavesTheCard_andBoHidesIt() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repo = FakeAlarmRepository()
            val permissions = FakePermissions().apply { snapshot = AlarmPermissionSnapshot(exactGranted = true) }
            val history = MemoryChatHistoryStore(newId = { "install-0001" })
            history.setChatPreferences(ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION))
            var replies = 0
            val gateway = object : CompanionChatGateway {
                override suspend fun reply(messages: List<ChatMessage>, context: CompanionContext): ChatResult {
                    replies += 1
                    return ChatResult.Success(
                        ChatMessage("r$replies", "assistant", "Asa đặt giúp nha", 2L, action = ChatAlarmAction.Create("Uống thuốc", 14, 0, 0)),
                    )
                }
            }
            val viewModel = ChatViewModel(
                history = history,
                contextLoader = ChatContextLoader { context },
                gateway = gateway,
                speech = object : SpeechEngine {
                    override suspend fun speak(text: String): SpeechResult = SpeechResult.Success
                    override fun stop() = Unit
                },
                deleteRemote = { true },
                onlineAvailable = true,
                actions = ChatActionApplier(repo, RescheduleAllAlarmsUseCase(repo, NoScheduler), NoScheduler, permissions),
            )
            advanceUntilIdle()
            viewModel.onDraftChange("nhắc mình uống thuốc lúc 2h chiều")
            viewModel.send()
            advanceUntilIdle()
            val card = viewModel.state.value.lines.last()
            assertTrue(card.action != null)
            assertEquals(0, repo.upserts, "a reply alone saves nothing")
            viewModel.confirmAction(card.id)
            advanceUntilIdle()
            assertEquals(ChatActionState.SAVED, viewModel.state.value.actionStates[card.id])
            assertEquals(1, repo.upserts)
            viewModel.confirmAction(card.id)
            advanceUntilIdle()
            assertEquals(1, repo.upserts, "a saved card takes no second tap")

            viewModel.onDraftChange("thêm cái nữa")
            viewModel.send()
            advanceUntilIdle()
            val second = viewModel.state.value.lines.last()
            viewModel.dismissAction(second.id)
            viewModel.confirmAction(second.id)
            advanceUntilIdle()
            assertEquals(ChatActionState.DISMISSED, viewModel.state.value.actionStates[second.id])
            assertEquals(1, repo.upserts)
        } finally {
            Dispatchers.resetMain()
        }
    }

    private val context = CompanionContext(displayName = "Bạn", coinBalance = 0L, equippedAssetKey = null, todaySummary = "")
}
