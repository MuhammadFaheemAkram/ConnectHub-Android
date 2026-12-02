package co.bitfuse.connecthub.core.app

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Where the user is right now (step 8B), for the delivery rules agreed with
 * the backend:
 *  - isForeground: the app is on screen (ProcessLifecycleOwner: ANY activity
 *    started). The chat socket is connected only then.
 *  - openConversationId: the chat screen that is open, if any. A new message
 *    for THAT chat shows no banner and no notification: it's on screen.
 */
@Singleton
class AppForegroundState @Inject constructor() : DefaultLifecycleObserver {
    private val foreground = MutableStateFlow(false)
    val isForeground: StateFlow<Boolean> = foreground.asStateFlow()

    private val openConversation = MutableStateFlow<String?>(null)
    val openConversationId: StateFlow<String?> = openConversation.asStateFlow()

    /** Called once, from Application.onCreate. */
    fun start() {
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
    }

    override fun onStart(owner: LifecycleOwner) {
        foreground.value = true
    }

    override fun onStop(owner: LifecycleOwner) {
        foreground.value = false
    }

    fun chatOpened(conversationId: String) {
        openConversation.value = conversationId
    }

    fun chatClosed(conversationId: String) {
        if (openConversation.value == conversationId) openConversation.value = null
    }
}
