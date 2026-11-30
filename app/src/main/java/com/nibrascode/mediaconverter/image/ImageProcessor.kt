package com.nibrascode.mediaconverter.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.exifinterface.media.ExifInterface
import com.nibrascode.mediaconverter.domain.ImageFormat
import com.nibrascode.mediaconverter.domain.ProcessingError
import com.nibrascode.mediaconverter.domain.ProcessingException
import com.nibrascode.mediaconverter.storage.OutputStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import kotlin.math.max
import kotlin.math.roundToInt

data class ImageEncodeResult(
    val width: Int,
    val height: Int,
    val format: ImageFormat,
    val outputBytes: Long,
    /** True when the source had transparent pixels that were flattened onto white (JPEG output only). */
    val flattenedTransparency: Boolean,
)

/**
 * Real image re-encoding using Android's decoders (ImageDecoder / BitmapFactory) and Bitmap.compress.
 * Images are decoded already downsampled to the requested maximum size, so huge photos never load at full size.
 */
class ImageProcessor(private val context: Context) {

    /**
     * Decodes [uri], scales it so its longest side is at most [maxDimension] (0 = keep), applies EXIF
     * orientation and an extra [extraRotation] (multiples of 90), and writes it to [output] as [format].
     */
    suspend fun process(
        uri: Uri,
        /** Output format, or null to pick automatically (PNG when the image has transparency, otherwise JPEG). */
        format: ImageFormat?,
        quality: Int,
        maxDimension: Int,
        output: File,
        extraRotation: Int = 0,
    ): ImageEncodeResult = withContext(Dispatchers.IO) {
        val bitmap = decode(uri, maxDimension, extraRotation)
        try {
            ensureActive()
            val hasAlpha = hasTransparency(bitmap)
            val chosen = format ?: if (hasAlpha) ImageFormat.PNG else ImageFormat.JPEG
            encode(bitmap, chosen, quality, output)
            ImageEncodeResult(bitmap.width, bitmap.height, chosen, output.length(), chosen == ImageFormat.JPEG && hasAlpha)
        } finally {
            bitmap.recycle()
        }
    }

