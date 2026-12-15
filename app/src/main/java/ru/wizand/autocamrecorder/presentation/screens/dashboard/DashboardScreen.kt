package ru.wizand.autocamrecorder.presentation.screens.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.wizand.autocamrecorder.R
import ru.wizand.autocamrecorder.domain.model.CameraLens
import ru.wizand.autocamrecorder.domain.model.RecordingState
import ru.wizand.autocamrecorder.domain.model.VideoQuality
import ru.wizand.autocamrecorder.presentation.components.SectionCard
import ru.wizand.autocamrecorder.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onOpenSchedule: () -> Unit,
    onOpenRecordings: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenEco: () -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val nextEvent by viewModel.nextEvent.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            StatusCard(state = uiState.recordingState)

            Button(
                onClick = { if (uiState.isRecording) viewModel.onStopClick() else viewModel.onStartClick() },
                enabled = uiState.canStart || uiState.isRecording,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                colors = if (uiState.isRecording) {
                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                } else {
                    ButtonDefaults.buttonColors()
                },
            ) {
                Text(
                    text = stringResource(
                        if (uiState.isRecording) R.string.stop_recording else R.string.start_recording,
                    ),
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            if (uiState.isRecording) {
                RecordingDetails(uiState)
            }

            if (uiState.recordingState is RecordingState.Error) {
                Text(
                    text = (uiState.recordingState as RecordingState.Error).message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (uiState.recordingState is RecordingState.NoPermissions) {
                OutlinedButton(onClick = onOpenPermissions, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.perm_open_settings))
                }
            }

            SectionCard(title = stringResource(R.string.next_event_title)) {
                if (nextEvent == null) {
                    Text(
                        text = stringResource(R.string.next_event_none),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    val event = nextEvent!!
                    Text(event.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = event.nextRunAt?.let { Formatters.dateTime(it) } ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = stringResource(R.string.schedule_duration_label) + ": " +
                            if (event.isUnlimitedDuration) stringResource(R.string.duration_unlimited)
                            else "${event.durationMinutes} min",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            OutlinedButton(onClick = onOpenEco, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Text(stringResource(R.string.standby_button), modifier = Modifier.padding(start = 8.dp))
            }
            Text(
                text = stringResource(R.string.standby_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onOpenSchedule, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.DateRange, contentDescription = null)
                }
                FilledTonalButton(onClick = onOpenRecordings, modifier = Modifier.weight(1f)) {
                    Icon(Icons.AutoMirrored.Filled.List, contentDescription = null)
                }
                FilledTonalButton(onClick = onOpenSettings, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Settings, contentDescription = null)
                }
                FilledTonalButton(onClick = onOpenPermissions, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Lock, contentDescription = null)
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NavLabel(R.string.nav_schedule, Modifier.weight(1f))
                NavLabel(R.string.nav_recordings, Modifier.weight(1f))
                NavLabel(R.string.nav_settings, Modifier.weight(1f))
                NavLabel(R.string.nav_permissions, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun NavLabel(labelRes: Int, modifier: Modifier) {
    Text(stringResource(labelRes), modifier, style = MaterialTheme.typography.labelSmall)
}

@Composable
private fun RecordingDetails(state: DashboardUiState) {
    SectionCard(title = stringResource(R.string.section_recording)) {
        val recording = state.recordingState as RecordingState.Recording
        DetailRow(R.string.detail_duration, Formatters.duration(state.elapsedMs))
        DetailRow(R.string.detail_segments, "${recording.completedSegments + 1} / #${recording.segmentIndex}")
        DetailRow(R.string.detail_size, Formatters.bytes(recording.recordedBytes))
        DetailRow(R.string.detail_quality, qualityLabel(recording.quality))
        DetailRow(R.string.detail_camera, cameraLabel(recording.lens))
        DetailRow(R.string.detail_free_space, Formatters.bytes(state.freeSpaceBytes))
    }
}

@Composable
private fun DetailRow(labelRes: Int, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(labelRes), style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun qualityLabel(quality: VideoQuality): String = when (quality) {
    VideoQuality.SD_480 -> stringResource(R.string.quality_480)
    VideoQuality.HD_720 -> stringResource(R.string.quality_720)
    VideoQuality.FHD_1080 -> stringResource(R.string.quality_1080)
}

@Composable
private fun cameraLabel(lens: CameraLens): String = when (lens) {
    CameraLens.BACK -> stringResource(R.string.camera_back)
    CameraLens.FRONT -> stringResource(R.string.camera_front)
}

@Composable
private fun StatusCard(state: RecordingState) {
    val (labelRes, color) = when (state) {
        is RecordingState.Idle -> R.string.status_idle to MaterialTheme.colorScheme.primary
        is RecordingState.Recording -> R.string.status_recording to MaterialTheme.colorScheme.error
        is RecordingState.WaitingSchedule -> R.string.status_waiting to MaterialTheme.colorScheme.secondary
        is RecordingState.Error -> R.string.status_error to MaterialTheme.colorScheme.error
        is RecordingState.NoPermissions -> R.string.status_no_permissions to MaterialTheme.colorScheme.error
    }
    SectionCard(title = stringResource(R.string.app_name)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Surface(
                modifier = Modifier.size(12.dp).padding(end = 8.dp),
                color = color,
                shape = MaterialTheme.shapes.small,
            ) { }
            Text(text = stringResource(labelRes), style = MaterialTheme.typography.titleLarge, color = color)
        }
    }
}
