package com.nibrascode.mediaconverter.ui.imagecompress

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.viewModelScope
import com.nibrascode.mediaconverter.R
import com.nibrascode.mediaconverter.core.Files
import com.nibrascode.mediaconverter.core.UiText
import com.nibrascode.mediaconverter.domain.ImageFormat
import com.nibrascode.mediaconverter.domain.ImageOutputChoice
import com.nibrascode.mediaconverter.domain.ImagePreset
import com.nibrascode.mediaconverter.domain.MediaKind
import com.nibrascode.mediaconverter.domain.ProcessingError
import com.nibrascode.mediaconverter.domain.RecentItem
import com.nibrascode.mediaconverter.domain.SourceFile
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

data class ImageItemResult(
    val source: SourceFile,
    val item: RecentItem?,
    val error: ProcessingError?,
    val width: Int = 0,
    val height: Int = 0,
    val notes: List<UiText> = emptyList(),
)

sealed interface ImagePhase {
    data object Idle : ImagePhase
    data class Processing(val done: Int, val total: Int) : ImagePhase
    data class Done(val results: List<ImageItemResult>, val elapsedMs: Long) : ImagePhase
}

data class ImageUiState(
    val sources: List<SourceFile> = emptyList(),
    val preset: ImagePreset = ImagePreset.BALANCED,
    val customQuality: Int = 80,
    val customMaxDimension: Int = 2560,
    val output: ImageOutputChoice = ImageOutputChoice.ORIGINAL,
    /** Converter target. */
    val target: ImageFormat = ImageFormat.JPEG,
    val converterQuality: Int = 92,
    val phase: ImagePhase = ImagePhase.Idle,
    val error: ProcessingError? = null,
    val cancelled: Boolean = false,
    val askTransparency: Boolean = false,
) {
    val isProcessing get() = phase is ImagePhase.Processing
}

/** Shared by Image Compressor and the image tab of Media Converter. */
class ImageToolViewModel(app: Application) : ToolViewModel(app) {
    var tool: Tool = Tool.IMAGE_COMPRESSOR
        private set
    private val _state = MutableStateFlow(ImageUiState())
    val state: StateFlow<ImageUiState> = _state.asStateFlow()

    fun init(tool: Tool) {
        this.tool = tool
        viewModelScope.launch {
            val preset = container.settings.current().imagePreset
            _state.update { if (it.sources.isEmpty()) it.copy(preset = preset) else it }
        }
    }

    fun onPicked(uris: List<Uri>) {
        if (uris.isEmpty() || _state.value.isProcessing) return
        viewModelScope.launch {
            val files = withContext(Dispatchers.IO) { uris.map { Files.describe(getApplication(), it) } }
            _state.update { s ->
                val existing = if (s.phase is ImagePhase.Done) emptyList() else s.sources
                val merged = (existing + files).distinctBy { it.uri }.take(MAX_IMAGES)
                val target = if (tool == Tool.CONVERTER) defaultTarget(merged) else s.target
                s.copy(sources = merged, phase = ImagePhase.Idle, error = null, target = target)
            }
        }
    }

    /** Suggests a target different from the first source's format. */
    private fun defaultTarget(sources: List<SourceFile>): ImageFormat = when (ImageFormat.fromMime(sources.firstOrNull()?.mimeType)) {
        ImageFormat.JPEG -> ImageFormat.PNG
        ImageFormat.PNG -> ImageFormat.JPEG
        ImageFormat.WEBP -> ImageFormat.JPEG
        null -> ImageFormat.JPEG
    }

    fun remove(source: SourceFile) = _state.update { it.copy(sources = it.sources - source) }
    fun setPreset(p: ImagePreset) = _state.update { it.copy(preset = p) }
    fun setCustomQuality(q: Int) = _state.update { it.copy(customQuality = q.coerceIn(10, 100)) }
    fun setCustomMaxDimension(d: Int) = _state.update { it.copy(customMaxDimension = d) }
    fun setOutput(o: ImageOutputChoice) = _state.update { it.copy(output = o) }
    fun setTarget(f: ImageFormat) = _state.update { it.copy(target = f) }
    fun setConverterQuality(q: Int) = _state.update { it.copy(converterQuality = q.coerceIn(10, 100)) }
    fun dismissError() = _state.update { it.copy(error = null, cancelled = false) }
    fun dismissTransparency() = _state.update { it.copy(askTransparency = false) }

    fun useWebpInstead() {
        _state.update {
            if (tool == Tool.CONVERTER) it.copy(target = ImageFormat.WEBP, askTransparency = false)
            else it.copy(output = ImageOutputChoice.WEBP, askTransparency = false)
        }
        start(transparencyConfirmed = true)
    }

