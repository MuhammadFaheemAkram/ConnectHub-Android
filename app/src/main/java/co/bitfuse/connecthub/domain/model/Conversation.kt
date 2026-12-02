package co.bitfuse.connecthub.domain.model

data class Conversation(
    val id: String,
    val participant: User,
    val lastMessage: String,
    val unreadCount: Int,
    /** Epoch millis of the last activity (the list is sorted by it). */
    val updatedAt: Long,
    // Step 8B
    val lastMessageIsMine: Boolean = false,
    val muted: Boolean = false,
    val lastSeq: Long = 0,
    val theirDeliveredSeq: Long = 0,
    val theirReadSeq: Long = 0,
)
