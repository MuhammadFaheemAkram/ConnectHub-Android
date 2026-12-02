package co.bitfuse.connecthub.domain.model

data class Comment(
    val id: String,
    val postId: String,
    val author: User,
    val text: String,
    val createdAt: Long,
    val isOwnComment: Boolean,
    /** Step 8A: my comment, OR any comment on my post (the server decides). */
    val canDelete: Boolean = isOwnComment,
)
