package ru.wizand.autocamrecorder.service.recording

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import ru.wizand.autocamrecorder.domain.model.RecordingState

@Singleton
class RecordingStateBus @Inject constructor() {
    private val _state = MutableStateFlow<RecordingState>(RecordingState.Idle)
    val state: StateFlow<RecordingState> = _state.asStateFlow()

    fun update(state: RecordingState) {
        _state.value = state
    }
}
