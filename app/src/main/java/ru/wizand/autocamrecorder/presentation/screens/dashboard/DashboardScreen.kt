package ru.wizand.autocamrecorder.presentation.screens.dashboard

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.wizand.autocamrecorder.R
import ru.wizand.autocamrecorder.domain.model.RecordingState
import ru.wizand.autocamrecorder.presentation.components.AppCard
import ru.wizand.autocamrecorder.presentation.components.AppIcons
import ru.wizand.autocamrecorder.presentation.components.AppScreen
import ru.wizand.autocamrecorder.presentation.components.ContentContainer
import ru.wizand.autocamrecorder.presentation.components.IconActionButton
import ru.wizand.autocamrecorder.presentation.components.IconBadge
import ru.wizand.autocamrecorder.presentation.components.RecordingButton
import ru.wizand.autocamrecorder.presentation.components.ResponsiveColumns
import ru.wizand.autocamrecorder.presentation.components.StatusChip
import ru.wizand.autocamrecorder.presentation.components.Tone
import ru.wizand.autocamrecorder.presentation.components.WidthClass
import ru.wizand.autocamrecorder.presentation.components.qualityLabel
import ru.wizand.autocamrecorder.presentation.components.cameraLabel
import ru.wizand.autocamrecorder.presentation.components.rememberWidthClass
import ru.wizand.autocamrecorder.presentation.components.toneColors
import ru.wizand.autocamrecorder.presentation.theme.Dimens
import ru.wizand.autocamrecorder.presentation.theme.TimerTextStyle
import ru.wizand.autocamrecorder.presentation.theme.extra
import ru.wizand.autocamrecorder.util.Formatters

