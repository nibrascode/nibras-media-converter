package com.nibrascode.mediaconverter.data

import android.content.Context
import android.net.Uri
import com.nibrascode.mediaconverter.domain.MediaKind
import com.nibrascode.mediaconverter.domain.RecentItem
import com.nibrascode.mediaconverter.domain.Tool
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Keeps the list of outputs produced by the app in a small private JSON file. */
class RecentFilesRepository(context: Context) {
    private val file = File(context.filesDir, "recent_files.json")
    private val mutex = Mutex()
    private val _items = MutableStateFlow<List<RecentItem>>(emptyList())
    val items: StateFlow<List<RecentItem>> = _items.asStateFlow()

    suspend fun load() = withContext(Dispatchers.IO) {
        mutex.withLock { _items.value = readFile() }
    }

    suspend fun add(item: RecentItem) = update { listOf(item) + it.filterNot { r -> r.id == item.id } }

    suspend fun remove(id: String) = update { it.filterNot { r -> r.id == id } }

    suspend fun clear() = update { emptyList() }

    private suspend fun update(block: (List<RecentItem>) -> List<RecentItem>) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val next = block(_items.value).take(MAX_ITEMS)
            _items.value = next
            writeFile(next)
        }
    }

    private fun readFile(): List<RecentItem> = runCatching {
        if (!file.exists()) return emptyList()
        val arr = JSONArray(file.readText())
        (0 until arr.length()).mapNotNull { i -> runCatching { fromJson(arr.getJSONObject(i)) }.getOrNull() }
    }.getOrDefault(emptyList())

    private fun writeFile(list: List<RecentItem>) {
        val arr = JSONArray()
        list.forEach { arr.put(toJson(it)) }
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(arr.toString())
        if (!tmp.renameTo(file)) {
            file.writeText(arr.toString())
            tmp.delete()
        }
    }

    private fun toJson(r: RecentItem) = JSONObject().apply {
        put("id", r.id); put("name", r.name); put("kind", r.kind.name); put("mime", r.mimeType)
        put("size", r.size); put("createdAt", r.createdAt); put("uri", r.uri.toString())
        put("location", r.location); put("sourceSize", r.sourceSize); put("tool", r.tool.name)
    }

    private fun fromJson(o: JSONObject) = RecentItem(
        id = o.getString("id"),
        name = o.getString("name"),
        kind = MediaKind.valueOf(o.getString("kind")),
        mimeType = o.getString("mime"),
        size = o.getLong("size"),
        createdAt = o.getLong("createdAt"),
        uri = Uri.parse(o.getString("uri")),
        location = o.optString("location"),
        sourceSize = o.optLong("sourceSize"),
        tool = runCatching { Tool.valueOf(o.getString("tool")) }.getOrDefault(Tool.CONVERTER),
    )

    companion object {
        const val MAX_ITEMS = 200
    }
}
