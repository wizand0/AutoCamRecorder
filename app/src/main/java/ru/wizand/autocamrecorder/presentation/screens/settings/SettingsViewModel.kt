package ru.wizand.autocamrecorder.presentation.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.wizand.autocamrecorder.domain.model.CameraLens
import ru.wizand.autocamrecorder.domain.model.RecordingSettings
import ru.wizand.autocamrecorder.domain.model.ThemeMode
import ru.wizand.autocamrecorder.domain.model.VideoQuality
import ru.wizand.autocamrecorder.domain.repository.RecordingStorage
import ru.wizand.autocamrecorder.domain.repository.SettingsRepository

data class FolderInfo(
    val displayName: String?,
    val hasAccess: Boolean,
    val isDefault: Boolean,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val storage: RecordingStorage,
    private val recordingManager: ru.wizand.autocamrecorder.domain.repository.RecordingManager,
) : ViewModel() {

    val settings: StateFlow<RecordingSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecordingSettings())

    private val _folderInfo = MutableStateFlow(FolderInfo(null, hasAccess = true, isDefault = true))
    val folderInfo: StateFlow<FolderInfo> = _folderInfo.asStateFlow()

    init {
        refreshFolder()
    }

    fun setQuality(value: VideoQuality) = update { copy(quality = value) }

    fun setLens(value: CameraLens) {
        viewModelScope.launch {
            val current = settings.value
            val supported = runCatching { recordingManager.supportedQualities(value) }.getOrDefault(emptySet())
            val quality = VideoQuality.nearestSupported(current.quality, supported) ?: current.quality
            settingsRepository.update(current.copy(lens = value, quality = quality))
        }
    }
    fun setDuration(value: Int) = update { copy(maxDurationMinutes = value) }
    fun setSegment(value: Int) = update { copy(segmentMinutes = value) }
    fun setAudio(value: Boolean) = update { copy(audioEnabled = value) }
    fun setKeepScreenOn(value: Boolean) = update { copy(keepScreenOn = value) }
    fun setMinFreeSpace(value: Int) = update { copy(minFreeSpaceMb = value.coerceIn(100, 10_000)) }
    fun setTheme(value: ThemeMode) = update { copy(themeMode = value) }

    fun onFolderPicked(uri: String) {
        viewModelScope.launch {
            settingsRepository.update(settings.value.copy(storageTreeUri = uri))
            refreshFolderInternal()
        }
    }

    fun resetFolder() {
        viewModelScope.launch {
            settingsRepository.update(settings.value.copy(storageTreeUri = null))
            refreshFolderInternal()
        }
    }

    fun refreshFolder() {
        viewModelScope.launch { refreshFolderInternal() }
    }

    private suspend fun refreshFolderInternal() {
        val display = runCatching { storage.selectedFolderDisplay() }.getOrNull()
        val access = runCatching { storage.hasAccess() }.getOrDefault(false)
        _folderInfo.value = FolderInfo(display, access, display == null)
    }

    private fun update(transform: RecordingSettings.() -> RecordingSettings) {
        viewModelScope.launch {
            settingsRepository.update(settings.value.transform())
        }
    }
}
