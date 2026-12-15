package ru.wizand.autocamrecorder.domain.repository

import kotlinx.coroutines.flow.StateFlow
import ru.wizand.autocamrecorder.domain.model.RecordingState

interface RecordingController {
    val state: StateFlow<RecordingState>
    suspend fun start(): Result<Unit>
    suspend fun stop()
}
