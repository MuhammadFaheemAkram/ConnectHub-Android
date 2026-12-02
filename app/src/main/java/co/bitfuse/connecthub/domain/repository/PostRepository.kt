package co.bitfuse.connecthub.domain.repository

import co.bitfuse.connecthub.domain.model.Post
import kotlinx.coroutines.flow.Flow

interface PostRepository {
    fun observePost(postId: String): Flow<Post?>
    suspend fun refreshPost(postId: String)
    /** Step 8B: an uploaded photo by mediaId (UploadImageUseCase), never a URL typed by the user. */
    suspend fun createPost(content: String, mediaId: String?): Post
}
