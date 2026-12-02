package co.bitfuse.connecthub.data.chat

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatDao {
    // ------------------------------------------------------------ conversations

    @Query("SELECT * FROM conversations ORDER BY lastActivityAt DESC")
    fun observeConversations(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE id = :conversationId LIMIT 1")
    fun observeConversation(conversationId: String): Flow<ConversationEntity?>

    @Query("SELECT * FROM conversations WHERE id = :conversationId LIMIT 1")
    suspend fun getConversation(conversationId: String): ConversationEntity?

    @Query("SELECT COUNT(*) FROM conversations WHERE unreadCount > 0")
    fun observeUnreadChats(): Flow<Int>

    /** @Upsert, not REPLACE: REPLACE would DELETE the row and CASCADE its messages (and the outbox) away. */
    @Upsert
    suspend fun upsertConversations(conversations: List<ConversationEntity>)

    @Upsert
    suspend fun upsertConversation(conversation: ConversationEntity)

    @Query("UPDATE conversations SET theirDeliveredSeq = MAX(theirDeliveredSeq, :delivered), theirReadSeq = MAX(theirReadSeq, :read) WHERE id = :conversationId")
    suspend fun updateTheirReceipts(conversationId: String, delivered: Long, read: Long)

    @Query("UPDATE conversations SET unreadCount = 0 WHERE id = :conversationId AND lastSeq <= :readSeq")
    suspend fun markReadUpTo(conversationId: String, readSeq: Long)

    /** A newer message moved the chat: its preview, its place in the list, and (not mine, not open) its unread count. */
    @Query(
        """
        UPDATE conversations SET lastMessageText = :text, lastMessageIsMine = :isMine, lastSeq = :seq,
            lastActivityAt = MAX(lastActivityAt, :at), unreadCount = unreadCount + :unreadDelta
        WHERE id = :conversationId AND lastSeq < :seq
        """,
    )
    suspend fun updatePreview(conversationId: String, text: String, isMine: Boolean, seq: Long, at: Long, unreadDelta: Int)

    @Query("DELETE FROM conversations WHERE id NOT IN (:keepIds)")
    suspend fun deleteConversationsNotIn(keepIds: List<String>)

    @Query("UPDATE conversations SET muted = :muted WHERE id = :conversationId")
    suspend fun setMuted(conversationId: String, muted: Boolean)

    // ------------------------------------------------------------ messages

    /** Numbered messages in seq order, then the ones still on their way (seq null) in the order typed. */
    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY seq IS NULL, seq, createdAt")
    fun observeMessages(conversationId: String): Flow<List<MessageEntity>>

    @Query("SELECT MAX(seq) FROM messages WHERE conversationId = :conversationId")
    suspend fun newestSeq(conversationId: String): Long?

    @Query("SELECT MIN(seq) FROM messages WHERE conversationId = :conversationId")
    suspend fun oldestSeq(conversationId: String): Long?

    @Query("SELECT * FROM messages WHERE clientMessageId = :clientMessageId LIMIT 1")
    suspend fun byClientId(clientMessageId: String): MessageEntity?

    @Query("SELECT * FROM messages WHERE status != 'SENT' ORDER BY createdAt")
    suspend fun outbox(): List<MessageEntity>

    @Upsert
    suspend fun upsertMessage(message: MessageEntity)

    @Query("DELETE FROM messages WHERE clientMessageId = :clientMessageId AND id != :keepId")
    suspend fun deleteOtherCopies(clientMessageId: String, keepId: String)

    @Query("UPDATE messages SET status = :status WHERE clientMessageId = :clientMessageId AND status != 'SENT'")
    suspend fun setStatus(clientMessageId: String, status: String)

    /**
     * A message the SERVER knows (ack, REST answer, message:new, history):
     * replaces the local "sending" copy with the same clientMessageId.
     */
    @Transaction
    suspend fun storeServerMessages(messages: List<MessageEntity>) {
        for (message in messages) {
            deleteOtherCopies(message.clientMessageId, keepId = message.id)
            upsertMessage(message)
        }
    }
}
