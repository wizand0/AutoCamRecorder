package ru.wizand.autocamrecorder.presentation.screens.schedule

import android.app.DatePickerDialog
import android.app.TimePickerDialog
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import java.util.Calendar
import ru.wizand.autocamrecorder.R
import ru.wizand.autocamrecorder.domain.model.CameraLens
import ru.wizand.autocamrecorder.domain.model.DaysOfWeek
import ru.wizand.autocamrecorder.domain.model.ScheduleType
import ru.wizand.autocamrecorder.domain.model.VideoQuality
import ru.wizand.autocamrecorder.presentation.components.SectionCard
import ru.wizand.autocamrecorder.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleEditScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: ScheduleEditViewModel = hiltViewModel(),
) {
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(if (viewModel.isNew) R.string.schedule_new_title else R.string.schedule_edit_title))
                },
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
            OutlinedTextField(
                value = draft.name,
                onValueChange = { name -> viewModel.update { it.copy(name = name) } },
                label = { Text(stringResource(R.string.schedule_name_label)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            SectionCard(title = stringResource(R.string.schedule_type_label)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TypeChip(R.string.schedule_type_once, ScheduleType.ONCE, draft.type) { t -> viewModel.update { it.copy(type = t) } }
                    TypeChip(R.string.schedule_type_daily, ScheduleType.DAILY, draft.type) { t -> viewModel.update { it.copy(type = t) } }
                    TypeChip(R.string.schedule_type_weekdays, ScheduleType.WEEKDAYS, draft.type) { t -> viewModel.update { it.copy(type = t) } }
                }

                if (draft.type == ScheduleType.ONCE) {
                    val startAt = draft.startAt ?: (System.currentTimeMillis() + 3_600_000)
                    OutlinedButton(onClick = {
                        pickDateTime(context, startAt) { millis -> viewModel.update { it.copy(startAt = millis) } }
                    }) {
                        Text(stringResource(R.string.schedule_date_label) + ": " + Formatters.dateTime(startAt))
                    }
                } else {
                    OutlinedButton(onClick = {
                        pickTime(context, draft.startMinuteOfDay) { minute -> viewModel.update { it.copy(startMinuteOfDay = minute) } }
                    }) {
                        Text(stringResource(R.string.schedule_time_label) + ": " + formatMinute(draft.startMinuteOfDay))
                    }
                }

                if (draft.type == ScheduleType.WEEKDAYS) {
                    Text(stringResource(R.string.schedule_days_label), style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        DayChip(R.string.day_mon, DaysOfWeek.MONDAY, draft.daysMask) { m -> viewModel.update { it.copy(daysMask = m) } }
                        DayChip(R.string.day_tue, DaysOfWeek.TUESDAY, draft.daysMask) { m -> viewModel.update { it.copy(daysMask = m) } }
                        DayChip(R.string.day_wed, DaysOfWeek.WEDNESDAY, draft.daysMask) { m -> viewModel.update { it.copy(daysMask = m) } }
                        DayChip(R.string.day_thu, DaysOfWeek.THURSDAY, draft.daysMask) { m -> viewModel.update { it.copy(daysMask = m) } }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        DayChip(R.string.day_fri, DaysOfWeek.FRIDAY, draft.daysMask) { m -> viewModel.update { it.copy(daysMask = m) } }
                        DayChip(R.string.day_sat, DaysOfWeek.SATURDAY, draft.daysMask) { m -> viewModel.update { it.copy(daysMask = m) } }
                        DayChip(R.string.day_sun, DaysOfWeek.SUNDAY, draft.daysMask) { m -> viewModel.update { it.copy(daysMask = m) } }
                    }
                }
            }

            SectionCard(title = stringResource(R.string.section_recording)) {
                Text(stringResource(R.string.schedule_duration_label), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IntChip(R.string.duration_10, 10, draft.durationMinutes) { v -> viewModel.update { it.copy(durationMinutes = v) } }
                    IntChip(R.string.duration_60, 60, draft.durationMinutes) { v -> viewModel.update { it.copy(durationMinutes = v) } }
                    IntChip(R.string.duration_unlimited, 0, draft.durationMinutes) { v -> viewModel.update { it.copy(durationMinutes = v) } }
                }
                Text(stringResource(R.string.quality_label), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QualityChip(R.string.quality_720, VideoQuality.HD_720, draft.quality) { v -> viewModel.update { it.copy(quality = v) } }
                    QualityChip(R.string.quality_1080, VideoQuality.FHD_1080, draft.quality) { v -> viewModel.update { it.copy(quality = v) } }
                }
                Text(stringResource(R.string.camera_label), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LensChip(R.string.camera_back, CameraLens.BACK, draft.lens) { v -> viewModel.update { it.copy(lens = v) } }
                    LensChip(R.string.camera_front, CameraLens.FRONT, draft.lens) { v -> viewModel.update { it.copy(lens = v) } }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.audio_label))
                    Switch(checked = draft.audioEnabled, onCheckedChange = { a -> viewModel.update { it.copy(audioEnabled = a) } })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.schedule_enabled_label))
                    Switch(checked = draft.enabled, onCheckedChange = { e -> viewModel.update { it.copy(enabled = e) } })
                }
            }

            Button(onClick = { viewModel.save(onSaved) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.schedule_save))
            }
        }
    }
}

private fun formatMinute(minuteOfDay: Int): String =
    String.format(java.util.Locale.US, "%02d:%02d", minuteOfDay / 60, minuteOfDay % 60)

private fun pickTime(context: android.content.Context, minuteOfDay: Int, onPicked: (Int) -> Unit) {
    TimePickerDialog(
        context,
        { _, hour, minute -> onPicked(hour * 60 + minute) },
        minuteOfDay / 60,
        minuteOfDay % 60,
        true,
    ).show()
}

private fun pickDateTime(context: android.content.Context, startAt: Long, onPicked: (Long) -> Unit) {
    val cal = Calendar.getInstance().apply { timeInMillis = startAt }
    DatePickerDialog(
        context,
        { _, year, month, day ->
            TimePickerDialog(
                context,
                { _, hour, minute ->
                    val result = Calendar.getInstance().apply {
                        set(year, month, day, hour, minute, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    onPicked(result.timeInMillis)
                },
                cal.get(Calendar.HOUR_OF_DAY),
                cal.get(Calendar.MINUTE),
                true,
            ).show()
        },
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH),
        cal.get(Calendar.DAY_OF_MONTH),
    ).show()
}

@Composable
private fun TypeChip(labelRes: Int, value: ScheduleType, selected: ScheduleType, onSelect: (ScheduleType) -> Unit) {
    FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(stringResource(labelRes)) })
}

@Composable
private fun DayChip(labelRes: Int, bit: Int, mask: Int, onToggle: (Int) -> Unit) {
    val selected = mask and bit != 0
    FilterChip(selected = selected, onClick = { onToggle(if (selected) mask and bit.inv() else mask or bit) }, label = { Text(stringResource(labelRes)) })
}

@Composable
private fun IntChip(labelRes: Int, value: Int, selected: Int, onSelect: (Int) -> Unit) {
    FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(stringResource(labelRes)) })
}

@Composable
private fun QualityChip(labelRes: Int, value: VideoQuality, selected: VideoQuality, onSelect: (VideoQuality) -> Unit) {
    FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(stringResource(labelRes)) })
}

@Composable
private fun LensChip(labelRes: Int, value: CameraLens, selected: CameraLens, onSelect: (CameraLens) -> Unit) {
    FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(stringResource(labelRes)) })
}
