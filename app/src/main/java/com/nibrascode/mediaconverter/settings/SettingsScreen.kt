package com.nibrascode.mediaconverter.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nibrascode.mediaconverter.BuildConfig
import com.nibrascode.mediaconverter.R
import com.nibrascode.mediaconverter.core.Formatters
import com.nibrascode.mediaconverter.domain.ImagePreset
import com.nibrascode.mediaconverter.domain.ThemeMode
import com.nibrascode.mediaconverter.domain.VideoPreset
import com.nibrascode.mediaconverter.localization.LanguageManager
import com.nibrascode.mediaconverter.storage.OutputStorage
import com.nibrascode.mediaconverter.ui.components.NoteText
import com.nibrascode.mediaconverter.ui.components.OptionChips
import com.nibrascode.mediaconverter.ui.components.SectionCard
import com.nibrascode.mediaconverter.ui.components.SectionLabel
import com.nibrascode.mediaconverter.ui.components.ToolScaffold
import com.nibrascode.mediaconverter.ui.components.label

@Composable
fun SettingsScreen(onBack: () -> Unit, onOpenPrivacy: () -> Unit) {
    val vm: SettingsViewModel = viewModel()
    val s by vm.settings.collectAsStateWithLifecycle()
    val temp by vm.tempBytes.collectAsStateWithLifecycle()
    val hevc by vm.hevcSupported.collectAsStateWithLifecycle()
    val cleared by vm.cleared.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    var showLanguages by remember { mutableStateOf(false) }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri -> if (uri != null) vm.setOutputTree(uri) }
    LaunchedEffect(cleared) {
        cleared?.let {
            Toast.makeText(context, resources.getString(R.string.settings_temp_cleared, Formatters.size(context, it)), Toast.LENGTH_SHORT).show()
            vm.consumeCleared()
        }
    }
    val currentTag = remember(showLanguages) { vm.currentLanguage() }
    val currentName = LanguageManager.languages.firstOrNull { it.tag == currentTag }?.nativeName ?: stringResource(R.string.settings_language_system)

    ToolScaffold(title = stringResource(R.string.settings_title), onBack = onBack) {
        SectionCard {
            SettingRow(stringResource(R.string.settings_language), currentName) { showLanguages = true }
        }
        SectionCard {
            SectionLabel(stringResource(R.string.settings_appearance))
            OptionChips(ThemeMode.entries, s.themeMode, { it.label() }, { vm.setTheme(it) })
        }
        SectionCard {
            SectionLabel(stringResource(R.string.settings_defaults))
            Text(stringResource(R.string.settings_default_image_quality), style = MaterialTheme.typography.bodyMedium)
            OptionChips(ImagePreset.entries.filter { it != ImagePreset.CUSTOM }, s.imagePreset, { it.label() }, { vm.setImagePreset(it) })
            Text(stringResource(R.string.settings_default_video_quality), style = MaterialTheme.typography.bodyMedium)
            OptionChips(VideoPreset.entries.filter { it != VideoPreset.CUSTOM }, s.videoPreset, { it.label() }, { vm.setVideoPreset(it) })
        }
        SectionCard {
            SectionLabel(stringResource(R.string.settings_output))
            Text(
                s.outputTreeUri?.let { OutputStorage.treeLabel(it) } ?: stringResource(R.string.settings_output_default),
                style = MaterialTheme.typography.bodyMedium,
            )
            Row {
                OutlinedButton(onClick = { folderPicker.launch(null) }) { Text(stringResource(R.string.settings_output_choose)) }
                if (s.outputTreeUri != null) {
                    TextButton(onClick = { vm.setOutputTree(null) }) { Text(stringResource(R.string.settings_output_reset)) }
                }
            }
        }
        SectionCard {
            SectionLabel(stringResource(R.string.settings_processing))
            SwitchRow(
                title = stringResource(R.string.settings_hevc),
                desc = stringResource(if (hevc) R.string.settings_hevc_desc else R.string.settings_hevc_unsupported),
                checked = s.preferHevc && hevc,
                enabled = hevc,
                onChange = { vm.setHevc(it) },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SwitchRow(stringResource(R.string.settings_keep_screen), null, s.keepScreenOn, true) { vm.setKeepScreenOn(it) }
        }
        SectionCard {
            SectionLabel(stringResource(R.string.settings_storage))
            SettingRow(
                stringResource(R.string.settings_clear_temp),
                stringResource(R.string.settings_clear_temp_desc, Formatters.size(context, temp)),
            ) { vm.clearTemp() }
        }
        SectionCard {
            SectionLabel(stringResource(R.string.settings_about))
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.settings_version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodySmall)
            NoteText(stringResource(R.string.about_text))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingRow(stringResource(R.string.settings_privacy), null, onOpenPrivacy)
        }
    }

    if (showLanguages) {
        AlertDialog(
            onDismissRequest = { showLanguages = false },
            title = { Text(stringResource(R.string.settings_language)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    LanguageOption(stringResource(R.string.settings_language_system), currentTag == null) {
                        showLanguages = false; vm.setLanguage(null)
                    }
                    LanguageManager.languages.forEach { lang ->
                        LanguageOption(lang.nativeName, currentTag == lang.tag) {
                            showLanguages = false; vm.setLanguage(lang.tag)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showLanguages = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun LanguageOption(name: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(name, modifier = Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun SettingRow(title: String, value: String?, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (value != null) Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SwitchRow(title: String, desc: String?, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (desc != null) Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    ToolScaffold(title = stringResource(R.string.settings_privacy), onBack = onBack) {
        SectionCard {
            listOf(R.string.privacy_p1, R.string.privacy_p2, R.string.privacy_p3, R.string.privacy_p4).forEach {
                Text(stringResource(it), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
