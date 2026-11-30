package com.nibrascode.mediaconverter.ui.pdf

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.viewModelScope
import com.nibrascode.mediaconverter.core.Files
import com.nibrascode.mediaconverter.domain.MediaKind
import com.nibrascode.mediaconverter.domain.PdfFitMode
import com.nibrascode.mediaconverter.domain.PdfOptions
import com.nibrascode.mediaconverter.domain.PdfOrientation
import com.nibrascode.mediaconverter.domain.PdfPageItem
import com.nibrascode.mediaconverter.domain.PdfPageSize
import com.nibrascode.mediaconverter.domain.ProcessingError
import com.nibrascode.mediaconverter.domain.RecentItem
import com.nibrascode.mediaconverter.domain.Tool
import com.nibrascode.mediaconverter.ui.ToolViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface PdfPhase {
    data object Idle : PdfPhase
    data class Processing(val done: Int, val total: Int, val saving: Boolean) : PdfPhase
    data class Done(val item: RecentItem, val pages: Int, val originalBytes: Long, val elapsedMs: Long) : PdfPhase
}

data class PdfUiState(
    val items: List<PdfPageItem> = emptyList(),
    val sizes: Map<Long, Long> = emptyMap(),
    val options: PdfOptions = PdfOptions(),
    val phase: PdfPhase = PdfPhase.Idle,
    val error: ProcessingError? = null,
    val cancelled: Boolean = false,
) {
    val isProcessing get() = phase is PdfPhase.Processing
}

class PdfViewModel(app: Application) : ToolViewModel(app) {
    private val _state = MutableStateFlow(PdfUiState())
    val state: StateFlow<PdfUiState> = _state.asStateFlow()
    private var nextId = 1L

    fun add(uris: List<Uri>) {
        if (uris.isEmpty() || _state.value.isProcessing) return
        viewModelScope.launch {
            val described = withContext(Dispatchers.IO) { uris.map { Files.describe(getApplication(), it) } }
            _state.update { s ->
                val base = if (s.phase is PdfPhase.Done) PdfUiState(options = s.options) else s
                val newItems = described.map { PdfPageItem(nextId++, it.uri, it.name) }
                base.copy(
                    items = (base.items + newItems).take(MAX_PAGES),
                    sizes = base.sizes + newItems.zip(described).associate { (i, d) -> i.id to d.size },
                    error = null,
                )
            }
        }
    }

    fun move(id: Long, delta: Int) = _state.update { s ->
        val list = s.items.toMutableList()
        val i = list.indexOfFirst { it.id == id }
        val j = i + delta
        if (i < 0 || j !in list.indices) return@update s
        val tmp = list[i]; list[i] = list[j]; list[j] = tmp
        s.copy(items = list)
    }

    fun rotate(id: Long) = _state.update { s -> s.copy(items = s.items.map { if (it.id == id) it.copy(rotation = (it.rotation + 90) % 360) else it }) }
    fun remove(id: Long) = _state.update { s -> s.copy(items = s.items.filterNot { it.id == id }) }
    fun setPageSize(p: PdfPageSize) = _state.update { it.copy(options = it.options.copy(pageSize = p)) }
    fun setOrientation(o: PdfOrientation) = _state.update { it.copy(options = it.options.copy(orientation = o)) }
    fun setMargin(m: Int) = _state.update { it.copy(options = it.options.copy(marginPt = m)) }
    fun setFit(f: PdfFitMode) = _state.update { it.copy(options = it.options.copy(fitMode = f)) }
    fun dismissError() = _state.update { it.copy(error = null, cancelled = false) }

    fun start() {
        val s = _state.value
        if (s.items.isEmpty() || s.isProcessing) return
        val items = s.items
        val total = items.sumOf { s.sizes[it.id] ?: 0L }
        _state.update { it.copy(phase = PdfPhase.Processing(0, items.size, false), error = null, cancelled = false) }
        job = viewModelScope.launch {
            val started = SystemClock.elapsedRealtime()
            val temp = container.tempFiles.create("document", "pdf")
            try {
                saver.ensureSpace(total)
                val pages = container.pdfGenerator.generate(items, s.options, temp) { done, all ->
                    _state.update { it.copy(phase = PdfPhase.Processing(done, all, false)) }
                }
                _state.update { it.copy(phase = PdfPhase.Processing(items.size, items.size, true)) }
                val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val item = saver.save(temp, "Nibras_PDF_$stamp.pdf", "application/pdf", MediaKind.PDF, total, Tool.IMAGE_TO_PDF)
                container.settings.recordToolUse(Tool.IMAGE_TO_PDF)
                _state.update { it.copy(phase = PdfPhase.Done(item, pages, total, SystemClock.elapsedRealtime() - started)) }
            } catch (e: CancellationException) {
                temp.delete()
                _state.update { it.copy(phase = PdfPhase.Idle, cancelled = true) }
                throw e
            } catch (t: Throwable) {
                temp.delete()
                _state.update { it.copy(phase = PdfPhase.Idle, error = t.toError()) }
            }
        }
    }

    override fun cancel() {
        super.cancel()
        _state.update { it.copy(phase = PdfPhase.Idle, cancelled = true) }
    }

    fun reset() {
        job?.cancel()
        _state.update { PdfUiState(options = it.options) }
    }

    companion object {
        const val MAX_PAGES = 100
    }
}
