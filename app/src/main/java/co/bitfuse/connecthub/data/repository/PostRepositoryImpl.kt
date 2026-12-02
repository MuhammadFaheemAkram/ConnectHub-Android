package co.bitfuse.connecthub.data.repository

import co.bitfuse.connecthub.core.common.dispatcher.DispatcherProvider
import co.bitfuse.connecthub.core.network.ApiException
import co.bitfuse.connecthub.core.network.ConnectHubApi
import co.bitfuse.connecthub.core.network.apiCall
import co.bitfuse.connecthub.core.network.dto.CreatePostRequestDto
import co.bitfuse.connecthub.data.feed.PostDao
import co.bitfuse.connecthub.data.mapper.toDomain
import co.bitfuse.connecthub.data.mapper.toEntity
import co.bitfuse.connecthub.domain.model.FeedScope
import co.bitfuse.connecthub.domain.model.Post
import co.bitfuse.connecthub.domain.repository.PostRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject

class PostRepositoryImpl @Inject constructor(
    private val api: ConnectHubApi,
    private val postDao: PostDao,
    private val json: Json,
    private val dispatchers: DispatcherProvider,
) : PostRepository {

    override fun observePost(postId: String): Flow<Post?> =
        postDao.observePost(postId).map { it?.toDomain() }

    override suspend fun refreshPost(postId: String) {
        withContext(dispatchers.io) {
            try {
                postDao.upsertPost(apiCall(json) { api.getPost(postId) }.toEntity())
            } catch (error: ApiException) {
                // Deleted (or its author is hidden from me now): drop the stale copy.
                if (error.httpStatus == 404) postDao.deletePost(postId)
                throw error
            }
        }
    }

    /**
     * POST /posts with a clientId made HERE, once: OkHttp's automatic retry
     * (a dropped connection) resends the same body, and the server answers
     * with the first post instead of creating a second.
     */
    override suspend fun createPost(content: String, imageUrl: String?): Post = withContext(dispatchers.io) {
        val request = CreatePostRequestDto(content = content, imageUrl = imageUrl, clientId = UUID.randomUUID().toString())
        val post = apiCall(json) { api.createPost(request) }.toEntity()
        postDao.upsertPost(post)
        // On top of both feeds right away (mine are in "Following" too); the next refresh confirms it.
        for (scope in FeedScope.entries) {
            postDao.prependToFeed(scope.apiValue, post.id)
        }
        post.toDomain()
    }
}
