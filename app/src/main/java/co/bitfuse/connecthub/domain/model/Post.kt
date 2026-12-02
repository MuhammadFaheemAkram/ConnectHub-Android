package co.bitfuse.connecthub.domain.model

data class Post(
    val id: String,
    val author: User,
    val content: String,
    val imageUrl: String?,
    val createdAt: Long,
    val likeCount: Int,
    val commentCount: Int,
    val isLiked: Boolean,
    val isBookmarked: Boolean,
    /** Step 8A: my own post (the server says so; the app never compares ids). */
    val isMine: Boolean = false,
)
