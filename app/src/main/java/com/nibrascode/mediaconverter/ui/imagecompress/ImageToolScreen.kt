package com.nibrascode.mediaconverter.ui.imagecompress

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PhotoSizeSelectLarge
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Transform
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nibrascode.mediaconverter.core.IncomingShare
import com.nibrascode.mediaconverter.R
import com.nibrascode.mediaconverter.core.Formatters
import com.nibrascode.mediaconverter.domain.ImageFormat
import com.nibrascode.mediaconverter.domain.ImageOutputChoice
import com.nibrascode.mediaconverter.domain.ImagePreset
import com.nibrascode.mediaconverter.domain.Tool
import com.nibrascode.mediaconverter.ui.components.ConfirmDialog
import com.nibrascode.mediaconverter.ui.components.EmptyState
import com.nibrascode.mediaconverter.ui.components.ErrorBanner
import com.nibrascode.mediaconverter.ui.components.FileActions
import com.nibrascode.mediaconverter.ui.components.ImagePreview
import com.nibrascode.mediaconverter.ui.components.KeepScreenOn
import com.nibrascode.mediaconverter.ui.components.NoteText
import com.nibrascode.mediaconverter.ui.components.OptionChips
import com.nibrascode.mediaconverter.ui.components.ProcessingPanel
import com.nibrascode.mediaconverter.ui.components.ResultCard
import com.nibrascode.mediaconverter.ui.components.SectionCard
import com.nibrascode.mediaconverter.ui.components.SectionLabel
import com.nibrascode.mediaconverter.ui.components.SizeComparison
import com.nibrascode.mediaconverter.ui.components.StatRow
import com.nibrascode.mediaconverter.ui.components.Thumbnail
import com.nibrascode.mediaconverter.ui.components.ToolScaffold
import com.nibrascode.mediaconverter.ui.components.label
import com.nibrascode.mediaconverter.ui.components.rememberWriteAccess
import com.nibrascode.mediaconverter.ui.components.title
import com.nibrascode.mediaconverter.ui.theme.LocalToolAccents

@Composable
fun ImageCompressorScreen(onBack: () -> Unit) {
    val vm: ImageToolViewModel = viewModel(key = "image_compressor")
    LaunchedEffect(Unit) { vm.init(Tool.IMAGE_COMPRESSOR) }
    val incoming by IncomingShare.pending.collectAsStateWithLifecycle()
    LaunchedEffect(incoming) { IncomingShare.take(Tool.IMAGE_COMPRESSOR)?.let { vm.onPicked(it) } }
    val state by vm.state.collectAsStateWithLifecycle()
    var confirmExit by rememberSaveable { mutableStateOf(false) }
    val back = { if (state.isProcessing) confirmExit = true else onBack() }
    BackHandler(onBack = back)
    ToolScaffold(title = Tool.IMAGE_COMPRESSOR.title(), onBack = back) {
        ImageToolContent(vm, Tool.IMAGE_COMPRESSOR)
    }
    if (confirmExit) ExitConfirm(onStop = { confirmExit = false; vm.cancel(); onBack() }, onDismiss = { confirmExit = false })
}

@Composable
fun ExitConfirm(onStop: () -> Unit, onDismiss: () -> Unit) {
    ConfirmDialog(
        title = stringResource(R.string.processing_cancel_title),
        message = stringResource(R.string.processing_cancel_message),
        confirmText = stringResource(R.string.action_cancel),
        dismissText = stringResource(R.string.processing_keep_going),
        onConfirm = onStop,
        onDismiss = onDismiss,
    )
}

private val MaxDimensions = listOf(0, 4096, 2560, 1920, 1280, 1024)

