package co.bitfuse.connecthub.core.network

import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.PartMap
import retrofit2.http.Url

/**
 * The upload itself (step 8B): multipart/form-data, straight to the object
 * storage (RustFS in development, S3 or R2 in production), at the URL the API
 * signed for this one file.
 *
 * WHY NOT THROUGH THE API PROCESS? The bytes would travel twice (phone -> API
 * -> storage) and tie up an API worker for the whole upload on a slow mobile
 * connection. The API stays in charge anyway: it signs the form (this key,
 * JPEG, at most N bytes, 15 minutes), checks the result, and processes it.
 *
 * Sent with the PUBLIC OkHttp client: the storage must never see our tokens.
 * The `fields` go first, then the file named "file": the storage reads the
 * policy before the bytes.
 */
interface StorageUploadApi {
    @Multipart
    @POST
    suspend fun upload(
        @Url url: String,
        @PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>,
        @Part file: MultipartBody.Part,
    ): Response<Unit>
}
