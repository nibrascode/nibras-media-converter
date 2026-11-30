package com.nibrascode.mediaconverter.storage

import android.os.Environment
import android.os.StatFs
import java.io.File

data class StorageStats(val freeBytes: Long, val totalBytes: Long)

object StorageInfo {
    /** Reads free/total bytes of the shared storage volume (where results are saved). */
    fun read(): StorageStats? = runCatching {
        val path: File = Environment.getExternalStorageDirectory() ?: Environment.getDataDirectory()
        val stat = StatFs(path.path)
        StorageStats(stat.availableBytes, stat.totalBytes)
    }.getOrNull()

    fun freeBytes(dir: File): Long = runCatching { StatFs(dir.path).availableBytes }.getOrDefault(Long.MAX_VALUE)

    /** Safety margin kept free so the phone itself does not run out of space. */
    const val SAFETY_MARGIN = 64L * 1024 * 1024
}
