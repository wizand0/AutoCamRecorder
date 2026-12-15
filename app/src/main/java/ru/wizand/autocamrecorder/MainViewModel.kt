package ru.wizand.autocamrecorder

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import ru.wizand.autocamrecorder.domain.model.RecordingState
import ru.wizand.autocamrecorder.domain.model.ThemeMode
import ru.wizand.autocamrecorder.domain.repository.RecordingController
import ru.wizand.autocamrecorder.domain.repository.SettingsRepository
import ru.wizand.autocamrecorder.util.ScreenStateBus

@HiltViewModel
class MainViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
    recordingController: RecordingController,
    screenStateBus: ScreenStateBus,
) : ViewModel() {
    val themeMode: StateFlow<ThemeMode> = settingsRepository.settings
        .map { it.themeMode }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ThemeMode.SYSTEM)

    val keepScreenOnActive: StateFlow<Boolean> = combine(
        recordingController.state,
        settingsRepository.settings,
        screenStateBus.ecoActive,
    ) { state, settings, ecoActive ->
        (state is RecordingState.Recording && settings.keepScreenOn) || ecoActive
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
}
