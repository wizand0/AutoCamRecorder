package ru.wizand.autocamrecorder.presentation.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ru.wizand.autocamrecorder.R
import ru.wizand.autocamrecorder.domain.model.FileStatus
import ru.wizand.autocamrecorder.domain.model.RecordingFile
import ru.wizand.autocamrecorder.domain.model.RecordingSession
import ru.wizand.autocamrecorder.domain.model.SessionStatus
import ru.wizand.autocamrecorder.presentation.theme.Dimens
import ru.wizand.autocamrecorder.util.Formatters

/** Small label + value pair used for compact meta lines (icon, text). */
@Composable
fun MetaItem(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun sessionStatusLabel(status: SessionStatus): String = stringResource(
    when (status) {
        SessionStatus.RUNNING -> R.string.session_status_running
        SessionStatus.COMPLETED -> R.string.session_status_completed
        SessionStatus.FAILED -> R.string.session_status_failed
        SessionStatus.INTERRUPTED -> R.string.session_status_interrupted
    },
)

@Composable
fun SessionStatusChip(status: SessionStatus, modifier: Modifier = Modifier) {
    val (tone, icon) = when (status) {
        SessionStatus.RUNNING -> Tone.Recording to AppIcons.Videocam
        SessionStatus.COMPLETED -> Tone.Success to AppIcons.CheckCircle
        SessionStatus.FAILED -> Tone.Error to AppIcons.Error
        SessionStatus.INTERRUPTED -> Tone.Warning to AppIcons.Warning
    }
    StatusChip(sessionStatusLabel(status), tone, modifier, icon)
}

/** Recording session summary: date, start time, total duration, fragment count, size. */
@Composable
fun SessionCard(
    session: RecordingSession,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isEmpty = session.segmentCount == 0
    val durationMs = (session.endTime ?: session.startTime) - session.startTime
    AppCard(modifier = modifier, onClick = onClick) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IconBadge(AppIcons.VideoLibrary, if (isEmpty) Tone.Neutral else Tone.Primary, size = 44.dp)
            Column(Modifier.weight(1f)) {
                Text(
                    Formatters.date(session.startTime),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    stringResource(R.string.session_started_at, Formatters.time(session.startTime)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            SessionStatusChip(session.status)
        }
        if (isEmpty) {
            Text(
                stringResource(R.string.session_no_files),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp),
            )
        } else {
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (session.endTime != null) MetaItem(AppIcons.Clock, Formatters.duration(durationMs))
                MetaItem(AppIcons.VideoLibrary, pluralStringResource(R.plurals.session_fragments_count, session.segmentCount, session.segmentCount))
                MetaItem(AppIcons.Storage, Formatters.bytes(session.totalBytes))
            }
        }
    }
}

/** Video fragment card. Primary actions are icons; secondary ones live in an overflow menu. */
@Composable
fun VideoCard(
    file: RecordingFile,
    loadThumbnail: suspend (String) -> Bitmap?,
    onPlay: () -> Unit,
    onShare: () -> Unit,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var thumbnail by remember(file.uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(file.uri) { thumbnail = loadThumbnail(file.uri) }
    var menuOpen by remember { mutableStateOf(false) }
    val playable = file.status == FileStatus.OK

    AppCard(modifier = modifier, contentPadding = 12.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .width(112.dp)
                    .aspectRatio(16f / 9f)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
            ) {
                val bmp = thumbnail
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize(),
                    )
                } else {
                    Icon(AppIcons.Videocam, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Surface(
                    modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
                    shape = MaterialTheme.shapes.extraSmall,
                    color = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.65f),
                    contentColor = androidx.compose.ui.graphics.Color.White,
                ) {
                    Text(
                        Formatters.duration(file.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                        maxLines = 1,
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    file.fileName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (file.createdAt > 0) {
                    Text(
                        Formatters.dateTime(file.createdAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    buildString {
                        append(Formatters.bytes(file.fileSize))
                        if (file.width > 0) append(" · ${file.width}×${file.height}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusChipForFile(file.status, file.segmentIndex)
            Box(Modifier.weight(1f))
            if (playable) {
                IconActionButton(AppIcons.Play, stringResource(R.string.action_play), onPlay, tint = MaterialTheme.colorScheme.primary)
            }
            IconActionButton(AppIcons.Share, stringResource(R.string.action_share), onShare)
            IconActionButton(AppIcons.Edit, stringResource(R.string.action_rename), onRename)
            Box {
                IconActionButton(AppIcons.MoreVert, stringResource(R.string.action_more), { menuOpen = true })
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_open)) },
                        leadingIcon = { Icon(AppIcons.OpenInNew, null) },
                        onClick = { menuOpen = false; onOpen() },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(AppIcons.Delete, null, tint = MaterialTheme.colorScheme.error) },
                        onClick = { menuOpen = false; onDelete() },
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusChipForFile(status: FileStatus, index: Int) {
    val label = stringResource(R.string.fragment_number, index)
    when (status) {
        FileStatus.OK -> StatusChip(label, Tone.Neutral)
        FileStatus.WRITING -> StatusChip(stringResource(R.string.file_status_writing), Tone.Recording, icon = AppIcons.Videocam)
        FileStatus.FAILED -> StatusChip(stringResource(R.string.file_status_failed), Tone.Error, icon = AppIcons.Error)
        FileStatus.MISSING -> StatusChip(stringResource(R.string.file_status_missing), Tone.Warning, icon = AppIcons.Warning)
    }
}

enum class PermissionState { Granted, Required, NotRequired, SystemSetting }

/** One row of the readiness diagnostics. Status is conveyed by icon + text, not colour alone. */
@Composable
fun PermissionStatusRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    state: PermissionState,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val (tone, chipIcon, chipText) = when (state) {
        PermissionState.Granted -> Triple(Tone.Success, AppIcons.CheckCircle, stringResource(R.string.perm_status_granted))
        PermissionState.Required -> Triple(Tone.Error, AppIcons.Error, stringResource(R.string.perm_status_required))
        PermissionState.NotRequired -> Triple(Tone.Neutral, AppIcons.Info, stringResource(R.string.perm_status_not_required))
        PermissionState.SystemSetting -> Triple(Tone.Warning, AppIcons.Warning, stringResource(R.string.perm_status_system))
    }
    val problem = state == PermissionState.Required || state == PermissionState.SystemSetting
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.CardPadding, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            IconBadge(icon, if (problem) tone else Tone.Neutral, size = 40.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 54.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatusChip(chipText, tone, icon = chipIcon)
            Box(Modifier.weight(1f))
            if (onAction != null && problem) {
                OutlinedButton(
                    onClick = onAction,
                    modifier = Modifier.widthIn(min = Dimens.MinTouch),
                ) { Text(actionLabel ?: stringResource(R.string.perm_request), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
    }
}
