package com.nibrascode.mediaconverter.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nibrascode.mediaconverter.R
import com.nibrascode.mediaconverter.core.Formatters
import com.nibrascode.mediaconverter.core.UiText
import com.nibrascode.mediaconverter.domain.RecentItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object FileActions {
    fun open(context: Context, uri: Uri, mime: String) {
        val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, R.string.error_no_app, Toast.LENGTH_SHORT).show()
        } catch (e: SecurityException) {
            Toast.makeText(context, R.string.error_permission, Toast.LENGTH_SHORT).show()
        }
    }

    fun share(context: Context, items: List<Pair<Uri, String>>) {
        if (items.isEmpty()) return
        val intent = if (items.size == 1) {
            Intent(Intent.ACTION_SEND).setType(items[0].second).putExtra(Intent.EXTRA_STREAM, items[0].first)
        } else {
            val mimes = items.map { it.second }.distinct()
            val type = if (mimes.size == 1) mimes[0] else mimes.map { it.substringBefore('/') }.distinct().singleOrNull()?.let { "$it/*" } ?: "*/*"
            Intent(Intent.ACTION_SEND_MULTIPLE).setType(type).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(items.map { it.first }))
        }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try {
            context.startActivity(Intent.createChooser(intent, context.getString(R.string.action_share)))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, R.string.error_no_app, Toast.LENGTH_SHORT).show()
        }
    }

    suspend fun copy(context: Context, from: Uri, to: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(from)?.use { input ->
                context.contentResolver.openOutputStream(to, "w")?.use { out -> input.copyTo(out, 256 * 1024) }
            } != null
        }.getOrDefault(false)
    }
}

/** "Save a copy" with the system file creator (Storage Access Framework). */
@Composable
fun rememberSaveCopy(item: RecentItem?): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<RecentItem?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { dest ->
        val src = pending
        if (dest != null && src != null) {
            scope.launch {
                val ok = FileActions.copy(context, src.uri, dest)
                Toast.makeText(context, if (ok) R.string.result_title else R.string.error_export_failed, Toast.LENGTH_SHORT).show()
            }
        }
        pending = null
    }
    return {
        if (item != null) {
            pending = item
            launcher.launch(item.name)
        }
    }
}

/** Results screen content for a single output, with honest before/after numbers. */
@Composable
fun ResultCard(
    item: RecentItem,
    originalBytes: Long,
    elapsedMs: Long,
    extraRows: List<Pair<String, String>> = emptyList(),
    notes: List<UiText> = emptyList(),
    onStartOver: () -> Unit,
) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val saveCopy = rememberSaveCopy(item)
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Outlined.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            Text(stringResource(R.string.result_title), style = MaterialTheme.typography.titleLarge)
        }
        FileHeader(item.name, item.location)
        SizeComparison(originalBytes, item.size)
        StatRow(stringResource(R.string.label_processing_time), Formatters.elapsed(locale, elapsedMs))
        extraRows.forEach { (k, v) -> StatRow(k, v) }
        StatRow(stringResource(R.string.label_location), Formatters.ltr(item.location))
        notes.forEach { NoteText(it.resolve()) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = { FileActions.open(context, item.uri, item.mimeType) }, modifier = Modifier.weight(1f)) {
                Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, Modifier.size(18.dp)); Text(" " + stringResource(R.string.action_open))
            }
            FilledTonalButton(onClick = { FileActions.share(context, listOf(item.uri to item.mimeType)) }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.Share, null, Modifier.size(18.dp)); Text(" " + stringResource(R.string.action_share))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = saveCopy, modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.SaveAlt, null, Modifier.size(18.dp)); Text(" " + stringResource(R.string.action_save_copy))
            }
            OutlinedButton(onClick = onStartOver, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.action_start_over)) }
        }
    }
}

@Composable
fun SizeComparison(originalBytes: Long, outputBytes: Long) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    StatRow(stringResource(R.string.label_original_size), Formatters.size(context, originalBytes))
    StatRow(stringResource(R.string.label_output_size), Formatters.size(context, outputBytes), emphasize = true)
    if (originalBytes > 0) {
        val f = Formatters.savedFraction(originalBytes, outputBytes)
        val text = if (f >= 0) stringResource(R.string.label_saved, Formatters.absPercent(locale, f))
        else stringResource(R.string.label_larger, Formatters.absPercent(locale, f))
        Text(
            text,
            style = MaterialTheme.typography.titleSmall,
            color = if (f >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
        )
    }
}
