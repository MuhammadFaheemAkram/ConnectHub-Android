package co.bitfuse.connecthub.domain.usecase

import co.bitfuse.connecthub.domain.model.Conversation
import co.bitfuse.connecthub.domain.repository.ChatRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/** Step 8B: chat on the server and the socket. */
class ObserveConversationUseCase @Inject constructor(private val chat: ChatRepository) {
    operator fun invoke(conversationId: String): Flow<Conversation?> = chat.observeConversation(conversationId)
}

class OpenConversationUseCase @Inject constructor(private val chat: ChatRepository) {
    suspend operator fun invoke(userId: String): String = chat.openConversationWith(userId)
}

class MarkConversationReadUseCase @Inject constructor(private val chat: ChatRepository) {
    suspend operator fun invoke(conversationId: String) = chat.markRead(conversationId)
}

class RetryMessageUseCase @Inject constructor(private val chat: ChatRepository) {
    suspend operator fun invoke(clientMessageId: String) = chat.retryMessage(clientMessageId)
}

class LoadOlderMessagesUseCase @Inject constructor(private val chat: ChatRepository) {
    suspend operator fun invoke(conversationId: String): Boolean = chat.loadOlderMessages(conversationId)
}

class ObserveTypingUseCase @Inject constructor(private val chat: ChatRepository) {
    operator fun invoke(conversationId: String): Flow<Boolean> = chat.observeTyping(conversationId)
}

class SendTypingUseCase @Inject constructor(private val chat: ChatRepository) {
    operator fun invoke(conversationId: String, isTyping: Boolean) = chat.sendTyping(conversationId, isTyping)
}

class SetConversationMutedUseCase @Inject constructor(private val chat: ChatRepository) {
    suspend operator fun invoke(conversationId: String, muted: Boolean) = chat.setMuted(conversationId, muted)
}

class ObserveUnreadChatsUseCase @Inject constructor(private val chat: ChatRepository) {
    operator fun invoke(): Flow<Int> = chat.observeUnreadChats()
}
