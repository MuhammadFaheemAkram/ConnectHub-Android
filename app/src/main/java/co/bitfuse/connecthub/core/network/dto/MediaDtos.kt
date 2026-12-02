package co.bitfuse.connecthub.core.network.dto

import kotlinx.serialization.Serializable

/** POST /media/uploads: "I'm going to upload this many bytes of JPEG for a post." */
@Serializable
data class UploadRequestDto(
    val purpose: String,
    val contentType: String,
    val sizeBytes: Long,
)

/** Where and how to upload: a multipart form, signed by the server for THIS file only. */
@Serializable
data class UploadFormDto(
    val url: String,
    /** Opaque: sent back as they are, BEFORE the file (the storage checks them first). */
    val fields: Map<String, String>,
)

@Serializable
data class UploadResponseDto(
    val mediaId: String,
    val upload: UploadFormDto,
    val maxBytes: Long,
    val expiresAt: String,
)

/** PENDING -> UPLOADED -> READY (or FAILED, with a reason the app can show). */
@Serializable
data class MediaDto(
    val id: String,
    val purpose: String,
    val status: String,
    val width: Int? = null,
    val height: Int? = null,
    /** "large"/"thumb" for posts, "avatar"/"small" for avatars: name -> URL. */
    val variants: Map<String, String> = emptyMap(),
    val failureReason: String? = null,
)
