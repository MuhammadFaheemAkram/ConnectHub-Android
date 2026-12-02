package co.bitfuse.connecthub.feature.feed

data class PostUiModel(
    val id: String,
    /** Step 8A: tapping the author opens their profile. */
    val authorId: String,
    val authorName: String,
    val authorHeadline: String,
    val authorAvatarUrl: String?,
    val timeAgo: String,
    val content: String,
    val imageUrl: String?,
    val likeCount: Int,
    val commentCount: Int,
    val isLiked: Boolean,
    val isBookmarked: Boolean,
    val isMine: Boolean = false,
)
