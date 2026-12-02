package co.bitfuse.connecthub.data.notification

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications ORDER BY createdAt DESC")
    fun observeNotifications(): Flow<List<NotificationEntity>>

    @Upsert
    suspend fun upsertNotifications(notifications: List<NotificationEntity>)

    @Query("DELETE FROM notifications")
    suspend fun clear()

    /** Page 1 from the server replaces the cache (groups merge and move on the server). */
    @Transaction
    suspend fun replaceNotifications(notifications: List<NotificationEntity>) {
        clear()
        upsertNotifications(notifications)
    }

    @Query("UPDATE notifications SET isRead = 1 WHERE id = :notificationId")
    suspend fun markNotificationRead(notificationId: String)

    @Query("UPDATE notifications SET isRead = 1 WHERE createdAt <= :upToMillis")
    suspend fun markReadUpTo(upToMillis: Long)

    @Query("SELECT * FROM notifications ORDER BY createdAt DESC LIMIT 1")
    suspend fun newest(): NotificationEntity?
}
