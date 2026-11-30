package com.nibrascode.mediaconverter.media

import android.media.MediaCodecList
import android.media.MediaFormat

/** Queries the device's real encoder capabilities instead of assuming them. */
object EncoderSupport {
    private val codecs by lazy { runCatching { MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.toList() }.getOrDefault(emptyList()) }

    fun hasEncoder(mime: String): Boolean = codecs.any { info ->
        info.isEncoder && info.supportedTypes.any { it.equals(mime, ignoreCase = true) }
    }

    /** True when some encoder for [mime] supports width×height in either orientation. */
    fun supportsSize(mime: String, width: Int, height: Int): Boolean = codecs.any { info ->
        info.isEncoder && info.supportedTypes.any { it.equals(mime, ignoreCase = true) } && runCatching {
            val caps = info.getCapabilitiesForType(mime).videoCapabilities
            caps != null && (caps.isSizeSupported(width, height) || caps.isSizeSupported(height, width))
        }.getOrDefault(false)
    }

    fun supports2160p(): Boolean = supportsSize(MediaFormat.MIMETYPE_VIDEO_AVC, 3840, 2160)

    fun supportsHevc(): Boolean = hasEncoder(MediaFormat.MIMETYPE_VIDEO_HEVC)
}
