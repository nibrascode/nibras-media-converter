package com.nibrascode.mediaconverter.storage

import android.content.Context
import java.io.File

/** All intermediate files live in app-private cache storage and are removed after each run. */
class TempFiles(private val context: Context) {
    val dir: File get() = File(context.cacheDir, "processing").apply { mkdirs() }

    fun create(prefix: String, extension: String): File =
        File.createTempFile("${prefix}_", ".$extension", dir)

    fun sizeBytes(): Long = dir.walkBottomUp().filter { it.isFile }.sumOf { it.length() }

    /** Deletes every temporary processing file. Never touches user files. */
    fun clear(): Long {
        val size = sizeBytes()
        dir.listFiles()?.forEach { it.deleteRecursively() }
        return size
    }
}
