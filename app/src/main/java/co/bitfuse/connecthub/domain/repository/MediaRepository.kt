package co.bitfuse.connecthub.domain.repository

import co.bitfuse.connecthub.domain.model.ImagePurpose
import co.bitfuse.connecthub.domain.model.UploadedImage

interface MediaRepository {
    /**
     * Prepare the photo at [contentUri] (a gallery or camera content:// URI),
     * upload it, and wait until the server has processed it (step 8B).
     */
    suspend fun uploadImage(contentUri: String, purpose: ImagePurpose): UploadedImage
}
