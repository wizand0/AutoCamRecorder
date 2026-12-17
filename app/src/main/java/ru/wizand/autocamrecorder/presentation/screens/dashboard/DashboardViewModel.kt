package ru.wizand.autocamrecorder.presentation.screens.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.wizand.autocamrecorder.domain.model.RecordingSettings
import ru.wizand.autocamrecorder.domain.model.RecordingState
import ru.wizand.autocamrecorder.domain.repository.RecordingController
import ru.wizand.autocamrecorder.domain.repository.RecordingStorage
import ru.wizand.autocamrecorder.domain.repository.SettingsRepository
import ru.wizand.autocamrecorder.util.ElapsedClock

data class DashboardUiState(
    val recordingState: RecordingState = RecordingState.Idle,
    val settings: RecordingSettings = RecordingSettings(),
    val elapsedMs: Long = 0L,
    val freeSpaceBytes: Long = 0L,
    val freeSpaceApproximate: Boolean = false,
) {
    val canStart: Boolean get() = recordingState !is RecordingState.Recording
    val isRecording: Boolean get() = recordingState is RecordingState.Recording
}

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val recordingController: RecordingController,
    private val recordingStorage: RecordingStorage,
    private val clock: ElapsedClock,
    settingsRepository: SettingsRepository,
    scheduleManager: ru.wizand.autocamrecorder.service.schedule.ScheduleManager,
) : ViewModel() {

    val nextEvent: StateFlow<ru.wizand.autocamrecorder.domain.model.RecordingSchedule?> =
        scheduleManager.observeNextEvent()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val ticker = flow {
        while (true) {
            emit(clock.now())
            delay(1_000)
        }
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        recordingController.state,
        settingsRepository.settings,
        ticker,
    ) { state, settings, now ->
        val elapsed = when (state) {
            is RecordingState.Recording -> (now - state.startedAtElapsedMs).coerceAtLeast(0)
            else -> 0L
        }
        val freeSpace = recordingStorage.freeSpace()
        DashboardUiState(
            recordingState = state,
            settings = settings,
            elapsedMs = elapsed,
            freeSpaceBytes = freeSpace.bytes,
            freeSpaceApproximate = freeSpace.approximate,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardUiState())

    fun onStartClick() {
        viewModelScope.launch { recordingController.start() }
    }

    fun onStopClick() {
        viewModelScope.launch { recordingController.stop() }
    }
}
