package com.nibrascode.mediaconverter.data

import android.content.Context
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.nibrascode.mediaconverter.domain.ImagePreset
import com.nibrascode.mediaconverter.domain.ThemeMode
import com.nibrascode.mediaconverter.domain.Tool
import com.nibrascode.mediaconverter.domain.VideoPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val imagePreset: ImagePreset = ImagePreset.BALANCED,
    val videoPreset: VideoPreset = VideoPreset.BALANCED,
    val outputTreeUri: Uri? = null,
    val preferHevc: Boolean = false,
    val keepScreenOn: Boolean = true,
    val toolUsage: Map<Tool, Int> = emptyMap(),
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val THEME = stringPreferencesKey("theme")
        val IMAGE_PRESET = stringPreferencesKey("image_preset")
        val VIDEO_PRESET = stringPreferencesKey("video_preset")
        val OUTPUT_TREE = stringPreferencesKey("output_tree")
        val PREFER_HEVC = booleanPreferencesKey("prefer_hevc")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        fun usage(tool: Tool) = intPreferencesKey("usage_${tool.name}")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            themeMode = enumOr(p[Keys.THEME], ThemeMode.SYSTEM),
            imagePreset = enumOr(p[Keys.IMAGE_PRESET], ImagePreset.BALANCED),
            videoPreset = enumOr(p[Keys.VIDEO_PRESET], VideoPreset.BALANCED),
            outputTreeUri = p[Keys.OUTPUT_TREE]?.let(Uri::parse),
            preferHevc = p[Keys.PREFER_HEVC] ?: false,
            keepScreenOn = p[Keys.KEEP_SCREEN_ON] ?: true,
            toolUsage = Tool.entries.associateWith { p[Keys.usage(it)] ?: 0 }.filterValues { it > 0 },
        )
    }

    suspend fun current(): AppSettings = settings.first()

    suspend fun setTheme(mode: ThemeMode) = context.dataStore.edit { it[Keys.THEME] = mode.name }
    suspend fun setImagePreset(p: ImagePreset) = context.dataStore.edit { it[Keys.IMAGE_PRESET] = p.name }
    suspend fun setVideoPreset(p: VideoPreset) = context.dataStore.edit { it[Keys.VIDEO_PRESET] = p.name }
    suspend fun setPreferHevc(v: Boolean) = context.dataStore.edit { it[Keys.PREFER_HEVC] = v }
    suspend fun setKeepScreenOn(v: Boolean) = context.dataStore.edit { it[Keys.KEEP_SCREEN_ON] = v }
    suspend fun setOutputTree(uri: Uri?) = context.dataStore.edit {
        if (uri == null) it.remove(Keys.OUTPUT_TREE) else it[Keys.OUTPUT_TREE] = uri.toString()
    }
    suspend fun recordToolUse(tool: Tool) = context.dataStore.edit {
        it[Keys.usage(tool)] = (it[Keys.usage(tool)] ?: 0) + 1
    }

    private inline fun <reified T : Enum<T>> enumOr(value: String?, default: T): T =
        value?.let { v -> enumValues<T>().firstOrNull { it.name == v } } ?: default
}
