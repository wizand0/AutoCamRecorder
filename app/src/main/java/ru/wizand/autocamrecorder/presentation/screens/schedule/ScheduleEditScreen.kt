package ru.wizand.autocamrecorder.presentation.screens.schedule

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.Calendar
import ru.wizand.autocamrecorder.R
import ru.wizand.autocamrecorder.domain.model.CameraLens
import ru.wizand.autocamrecorder.domain.model.DaysOfWeek
import ru.wizand.autocamrecorder.domain.model.ScheduleType
import ru.wizand.autocamrecorder.presentation.components.AdaptiveGrid
import ru.wizand.autocamrecorder.presentation.components.AppIcons
import ru.wizand.autocamrecorder.presentation.components.AppScreen
import ru.wizand.autocamrecorder.presentation.components.ContentContainer
import ru.wizand.autocamrecorder.presentation.components.FieldLabel
import ru.wizand.autocamrecorder.presentation.components.Option
import ru.wizand.autocamrecorder.presentation.components.OptionGrid
import ru.wizand.autocamrecorder.presentation.components.ResponsiveColumns
import ru.wizand.autocamrecorder.presentation.components.SectionCard
import ru.wizand.autocamrecorder.presentation.components.SettingDivider
import ru.wizand.autocamrecorder.presentation.components.SettingRow
import ru.wizand.autocamrecorder.presentation.components.SwitchRow
import ru.wizand.autocamrecorder.presentation.components.WidthClass
import ru.wizand.autocamrecorder.presentation.components.cameraLabel
import ru.wizand.autocamrecorder.presentation.components.qualityOptions
import ru.wizand.autocamrecorder.presentation.components.rememberWidthClass
import ru.wizand.autocamrecorder.presentation.screens.settings.SupportedQualitiesViewModel
import ru.wizand.autocamrecorder.presentation.theme.Dimens
import ru.wizand.autocamrecorder.util.Formatters

