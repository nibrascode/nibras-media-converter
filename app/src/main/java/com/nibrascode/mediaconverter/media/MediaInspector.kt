package com.nibrascode.mediaconverter.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import com.nibrascode.mediaconverter.domain.ProcessingError
import com.nibrascode.mediaconverter.domain.ProcessingException
import com.nibrascode.mediaconverter.domain.VideoInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads metadata and small preview thumbnails. Never loads full media into memory. */
class MediaInspector(private val context: Context) {
    private val thumbCache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    suspend fun videoInfo(uri: Uri): VideoInfo = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            fun key(k: Int) = retriever.extractMetadata(k)
            val hasVideo = key(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == "yes"
            if (!hasVideo) throw ProcessingException(ProcessingError.UNSUPPORTED_VIDEO)
            val width = key(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val height = key(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            if (width <= 0 || height <= 0) throw ProcessingException(ProcessingError.CORRUPTED)
            val rotation = key(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val duration = key(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val bitrate = key(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull() ?: 0
            val hasAudio = key(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
            var frameRate = 0f
            var videoMime: String? = null
            runCatching {
                val extractor = MediaExtractor()
                try {
                    extractor.setDataSource(context, uri, null)
                    for (i in 0 until extractor.trackCount) {
                        val f = extractor.getTrackFormat(i)
                        val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                        if (mime.startsWith("video/")) {
                            videoMime = mime
                            if (f.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                                frameRate = runCatching { f.getInteger(MediaFormat.KEY_FRAME_RATE).toFloat() }
                                    .getOrElse { runCatching { f.getFloat(MediaFormat.KEY_FRAME_RATE) }.getOrDefault(0f) }
                            }
                            break
                        }
                    }
                } finally {
                    extractor.release()
                }
            }
            if (frameRate <= 0f) {
                val count = if (Build.VERSION.SDK_INT >= 28) key(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)?.toLongOrNull() else null
                frameRate = if (count != null && duration > 0) (count * 1000f / duration) else 30f
            }
            VideoInfo(width, height, rotation, duration, bitrate, frameRate.coerceIn(1f, 240f), hasAudio, videoMime)
        } catch (e: ProcessingException) {
            throw e
        } catch (e: SecurityException) {
            throw ProcessingException(ProcessingError.PERMISSION, e)
        } catch (e: Exception) {
            throw ProcessingException(ProcessingError.CORRUPTED, e)
        } finally {
            runCatching { retriever.release() }
        }
    }

    /** Pixel size of an image without decoding it, after EXIF rotation is NOT applied. */
    suspend fun imageBounds(uri: Uri): Size? = withContext(Dispatchers.IO) {
        runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            if (opts.outWidth > 0 && opts.outHeight > 0) Size(opts.outWidth, opts.outHeight) else null
        }.getOrNull()
    }

    suspend fun imageThumbnail(uri: Uri, maxPx: Int): Bitmap? = cached("img:$uri:$maxPx") {
        if (Build.VERSION.SDK_INT >= 28) {
            val src = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                val s = info.size
                val scale = maxPx.toFloat() / maxOf(s.width, s.height)
                if (scale < 1f) decoder.setTargetSize((s.width * scale).toInt().coerceAtLeast(1), (s.height * scale).toInt().coerceAtLeast(1))
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            com.nibrascode.mediaconverter.image.ImageProcessor.decodeLegacy(context, uri, maxPx)
        }
    }

    suspend fun videoThumbnail(uri: Uri, maxPx: Int): Bitmap? = cached("vid:$uri:$maxPx") {
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(context, uri)
            if (Build.VERSION.SDK_INT >= 27) {
                r.getScaledFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, maxPx, maxPx)
            } else {
                r.getFrameAtTime(0)?.let { scaleDown(it, maxPx) }
            }
        } finally {
            runCatching { r.release() }
        }
    }

    private fun scaleDown(b: Bitmap, maxPx: Int): Bitmap {
        val scale = maxPx.toFloat() / maxOf(b.width, b.height)
        if (scale >= 1f) return b
        return Bitmap.createScaledBitmap(b, (b.width * scale).toInt().coerceAtLeast(1), (b.height * scale).toInt().coerceAtLeast(1), true)
    }

    private suspend fun cached(key: String, load: () -> Bitmap?): Bitmap? {
        thumbCache.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching { load() }.getOrNull()?.also { thumbCache.put(key, it) }
        }
    }
}
