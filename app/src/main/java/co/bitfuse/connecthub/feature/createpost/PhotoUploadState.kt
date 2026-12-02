package co.bitfuse.connecthub.feature.createpost

/**
 * A photo the user picked, while and after it uploads (step 8B). The preview
 * shows the LOCAL photo at once; the upload runs in the background, so by the
 * time the user has typed the text, the photo is usually already on the server.
 */
sealed interface PhotoUploadState {
    data object None : PhotoUploadState

    data class Uploading(val localUri: String) : PhotoUploadState

    data class Ready(val localUri: String, val mediaId: String, val url: String) : PhotoUploadState

    data class Failed(val localUri: String, val message: String) : PhotoUploadState
}

val PhotoUploadState.previewUri: String?
    get() = when (this) {
        PhotoUploadState.None -> null
        is PhotoUploadState.Uploading -> localUri
        is PhotoUploadState.Ready -> localUri
        is PhotoUploadState.Failed -> localUri
    }
