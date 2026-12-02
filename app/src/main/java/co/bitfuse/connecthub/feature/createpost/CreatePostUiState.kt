package co.bitfuse.connecthub.feature.createpost

data class CreatePostUiState(
    val content: String = "",
    /** Step 8B: an uploaded photo instead of a typed image URL. */
    val photo: PhotoUploadState = PhotoUploadState.None,
    val isSubmitting: Boolean = false,
    val contentError: String? = null,
    val generalError: String? = null,
) {
    val remainingCharacters: Int = 280 - content.length
    val isPhotoUploading: Boolean = photo is PhotoUploadState.Uploading

    /** Not while the photo is still uploading, and not with a photo that failed (remove or retry it). */
    val canSubmit: Boolean = content.isNotBlank() &&
        content.length <= 280 &&
        !isSubmitting &&
        photo !is PhotoUploadState.Uploading &&
        photo !is PhotoUploadState.Failed
}

sealed interface CreatePostEffect {
    data object NavigateBack : CreatePostEffect
    data class ShowSnackbar(val message: String) : CreatePostEffect
}
