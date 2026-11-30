package com.nibrascode.mediaconverter.ui.pdf

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Rotate90DegreesCw
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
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
import com.nibrascode.mediaconverter.domain.PdfFitMode
import com.nibrascode.mediaconverter.domain.PdfOrientation
import com.nibrascode.mediaconverter.domain.PdfPageSize
import com.nibrascode.mediaconverter.domain.Tool
import com.nibrascode.mediaconverter.pdf.PdfPreviewRenderer
import com.nibrascode.mediaconverter.ui.components.EmptyState
import com.nibrascode.mediaconverter.ui.components.ErrorBanner
import com.nibrascode.mediaconverter.ui.components.KeepScreenOn
import com.nibrascode.mediaconverter.ui.components.NoteText
import com.nibrascode.mediaconverter.ui.components.OptionChips
import com.nibrascode.mediaconverter.ui.components.ProcessingPanel
import com.nibrascode.mediaconverter.ui.components.ResultCard
import com.nibrascode.mediaconverter.ui.components.SectionCard
import com.nibrascode.mediaconverter.ui.components.SectionLabel
import com.nibrascode.mediaconverter.ui.components.StatRow
import com.nibrascode.mediaconverter.ui.components.Thumbnail
import com.nibrascode.mediaconverter.ui.components.ToolScaffold
import com.nibrascode.mediaconverter.ui.components.label
import com.nibrascode.mediaconverter.ui.components.rememberWriteAccess
import com.nibrascode.mediaconverter.ui.components.title
import com.nibrascode.mediaconverter.ui.imagecompress.ExitConfirm
import com.nibrascode.mediaconverter.ui.theme.LocalToolAccents

