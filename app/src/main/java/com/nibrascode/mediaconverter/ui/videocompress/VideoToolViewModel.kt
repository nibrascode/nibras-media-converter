package com.nibrascode.mediaconverter.ui.videocompress

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.viewModelScope
import com.nibrascode.mediaconverter.core.Files
import com.nibrascode.mediaconverter.domain.AspectPreset
import com.nibrascode.mediaconverter.domain.MediaKind
import com.nibrascode.mediaconverter.domain.ProcessingError
import com.nibrascode.mediaconverter.domain.RecentItem
import com.nibrascode.mediaconverter.domain.ResizeMode
import com.nibrascode.mediaconverter.domain.ResolutionOption
import com.nibrascode.mediaconverter.domain.SourceFile
import com.nibrascode.mediaconverter.domain.Tool
import com.nibrascode.mediaconverter.domain.VideoInfo
import com.nibrascode.mediaconverter.domain.VideoPreset
import com.nibrascode.mediaconverter.media.EncoderSupport
import com.nibrascode.mediaconverter.ui.ToolViewModel
import com.nibrascode.mediaconverter.video.Dimensions
import com.nibrascode.mediaconverter.video.VideoJob
import com.nibrascode.mediaconverter.video.VideoPlanner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface VideoPhase {
    data object Idle : VideoPhase
    data class Processing(val progress: Float?, val saving: Boolean) : VideoPhase
    data class Done(val item: RecentItem, val originalBytes: Long, val elapsedMs: Long, val width: Int, val height: Int, val hasAudio: Boolean) : VideoPhase
}

data class VideoUiState(
    val source: SourceFile? = null,
    val info: VideoInfo? = null,
    val loading: Boolean = false,
    val preset: VideoPreset = VideoPreset.BALANCED,
    val resolution: ResolutionOption = ResolutionOption.ORIGINAL,
    val resolutions: List<ResolutionOption> = listOf(ResolutionOption.ORIGINAL, ResolutionOption.CUSTOM),
    val aspect: AspectPreset = AspectPreset.ORIGINAL,
    val mode: ResizeMode = ResizeMode.CROP,
    val shortSide: Int = 0,
    val shortSides: List<Int> = emptyList(),
    val customWidth: String = "",
    val customHeight: String = "",
    val customBitrateMbps: Float = 4f,
    val phase: VideoPhase = VideoPhase.Idle,
    val error: ProcessingError? = null,
    val cancelled: Boolean = false,
) {
    val isProcessing get() = phase is VideoPhase.Processing
}

/** Shared by Video Compressor, Video Resizer and the video tab of Media Converter. */
class VideoToolViewModel(app: Application) : ToolViewModel(app) {
    var tool: Tool = Tool.VIDEO_COMPRESSOR
        private set

    private val _state = MutableStateFlow(VideoUiState())
    val state: StateFlow<VideoUiState> = _state.asStateFlow()

    fun init(tool: Tool) {
        if (this.tool == tool && _state.value.source != null) return
        this.tool = tool
        viewModelScope.launch {
            val preset = container.settings.current().videoPreset
            _state.update { it.copy(preset = preset) }
        }
    }

