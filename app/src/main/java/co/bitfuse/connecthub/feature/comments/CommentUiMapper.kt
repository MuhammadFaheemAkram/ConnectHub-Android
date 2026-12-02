package co.bitfuse.connecthub.feature.comments

import co.bitfuse.connecthub.core.common.util.TimeAgoFormatter
import co.bitfuse.connecthub.domain.model.Comment

fun Comment.toUiModel(
    nowMillis: Long = System.currentTimeMillis(),
): CommentUiModel = CommentUiModel(
    id = id,
    authorName = author.name,
    // Step 8A: the @handle (comments carry no bio).
    authorHeadline = if (author.handle.isNotBlank()) "@${author.handle}" else author.bio.ifBlank { "ConnectHub member" },
    text = text,
    timeAgo = TimeAgoFormatter.format(nowMillis = nowMillis, createdAtMillis = createdAt),
    // The delete button shows when the SERVER allows it: my comment, or any comment on my post.
    isOwnComment = canDelete,
)
