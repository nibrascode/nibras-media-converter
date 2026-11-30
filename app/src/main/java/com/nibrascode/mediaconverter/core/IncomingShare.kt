package com.nibrascode.mediaconverter.core

import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat
import com.nibrascode.mediaconverter.domain.Tool
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** Media shared to the app from another app ("Share › Nibras Media Converter"). */
data class SharedMedia(val tool: Tool, val uris: List<Uri>)

object IncomingShare {
    /** Optional hint from the sender for which tool should open (e.g. "IMAGE_TO_PDF"). */
    const val EXTRA_TOOL = "com.nibrascode.mediaconverter.extra.TOOL"
    const val MAX_IMAGES = 50
    const val MAX_PDF_PAGES = 100

    private val _pending = MutableStateFlow<SharedMedia?>(null)
    val pending: StateFlow<SharedMedia?> = _pending

    /** Parses a SEND / SEND_MULTIPLE intent. Returns true if it contained usable media. */
    fun handle(intent: Intent?): Boolean {
        intent ?: return false
        val uris: List<Uri> = when (intent.action) {
            Intent.ACTION_SEND -> listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
            Intent.ACTION_SEND_MULTIPLE -> IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
            else -> emptyList()
        }
        if (uris.isEmpty()) return false
        val type = intent.type.orEmpty()
        val isVideo = type.startsWith("video/")
        val isImage = type.startsWith("image/")
        if (!isVideo && !isImage) return false
        val hint = intent.getStringExtra(EXTRA_TOOL)?.let { runCatching { Tool.valueOf(it) }.getOrNull() }
        val tool = when {
            isVideo && hint == Tool.VIDEO_RESIZER -> Tool.VIDEO_RESIZER
            isVideo -> Tool.VIDEO_COMPRESSOR
            hint == Tool.IMAGE_TO_PDF -> Tool.IMAGE_TO_PDF
            else -> Tool.IMAGE_COMPRESSOR
        }
        val limited = when (tool) {
            Tool.VIDEO_COMPRESSOR, Tool.VIDEO_RESIZER -> uris.take(1)
            Tool.IMAGE_TO_PDF -> uris.take(MAX_PDF_PAGES)
            else -> uris.take(MAX_IMAGES)
        }
        _pending.value = SharedMedia(tool, limited)
        return true
    }

    /** Returns and clears the pending share if it is meant for [tool]. */
    fun take(tool: Tool): List<Uri>? {
        var result: List<Uri>? = null
        _pending.update { p -> if (p != null && p.tool == tool) { result = p.uris; null } else p }
        return result
    }
}
