package ru.wizand.autocamrecorder.presentation.screens.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.wizand.autocamrecorder.BuildConfig
import ru.wizand.autocamrecorder.R
import ru.wizand.autocamrecorder.domain.model.CameraLens
import ru.wizand.autocamrecorder.domain.model.ThemeMode
import ru.wizand.autocamrecorder.domain.model.VideoQuality
import ru.wizand.autocamrecorder.presentation.components.AppIcons
import ru.wizand.autocamrecorder.presentation.components.AppScreen
import ru.wizand.autocamrecorder.presentation.components.ContentContainer
import ru.wizand.autocamrecorder.presentation.components.FieldLabel
import ru.wizand.autocamrecorder.presentation.components.Option
import ru.wizand.autocamrecorder.presentation.components.OptionGrid
import ru.wizand.autocamrecorder.presentation.components.ResponsiveColumns
import ru.wizand.autocamrecorder.presentation.components.SettingDivider
import ru.wizand.autocamrecorder.presentation.components.SettingRow
import ru.wizand.autocamrecorder.presentation.components.SettingSection
import ru.wizand.autocamrecorder.presentation.components.SwitchRow
import ru.wizand.autocamrecorder.presentation.components.WidthClass
import ru.wizand.autocamrecorder.presentation.components.cameraLabel
import ru.wizand.autocamrecorder.presentation.components.qualityOptions
import ru.wizand.autocamrecorder.presentation.components.rememberWidthClass
import ru.wizand.autocamrecorder.presentation.theme.Dimens

