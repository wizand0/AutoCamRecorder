package ru.wizand.autocamrecorder.presentation.screens.recordings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.wizand.autocamrecorder.R
import ru.wizand.autocamrecorder.presentation.components.AppIcons
import ru.wizand.autocamrecorder.presentation.components.AppScreen
import ru.wizand.autocamrecorder.presentation.components.ContentContainer
import ru.wizand.autocamrecorder.presentation.components.EmptyState
import ru.wizand.autocamrecorder.presentation.components.SessionCard
import ru.wizand.autocamrecorder.presentation.components.WidthClass
import ru.wizand.autocamrecorder.presentation.components.rememberWidthClass
import ru.wizand.autocamrecorder.presentation.theme.Dimens

@Composable
fun RecordingsScreen(
    onOpenSession: (String) -> Unit,
    viewModel: RecordingsViewModel = hiltViewModel(),
) {
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val columns = if (rememberWidthClass() == WidthClass.Compact) 1 else 2

    AppScreen(title = stringResource(R.string.recordings_title)) { padding ->
        ContentContainer(Modifier.padding(padding)) {
            if (sessions.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyState(
                        icon = AppIcons.VideoLibrary,
                        title = stringResource(R.string.recordings_empty_title),
                        subtitle = stringResource(R.string.recordings_empty_subtitle),
                    )
                }
            } else if (columns == 1) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(Dimens.ScreenPadding),
                    verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                ) {
                    items(sessions.size, key = { sessions[it].id }) { i ->
                        SessionCard(session = sessions[i], onClick = { onOpenSession(sessions[i].id) })
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(Dimens.ScreenPadding),
                    verticalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.ItemGap),
                ) {
                    items(sessions, key = { it.id }) { session ->
                        SessionCard(session = session, onClick = { onOpenSession(session.id) })
                    }
                }
            }
        }
    }
}
