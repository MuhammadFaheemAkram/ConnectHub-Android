package co.bitfuse.connecthub.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import co.bitfuse.connecthub.core.common.dispatcher.DispatcherProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** A photo ready to upload: JPEG bytes. */
class PreparedImage(val bytes: ByteArray, val contentType: String = "image/jpeg")

/** An interface so the upload repository can be tested without Android's image classes. */
interface ImagePreparer {
    suspend fun prepare(contentUri: String): PreparedImage
}

/**
 * The phone's half of the image pipeline (step 8B). A camera photo is 4000 px
 * wide, several MB, often HEIC (which the server doesn't accept) and stored
 * SIDEWAYS with an EXIF "rotate me" tag. So before uploading:
 *
 *   1. read only the size (inJustDecodeBounds) and pick a power-of-2 sample
 *      size, so a 12-megapixel photo is never fully loaded into memory;
 *   2. decode, then ROTATE by the EXIF orientation (re-encoding drops EXIF,
 *      so the rotation must be applied to the pixels first);
 *   3. scale to at most 2048 px on the long side, encode JPEG at quality 85.
 *
 * Typically 300-600 KB instead of 4 MB: faster on mobile data, and the
 * server's own processing (resize, strip GPS/EXIF) still runs on its side.
 */
@Singleton
class AndroidImagePreparer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatchers: DispatcherProvider,
) : ImagePreparer {

    override suspend fun prepare(contentUri: String): PreparedImage = withContext(dispatchers.io) {
        val uri = Uri.parse(contentUri)
        val resolver = context.contentResolver

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            ?: throw IOException("The photo can't be opened.")
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("That file isn't a photo the app can read.")

        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: throw IOException("The photo can't be read.")

        val orientation = resolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL

        val upright = scaleAndRotate(decoded, orientation)
        val output = ByteArrayOutputStream()
        upright.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)
        if (upright !== decoded) upright.recycle()
        decoded.recycle()
        PreparedImage(output.toByteArray())
    }

    private fun scaleAndRotate(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        val longSide = maxOf(bitmap.width, bitmap.height)
        if (longSide > MAX_SIDE) {
            val scale = MAX_SIDE.toFloat() / longSide
            matrix.postScale(scale, scale)
        }
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.postRotate(90f); matrix.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.postRotate(270f); matrix.postScale(-1f, 1f) }
        }
        if (matrix.isIdentity) return bitmap
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private companion object {
        const val MAX_SIDE = 2048
        const val JPEG_QUALITY = 85
    }
}
