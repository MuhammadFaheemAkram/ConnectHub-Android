package co.bitfuse.connecthub.core.database

import co.bitfuse.connecthub.core.common.dispatcher.DispatcherProvider
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Wiping the cached server data (step 8A). Everything in Room is a copy of
 * what the server showed ONE account: isLiked, isBookmarked, isFollowing,
 * that person's notifications. Cleared at every login and logout, so the next
 * person on the same phone never sees the previous one's data.
 * An interface so the auth repository can be unit tested without Room.
 */
interface LocalCache {
    suspend fun clear()
}

@Singleton
class RoomLocalCache @Inject constructor(
    private val database: ConnectHubDatabase,
    private val dispatchers: DispatcherProvider,
) : LocalCache {
    override suspend fun clear() {
        withContext(dispatchers.io) {
            database.clearAllTables() // blocking: never on the main thread
        }
    }
}
