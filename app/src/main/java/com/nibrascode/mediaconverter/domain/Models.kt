package com.nibrascode.mediaconverter.domain

import android.net.Uri

/** What kind of output a processing run produced. */
enum class MediaKind { IMAGE, VIDEO, PDF }

/** Image output formats that Android can actually encode on every supported version. */
enum class ImageFormat(val mimeType: String, val extension: String, val supportsAlpha: Boolean, val isLossy: Boolean) {
    JPEG("image/jpeg", "jpg", supportsAlpha = false, isLossy = true),
    PNG("image/png", "png", supportsAlpha = true, isLossy = false),
    WEBP("image/webp", "webp", supportsAlpha = true, isLossy = true);

    companion object {
        fun fromMime(mime: String?): ImageFormat? = when (mime?.lowercase()) {
            "image/jpeg", "image/jpg", "image/pjpeg" -> JPEG
            "image/png" -> PNG
            "image/webp" -> WEBP
            else -> null
        }
    }
}

/** Image compressor presets. Quality is the encoder quality (0..100), maxDimension the longest side in pixels. */
enum class ImagePreset(val quality: Int, val maxDimension: Int) {
    HIGH(90, 4096),
    BALANCED(80, 2560),
    SMALL(65, 1920),
    CUSTOM(80, 2560),
}

/** Output format choice for the image compressor. ORIGINAL keeps the source format when Android can encode it. */
enum class ImageOutputChoice { ORIGINAL, JPEG, PNG, WEBP }

/** Video compression presets expressed as bits per pixel per frame for H.264. */
enum class VideoPreset(val bitsPerPixel: Float, val audioBitrate: Int) {
    MAXIMUM(0.16f, 192_000),
    HIGH(0.11f, 160_000),
    BALANCED(0.075f, 128_000),
    SMALL(0.045f, 96_000),
    CUSTOM(0.075f, 128_000),
}

/** Output resolution for the video compressor, given as the target length of the shorter side. */
enum class ResolutionOption(val shortSide: Int) {
    ORIGINAL(0),
    P2160(2160),
    P1080(1080),
    P720(720),
    P480(480),
    CUSTOM(-1),
}

/** Aspect ratio presets for the video resizer. */
enum class AspectPreset(val ratioW: Int, val ratioH: Int) {
    ORIGINAL(0, 0),
    R16_9(16, 9),
    R9_16(9, 16),
    R1_1(1, 1),
    R4_5(4, 5),
    R4_3(4, 3),
    CUSTOM(-1, -1),
}

/** How the picture is placed into a new frame. */
enum class ResizeMode { CROP, FIT }

enum class PdfPageSize { A4, LETTER, ORIGINAL }
enum class PdfOrientation { PORTRAIT, LANDSCAPE }
enum class PdfFitMode { FIT, FILL }

data class PdfOptions(
    val pageSize: PdfPageSize = PdfPageSize.A4,
    val orientation: PdfOrientation = PdfOrientation.PORTRAIT,
    /** Margin in PDF points (1/72 inch). */
    val marginPt: Int = 24,
    val fitMode: PdfFitMode = PdfFitMode.FIT,
)

/** An image added to the PDF builder. */
data class PdfPageItem(val id: Long, val uri: Uri, val name: String, val rotation: Int = 0)

/** A file the user picked, with basic facts read from the content resolver. */
data class SourceFile(
    val uri: Uri,
    val name: String,
    val size: Long,
    val mimeType: String?,
)

/** Facts about a video read with MediaMetadataRetriever/MediaExtractor. */
data class VideoInfo(
    val width: Int,
    val height: Int,
    val rotation: Int,
    val durationMs: Long,
    val bitrate: Int,
    val frameRate: Float,
    val hasAudio: Boolean,
    val videoMime: String?,
) {
    /** Width as the user sees it (after applying rotation). */
    val displayWidth: Int get() = if (rotation % 180 != 0) height else width
    val displayHeight: Int get() = if (rotation % 180 != 0) width else height
}

/** A finished output stored by the app. */
data class RecentItem(
    val id: String,
    val name: String,
    val kind: MediaKind,
    val mimeType: String,
    val size: Long,
    val createdAt: Long,
    val uri: Uri,
    val location: String,
    val sourceSize: Long,
    val tool: Tool,
)

enum class Tool { VIDEO_COMPRESSOR, IMAGE_COMPRESSOR, CONVERTER, VIDEO_RESIZER, IMAGE_TO_PDF, RECENT_FILES }

enum class ThemeMode { SYSTEM, LIGHT, DARK }
