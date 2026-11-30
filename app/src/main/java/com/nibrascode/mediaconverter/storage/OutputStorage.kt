package com.nibrascode.mediaconverter.storage

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.nibrascode.mediaconverter.domain.MediaKind
import com.nibrascode.mediaconverter.domain.ProcessingError
import com.nibrascode.mediaconverter.domain.ProcessingException
import java.io.File
import java.io.IOException

data class SavedOutput(val uri: Uri, val location: String, val size: Long)

/**
 * Copies a finished temporary file to its final place: either a folder the user picked with the
 * Storage Access Framework, or the app's folders inside Pictures / Movies / Documents (MediaStore).
 */
class OutputStorage(private val context: Context) {

    fun save(temp: File, displayName: String, mimeType: String, kind: MediaKind, treeUri: Uri?): SavedOutput {
        if (!temp.exists() || temp.length() == 0L) throw ProcessingException(ProcessingError.EXPORT_FAILED)
        return try {
            if (treeUri != null) saveToTree(temp, displayName, mimeType, treeUri) else saveToMediaStore(temp, displayName, mimeType, kind)
        } catch (e: ProcessingException) {
            throw e
        } catch (e: SecurityException) {
            throw ProcessingException(ProcessingError.PERMISSION, e)
        } catch (e: IOException) {
            throw ProcessingException(if (isNoSpace(e)) ProcessingError.NO_SPACE else ProcessingError.EXPORT_FAILED, e)
        } catch (e: Exception) {
            throw ProcessingException(ProcessingError.EXPORT_FAILED, e)
        }
    }

    private fun saveToTree(temp: File, name: String, mime: String, tree: Uri): SavedOutput {
        val resolver = context.contentResolver
        val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val doc = DocumentsContract.createDocument(resolver, parent, mime, name)
            ?: throw ProcessingException(ProcessingError.EXPORT_FAILED)
        try {
            resolver.openOutputStream(doc, "w")?.use { out -> temp.inputStream().use { it.copyTo(out, BUFFER) } }
                ?: throw ProcessingException(ProcessingError.EXPORT_FAILED)
        } catch (e: Exception) {
            runCatching { DocumentsContract.deleteDocument(resolver, doc) }
            throw e
        }
        return SavedOutput(doc, treeLabel(tree), temp.length())
    }

    private fun saveToMediaStore(temp: File, name: String, mime: String, kind: MediaKind): SavedOutput {
        val resolver = context.contentResolver
        val baseDir = when (kind) {
            MediaKind.IMAGE -> Environment.DIRECTORY_PICTURES
            MediaKind.VIDEO -> Environment.DIRECTORY_MOVIES
            MediaKind.PDF -> Environment.DIRECTORY_DOCUMENTS
        }
        val relative = "$baseDir/$FOLDER"
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
        }
        val collection: Uri
        var legacyFile: File? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.put(MediaStore.MediaColumns.RELATIVE_PATH, relative)
            values.put(MediaStore.MediaColumns.IS_PENDING, 1)
            collection = when (kind) {
                MediaKind.IMAGE -> MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                MediaKind.VIDEO -> MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                MediaKind.PDF -> MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(baseDir), FOLDER)
            if (!dir.exists() && !dir.mkdirs()) throw ProcessingException(ProcessingError.PERMISSION)
            val file = uniqueFile(dir, name)
            temp.inputStream().use { input -> file.outputStream().use { input.copyTo(it, BUFFER) } }
            legacyFile = file
            @Suppress("DEPRECATION")
            values.put(MediaStore.MediaColumns.DATA, file.absolutePath)
            values.put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
            collection = when (kind) {
                MediaKind.IMAGE -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                MediaKind.VIDEO -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                MediaKind.PDF -> MediaStore.Files.getContentUri("external")
            }
        }
        val uri = try {
            resolver.insert(collection, values)
        } catch (e: Exception) {
            legacyFile?.delete()
            throw e
        } ?: run {
            legacyFile?.delete()
            throw ProcessingException(ProcessingError.EXPORT_FAILED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                resolver.openOutputStream(uri, "w")?.use { out -> temp.inputStream().use { it.copyTo(out, BUFFER) } }
                    ?: throw ProcessingException(ProcessingError.EXPORT_FAILED)
                resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            } catch (e: Exception) {
                runCatching { resolver.delete(uri, null, null) }
                throw e
            }
        }
        return SavedOutput(uri, "$relative/", temp.length())
    }

    private fun uniqueFile(dir: File, name: String): File {
        var f = File(dir, name)
        var i = 1
        while (f.exists()) {
            f = File(dir, "${name.substringBeforeLast('.')} ($i).${name.substringAfterLast('.', "")}")
            i++
        }
        return f
    }

    /** Returns the current size of an output, or null when it no longer exists. */
    fun currentSize(uri: Uri): Long? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null
        }
    }.getOrNull()

    fun exists(uri: Uri): Boolean = runCatching {
        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
    }.getOrDefault(false)

    /** Deletes an output created by this app. Original user files are never passed here. */
    fun delete(uri: Uri): Boolean = try {
        if (DocumentsContract.isDocumentUri(context, uri)) {
            DocumentsContract.deleteDocument(context.contentResolver, uri)
        } else {
            context.contentResolver.delete(uri, null, null) > 0
        }
    } catch (e: SecurityException) {
        throw ProcessingException(ProcessingError.PERMISSION, e)
    } catch (e: Exception) {
        false
    }

    companion object {
        const val FOLDER = "Nibras Media Converter"
        private const val BUFFER = 256 * 1024

        fun isNoSpace(e: Throwable?): Boolean {
            var t = e
            while (t != null) {
                val msg = t.message ?: ""
                if (msg.contains("ENOSPC") || msg.contains("No space left", ignoreCase = true)) return true
                t = t.cause
            }
            return false
        }

        /** Human readable label for a SAF tree, e.g. "Download/Converted". */
        fun treeLabel(tree: Uri): String {
            val id = runCatching { DocumentsContract.getTreeDocumentId(tree) }.getOrNull() ?: return tree.toString()
            val path = id.substringAfter(':', id)
            val volume = id.substringBefore(':', "")
            return if (volume == "primary" || volume.isEmpty()) path.ifEmpty { "/" } else "$volume/$path"
        }
    }
}
