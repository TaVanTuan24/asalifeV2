package io.github.tavantuan24.asalife.feature.chat

import io.github.tavantuan24.asalife.domain.chat.ChatContextLoader
import io.github.tavantuan24.asalife.domain.chat.ChatEmotion
import io.github.tavantuan24.asalife.domain.chat.ChatReaction
import io.github.tavantuan24.asalife.domain.repository.MemoryChatHistoryStore
import io.github.tavantuan24.asalife.platform.ChatMessage
import io.github.tavantuan24.asalife.platform.ChatResult
import io.github.tavantuan24.asalife.platform.CompanionChatGateway
import io.github.tavantuan24.asalife.platform.CompanionContext
import io.github.tavantuan24.asalife.platform.SpeechEngine
import io.github.tavantuan24.asalife.platform.SpeechResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class ChatReactionTest {
    /** Like the system voice: [speak] returns once queued, playback is reported by [isSpeaking]. */
    private class QueuedSpeech : SpeechEngine {
        var speaking = false
        override suspend fun speak(text: String): SpeechResult = SpeechResult.Success
        override fun stop() {
            speaking = false
        }
        override fun isSpeaking(): Boolean = speaking
    }

    private class Replies(vararg replies: ChatMessage) : CompanionChatGateway {
        private val queue = ArrayDeque(replies.toList())
        override suspend fun reply(messages: List<ChatMessage>, context: CompanionContext): ChatResult =
            ChatResult.Success(queue.removeFirst())
    }

    private fun TestScope.model(gateway: CompanionChatGateway, speech: SpeechEngine): ChatViewModel {
        val viewModel = ChatViewModel(
            history = MemoryChatHistoryStore(newId = { "install-0001" }),
            contextLoader = ChatContextLoader { CompanionContext("Bạn", 0L, null, "") },
            gateway = gateway,
            speech = speech,
            deleteRemote = { true },
            onlineAvailable = true,
            clock = { 10L },
        )
        advanceUntilIdle() // only before the first reply: afterwards it would also run out the hold
        return viewModel
    }

    private fun TestScope.send(viewModel: ChatViewModel, text: String) {
        viewModel.onDraftChange(text)
        viewModel.send()
        runCurrent()
    }

    @Test
    fun emotionHoldsWhileSpeaking_thenThreeSecondsOfQuiet() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val speech = QueuedSpeech()
            val viewModel = model(Replies(ChatMessage("a1", "assistant", "Giỏi ghê!", 2L, emotion = ChatEmotion.PROUD)), speech)
            viewModel.setAutoRead(true)
            runCurrent()
            send(viewModel, "mình chạy xong 5km")
            assertEquals(ChatReaction("a1", ChatEmotion.PROUD), viewModel.state.value.reaction)
            speech.speaking = true
            advanceTimeBy(10_000)
            assertEquals(ChatReaction("a1", ChatEmotion.PROUD), viewModel.state.value.reaction)
            speech.speaking = false
            advanceTimeBy(2_500)
            assertEquals(ChatReaction("a1", ChatEmotion.PROUD), viewModel.state.value.reaction)
            advanceTimeBy(1_000)
            assertEquals(null, viewModel.state.value.reaction)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun aVoiceThatNeverEnds_releasesTheFaceAfterTheCap() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val speech = QueuedSpeech()
            val viewModel = model(Replies(ChatMessage("a1", "assistant", "Dạ", 2L, emotion = ChatEmotion.AGREE)), speech)
            send(viewModel, "ok chưa") // a send stops the voice, so it starts (and sticks) after
            speech.speaking = true
            advanceTimeBy(REACTION_MAX_MS - 1_000)
            assertEquals(ChatReaction("a1", ChatEmotion.AGREE), viewModel.state.value.reaction)
            advanceTimeBy(2_000)
            assertEquals(null, viewModel.state.value.reaction)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun aNewerReply_isNotEndedByTheOlderTimer_andAMissingTagIsGuessed() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val viewModel = model(
                Replies(
                    ChatMessage("a1", "assistant", "Haha, buồn cười quá", 2L),
                    ChatMessage("a2", "assistant", "Tiếc ghê", 3L, emotion = ChatEmotion.SAD),
                ),
                QueuedSpeech(),
            )
            send(viewModel, "kể chuyện vui đi")
            assertEquals(ChatReaction("a1", ChatEmotion.LAUGH), viewModel.state.value.reaction)
            advanceTimeBy(2_000)
            send(viewModel, "mình trượt rồi")
            assertEquals(ChatReaction("a2", ChatEmotion.SAD), viewModel.state.value.reaction)
            advanceTimeBy(1_500) // past where the first reply's hold would have ended
            assertEquals(ChatReaction("a2", ChatEmotion.SAD), viewModel.state.value.reaction)
            advanceTimeBy(2_000)
            assertEquals(null, viewModel.state.value.reaction)
        } finally {
            Dispatchers.resetMain()
        }
    }
}
