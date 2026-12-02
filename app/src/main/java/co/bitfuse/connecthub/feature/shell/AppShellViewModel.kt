package co.bitfuse.connecthub.feature.shell

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.bitfuse.connecthub.core.app.DeepLinkBus
import co.bitfuse.connecthub.core.push.PushRegistrar
import co.bitfuse.connecthub.domain.repository.ChatRepository
import co.bitfuse.connecthub.domain.repository.NotificationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The logged-in app's frame (step 8B): the numbers on the bottom bar.
 * Notifications: the server's unread count, refreshed when the app opens and
 * pushed live over the socket afterwards.
 */
@HiltViewModel
class AppShellViewModel @Inject constructor(
    private val notificationRepository: NotificationRepository,
    private val pushRegistrar: PushRegistrar,
    private val chatRepository: ChatRepository,
    val deepLinks: DeepLinkBus,
) : ViewModel() {

    val unreadNotifications: StateFlow<Int> = notificationRepository.observeUnreadCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    /** Chats with something unread (the drawer badge), live from Room. */
    val unreadChats: StateFlow<Int> = chatRepository.observeUnreadChats()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    init {
        refresh()
        // Step 8B: tell the server where to push (every start while logged in;
        // idempotent on the server). Does nothing without Firebase configured.
        viewModelScope.launch { pushRegistrar.register() }
    }

    fun refresh() {
        viewModelScope.launch {
            runCatching { notificationRepository.refreshUnreadCount() } // offline: keep the last number
            runCatching { chatRepository.refreshConversations() }
        }
    }
}
