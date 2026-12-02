package co.bitfuse.connecthub.core.chat

import android.util.Log
import co.bitfuse.connecthub.BuildConfig
import co.bitfuse.connecthub.core.network.dto.AccountDisabledDto
import co.bitfuse.connecthub.core.network.dto.MessageDto
import co.bitfuse.connecthub.core.network.dto.ReceiptDto
import co.bitfuse.connecthub.core.network.dto.SendAckDto
import co.bitfuse.connecthub.core.network.dto.SendMessageDto
import co.bitfuse.connecthub.core.network.dto.SeqUpdateDto
import co.bitfuse.connecthub.core.network.dto.TypingDto
import co.bitfuse.connecthub.core.network.dto.UnreadNotificationsPushDto
import io.socket.client.AckWithTimeout
import io.socket.client.IO
import io.socket.client.Socket
import io.socket.engineio.client.transports.WebSocket
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import org.json.JSONObject
import java.net.URI
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/**
 * The Socket.IO client (step 8B): socket.io-client-java, Socket.IO v4, the
 * same protocol as the server's python-socketio.
 *
 *  - WebSocket transport only: one long-lived connection (no HTTP
 *    long-polling, so no sticky sessions needed behind the load balancer);
 *  - auth {token} at connect: the server checks the access token once;
 *  - reconnection with backoff (1 s up to 10 s) after a dropped connection
 *    (a tunnel, a server restart). A disconnect BY THE SERVER (account
 *    suspended) is final: the client doesn't reconnect by itself.
 *  - the ping/pong heartbeat is the library's (the server pings every 10 s).
 *
 * Callbacks run on the library's thread: they only parse and emit into Flows.
 */
@Singleton
class SocketIoChatSocket @Inject constructor(
    private val json: Json,
) : ChatSocket {

    private val eventFlow = MutableSharedFlow<ChatSocketEvent>(extraBufferCapacity = 64)
    override val events: SharedFlow<ChatSocketEvent> = eventFlow.asSharedFlow()

    private val connected = MutableStateFlow(false)
    override val isConnected: StateFlow<Boolean> = connected.asStateFlow()

    private var socket: Socket? = null

    /** "http://10.0.2.2:8006/api/v1/" -> "http://10.0.2.2:8006" (Socket.IO lives at /socket.io). */
    private val serverUrl: String = URI(BuildConfig.API_BASE_URL).let { "${it.scheme}://${it.authority}" }

    @Synchronized
    override fun connect(accessToken: String) {
        socket?.let {
            if (it.connected()) return
            it.off()
            it.disconnect()
        }
        val options = IO.Options.builder()
            .setTransports(arrayOf(WebSocket.NAME))
            .setAuth(mapOf("token" to accessToken))
            .setReconnection(true)
            .setReconnectionDelay(1_000)
            .setReconnectionDelayMax(10_000)
            .build()
        val created = IO.socket(URI.create(serverUrl), options)
        created.on(Socket.EVENT_CONNECT) {
            connected.value = true
            eventFlow.tryEmit(ChatSocketEvent.Connected)
        }
        created.on(Socket.EVENT_DISCONNECT) { args ->
            connected.value = false
            eventFlow.tryEmit(ChatSocketEvent.Disconnected(args.firstOrNull()?.toString() ?: "unknown"))
        }
        created.on(Socket.EVENT_CONNECT_ERROR) { args ->
            val error = args.firstOrNull()?.toString().orEmpty()
            Log.w("ChatSocket", "connect error: $error")
            // The server's ConnectionRefusedError({"code": "UNAUTHORIZED", ...}).
            if (error.contains("UNAUTHORIZED")) eventFlow.tryEmit(ChatSocketEvent.Unauthorized)
        }
        created.on("message:new") { args -> parse(args, MessageDto.serializer())?.let { eventFlow.tryEmit(ChatSocketEvent.MessageNew(it)) } }
        created.on("receipt") { args -> parse(args, ReceiptDto.serializer())?.let { eventFlow.tryEmit(ChatSocketEvent.Receipt(it)) } }
        created.on("typing") { args -> parse(args, TypingDto.serializer())?.let { eventFlow.tryEmit(ChatSocketEvent.Typing(it)) } }
        created.on("notification:new") { args ->
            parse(args, UnreadNotificationsPushDto.serializer())?.let { eventFlow.tryEmit(ChatSocketEvent.NotificationCount(it.unreadCount)) }
        }
        created.on("account:disabled") { args ->
            parse(args, AccountDisabledDto.serializer())?.let { eventFlow.tryEmit(ChatSocketEvent.AccountDisabled(it.reason)) }
        }
        socket = created
        created.connect()
    }

    @Synchronized
    override fun disconnect() {
        socket?.off()
        socket?.disconnect()
        socket = null
        if (connected.value) {
            connected.value = false
            eventFlow.tryEmit(ChatSocketEvent.Disconnected("client"))
        }
    }

    override suspend fun sendMessage(payload: SendMessageDto): SendAckDto? {
        val current = socket?.takeIf { it.connected() } ?: return null
        val body = JSONObject(json.encodeToString(SendMessageDto.serializer(), payload))
        return suspendCancellableCoroutine { continuation ->
            current.emit(
                "message:send",
                arrayOf<Any>(body),
                object : AckWithTimeout(ACK_TIMEOUT_MS) {
                    override fun onSuccess(vararg args: Any?) {
                        if (continuation.isActive) continuation.resume(parse(args, SendAckDto.serializer()))
                    }

                    override fun onTimeout() {
                        if (continuation.isActive) continuation.resume(null)
                    }
                },
            )
        }
    }

    override fun sendDelivered(update: SeqUpdateDto) = emit("message:delivered", json.encodeToString(SeqUpdateDto.serializer(), update))

    override fun sendRead(update: SeqUpdateDto) = emit("read", json.encodeToString(SeqUpdateDto.serializer(), update))

    override fun sendTyping(typing: TypingDto) = emit("typing", json.encodeToString(TypingDto.serializer(), typing))

    private fun emit(event: String, body: String) {
        socket?.takeIf { it.connected() }?.emit(event, JSONObject(body))
    }

    private fun <T> parse(args: Array<out Any?>, serializer: KSerializer<T>): T? =
        try {
            args.firstOrNull()?.let { json.decodeFromString(serializer, it.toString()) }
        } catch (error: Exception) {
            Log.w("ChatSocket", "Unreadable socket payload: ${error.message}")
            null
        }

    private companion object {
        const val ACK_TIMEOUT_MS = 8_000L
    }
}
