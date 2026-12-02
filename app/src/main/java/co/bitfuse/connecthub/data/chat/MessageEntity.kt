package co.bitfuse.connecthub.data.chat

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A chat message in Room (v6, step 8B), INCLUDING the ones not sent yet:
 * the table is also the OUTBOX.
 *
 *   SENDING  written the moment the user taps Send: id "local:<clientMessageId>",
 *            seq null (the server hasn't numbered it), shown with a clock
 *   SENT     the server's ack (or the echo) replaced it: the real id and seq
 *   FAILED   the send was refused or timed out: shown with "Tap to retry"
 *
 * clientMessageId is UNIQUE: the ack, the REST answer and a message:new echo
 * for the same message all land on the same row.
 */
@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["conversationId", "seq"]),
        Index(value = ["clientMessageId"], unique = true),
    ],
)
data class MessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val seq: Long?,
    val senderId: String,
    val clientMessageId: String,
    val text: String,
    val createdAt: Long,
    val isMine: Boolean,
    val status: String,
) {
    companion object {
        const val SENDING = "SENDING"
        const val SENT = "SENT"
        const val FAILED = "FAILED"

        fun localId(clientMessageId: String) = "local:$clientMessageId"
    }
}
