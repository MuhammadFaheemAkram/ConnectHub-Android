package co.bitfuse.connecthub.domain.model

/**
 * A photo the server has stored and processed (step 8B). The post or the
 * profile refers to it by mediaId; `url` is the processed image, for the
 * preview. Image BYTES never go into the database, here or on the server:
 * they live in object storage, and the database keeps the key.
 */
data class UploadedImage(
    val mediaId: String,
    val url: String,
)

/** What the image is for: the server makes different sizes (avatar: 400 + 96 squares; post: 1600 + 480). */
enum class ImagePurpose(val apiValue: String) {
    Post("POST"),
    Avatar("AVATAR"),
}

/** Edit profile: what happens to the avatar on Save. */
sealed interface AvatarChange {
    data object Keep : AvatarChange

    data object Remove : AvatarChange

    data class NewPhoto(val mediaId: String) : AvatarChange
}