    fun onPicked(uri: Uri) {
        if (_state.value.isProcessing) return
        _state.update { VideoUiState(preset = it.preset, loading = true) }
        viewModelScope.launch {
            try {
                val src = withContext(Dispatchers.IO) { Files.describe(getApplication(), uri) }
                val info = container.inspector.videoInfo(uri)
                val dims = Dimensions(info.displayWidth, info.displayHeight)
                val supports4k = withContext(Dispatchers.IO) { EncoderSupport.supports2160p() }
                val sides = listOf(dims.shortSide, 1080, 720, 480).filter { it <= dims.shortSide }.distinct()
                _state.update {
                    it.copy(
                        source = src, info = info, loading = false,
                        resolutions = VideoPlanner.availableResolutions(dims, supports4k),
                        resolution = ResolutionOption.ORIGINAL,
                        shortSides = sides, shortSide = sides.firstOrNull { s -> s <= 1080 } ?: dims.shortSide,
                        customWidth = dims.width.toString(), customHeight = dims.height.toString(),
                        customBitrateMbps = (VideoPlanner.sourceVideoBitrate(info.bitrate, info.hasAudio) / 1_000_000f * 0.6f).coerceIn(0.5f, 20f),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.update { it.copy(loading = false, source = null, info = null, error = t.toError()) }
            }
        }
    }

    fun setPreset(p: VideoPreset) = _state.update { it.copy(preset = p) }
    fun setResolution(r: ResolutionOption) = _state.update { it.copy(resolution = r) }
    fun setAspect(a: AspectPreset) = _state.update { it.copy(aspect = a) }
    fun setMode(m: ResizeMode) = _state.update { it.copy(mode = m) }
    fun setShortSide(s: Int) = _state.update { it.copy(shortSide = s) }
    fun setCustomWidth(v: String) = _state.update { it.copy(customWidth = v) }
    fun setCustomHeight(v: String) = _state.update { it.copy(customHeight = v) }
    fun setCustomBitrate(v: Float) = _state.update { it.copy(customBitrateMbps = v) }
    fun dismissError() = _state.update { it.copy(error = null, cancelled = false) }

    fun customDimensions(s: VideoUiState = _state.value): Dimensions? {
        val w = s.customWidth.toIntOrNull() ?: return null
        val h = s.customHeight.toIntOrNull() ?: return null
        return Dimensions(w, h).takeIf { VideoPlanner.isValid(it) }
    }

    /** Output frame size for the current settings; null when custom dimensions are invalid. */
    fun targetDimensions(s: VideoUiState = _state.value): Dimensions? {
        val info = s.info ?: return null
        val src = Dimensions(info.displayWidth, info.displayHeight)
        return when (tool) {
            Tool.VIDEO_RESIZER -> VideoPlanner.aspectTarget(src, s.aspect, s.shortSide, customDimensions(s))
            Tool.CONVERTER -> Dimensions(VideoPlanner.even(src.width), VideoPlanner.even(src.height))
            else -> VideoPlanner.resolutionTarget(src, s.resolution, customDimensions(s))
        }
    }

    fun videoBitrate(s: VideoUiState = _state.value): Int? {
        val info = s.info ?: return null
        val target = targetDimensions(s) ?: return null
        return VideoPlanner.videoBitrate(
            target, info.frameRate, s.preset, (s.customBitrateMbps * 1_000_000).toInt(),
            VideoPlanner.sourceVideoBitrate(info.bitrate, info.hasAudio),
            capAtSource = tool != Tool.VIDEO_RESIZER,
        )
    }

    /** Estimated output size in bytes, labelled as an estimate in the UI. */
    fun estimate(s: VideoUiState = _state.value): Long? {
        val info = s.info ?: return null
        val vb = videoBitrate(s) ?: return null
        return VideoPlanner.estimateBytes(vb, if (info.hasAudio) VideoPlanner.DEFAULT_AUDIO_BITRATE else 0, info.durationMs)
    }

    fun start() {
        val s = _state.value
        val src = s.source ?: return
        val info = s.info ?: return
        if (s.isProcessing) return
        val target = targetDimensions(s)
        val bitrate = videoBitrate(s)
        if (target == null || bitrate == null) {
            _state.update { it.copy(error = ProcessingError.INVALID_DIMENSIONS) }
            return
        }
        val srcDims = Dimensions(VideoPlanner.even(info.displayWidth), VideoPlanner.even(info.displayHeight))
        val needsFrameChange = target != srcDims
        _state.update { it.copy(phase = VideoPhase.Processing(0f, false), error = null, cancelled = false) }
        job = viewModelScope.launch {
            val started = SystemClock.elapsedRealtime()
            val temp = container.tempFiles.create("video", "mp4")
            try {
                saver.ensureSpace(estimate(s) ?: src.size)
                val settings = container.settings.current()
                val result = container.videoProcessor.transcode(
                    VideoJob(
                        input = src.uri,
                        target = if (needsFrameChange) target else null,
                        mode = if (tool == Tool.VIDEO_RESIZER) s.mode else ResizeMode.FIT,
                        videoBitrate = bitrate,
                        preferHevc = settings.preferHevc,
                    ),
                    temp,
                ) { p -> _state.update { st -> if (st.isProcessing) st.copy(phase = VideoPhase.Processing(p, false)) else st } }
                _state.update { it.copy(phase = VideoPhase.Processing(1f, true)) }
                val suffix = when (tool) {
                    Tool.VIDEO_RESIZER -> "resized"
                    Tool.CONVERTER -> "converted"
                    else -> "compressed"
                }
                val item = saver.save(temp, Files.outputName(src.name, suffix, "mp4"), "video/mp4", MediaKind.VIDEO, src.size, tool)
                container.settings.recordToolUse(tool)
                val w = if (result.width > 0) result.width else target.width
                val h = if (result.height > 0) result.height else target.height
                _state.update {
                    it.copy(phase = VideoPhase.Done(item, src.size, SystemClock.elapsedRealtime() - started, w, h, result.hasAudio))
                }
            } catch (e: CancellationException) {
                temp.delete()
                _state.update { it.copy(phase = VideoPhase.Idle, cancelled = true) }
                throw e
            } catch (t: Throwable) {
                temp.delete()
                _state.update { it.copy(phase = VideoPhase.Idle, error = t.toError()) }
            }
        }
    }

    override fun cancel() {
        super.cancel()
        _state.update { it.copy(phase = VideoPhase.Idle, cancelled = true) }
    }

    fun reset() {
        job?.cancel()
        _state.update { VideoUiState(preset = it.preset) }
    }
}
