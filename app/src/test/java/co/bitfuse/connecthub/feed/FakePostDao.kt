package co.bitfuse.connecthub.feed

import co.bitfuse.connecthub.data.feed.BookmarkedPostEntity
import co.bitfuse.connecthub.data.feed.FeedItemEntity
import co.bitfuse.connecthub.data.feed.PostDao
import co.bitfuse.connecthub.data.feed.PostEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/** PostDao in memory (step 8A): posts, feed positions and bookmarks, like the Room tables. */
class FakePostDao : PostDao {
    private val posts = MutableStateFlow<Map<String, PostEntity>>(emptyMap())
    private val feedItems = MutableStateFlow<List<FeedItemEntity>>(emptyList())
    private val bookmarks = MutableStateFlow<Map<String, BookmarkedPostEntity>>(emptyMap())

    fun feedItems(scope: String): List<FeedItemEntity> = feedItems.value.filter { it.scope == scope }.sortedBy { it.position }

    fun bookmarkedIds(): List<String> = bookmarks.value.values.sortedByDescending { it.bookmarkedAt }.map { it.postId }

    override fun observeFeed(scope: String): Flow<List<PostEntity>> =
        combine(posts, feedItems) { all, items ->
            items.filter { it.scope == scope }.sortedBy { it.position }.mapNotNull { all[it.postId] }
        }

    override suspend fun clearFeed(scope: String) {
        feedItems.value = feedItems.value.filterNot { it.scope == scope }
    }

    override suspend fun maxPosition(scope: String): Long? = feedItems(scope).maxOfOrNull { it.position }

    override suspend fun minPosition(scope: String): Long? = feedItems(scope).minOfOrNull { it.position }

    override suspend fun insertFeedItems(items: List<FeedItemEntity>) {
        val existing = feedItems.value.map { it.scope to it.postId }.toSet()
        feedItems.value = feedItems.value + items.filterNot { (it.scope to it.postId) in existing } // IGNORE
    }

    override fun observePostsByAuthor(authorId: String): Flow<List<PostEntity>> =
        posts.map { all -> all.values.filter { it.authorId == authorId }.sortedByDescending { it.createdAt } }

    override fun observePost(postId: String): Flow<PostEntity?> = posts.map { it[postId] }

    override suspend fun getPostById(postId: String): PostEntity? = posts.value[postId]

    override suspend fun upsertPosts(posts: List<PostEntity>) {
        this.posts.value = this.posts.value + posts.associateBy { it.id }
    }

    override suspend fun deletePost(postId: String) {
        posts.value = posts.value - postId
        feedItems.value = feedItems.value.filterNot { it.postId == postId } // CASCADE
        bookmarks.value = bookmarks.value - postId
    }

    override suspend fun upsertPost(post: PostEntity) = upsertPosts(listOf(post))

    override suspend fun updateLikeState(postId: String, isLiked: Boolean, likeCount: Int) {
        val post = posts.value[postId] ?: return
        upsertPost(post.copy(isLiked = isLiked, likeCount = likeCount))
    }

    override suspend fun updateCommentCount(postId: String, delta: Int) {
        val post = posts.value[postId] ?: return
        upsertPost(post.copy(commentCount = (post.commentCount + delta).coerceAtLeast(0)))
    }

    override suspend fun updateBookmarkFlag(postId: String, isBookmarked: Boolean) {
        val post = posts.value[postId] ?: return
        upsertPost(post.copy(isBookmarked = isBookmarked))
    }

    override suspend fun upsertBookmark(bookmarkedPost: BookmarkedPostEntity) {
        bookmarks.value = bookmarks.value + (bookmarkedPost.postId to bookmarkedPost)
    }

    override suspend fun deleteBookmark(postId: String) {
        bookmarks.value = bookmarks.value - postId
    }

    override suspend fun clearBookmarks() {
        bookmarks.value = emptyMap()
    }

    override fun observeBookmarkedPosts(): Flow<List<PostEntity>> =
        combine(posts, bookmarks) { all, saved ->
            saved.values.sortedByDescending { it.bookmarkedAt }.mapNotNull { all[it.postId] }
        }
}
