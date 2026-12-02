package co.bitfuse.connecthub.data.chat

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A cached chat (Room v6, step 8B): the API's ConversationResponse for this account. */
@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey val id: String,
    val participantId: String,
    val participantName: String,
    val participantHandle: String,
    val participantAvatarUrl: String?,
    val lastMessageText: String,
    val lastMessageIsMine: Boolean,
    /** The newest message's seq (0 = no messages yet). */
    val lastSeq: Long,
    val unreadCount: Int,
    /** Epoch millis: the list is sorted by it. */
    val lastActivityAt: Long,
    val muted: Boolean,
    val theirDeliveredSeq: Long,
    val theirReadSeq: Long,
)
