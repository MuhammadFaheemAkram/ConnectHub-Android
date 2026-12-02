package co.bitfuse.connecthub.feature.chatdetail

/** What a bubble shows under MY messages (step 8B). */
enum class Receipt { Sending, Sent, Delivered, Seen, Failed }

data class MessageUiModel(
    val id: String,
    val clientMessageId: String,
    val text: String,
    val isMine: Boolean,
    val time: String,
    /** Only for my messages (null for theirs). */
    val receipt: Receipt? = null,
)

data class ChatDetailUiState(
    val isLoading: Boolean = true,
    val participantId: String = "",
    val participantName: String = "",
    val participantAvatarUrl: String? = null,
    val muted: Boolean = false,
    val messages: List<MessageUiModel> = emptyList(),
    val draft: String = "",
    val isSending: Boolean = false,
    /** The OTHER person is typing (from the socket). */
    val isTyping: Boolean = false,
    val canLoadOlder: Boolean = true,
    val isLoadingOlder: Boolean = false,
    val errorMessage: String? = null,
) {
    val canSend: Boolean
        get() = draft.isNotBlank() && draft.length <= MAX_LENGTH

    companion object {
        const val MAX_LENGTH = 2000
    }
}
