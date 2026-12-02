package co.bitfuse.connecthub.data.repository

import co.bitfuse.connecthub.core.common.dispatcher.DispatcherProvider
import co.bitfuse.connecthub.core.media.ImagePreparer
import co.bitfuse.connecthub.core.network.ConnectHubApi
import co.bitfuse.connecthub.core.network.StorageUploadApi
import co.bitfuse.connecthub.core.network.apiCall
import co.bitfuse.connecthub.core.network.dto.UploadRequestDto
import co.bitfuse.connecthub.core.network.orThrow
import co.bitfuse.connecthub.domain.model.ImagePurpose
import co.bitfuse.connecthub.domain.model.UploadedImage
import co.bitfuse.connecthub.domain.repository.MediaRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import javax.inject.Inject

/**
 * Uploading a photo (step 8B), the backend's Phase 6 flow:
 *
 *   1. prepare on the phone: upright, at most 2048 px, JPEG      (ImagePreparer)
 *   2. POST /media/uploads {purpose, contentType, sizeBytes}    -> mediaId + a signed form
 *   3. POST <form url>, multipart/form-data: fields, then "file" -> 204, stored
 *   4. POST /media/{id}/complete                                -> the server checks the
 *                                                                 object and queues processing
 *   5. GET /media/{id} until READY (resized, EXIF/GPS removed)   -> the image URLs
 *
 * The post or profile then refers to the photo by mediaId. No base64 anywhere,
 * and no image bytes in any database.
 */
class MediaRepositoryImpl @Inject constructor(
    private val api: ConnectHubApi,
    private val storage: StorageUploadApi,
    private val preparer: ImagePreparer,
    private val json: Json,
    private val dispatchers: DispatcherProvider,
) : MediaRepository {

    override suspend fun uploadImage(contentUri: String, purpose: ImagePurpose): UploadedImage =
        withContext(dispatchers.io) {
            val image = preparer.prepare(contentUri)
            val upload = apiCall(json) {
                api.createUpload(UploadRequestDto(purpose.apiValue, image.contentType, image.bytes.size.toLong()))
            }

            val text = "text/plain".toMediaType()
            val fields: Map<String, RequestBody> = upload.upload.fields.mapValues { (_, value) -> value.toRequestBody(text) }
            val file = MultipartBody.Part.createFormData(
                "file",
                "photo.jpg",
                image.bytes.toRequestBody(image.contentType.toMediaType()),
            )
            apiCall(json) { storage.upload(upload.upload.url, fields, file).orThrow() }

            var media = apiCall(json) { api.completeUpload(upload.mediaId) }
            var waited = 0L
            while (media.status != "READY") {
                if (media.status == "FAILED") throw IOException(media.failureReason ?: "The photo couldn't be processed.")
                if (waited >= MAX_WAIT_MS) throw IOException("The photo is taking too long to process. Try again.")
                delay(POLL_MS)
                waited += POLL_MS
                media = apiCall(json) { api.getMedia(upload.mediaId) }
            }
            val url = media.variants["large"] ?: media.variants["avatar"] ?: media.variants.values.first()
            UploadedImage(mediaId = media.id, url = url)
        }

    private companion object {
        const val POLL_MS = 300L
        const val MAX_WAIT_MS = 15_000L
    }
}
