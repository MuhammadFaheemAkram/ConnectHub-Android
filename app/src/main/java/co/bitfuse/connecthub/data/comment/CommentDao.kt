package co.bitfuse.connecthub.data.comment

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CommentDao {
    @Query("SELECT * FROM comments WHERE postId = :postId ORDER BY createdAt ASC")
    fun observeComments(postId: String): Flow<List<CommentEntity>>

    @Upsert
    suspend fun upsertComments(comments: List<CommentEntity>)

    @Upsert
    suspend fun upsertComment(comment: CommentEntity)

    @Query("DELETE FROM comments WHERE id = :commentId")
    suspend fun deleteComment(commentId: String)

    @Query("DELETE FROM comments WHERE postId = :postId")
    suspend fun clearComments(postId: String)

    @Query("SELECT * FROM comments WHERE id = :commentId LIMIT 1")
    suspend fun getComment(commentId: String): CommentEntity?

    /** The server's list replaces the cache: comments deleted elsewhere disappear too. */
    @Transaction
    suspend fun replaceComments(postId: String, comments: List<CommentEntity>) {
        clearComments(postId)
        upsertComments(comments)
    }
}
