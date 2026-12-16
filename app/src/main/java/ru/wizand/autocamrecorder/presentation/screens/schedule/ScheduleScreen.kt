package ru.wizand.autocamrecorder.presentation.screens.schedule

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.Calendar
import ru.wizand.autocamrecorder.R
import ru.wizand.autocamrecorder.domain.model.DaysOfWeek
import ru.wizand.autocamrecorder.domain.model.RecordingSchedule
import ru.wizand.autocamrecorder.domain.model.ScheduleType
import ru.wizand.autocamrecorder.presentation.components.AppCard
import ru.wizand.autocamrecorder.presentation.components.AppIcons
import ru.wizand.autocamrecorder.presentation.components.AppScreen
import ru.wizand.autocamrecorder.presentation.components.ConfirmDialog
import ru.wizand.autocamrecorder.presentation.components.ContentContainer
import ru.wizand.autocamrecorder.presentation.components.EmptyState
import ru.wizand.autocamrecorder.presentation.components.IconActionButton
import ru.wizand.autocamrecorder.presentation.components.IconBadge
import ru.wizand.autocamrecorder.presentation.components.MetaItem
import ru.wizand.autocamrecorder.presentation.components.StatusChip
import ru.wizand.autocamrecorder.presentation.components.Tone
import ru.wizand.autocamrecorder.presentation.components.WidthClass
import ru.wizand.autocamrecorder.presentation.components.rememberWidthClass
import ru.wizand.autocamrecorder.presentation.theme.Dimens
import ru.wizand.autocamrecorder.util.Formatters

