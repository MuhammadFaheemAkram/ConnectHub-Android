package co.bitfuse.connecthub.data.notification

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A cached server notification (Room v6, step 8B). The sentence is written when caching. */
@Entity(tableName = "notifications")
data class NotificationEntity(
    @PrimaryKey val id: String,
    val type: String,
    val title: String,
    val body: String,
    val postId: String?,
    val actorId: String?,
    val actorAvatarUrl: String?,
    /** updatedAt as epoch millis (the list is sorted by it). */
    val createdAt: Long,
    /**
     * The server's own updatedAt string, kept exactly: "mark all read up to"
     * must send it back unchanged (the server has microseconds; millis would
     * round it DOWN, and the newest notification would stay unread).
     */
    val updatedAtIso: String,
    val isRead: Boolean,
)
