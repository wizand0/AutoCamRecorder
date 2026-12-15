package ru.wizand.autocamrecorder.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import ru.wizand.autocamrecorder.domain.model.CameraLens
import ru.wizand.autocamrecorder.domain.model.RecordingSettings
import ru.wizand.autocamrecorder.domain.model.ThemeMode
import ru.wizand.autocamrecorder.domain.model.VideoQuality

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "autocam_settings")

@Singleton
class SettingsDataStore @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    val settings: Flow<RecordingSettings> = context.settingsDataStore.data.map { it.toSettings() }

    suspend fun update(settings: RecordingSettings) {
        context.settingsDataStore.edit { prefs -> prefs.putSettings(settings) }
    }

    private fun Preferences.toSettings(): RecordingSettings = RecordingSettings(
        quality = this[Keys.QUALITY]?.let { runCatching { VideoQuality.valueOf(it) }.getOrNull() }
            ?: VideoQuality.HD_720,
        lens = this[Keys.LENS]?.let { runCatching { CameraLens.valueOf(it) }.getOrNull() }
            ?: CameraLens.BACK,
        maxDurationMinutes = this[Keys.MAX_DURATION] ?: 60,
        segmentMinutes = this[Keys.SEGMENT] ?: 10,
        audioEnabled = this[Keys.AUDIO] ?: true,
        keepScreenOn = this[Keys.KEEP_SCREEN_ON] ?: false,
        minFreeSpaceMb = this[Keys.MIN_FREE_SPACE] ?: 500,
        themeMode = this[Keys.THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
            ?: ThemeMode.SYSTEM,
        storageTreeUri = this[Keys.STORAGE_URI],
    )

    private fun androidx.datastore.preferences.core.MutablePreferences.putSettings(settings: RecordingSettings) {
        this[Keys.QUALITY] = settings.quality.name
        this[Keys.LENS] = settings.lens.name
        this[Keys.MAX_DURATION] = settings.maxDurationMinutes
        this[Keys.SEGMENT] = settings.segmentMinutes
        this[Keys.AUDIO] = settings.audioEnabled
        this[Keys.KEEP_SCREEN_ON] = settings.keepScreenOn
        this[Keys.MIN_FREE_SPACE] = settings.minFreeSpaceMb
        this[Keys.THEME] = settings.themeMode.name
        val uri = settings.storageTreeUri
        if (uri == null) remove(Keys.STORAGE_URI) else this[Keys.STORAGE_URI] = uri
    }

    private object Keys {
        val QUALITY = stringPreferencesKey("quality")
        val LENS = stringPreferencesKey("lens")
        val MAX_DURATION = intPreferencesKey("max_duration_minutes")
        val SEGMENT = intPreferencesKey("segment_minutes")
        val AUDIO = booleanPreferencesKey("audio_enabled")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val MIN_FREE_SPACE = intPreferencesKey("min_free_space_mb")
        val THEME = stringPreferencesKey("theme_mode")
        val STORAGE_URI = stringPreferencesKey("storage_tree_uri")
    }
}