@Composable
fun ScheduleScreen(
    onAdd: () -> Unit,
    onEdit: (String) -> Unit,
    viewModel: ScheduleListViewModel = hiltViewModel(),
) {
    val schedules by viewModel.schedules.collectAsStateWithLifecycle()
    var deleteTarget by remember { mutableStateOf<RecordingSchedule?>(null) }
    val columns = if (rememberWidthClass() == WidthClass.Compact) 1 else 2

    AppScreen(
        title = stringResource(R.string.schedule_title),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAdd,
                icon = { Icon(AppIcons.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.action_add_schedule), maxLines = 1) },
            )
        },
    ) { padding ->
        ContentContainer(Modifier.padding(padding)) {
            if (schedules.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyState(
                        icon = AppIcons.Calendar,
                        title = stringResource(R.string.schedule_empty_title),
                        subtitle = stringResource(R.string.schedule_empty_subtitle),
                    )
                }
            } else {
                // Extra bottom padding keeps the last card clear of the floating button.
                val contentPadding = PaddingValues(
                    start = Dimens.ScreenPadding,
                    end = Dimens.ScreenPadding,
                    top = Dimens.ScreenPadding,
                    bottom = 96.dp,
                )
                val gap = Arrangement.spacedBy(Dimens.ItemGap)
                val card: @Composable (RecordingSchedule) -> Unit = { schedule ->
                    ScheduleCard(
                        schedule = schedule,
                        onClick = { onEdit(schedule.id) },
                        onToggle = { viewModel.setEnabled(schedule.id, it) },
                        onDelete = { deleteTarget = schedule },
                    )
                }
                if (columns == 1) {
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding, verticalArrangement = gap) {
                        items(schedules, key = { it.id }) { card(it) }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = contentPadding,
                        verticalArrangement = gap,
                        horizontalArrangement = gap,
                    ) {
                        items(schedules, key = { it.id }) { card(it) }
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        ConfirmDialog(
            title = stringResource(R.string.schedule_delete_title),
            text = stringResource(R.string.schedule_delete_confirm),
            confirmLabel = stringResource(R.string.schedule_delete),
            dismissLabel = stringResource(R.string.cancel),
            destructive = true,
            icon = AppIcons.Delete,
            onConfirm = { viewModel.delete(target.id); deleteTarget = null },
            onDismiss = { deleteTarget = null },
        )
    }
}

@Composable
private fun ScheduleCard(
    schedule: RecordingSchedule,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    val enabled = schedule.enabled
    val name = schedule.name.ifBlank { stringResource(R.string.schedule_title) }
    AppCard(
        onClick = onClick,
        containerColor = if (enabled) {
            MaterialTheme.colorScheme.surfaceContainerLowest
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IconBadge(AppIcons.Alarm, if (enabled) Tone.Primary else Tone.Neutral)
            Column(Modifier.weight(1f)) {
                Text(
                    name,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                StatusChip(
                    text = stringResource(if (enabled) R.string.schedule_status_on else R.string.schedule_status_off),
                    tone = if (enabled) Tone.Success else Tone.Neutral,
                    icon = if (enabled) AppIcons.CheckCircle else null,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            val toggleLabel = stringResource(R.string.schedule_toggle_description, name)
            Switch(
                checked = enabled,
                onCheckedChange = onToggle,
                modifier = Modifier.semantics { contentDescription = toggleLabel },
            )
        }

        Text(
            text = scheduleTimeText(schedule),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(top = 12.dp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = repeatText(schedule),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Row(
            modifier = Modifier.padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MetaItem(
                AppIcons.Clock,
                if (enabled) {
                    schedule.nextRunAt?.let { stringResource(R.string.schedule_next_run, Formatters.dateTimeShort(it)) }
                        ?: stringResource(R.string.schedule_no_next)
                } else {
                    stringResource(R.string.schedule_no_next)
                },
                modifier = Modifier.weight(1f),
            )
            IconActionButton(AppIcons.Delete, stringResource(R.string.schedule_delete), onDelete)
        }
    }
}

internal fun formatMinute(minuteOfDay: Int): String {
    val m = ((minuteOfDay % 1440) + 1440) % 1440
    return String.format(java.util.Locale.US, "%02d:%02d", m / 60, m % 60)
}

/** "08:00 – 09:00", "08:00 – until stopped" or the date range for one-off schedules. */
@Composable
internal fun scheduleTimeText(s: RecordingSchedule): String {
    val startMinute = if (s.type == ScheduleType.ONCE && s.startAt != null) {
        val c = Calendar.getInstance().apply { timeInMillis = s.startAt }
        c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
    } else {
        s.startMinuteOfDay
    }
    val end = if (s.isUnlimitedDuration) {
        stringResource(R.string.schedule_end_unlimited)
    } else {
        formatMinute(startMinute + s.durationMinutes)
    }
    return "${formatMinute(startMinute)} – $end"
}

@Composable
internal fun repeatText(s: RecordingSchedule): String = when (s.type) {
    ScheduleType.ONCE -> stringResource(
        R.string.schedule_summary_once,
        s.startAt?.let { Formatters.date(it) } ?: stringResource(R.string.schedule_no_next),
    )
    ScheduleType.DAILY -> stringResource(R.string.schedule_every_day)
    ScheduleType.WEEKDAYS -> {
        val names = listOf(
            DaysOfWeek.MONDAY to R.string.day_mon,
            DaysOfWeek.TUESDAY to R.string.day_tue,
            DaysOfWeek.WEDNESDAY to R.string.day_wed,
            DaysOfWeek.THURSDAY to R.string.day_thu,
            DaysOfWeek.FRIDAY to R.string.day_fri,
            DaysOfWeek.SATURDAY to R.string.day_sat,
            DaysOfWeek.SUNDAY to R.string.day_sun,
        )
        val labels = names.map { it.first to stringResource(it.second) }
        if (s.daysMask == DaysOfWeek.ALL) {
            stringResource(R.string.schedule_every_day)
        } else {
            labels.filter { s.daysMask and it.first != 0 }.joinToString(", ") { it.second }
                .ifEmpty { stringResource(R.string.schedule_days_hint) }
        }
    }
}
