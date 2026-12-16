package ru.wizand.autocamrecorder.presentation.screens.errors

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.wizand.autocamrecorder.R
import ru.wizand.autocamrecorder.domain.model.ErrorEntry
import ru.wizand.autocamrecorder.presentation.components.AppCard
import ru.wizand.autocamrecorder.presentation.components.AppIcons
import ru.wizand.autocamrecorder.presentation.components.AppScreen
import ru.wizand.autocamrecorder.presentation.components.ContentContainer
import ru.wizand.autocamrecorder.presentation.components.EmptyState
import ru.wizand.autocamrecorder.presentation.components.IconActionButton
import ru.wizand.autocamrecorder.presentation.components.IconBadge
import ru.wizand.autocamrecorder.presentation.components.StatusChip
import ru.wizand.autocamrecorder.presentation.components.Tone
import ru.wizand.autocamrecorder.presentation.theme.Dimens
import ru.wizand.autocamrecorder.util.Formatters

private enum class Level { Error, Warning, Info }

private fun levelOf(severity: String): Level = when (severity.trim().uppercase()) {
    "WARN", "WARNING" -> Level.Warning
    "INFO", "DEBUG", "VERBOSE" -> Level.Info
    else -> Level.Error
}

@Composable
fun ErrorLogScreen(
    onBack: () -> Unit,
    viewModel: ErrorLogViewModel = hiltViewModel(),
) {
    val entries by viewModel.entries.collectAsStateWithLifecycle()

    AppScreen(
        title = stringResource(R.string.error_log_title),
        onBack = onBack,
        backDescription = stringResource(R.string.back),
    ) { padding ->
        ContentContainer(Modifier.padding(padding)) {
            if (entries.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyState(
                        icon = AppIcons.CheckCircle,
                        title = stringResource(R.string.error_log_empty),
                        subtitle = stringResource(R.string.error_log_empty_sub),
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(Dimens.ScreenPadding),
                    verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                ) {
                    items(entries, key = { it.id }) { entry -> ErrorCard(entry) }
                }
            }
        }
    }
}

/** Collapsed: time, level, source and a two-line summary. Expanded: full message and metadata. */
@Composable
private fun ErrorCard(entry: ErrorEntry) {
    var expanded by remember(entry.id) { mutableStateOf(false) }
    val level = levelOf(entry.severity)
    val (tone, icon, levelText) = when (level) {
        Level.Error -> Triple(Tone.Error, AppIcons.Error, stringResource(R.string.error_severity_error))
        Level.Warning -> Triple(Tone.Warning, AppIcons.Warning, stringResource(R.string.error_severity_warning))
        Level.Info -> Triple(Tone.Neutral, AppIcons.Info, stringResource(R.string.error_severity_info))
    }
    AppCard(onClick = { expanded = !expanded }, modifier = Modifier.animateContentSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IconBadge(icon, tone)
            Column(Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusChip(levelText, tone)
                }
                Text(
                    Formatters.dateTimeShort(entry.timestamp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                    maxLines = 1,
                )
            }
            IconActionButton(
                icon = if (expanded) AppIcons.Close else AppIcons.ChevronRight,
                contentDescription = stringResource(if (expanded) R.string.action_hide_details else R.string.action_show_details),
                onClick = { expanded = !expanded },
            )
        }
        Text(
            text = entry.message,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = if (expanded) Int.MAX_VALUE else 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
        if (expanded) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Detail(stringResource(R.string.error_label_source), entry.source)
                Detail(stringResource(R.string.error_label_code), entry.code)
                entry.sessionId?.let { Detail(stringResource(R.string.error_label_session), it) }
            }
        }
    }
}

@Composable
private fun Detail(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}
