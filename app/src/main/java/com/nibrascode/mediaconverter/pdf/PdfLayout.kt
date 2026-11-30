package com.nibrascode.mediaconverter.pdf

import com.nibrascode.mediaconverter.domain.PdfFitMode
import com.nibrascode.mediaconverter.domain.PdfOptions
import com.nibrascode.mediaconverter.domain.PdfOrientation
import com.nibrascode.mediaconverter.domain.PdfPageSize
import kotlin.math.max
import kotlin.math.min

/** Rectangle in PDF points with origin at the top-left of the page. */
data class PtRect(val x: Float, val y: Float, val w: Float, val h: Float)

data class PageLayout(val pageW: Float, val pageH: Float, val content: PtRect, val image: PtRect)

/** Pure layout math, unit-tested on the JVM. */
object PdfLayout {
    const val A4_W = 595.28f
    const val A4_H = 841.89f
    const val LETTER_W = 612f
    const val LETTER_H = 792f

    fun pageSize(options: PdfOptions, imageW: Int, imageH: Int): Pair<Float, Float> {
        val (w, h) = when (options.pageSize) {
            PdfPageSize.A4 -> A4_W to A4_H
            PdfPageSize.LETTER -> LETTER_W to LETTER_H
            PdfPageSize.ORIGINAL -> {
                // Same ratio as the image; the longer side matches A4's long side.
                val longSide = A4_H
                val m = options.marginPt * 2f
                val scale = (longSide - m) / max(imageW, imageH)
                return (imageW * scale + m) to (imageH * scale + m)
            }
        }
        return if (options.orientation == PdfOrientation.LANDSCAPE) h to w else w to h
    }

    fun layout(options: PdfOptions, imageW: Int, imageH: Int): PageLayout {
        val (pw, ph) = pageSize(options, imageW, imageH)
        val margin = options.marginPt.toFloat().coerceIn(0f, min(pw, ph) / 3f)
        val content = PtRect(margin, margin, pw - 2 * margin, ph - 2 * margin)
        val sx = content.w / imageW
        val sy = content.h / imageH
        val scale = if (options.fitMode == PdfFitMode.FIT || options.pageSize == PdfPageSize.ORIGINAL) min(sx, sy) else max(sx, sy)
        val iw = imageW * scale
        val ih = imageH * scale
        val image = PtRect(content.x + (content.w - iw) / 2f, content.y + (content.h - ih) / 2f, iw, ih)
        return PageLayout(pw, ph, content, image)
    }

    /** Pixel size to decode an image at so it prints at roughly [dpi] inside its placed rectangle. */
    fun targetPixels(layout: PageLayout, dpi: Int): Int {
        val longPt = max(min(layout.image.w, layout.content.w * 4), min(layout.image.h, layout.content.h * 4))
        return (longPt / 72f * dpi).toInt().coerceIn(256, 4000)
    }
}