@Composable
fun SettingsScreen(
    onOpenErrorLog: () -> Unit,
    onOpenPermissions: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
    qualitiesViewModel: SupportedQualitiesViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val supported by qualitiesViewModel.qualities.collectAsStateWithLifecycle()
    val resolutions by qualitiesViewModel.resolutions.collectAsStateWithLifecycle()
    val wide = rememberWidthClass() != WidthClass.Compact
    val on = stringResource(R.string.state_on)
    val off = stringResource(R.string.state_off)

    AppScreen(title = stringResource(R.string.settings_title)) { padding ->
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
                        // 1. Video recording
                        SettingSection(stringResource(R.string.section_video), icon = AppIcons.Videocam) {
                            Column(
                                Modifier.padding(Dimens.CardPadding),
                                verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                            ) {
                                FieldLabel(stringResource(R.string.quality_label))
                                OptionGrid(
                                    options = qualityOptions(supported[settings.lens], settings.quality, resolutions[settings.lens]),
                                    selected = settings.quality,
                                    onSelect = viewModel::setQuality,
                                    columns = 4,
                                    minCellWidth = 72.dp,
                                )
                                Text(
                                    stringResource(R.string.quality_only_supported_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (settings.quality == VideoQuality.QHD_1440 || settings.quality == VideoQuality.UHD_2160) {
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
                                    selected = settings.lens,
                                    onSelect = viewModel::setLens,
                                    columns = 2,
                                    minCellWidth = 120.dp,
                                )
                            }
                            SettingDivider()
                            SwitchRow(
                                title = stringResource(R.string.audio_label),
                                supporting = stringResource(R.string.settings_audio_support),
                                icon = AppIcons.Mic,
                                checked = settings.audioEnabled,
                                onCheckedChange = viewModel::setAudio,
                                onText = on,
                                offText = off,
                            )
                            SettingDivider()
                            Column(
                                Modifier.padding(Dimens.CardPadding),
                                verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                            ) {
                                FieldLabel(stringResource(R.string.settings_duration_title))
                                OptionGrid(
                                    options = listOf(
                                        Option(10, stringResource(R.string.duration_10)),
                                        Option(20, stringResource(R.string.duration_20)),
                                        Option(60, stringResource(R.string.duration_60)),
                                        Option(120, stringResource(R.string.duration_120)),
                                        Option(0, stringResource(R.string.duration_unlimited)),
                                    ),
                                    selected = settings.maxDurationMinutes,
                                    onSelect = viewModel::setDuration,
                                    columns = 3,
                                    minCellWidth = 88.dp,
                                )
                                FieldLabel(stringResource(R.string.settings_segment_title))
                                OptionGrid(
                                    options = listOf(
                                        Option(5, stringResource(R.string.segment_5)),
                                        Option(10, stringResource(R.string.segment_10)),
                                        Option(15, stringResource(R.string.segment_15)),
                                    ),
                                    selected = settings.segmentMinutes,
                                    onSelect = viewModel::setSegment,
                                    columns = 3,
                                    minCellWidth = 88.dp,
                                )
                                Text(
                                    stringResource(R.string.settings_segment_support),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        // 3. Power saving
                        SettingSection(stringResource(R.string.section_power), icon = AppIcons.Battery) {
                            SettingRow(
                                title = stringResource(R.string.settings_battery_title),
                                supporting = stringResource(R.string.settings_battery_support),
                                icon = AppIcons.Battery,
                                onClick = onOpenPermissions,
                                trailing = { Icon(AppIcons.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                            )
                        }
                    },
                    right = {
                        // 2. Storage
                        SettingSection(stringResource(R.string.section_storage), icon = AppIcons.Folder) {
                            Column(
                                Modifier.padding(Dimens.CardPadding),
                                verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                            ) {
                                StorageSection(viewModel)
                                FieldLabel(stringResource(R.string.min_free_space_label, settings.minFreeSpaceMb))
                                Slider(
                                    value = settings.minFreeSpaceMb.toFloat(),
                                    onValueChange = { viewModel.setMinFreeSpace(it.toInt()) },
                                    valueRange = 100f..5000f,
                                    steps = 48,
                                    modifier = Modifier.semantics {
                                        stateDescription = "${settings.minFreeSpaceMb} MB"
                                    },
                                )
                                Text(
                                    stringResource(R.string.settings_min_space_support),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        // 4. Screen
                        SettingSection(stringResource(R.string.section_appearance), icon = AppIcons.Smartphone) {
                            SwitchRow(
                                title = stringResource(R.string.keep_screen_on_label),
                                supporting = stringResource(R.string.settings_keep_screen_support),
                                icon = AppIcons.Brightness,
                                checked = settings.keepScreenOn,
                                onCheckedChange = viewModel::setKeepScreenOn,
                                onText = on,
                                offText = off,
                            )
                            SettingDivider()
                            Column(
                                Modifier.padding(Dimens.CardPadding),
                                verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                            ) {
                                FieldLabel(stringResource(R.string.settings_theme_title))
                                OptionGrid(
                                    options = listOf(
                                        Option(ThemeMode.SYSTEM, stringResource(R.string.theme_system)),
                                        Option(ThemeMode.LIGHT, stringResource(R.string.theme_light)),
                                        Option(ThemeMode.DARK, stringResource(R.string.theme_dark)),
                                    ),
                                    selected = settings.themeMode,
                                    onSelect = viewModel::setTheme,
                                    columns = 3,
                                    minCellWidth = 88.dp,
                                )
                            }
                        }

                        // 5. Permissions + error log
                        SettingSection(stringResource(R.string.section_permissions), icon = AppIcons.Shield) {
                            SettingRow(
                                title = stringResource(R.string.permissions_title),
                                supporting = stringResource(R.string.settings_permissions_support),
                                icon = AppIcons.Shield,
                                onClick = onOpenPermissions,
                                trailing = { Icon(AppIcons.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                            )
                            SettingDivider()
                            SettingRow(
                                title = stringResource(R.string.error_log_open),
                                icon = AppIcons.Warning,
                                onClick = onOpenErrorLog,
                                trailing = { Icon(AppIcons.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                            )
                        }

                        // 6. About
                        SettingSection(stringResource(R.string.section_about), icon = AppIcons.Info) {
                            SettingRow(
                                title = stringResource(R.string.app_name),
                                supporting = stringResource(R.string.about_version, BuildConfig.VERSION_NAME) +
                                    "\n" + stringResource(R.string.about_description),
                                icon = AppIcons.Videocam,
                            )
                        }
                    },
                )
            }
        }
    }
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

    FieldLabel(stringResource(R.string.storage_folder_label))
    Text(
        text = folderInfo.displayName ?: stringResource(R.string.storage_default_folder),
        style = MaterialTheme.typography.bodyLarge,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
    )
    if (!folderInfo.isDefault) {
        ru.wizand.autocamrecorder.presentation.components.StatusChip(
            text = stringResource(if (folderInfo.hasAccess) R.string.storage_access_ok else R.string.storage_access_lost),
            tone = if (folderInfo.hasAccess) {
                ru.wizand.autocamrecorder.presentation.components.Tone.Success
            } else {
                ru.wizand.autocamrecorder.presentation.components.Tone.Error
            },
            icon = if (folderInfo.hasAccess) AppIcons.CheckCircle else AppIcons.Error,
        )
    }
    Button(onClick = { picker.launch(null) }, modifier = Modifier.fillMaxWidth()) {
        Icon(AppIcons.Folder, null, modifier = Modifier.size(Dimens.SmallIcon))
        Text(stringResource(R.string.storage_choose), modifier = Modifier.padding(start = 8.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    OutlinedButton(onClick = { viewModel.refreshFolder() }, modifier = Modifier.fillMaxWidth()) {
        Icon(AppIcons.Refresh, null, modifier = Modifier.size(Dimens.SmallIcon))
        Text(stringResource(R.string.storage_check), modifier = Modifier.padding(start = 8.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    if (!folderInfo.isDefault) {
        OutlinedButton(onClick = { viewModel.resetFolder() }, modifier = Modifier.fillMaxWidth()) {
            Icon(AppIcons.Home, null, modifier = Modifier.size(Dimens.SmallIcon))
            Text(stringResource(R.string.storage_reset), modifier = Modifier.padding(start = 8.dp), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
