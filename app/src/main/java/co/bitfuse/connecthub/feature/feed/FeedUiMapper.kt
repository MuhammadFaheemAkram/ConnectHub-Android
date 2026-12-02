package co.bitfuse.connecthub.feature.feed

import co.bitfuse.connecthub.core.common.util.TimeAgoFormatter
import co.bitfuse.connecthub.domain.model.Post

/**
 * Step 8A: the headline under the name is the @handle (the API sends no bio
 * with a post). createdAt is a UTC instant; "2h ago" doesn't depend on the
 * time zone, and full dates are formatted in the device's zone.
 */
fun Post.toUiModel(
    nowMillis: Long = System.currentTimeMillis(),
): PostUiModel = PostUiModel(
    id = id,
    authorId = author.id,
    authorName = author.name,
    authorHeadline = when {
        author.handle.isNotBlank() -> "@${author.handle}"
        author.bio.isNotBlank() -> author.bio
        else -> "ConnectHub member"
    },
    authorAvatarUrl = author.avatarUrl.ifBlank { null },
    timeAgo = TimeAgoFormatter.format(nowMillis = nowMillis, createdAtMillis = createdAt),
    content = content,
    imageUrl = imageUrl,
    likeCount = likeCount,
    commentCount = commentCount,
    isLiked = isLiked,
    isBookmarked = isBookmarked,
    isMine = isMine,
)