@Composable
fun PdfScreen(onBack: () -> Unit) {
    val vm: PdfViewModel = viewModel()
    val incoming by IncomingShare.pending.collectAsStateWithLifecycle()
    LaunchedEffect(incoming) { IncomingShare.take(Tool.IMAGE_TO_PDF)?.let { vm.add(it) } }
    val state by vm.state.collectAsStateWithLifecycle()
    val keepOn by vm.keepScreenOn.collectAsStateWithLifecycle()
    val shared by vm.usesSharedFolders.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    var confirmExit by rememberSaveable { mutableStateOf(false) }
    val back = { if (state.isProcessing) confirmExit = true else onBack() }
    BackHandler(onBack = back)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(50)) { vm.add(it) }
    val pick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    val withWrite = rememberWriteAccess(shared)
    KeepScreenOn(keepOn && state.isProcessing)

    ToolScaffold(title = Tool.IMAGE_TO_PDF.title(), onBack = back) {
        state.error?.let { ErrorBanner(stringResource(it.message)) { vm.dismissError() } }
        if (state.cancelled) ErrorBanner(stringResource(R.string.processing_cancelled)) { vm.dismissError() }

        val phase = state.phase
        if (phase is PdfPhase.Done) {
            ResultCard(
                item = phase.item,
                originalBytes = phase.originalBytes,
                elapsedMs = phase.elapsedMs,
                extraRows = listOf(stringResource(R.string.label_pages) to pluralStringResource(R.plurals.plural_pages, phase.pages, phase.pages)),
                onStartOver = { vm.reset() },
            )
            SectionLabel(stringResource(R.string.pdf_preview))
            PdfPreview(phase.item.uri, phase.pages)
            return@ToolScaffold
        }

        if (state.items.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.PictureAsPdf,
                title = stringResource(R.string.empty_pdf_title),
                description = stringResource(R.string.empty_pdf_desc),
                tint = LocalToolAccents.current.pdf,
            ) { Button(onClick = pick) { Text(stringResource(R.string.action_select_images)) } }
            return@ToolScaffold
        }

        val enabled = !state.isProcessing
        SectionCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    pluralStringResource(R.plurals.plural_pages, state.items.size, state.items.size),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(onClick = pick, enabled = enabled) { Text(stringResource(R.string.action_add_images)) }
            }
            NoteText(stringResource(R.string.pdf_reorder_hint))
            state.items.forEachIndexed { index, item ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(String.format(locale, "%d", index + 1), style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(28.dp))
                    Thumbnail(item.uri, isVideo = false, size = 52.dp, modifier = Modifier.rotate(item.rotation.toFloat()))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                        Text(Formatters.size(context, state.sizes[item.id] ?: 0), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { vm.move(item.id, -1) }, enabled = enabled && index > 0) {
                        Icon(Icons.Outlined.KeyboardArrowUp, stringResource(R.string.action_move_up))
                    }
                    IconButton(onClick = { vm.move(item.id, 1) }, enabled = enabled && index < state.items.lastIndex) {
                        Icon(Icons.Outlined.KeyboardArrowDown, stringResource(R.string.action_move_down))
                    }
                    IconButton(onClick = { vm.rotate(item.id) }, enabled = enabled) {
                        Icon(Icons.Outlined.Rotate90DegreesCw, stringResource(R.string.action_rotate))
                    }
                    IconButton(onClick = { vm.remove(item.id) }, enabled = enabled) {
                        Icon(Icons.Outlined.Close, stringResource(R.string.action_remove))
                    }
                }
            }
        }

        SectionCard {
            SectionLabel(stringResource(R.string.label_page_size))
            OptionChips(PdfPageSize.entries, state.options.pageSize, { it.label() }, vm::setPageSize, enabled)
            if (state.options.pageSize != PdfPageSize.ORIGINAL) {
                SectionLabel(stringResource(R.string.label_orientation))
                OptionChips(PdfOrientation.entries, state.options.orientation, { it.label() }, vm::setOrientation, enabled)
                SectionLabel(stringResource(R.string.label_fit_mode))
                OptionChips(PdfFitMode.entries, state.options.fitMode, { it.label() }, vm::setFit, enabled)
            }
            StatRow(stringResource(R.string.label_margins), stringResource(R.string.unit_pt, String.format(locale, "%d", state.options.marginPt)))
            Slider(
                value = state.options.marginPt.toFloat(),
                onValueChange = { vm.setMargin((it / 4).toInt() * 4) },
                valueRange = 0f..72f,
                enabled = enabled,
            )
            PageSketch(state.options.pageSize, state.options.orientation, state.options.marginPt)
        }

        if (phase is PdfPhase.Processing) {
            ProcessingPanel(
                progress = if (phase.saving) null else phase.done.toFloat() / phase.total.coerceAtLeast(1),
                subtitle = if (phase.saving) stringResource(R.string.processing_saving) else stringResource(R.string.label_progress_items, phase.done, phase.total),
                onCancel = { vm.cancel() },
            )
        } else {
            Button(onClick = { withWrite { vm.start() } }, modifier = Modifier.fillMaxWidth().height(54.dp)) {
                Text(stringResource(R.string.action_create_pdf))
            }
        }
    }
    if (confirmExit) ExitConfirm(onStop = { confirmExit = false; vm.cancel(); onBack() }, onDismiss = { confirmExit = false })
}

/** Small visual of the page shape and margins so options are easy to understand. */
@Composable
private fun PageSketch(size: PdfPageSize, orientation: PdfOrientation, margin: Int) {
    val ratio = when (size) {
        PdfPageSize.A4 -> 595f / 842f
        PdfPageSize.LETTER -> 612f / 792f
        PdfPageSize.ORIGINAL -> return
    }.let { if (orientation == PdfOrientation.LANDSCAPE) 1f / it else it }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .height(120.dp)
                .aspectRatio(ratio)
                .background(Color.White, MaterialTheme.shapes.extraSmall)
                .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.extraSmall),
        ) {
            val inset = (120f * margin / 842f).dp
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .padding(inset)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            )
        }
    }
}

@Composable
private fun PdfPreview(uri: Uri, pages: Int) {
    val context = LocalContext.current
    val widthPx = with(androidx.compose.ui.platform.LocalDensity.current) { (LocalConfiguration.current.screenWidthDp.dp - 40.dp).roundToPx() }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        for (i in 0 until minOf(pages, 20)) {
            val bmp by produceState<Bitmap?>(null, uri, i) { value = PdfPreviewRenderer.render(context, uri, i, widthPx) }
            val b = bmp
            if (b != null) {
                Image(
                    b.asImageBitmap(), contentDescription = null, contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant),
                )
            } else {
                Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
        }
    }
}
