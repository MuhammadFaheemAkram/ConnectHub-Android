package co.bitfuse.connecthub.data.feed

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * Posts, feeds and bookmarks in Room (v5, step 8A).
 *
 * @Upsert, NOT @Insert(REPLACE): SQLite's REPLACE deletes the old row and
 * inserts a new one, and the DELETE fires ON DELETE CASCADE: refreshing one
 * post would silently remove it from every feed and drop its comments.
 * @Upsert updates the row in place.
 */
@Dao
interface PostDao {
    // ------------------------------------------------------------ feeds

    @Query(
        """
        SELECT posts.* FROM feed_items
        INNER JOIN posts ON posts.id = feed_items.postId
        WHERE feed_items.scope = :scope
        ORDER BY feed_items.position ASC
        """,
    )
    fun observeFeed(scope: String): Flow<List<PostEntity>>

    @Query("DELETE FROM feed_items WHERE scope = :scope")
    suspend fun clearFeed(scope: String)

    @Query("SELECT MAX(position) FROM feed_items WHERE scope = :scope")
    suspend fun maxPosition(scope: String): Long?

    @Query("SELECT MIN(position) FROM feed_items WHERE scope = :scope")
    suspend fun minPosition(scope: String): Long?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFeedItems(items: List<FeedItemEntity>)

    /** Page 1 from the server: the feed becomes exactly these posts, in this order. */
    @Transaction
    suspend fun replaceFeed(scope: String, posts: List<PostEntity>) {
        clearFeed(scope)
        upsertPosts(posts)
        insertFeedItems(posts.mapIndexed { index, post -> FeedItemEntity(scope, post.id, index.toLong()) })
    }

    /** The next page: after what's there. A post already in the feed keeps its place (IGNORE). */
    @Transaction
    suspend fun appendToFeed(scope: String, posts: List<PostEntity>) {
        upsertPosts(posts)
        val start = (maxPosition(scope) ?: -1L) + 1
        insertFeedItems(posts.mapIndexed { index, post -> FeedItemEntity(scope, post.id, start + index) })
    }

    /** A post I just created: on top, without waiting for a refresh. */
    @Transaction
    suspend fun prependToFeed(scope: String, postId: String) {
        val top = (minPosition(scope) ?: 0L) - 1
        insertFeedItems(listOf(FeedItemEntity(scope, postId, top)))
    }

    // ------------------------------------------------------------ posts

    @Query("SELECT * FROM posts WHERE authorId = :authorId ORDER BY createdAt DESC")
    fun observePostsByAuthor(authorId: String): Flow<List<PostEntity>>

    @Query("SELECT * FROM posts WHERE id = :postId LIMIT 1")
    fun observePost(postId: String): Flow<PostEntity?>

    @Query("SELECT * FROM posts WHERE id = :postId LIMIT 1")
    suspend fun getPostById(postId: String): PostEntity?

    @Upsert
    suspend fun upsertPosts(posts: List<PostEntity>)

    /** The server says it's gone (deleted, or its author is hidden now): out of every feed too (CASCADE). */
    @Query("DELETE FROM posts WHERE id = :postId")
    suspend fun deletePost(postId: String)

    @Upsert
    suspend fun upsertPost(post: PostEntity)

    @Query("UPDATE posts SET isLiked = :isLiked, likeCount = :likeCount WHERE id = :postId")
    suspend fun updateLikeState(postId: String, isLiked: Boolean, likeCount: Int)

    @Query("UPDATE posts SET commentCount = CASE WHEN commentCount + :delta < 0 THEN 0 ELSE commentCount + :delta END WHERE id = :postId")
    suspend fun updateCommentCount(postId: String, delta: Int)

    // ------------------------------------------------------------ bookmarks

    @Query("UPDATE posts SET isBookmarked = :isBookmarked WHERE id = :postId")
    suspend fun updateBookmarkFlag(postId: String, isBookmarked: Boolean)

    @Upsert
    suspend fun upsertBookmark(bookmarkedPost: BookmarkedPostEntity)

    @Query("DELETE FROM bookmarked_posts WHERE postId = :postId")
    suspend fun deleteBookmark(postId: String)

    @Query("DELETE FROM bookmarked_posts")
    suspend fun clearBookmarks()

    @Query("SELECT posts.* FROM posts INNER JOIN bookmarked_posts ON posts.id = bookmarked_posts.postId ORDER BY bookmarked_posts.bookmarkedAt DESC")
    fun observeBookmarkedPosts(): Flow<List<PostEntity>>

    @Transaction
    suspend fun setBookmarkState(
        postId: String,
        isBookmarked: Boolean,
        bookmarkedAt: Long = System.currentTimeMillis(),
    ) {
        updateBookmarkFlag(postId = postId, isBookmarked = isBookmarked)
        if (isBookmarked) {
            upsertBookmark(BookmarkedPostEntity(postId = postId, bookmarkedAt = bookmarkedAt))
        } else {
            deleteBookmark(postId)
        }
    }

    /**
     * GET /me/bookmarks answers most recently saved first, without the save
     * time: descending fake timestamps keep that order in the cache.
     */
    @Transaction
    suspend fun replaceBookmarks(posts: List<PostEntity>, nowMillis: Long = System.currentTimeMillis()) {
        clearBookmarks()
        upsertPosts(posts)
        posts.forEachIndexed { index, post ->
            upsertBookmark(BookmarkedPostEntity(postId = post.id, bookmarkedAt = nowMillis - index))
        }
    }
}
