package ru.wizand.autocamrecorder.presentation.screens.recordings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.wizand.autocamrecorder.R
import ru.wizand.autocamrecorder.domain.model.FileStatus
import ru.wizand.autocamrecorder.domain.model.RecordingFile
import ru.wizand.autocamrecorder.presentation.components.AppCard
import ru.wizand.autocamrecorder.presentation.components.AppIcons
import ru.wizand.autocamrecorder.presentation.components.AppScreen
import ru.wizand.autocamrecorder.presentation.components.ConfirmDialog
import ru.wizand.autocamrecorder.presentation.components.ContentContainer
import ru.wizand.autocamrecorder.presentation.components.EmptyState
import ru.wizand.autocamrecorder.presentation.components.MetaItem
import ru.wizand.autocamrecorder.presentation.components.SessionStatusChip
import ru.wizand.autocamrecorder.presentation.components.VideoCard
import ru.wizand.autocamrecorder.presentation.components.WidthClass
import ru.wizand.autocamrecorder.presentation.components.rememberWidthClass
import ru.wizand.autocamrecorder.presentation.theme.Dimens
import ru.wizand.autocamrecorder.util.Formatters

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
    val snackbarHostState = remember { SnackbarHostState() }
    val deleteFailedText = stringResource(R.string.file_delete_failed)
    val renameFailedText = stringResource(R.string.file_rename_failed)
    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(
                when (message) {
                    FileOperationMessage.DELETE_FAILED -> deleteFailedText
                    FileOperationMessage.RENAME_FAILED -> renameFailedText
                },
            )
        }
    }
    var deleteTarget by remember { mutableStateOf<RecordingFile?>(null) }
    var renameTarget by remember { mutableStateOf<RecordingFile?>(null) }
    var hadSession by remember { mutableStateOf(false) }
    LaunchedEffect(session) {
        if (session != null) {
            hadSession = true
        } else if (hadSession) {
            onBack()
        }
    }
    val columns = if (rememberWidthClass() == WidthClass.Compact) 1 else 2

    val title = session?.let { Formatters.dateTimeShort(it.startTime) } ?: stringResource(R.string.recordings_title)

    val summary: @Composable () -> Unit = {
        session?.let { s ->
            AppCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SessionStatusChip(s.status)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        s.endTime?.let {
                            Stat(stringResource(R.string.session_total_duration), Formatters.duration(it - s.startTime))
                        }
                        Stat(stringResource(R.string.session_fragments_label), "${s.segmentCount}")
                        Stat(stringResource(R.string.session_total_size), Formatters.bytes(s.totalBytes))
                    }
                    s.errorMessage?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (files.any { it.status == FileStatus.OK }) {
                        Button(onClick = { onPlaySession(s.id) }, modifier = Modifier.fillMaxWidth()) {
                            Icon(AppIcons.Play, null, modifier = Modifier.size(Dimens.IconSize))
                            Text(
                                stringResource(R.string.play_session),
                                modifier = Modifier.padding(start = 8.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }

    val fileCard: @Composable (RecordingFile) -> Unit = { file ->
        VideoCard(
            file = file,
            loadThumbnail = { viewModel.thumbnail(it) },
            onPlay = { onPlayFile(file.sessionId, file.id) },
            onShare = { context.startActivity(android.content.Intent.createChooser(viewModel.shareIntent(file), null)) },
            onOpen = { runCatching { context.startActivity(viewModel.openIntent(file)) } },
            onRename = { renameTarget = file },
            onDelete = { deleteTarget = file },
        )
    }

    AppScreen(
        title = title,
        onBack = onBack,
        backDescription = stringResource(R.string.back),
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
            ContentContainer(Modifier.padding(padding)) {
                val gap = Arrangement.spacedBy(Dimens.ItemGap)
                val contentPadding = PaddingValues(Dimens.ScreenPadding)
                if (columns == 1) {
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding, verticalArrangement = gap) {
                        item(key = "summary") { summary() }
                        if (files.isEmpty()) {
                            item(key = "empty") { EmptyFiles() }
                        }
                        items(files, key = { it.id }) { fileCard(it) }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = contentPadding,
                        verticalArrangement = gap,
                        horizontalArrangement = gap,
                    ) {
                        item(key = "summary", span = { GridItemSpan(maxLineSpan) }) { summary() }
                        if (files.isEmpty()) {
                            item(key = "empty", span = { GridItemSpan(maxLineSpan) }) { EmptyFiles() }
                        }
                        items(files, key = { it.id }) { fileCard(it) }
                    }
                }
            }
            SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter))
        }
    }

    deleteTarget?.let { target ->
        ConfirmDialog(
            title = stringResource(R.string.delete_file),
            text = stringResource(R.string.delete_file_confirm, target.fileName),
            confirmLabel = stringResource(R.string.action_delete),
            dismissLabel = stringResource(R.string.cancel),
            destructive = true,
            icon = AppIcons.Delete,
            onConfirm = { viewModel.deleteFile(target) { deleteTarget = null } },
            onDismiss = { deleteTarget = null },
        )
    }

    renameTarget?.let { target ->
        var newName by remember(target.id) { mutableStateOf(target.fileName.removeSuffix(".mp4")) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            icon = { Icon(AppIcons.Edit, null) },
            title = { Text(stringResource(R.string.rename_file)) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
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
private fun EmptyFiles() {
    EmptyState(
        icon = AppIcons.VideoLibrary,
        title = stringResource(R.string.session_files_empty_title),
        subtitle = stringResource(R.string.session_files_empty_subtitle),
    )
}

@Composable
private fun Stat(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleLarge, maxLines = 1)
    }
}
