package co.bitfuse.connecthub.chat

import kotlinx.coroutines.flow.map
import co.bitfuse.connecthub.domain.model.Conversation
import co.bitfuse.connecthub.domain.model.Message
import co.bitfuse.connecthub.domain.model.User
import co.bitfuse.connecthub.domain.repository.ChatRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeChatRepository(
    initialConversations: List<Conversation> = listOf(sampleConversation()),
    initialMessages: List<Message> = listOf(sampleMessage()),
) : ChatRepository {
    private val conversations = MutableStateFlow(initialConversations)
    private val messages = MutableStateFlow(initialMessages)
    var refreshedConversations = false
    var refreshedMessagesFor: String? = null
    var sentText: String? = null
    var markedRead: String? = null
    var retried: String? = null
    val typingSent = mutableListOf<Boolean>()
    val typing = MutableStateFlow(false)
    var openedWith: String? = null
    var mutedTo: Boolean? = null

    override fun observeConversations(): Flow<List<Conversation>> = conversations

    override suspend fun refreshConversations() {
        refreshedConversations = true
    }

    override fun observeMessages(conversationId: String): Flow<List<Message>> = messages

    override suspend fun refreshMessages(conversationId: String) {
        refreshedMessagesFor = conversationId
    }

    override suspend fun sendMessage(conversationId: String, text: String) {
        sentText = text
        messages.value = messages.value + Message(
            id = "sent-message",
            conversationId = conversationId,
            senderId = "user-alex",
            text = text,
            createdAt = 2_000L,
            isMine = true,
            seq = 2,
        )
    }

    override fun observeConversation(conversationId: String): Flow<Conversation?> =
        conversations.map { all -> all.firstOrNull { it.id == conversationId } }

    override suspend fun loadOlderMessages(conversationId: String): Boolean = false

    override suspend fun retryMessage(clientMessageId: String) {
        retried = clientMessageId
    }

    override suspend fun markRead(conversationId: String) {
        markedRead = conversationId
        conversations.value = conversations.value.map { if (it.id == conversationId) it.copy(unreadCount = 0) else it }
    }

    override suspend fun openConversationWith(userId: String): String {
        openedWith = userId
        return "conversation-with-$userId"
    }

    override suspend fun setMuted(conversationId: String, muted: Boolean) {
        mutedTo = muted
        conversations.value = conversations.value.map { if (it.id == conversationId) it.copy(muted = muted) else it }
    }

    override fun observeTyping(conversationId: String): Flow<Boolean> = typing

    override fun sendTyping(conversationId: String, isTyping: Boolean) {
        typingSent += isTyping
    }

    override fun observeUnreadChats(): Flow<Int> = conversations.map { all -> all.count { it.unreadCount > 0 } }

    companion object {
        fun sampleUser(): User = User(
            id = "user-maya",
            name = "Maya Chen",
            avatarUrl = "",
            bio = "Android Engineer",
            followersCount = 10,
            followingCount = 4,
        )

        fun sampleConversation(id: String = "conversation-1"): Conversation = Conversation(
            id = id,
            participant = sampleUser(),
            lastMessage = "Can you review this?",
            unreadCount = 1,
            updatedAt = 1_000L,
        )

        fun sampleMessage(id: String = "message-1"): Message = Message(
            id = id,
            conversationId = "conversation-1",
            senderId = "user-maya",
            text = "Can you review this?",
            createdAt = 1_000L,
            isMine = false,
            seq = 1,
        )
    }
}
