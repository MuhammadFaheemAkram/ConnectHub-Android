package co.bitfuse.connecthub.media

import co.bitfuse.connecthub.domain.model.ImagePurpose
import co.bitfuse.connecthub.domain.model.UploadedImage
import co.bitfuse.connecthub.domain.repository.MediaRepository
import kotlinx.coroutines.CompletableDeferred

/** Uploads finish when the test says so (`finish()` / `fail()`), so "while uploading" can be tested. */
class FakeMediaRepository : MediaRepository {
    private var pending = CompletableDeferred<UploadedImage>()
    val uploads = mutableListOf<Pair<String, ImagePurpose>>()

    override suspend fun uploadImage(contentUri: String, purpose: ImagePurpose): UploadedImage {
        uploads += contentUri to purpose
        return pending.await()
    }

    fun finish(mediaId: String = "media-1", url: String = "http://storage/media-1/large.jpg") {
        pending.complete(UploadedImage(mediaId, url))
        pending = CompletableDeferred()
    }

    fun fail(message: String) {
        pending.completeExceptionally(IllegalStateException(message))
        pending = CompletableDeferred()
    }
}
