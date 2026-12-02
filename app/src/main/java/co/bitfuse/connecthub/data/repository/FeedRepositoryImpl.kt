package co.bitfuse.connecthub.data.repository

import co.bitfuse.connecthub.core.common.dispatcher.DispatcherProvider
import co.bitfuse.connecthub.core.network.ConnectHubApi
import co.bitfuse.connecthub.core.network.apiCall
import co.bitfuse.connecthub.data.feed.PostDao
import co.bitfuse.connecthub.data.feed.PostEntity
import co.bitfuse.connecthub.data.mapper.toDomain
import co.bitfuse.connecthub.data.mapper.toEntity
import co.bitfuse.connecthub.domain.model.FeedScope
import co.bitfuse.connecthub.domain.model.Post
import co.bitfuse.connecthub.domain.repository.FeedRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The home feeds from GET /feed (step 8A), cached in Room.
 *
 * CURSORS, not pages: the server answers {items, nextCursor}; the cursor
 * ("older than this post") is kept per feed in memory. After the app was
 * killed there's no cursor until the next refresh, so "load more" waits for
 * a refresh instead of guessing.
 *
 * LIKE and BOOKMARK are OPTIMISTIC: the heart turns red at once, the request
 * runs, and the server's answer (the true count) replaces the guess. If the
 * request fails, the guess is rolled back and the error shown.
 */
@Singleton
class FeedRepositoryImpl @Inject constructor(
    private val api: ConnectHubApi,
    private val postDao: PostDao,
    private val json: Json,
    private val dispatchers: DispatcherProvider,
) : FeedRepository {

    private val nextCursors = ConcurrentHashMap<FeedScope, String>()

    override fun observeFeed(scope: FeedScope): Flow<List<Post>> =
        postDao.observeFeed(scope.apiValue).map { posts -> posts.map { it.toDomain() } }

    override suspend fun refreshFeed(scope: FeedScope): Boolean = withContext(dispatchers.io) {
        val page = apiCall(json) { api.getFeed(scope = scope.apiValue) }
        postDao.replaceFeed(scope.apiValue, page.items.map { it.toEntity() })
        rememberCursor(scope, page.nextCursor)
    }

    override suspend fun loadMoreFeed(scope: FeedScope): Boolean = withContext(dispatchers.io) {
        val cursor = nextCursors[scope] ?: return@withContext false
        val page = apiCall(json) { api.getFeed(scope = scope.apiValue, cursor = cursor) }
        postDao.appendToFeed(scope.apiValue, page.items.map { it.toEntity() })
        rememberCursor(scope, page.nextCursor)
    }

    private fun rememberCursor(scope: FeedScope, cursor: String?): Boolean {
        if (cursor == null) nextCursors.remove(scope) else nextCursors[scope] = cursor
        return cursor != null
    }

    override suspend fun likePost(postId: String) {
        withContext(dispatchers.io) {
            val cached = cachedOrFetched(postId)
            val liking = !cached.isLiked
            postDao.updateLikeState(
                postId = postId,
                isLiked = liking,
                likeCount = (cached.likeCount + if (liking) 1 else -1).coerceAtLeast(0),
            )
            try {
                // PUT = like, DELETE = unlike: both idempotent, so a retry never double-counts.
                val remote = apiCall(json) { if (liking) api.like(postId) else api.unlike(postId) }
                postDao.upsertPost(remote.toEntity())
            } catch (error: Exception) {
                postDao.updateLikeState(postId = postId, isLiked = cached.isLiked, likeCount = cached.likeCount)
                throw error
            }
        }
    }

    override suspend fun bookmarkPost(postId: String) {
        withContext(dispatchers.io) {
            val cached = cachedOrFetched(postId)
            val saving = !cached.isBookmarked
            postDao.setBookmarkState(postId = postId, isBookmarked = saving)
            try {
                val remote = apiCall(json) { if (saving) api.bookmark(postId) else api.removeBookmark(postId) }
                postDao.upsertPost(remote.toEntity())
            } catch (error: Exception) {
                postDao.setBookmarkState(postId = postId, isBookmarked = cached.isBookmarked)
                throw error
            }
        }
    }

    private suspend fun cachedOrFetched(postId: String): PostEntity =
        postDao.getPostById(postId)
            ?: apiCall(json) { api.getPost(postId) }.toEntity().also { postDao.upsertPost(it) }
}
