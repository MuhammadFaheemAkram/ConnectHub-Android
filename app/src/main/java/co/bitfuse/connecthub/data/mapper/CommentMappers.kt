package co.bitfuse.connecthub.data.mapper

import co.bitfuse.connecthub.core.network.IsoTime
import co.bitfuse.connecthub.core.network.dto.CommentDto
import co.bitfuse.connecthub.data.comment.CommentEntity
import co.bitfuse.connecthub.domain.model.Comment

fun CommentDto.toEntity(): CommentEntity = CommentEntity(
    id = id,
    postId = postId,
    authorId = author.id,
    authorName = author.name,
    authorHandle = author.handle,
    authorAvatarUrl = author.avatarUrl,
    text = text,
    createdAt = IsoTime.toEpochMillis(createdAt),
    isMine = isMine,
    canDelete = canDelete,
)

fun CommentEntity.toDomain(): Comment = Comment(
    id = id,
    postId = postId,
    author = authorUser(authorId, authorName, authorHandle, authorAvatarUrl),
    text = text,
    createdAt = createdAt,
    isOwnComment = isMine,
    canDelete = canDelete,
)
