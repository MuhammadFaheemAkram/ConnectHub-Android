package co.bitfuse.connecthub.core.network.dto

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

/**
 * Chat (step 8B): the same shapes over REST and over the socket.
 *
 * OPTIONAL FIELDS THE SERVER MAY NOT RECEIVE are marked
 * @EncodeDefault(NEVER): left out when null. The server refuses unknown or
 * misplaced fields (extra="forbid"), e.g. "conversationId" in a REST body.
 *
 * Every message has a SEQ: 1, 2, 3... per conversation, given by the server
 * under a lock. The order, "catch up after 41", "delivered up to 57" and
 * "read up to 60" are all seq numbers, never timestamps.
 */
@Serializable
data class MessageDto(
    val id: String,
    val conversationId: String,
    val seq: Long,
    val senderId: String,
    /** The phone's own id for the message: a resend returns the stored message, never a second one. */
    val clientMessageId: String,
    val text: String,
    val createdAt: String,
    val isMine: Boolean = false,
)

@Serializable
data class ConversationDto(
    val id: String,
    val participant: AuthorDto,
    val lastMessage: MessageDto? = null,
    val unreadCount: Int,
    val lastActivityAt: String,
    val muted: Boolean = false,
    /** The other person's positions: ✓✓ up to here, "Seen" up to here. */
    val theirDeliveredSeq: Long = 0,
    val theirReadSeq: Long = 0,
)

@Serializable
data class OpenConversationDto(val userId: String)

@Serializable
data class SendMessageDto(
    val clientMessageId: String,
    val text: String,
    /** Only in the socket payload (REST has it in the path). */
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val conversationId: String? = null,
)

/** message:delivered / read (socket), POST .../read (REST). */
@Serializable
data class SeqUpdateDto(
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val conversationId: String? = null,
    val seq: Long,
)

@Serializable
data class TypingDto(
    val conversationId: String,
    val isTyping: Boolean,
    /** Set by the server on the way in: who is typing. Never sent. */
    @OptIn(ExperimentalSerializationApi::class)
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val userId: String? = null,
)

/** "Sara's phone has everything up to 12, and she read up to 10". */
@Serializable
data class ReceiptDto(
    val conversationId: String,
    val userId: String,
    val deliveredSeq: Long,
    val readSeq: Long,
)

/** The ack of message:send: {ok: true, message} or {ok: false, error: {code, detail, retryAfter?}}. */
@Serializable
data class SendAckDto(
    val ok: Boolean,
    val message: MessageDto? = null,
    val error: SocketErrorDto? = null,
)

@Serializable
data class SocketErrorDto(
    val code: String,
    val detail: String,
    val retryAfter: Long? = null,
)

@Serializable
data class UnreadNotificationsPushDto(val unreadCount: Int)

@Serializable
data class AccountDisabledDto(val reason: String)
