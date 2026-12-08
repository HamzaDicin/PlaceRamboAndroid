package com.placerambo.app.data.photo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.placerambo.app.domain.Limits
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.roundToInt

class PhotoException(message: String) : Exception(message)

/**
 * Makes upload-ready photos, like compressImage() in the website's js/data.js:
 * longest side at most 1400 px, JPEG at quality 0.82. The phone's EXIF rotation is applied
 * (browsers do that on their own) and the location and other metadata are dropped.
 */
@Singleton
class PhotoProcessor @Inject constructor(@ApplicationContext private val context: Context) {
    private val dir get() = File(context.cacheDir, "photos").apply { mkdirs() }

    /** A new file for the camera to write to (shared through the FileProvider path "camera/"). */
    fun newCameraFile(): File = File(File(context.cacheDir, "camera").apply { mkdirs() }, "${UUID.randomUUID()}.jpg")

    /** Reads [uri], resizes it and returns the path of the JPEG in the cache. */
    suspend fun prepare(uri: Uri): String = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds); Unit } ?: throw PhotoException("open")
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw PhotoException("decode")
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, Limits.PHOTO_MAX_SIDE) }
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: throw PhotoException("decode")
        val rotation = runCatching { resolver.openInputStream(uri)?.use { ExifInterface(it).rotationDegrees } ?: 0 }.getOrDefault(0)
        val out = scaled(decoded, rotation)
        val file = File(dir, "${UUID.randomUUID()}.jpg")
        file.outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, Limits.PHOTO_JPEG_QUALITY, it) }
        if (out !== decoded) out.recycle()
        decoded.recycle()
        if (file.length() > Limits.PHOTO_MAX_BYTES) { file.delete(); throw PhotoException("size") }
        file.absolutePath
    }

    /** Deletes a prepared photo or camera file. Only files inside the app cache are touched. */
    fun discard(path: String) {
        val f = File(path)
        if (f.canonicalPath.startsWith(context.cacheDir.canonicalPath)) f.delete()
    }

    private fun scaled(src: Bitmap, rotation: Int): Bitmap {
        val (w, h) = targetSize(src.width, src.height, Limits.PHOTO_MAX_SIDE)
        if (rotation == 0 && w == src.width && h == src.height) return src
        val m = Matrix().apply {
            postScale(w.toFloat() / src.width, h.toFloat() / src.height)
            if (rotation != 0) postRotate(rotation.toFloat())
        }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
    }

    companion object {
        /** Website: scale = min(1, max / max(width, height)). */
        fun targetSize(width: Int, height: Int, maxSide: Int): Pair<Int, Int> {
            val s = minOf(1.0, maxSide.toDouble() / max(width, height))
            return max(1, (width * s).roundToInt()) to max(1, (height * s).roundToInt())
        }

        /** The largest power of two that still decodes at least [maxSide] pixels on the long side (saves memory). */
        fun sampleSize(width: Int, height: Int, maxSide: Int): Int {
            var n = 1
            while (max(width, height) / (n * 2) >= maxSide) n *= 2
            return n
        }
    }
}
