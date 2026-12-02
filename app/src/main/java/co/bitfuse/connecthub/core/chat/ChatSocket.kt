package co.bitfuse.connecthub.core.chat

import co.bitfuse.connecthub.core.network.dto.MessageDto
import co.bitfuse.connecthub.core.network.dto.ReceiptDto
import co.bitfuse.connecthub.core.network.dto.SendAckDto
import co.bitfuse.connecthub.core.network.dto.SendMessageDto
import co.bitfuse.connecthub.core.network.dto.SeqUpdateDto
import co.bitfuse.connecthub.core.network.dto.TypingDto
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/** What the server says on the socket (step 8B), already parsed. */
sealed interface ChatSocketEvent {
    data object Connected : ChatSocketEvent

    data class Disconnected(val reason: String) : ChatSocketEvent

    /** The server refused the token at connect (expired): refresh it and connect again. */
    data object Unauthorized : ChatSocketEvent

    data class MessageNew(val message: MessageDto) : ChatSocketEvent

    data class Receipt(val receipt: ReceiptDto) : ChatSocketEvent

    data class Typing(val typing: TypingDto) : ChatSocketEvent

    /** The Activity badge, live (the worker filed a like or a follow). */
    data class NotificationCount(val unreadCount: Int) : ChatSocketEvent

    /** Suspended or deleted: the server disconnects right after. */
    data class AccountDisabled(val reason: String) : ChatSocketEvent
}

/**
 * The chat connection, as the rest of the app sees it (step 8B). An
 * interface: the repository's logic is tested with a fake, and the Socket.IO
 * client (SocketIoChatSocket) stays a thin adapter.
 */
interface ChatSocket {
    val events: SharedFlow<ChatSocketEvent>
    val isConnected: StateFlow<Boolean>

    fun connect(accessToken: String)

    fun disconnect()

    /** message:send with an ack. null = not connected, or no ack in time (the caller falls back to REST). */
    suspend fun sendMessage(payload: SendMessageDto): SendAckDto?

    fun sendDelivered(update: SeqUpdateDto)

    fun sendRead(update: SeqUpdateDto)

    fun sendTyping(typing: TypingDto)
}
