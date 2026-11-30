package com.nibrascode.mediaconverter.core

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.nibrascode.mediaconverter.domain.SourceFile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Files {
    /** Reads display name, size and MIME type of a content Uri without opening the stream. */
    fun describe(context: Context, uri: Uri): SourceFile {
        val resolver = context.contentResolver
        var name: String? = null
        var size = -1L
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val si = c.getColumnIndex(OpenableColumns.SIZE)
                    if (ni >= 0 && !c.isNull(ni)) name = c.getString(ni)
                    if (si >= 0 && !c.isNull(si)) size = c.getLong(si)
                }
            }
        }
        if (size < 0) size = sizeByOpening(resolver, uri)
        val fallbackName = uri.lastPathSegment?.substringAfterLast('/') ?: "file"
        return SourceFile(uri, name ?: fallbackName, size.coerceAtLeast(0), resolver.getType(uri))
    }

    private fun sizeByOpening(resolver: ContentResolver, uri: Uri): Long = runCatching {
        resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
    }.getOrDefault(-1L)

    /** Builds a clean output file name like "holiday_nmc_20261130_231501.jpg". */
    fun outputName(sourceName: String, suffix: String, extension: String): String {
        val base = sourceName.substringBeforeLast('.').ifBlank { "media" }
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .take(60)
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "${base}_${suffix}_$stamp.$extension"
    }
}
