package co.bitfuse.connecthub.feature.chatdetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.bitfuse.connecthub.core.app.AppForegroundState
import co.bitfuse.connecthub.domain.model.Conversation
import co.bitfuse.connecthub.domain.model.Message
import co.bitfuse.connecthub.domain.model.MessageStatus
import co.bitfuse.connecthub.domain.usecase.LoadOlderMessagesUseCase
import co.bitfuse.connecthub.domain.usecase.MarkConversationReadUseCase
import co.bitfuse.connecthub.domain.usecase.ObserveConversationUseCase
import co.bitfuse.connecthub.domain.usecase.ObserveMessagesUseCase
import co.bitfuse.connecthub.domain.usecase.ObserveTypingUseCase
import co.bitfuse.connecthub.domain.usecase.RefreshMessagesUseCase
import co.bitfuse.connecthub.domain.usecase.RetryMessageUseCase
import co.bitfuse.connecthub.domain.usecase.SendMessageUseCase
import co.bitfuse.connecthub.domain.usecase.SendTypingUseCase
import co.bitfuse.connecthub.domain.usecase.SetConversationMutedUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import javax.inject.Inject

/**
 * One chat (step 8B: real messages over Socket.IO).
 *
 * While the screen is VISIBLE it tells AppForegroundState "this chat is
 * open": a new message for it then shows no banner and is marked read at once.
 * Typing: "typing" is sent at most every 3 s while the draft changes, and
 * "stopped" when the draft is cleared or sent.
 */