@Composable
fun ColumnScope.ImageToolContent(vm: ImageToolViewModel, tool: Tool) {
    val state by vm.state.collectAsStateWithLifecycle()
    val keepOn by vm.keepScreenOn.collectAsStateWithLifecycle()
    val shared by vm.usesSharedFolders.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val accents = LocalToolAccents.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(ImageToolViewModel.MAX_IMAGES)) { vm.onPicked(it) }
    val pick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    val withWrite = rememberWriteAccess(shared)
    KeepScreenOn(keepOn && state.isProcessing)

    state.error?.let { ErrorBanner(stringResource(it.message)) { vm.dismissError() } }
    if (state.cancelled) ErrorBanner(stringResource(R.string.processing_cancelled)) { vm.dismissError() }

    if (state.askTransparency) {
        ConfirmDialog(
            title = stringResource(R.string.transparency_title),
            message = stringResource(R.string.transparency_message),
            confirmText = stringResource(R.string.action_continue),
            onConfirm = { withWrite { vm.start(transparencyConfirmed = true) } },
            onDismiss = { vm.dismissTransparency() },
            extraText = stringResource(R.string.transparency_use_webp),
            onExtra = { withWrite { vm.useWebpInstead() } },
        )
    }

    val phase = state.phase
    if (phase is ImagePhase.Done) {
        ImageResults(phase, onStartOver = { vm.reset() })
        return
    }

    if (state.sources.isEmpty()) {
        EmptyState(
            icon = if (tool == Tool.CONVERTER) Icons.Outlined.Transform else Icons.Outlined.PhotoSizeSelectLarge,
            title = stringResource(R.string.empty_images_title),
            description = stringResource(R.string.empty_images_desc),
            tint = if (tool == Tool.CONVERTER) accents.convert else accents.image,
        ) { Button(onClick = pick) { Text(stringResource(R.string.action_select_images)) } }
        if (tool == Tool.CONVERTER) {
            SectionCard {
                SectionLabel(stringResource(R.string.converter_supported_title))
                NoteText(stringResource(R.string.converter_supported_images))
            }
        }
        return
    }

    val enabled = !state.isProcessing
    if (state.sources.size == 1) ImagePreview(state.sources.first().uri)
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                pluralStringResource(R.plurals.plural_images, state.sources.size, state.sources.size) + " · " +
                    Formatters.size(context, state.sources.sumOf { it.size }),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(onClick = pick, enabled = enabled) { Text(stringResource(R.string.action_add_images)) }
        }
        state.sources.forEach { src ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Thumbnail(src.uri, isVideo = false, size = 48.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(src.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                    Text(Formatters.size(context, src.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { vm.remove(src) }, enabled = enabled) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_remove))
                }
            }
        }
    }

    if (tool == Tool.CONVERTER) {
        SectionCard {
            SectionLabel(stringResource(R.string.converter_target))
            OptionChips(ImageFormat.entries, state.target, { it.label() }, vm::setTarget, enabled)
            if (state.target.isLossy) {
                StatRow(stringResource(R.string.label_quality), Formatters.number(locale, state.converterQuality))
                Slider(value = state.converterQuality.toFloat(), onValueChange = { vm.setConverterQuality(it.toInt()) }, valueRange = 10f..100f, enabled = enabled)
            } else {
                NoteText(stringResource(R.string.label_lossless_note))
            }
            NoteText(stringResource(R.string.converter_supported_images))
        }
    } else {
        SectionCard {
            SectionLabel(stringResource(R.string.label_quality))
            OptionChips(ImagePreset.entries, state.preset, { it.label() }, vm::setPreset, enabled)
            if (state.preset == ImagePreset.CUSTOM) {
                StatRow(stringResource(R.string.label_quality), Formatters.number(locale, state.customQuality))
                Slider(value = state.customQuality.toFloat(), onValueChange = { vm.setCustomQuality(it.toInt()) }, valueRange = 10f..100f, enabled = enabled)
                SectionLabel(stringResource(R.string.label_max_dimension))
                OptionChips(
                    MaxDimensions, state.customMaxDimension,
                    { if (it == 0) stringResource(R.string.label_no_resize) else stringResource(R.string.unit_px, String.format(locale, "%d", it)) },
                    vm::setCustomMaxDimension, enabled,
                )
            } else {
                StatRow(
                    stringResource(R.string.label_max_dimension),
                    stringResource(R.string.unit_px, String.format(locale, "%d", state.preset.maxDimension)),
                )
            }
        }
        SectionCard {
            SectionLabel(stringResource(R.string.label_output_format))
            OptionChips(ImageOutputChoice.entries, state.output, { it.label() }, vm::setOutput, enabled)
            if (state.output == ImageOutputChoice.PNG) NoteText(stringResource(R.string.label_lossless_note))
        }
    }

    if (phase is ImagePhase.Processing) {
        ProcessingPanel(
            progress = if (phase.total > 0) phase.done.toFloat() / phase.total else null,
            subtitle = stringResource(R.string.label_progress_items, phase.done, phase.total),
            onCancel = { vm.cancel() },
        )
    } else {
        Button(onClick = { withWrite { vm.start() } }, modifier = Modifier.fillMaxWidth().height(54.dp)) {
            Text(stringResource(if (tool == Tool.CONVERTER) R.string.action_convert else R.string.action_compress))
        }
    }
}

@Composable
private fun ImageResults(phase: ImagePhase.Done, onStartOver: () -> Unit) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val ok = phase.results.filter { it.item != null }
    val failed = phase.results.filter { it.item == null }
    if (phase.results.size == 1 && ok.size == 1) {
        val r = ok.first()
        val item = r.item!!
        ImagePreview(item.uri)
        ResultCard(
            item = item,
            originalBytes = r.source.size,
            elapsedMs = phase.elapsedMs,
            extraRows = listOf(stringResource(R.string.label_resolution) to Formatters.dimensions(locale, r.width, r.height)),
            notes = r.notes,
            onStartOver = onStartOver,
        )
        return
    }
    SectionCard {
        Text(stringResource(R.string.result_title), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.result_batch_summary, ok.size, failed.size), style = MaterialTheme.typography.bodyMedium)
        SizeComparison(ok.sumOf { it.source.size }, ok.sumOf { it.item!!.size })
        StatRow(stringResource(R.string.label_processing_time), Formatters.elapsed(locale, phase.elapsedMs))
        ok.firstOrNull()?.item?.let { StatRow(stringResource(R.string.label_location), Formatters.ltr(it.location)) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FilledTonalButton(
                onClick = { FileActions.share(context, ok.map { it.item!!.uri to it.item.mimeType }) },
                enabled = ok.isNotEmpty(),
                modifier = Modifier.weight(1f),
            ) { Icon(Icons.Outlined.Share, null, Modifier.size(18.dp)); Text(" " + stringResource(R.string.action_share)) }
            OutlinedButton(onClick = onStartOver, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.action_start_over)) }
        }
    }
    SectionCard {
        phase.results.forEachIndexed { i, r ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Thumbnail(r.item?.uri ?: r.source.uri, isVideo = false, size = 52.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(r.item?.name ?: r.source.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                    if (r.item != null) {
                        val f = Formatters.savedFraction(r.source.size, r.item.size)
                        Text(
                            Formatters.size(context, r.source.size) + " → " + Formatters.size(context, r.item.size) + "  (" +
                                (if (f >= 0) "−" else "+") + Formatters.absPercent(locale, f) + ")",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (f >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                        )
                        r.notes.forEach { NoteText(it.resolve()) }
                    } else if (r.error != null) {
                        Text(stringResource(r.error.message), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
                if (r.item != null) {
                    IconButton(onClick = { FileActions.open(context, r.item.uri, r.item.mimeType) }) {
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = stringResource(R.string.action_open))
                    }
                }
            }
        }
    }
}

