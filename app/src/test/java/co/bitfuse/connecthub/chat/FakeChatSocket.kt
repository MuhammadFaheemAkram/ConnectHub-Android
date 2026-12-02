package co.bitfuse.connecthub.chat

import co.bitfuse.connecthub.core.chat.ChatSocket
import co.bitfuse.connecthub.core.chat.ChatSocketEvent
import co.bitfuse.connecthub.core.network.dto.SendAckDto
import co.bitfuse.connecthub.core.network.dto.SendMessageDto
import co.bitfuse.connecthub.core.network.dto.SeqUpdateDto
import co.bitfuse.connecthub.core.network.dto.TypingDto
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

/** The socket as a script: the test decides whether it's connected and what each ack says. */
class FakeChatSocket : ChatSocket {
    override val events = MutableSharedFlow<ChatSocketEvent>(extraBufferCapacity = 16)
    override val isConnected = MutableStateFlow(true)
    val sent = mutableListOf<SendMessageDto>()
    val delivered = mutableListOf<SeqUpdateDto>()
    val read = mutableListOf<SeqUpdateDto>()
    val typing = mutableListOf<TypingDto>()
    var nextAck: ((SendMessageDto) -> SendAckDto?)? = null

    override fun connect(accessToken: String) {
        isConnected.value = true
    }

    override fun disconnect() {
        isConnected.value = false
    }

    override suspend fun sendMessage(payload: SendMessageDto): SendAckDto? {
        if (!isConnected.value) return null
        sent += payload
        return nextAck?.invoke(payload)
    }

    override fun sendDelivered(update: SeqUpdateDto) {
        delivered += update
    }

    override fun sendRead(update: SeqUpdateDto) {
        read += update
    }

    override fun sendTyping(typing: TypingDto) {
        this.typing += typing
    }
}
