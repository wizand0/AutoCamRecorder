package ru.wizand.autocamrecorder.presentation.screens.permissions

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import ru.wizand.autocamrecorder.R
import ru.wizand.autocamrecorder.presentation.components.SectionCard
import ru.wizand.autocamrecorder.util.OemGuidance
import ru.wizand.autocamrecorder.util.PermissionChecker

data class PermissionStatus(
    val title: String,
    val description: String,
    val granted: Boolean,
    val actionLabel: String? = null,
    val action: (() -> Unit)? = null,
    val notRequired: Boolean = false,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val checker = remember { PermissionChecker(context) }
    var revision by remember { mutableIntStateOf(0) }

    val requestRuntime = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { revision++ }

    val statuses = buildStatuses(checker, requestRuntime, revision)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.permissions_title)) },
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
            SectionCard(title = stringResource(R.string.readiness_title)) {
                val allReady = statuses.all { it.granted || it.notRequired }
                Text(
                    text = stringResource(if (allReady) R.string.readiness_ready else R.string.readiness_not_ready),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (allReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
            }

            SectionCard(title = stringResource(R.string.permissions_title)) {
                statuses.forEach { status -> PermissionRow(status) }
            }

            SectionCard(
                title = stringResource(R.string.oem_section_title, OemGuidance.displayName()),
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
                val context = LocalContext.current
                androidx.compose.material3.OutlinedButton(onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                "package:${context.packageName}".toUri(),
                            ),
                        )
                    }
                }) {
                    Text(stringResource(R.string.oem_open_app_settings))
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(status: PermissionStatus) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f)) {
            Text(status.title, style = MaterialTheme.typography.bodyLarge)
            Text(
                status.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = when {
                    status.notRequired -> stringResource(R.string.perm_status_not_required)
                    status.granted -> stringResource(R.string.perm_status_granted)
                    else -> stringResource(R.string.perm_status_denied)
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (status.granted || status.notRequired) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                },
            )
        }
        if (status.action != null && !status.granted && !status.notRequired) {
            TextButton(onClick = status.action!!) {
                Text(status.actionLabel ?: stringResource(R.string.perm_request))
            }
        }
    }
}

@Composable
private fun buildStatuses(
    checker: PermissionChecker,
    requestRuntime: androidx.activity.result.ActivityResultLauncher<Array<String>>,
    revision: Int,
): List<PermissionStatus> {
    check(revision >= 0)
    val context = LocalContext.current

    return listOf(
        PermissionStatus(
            title = stringResource(R.string.perm_camera_title),
            description = stringResource(R.string.perm_camera_desc),
            granted = checker.isCameraGranted(),
            actionLabel = stringResource(R.string.perm_request),
            action = { requestRuntime.launch(arrayOf(Manifest.permission.CAMERA)) },
        ),
        PermissionStatus(
            title = stringResource(R.string.perm_audio_title),
            description = stringResource(R.string.perm_audio_desc),
            granted = checker.isAudioGranted(),
            actionLabel = stringResource(R.string.perm_request),
            action = { requestRuntime.launch(arrayOf(Manifest.permission.RECORD_AUDIO)) },
        ),
        PermissionStatus(
            title = stringResource(R.string.perm_notifications_title),
            description = stringResource(R.string.perm_notifications_desc),
            granted = checker.isNotificationsGranted(),
            actionLabel = stringResource(R.string.perm_request),
            action = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    requestRuntime.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                }
            },
        ),
        PermissionStatus(
            title = stringResource(R.string.perm_exact_alarm_title),
            description = stringResource(R.string.perm_exact_alarm_desc),
            granted = checker.canScheduleExactAlarms(),
            actionLabel = stringResource(R.string.perm_open_settings),
            action = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.startActivity(
                        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, "package:${context.packageName}".toUri()),
                    )
                }
            },
        ),
        PermissionStatus(
            title = stringResource(R.string.perm_battery_title),
            description = stringResource(R.string.perm_battery_desc),
            granted = checker.isIgnoringBatteryOptimizations(),
            actionLabel = stringResource(R.string.perm_open_settings),
            action = {
                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            },
        ),
        PermissionStatus(
            title = stringResource(R.string.perm_storage_title),
            description = stringResource(R.string.perm_storage_desc),
            granted = false,
            notRequired = true,
        ),
        PermissionStatus(
            title = stringResource(R.string.perm_boot_title),
            description = stringResource(R.string.perm_boot_desc),
            granted = true,
            notRequired = true,
        ),
    )
}
