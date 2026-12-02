package co.bitfuse.connecthub.domain.usecase

import co.bitfuse.connecthub.domain.model.Post
import co.bitfuse.connecthub.domain.repository.PostRepository
import javax.inject.Inject

class CreatePostUseCase @Inject constructor(
    private val postRepository: PostRepository,
) {
    /** mediaId: a photo already uploaded with UploadImageUseCase (step 8B), or null for text only. */
    suspend operator fun invoke(content: String, mediaId: String?): Post {
        return postRepository.createPost(
            content = content.trim(),
            mediaId = mediaId?.takeIf { it.isNotBlank() },
        )
    }
}
