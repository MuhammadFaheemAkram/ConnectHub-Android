package co.bitfuse.connecthub.data.repository

import co.bitfuse.connecthub.core.common.dispatcher.DispatcherProvider
import co.bitfuse.connecthub.core.network.ConnectHubApi
import co.bitfuse.connecthub.core.network.apiCall
import co.bitfuse.connecthub.core.network.dto.ReadAllRequestDto
import co.bitfuse.connecthub.core.network.orThrow
import co.bitfuse.connecthub.data.mapper.toDomain
import co.bitfuse.connecthub.data.mapper.toEntity
import co.bitfuse.connecthub.data.notification.NotificationDao
import co.bitfuse.connecthub.domain.model.AppNotification
import co.bitfuse.connecthub.domain.repository.NotificationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The Activity screen from the server (step 8B, the backend's Phase 5).
 *
 * The UNREAD BADGE is the server's number (GET /notifications/unread-count),
 * kept in memory: refreshed when the app opens, after marking read, and
 * pushed LIVE over the socket ("notification:new {unreadCount}") the moment
 * the worker files a like or a follow. The cached list can't count it: it
 * holds only the first page.
 */
@Singleton
class NotificationRepositoryImpl @Inject constructor(
    private val api: ConnectHubApi,
    private val notificationDao: NotificationDao,
    private val json: Json,
    private val dispatchers: DispatcherProvider,
) : NotificationRepository {

    private val unreadCount = MutableStateFlow(0)

    override fun observeNotifications(): Flow<List<AppNotification>> =
        notificationDao.observeNotifications().map { rows -> rows.map { it.toDomain() } }

    override suspend fun refreshNotifications() {
        withContext(dispatchers.io) {
            val page = apiCall(json) { api.getNotifications() }
            notificationDao.replaceNotifications(page.items.map { it.toEntity() })
        }
        refreshUnreadCount()
    }

    override suspend fun markNotificationRead(notificationId: String) {
        withContext(dispatchers.io) {
            notificationDao.markNotificationRead(notificationId)
            apiCall(json) { api.markNotificationRead(notificationId).orThrow() }
        }
        refreshUnreadCount()
    }

    override suspend fun markAllRead() {
        withContext(dispatchers.io) {
            // Up to the newest one ON SCREEN, with the server's own timestamp:
            // a like arriving while the list is open stays unread.
            val newest = notificationDao.newest() ?: return@withContext
            notificationDao.markReadUpTo(newest.createdAt)
            apiCall(json) { api.markAllNotificationsRead(ReadAllRequestDto(upTo = newest.updatedAtIso)) }
        }
        refreshUnreadCount()
    }

    override fun observeUnreadCount(): Flow<Int> = unreadCount.asStateFlow()

    override suspend fun refreshUnreadCount() {
        withContext(dispatchers.io) {
            unreadCount.value = apiCall(json) { api.getUnreadNotificationCount() }.count
        }
    }

    override fun onUnreadCountPushed(count: Int) {
        unreadCount.value = count
    }
}
