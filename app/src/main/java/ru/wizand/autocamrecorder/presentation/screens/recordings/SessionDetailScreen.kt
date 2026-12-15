package ru.wizand.autocamrecorder.presentation.screens.recordings

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.wizand.autocamrecorder.R
import ru.wizand.autocamrecorder.domain.model.FileStatus
import ru.wizand.autocamrecorder.domain.model.RecordingFile
import ru.wizand.autocamrecorder.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionDetailScreen(
    onBack: () -> Unit,
    onPlaySession: (String) -> Unit,
    onPlayFile: (String, String) -> Unit,
    viewModel: SessionDetailViewModel = hiltViewModel(),
) {
    val session by viewModel.session.collectAsStateWithLifecycle()
    val files by viewModel.files.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var deleteTarget by remember { mutableStateOf<RecordingFile?>(null) }
    var renameTarget by remember { mutableStateOf<RecordingFile?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(session?.let { Formatters.dateTime(it.startTime) } ?: stringResource(R.string.recordings_title))
                },
                navigationIcon = { IconButton(onClick = onBack) { Text(stringResource(R.string.back)) } },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            session?.let { s ->
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(stringResource(R.string.recordings_session_status, s.status.name))
                            Text(
                                stringResource(R.string.recordings_session_segments, s.segmentCount, Formatters.bytes(s.totalBytes)),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            s.errorMessage?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                            if (files.any { it.status == FileStatus.OK }) {
                                Button(onClick = { onPlaySession(s.id) }) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                    Text(stringResource(R.string.play_session), modifier = Modifier.padding(start = 8.dp))
                                }
                            }
                        }
                    }
                }
            }
            items(files, key = { it.id }) { file ->
                FileCard(
                    file = file,
                    loadThumbnail = { viewModel.thumbnail(it) },
                    onPlay = { onPlayFile(file.sessionId, file.id) },
                    onShare = { context.startActivity(android.content.Intent.createChooser(viewModel.shareIntent(file), null)) },
                    onOpen = { runCatching { context.startActivity(viewModel.openIntent(file)) } },
                    onRename = { renameTarget = file },
                    onDelete = { deleteTarget = file },
                )
            }
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.delete_file)) },
            text = { Text(stringResource(R.string.delete_file_confirm, target.fileName)) },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteFile(target) { deleteTarget = null } }) {
                    Text(stringResource(R.string.delete_file))
                }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    renameTarget?.let { target ->
        var newName by remember(target.id) { mutableStateOf(target.fileName.removeSuffix(".mp4")) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(stringResource(R.string.rename_file)) },
            text = {
                OutlinedTextField(value = newName, onValueChange = { newName = it }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = { viewModel.renameFile(target, newName) { renameTarget = null } }) {
                    Text(stringResource(R.string.ok))
                }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun FileCard(
    file: RecordingFile,
    loadThumbnail: suspend (String) -> Bitmap?,
    onPlay: () -> Unit,
    onShare: () -> Unit,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var thumbnail by remember(file.uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(file.uri) { thumbnail = loadThumbnail(file.uri) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                thumbnail?.let {
                    Image(bitmap = it.asImageBitmap(), contentDescription = null, modifier = Modifier.size(72.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(file.fileName, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stringResource(R.string.recordings_file_item, file.segmentIndex, Formatters.duration(file.durationMs), Formatters.bytes(file.fileSize)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (file.width > 0) {
                        Text("${file.width}×${file.height} · ${file.status.name}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (file.status == FileStatus.OK) {
                    TextButton(onClick = onPlay) { Text(stringResource(R.string.action_play)) }
                }
                TextButton(onClick = onShare) { Text(stringResource(R.string.action_share)) }
                TextButton(onClick = onOpen) { Text(stringResource(R.string.action_open)) }
                TextButton(onClick = onRename) { Text(stringResource(R.string.action_rename)) }
                TextButton(onClick = onDelete) { Text(stringResource(R.string.action_delete)) }
            }
        }
    }
}
