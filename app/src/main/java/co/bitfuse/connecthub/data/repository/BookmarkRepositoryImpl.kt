package co.bitfuse.connecthub.data.repository

import co.bitfuse.connecthub.core.common.dispatcher.DispatcherProvider
import co.bitfuse.connecthub.core.network.ConnectHubApi
import co.bitfuse.connecthub.core.network.apiCall
import co.bitfuse.connecthub.data.feed.PostDao
import co.bitfuse.connecthub.data.mapper.toDomain
import co.bitfuse.connecthub.data.mapper.toEntity
import co.bitfuse.connecthub.domain.model.Post
import co.bitfuse.connecthub.domain.repository.BookmarkRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import javax.inject.Inject

/** Bookmarks on the server (step 8A): GET /me/bookmarks, DELETE /posts/{id}/bookmark. */
class BookmarkRepositoryImpl @Inject constructor(
    private val api: ConnectHubApi,
    private val postDao: PostDao,
    private val json: Json,
    private val dispatchers: DispatcherProvider,
) : BookmarkRepository {

    override fun observeBookmarks(): Flow<List<Post>> =
        postDao.observeBookmarkedPosts().map { posts -> posts.map { it.toDomain() } }

    override suspend fun refreshBookmarks() {
        withContext(dispatchers.io) {
            val page = apiCall(json) { api.getBookmarks(limit = 50) }
            postDao.replaceBookmarks(page.items.map { it.toEntity() })
        }
    }

    override suspend fun removeBookmark(postId: String) {
        withContext(dispatchers.io) {
            val wasBookmarked = postDao.getPostById(postId)?.isBookmarked ?: true
            postDao.setBookmarkState(postId = postId, isBookmarked = false) // gone from the list at once
            try {
                postDao.upsertPost(apiCall(json) { api.removeBookmark(postId) }.toEntity())
            } catch (error: Exception) {
                postDao.setBookmarkState(postId = postId, isBookmarked = wasBookmarked)
                throw error
            }
        }
    }
}
