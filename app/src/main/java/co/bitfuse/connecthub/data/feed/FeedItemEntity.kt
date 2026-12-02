package co.bitfuse.connecthub.data.feed

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/**
 * "Post X is in feed S at position P" (Room v5, step 8A).
 *
 * The SERVER decides the order (newest first, keyset cursor), and the app
 * keeps it as received: page 1 gets positions 0..19, the next page 20..39.
 * The fake era sorted the cache by createdAt and kept a page number on the
 * post itself; with two feeds sharing the same posts that no longer works.
 *
 * ON DELETE CASCADE: a post removed from the cache leaves every feed.
 */
@Entity(
    tableName = "feed_items",
    primaryKeys = ["scope", "postId"],
    foreignKeys = [
        ForeignKey(
            entity = PostEntity::class,
            parentColumns = ["id"],
            childColumns = ["postId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["postId"])],
)
data class FeedItemEntity(
    /** FeedScope.apiValue: "everyone" or "following". */
    val scope: String,
    val postId: String,
    val position: Long,
)