@Composable
fun DashboardScreen(
    onOpenSchedule: () -> Unit,
    onOpenRecordings: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenEco: () -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
    extras: DashboardExtrasViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val nextEvent by viewModel.nextEvent.collectAsStateWithLifecycle()
    val lastSession by extras.lastSession.collectAsStateWithLifecycle()

    // Permission state can change in system settings, so re-read it every time we resume.
    var issues by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val audioRequired = uiState.settings.audioEnabled
    DisposableEffect(lifecycleOwner, audioRequired) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) issues = extras.permissionIssues(audioRequired)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val wide = rememberWidthClass() != WidthClass.Compact

    AppScreen(
        title = stringResource(R.string.app_name),
        titleIcon = AppIcons.Videocam,
        actions = {
            if (uiState.isRecording) {
                StatusChip(stringResource(R.string.dash_state_active), Tone.Recording, icon = AppIcons.Videocam)
            }
            IconActionButton(AppIcons.Settings, stringResource(R.string.nav_settings), onOpenSettings)
        },
    ) { padding ->
        ContentContainer(Modifier.padding(padding)) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(Dimens.ScreenPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.SectionGap),
            ) {
                ResponsiveColumns(
                    wide = wide,
                    left = {
                        RecordingHero(
                            uiState = uiState,
                            nextScheduleText = nextEvent?.let { it.name.ifBlank { null } },
                            nextScheduleTime = nextEvent?.nextRunAt?.let { Formatters.dateTimeShort(it) },
                            onStart = viewModel::onStartClick,
                            onStop = viewModel::onStopClick,
                            onOpenPermissions = onOpenPermissions,
                        )
                        StandbyCard(onOpenEco)
                    },
                    right = {
                        InfoCards(
                            uiState = uiState,
                            nextName = nextEvent?.name,
                            nextTime = nextEvent?.nextRunAt?.let { Formatters.dateTimeShort(it) },
                            lastSessionTitle = lastSession?.let { Formatters.dateTimeShort(it.startTime) },
                            issues = issues,
                            onOpenSchedule = onOpenSchedule,
                            onOpenRecordings = onOpenRecordings,
                            onOpenPermissions = onOpenPermissions,
                            onOpenSettings = onOpenSettings,
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun RecordingHero(
    uiState: DashboardUiState,
    nextScheduleText: String?,
    nextScheduleTime: String?,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onOpenPermissions: () -> Unit,
) {
    val state = uiState.recordingState
    val tone = when (state) {
        is RecordingState.Recording -> Tone.Recording
        is RecordingState.Idle -> Tone.Primary
        is RecordingState.WaitingSchedule -> Tone.Primary
        is RecordingState.Error -> Tone.Error
        is RecordingState.NoPermissions -> Tone.Warning
    }
    val (container, onContainer) = toneColors(tone)
    val titleRes = when (state) {
        is RecordingState.Idle -> R.string.status_idle
        is RecordingState.Recording -> R.string.status_recording
        is RecordingState.WaitingSchedule -> R.string.status_waiting
        is RecordingState.Error -> R.string.status_error
        is RecordingState.NoPermissions -> R.string.status_no_permissions
    }
    val subtitle = when (state) {
        is RecordingState.Idle -> stringResource(R.string.dash_ready_subtitle)
        is RecordingState.Recording -> stringResource(R.string.dash_recording_subtitle)
        is RecordingState.WaitingSchedule -> stringResource(R.string.dash_waiting_subtitle)
        is RecordingState.Error -> state.message
        is RecordingState.NoPermissions -> null
    }

    AppCard(containerColor = container, borderColor = onContainer.copy(alpha = 0.25f)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (state is RecordingState.Recording) {
                PulsingDot()
            } else {
                Icon(
                    when (state) {
                        is RecordingState.Error -> AppIcons.Error
                        is RecordingState.NoPermissions -> AppIcons.Warning
                        else -> AppIcons.CheckCircle
                    },
                    null,
                    tint = onContainer,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                stringResource(titleRes),
                style = MaterialTheme.typography.titleLarge,
                color = onContainer,
                modifier = Modifier.weight(1f),
            )
        }
        if (subtitle != null) {
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = onContainer.copy(alpha = 0.85f),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        if (state is RecordingState.Recording) {
            Text(
                Formatters.duration(uiState.elapsedMs),
                style = TimerTextStyle,
                color = onContainer,
                modifier = Modifier.padding(top = 12.dp),
                maxLines = 1,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HeroStat(stringResource(R.string.dash_saved_fragments), "${state.completedSegments}", onContainer)
                HeroStat(stringResource(R.string.dash_recorded_size), Formatters.bytes(state.recordedBytes), onContainer)
                HeroStat(stringResource(R.string.detail_quality), qualityLabel(state.quality), onContainer)
                HeroStat(stringResource(R.string.detail_camera), cameraLabel(state.lens), onContainer)
            }
        } else if (nextScheduleTime != null) {
            Row(
                modifier = Modifier.padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(AppIcons.Alarm, null, tint = onContainer, modifier = Modifier.size(Dimens.SmallIcon))
                Text(
                    buildString {
                        append(stringResource(R.string.dash_next_schedule)).append(": ")
                        append(nextScheduleTime)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = onContainer,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Box(Modifier.padding(top = 16.dp)) {
            RecordingButton(
                isRecording = uiState.isRecording,
                enabled = uiState.canStart || uiState.isRecording,
                onClick = { if (uiState.isRecording) onStop() else onStart() },
                startLabel = stringResource(R.string.start_recording),
                stopLabel = stringResource(R.string.stop_recording),
            )
        }

        if (state is RecordingState.NoPermissions) {
            OutlinedButton(
                onClick = onOpenPermissions,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) {
                Icon(AppIcons.Shield, null, modifier = Modifier.size(Dimens.SmallIcon))
                Text(
                    stringResource(R.string.perm_open_settings),
                    modifier = Modifier.padding(start = 8.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun HeroStat(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = color.copy(alpha = 0.8f), maxLines = 1)
        Text(value, style = MaterialTheme.typography.titleMedium, color = color, maxLines = 1)
    }
}

/** Gentle 1.6s fade; the only animation on the screen. */
@Composable
private fun PulsingDot() {
    val transition = rememberInfiniteTransition(label = "rec-dot")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "rec-dot-alpha",
    )
    Box(
        Modifier
            .size(14.dp)
            .alpha(alpha)
            .clip(CircleShape)
            .background(MaterialTheme.extra.recording),
    )
}

@Composable
private fun StandbyCard(onOpenEco: () -> Unit) {
    AppCard(onClick = onOpenEco) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            IconBadge(AppIcons.Brightness, Tone.Neutral)
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.standby_button), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.standby_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(AppIcons.Play, null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun InfoCards(
    uiState: DashboardUiState,
    nextName: String?,
    nextTime: String?,
    lastSessionTitle: String?,
    issues: Int,
    onOpenSchedule: () -> Unit,
    onOpenRecordings: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    InfoCard(
        icon = AppIcons.Calendar,
        label = stringResource(R.string.dash_next_schedule),
        value = nextTime ?: stringResource(R.string.next_event_none),
        detail = nextName?.takeIf { it.isNotBlank() },
        onClick = onOpenSchedule,
    )
    InfoCard(
        icon = AppIcons.VideoLibrary,
        label = stringResource(R.string.dash_last_recording),
        value = lastSessionTitle ?: stringResource(R.string.dash_no_recordings),
        onClick = onOpenRecordings,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap)) {
        InfoCard(
            icon = AppIcons.Storage,
            label = stringResource(R.string.dash_free_space),
            value = when {
                uiState.freeSpaceBytes < 0 -> "—"
                uiState.freeSpaceApproximate -> "≈ ${Formatters.bytes(uiState.freeSpaceBytes)}"
                else -> Formatters.bytes(uiState.freeSpaceBytes)
            },
            modifier = Modifier.weight(1f),
            compact = true,
        )
        InfoCard(
            icon = AppIcons.Hd,
            label = stringResource(R.string.dash_video_quality),
            value = qualityLabel(uiState.settings.quality),
            detail = cameraLabel(uiState.settings.lens),
            modifier = Modifier.weight(1f),
            onClick = onOpenSettings,
            compact = true,
        )
    }
    InfoCard(
        icon = if (issues == 0) AppIcons.CheckCircle else AppIcons.Warning,
        tone = if (issues == 0) Tone.Success else Tone.Warning,
        label = stringResource(R.string.dash_permissions),
        value = if (issues == 0) {
            stringResource(R.string.dash_permissions_ok)
        } else {
            pluralStringResource(R.plurals.dash_permissions_issues, issues, issues)
        },
        onClick = onOpenPermissions,
    )
}

@Composable
private fun InfoCard(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    tone: Tone = Tone.Primary,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    AppCard(modifier = modifier, onClick = onClick) {
        if (compact) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                IconBadge(icon, tone, size = 36.dp)
                Column {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                    Text(value, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (detail != null) {
                        Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                }
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                IconBadge(icon, tone)
                Column(Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    Text(value, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (detail != null) {
                        Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
