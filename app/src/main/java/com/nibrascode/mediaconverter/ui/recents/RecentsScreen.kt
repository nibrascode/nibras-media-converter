package com.nibrascode.mediaconverter.ui.recents

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.HideSource
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nibrascode.mediaconverter.R
import com.nibrascode.mediaconverter.core.Formatters
import com.nibrascode.mediaconverter.domain.MediaKind
import com.nibrascode.mediaconverter.domain.RecentItem
import com.nibrascode.mediaconverter.domain.Tool
import com.nibrascode.mediaconverter.ui.components.ConfirmDialog
import com.nibrascode.mediaconverter.ui.components.EmptyState
import com.nibrascode.mediaconverter.ui.components.FileActions
import com.nibrascode.mediaconverter.ui.components.SectionCard
import com.nibrascode.mediaconverter.ui.components.StatRow
import com.nibrascode.mediaconverter.ui.components.Thumbnail
import com.nibrascode.mediaconverter.ui.components.ToolScaffold
import com.nibrascode.mediaconverter.ui.components.label
import com.nibrascode.mediaconverter.ui.components.title
import com.nibrascode.mediaconverter.ui.theme.LocalToolAccents

@Composable
fun RecentsScreen(onBack: () -> Unit, onOpenTool: (Tool) -> Unit) {
    val vm: RecentsViewModel = viewModel()
    val items by vm.items.collectAsStateWithLifecycle()
    val missing by vm.missing.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var toDelete by remember { mutableStateOf<RecentItem?>(null) }
    var details by remember { mutableStateOf<RecentItem?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    LaunchedEffect(items) { vm.refreshAvailability() }
    LaunchedEffect(message) {
        message?.let { Toast.makeText(context, it, Toast.LENGTH_SHORT).show(); vm.consumeMessage() }
    }

    ToolScaffold(
        title = Tool.RECENT_FILES.title(),
        onBack = onBack,
        actions = {
            if (items.isNotEmpty()) {
                IconButton(onClick = { confirmClear = true }) { Icon(Icons.Outlined.DeleteSweep, stringResource(R.string.recent_clear_all)) }
            }
        },
    ) {
        if (items.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.FolderOpen,
                title = stringResource(R.string.empty_recent_title),
                description = stringResource(R.string.empty_recent_desc),
                tint = LocalToolAccents.current.recent,
            ) { Button(onClick = { onOpenTool(Tool.IMAGE_COMPRESSOR) }) { Text(Tool.IMAGE_COMPRESSOR.title()) } }
            return@ToolScaffold
        }
        items.forEach { item ->
            RecentRow(
                item = item,
                missing = item.id in missing,
                onOpen = { FileActions.open(context, item.uri, item.mimeType) },
                onShare = { FileActions.share(context, listOf(item.uri to item.mimeType)) },
                onDelete = { toDelete = item },
                onDetails = { details = item },
                onRemoveFromList = { vm.removeFromList(item) },
            )
        }
    }

    toDelete?.let { item ->
        ConfirmDialog(
            title = stringResource(R.string.recent_delete_title),
            message = stringResource(R.string.recent_delete_message),
            confirmText = stringResource(R.string.action_delete),
            onConfirm = { vm.delete(item); toDelete = null },
            onDismiss = { toDelete = null },
        )
    }
    if (confirmClear) {
        ConfirmDialog(
            title = stringResource(R.string.recent_clear_all),
            message = stringResource(R.string.recent_clear_all_message),
            confirmText = stringResource(R.string.recent_clear_all),
            onConfirm = { vm.clearList(); confirmClear = false },
            onDismiss = { confirmClear = false },
        )
    }
    details?.let { DetailsDialog(it) { details = null } }
}

@Composable
private fun RecentRow(
    item: RecentItem,
    missing: Boolean,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onDetails: () -> Unit,
    onRemoveFromList: () -> Unit,
) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    SectionCard(Modifier.clickable(enabled = !missing, onClick = onOpen)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (item.kind == MediaKind.PDF || missing) {
                Icon(
                    if (missing) Icons.Outlined.HideSource else Icons.Outlined.PictureAsPdf, null,
                    tint = if (missing) MaterialTheme.colorScheme.error else LocalToolAccents.current.pdf,
                    modifier = Modifier.padding(8.dp),
                )
            } else {
                Thumbnail(item.uri, isVideo = item.kind == MediaKind.VIDEO, size = 56.dp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                Text(
                    listOf(item.kind.label(), Formatters.size(context, item.size), Formatters.dateTime(locale, item.createdAt)).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    if (missing) stringResource(R.string.recent_missing) else item.location,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (missing) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
            if (missing) {
                TextButton(onClick = onRemoveFromList) { Text(stringResource(R.string.recent_remove_from_list)) }
            } else {
                IconButton(onClick = onOpen) { Icon(Icons.AutoMirrored.Outlined.OpenInNew, stringResource(R.string.action_open)) }
                IconButton(onClick = onShare) { Icon(Icons.Outlined.Share, stringResource(R.string.action_share)) }
                IconButton(onClick = onDetails) { Icon(Icons.Outlined.Info, stringResource(R.string.action_details)) }
                IconButton(onClick = onDelete) { Icon(Icons.Outlined.DeleteOutline, stringResource(R.string.action_delete)) }
            }
        }
    }
}

@Composable
private fun DetailsDialog(item: RecentItem, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.action_details)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StatRow(stringResource(R.string.label_file_name), item.name)
                StatRow(stringResource(R.string.label_type), item.mimeType)
                StatRow(stringResource(R.string.label_output_size), Formatters.size(context, item.size))
                if (item.sourceSize > 0) StatRow(stringResource(R.string.label_original_size), Formatters.size(context, item.sourceSize))
                StatRow(stringResource(R.string.label_date), Formatters.dateTime(locale, item.createdAt))
                StatRow(stringResource(R.string.label_location), Formatters.ltr(item.location))
                StatRow(stringResource(R.string.home_tools), item.tool.title())
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
    )
}
