package co.bitfuse.connecthub.feed

import co.bitfuse.connecthub.data.feed.PostEntity
import co.bitfuse.connecthub.domain.model.Post
import co.bitfuse.connecthub.domain.model.User

object FeedTestData {
    fun user(id: String = "user-1"): User = User(
        id = id,
        name = "Maya Chen",
        avatarUrl = "",
        bio = "Android Engineer",
        followersCount = 10,
        followingCount = 4,
        handle = "maya_chen",
    )

    fun post(
        id: String = "post-1",
        isLiked: Boolean = false,
        isBookmarked: Boolean = false,
        likeCount: Int = 4,
    ): Post = Post(
        id = id,
        author = user(),
        content = "A cached post",
        imageUrl = null,
        createdAt = 1_000L,
        likeCount = likeCount,
        commentCount = 2,
        isLiked = isLiked,
        isBookmarked = isBookmarked,
    )

    fun postEntity(
        id: String = "post-1",
        isLiked: Boolean = false,
        isBookmarked: Boolean = false,
        likeCount: Int = 4,
        createdAt: Long = 1_000L,
        authorId: String = "user-1",
    ): PostEntity = PostEntity(
        id = id,
        authorId = authorId,
        authorName = "Maya Chen",
        authorHandle = "maya_chen",
        authorAvatarUrl = null,
        content = "A cached post",
        imageUrl = null,
        createdAt = createdAt,
        likeCount = likeCount,
        commentCount = 2,
        isLiked = isLiked,
        isBookmarked = isBookmarked,
        isMine = false,
    )

    /** A PostResponse as the API sends it (camelCase, ISO-8601 UTC date). */
    fun postJson(
        id: String,
        isLiked: Boolean = false,
        isBookmarked: Boolean = false,
        likeCount: Int = 4,
        createdAt: String = "2026-12-01T16:25:36.850Z",
    ): String = """
        {"id":"$id","author":{"id":"user-1","name":"Maya Chen","handle":"maya_chen","avatarUrl":null},
         "content":"Post $id","imageUrl":null,"thumbnailUrl":null,"imageWidth":null,"imageHeight":null,
         "createdAt":"$createdAt","likeCount":$likeCount,"commentCount":2,"isLiked":$isLiked,
         "isBookmarked":$isBookmarked,"isMine":false,"mentions":[]}
    """.trimIndent()

    fun pageJson(posts: List<String>, nextCursor: String?): String {
        val cursor = if (nextCursor == null) "null" else "\"$nextCursor\""
        return """{"items":[${posts.joinToString(",")}],"nextCursor":$cursor}"""
    }
}
