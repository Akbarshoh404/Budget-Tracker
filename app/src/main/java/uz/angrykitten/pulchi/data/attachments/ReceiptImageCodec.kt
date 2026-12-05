package uz.angrykitten.pulchi.data.attachments

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import java.io.File
import java.io.InputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Turns a camera / gallery image into a receipt JPEG: longest edge at most [MAX_EDGE] px,
 * EXIF rotation applied, quality [QUALITY]. Pure sizing maths is separate for tests.
 */
object ReceiptImageCodec {
    const val MAX_EDGE = 1600
    const val QUALITY = 80

    /** Largest power-of-two subsample that still leaves the longest edge ≥ [maxEdge]. */
    fun sampleSizeFor(width: Int, height: Int, maxEdge: Int = MAX_EDGE): Int {
        var sample = 1
        val longest = max(width, height)
        while (longest / (sample * 2) >= maxEdge) sample *= 2
        return sample
    }

    /** Size after scaling so the longest edge is at most [maxEdge] (never upscales). */
    fun targetSize(width: Int, height: Int, maxEdge: Int = MAX_EDGE): Pair<Int, Int> {
        val longest = max(width, height)
        if (longest <= maxEdge || longest <= 0) return width to height
        val scale = maxEdge.toDouble() / longest
        return (width * scale).roundToInt().coerceAtLeast(1) to (height * scale).roundToInt().coerceAtLeast(1)
    }

    /**
     * Decodes the image [open] yields (called up to three times: bounds, EXIF, pixels) and writes the
     * receipt JPEG to [out]. Returns false (and leaves no file) when it isn't a readable image.
     */
    fun compress(open: () -> InputStream?, out: File): Boolean {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open()?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return false
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false

        val rotation = runCatching {
            open()?.use {
                when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0
        }.getOrDefault(0)

        val decoded = open()?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply {
                inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight)
            })
        } ?: return false

        val (w, h) = targetSize(decoded.width, decoded.height)
        val matrix = Matrix().apply {
            if (w != decoded.width || h != decoded.height) postScale(w / decoded.width.toFloat(), h / decoded.height.toFloat())
            if (rotation != 0) postRotate(rotation.toFloat())
        }
        val finalBitmap = if (matrix.isIdentity) decoded
        else Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)

        return try {
            out.parentFile?.mkdirs()
            out.outputStream().use { finalBitmap.compress(Bitmap.CompressFormat.JPEG, QUALITY, it) }
        } catch (e: Exception) {
            out.delete()
            false
        } finally {
            if (finalBitmap !== decoded) finalBitmap.recycle()
            decoded.recycle()
        }
    }
}
