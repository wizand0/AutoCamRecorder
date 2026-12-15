package ru.wizand.autocamrecorder.data.repository

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import ru.wizand.autocamrecorder.data.preferences.SettingsDataStore
import ru.wizand.autocamrecorder.domain.model.RecordingSettings
import ru.wizand.autocamrecorder.domain.repository.SettingsRepository

@Singleton
class DataStoreSettingsRepository @Inject constructor(
    private val dataStore: SettingsDataStore,
) : SettingsRepository {
    override val settings: Flow<RecordingSettings> = dataStore.settings
    override suspend fun update(settings: RecordingSettings) = dataStore.update(settings)
}
