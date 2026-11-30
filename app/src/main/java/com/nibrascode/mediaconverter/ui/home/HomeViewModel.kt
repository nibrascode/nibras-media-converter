package com.nibrascode.mediaconverter.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nibrascode.mediaconverter.NibrasApp
import com.nibrascode.mediaconverter.domain.RecentItem
import com.nibrascode.mediaconverter.domain.Tool
import com.nibrascode.mediaconverter.storage.StorageInfo
import com.nibrascode.mediaconverter.storage.StorageStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HomeViewModel(app: Application) : AndroidViewModel(app) {
    private val container = NibrasApp.container(app)

    val recent: StateFlow<List<RecentItem>> = container.recents.items
        .map { it.take(3) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Tools the user actually used most, from local usage counters. */
    val frequent: StateFlow<List<Tool>> = container.settings.settings
        .map { s -> s.toolUsage.entries.sortedByDescending { it.value }.map { it.key }.filter { it != Tool.RECENT_FILES }.take(3) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _storage = MutableStateFlow<StorageStats?>(null)
    val storage: StateFlow<StorageStats?> = _storage.asStateFlow()

    fun refreshStorage() {
        viewModelScope.launch { _storage.value = withContext(Dispatchers.IO) { StorageInfo.read() } }
    }
}