@HiltViewModel
class ChatDetailViewModel @Inject constructor(
    private val observeMessagesUseCase: ObserveMessagesUseCase,
    private val refreshMessagesUseCase: RefreshMessagesUseCase,
    private val sendMessageUseCase: SendMessageUseCase,
    private val observeConversationUseCase: ObserveConversationUseCase,
    private val observeTypingUseCase: ObserveTypingUseCase,
    private val sendTypingUseCase: SendTypingUseCase,
    private val markConversationReadUseCase: MarkConversationReadUseCase,
    private val retryMessageUseCase: RetryMessageUseCase,
    private val loadOlderMessagesUseCase: LoadOlderMessagesUseCase,
    private val setConversationMutedUseCase: SetConversationMutedUseCase,
    private val foregroundState: AppForegroundState,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ChatDetailUiState())
    val uiState: StateFlow<ChatDetailUiState> = _uiState.asStateFlow()

    private var conversationId: String? = null
    private var observeJob: Job? = null
    private var lastTypingSentAt = 0L
    private var isVisible = false

    fun load(conversationId: String) {
        if (this.conversationId == conversationId) return
        this.conversationId = conversationId
        observeJob?.cancel()
        observe(conversationId)
        refresh(conversationId)
    }

    /**
     * The screen is on display (ON_START) / not any more (ON_STOP).
     *
     * The id comes WITH the call: Compose runs LifecycleStartEffect before
     * the LaunchedEffect that calls load(), so onVisible() used to find no
     * conversation yet and return early. The chat was then never "open":
     * read was never reported (no "Seen" on the other phone) and banners
     * kept coming for it. Found in the Android <-> iOS live check.
     */
    fun onVisible(conversationId: String) {
        load(conversationId) // idempotent: whichever effect runs first loads
        isVisible = true
        foregroundState.chatOpened(conversationId)
        markRead()
    }

    fun onHidden(conversationId: String) {
        isVisible = false
        foregroundState.chatClosed(conversationId)
        stopTyping()
    }

    fun onDraftChange(value: String) {
        _uiState.update { it.copy(draft = value.take(ChatDetailUiState.MAX_LENGTH), errorMessage = null) }
        val id = conversationId ?: return
        if (value.isBlank()) {
            stopTyping()
        } else {
            val now = System.currentTimeMillis()
            if (now - lastTypingSentAt > TYPING_EVERY_MS) {
                lastTypingSentAt = now
                sendTypingUseCase(id, true)
            }
        }
    }

    fun send() {
        val id = conversationId ?: return
        val text = uiState.value.draft.trim()
        if (text.isBlank()) return
        _uiState.update { it.copy(draft = "", errorMessage = null) }
        stopTyping()
        viewModelScope.launch {
            runCatching { sendMessageUseCase(id, text) }
                .onFailure { throwable ->
                    _uiState.update { it.copy(errorMessage = throwable.message ?: "Unable to send message") }
                }
        }
    }

    fun retry(clientMessageId: String) {
        viewModelScope.launch {
            runCatching { retryMessageUseCase(clientMessageId) }
                .onFailure { throwable -> _uiState.update { it.copy(errorMessage = throwable.message) } }
        }
    }

    fun loadOlder() {
        val id = conversationId ?: return
        if (_uiState.value.isLoadingOlder || !_uiState.value.canLoadOlder) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingOlder = true) }
            runCatching { loadOlderMessagesUseCase(id) }
                .onSuccess { more -> _uiState.update { it.copy(isLoadingOlder = false, canLoadOlder = more) } }
                .onFailure { throwable -> _uiState.update { it.copy(isLoadingOlder = false, errorMessage = throwable.message) } }
        }
    }

    fun toggleMute() {
        val id = conversationId ?: return
        val muted = !_uiState.value.muted
        viewModelScope.launch {
            runCatching { setConversationMutedUseCase(id, muted) }
                .onFailure { throwable -> _uiState.update { it.copy(errorMessage = throwable.message) } }
        }
    }

    private fun stopTyping() {
        val id = conversationId ?: return
        if (lastTypingSentAt != 0L) {
            lastTypingSentAt = 0L
            sendTypingUseCase(id, false)
        }
    }

    private fun markRead() {
        val id = conversationId ?: return
        viewModelScope.launch { runCatching { markConversationReadUseCase(id) } }
    }

    private fun observe(conversationId: String) {
        observeJob = viewModelScope.launch {
            combine(
                observeMessagesUseCase(conversationId),
                observeConversationUseCase(conversationId),
                observeTypingUseCase(conversationId),
            ) { messages, conversation, typing -> Triple(messages, conversation, typing) }
                .catch { throwable ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = throwable.message ?: "Unable to load messages") }
                }
                .collect { (messages, conversation, typing) ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            participantId = conversation?.participant?.id.orEmpty(),
                            participantName = conversation?.participant?.name.orEmpty(),
                            participantAvatarUrl = conversation?.participant?.avatarUrl?.ifBlank { null },
                            muted = conversation?.muted ?: false,
                            isTyping = typing,
                            messages = messages.toUiModels(conversation),
                            canLoadOlder = it.canLoadOlder && (messages.firstOrNull()?.seq ?: 1) > 1,
                        )
                    }
                    if (isVisible && (conversation?.unreadCount ?: 0) > 0) markRead()
                }
        }
    }

    private fun refresh(conversationId: String) {
        viewModelScope.launch {
            runCatching { refreshMessagesUseCase(conversationId) }
                .onSuccess { if (isVisible) markRead() }
                .onFailure { throwable ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = throwable.message ?: "Unable to refresh messages") }
                }
        }
    }

    override fun onCleared() {
        conversationId?.let { foregroundState.chatClosed(it) }
        super.onCleared()
    }

    private companion object {
        const val TYPING_EVERY_MS = 3_000L
    }
}

/**
 * ✓ stored on the server, ✓✓ on their phone (theirDeliveredSeq), "Seen"
 * (theirReadSeq), shown under the LAST message that reached each state.
 */
internal fun List<Message>.toUiModels(conversation: Conversation?): List<MessageUiModel> {
    val format = DateFormat.getTimeInstance(DateFormat.SHORT) // the device's zone and locale
    return map { message ->
        val seq = message.seq
        val receipt = if (!message.isMine) {
            null
        } else {
            when {
                message.status == MessageStatus.Failed -> Receipt.Failed
                message.status == MessageStatus.Sending || seq == null -> Receipt.Sending
                conversation != null && seq <= conversation.theirReadSeq -> Receipt.Seen
                conversation != null && seq <= conversation.theirDeliveredSeq -> Receipt.Delivered
                else -> Receipt.Sent
            }
        }
        MessageUiModel(
            id = message.id,
            clientMessageId = message.clientMessageId,
            text = message.text,
            isMine = message.isMine,
            time = format.format(Date(message.createdAt)),
            receipt = receipt,
        )
    }
}
