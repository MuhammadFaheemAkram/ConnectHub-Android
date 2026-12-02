package co.bitfuse.connecthub.core.push

import co.bitfuse.connecthub.core.app.AppForegroundState
import co.bitfuse.connecthub.domain.repository.NotificationRepository
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Firebase Cloud Messaging on the phone (step 8B).
 *
 * APP IN THE BACKGROUND (or killed): the server's pushes carry a
 * notification part, so ANDROID shows them itself, in the push's channel,
 * replacing the previous one with the same tag. This class isn't called.
 *
 * APP IN THE FOREGROUND: onMessageReceived gets the push and nothing is shown
 * unless the app shows it:
 *  - a MESSAGE for the chat that is open: nothing (it's on screen; normally
 *    the socket delivered it already: this push was the 5-second fallback);
 *  - anything else: a notification, and the unread badge is refreshed.
 *
 * onNewToken: Firebase rotated the token (reinstall, data cleared, expiry):
 * it must reach the server, or pushes go to a dead token.
 */
@AndroidEntryPoint
class ConnectHubMessagingService : FirebaseMessagingService() {

    @Inject lateinit var registrar: PushRegistrar
    @Inject lateinit var notifier: PushNotifier
    @Inject lateinit var foregroundState: AppForegroundState
    @Inject lateinit var notifications: NotificationRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        scope.launch { registrar.register(token) }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        val type = data["type"] ?: return
        if (type == "MESSAGE" && data["conversationId"] == foregroundState.openConversationId.value) return
        val title = message.notification?.title ?: return
        val body = message.notification?.body.orEmpty()
        val tag = message.notification?.tag ?: data["groupKey"] ?: type
        notifier.show(type = type, title = title, body = body, tag = tag, data = data)
        if (type != "MESSAGE") {
            scope.launch { runCatching { notifications.refreshUnreadCount() } }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
