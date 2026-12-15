package ru.wizand.autocamrecorder.presentation.screens.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.wizand.autocamrecorder.R
import ru.wizand.autocamrecorder.domain.model.CameraLens
import ru.wizand.autocamrecorder.domain.model.ThemeMode
import ru.wizand.autocamrecorder.domain.model.VideoQuality
import ru.wizand.autocamrecorder.presentation.components.SectionCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenErrorLog: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Text(stringResource(R.string.back)) } },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SectionCard(title = stringResource(R.string.section_video)) {
                Text(stringResource(R.string.quality_label), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QualityChip(R.string.quality_480, VideoQuality.SD_480, settings.quality, viewModel::setQuality)
                    QualityChip(R.string.quality_720, VideoQuality.HD_720, settings.quality, viewModel::setQuality)
                    QualityChip(R.string.quality_1080, VideoQuality.FHD_1080, settings.quality, viewModel::setQuality)
                }
                Text(stringResource(R.string.camera_label), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LensChip(R.string.camera_back, CameraLens.BACK, settings.lens, viewModel::setLens)
                    LensChip(R.string.camera_front, CameraLens.FRONT, settings.lens, viewModel::setLens)
                }
                ToggleRow(
                    label = stringResource(R.string.audio_label),
                    checked = settings.audioEnabled,
                    onCheckedChange = viewModel::setAudio,
                )
            }

            SectionCard(title = stringResource(R.string.section_recording)) {
                Text(stringResource(R.string.duration_label), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DurationChip(R.string.duration_10, 10, settings.maxDurationMinutes, viewModel::setDuration)
                    DurationChip(R.string.duration_20, 20, settings.maxDurationMinutes, viewModel::setDuration)
                    DurationChip(R.string.duration_60, 60, settings.maxDurationMinutes, viewModel::setDuration)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DurationChip(R.string.duration_120, 120, settings.maxDurationMinutes, viewModel::setDuration)
                    DurationChip(R.string.duration_unlimited, 0, settings.maxDurationMinutes, viewModel::setDuration)
                }
                Text(stringResource(R.string.segment_label), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SegmentChip(R.string.segment_5, 5, settings.segmentMinutes, viewModel::setSegment)
                    SegmentChip(R.string.segment_10, 10, settings.segmentMinutes, viewModel::setSegment)
                    SegmentChip(R.string.segment_15, 15, settings.segmentMinutes, viewModel::setSegment)
                }
                Text(
                    text = stringResource(R.string.min_free_space_label, settings.minFreeSpaceMb),
                    style = MaterialTheme.typography.labelLarge,
                )
                Slider(
                    value = settings.minFreeSpaceMb.toFloat(),
                    onValueChange = { viewModel.setMinFreeSpace(it.toInt()) },
                    valueRange = 100f..5000f,
                    steps = 48,
                )
            }

            SectionCard(title = stringResource(R.string.section_screen)) {
                ToggleRow(
                    label = stringResource(R.string.keep_screen_on_label),
                    checked = settings.keepScreenOn,
                    onCheckedChange = viewModel::setKeepScreenOn,
                )
            }

            SectionCard(title = stringResource(R.string.section_storage)) {
                StorageSection(viewModel)
            }

            SectionCard(title = stringResource(R.string.section_theme)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeChip(R.string.theme_system, ThemeMode.SYSTEM, settings.themeMode, viewModel::setTheme)
                    ThemeChip(R.string.theme_light, ThemeMode.LIGHT, settings.themeMode, viewModel::setTheme)
                    ThemeChip(R.string.theme_dark, ThemeMode.DARK, settings.themeMode, viewModel::setTheme)
                }
            }

            OutlinedButton(onClick = onOpenErrorLog, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.error_log_open))
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun QualityChip(labelRes: Int, value: VideoQuality, selected: VideoQuality, onSelect: (VideoQuality) -> Unit) {
    FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(stringResource(labelRes)) })
}

@Composable
private fun LensChip(labelRes: Int, value: CameraLens, selected: CameraLens, onSelect: (CameraLens) -> Unit) {
    FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(stringResource(labelRes)) })
}

@Composable
private fun DurationChip(labelRes: Int, value: Int, selected: Int, onSelect: (Int) -> Unit) {
    FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(stringResource(labelRes)) })
}

@Composable
private fun SegmentChip(labelRes: Int, value: Int, selected: Int, onSelect: (Int) -> Unit) {
    FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(stringResource(labelRes)) })
}

@Composable
private fun ThemeChip(labelRes: Int, value: ThemeMode, selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(stringResource(labelRes)) })
}

@Composable
private fun StorageSection(viewModel: SettingsViewModel) {
    val context = LocalContext.current
    val folderInfo by viewModel.folderInfo.collectAsStateWithLifecycle()

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
            viewModel.onFolderPicked(uri.toString())
        }
    }

    Text(stringResource(R.string.storage_folder_label), style = MaterialTheme.typography.labelLarge)
    Text(
        text = folderInfo.displayName ?: stringResource(R.string.storage_default_folder),
        style = MaterialTheme.typography.bodyMedium,
    )
    if (!folderInfo.isDefault) {
        Text(
            text = stringResource(
                if (folderInfo.hasAccess) R.string.storage_access_ok else R.string.storage_access_lost,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = if (folderInfo.hasAccess) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { picker.launch(null) }) { Text(stringResource(R.string.storage_choose)) }
        OutlinedButton(onClick = { viewModel.refreshFolder() }) { Text(stringResource(R.string.storage_check)) }
    }
    if (!folderInfo.isDefault) {
        OutlinedButton(onClick = { viewModel.resetFolder() }) { Text(stringResource(R.string.storage_reset)) }
    }
}
