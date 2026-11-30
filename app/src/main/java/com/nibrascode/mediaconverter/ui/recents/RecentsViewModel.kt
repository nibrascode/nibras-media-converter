package com.nibrascode.mediaconverter.ui.recents

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nibrascode.mediaconverter.NibrasApp
import com.nibrascode.mediaconverter.domain.ProcessingError
import com.nibrascode.mediaconverter.domain.ProcessingException
import com.nibrascode.mediaconverter.domain.RecentItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class RecentsViewModel(app: Application) : AndroidViewModel(app) {
    private val container = NibrasApp.container(app)
    val items: StateFlow<List<RecentItem>> = container.recents.items

    /** ids of entries whose file no longer exists. */
    private val _missing = MutableStateFlow<Set<String>>(emptySet())
    val missing: StateFlow<Set<String>> = _missing.asStateFlow()

    private val _message = MutableStateFlow<Int?>(null)
    val message: StateFlow<Int?> = _message.asStateFlow()

    fun refreshAvailability() {
        viewModelScope.launch {
            val gone = withContext(Dispatchers.IO) { items.value.filterNot { container.output.exists(it.uri) }.map { it.id }.toSet() }
            _missing.value = gone
        }
    }

    /** Deletes only the output file this app created, then removes it from the list. */
    fun delete(item: RecentItem) {
        viewModelScope.launch {
            try {
                val ok = withContext(Dispatchers.IO) { container.output.delete(item.uri) || !container.output.exists(item.uri) }
                if (ok) {
                    container.recents.remove(item.id)
                    _message.value = com.nibrascode.mediaconverter.R.string.recent_deleted
                } else {
                    _message.value = ProcessingError.UNKNOWN.message
                }
            } catch (e: ProcessingException) {
                _message.value = e.error.message
            }
        }
    }

    fun removeFromList(item: RecentItem) = viewModelScope.launch { container.recents.remove(item.id) }
    fun clearList() = viewModelScope.launch { container.recents.clear() }
    fun consumeMessage() = _message.update { null }
}