    /** Decodes to a software bitmap no larger than [maxDimension] on its longest side. */
    fun decode(uri: Uri, maxDimension: Int, extraRotation: Int = 0): Bitmap {
        val limit = if (maxDimension <= 0) MAX_DECODE_DIMENSION else minOf(maxDimension, MAX_DECODE_DIMENSION)
        val decoded = try {
            if (Build.VERSION.SDK_INT >= 28) decodeModern(uri, limit) else decodeLegacy(context, uri, limit)
        } catch (e: ProcessingException) {
            throw e
        } catch (e: OutOfMemoryError) {
            throw ProcessingException(ProcessingError.TOO_LARGE, e)
        } catch (e: SecurityException) {
            throw ProcessingException(ProcessingError.PERMISSION, e)
        } catch (e: FileNotFoundException) {
            throw ProcessingException(ProcessingError.PERMISSION, e)
        } catch (e: Exception) {
            if (Build.VERSION.SDK_INT >= 28 && e is ImageDecoder.DecodeException) {
                val err = if (e.error == ImageDecoder.DecodeException.SOURCE_MALFORMED_DATA ||
                    e.error == ImageDecoder.DecodeException.SOURCE_INCOMPLETE
                ) ProcessingError.CORRUPTED else ProcessingError.UNSUPPORTED_IMAGE
                throw ProcessingException(err, e)
            }
            throw ProcessingException(ProcessingError.UNSUPPORTED_IMAGE, e)
        } ?: throw ProcessingException(ProcessingError.UNSUPPORTED_IMAGE)
        val rotation = ((extraRotation % 360) + 360) % 360
        if (rotation == 0) return decoded
        return try {
            val m = Matrix().apply { postRotate(rotation.toFloat()) }
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, m, true).also { if (it !== decoded) decoded.recycle() }
        } catch (e: OutOfMemoryError) {
            decoded.recycle()
            throw ProcessingException(ProcessingError.TOO_LARGE, e)
        }
    }

    @RequiresApi(28)
    private fun decodeModern(uri: Uri, limit: Int): Bitmap {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val w = info.size.width
            val h = info.size.height
            val scale = limit.toFloat() / max(w, h)
            if (scale < 1f) {
                decoder.setTargetSize((w * scale).roundToInt().coerceAtLeast(1), (h * scale).roundToInt().coerceAtLeast(1))
            }
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.memorySizePolicy = ImageDecoder.MEMORY_POLICY_DEFAULT
        }
    }

    /** True if the bitmap has at least one pixel that is not fully opaque. */
    fun hasTransparency(bitmap: Bitmap): Boolean {
        if (!bitmap.hasAlpha()) return false
        val row = IntArray(bitmap.width)
        for (y in 0 until bitmap.height) {
            bitmap.getPixels(row, 0, bitmap.width, 0, y, bitmap.width, 1)
            for (p in row) if (Color.alpha(p) != 255) return true
        }
        return false
    }

    fun encode(bitmap: Bitmap, format: ImageFormat, quality: Int, output: File) {
        val q = quality.coerceIn(1, 100)
        val toWrite = if (format == ImageFormat.JPEG && bitmap.hasAlpha()) flattenOnWhite(bitmap) else bitmap
        try {
            val ok = output.outputStream().buffered(128 * 1024).use { out ->
                when (format) {
                    ImageFormat.JPEG -> toWrite.compress(Bitmap.CompressFormat.JPEG, q, out)
                    ImageFormat.PNG -> toWrite.compress(Bitmap.CompressFormat.PNG, 100, out)
                    ImageFormat.WEBP -> if (Build.VERSION.SDK_INT >= 30) {
                        toWrite.compress(if (q >= 100) Bitmap.CompressFormat.WEBP_LOSSLESS else Bitmap.CompressFormat.WEBP_LOSSY, q, out)
                    } else {
                        @Suppress("DEPRECATION")
                        toWrite.compress(Bitmap.CompressFormat.WEBP, q, out)
                    }
                }
            }
            if (!ok || output.length() == 0L) throw ProcessingException(ProcessingError.ENCODER)
        } catch (e: IOException) {
            output.delete()
            throw ProcessingException(if (OutputStorage.isNoSpace(e)) ProcessingError.NO_SPACE else ProcessingError.EXPORT_FAILED, e)
        } finally {
            if (toWrite !== bitmap) toWrite.recycle()
        }
    }

    private fun flattenOnWhite(src: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(Color.WHITE)
        c.drawBitmap(src, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    companion object {
        /** Hard cap so a single decoded image never exceeds ~ 256 MB of RAM. */
        const val MAX_DECODE_DIMENSION = 8192

        /** BitmapFactory path for Android 8.0–8.1, with EXIF orientation applied manually. */
        fun decodeLegacy(context: Context, uri: Uri, limit: Int): Bitmap? {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                ?: throw FileNotFoundException(uri.toString())
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw ProcessingException(ProcessingError.UNSUPPORTED_IMAGE)
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= limit) sample *= 2
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            var bmp = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                ?: throw ProcessingException(ProcessingError.CORRUPTED)
            val scale = limit.toFloat() / max(bmp.width, bmp.height)
            if (scale < 1f) {
                val scaled = Bitmap.createScaledBitmap(bmp, (bmp.width * scale).roundToInt().coerceAtLeast(1), (bmp.height * scale).roundToInt().coerceAtLeast(1), true)
                if (scaled !== bmp) bmp.recycle()
                bmp = scaled
            }
            val orientation = runCatching {
                resolver.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
            }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL
            val m = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> { m.postRotate(90f); m.postScale(-1f, 1f) }
                ExifInterface.ORIENTATION_TRANSVERSE -> { m.postRotate(270f); m.postScale(-1f, 1f) }
                else -> return bmp
            }
            val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            if (rotated !== bmp) bmp.recycle()
            return rotated
        }
    }
}
