package com.nibrascode.mediaconverter.ui.videocompress

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.Transform
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nibrascode.mediaconverter.core.IncomingShare
import com.nibrascode.mediaconverter.R
import com.nibrascode.mediaconverter.core.Formatters
import com.nibrascode.mediaconverter.domain.AspectPreset
import com.nibrascode.mediaconverter.domain.ResizeMode
import com.nibrascode.mediaconverter.domain.ResolutionOption
import com.nibrascode.mediaconverter.domain.Tool
import com.nibrascode.mediaconverter.domain.VideoPreset
import com.nibrascode.mediaconverter.ui.components.ConfirmDialog
import com.nibrascode.mediaconverter.ui.components.EmptyState
import com.nibrascode.mediaconverter.ui.components.ErrorBanner
import com.nibrascode.mediaconverter.ui.components.FileHeader
import com.nibrascode.mediaconverter.ui.components.KeepScreenOn
import com.nibrascode.mediaconverter.ui.components.NoteText
import com.nibrascode.mediaconverter.ui.components.NumberField
import com.nibrascode.mediaconverter.ui.components.OptionChips
import com.nibrascode.mediaconverter.ui.components.ProcessingPanel
import com.nibrascode.mediaconverter.ui.components.ResultCard
import com.nibrascode.mediaconverter.ui.components.SectionCard
import com.nibrascode.mediaconverter.ui.components.SectionLabel
import com.nibrascode.mediaconverter.ui.components.StatRow
import com.nibrascode.mediaconverter.ui.components.ToolScaffold
import com.nibrascode.mediaconverter.ui.components.VideoPlayer
import com.nibrascode.mediaconverter.ui.components.label
import com.nibrascode.mediaconverter.ui.components.rememberWriteAccess
import com.nibrascode.mediaconverter.ui.components.title
import com.nibrascode.mediaconverter.ui.theme.LocalToolAccents

@Composable
fun VideoToolScreen(tool: Tool, onBack: () -> Unit) {
    val vm: VideoToolViewModel = viewModel(key = "video_${tool.name}")
    LaunchedEffect(tool) { vm.init(tool) }
    val incoming by IncomingShare.pending.collectAsStateWithLifecycle()
    LaunchedEffect(incoming) { IncomingShare.take(tool)?.firstOrNull()?.let { vm.onPicked(it) } }
    val state by vm.state.collectAsStateWithLifecycle()
    var confirmExit by rememberSaveable { mutableStateOf(false) }
    val back = { if (state.isProcessing) confirmExit = true else onBack() }
    BackHandler(onBack = back)
    ToolScaffold(title = tool.title(), onBack = back) {
        VideoToolContent(vm, tool)
    }
    if (confirmExit) {
        ConfirmDialog(
            title = stringResource(R.string.processing_cancel_title),
            message = stringResource(R.string.processing_cancel_message),
            confirmText = stringResource(R.string.action_cancel),
            dismissText = stringResource(R.string.processing_keep_going),
            onConfirm = { confirmExit = false; vm.cancel(); onBack() },
            onDismiss = { confirmExit = false },
        )
    }
}

