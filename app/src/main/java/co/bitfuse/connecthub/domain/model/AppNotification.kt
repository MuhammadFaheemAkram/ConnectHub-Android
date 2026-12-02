package co.bitfuse.connecthub.domain.model

/**
 * One row of the Activity screen (step 8B: from GET /notifications). The
 * server sends DATA ({kind, actors, actorCount, post}); the app writes the
 * sentence ("Maya Chen and 2 others liked your post") when caching it.
 */
data class AppNotification(
    val id: String,
    val type: NotificationType,
    val title: String,
    val body: String,
    val postId: String?,
    /** When the group last changed (it moves to the top), epoch millis. */
    val createdAt: Long,
    val isRead: Boolean,
    /** The newest person in the group: their avatar, and their profile for a follow. */
    val actorId: String? = null,
    val actorAvatarUrl: String? = null,
)

enum class NotificationType {
    Like,
    Comment,
    Follow,
    Mention,

    /** Step 8B: someone you follow (with the bell on) posted. */
    NewPost,
}
