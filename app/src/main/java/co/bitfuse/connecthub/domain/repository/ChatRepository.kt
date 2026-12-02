package co.bitfuse.connecthub.domain.repository

import co.bitfuse.connecthub.domain.model.Conversation
import co.bitfuse.connecthub.domain.model.Message
import kotlinx.coroutines.flow.Flow

/**
 * Chat (step 8B): REST for the list, history and catch-up; the SOCKET for
 * live sending, receiving, receipts and typing (core/chat/ChatConnection).
 */
interface ChatRepository {
    fun observeConversations(): Flow<List<Conversation>>

    suspend fun refreshConversations()

    fun observeConversation(conversationId: String): Flow<Conversation?>

    fun observeMessages(conversationId: String): Flow<List<Message>>

    /** The newest page the first time; afterwards only what's new (catch-up by seq). */
    suspend fun refreshMessages(conversationId: String)

    /** Scrolling up: the page before the oldest on screen. Returns false at the beginning. */
    suspend fun loadOlderMessages(conversationId: String): Boolean

    /** Stored at once as "sending", then sent over the socket (REST while it's down). */
    suspend fun sendMessage(conversationId: String, text: String)

    suspend fun retryMessage(clientMessageId: String)

    /** Everything up to the newest message was seen (the chat is open). */
    suspend fun markRead(conversationId: String)

    /** Find or create the chat with this person; returns its id. */
    suspend fun openConversationWith(userId: String): String

    suspend fun setMuted(conversationId: String, muted: Boolean)

    /** "Sara is typing..." (the server never stores it; it fades after a few seconds). */
    fun observeTyping(conversationId: String): Flow<Boolean>

    fun sendTyping(conversationId: String, isTyping: Boolean)

    /** Chats with something unread (the badge). */
    fun observeUnreadChats(): Flow<Int>
}