/** Body of every video tool. Also embedded in the Media Converter's video tab. */
@Composable
fun ColumnScope.VideoToolContent(vm: VideoToolViewModel, tool: Tool) {
    val state by vm.state.collectAsStateWithLifecycle()
    val keepOn by vm.keepScreenOn.collectAsStateWithLifecycle()
    val shared by vm.usesSharedFolders.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val accents = LocalToolAccents.current
    val accent = when (tool) {
        Tool.VIDEO_RESIZER -> accents.resize
        Tool.CONVERTER -> accents.convert
        else -> accents.video
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) vm.onPicked(uri) }
    val pick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }
    val withWrite = rememberWriteAccess(shared)
    KeepScreenOn(keepOn && state.isProcessing)

    state.error?.let { ErrorBanner(stringResource(it.message)) { vm.dismissError() } }
    if (state.cancelled) ErrorBanner(stringResource(R.string.processing_cancelled)) { vm.dismissError() }

    val phase = state.phase
    if (phase is VideoPhase.Done) {
        VideoPlayer(phase.item.uri, phase.width.toFloat() / phase.height.coerceAtLeast(1))
        ResultCard(
            item = phase.item,
            originalBytes = phase.originalBytes,
            elapsedMs = phase.elapsedMs,
            extraRows = listOf(
                stringResource(R.string.label_resolution) to Formatters.dimensions(locale, phase.width, phase.height),
                stringResource(R.string.label_audio) to stringResource(if (phase.hasAudio) R.string.label_audio_kept else R.string.label_audio_none),
            ),
            onStartOver = { vm.reset() },
        )
        return
    }

    if (state.loading) {
        Box(Modifier.fillMaxWidth().height(240.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    val source = state.source
    val info = state.info
    if (source == null || info == null) {
        EmptyState(
            icon = when (tool) {
                Tool.VIDEO_RESIZER -> Icons.Outlined.AspectRatio
                Tool.CONVERTER -> Icons.Outlined.Transform
                else -> Icons.Outlined.Compress
            },
            title = stringResource(R.string.empty_video_title),
            description = stringResource(R.string.empty_video_desc),
            tint = accent,
        ) { Button(onClick = pick) { Text(stringResource(R.string.action_select_video)) } }
        if (tool == Tool.CONVERTER) SupportedVideoNote()
        return
    }

    VideoPlayer(source.uri, info.displayWidth.toFloat() / info.displayHeight)
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                FileHeader(
                    source.name,
                    listOf(
                        Formatters.size(context, source.size),
                        Formatters.dimensions(locale, info.displayWidth, info.displayHeight),
                        Formatters.duration(locale, info.durationMs),
                    ).joinToString(" · "),
                )
            }
            TextButton(onClick = pick, enabled = !state.isProcessing) { Text(stringResource(R.string.action_change)) }
        }
    }

    val enabled = !state.isProcessing
    when (tool) {
        Tool.VIDEO_RESIZER -> ResizerControls(vm, state, enabled)
        Tool.CONVERTER -> SectionCard {
            SectionLabel(stringResource(R.string.converter_target))
            Text(stringResource(R.string.format_mp4), style = MaterialTheme.typography.titleMedium)
            NoteText(stringResource(R.string.video_audio_note))
        }
        else -> SectionCard {
            SectionLabel(stringResource(R.string.label_resolution))
            OptionChips(state.resolutions, state.resolution, { it.label() }, vm::setResolution, enabled)
            if (state.resolution == ResolutionOption.CUSTOM) CustomSize(vm, state, enabled)
        }
    }

    SectionCard {
        SectionLabel(stringResource(R.string.label_quality))
        OptionChips(VideoPreset.entries, state.preset, { it.label() }, vm::setPreset, enabled)
        if (state.preset == VideoPreset.CUSTOM) {
            StatRow(stringResource(R.string.label_bitrate), stringResource(R.string.unit_mbps, String.format(locale, "%.1f", state.customBitrateMbps)))
            Slider(value = state.customBitrateMbps, onValueChange = vm::setCustomBitrate, valueRange = 0.5f..20f, enabled = enabled)
        }
    }

    SectionCard {
        val target = vm.targetDimensions(state)
        val estimate = vm.estimate(state)
        StatRow(stringResource(R.string.label_original_size), Formatters.size(context, source.size))
        StatRow(
            stringResource(R.string.label_estimated_size),
            if (estimate != null) "≈ " + Formatters.size(context, estimate) else "—",
            emphasize = true,
        )
        StatRow(stringResource(R.string.label_output_resolution), target?.let { Formatters.dimensions(locale, it.width, it.height) } ?: "—")
        StatRow(stringResource(R.string.label_audio), stringResource(if (info.hasAudio) R.string.label_audio_kept else R.string.label_audio_none))
        NoteText(stringResource(R.string.label_estimate_note))
    }

    if (phase is VideoPhase.Processing) {
        ProcessingPanel(
            progress = if (phase.saving) null else phase.progress,
            subtitle = if (phase.saving) stringResource(R.string.processing_saving) else null,
            onCancel = { vm.cancel() },
        )
    } else {
        Button(
            onClick = { withWrite { vm.start() } },
            modifier = Modifier.fillMaxWidth().height(54.dp),
        ) {
            Text(
                stringResource(
                    when (tool) {
                        Tool.VIDEO_RESIZER -> R.string.action_resize
                        Tool.CONVERTER -> R.string.action_convert
                        else -> R.string.action_compress
                    },
                ),
            )
        }
    }
}

@Composable
private fun CustomSize(vm: VideoToolViewModel, state: VideoUiState, enabled: Boolean) {
    val invalid = vm.customDimensions(state) == null
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        NumberField(stringResource(R.string.label_width), state.customWidth, { if (enabled) vm.setCustomWidth(it) }, Modifier.weight(1f), invalid)
        NumberField(stringResource(R.string.label_height), state.customHeight, { if (enabled) vm.setCustomHeight(it) }, Modifier.weight(1f), invalid)
    }
    if (invalid) Text(stringResource(R.string.error_invalid_dimensions), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun ResizerControls(vm: VideoToolViewModel, state: VideoUiState, enabled: Boolean) {
    val locale = LocalConfiguration.current.locales[0]
    SectionCard {
        SectionLabel(stringResource(R.string.label_aspect_ratio))
        OptionChips(AspectPreset.entries, state.aspect, { it.label() }, vm::setAspect, enabled)
        if (state.aspect == AspectPreset.CUSTOM) {
            CustomSize(vm, state, enabled)
        } else if (state.shortSides.isNotEmpty()) {
            SectionLabel(stringResource(R.string.label_output_resolution))
            OptionChips(state.shortSides, state.shortSide, { stringResource(R.string.unit_progressive, String.format(locale, "%d", it)) }, vm::setShortSide, enabled)
        }
    }
    if (state.aspect != AspectPreset.ORIGINAL) {
        SectionCard {
            SectionLabel(stringResource(R.string.label_mode))
            ModeOption(stringResource(R.string.mode_crop), stringResource(R.string.mode_crop_desc), state.mode == ResizeMode.CROP, enabled) { vm.setMode(ResizeMode.CROP) }
            ModeOption(stringResource(R.string.mode_fit), stringResource(R.string.mode_fit_desc), state.mode == ResizeMode.FIT, enabled) { vm.setMode(ResizeMode.FIT) }
        }
    }
}

@Composable
private fun ModeOption(title: String, desc: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent),
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = selected, onClick = onClick, enabled = enabled)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun SupportedVideoNote() {
    SectionCard {
        SectionLabel(stringResource(R.string.converter_supported_title))
        NoteText(stringResource(R.string.converter_supported_video))
    }
}
