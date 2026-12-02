package co.bitfuse.connecthub.data.repository

import co.bitfuse.connecthub.core.common.dispatcher.DispatcherProvider
import co.bitfuse.connecthub.core.network.ConnectHubApi
import co.bitfuse.connecthub.core.network.apiCall
import co.bitfuse.connecthub.core.network.orThrow
import co.bitfuse.connecthub.core.network.dto.CreateCommentRequestDto
import co.bitfuse.connecthub.data.comment.CommentDao
import co.bitfuse.connecthub.data.feed.PostDao
import co.bitfuse.connecthub.data.mapper.toDomain
import co.bitfuse.connecthub.data.mapper.toEntity
import co.bitfuse.connecthub.domain.model.Comment
import co.bitfuse.connecthub.domain.repository.CommentRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject

class CommentRepositoryImpl @Inject constructor(
    private val api: ConnectHubApi,
    private val commentDao: CommentDao,
    private val postDao: PostDao,
    private val json: Json,
    private val dispatchers: DispatcherProvider,
) : CommentRepository {

    override fun observeComments(postId: String): Flow<List<Comment>> =
        commentDao.observeComments(postId).map { comments -> comments.map { it.toDomain() } }

    override suspend fun refreshComments(postId: String) {
        withContext(dispatchers.io) {
            ensurePostCached(postId) // comments point at their post (foreign key)
            val page = apiCall(json) { api.getComments(postId) }
            commentDao.replaceComments(postId, page.items.map { it.toEntity() })
        }
    }

    override suspend fun addComment(postId: String, text: String): Comment = withContext(dispatchers.io) {
        ensurePostCached(postId)
        val request = CreateCommentRequestDto(text = text, clientId = UUID.randomUUID().toString())
        val comment = apiCall(json) { api.addComment(postId, request) }.toEntity()
        commentDao.upsertComment(comment)
        postDao.updateCommentCount(postId = postId, delta = 1)
        comment.toDomain()
    }

    override suspend fun deleteComment(commentId: String) {
        withContext(dispatchers.io) {
            val comment = commentDao.getComment(commentId) ?: return@withContext
            if (!comment.canDelete) return@withContext
            apiCall(json) { api.deleteComment(commentId).orThrow() }
            commentDao.deleteComment(commentId)
            postDao.updateCommentCount(postId = comment.postId, delta = -1)
        }
    }

    private suspend fun ensurePostCached(postId: String) {
        if (postDao.getPostById(postId) == null) {
            postDao.upsertPost(apiCall(json) { api.getPost(postId) }.toEntity())
        }
    }
}
