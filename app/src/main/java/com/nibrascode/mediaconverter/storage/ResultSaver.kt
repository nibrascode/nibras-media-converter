package com.nibrascode.mediaconverter.storage

import com.nibrascode.mediaconverter.core.AppContainer
import com.nibrascode.mediaconverter.domain.MediaKind
import com.nibrascode.mediaconverter.domain.ProcessingError
import com.nibrascode.mediaconverter.domain.ProcessingException
import com.nibrascode.mediaconverter.domain.RecentItem
import com.nibrascode.mediaconverter.domain.Tool
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** Moves a finished temp file to the output folder and records it in Recent Files. */
class ResultSaver(private val c: AppContainer) {
    suspend fun save(temp: File, displayName: String, mime: String, kind: MediaKind, sourceSize: Long, tool: Tool): RecentItem =
        withContext(Dispatchers.IO) {
            try {
                val tree = c.settings.current().outputTreeUri
                val saved = c.output.save(temp, displayName, mime, kind, tree)
                val item = RecentItem(
                    id = UUID.randomUUID().toString(),
                    name = displayName,
                    kind = kind,
                    mimeType = mime,
                    size = saved.size,
                    createdAt = System.currentTimeMillis(),
                    uri = saved.uri,
                    location = saved.location,
                    sourceSize = sourceSize,
                    tool = tool,
                )
                c.recents.add(item)
                item
            } finally {
                temp.delete()
            }
        }

    /** Throws NO_SPACE when there is clearly not enough room for the temp file plus the saved copy. */
    fun ensureSpace(estimatedOutputBytes: Long) {
        val need = estimatedOutputBytes * 2 + StorageInfo.SAFETY_MARGIN
        val free = StorageInfo.freeBytes(c.tempFiles.dir)
        if (free < need) throw ProcessingException(ProcessingError.NO_SPACE)
    }
}
