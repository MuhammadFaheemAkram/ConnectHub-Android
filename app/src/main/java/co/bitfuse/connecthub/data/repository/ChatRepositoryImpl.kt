package co.bitfuse.connecthub.data.repository

import co.bitfuse.connecthub.core.app.AppForegroundState
import co.bitfuse.connecthub.core.chat.ChatSocket
import co.bitfuse.connecthub.core.common.dispatcher.DispatcherProvider
import co.bitfuse.connecthub.core.datastore.SessionLocalDataSource
import co.bitfuse.connecthub.core.network.ApiException
import co.bitfuse.connecthub.core.network.ConnectHubApi
import co.bitfuse.connecthub.core.network.apiCall
import co.bitfuse.connecthub.core.network.dto.MessageDto
import co.bitfuse.connecthub.core.network.dto.OpenConversationDto
import co.bitfuse.connecthub.core.network.dto.ReceiptDto
import co.bitfuse.connecthub.core.network.dto.SendMessageDto
import co.bitfuse.connecthub.core.network.dto.SeqUpdateDto
import co.bitfuse.connecthub.core.network.dto.TypingDto
import co.bitfuse.connecthub.core.network.orThrow
import co.bitfuse.connecthub.core.push.PushNotifier
import co.bitfuse.connecthub.data.chat.ChatDao
import co.bitfuse.connecthub.data.chat.MessageEntity
import co.bitfuse.connecthub.data.mapper.toDomain
import co.bitfuse.connecthub.data.mapper.toEntity
import co.bitfuse.connecthub.domain.model.Conversation
import co.bitfuse.connecthub.domain.model.Message
import co.bitfuse.connecthub.domain.repository.ChatRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Chat on the server (step 8B), Room as the screen's source of truth and the OUTBOX.
 *
 * SENDING (local first, exactly once):
 *   1. the message is written to Room as SENDING with a new clientMessageId: on screen at once;
 *   2. sent over the socket (ack = the stored message with its seq) or, while the socket
 *      is down, by REST: the same rules on the server;
 *   3. the ack replaces the local copy (same clientMessageId) -> SENT, ✓.
 *   No answer (a network problem): it stays SENDING and is resent on the next
 *   connect, with the SAME clientMessageId, so the server never stores it twice.
 *   Refused (blocked, rate limited, too long): FAILED, with "tap to retry".
 *
 * RECEIVING (ChatConnection forwards the socket's events here):
 *   message:new -> stored; "message:delivered" at once (the server then knows
 *   the socket did its job and doesn't push); "read" too if that chat is open;
 *   otherwise an in-app banner (a heads-up notification), unless the chat is muted.
 *
 * CATCH-UP: after a reconnect, everything after the newest stored seq.
 */
@Singleton
class ChatRepositoryImpl @Inject constructor(
    private val api: ConnectHubApi,
    private val chatDao: ChatDao,
    private val socket: ChatSocket,
    private val session: SessionLocalDataSource,
    private val notifier: PushNotifier,
    private val foregroundState: AppForegroundState,
    private val json: Json,
    private val dispatchers: DispatcherProvider,
) : ChatRepository {

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.io)
    private val typing = MutableStateFlow<Set<String>>(emptySet())
    private val typingTimeouts = mutableMapOf<String, Job>()
    private val outboxLock = Mutex()
    private val readReported = java.util.concurrent.ConcurrentHashMap<String, Long>()

    // ------------------------------------------------------------ conversations

    override fun observeConversations(): Flow<List<Conversation>> =
        chatDao.observeConversations().map { rows -> rows.map { it.toDomain() } }

    override fun observeConversation(conversationId: String): Flow<Conversation?> =
        chatDao.observeConversation(conversationId).map { it?.toDomain() }

    override suspend fun refreshConversations() {
        withContext(dispatchers.io) {
            val page = apiCall(json) { api.getConversations() }
            val rows = page.items.map { it.toEntity() }
            chatDao.upsertConversations(rows)
            // The whole list arrived: chats the server no longer shows (a block, a deleted
            // account) leave the phone too.
            if (page.nextCursor == null) chatDao.deleteConversationsNotIn(rows.map { it.id }.ifEmpty { listOf("") })
        }
    }

    override suspend fun openConversationWith(userId: String): String = withContext(dispatchers.io) {
        val conversation = apiCall(json) { api.openConversation(OpenConversationDto(userId)) }
        chatDao.upsertConversation(conversation.toEntity())
        conversation.id
    }

    override suspend fun setMuted(conversationId: String, muted: Boolean) {
        withContext(dispatchers.io) {
            chatDao.setMuted(conversationId, muted)
            apiCall(json) {
                (if (muted) api.muteConversation(conversationId) else api.unmuteConversation(conversationId)).orThrow()
            }
        }
    }

    override fun observeUnreadChats(): Flow<Int> = chatDao.observeUnreadChats()

    // ------------------------------------------------------------ messages

    override fun observeMessages(conversationId: String): Flow<List<Message>> =
        chatDao.observeMessages(conversationId).map { rows -> rows.map { it.toDomain() } }

    override suspend fun refreshMessages(conversationId: String) {
        withContext(dispatchers.io) {
            ensureConversation(conversationId)
            var newest = chatDao.newestSeq(conversationId)
            while (true) {
                val page = apiCall(json) { api.getMessages(conversationId, afterSeq = newest, limit = PAGE) }
                store(page)
                if (page.size < PAGE || newest == null) break // the newest page, or caught up
                newest = page.last().seq
            }
        }
    }

    override suspend fun loadOlderMessages(conversationId: String): Boolean = withContext(dispatchers.io) {
        val oldest = chatDao.oldestSeq(conversationId) ?: return@withContext false
        if (oldest <= 1) return@withContext false
        val page = apiCall(json) { api.getMessages(conversationId, beforeSeq = oldest, limit = PAGE) }
        store(page)
        page.size == PAGE && page.first().seq > 1
    }

    override suspend fun sendMessage(conversationId: String, text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        withContext(dispatchers.io) {
            val clientId = UUID.randomUUID().toString()
            val me = session.currentUser.first()?.id.orEmpty()
            chatDao.upsertMessage(
                MessageEntity(
                    id = MessageEntity.localId(clientId),
                    conversationId = conversationId,
                    seq = null,
                    senderId = me,
                    clientMessageId = clientId,
                    text = trimmed,
                    createdAt = System.currentTimeMillis(),
                    isMine = true,
                    status = MessageEntity.SENDING,
                ),
            )
            deliver(conversationId, clientId, trimmed)
        }
    }

    override suspend fun retryMessage(clientMessageId: String) {
        withContext(dispatchers.io) {
            val message = chatDao.byClientId(clientMessageId) ?: return@withContext
            if (message.status == MessageEntity.SENT) return@withContext
            chatDao.setStatus(clientMessageId, MessageEntity.SENDING)
            deliver(message.conversationId, clientMessageId, message.text)
        }
    }

    /** Socket first (with its ack), REST when the socket is down or doesn't answer. */
    private suspend fun deliver(conversationId: String, clientId: String, text: String) {
        try {
            val ack = socket.sendMessage(SendMessageDto(clientMessageId = clientId, text = text, conversationId = conversationId))
            val stored: MessageDto = when {
                ack == null -> apiCall(json) { api.sendMessage(conversationId, SendMessageDto(clientMessageId = clientId, text = text)) }
                ack.ok && ack.message != null -> ack.message
                else -> {
                    val error = ack.error
                    throw ApiException(
                        httpStatus = 0,
                        code = error?.code ?: "SEND_FAILED",
                        message = error?.detail ?: "The message wasn't sent.",
                        requestId = null,
                        retryAfterSeconds = error?.retryAfter,
                    )
                }
            }
            store(listOf(stored))
        } catch (error: CancellationException) {
            throw error
        } catch (error: ApiException) {
            chatDao.setStatus(clientId, MessageEntity.FAILED) // refused: the user decides
            throw error
        } catch (error: IOException) {
            // No connection: it stays SENDING and goes out on the next connect (same clientMessageId).
        } catch (error: Exception) {
            if (error.cause is IOException) return
            chatDao.setStatus(clientId, MessageEntity.FAILED)
            throw error
        }
    }

    override suspend fun markRead(conversationId: String) {
        withContext(dispatchers.io) {
            val seq = chatDao.newestSeq(conversationId) ?: return@withContext
            notifier.cancel("chat:$conversationId")
            chatDao.markReadUpTo(conversationId, seq)
            // What matters is what the SERVER knows (the other person's "Seen"), not the local
            // badge: a message arriving in an OPEN chat never raised the badge, but must still
            // be reported. Each position is reported once.
            if ((readReported[conversationId] ?: 0L) >= seq) return@withContext
            readReported[conversationId] = seq
            if (socket.isConnected.value) {
                socket.sendRead(SeqUpdateDto(conversationId = conversationId, seq = seq))
            } else {
                apiCall(json) { api.markConversationRead(conversationId, SeqUpdateDto(seq = seq)).orThrow() }
            }
        }
    }

    override fun observeTyping(conversationId: String): Flow<Boolean> = typing.map { conversationId in it }

    override fun sendTyping(conversationId: String, isTyping: Boolean) {
        socket.sendTyping(TypingDto(conversationId = conversationId, isTyping = isTyping))
    }

    // ------------------------------------------------------------ from the socket (ChatConnection)

    /** Connected (or reconnected): resend the outbox, then catch up. */
    suspend fun onConnected() {
        withContext(dispatchers.io) {
            outboxLock.withLock {
                for (pending in chatDao.outbox().filter { it.status == MessageEntity.SENDING }) {
                    runCatching { deliver(pending.conversationId, pending.clientMessageId, pending.text) }
                }
            }
            runCatching { refreshConversations() }
            foregroundState.openConversationId.value?.let { open ->
                runCatching { refreshMessages(open) }
                runCatching { markRead(open) }
            }
        }
    }

    suspend fun onMessage(message: MessageDto) {
        withContext(dispatchers.io) {
            ensureConversation(message.conversationId)
            store(listOf(message))
            stopTyping(message.conversationId)
            if (message.isMine) return@withContext // my other device sent it
            socket.sendDelivered(SeqUpdateDto(conversationId = message.conversationId, seq = message.seq))
            val isOpen = foregroundState.isForeground.value &&
                foregroundState.openConversationId.value == message.conversationId
            if (isOpen) {
                markRead(message.conversationId)
            } else {
                val conversation = chatDao.getConversation(message.conversationId)
                if (conversation != null && !conversation.muted) {
                    // The in-app banner: connected, but not on this chat's screen.
                    notifier.show(
                        type = "MESSAGE",
                        title = conversation.participantName,
                        body = message.text,
                        tag = "chat:${message.conversationId}",
                        data = mapOf("conversationId" to message.conversationId),
                    )
                }
            }
        }
    }

    suspend fun onReceipt(receipt: ReceiptDto) {
        withContext(dispatchers.io) {
            val me = session.currentUser.first()?.id
            if (receipt.userId == me) {
                // My OTHER device read it: this one's unread badge goes too.
                chatDao.markReadUpTo(receipt.conversationId, receipt.readSeq)
                notifier.cancel("chat:${receipt.conversationId}")
            } else {
                chatDao.updateTheirReceipts(receipt.conversationId, receipt.deliveredSeq, receipt.readSeq)
            }
        }
    }

    fun onTyping(event: TypingDto) {
        if (!event.isTyping) {
            stopTyping(event.conversationId)
            return
        }
        typing.update { it + event.conversationId }
        // A lost "stopped typing" can't leave the indicator on forever.
        typingTimeouts.remove(event.conversationId)?.cancel()
        typingTimeouts[event.conversationId] = scope.launch {
            delay(TYPING_FADE_MS)
            typing.update { it - event.conversationId }
        }
    }

    private fun stopTyping(conversationId: String) {
        typingTimeouts.remove(conversationId)?.cancel()
        typing.update { it - conversationId }
    }

    // ------------------------------------------------------------ helpers

    private suspend fun store(messages: List<MessageDto>) {
        if (messages.isEmpty()) return
        chatDao.storeServerMessages(messages.map { it.toEntity() })
        val newest = messages.maxBy { it.seq }
        val open = foregroundState.isForeground.value && foregroundState.openConversationId.value == newest.conversationId
        val unreadDelta = if (newest.isMine || open) 0 else messages.count { !it.isMine }
        chatDao.updatePreview(
            conversationId = newest.conversationId,
            text = newest.text,
            isMine = newest.isMine,
            seq = newest.seq,
            at = newest.toEntity().createdAt,
            unreadDelta = unreadDelta,
        )
    }

    /** Messages point at their chat (a foreign key): a message for a new chat fetches the chat first. */
    private suspend fun ensureConversation(conversationId: String) {
        if (chatDao.getConversation(conversationId) == null) refreshConversations()
    }

    private companion object {
        const val PAGE = 50
        const val TYPING_FADE_MS = 5_000L
    }
}
