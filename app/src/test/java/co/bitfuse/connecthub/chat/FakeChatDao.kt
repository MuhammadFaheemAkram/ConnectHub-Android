package co.bitfuse.connecthub.chat

import co.bitfuse.connecthub.data.chat.ChatDao
import co.bitfuse.connecthub.data.chat.ConversationEntity
import co.bitfuse.connecthub.data.chat.MessageEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** ChatDao in memory (step 8B tests), with the same rules as the SQL. */
class FakeChatDao : ChatDao {
    val conversations = MutableStateFlow<Map<String, ConversationEntity>>(emptyMap())
    val messages = MutableStateFlow<Map<String, MessageEntity>>(emptyMap())

    fun messagesOf(id: String) = messages.value.values.filter { it.conversationId == id }
        .sortedWith(compareBy<MessageEntity>({ it.seq == null }, { it.seq ?: 0 }, { it.createdAt }))

    override fun observeConversations(): Flow<List<ConversationEntity>> =
        conversations.map { it.values.sortedByDescending { c -> c.lastActivityAt } }

    override fun observeConversation(conversationId: String): Flow<ConversationEntity?> = conversations.map { it[conversationId] }

    override suspend fun getConversation(conversationId: String): ConversationEntity? = conversations.value[conversationId]

    override fun observeUnreadChats(): Flow<Int> = conversations.map { all -> all.values.count { it.unreadCount > 0 } }

    override suspend fun upsertConversations(conversations: List<ConversationEntity>) {
        this.conversations.value = this.conversations.value + conversations.associateBy { it.id }
    }

    override suspend fun upsertConversation(conversation: ConversationEntity) = upsertConversations(listOf(conversation))

    override suspend fun updateTheirReceipts(conversationId: String, delivered: Long, read: Long) {
        val c = conversations.value[conversationId] ?: return
        upsertConversation(c.copy(theirDeliveredSeq = maxOf(c.theirDeliveredSeq, delivered), theirReadSeq = maxOf(c.theirReadSeq, read)))
    }

    override suspend fun markReadUpTo(conversationId: String, readSeq: Long) {
        val c = conversations.value[conversationId] ?: return
        if (c.lastSeq <= readSeq) upsertConversation(c.copy(unreadCount = 0))
    }

    override suspend fun updatePreview(conversationId: String, text: String, isMine: Boolean, seq: Long, at: Long, unreadDelta: Int) {
        val c = conversations.value[conversationId] ?: return
        if (c.lastSeq >= seq) return
        upsertConversation(
            c.copy(
                lastMessageText = text, lastMessageIsMine = isMine, lastSeq = seq,
                lastActivityAt = maxOf(c.lastActivityAt, at), unreadCount = c.unreadCount + unreadDelta,
            ),
        )
    }

    override suspend fun deleteConversationsNotIn(keepIds: List<String>) {
        conversations.value = conversations.value.filterKeys { it in keepIds }
        messages.value = messages.value.filterValues { it.conversationId in keepIds } // CASCADE
    }

    override suspend fun setMuted(conversationId: String, muted: Boolean) {
        val c = conversations.value[conversationId] ?: return
        upsertConversation(c.copy(muted = muted))
    }

    override fun observeMessages(conversationId: String): Flow<List<MessageEntity>> = messages.map { messagesOf(conversationId) }

    override suspend fun newestSeq(conversationId: String): Long? = messagesOf(conversationId).mapNotNull { it.seq }.maxOrNull()

    override suspend fun oldestSeq(conversationId: String): Long? = messagesOf(conversationId).mapNotNull { it.seq }.minOrNull()

    override suspend fun byClientId(clientMessageId: String): MessageEntity? =
        messages.value.values.firstOrNull { it.clientMessageId == clientMessageId }

    override suspend fun outbox(): List<MessageEntity> =
        messages.value.values.filter { it.status != MessageEntity.SENT }.sortedBy { it.createdAt }

    override suspend fun upsertMessage(message: MessageEntity) {
        messages.value = messages.value + (message.id to message)
    }

    override suspend fun deleteOtherCopies(clientMessageId: String, keepId: String) {
        messages.value = messages.value.filterValues { !(it.clientMessageId == clientMessageId && it.id != keepId) }
    }

    override suspend fun setStatus(clientMessageId: String, status: String) {
        val m = byClientId(clientMessageId) ?: return
        if (m.status != MessageEntity.SENT) upsertMessage(m.copy(status = status))
    }
}
