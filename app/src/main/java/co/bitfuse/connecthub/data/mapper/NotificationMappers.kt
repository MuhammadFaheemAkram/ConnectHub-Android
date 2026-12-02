package co.bitfuse.connecthub.data.mapper

import co.bitfuse.connecthub.core.network.IsoTime
import co.bitfuse.connecthub.core.network.dto.NotificationDto
import co.bitfuse.connecthub.data.notification.NotificationEntity
import co.bitfuse.connecthub.domain.model.AppNotification
import co.bitfuse.connecthub.domain.model.NotificationType

/**
 * The server sends {kind: LIKE, actors: [Maya, Omar], actorCount: 13}; the
 * app writes the sentence (step 8B). Names come first ("Maya Chen and 12
 * others"), the post or comment snippet becomes the second line.
 */
fun NotificationDto.toEntity(): NotificationEntity {
    val newest = actors.firstOrNull()
    return NotificationEntity(
        id = id,
        type = kind,
        title = "${whoText(actors.map { it.name }, actorCount)} ${actionText(kind)}",
        body = comment?.snippet ?: post?.snippet ?: "",
        postId = post?.id,
        actorId = newest?.id,
        actorAvatarUrl = newest?.avatarUrl,
        createdAt = IsoTime.toEpochMillis(updatedAt),
        updatedAtIso = updatedAt,
        isRead = isRead,
    )
}

internal fun whoText(names: List<String>, total: Int): String = when {
    names.isEmpty() -> "Someone"
    total <= 1 -> names[0]
    total == 2 && names.size >= 2 -> "${names[0]} and ${names[1]}"
    total - 1 == 1 -> "${names[0]} and 1 other"
    else -> "${names[0]} and ${total - 1} others"
}

private fun actionText(kind: String): String = when (kind) {
    "LIKE" -> "liked your post"
    "COMMENT" -> "commented on your post"
    "FOLLOW" -> "started following you"
    "MENTION" -> "mentioned you"
    "NEW_POST" -> "posted something new"
    else -> "did something"
}

fun NotificationEntity.toDomain(): AppNotification = AppNotification(
    id = id,
    type = when (type) {
        "LIKE" -> NotificationType.Like
        "COMMENT" -> NotificationType.Comment
        "FOLLOW" -> NotificationType.Follow
        "NEW_POST" -> NotificationType.NewPost
        else -> NotificationType.Mention
    },
    title = title,
    body = body,
    postId = postId,
    createdAt = createdAt,
    isRead = isRead,
    actorId = actorId,
    actorAvatarUrl = actorAvatarUrl,
)
