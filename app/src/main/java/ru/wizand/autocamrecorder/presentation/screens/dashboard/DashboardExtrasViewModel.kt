package ru.wizand.autocamrecorder.presentation.screens.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import ru.wizand.autocamrecorder.domain.model.RecordingSession
import ru.wizand.autocamrecorder.domain.repository.RecordingRepository
import ru.wizand.autocamrecorder.util.PermissionChecker

/** Read-only extras for dashboard info cards (kept separate from DashboardViewModel). */
@HiltViewModel
class DashboardExtrasViewModel @Inject constructor(
    repository: RecordingRepository,
    private val permissionChecker: PermissionChecker,
) : ViewModel() {

    /** Newest session (sessions are already ordered by start time, newest first). */
    val lastSession: StateFlow<RecordingSession?> = repository.observeSessions()
        .map { list -> list.firstOrNull { it.segmentCount > 0 } ?: list.firstOrNull() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Number of readiness items that can prevent recording. Call on resume. */
    fun permissionIssues(audioRequired: Boolean): Int {
        var n = 0
        if (!permissionChecker.isCameraGranted()) n++
        if (audioRequired && !permissionChecker.isAudioGranted()) n++
        if (!permissionChecker.isNotificationsGranted()) n++
        if (!permissionChecker.isStorageGranted()) n++
        if (!permissionChecker.canScheduleExactAlarms()) n++
        if (!permissionChecker.isIgnoringBatteryOptimizations()) n++
        return n
    }
}
