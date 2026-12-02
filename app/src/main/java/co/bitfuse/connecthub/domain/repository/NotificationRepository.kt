package co.bitfuse.connecthub.domain.repository

import co.bitfuse.connecthub.domain.model.AppNotification
import kotlinx.coroutines.flow.Flow

interface NotificationRepository {
    fun observeNotifications(): Flow<List<AppNotification>>

    suspend fun refreshNotifications()

    suspend fun markNotificationRead(notificationId: String)

    /** Marks read up to the newest notification on screen (one arriving meanwhile stays unread). */
    suspend fun markAllRead()

    /** Step 8B: the badge on the Notifications tab. */
    fun observeUnreadCount(): Flow<Int>

    suspend fun refreshUnreadCount()

    /** The socket's "notification:new {unreadCount}" (the server just counted). */
    fun onUnreadCountPushed(count: Int)
}
