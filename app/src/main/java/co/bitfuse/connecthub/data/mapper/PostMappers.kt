package co.bitfuse.connecthub.data.mapper

import co.bitfuse.connecthub.core.network.IsoTime
import co.bitfuse.connecthub.core.network.dto.AuthorDto
import co.bitfuse.connecthub.core.network.dto.PostDto
import co.bitfuse.connecthub.data.feed.PostEntity
import co.bitfuse.connecthub.domain.model.Post
import co.bitfuse.connecthub.domain.model.User

/** API -> cache. The date becomes epoch millis here, once (IsoTime). */
fun PostDto.toEntity(): PostEntity = PostEntity(
    id = id,
    authorId = author.id,
    authorName = author.name,
    authorHandle = author.handle,
    authorAvatarUrl = author.avatarUrl,
    content = content,
    imageUrl = imageUrl,
    createdAt = IsoTime.toEpochMillis(createdAt),
    likeCount = likeCount,
    commentCount = commentCount,
    isLiked = isLiked,
    isBookmarked = isBookmarked,
    isMine = isMine,
)

fun PostEntity.toDomain(): Post = Post(
    id = id,
    author = authorUser(authorId, authorName, authorHandle, authorAvatarUrl),
    content = content,
    imageUrl = imageUrl,
    createdAt = createdAt,
    likeCount = likeCount,
    commentCount = commentCount,
    isLiked = isLiked,
    isBookmarked = isBookmarked,
    isMine = isMine,
)

fun AuthorDto.toDomain(): User = authorUser(id, name, handle, avatarUrl)

/**
 * A post or comment carries only the author's card (name, @handle, avatar);
 * the counts come with the full profile (GET /users/{id}).
 */
internal fun authorUser(id: String, name: String, handle: String, avatarUrl: String?): User = User(
    id = id,
    name = name,
    avatarUrl = avatarUrl.orEmpty(),
    bio = "",
    followersCount = 0,
    followingCount = 0,
    handle = handle,
)
