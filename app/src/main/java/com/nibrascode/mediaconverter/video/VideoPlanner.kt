package com.nibrascode.mediaconverter.video

import com.nibrascode.mediaconverter.domain.AspectPreset
import com.nibrascode.mediaconverter.domain.ResolutionOption
import com.nibrascode.mediaconverter.domain.VideoPreset
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong

data class Dimensions(val width: Int, val height: Int) {
    val shortSide: Int get() = min(width, height)
}

/** Pure sizing and bitrate math shared by the video tools. Unit-tested on the JVM. */
object VideoPlanner {
    const val MIN_DIMENSION = 128
    const val MAX_DIMENSION = 3840
    const val MIN_VIDEO_BITRATE = 250_000
    const val MAX_VIDEO_BITRATE = 60_000_000
    const val DEFAULT_AUDIO_BITRATE = 128_000

    /** Nearest even value (encoders need even sizes). */
    fun even(v: Int): Int = max(2, ((v + 1) / 2) * 2)

    /** Scales display dimensions so the shorter side becomes [shortSide], never upscaling. */
    fun scaleToShortSide(src: Dimensions, shortSide: Int): Dimensions {
        if (shortSide <= 0 || shortSide >= src.shortSide) return Dimensions(even(src.width), even(src.height))
        val scale = shortSide.toDouble() / src.shortSide
        return Dimensions(even((src.width * scale).roundToInt()), even((src.height * scale).roundToInt()))
    }

    fun resolutionTarget(src: Dimensions, option: ResolutionOption, custom: Dimensions?): Dimensions? = when (option) {
        ResolutionOption.ORIGINAL -> Dimensions(even(src.width), even(src.height))
        ResolutionOption.CUSTOM -> custom?.takeIf { isValid(it) }?.let { Dimensions(even(it.width), even(it.height)) }
        else -> scaleToShortSide(src, option.shortSide)
    }

    fun isValid(d: Dimensions): Boolean =
        d.width in MIN_DIMENSION..MAX_DIMENSION && d.height in MIN_DIMENSION..MAX_DIMENSION

    /** Options that make sense for this source: never offer upscaling, and 2160p only when the encoder supports it. */
    fun availableResolutions(src: Dimensions, supports2160: Boolean): List<ResolutionOption> =
        ResolutionOption.entries.filter { opt ->
            when (opt) {
                ResolutionOption.ORIGINAL, ResolutionOption.CUSTOM -> true
                ResolutionOption.P2160 -> supports2160 && src.shortSide > 2160
                else -> src.shortSide > opt.shortSide
            }
        }

    /**
     * Output frame for the resizer: picks the frame with the requested aspect ratio whose shorter side
     * equals [shortSide] (capped by the source so we never upscale the picture area).
     */
    fun aspectTarget(src: Dimensions, aspect: AspectPreset, shortSide: Int, custom: Dimensions?): Dimensions? {
        if (aspect == AspectPreset.CUSTOM) return custom?.takeIf { isValid(it) }?.let { Dimensions(even(it.width), even(it.height)) }
        if (aspect == AspectPreset.ORIGINAL) return scaleToShortSide(src, shortSide)
        val s = if (shortSide <= 0) src.shortSide else min(shortSide, max(src.shortSide, MIN_DIMENSION))
        val rw = aspect.ratioW.toDouble()
        val rh = aspect.ratioH.toDouble()
        val d = if (rw >= rh) Dimensions((s * rw / rh).roundToInt(), s) else Dimensions(s, (s * rh / rw).roundToInt())
        val longest = max(d.width, d.height)
        val fit = if (longest > MAX_DIMENSION) {
            val k = MAX_DIMENSION.toDouble() / longest
            Dimensions((d.width * k).roundToInt(), (d.height * k).roundToInt())
        } else d
        return Dimensions(even(fit.width), even(fit.height))
    }

    /** Target H.264 bitrate from bits-per-pixel, capped so compression never inflates the source. */
    fun videoBitrate(target: Dimensions, frameRate: Float, preset: VideoPreset, customBitrate: Int?, sourceVideoBitrate: Int, capAtSource: Boolean): Int {
        val fps = if (frameRate > 0) min(frameRate, 60f) else 30f
        var bitrate = if (preset == VideoPreset.CUSTOM && customBitrate != null) customBitrate
        else (target.width.toDouble() * target.height * fps * preset.bitsPerPixel).roundToInt()
        if (capAtSource && sourceVideoBitrate > 0 && preset != VideoPreset.CUSTOM) {
            bitrate = min(bitrate, (sourceVideoBitrate * 0.9).roundToInt())
        }
        return bitrate.coerceIn(MIN_VIDEO_BITRATE, MAX_VIDEO_BITRATE)
    }

    /** Video part of a container bitrate (container bitrate minus a typical audio track). */
    fun sourceVideoBitrate(totalBitrate: Int, hasAudio: Boolean): Int =
        if (totalBitrate <= 0) 0 else max(totalBitrate - if (hasAudio) DEFAULT_AUDIO_BITRATE else 0, totalBitrate / 2)

    /** Estimated size in bytes. Shown to the user labelled as an estimate. */
    fun estimateBytes(videoBitrate: Int, audioBitrate: Int, durationMs: Long): Long =
        ((videoBitrate.toLong() + audioBitrate) * durationMs / 8000.0 * 1.02).roundToLong()
}
