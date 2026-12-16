package ru.wizand.autocamrecorder.presentation.screens.permissions

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import ru.wizand.autocamrecorder.R
import ru.wizand.autocamrecorder.presentation.components.AppIcons
import ru.wizand.autocamrecorder.presentation.components.AppScreen
import ru.wizand.autocamrecorder.presentation.components.ContentContainer
import ru.wizand.autocamrecorder.presentation.components.PermissionState
import ru.wizand.autocamrecorder.presentation.components.PermissionStatusRow
import ru.wizand.autocamrecorder.presentation.components.ResponsiveColumns
import ru.wizand.autocamrecorder.presentation.components.SectionCard
import ru.wizand.autocamrecorder.presentation.components.SettingDivider
import ru.wizand.autocamrecorder.presentation.components.SettingSection
import ru.wizand.autocamrecorder.presentation.components.StatusCard
import ru.wizand.autocamrecorder.presentation.components.Tone
import ru.wizand.autocamrecorder.presentation.components.WidthClass
import ru.wizand.autocamrecorder.presentation.components.rememberWidthClass
import ru.wizand.autocamrecorder.presentation.theme.Dimens
import ru.wizand.autocamrecorder.util.OemGuidance
import ru.wizand.autocamrecorder.util.PermissionChecker

data class PermissionStatus(
    val icon: ImageVector,
    val title: String,
    val description: String,
    val state: PermissionState,
    val actionLabel: String? = null,
    val action: (() -> Unit)? = null,
    val system: Boolean = false,
) {
    val isProblem: Boolean get() = state == PermissionState.Required || state == PermissionState.SystemSetting
}

@Composable
fun PermissionsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val checker = remember { PermissionChecker(context) }
    var revision by remember { mutableIntStateOf(0) }
    val wide = rememberWidthClass() != WidthClass.Compact

    val requestRuntime = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { revision++ }

    // System-settings screens (alarms, battery) return without any callback, so re-check on resume.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) revision++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val statuses = buildStatuses(checker, requestRuntime, revision)
    val problems = statuses.count { it.isProblem }

    AppScreen(
        title = stringResource(R.string.permissions_title),
        onBack = onBack,
        backDescription = stringResource(R.string.back),
    ) { padding ->
        ContentContainer(Modifier.padding(padding)) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(Dimens.ScreenPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.SectionGap),
            ) {
                StatusCard(
                    title = stringResource(if (problems == 0) R.string.readiness_ready else R.string.readiness_not_ready),
                    subtitle = if (problems == 0) {
                        stringResource(R.string.perm_summary_ok)
                    } else {
                        pluralStringResource(R.plurals.perm_summary_problems, problems, problems)
                    },
                    tone = if (problems == 0) Tone.Success else Tone.Warning,
                    icon = if (problems == 0) AppIcons.CheckCircle else AppIcons.Warning,
                )

                ResponsiveColumns(
                    wide = wide,
                    left = {
                        SettingSection(stringResource(R.string.perm_group_runtime), icon = AppIcons.Shield) {
                            val list = statuses.filterNot { it.system }
                            list.forEachIndexed { i, s ->
                                if (i > 0) SettingDivider()
                                PermissionItem(s)
                            }
                        }
                    },
                    right = {
                        SettingSection(stringResource(R.string.perm_group_system), icon = AppIcons.Settings) {
                            val list = statuses.filter { it.system }
                            list.forEachIndexed { i, s ->
                                if (i > 0) SettingDivider()
                                PermissionItem(s)
                            }
                        }

                        SectionCard(
                            title = stringResource(R.string.oem_section_title, OemGuidance.displayName()),
                            icon = AppIcons.Battery,
                        ) {
                            Text(
                                text = stringResource(OemGuidance.guidanceResId()),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                text = stringResource(R.string.oem_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(
                                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                "package:${context.packageName}".toUri(),
                                            ),
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(AppIcons.OpenInNew, null, modifier = Modifier.size(Dimens.SmallIcon))
                                Text(stringResource(R.string.oem_open_app_settings), modifier = Modifier.padding(start = 8.dp))
                            }
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun PermissionItem(s: PermissionStatus) {
    PermissionStatusRow(
        icon = s.icon,
        title = s.title,
        description = s.description,
        state = s.state,
        actionLabel = s.actionLabel,
        onAction = s.action,
    )
}

@Composable
private fun buildStatuses(
    checker: PermissionChecker,
    requestRuntime: androidx.activity.result.ActivityResultLauncher<Array<String>>,
    revision: Int,
): List<PermissionStatus> {
    check(revision >= 0)
    val context = LocalContext.current
    val request = stringResource(R.string.perm_request)
    val openSettings = stringResource(R.string.perm_open_settings)

    fun runtime(granted: Boolean) = if (granted) PermissionState.Granted else PermissionState.Required
    fun system(granted: Boolean) = if (granted) PermissionState.Granted else PermissionState.SystemSetting

    return listOf(
        PermissionStatus(
            icon = AppIcons.Camera,
            title = stringResource(R.string.perm_camera_title),
            description = stringResource(R.string.perm_camera_desc),
            state = runtime(checker.isCameraGranted()),
            actionLabel = request,
            action = { requestRuntime.launch(arrayOf(Manifest.permission.CAMERA)) },
        ),
        PermissionStatus(
            icon = AppIcons.Mic,
            title = stringResource(R.string.perm_audio_title),
            description = stringResource(R.string.perm_audio_desc),
            state = runtime(checker.isAudioGranted()),
            actionLabel = request,
            action = { requestRuntime.launch(arrayOf(Manifest.permission.RECORD_AUDIO)) },
        ),
        PermissionStatus(
            icon = AppIcons.Notifications,
            title = stringResource(R.string.perm_notifications_title),
            description = stringResource(R.string.perm_notifications_desc),
            state = runtime(checker.isNotificationsGranted()),
            actionLabel = request,
            action = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    requestRuntime.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                }
            },
        ),
        PermissionStatus(
            icon = AppIcons.Alarm,
            title = stringResource(R.string.perm_exact_alarm_title),
            description = stringResource(R.string.perm_exact_alarm_desc),
            state = system(checker.canScheduleExactAlarms()),
            actionLabel = openSettings,
            system = true,
            action = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.startActivity(
                        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, "package:${context.packageName}".toUri()),
                    )
                }
            },
        ),
        PermissionStatus(
            icon = AppIcons.Battery,
            title = stringResource(R.string.perm_battery_title),
            description = stringResource(R.string.perm_battery_desc),
            state = system(checker.isIgnoringBatteryOptimizations()),
            actionLabel = openSettings,
            system = true,
            action = {
                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            },
        ),
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            PermissionStatus(
                icon = AppIcons.Folder,
                title = stringResource(R.string.perm_storage_write_title),
                description = stringResource(R.string.perm_storage_write_desc),
                state = runtime(checker.isStorageGranted()),
                actionLabel = request,
                action = { requestRuntime.launch(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE)) },
            )
        } else {
            PermissionStatus(
                icon = AppIcons.Folder,
                title = stringResource(R.string.perm_storage_title),
                description = stringResource(R.string.perm_storage_desc),
                state = PermissionState.NotRequired,
                system = true,
            )
        },
        PermissionStatus(
            icon = AppIcons.Refresh,
            title = stringResource(R.string.perm_boot_title),
            description = stringResource(R.string.perm_boot_desc),
            state = PermissionState.NotRequired,
            system = true,
        ),
    )
}
