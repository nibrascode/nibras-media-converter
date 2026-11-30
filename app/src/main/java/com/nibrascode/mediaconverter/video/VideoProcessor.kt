package com.nibrascode.mediaconverter.video

import android.content.Context
import androidx.media3.transformer.EncoderSelector
import android.os.Build
import android.media.MediaCodecInfo
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.nibrascode.mediaconverter.domain.ProcessingError
import com.nibrascode.mediaconverter.domain.ProcessingException
import com.nibrascode.mediaconverter.domain.ResizeMode
import com.nibrascode.mediaconverter.media.EncoderSupport
import com.nibrascode.mediaconverter.storage.OutputStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class VideoJob(
    val input: Uri,
    /** Output frame size; null keeps the source size. */
    val target: Dimensions?,
    val mode: ResizeMode = ResizeMode.FIT,
    val videoBitrate: Int,
    val preferHevc: Boolean = false,
)

data class VideoResult(
    val outputBytes: Long,
    val width: Int,
    val height: Int,
    val hasAudio: Boolean,
    val videoMime: String?,
    val videoEncoder: String? = null,
    val averageVideoBitrate: Int = 0,
)

/**
 * Hardware-accelerated transcoding built on AndroidX Media3 Transformer, which drives the platform
 * MediaExtractor → MediaCodec decoder → GPU effects → MediaCodec encoder → MediaMuxer pipeline.
 * Frames stream through codec buffers, so large videos are never loaded into RAM. If the device's
 * preferred encoder rejects the settings, the encoder factory falls back to supported settings.
 */
@OptIn(UnstableApi::class)
class VideoProcessor(private val context: Context) {
    private val main = Handler(Looper.getMainLooper())

    suspend fun transcode(job: VideoJob, output: File, onProgress: (Float) -> Unit): VideoResult = withContext(Dispatchers.Main) {
        val videoMime = if (job.preferHevc && EncoderSupport.supportsHevc()) MimeTypes.VIDEO_H265 else MimeTypes.VIDEO_H264
        val encoderFactory = DefaultEncoderFactory.Builder(context)
            .setRequestedVideoEncoderSettings(
                VideoEncoderSettings.Builder()
                    .setBitrate(job.videoBitrate)
                    .apply { bitrateModeFor(videoMime)?.let { setBitrateMode(it) } }
                    .build(),
            )
            .setEnableFallback(true)
            .build()

        val effects = mutableListOf<Effect>()
        job.target?.let { t ->
            val layout = if (job.mode == ResizeMode.CROP) Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP else Presentation.LAYOUT_SCALE_TO_FIT
            effects += Presentation.createForWidthAndHeight(t.width, t.height, layout)
        }
        val edited = EditedMediaItem.Builder(MediaItem.fromUri(job.input))
            .setEffects(Effects(emptyList(), effects))
            .build()

        coroutineScope {
            var transformer: Transformer? = null
            val progressJob = launch {
                val holder = ProgressHolder()
                while (isActive) {
                    val t = transformer
                    if (t != null && t.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) {
                        onProgress(holder.progress / 100f)
                    }
                    delay(200)
                }
            }
            try {
                suspendCancellableCoroutine<VideoResult> { cont ->
                    val listener = object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            val bytes = output.length()
                            if (bytes <= 0L) {
                                cont.resumeWithException(ProcessingException(ProcessingError.EXPORT_FAILED))
                            } else {
                                cont.resume(
                                    VideoResult(
                                        outputBytes = bytes,
                                        width = exportResult.width,
                                        height = exportResult.height,
                                        hasAudio = exportResult.audioMimeType != null,
                                        videoMime = exportResult.videoMimeType,
                                        videoEncoder = exportResult.videoEncoderName,
                                        averageVideoBitrate = exportResult.averageVideoBitrate,
                                    ),
                                )
                            }
                        }

                        override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                            output.delete()
                            cont.resumeWithException(ProcessingException(mapError(exportException), exportException))
                        }
                    }
                    val t = Transformer.Builder(context)
                        .setVideoMimeType(videoMime)
                        .setAudioMimeType(MimeTypes.AUDIO_AAC)
                        .setEncoderFactory(encoderFactory)
                        .addListener(listener)
                        .build()
                    transformer = t
                    cont.invokeOnCancellation {
                        main.post {
                            runCatching { t.cancel() }
                            output.delete()
                        }
                    }
                    try {
                        t.start(edited, output.absolutePath)
                    } catch (e: Exception) {
                        cont.resumeWithException(ProcessingException(ProcessingError.UNSUPPORTED_VIDEO, e))
                    }
                }.also { onProgress(1f) }
            } finally {
                progressJob.cancel()
            }
        }
    }

    private fun mapError(e: ExportException): ProcessingError {
        if (OutputStorage.isNoSpace(e)) return ProcessingError.NO_SPACE
        return when (e.errorCode) {
            ExportException.ERROR_CODE_IO_NO_PERMISSION -> ProcessingError.PERMISSION
            ExportException.ERROR_CODE_IO_FILE_NOT_FOUND -> ProcessingError.PERMISSION
            in 2000..2999 -> ProcessingError.CORRUPTED
            ExportException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED, ExportException.ERROR_CODE_DECODER_INIT_FAILED -> ProcessingError.UNSUPPORTED_VIDEO
            in 3000..3999 -> ProcessingError.CORRUPTED
            in 4000..4999 -> ProcessingError.ENCODER
            in 7000..7999 -> ProcessingError.EXPORT_FAILED
            else -> ProcessingError.UNKNOWN
        }
    }

    /**
     * Picks the rate-control mode for the encoder Media3 will use first. Hardware encoders get VBR
     * (better quality per bit); software encoders such as c2.android.avc.encoder do not honour the
     * target bitrate in VBR mode, so they get CBR. Null keeps Media3's default.
     */
    private fun bitrateModeFor(mime: String): Int? {
        val info = runCatching { EncoderSelector.DEFAULT.selectEncoderInfos(mime).firstOrNull() }.getOrNull() ?: return null
        val caps = runCatching { info.getCapabilitiesForType(mime).encoderCapabilities }.getOrNull() ?: return null
        val vbr = MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_VBR
        val cbr = MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_CBR
        val software = Build.VERSION.SDK_INT >= 29 && info.isSoftwareOnly
        return when {
            !software && caps.isBitrateModeSupported(vbr) -> vbr
            caps.isBitrateModeSupported(cbr) -> cbr
            caps.isBitrateModeSupported(vbr) -> vbr
            else -> null
        }
    }
}
