package co.bitfuse.connecthub.data.comment

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import co.bitfuse.connecthub.data.feed.PostEntity

/** A cached comment (Room v5, step 8A): the API's CommentResponse for this viewer. */
@Entity(
    tableName = "comments",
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
data class CommentEntity(
    @PrimaryKey val id: String,
    val postId: String,
    val authorId: String,
    val authorName: String,
    val authorHandle: String,
    val authorAvatarUrl: String?,
    val text: String,
    val createdAt: Long,
    val isMine: Boolean,
    /** Mine, or on my post: the server decides, the app only shows the button. */
    val canDelete: Boolean,
)
