package co.bitfuse.connecthub.core.app

import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Where a tapped notification should take the user (step 8B). */
sealed interface DeepLink {
    data class Chat(val conversationId: String) : DeepLink

    data object Notifications : DeepLink
}

/**
 * A tapped notification opens MainActivity with the push's DATA as intent
 * extras ("type", "conversationId"): FCM puts them there when the SYSTEM
 * showed the notification (app in the background), and PushNotifier does the
 * same for the ones the app shows itself. MainActivity hands them here, and
 * the logged-in scaffold navigates once it's on screen.
 */
@Singleton
class DeepLinkBus @Inject constructor() {
    private val pending = MutableStateFlow<DeepLink?>(null)
    val link: StateFlow<DeepLink?> = pending.asStateFlow()

    fun handle(intent: Intent?) {
        val extras = intent?.extras ?: return
        val link = when (extras.getString(EXTRA_TYPE)) {
            "MESSAGE" -> extras.getString(EXTRA_CONVERSATION_ID)?.let { DeepLink.Chat(it) }
            "LIKE", "COMMENT", "FOLLOW", "MENTION", "NEW_POST" -> DeepLink.Notifications
            else -> null
        }
        if (link != null) pending.value = link
    }

    fun consumed() {
        pending.value = null
    }

    companion object {
        const val EXTRA_TYPE = "type"
        const val EXTRA_CONVERSATION_ID = "conversationId"
    }
}
