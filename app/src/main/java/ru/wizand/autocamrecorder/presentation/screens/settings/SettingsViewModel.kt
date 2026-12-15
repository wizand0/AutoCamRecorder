package ru.wizand.autocamrecorder.presentation.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.wizand.autocamrecorder.domain.model.CameraLens
import ru.wizand.autocamrecorder.domain.model.RecordingSettings
import ru.wizand.autocamrecorder.domain.model.ThemeMode
import ru.wizand.autocamrecorder.domain.model.VideoQuality
import ru.wizand.autocamrecorder.domain.repository.SettingsRepository

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    val settings: StateFlow<RecordingSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecordingSettings())

    fun setQuality(value: VideoQuality) = update { copy(quality = value) }
    fun setLens(value: CameraLens) = update { copy(lens = value) }
    fun setDuration(value: Int) = update { copy(maxDurationMinutes = value) }
    fun setSegment(value: Int) = update { copy(segmentMinutes = value) }
    fun setAudio(value: Boolean) = update { copy(audioEnabled = value) }
    fun setKeepScreenOn(value: Boolean) = update { copy(keepScreenOn = value) }
    fun setMinFreeSpace(value: Int) = update { copy(minFreeSpaceMb = value.coerceIn(100, 10_000)) }
    fun setTheme(value: ThemeMode) = update { copy(themeMode = value) }

    private fun update(transform: RecordingSettings.() -> RecordingSettings) {
        viewModelScope.launch {
            settingsRepository.update(settings.value.transform())
        }
    }
}
