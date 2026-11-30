package com.nibrascode.mediaconverter.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PhotoSizeSelectLarge
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material.icons.outlined.Transform
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nibrascode.mediaconverter.R
import com.nibrascode.mediaconverter.core.Formatters
import com.nibrascode.mediaconverter.domain.MediaKind
import com.nibrascode.mediaconverter.domain.Tool
import com.nibrascode.mediaconverter.ui.components.FileActions
import com.nibrascode.mediaconverter.ui.components.Thumbnail
import com.nibrascode.mediaconverter.ui.components.title
import com.nibrascode.mediaconverter.ui.theme.LocalToolAccents

data class ToolSpec(val tool: Tool, val icon: ImageVector, val desc: Int, val accent: Color)

@Composable
fun toolSpecs(): List<ToolSpec> {
    val a = LocalToolAccents.current
    return listOf(
        ToolSpec(Tool.VIDEO_COMPRESSOR, Icons.Outlined.Compress, R.string.tool_video_compressor_desc, a.video),
        ToolSpec(Tool.IMAGE_COMPRESSOR, Icons.Outlined.PhotoSizeSelectLarge, R.string.tool_image_compressor_desc, a.image),
        ToolSpec(Tool.CONVERTER, Icons.Outlined.Transform, R.string.tool_converter_desc, a.convert),
        ToolSpec(Tool.VIDEO_RESIZER, Icons.Outlined.AspectRatio, R.string.tool_resizer_desc, a.resize),
        ToolSpec(Tool.IMAGE_TO_PDF, Icons.Outlined.PictureAsPdf, R.string.tool_pdf_desc, a.pdf),
        ToolSpec(Tool.RECENT_FILES, Icons.Outlined.History, R.string.tool_recent_desc, a.recent),
    )
}

@Composable
fun HomeScreen(onOpenTool: (Tool) -> Unit, onOpenSettings: () -> Unit) {
    val vm: HomeViewModel = viewModel()
    val recent by vm.recent.collectAsStateWithLifecycle()
    val frequent by vm.frequent.collectAsStateWithLifecycle()
    val storage by vm.storage.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val specs = toolSpecs()
    LaunchedEffect(Unit) { vm.refreshStorage() }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(52.dp)
                        .background(Color(0xFF0E1B2C), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, modifier = Modifier.size(52.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge, maxLines = 2)
                    Text(stringResource(R.string.home_badge), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onOpenSettings) { Icon(Icons.Outlined.Settings, contentDescription = stringResource(R.string.settings_title)) }
            }
            Text(stringResource(R.string.app_tagline), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)

            if (frequent.isNotEmpty()) {
                Text(stringResource(R.string.home_quick_access), style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    frequent.forEach { tool ->
                        val spec = specs.first { it.tool == tool }
                        AssistChip(
                            onClick = { onOpenTool(tool) },
                            label = { Text(tool.title(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            leadingIcon = { Icon(spec.icon, null, tint = spec.accent, modifier = Modifier.size(18.dp)) },
                            shape = RoundedCornerShape(12.dp),
                        )
                    }
                }
            }

            Text(stringResource(R.string.home_tools), style = MaterialTheme.typography.titleMedium)
            specs.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { spec -> ToolCard(spec, Modifier.weight(1f)) { onOpenTool(spec.tool) } }
                }
            }

            storage?.let { s ->
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.SdStorage, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Text(stringResource(R.string.home_storage), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Text(
                                stringResource(R.string.home_storage_value, Formatters.size(context, s.freeBytes), Formatters.size(context, s.totalBytes)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        val used = if (s.totalBytes > 0) 1f - s.freeBytes.toFloat() / s.totalBytes else 0f
                        LinearProgressIndicator(progress = { used }, modifier = Modifier.fillMaxWidth().height(8.dp), strokeCap = StrokeCap.Round)
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.home_recent), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (recent.isNotEmpty()) TextButton(onClick = { onOpenTool(Tool.RECENT_FILES) }) { Text(stringResource(R.string.home_see_all)) }
            }
            if (recent.isEmpty()) {
                Text(stringResource(R.string.empty_recent_desc), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                recent.forEach { item ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { FileActions.open(context, item.uri, item.mimeType) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (item.kind == MediaKind.PDF) {
                            Box(Modifier.size(48.dp).background(LocalToolAccents.current.pdf.copy(alpha = 0.15f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.PictureAsPdf, null, tint = LocalToolAccents.current.pdf)
                            }
                        } else {
                            Thumbnail(item.uri, isVideo = item.kind == MediaKind.VIDEO, size = 48.dp)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                Formatters.size(context, item.size) + " · " + Formatters.dateTime(locale, item.createdAt),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ToolCard(spec: ToolSpec, modifier: Modifier, onClick: () -> Unit) {
    Card(
        modifier = modifier.heightIn(min = 156.dp).clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier
                    .size(46.dp)
                    .background(spec.accent.copy(alpha = 0.15f), CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(spec.icon, contentDescription = null, tint = spec.accent) }
            Text(spec.tool.title(), style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(spec.desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
