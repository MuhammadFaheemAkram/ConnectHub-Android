package co.bitfuse.connecthub.data.feed

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A cached post (Room v5, step 8A): exactly what the API's PostResponse says,
 * for the logged-in viewer (isLiked / isBookmarked / isMine are per viewer,
 * which is why the cache is cleared at every login and logout).
 *
 * WHICH feed a post is in, and in what order, is NOT here: see FeedItemEntity.
 * The same post can be in "For you", "Following", a profile and bookmarks.
 */
@Entity(tableName = "posts", indices = [Index(value = ["authorId"])])
data class PostEntity(
    @PrimaryKey val id: String,
    val authorId: String,
    val authorName: String,
    val authorHandle: String,
    val authorAvatarUrl: String?,
    val content: String,
    val imageUrl: String?,
    /** Epoch milliseconds (UTC instant), parsed from the API's ISO-8601 string. */
    val createdAt: Long,
    val likeCount: Int,
    val commentCount: Int,
    val isLiked: Boolean,
    val isBookmarked: Boolean,
    val isMine: Boolean,
)