@Composable
fun ScheduleEditScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: ScheduleEditViewModel = hiltViewModel(),
    qualitiesViewModel: SupportedQualitiesViewModel = hiltViewModel(),
) {
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val supported by qualitiesViewModel.qualities.collectAsStateWithLifecycle()
    val resolutions by qualitiesViewModel.resolutions.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val wide = rememberWidthClass() != WidthClass.Compact

    val weekdaysInvalid = draft.type == ScheduleType.WEEKDAYS && draft.daysMask == 0

    AppScreen(
        title = stringResource(if (viewModel.isNew) R.string.schedule_new_title else R.string.schedule_edit_title),
        onBack = onBack,
        backDescription = stringResource(R.string.back),
    ) { padding ->
        ContentContainer(Modifier.padding(padding)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(Dimens.ScreenPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.SectionGap),
            ) {
                ResponsiveColumns(
                    wide = wide,
                    left = {
                        // --- Basics ---
                        SectionCard(stringResource(R.string.schedule_section_basic), icon = AppIcons.Edit) {
                            OutlinedTextField(
                                value = draft.name,
                                onValueChange = { name -> viewModel.update { it.copy(name = name) } },
                                label = { Text(stringResource(R.string.schedule_name_label)) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                            )
                            SwitchRow(
                                title = stringResource(R.string.schedule_enabled_label),
                                supporting = stringResource(R.string.schedule_enabled_support),
                                checked = draft.enabled,
                                onCheckedChange = { e -> viewModel.update { it.copy(enabled = e) } },
                                onText = stringResource(R.string.state_on),
                                offText = stringResource(R.string.state_off),
                                horizontalPadding = 0.dp,
                            )
                        }

                        // --- Repeat ---
                        SectionCard(stringResource(R.string.schedule_section_repeat), icon = AppIcons.Refresh) {
                            OptionGrid(
                                options = listOf(
                                    Option(ScheduleType.ONCE, stringResource(R.string.schedule_type_once)),
                                    Option(ScheduleType.DAILY, stringResource(R.string.schedule_type_daily)),
                                    Option(ScheduleType.WEEKDAYS, stringResource(R.string.schedule_type_weekdays)),
                                ),
                                selected = draft.type,
                                onSelect = { t -> viewModel.update { it.copy(type = t) } },
                                minCellWidth = 88.dp,
                            )
                            if (draft.type == ScheduleType.WEEKDAYS) {
                                FieldLabel(stringResource(R.string.schedule_days_label))
                                DaysPicker(
                                    mask = draft.daysMask,
                                    onChange = { m -> viewModel.update { it.copy(daysMask = m) } },
                                )
                                if (weekdaysInvalid) {
                                    Text(
                                        stringResource(R.string.schedule_days_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                    },
                    right = {
                        // --- Time ---
                        SectionCard(stringResource(R.string.schedule_section_time), icon = AppIcons.Clock) {
                            if (draft.type == ScheduleType.ONCE) {
                                val startAt = draft.startAt ?: (System.currentTimeMillis() + 3_600_000)
                                SettingRow(
                                    title = stringResource(R.string.schedule_pick_date_time),
                                    supporting = Formatters.dateTimeShort(startAt),
                                    icon = AppIcons.Calendar,
                                    onClick = {
                                        pickDateTime(context, startAt) { millis ->
                                            viewModel.update { it.copy(startAt = millis) }
                                        }
                                    },
                                    horizontalPadding = 0.dp,
                                )
                            } else {
                                SettingRow(
                                    title = stringResource(R.string.schedule_start_time),
                                    supporting = formatMinute(draft.startMinuteOfDay),
                                    icon = AppIcons.Clock,
                                    onClick = {
                                        pickTime(context, draft.startMinuteOfDay) { minute ->
                                            viewModel.update { it.copy(startMinuteOfDay = minute) }
                                        }
                                    },
                                    horizontalPadding = 0.dp,
                                )
                            }
                            FieldLabel(stringResource(R.string.schedule_duration_label))
                            val durationOptions = buildList {
                                add(10 to stringResource(R.string.duration_10))
                                add(30 to stringResource(R.string.duration_30))
                                add(60 to stringResource(R.string.duration_60))
                                add(120 to stringResource(R.string.duration_120))
                                add(0 to stringResource(R.string.duration_unlimited))
                                // A previously saved custom value must stay visible and selected.
                                if (none { it.first == draft.durationMinutes }) {
                                    add(draft.durationMinutes to stringResource(R.string.duration_custom, draft.durationMinutes))
                                }
                            }
                            OptionGrid(
                                options = durationOptions.map { Option(it.first, it.second) },
                                selected = draft.durationMinutes,
                                onSelect = { v -> viewModel.update { it.copy(durationMinutes = v) } },
                                columns = 3,
                                minCellWidth = 88.dp,
                            )
                            Text(
                                text = scheduleTimeText(draft),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }

                        // --- Video ---
                        SectionCard(stringResource(R.string.schedule_section_video), icon = AppIcons.Videocam) {
                            FieldLabel(stringResource(R.string.quality_label))
                            OptionGrid(
                                options = qualityOptions(supported[draft.lens], draft.quality, resolutions[draft.lens]),
                                selected = draft.quality,
                                onSelect = { v -> viewModel.update { it.copy(quality = v) } },
                                columns = 4,
                                minCellWidth = 72.dp,
                            )
                            if (draft.quality == ru.wizand.autocamrecorder.domain.model.VideoQuality.QHD_1440 ||
                                draft.quality == ru.wizand.autocamrecorder.domain.model.VideoQuality.UHD_2160
                            ) {
                                Text(
                                    stringResource(R.string.quality_high_res_warning),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            FieldLabel(stringResource(R.string.camera_label))
                            OptionGrid(
                                options = listOf(
                                    Option(CameraLens.BACK, cameraLabel(CameraLens.BACK), AppIcons.Camera),
                                    Option(CameraLens.FRONT, cameraLabel(CameraLens.FRONT), AppIcons.Smartphone),
                                ),
                                selected = draft.lens,
                                onSelect = { v -> viewModel.update { it.copy(lens = v) } },
                                columns = 2,
                                minCellWidth = 120.dp,
                            )
                            SwitchRow(
                                title = stringResource(R.string.audio_label),
                                supporting = stringResource(R.string.schedule_audio_support),
                                icon = AppIcons.Mic,
                                checked = draft.audioEnabled,
                                onCheckedChange = { a -> viewModel.update { it.copy(audioEnabled = a) } },
                                onText = stringResource(R.string.state_on),
                                offText = stringResource(R.string.state_off),
                                horizontalPadding = 0.dp,
                            )
                        }
                    },
                )

                Button(
                    onClick = { viewModel.save(onSaved) },
                    enabled = !weekdaysInvalid,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    Icon(AppIcons.Check, null, modifier = Modifier.size(Dimens.IconSize))
                    Text(stringResource(R.string.schedule_save), modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

@Composable
private fun DaysPicker(mask: Int, onChange: (Int) -> Unit) {
    val days = listOf(
        DaysOfWeek.MONDAY to R.string.day_mon,
        DaysOfWeek.TUESDAY to R.string.day_tue,
        DaysOfWeek.WEDNESDAY to R.string.day_wed,
        DaysOfWeek.THURSDAY to R.string.day_thu,
        DaysOfWeek.FRIDAY to R.string.day_fri,
        DaysOfWeek.SATURDAY to R.string.day_sat,
        DaysOfWeek.SUNDAY to R.string.day_sun,
    )
    AdaptiveGrid(count = days.size, columns = 7, minCellWidth = 40.dp, gap = 6.dp) { index ->
        val (bit, labelRes) = days[index]
        val selected = mask and bit != 0
        DayCell(
            label = stringResource(labelRes),
            selected = selected,
            onToggle = { onChange(if (selected) mask and bit.inv() else mask or bit) },
        )
    }
}

/** Selected day = solid accent fill + 2dp border + check mark; unselected = outlined. */
@Composable
private fun DayCell(label: String, selected: Boolean, onToggle: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = selected, role = Role.Checkbox, onValueChange = { onToggle() }),
        shape = MaterialTheme.shapes.medium,
        color = if (selected) scheme.primary else scheme.surfaceContainerLowest,
        contentColor = if (selected) scheme.onPrimary else scheme.onSurface,
        border = if (selected) BorderStroke(Dimens.BorderSelected, scheme.onPrimaryContainer.copy(alpha = 0.6f))
        else BorderStroke(Dimens.BorderThin, scheme.outline),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (selected) {
                Icon(AppIcons.Check, null, modifier = Modifier.size(14.dp))
            } else {
                androidx.compose.foundation.layout.Spacer(Modifier.size(14.dp))
            }
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Clip,
            )
        }
    }
}

private fun Modifier.fillMaxWidth(): Modifier = this.then(Modifier.fillMaxWidth())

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
