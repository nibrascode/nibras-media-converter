package com.nibrascode.mediaconverter.settings

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nibrascode.mediaconverter.NibrasApp
import com.nibrascode.mediaconverter.data.AppSettings
import com.nibrascode.mediaconverter.domain.ImagePreset
import com.nibrascode.mediaconverter.domain.ThemeMode
import com.nibrascode.mediaconverter.domain.VideoPreset
import com.nibrascode.mediaconverter.localization.LanguageManager
import com.nibrascode.mediaconverter.media.EncoderSupport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsViewModel(app: Application) : AndroidViewModel(app) {
    private val container = NibrasApp.container(app)
    val settings: StateFlow<AppSettings> = container.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private val _tempBytes = MutableStateFlow(0L)
    val tempBytes: StateFlow<Long> = _tempBytes.asStateFlow()

    private val _hevcSupported = MutableStateFlow(true)
    val hevcSupported: StateFlow<Boolean> = _hevcSupported.asStateFlow()

    private val _cleared = MutableStateFlow<Long?>(null)
    val cleared: StateFlow<Long?> = _cleared.asStateFlow()

    init {
        refreshTemp()
        viewModelScope.launch { _hevcSupported.value = withContext(Dispatchers.IO) { EncoderSupport.supportsHevc() } }
    }

    fun refreshTemp() {
        viewModelScope.launch { _tempBytes.value = withContext(Dispatchers.IO) { container.tempFiles.sizeBytes() } }
    }

    fun clearTemp() {
        viewModelScope.launch {
            _cleared.value = withContext(Dispatchers.IO) { container.tempFiles.clear() }
            refreshTemp()
        }
    }

    fun consumeCleared() { _cleared.value = null }

    fun setTheme(m: ThemeMode) = viewModelScope.launch { container.settings.setTheme(m) }
    fun setImagePreset(p: ImagePreset) = viewModelScope.launch { container.settings.setImagePreset(p) }
    fun setVideoPreset(p: VideoPreset) = viewModelScope.launch { container.settings.setVideoPreset(p) }
    fun setHevc(v: Boolean) = viewModelScope.launch { container.settings.setPreferHevc(v) }
    fun setKeepScreenOn(v: Boolean) = viewModelScope.launch { container.settings.setKeepScreenOn(v) }

    fun setOutputTree(uri: Uri?) = viewModelScope.launch {
        val resolver = getApplication<Application>().contentResolver
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        settings.value.outputTreeUri?.let { old -> runCatching { resolver.releasePersistableUriPermission(old, flags) } }
        if (uri != null) runCatching { resolver.takePersistableUriPermission(uri, flags) }
        container.settings.setOutputTree(uri)
    }

    fun currentLanguage(): String? = LanguageManager.currentTag()
    fun setLanguage(tag: String?) = LanguageManager.apply(tag)
}
