package co.bitfuse.connecthub.feature.chatdetail

import co.bitfuse.connecthub.chat.FakeChatRepository
import co.bitfuse.connecthub.core.app.AppForegroundState
import co.bitfuse.connecthub.core.testing.MainDispatcherRule
import co.bitfuse.connecthub.domain.model.Message
import co.bitfuse.connecthub.domain.model.MessageStatus
import co.bitfuse.connecthub.domain.usecase.LoadOlderMessagesUseCase
import co.bitfuse.connecthub.domain.usecase.MarkConversationReadUseCase
import co.bitfuse.connecthub.domain.usecase.ObserveConversationUseCase
import co.bitfuse.connecthub.domain.usecase.ObserveMessagesUseCase
import co.bitfuse.connecthub.domain.usecase.ObserveTypingUseCase
import co.bitfuse.connecthub.domain.usecase.RefreshMessagesUseCase
import co.bitfuse.connecthub.domain.usecase.RetryMessageUseCase
import co.bitfuse.connecthub.domain.usecase.SendMessageUseCase
import co.bitfuse.connecthub.domain.usecase.SendTypingUseCase
import co.bitfuse.connecthub.domain.usecase.SetConversationMutedUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChatDetailViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val foreground = AppForegroundState()

    @Test
    fun `load observes messages and the participant, and refreshes`() = runTest {
        val repository = FakeChatRepository()
        val viewModel = viewModel(repository)

        viewModel.load("conversation-1")
        advanceUntilIdle()

        assertEquals("conversation-1", repository.refreshedMessagesFor)
        assertEquals(listOf("message-1"), viewModel.uiState.value.messages.map { it.id })
        assertEquals("Maya Chen", viewModel.uiState.value.participantName)
    }

    @Test
    fun `visible chat is open (no banner) and gets marked read`() = runTest {
        val repository = FakeChatRepository()
        val viewModel = viewModel(repository)
        viewModel.load("conversation-1")
        advanceUntilIdle()

        viewModel.onVisible("conversation-1")
        advanceUntilIdle()
        assertEquals("conversation-1", foreground.openConversationId.value)
        assertEquals("conversation-1", repository.markedRead)

        viewModel.onHidden("conversation-1")
        assertNull(foreground.openConversationId.value)
    }

    @Test
    fun `visible BEFORE load (the real Compose order) still opens the chat and marks it read`() = runTest {
        val repository = FakeChatRepository()
        val viewModel = viewModel(repository)

        viewModel.onVisible("conversation-1") // LifecycleStartEffect runs first
        viewModel.load("conversation-1")      // then the LaunchedEffect
        advanceUntilIdle()

        assertEquals("conversation-1", foreground.openConversationId.value)
        assertEquals("conversation-1", repository.markedRead)
        assertEquals("conversation-1", repository.refreshedMessagesFor)
    }

    @Test
    fun `send clears the draft and stops typing`() = runTest {
        val repository = FakeChatRepository()
        val viewModel = viewModel(repository)
        viewModel.load("conversation-1")
        advanceUntilIdle()

        viewModel.onDraftChange("  hello  ")
        viewModel.send()
        advanceUntilIdle()

        assertEquals("hello", repository.sentText)
        assertEquals("", viewModel.uiState.value.draft)
        assertEquals(listOf(true, false), repository.typingSent)
        assertEquals(listOf("message-1", "sent-message"), viewModel.uiState.value.messages.map { it.id })
    }

    @Test
    fun `the other person typing shows`() = runTest {
        val repository = FakeChatRepository()
        val viewModel = viewModel(repository)
        viewModel.load("conversation-1")
        repository.typing.value = true
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isTyping)
    }

    @Test
    fun `receipts - sending, sent, delivered, seen, failed`() {
        val conversation = FakeChatRepository.sampleConversation().copy(theirDeliveredSeq = 3, theirReadSeq = 2)
        fun mine(seq: Long?, status: MessageStatus = MessageStatus.Sent) = Message(
            id = "m$seq$status", conversationId = "c", senderId = "me", text = "x", createdAt = 0, isMine = true,
            seq = seq, status = status,
        )
        val receipts = listOf(
            mine(2), mine(3), mine(4), mine(null, MessageStatus.Sending), mine(null, MessageStatus.Failed),
        ).toUiModels(conversation).map { it.receipt }

        assertEquals(listOf(Receipt.Seen, Receipt.Delivered, Receipt.Sent, Receipt.Sending, Receipt.Failed), receipts)
    }

    private fun viewModel(repository: FakeChatRepository): ChatDetailViewModel {
        return ChatDetailViewModel(
            observeMessagesUseCase = ObserveMessagesUseCase(repository),
            refreshMessagesUseCase = RefreshMessagesUseCase(repository),
            sendMessageUseCase = SendMessageUseCase(repository),
            observeConversationUseCase = ObserveConversationUseCase(repository),
            observeTypingUseCase = ObserveTypingUseCase(repository),
            sendTypingUseCase = SendTypingUseCase(repository),
            markConversationReadUseCase = MarkConversationReadUseCase(repository),
            retryMessageUseCase = RetryMessageUseCase(repository),
            loadOlderMessagesUseCase = LoadOlderMessagesUseCase(repository),
            setConversationMutedUseCase = SetConversationMutedUseCase(repository),
            foregroundState = foreground,
        )
    }
}
