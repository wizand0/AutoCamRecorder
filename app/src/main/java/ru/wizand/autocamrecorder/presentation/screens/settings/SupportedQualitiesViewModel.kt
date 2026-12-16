package ru.wizand.autocamrecorder.presentation.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import ru.wizand.autocamrecorder.domain.model.CameraLens
import ru.wizand.autocamrecorder.domain.model.VideoQuality
import ru.wizand.autocamrecorder.domain.repository.RecordingManager

/**
 * Exposes the video qualities the device camera really supports (from the existing CameraX
 * capability detection) together with the actual frame sizes. `null`/absent entries mean
 * "not loaded yet / camera query failed" so the UI can fall back to showing only the
 * currently selected value.
 */
@HiltViewModel
class SupportedQualitiesViewModel @Inject constructor(
    private val manager: RecordingManager,
) : ViewModel() {

    private val _qualities = MutableStateFlow<Map<CameraLens, Set<VideoQuality>>>(emptyMap())
    val qualities: StateFlow<Map<CameraLens, Set<VideoQuality>>> = _qualities.asStateFlow()

    private val _resolutions = MutableStateFlow<Map<CameraLens, Map<VideoQuality, Pair<Int, Int>>>>(emptyMap())
    val resolutions: StateFlow<Map<CameraLens, Map<VideoQuality, Pair<Int, Int>>>> = _resolutions.asStateFlow()

    init {
        viewModelScope.launch {
            val result = mutableMapOf<CameraLens, Set<VideoQuality>>()
            val sizes = mutableMapOf<CameraLens, Map<VideoQuality, Pair<Int, Int>>>()
            CameraLens.entries.forEach { lens ->
                runCatching { manager.supportedQualities(lens) }.onSuccess { supported ->
                    result[lens] = supported
                    val lensSizes = mutableMapOf<VideoQuality, Pair<Int, Int>>()
                    supported.forEach { quality ->
                        runCatching { manager.qualityResolution(lens, quality) }.getOrNull()?.let {
                            lensSizes[quality] = it
                        }
                    }
                    sizes[lens] = lensSizes
                }
            }
            _qualities.value = result
            _resolutions.value = sizes
        }
    }
}