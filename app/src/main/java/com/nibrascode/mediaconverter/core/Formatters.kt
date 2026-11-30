package com.nibrascode.mediaconverter.core

import android.content.Context
import android.text.format.Formatter
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/** Locale-aware formatting helpers. Always pass a context/locale that reflects the in-app language. */
object Formatters {
    /** Keeps file paths left-to-right inside right-to-left text (Arabic, Persian, Urdu). */
    fun ltr(text: String): String = "\u2066$text\u2069"

    fun size(context: Context, bytes: Long): String = Formatter.formatShortFileSize(context, bytes.coerceAtLeast(0))

    fun percent(locale: Locale, fraction: Double): String {
        val nf = NumberFormat.getPercentInstance(locale)
        nf.maximumFractionDigits = 0
        return nf.format(fraction)
    }

    fun number(locale: Locale, value: Number): String = NumberFormat.getInstance(locale).format(value)

    fun dateTime(locale: Locale, millis: Long): String =
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale).format(Date(millis))

    /** Formats a duration in milliseconds as m:ss or h:mm:ss using the locale's digits. */
    fun duration(locale: Locale, millis: Long): String {
        val totalSec = (millis / 1000).coerceAtLeast(0)
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return if (h > 0) String.format(locale, "%d:%02d:%02d", h, m, s) else String.format(locale, "%d:%02d", m, s)
    }

    /** Elapsed processing time with one decimal for short runs. */
    fun elapsed(locale: Locale, millis: Long): String =
        if (millis < 60_000) String.format(locale, "%.1f s", millis / 1000.0) else duration(locale, millis)

    fun dimensions(locale: Locale, w: Int, h: Int): String = String.format(locale, "%d × %d", w, h)

    /**
     * Fraction saved compared with the original. Positive = smaller, negative = output grew.
     */
    fun savedFraction(original: Long, output: Long): Double =
        if (original <= 0) 0.0 else (original - output).toDouble() / original.toDouble()

    fun absPercent(locale: Locale, fraction: Double): String = percent(locale, abs(fraction))
}
