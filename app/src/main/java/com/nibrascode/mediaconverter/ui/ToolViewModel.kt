package com.nibrascode.mediaconverter.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nibrascode.mediaconverter.NibrasApp
import com.nibrascode.mediaconverter.domain.ProcessingError
import com.nibrascode.mediaconverter.domain.ProcessingException
import com.nibrascode.mediaconverter.storage.OutputStorage
import com.nibrascode.mediaconverter.storage.ResultSaver
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.io.IOException

/** Common plumbing for the tool screens: container access, a cancellable job and error mapping. */
abstract class ToolViewModel(app: Application) : AndroidViewModel(app) {
    protected val container = NibrasApp.container(app)
    protected val saver = ResultSaver(container)
    protected var job: Job? = null

    /** True when results go to shared folders (needs a permission on Android 8–9). */
    val usesSharedFolders = container.settings.settings.map { it.outputTreeUri == null }
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val keepScreenOn = container.settings.settings.map { it.keepScreenOn }
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    open fun cancel() {
        job?.cancel()
        job = null
    }

    override fun onCleared() {
        job?.cancel()
        super.onCleared()
    }

    protected fun Throwable.toError(): ProcessingError = when (this) {
        is ProcessingException -> error
        is OutOfMemoryError -> ProcessingError.TOO_LARGE
        is SecurityException -> ProcessingError.PERMISSION
        is IOException -> if (OutputStorage.isNoSpace(this)) ProcessingError.NO_SPACE else ProcessingError.EXPORT_FAILED
        else -> if (OutputStorage.isNoSpace(this)) ProcessingError.NO_SPACE else ProcessingError.UNKNOWN
    }
}
