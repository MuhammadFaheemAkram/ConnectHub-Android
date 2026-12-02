package co.bitfuse.connecthub.domain.model

data class Message(
    val id: String,
    val conversationId: String,
    val senderId: String,
    val text: String,
    val createdAt: Long,
    val isMine: Boolean,
    // Step 8B
    /** The server's number (null while it's still on its way). */
    val seq: Long? = null,
    val clientMessageId: String = id,
    val status: MessageStatus = MessageStatus.Sent,
)

/** My messages: on their way (clock), stored on the server (✓), or refused (retry). */
enum class MessageStatus { Sending, Sent, Failed }
