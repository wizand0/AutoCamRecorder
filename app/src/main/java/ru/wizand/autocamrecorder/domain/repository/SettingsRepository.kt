package ru.wizand.autocamrecorder.domain.repository

import kotlinx.coroutines.flow.Flow
import ru.wizand.autocamrecorder.domain.model.RecordingSettings

interface SettingsRepository {
    val settings: Flow<RecordingSettings>
    suspend fun update(settings: RecordingSettings)
}