    /** Format chosen for one source; null means "decide by transparency" (source format can't be written). */
    private fun formatFor(s: ImageUiState, src: SourceFile): ImageFormat? = if (tool == Tool.CONVERTER) s.target else when (s.output) {
        ImageOutputChoice.ORIGINAL -> ImageFormat.fromMime(src.mimeType)
        ImageOutputChoice.JPEG -> ImageFormat.JPEG
        ImageOutputChoice.PNG -> ImageFormat.PNG
        ImageOutputChoice.WEBP -> ImageFormat.WEBP
    }

    private fun mayHaveAlpha(src: SourceFile): Boolean {
        val m = src.mimeType?.lowercase() ?: return true
        return m != "image/jpeg" && m != "image/jpg"
    }

    fun start(transparencyConfirmed: Boolean = false) {
        val s = _state.value
        if (s.sources.isEmpty() || s.isProcessing) return
        // Never turn possibly-transparent images into JPEG silently.
        val jpegFromAlpha = s.sources.any { formatFor(s, it) == ImageFormat.JPEG && mayHaveAlpha(it) }
        if (jpegFromAlpha && !transparencyConfirmed) {
            _state.update { it.copy(askTransparency = true) }
            return
        }
        val state = _state.value
        val quality = when {
            tool == Tool.CONVERTER -> state.converterQuality
            state.preset == ImagePreset.CUSTOM -> state.customQuality
            else -> state.preset.quality
        }
        val maxDim = when {
            tool == Tool.CONVERTER -> 0
            state.preset == ImagePreset.CUSTOM -> state.customMaxDimension
            else -> state.preset.maxDimension
        }
        val sources = state.sources
        _state.update { it.copy(phase = ImagePhase.Processing(0, sources.size), askTransparency = false, error = null, cancelled = false) }
        job = viewModelScope.launch {
            val started = SystemClock.elapsedRealtime()
            val results = mutableListOf<ImageItemResult>()
            try {
                saver.ensureSpace(sources.sumOf { it.size })
                sources.forEachIndexed { index, src ->
                    results += processOne(state, src, quality, maxDim)
                    _state.update { it.copy(phase = ImagePhase.Processing(index + 1, sources.size)) }
                }
                if (results.any { it.item != null }) container.settings.recordToolUse(tool)
                _state.update { it.copy(phase = ImagePhase.Done(results.toList(), SystemClock.elapsedRealtime() - started)) }
            } catch (e: CancellationException) {
                _state.update {
                    if (results.isEmpty()) it.copy(phase = ImagePhase.Idle, cancelled = true)
                    else it.copy(phase = ImagePhase.Done(results.toList(), SystemClock.elapsedRealtime() - started), cancelled = true)
                }
                throw e
            } catch (t: Throwable) {
                _state.update { it.copy(phase = ImagePhase.Idle, error = t.toError()) }
            }
        }
    }

    private suspend fun processOne(s: ImageUiState, src: SourceFile, quality: Int, maxDim: Int): ImageItemResult {
        val requested = formatFor(s, src)
        val temp = container.tempFiles.create("image", requested?.extension ?: "img")
        return try {
            val r = container.imageProcessor.process(src.uri, requested, quality, maxDim, temp)
            val suffix = if (tool == Tool.CONVERTER) "converted" else "compressed"
            val item = saver.save(temp, Files.outputName(src.name, suffix, r.format.extension), r.format.mimeType, MediaKind.IMAGE, src.size, tool)
            val notes = buildList {
                if (requested == null) add(UiText(R.string.label_format_converted, listOf(UiText(formatLabel(r.format)))))
                if (r.flattenedTransparency) add(UiText(R.string.transparency_flattened))
            }
            ImageItemResult(src, item, null, r.width, r.height, notes)
        } catch (e: CancellationException) {
            temp.delete()
            throw e
        } catch (t: Throwable) {
            temp.delete()
            ImageItemResult(src, null, t.toError())
        }
    }

    private fun formatLabel(f: ImageFormat) = when (f) {
        ImageFormat.JPEG -> R.string.format_jpg
        ImageFormat.PNG -> R.string.format_png
        ImageFormat.WEBP -> R.string.format_webp
    }

    override fun cancel() {
        super.cancel()
    }

    fun reset() {
        job?.cancel()
        _state.update { ImageUiState(preset = it.preset, output = it.output, target = it.target) }
    }

    companion object {
        const val MAX_IMAGES = 50
    }
}
