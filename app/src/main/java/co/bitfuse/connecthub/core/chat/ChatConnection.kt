package co.bitfuse.connecthub.core.chat

import android.util.Log
import co.bitfuse.connecthub.core.app.AppForegroundState
import co.bitfuse.connecthub.core.auth.SessionState
import co.bitfuse.connecthub.core.auth.TokenStore
import co.bitfuse.connecthub.core.network.ConnectHubApi
import co.bitfuse.connecthub.data.repository.ChatRepositoryImpl
import co.bitfuse.connecthub.domain.repository.NotificationRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * WHEN the chat socket is connected, and what its events do (step 8B).
 *
 * The rule agreed with the backend: CONNECTED only while the app is in the
 * FOREGROUND and someone is logged in; in the background it disconnects, and
 * the server, seeing no connection, sends FCM pushes instead. (A foreground
 * service keeping the socket alive would drain the battery, and Android
 * restricts it anyway: push is the platform's way to reach a sleeping app.)
 *
 * TOKENS: the socket checks the access token once, at connect. Reconnecting
 * after an hour with the old token gets UNAUTHORIZED: one REST call lets
 * TokenAuthenticator refresh it, then the socket connects with the new one.
 */
@Singleton
class ChatConnection @Inject constructor(
    private val socket: ChatSocket,
    private val tokenStore: TokenStore,
    private val foregroundState: AppForegroundState,
    private val chat: ChatRepositoryImpl,
    private val notifications: NotificationRepository,
    private val api: ConnectHubApi,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var lastTokenRefresh = 0L

    /** Called once, from Application.onCreate. */
    fun start() {
        scope.launch {
            combine(foregroundState.isForeground, tokenStore.session) { foreground, session ->
                if (foreground && session is SessionState.LoggedIn) session.tokens.accessToken else null
            }.distinctUntilChanged().collect { token ->
                if (token != null) socket.connect(token) else socket.disconnect()
            }
        }
        scope.launch {
            socket.events.collect { event ->
                try {
                    handle(event)
                } catch (error: Exception) {
                    Log.w("ChatConnection", "Handling $event failed: ${error.message}")
                }
            }
        }
    }

    private suspend fun handle(event: ChatSocketEvent) {
        when (event) {
            ChatSocketEvent.Connected -> chat.onConnected()
            is ChatSocketEvent.Disconnected -> Unit // the client reconnects by itself; catch-up runs on connect
            ChatSocketEvent.Unauthorized -> refreshTokenAndReconnect()
            is ChatSocketEvent.MessageNew -> chat.onMessage(event.message)
            is ChatSocketEvent.Receipt -> chat.onReceipt(event.receipt)
            is ChatSocketEvent.Typing -> chat.onTyping(event.typing)
            is ChatSocketEvent.NotificationCount -> notifications.onUnreadCountPushed(event.unreadCount)
            // Suspended or deleted: forget the tokens; the session gate shows the login screen.
            is ChatSocketEvent.AccountDisabled -> tokenStore.clear()
        }
    }

    private suspend fun refreshTokenAndReconnect() {
        val now = System.currentTimeMillis()
        if (now - lastTokenRefresh < 30_000) return // never a tight loop
        lastTokenRefresh = now
        socket.disconnect()
        // Any authenticated call: a 401 makes TokenAuthenticator refresh and save new tokens,
        // which the combine() above sees -> connect with the fresh token.
        runCatching { api.getMe() }
        val session = tokenStore.session.value
        if (session is SessionState.LoggedIn && foregroundState.isForeground.value) socket.connect(session.tokens.accessToken)
    }
}
