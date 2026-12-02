package co.bitfuse.connecthub.domain.usecase

import co.bitfuse.connecthub.domain.model.ImagePurpose
import co.bitfuse.connecthub.domain.model.UploadedImage
import co.bitfuse.connecthub.domain.repository.MediaRepository
import javax.inject.Inject

class UploadImageUseCase @Inject constructor(
    private val mediaRepository: MediaRepository,
) {
    suspend operator fun invoke(contentUri: String, purpose: ImagePurpose): UploadedImage =
        mediaRepository.uploadImage(contentUri, purpose)
}
