package ru.wizand.autocamrecorder.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import ru.wizand.autocamrecorder.data.repository.DataStoreSettingsRepository
import ru.wizand.autocamrecorder.data.storage.LocalRecordingStorage
import ru.wizand.autocamrecorder.domain.repository.RecordingController
import ru.wizand.autocamrecorder.domain.repository.RecordingManager
import ru.wizand.autocamrecorder.domain.repository.RecordingStorage
import ru.wizand.autocamrecorder.domain.repository.SettingsRepository
import ru.wizand.autocamrecorder.service.recording.CameraXRecordingManager
import ru.wizand.autocamrecorder.service.recording.ServiceRecordingController
import ru.wizand.autocamrecorder.util.ElapsedClock
import ru.wizand.autocamrecorder.util.SystemElapsedClock

@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(impl: DataStoreSettingsRepository): SettingsRepository

    @Binds
    @Singleton
    abstract fun bindRecordingController(impl: ServiceRecordingController): RecordingController

    @Binds
    @Singleton
    abstract fun bindRecordingManager(impl: CameraXRecordingManager): RecordingManager

    @Binds
    @Singleton
    abstract fun bindRecordingStorage(impl: LocalRecordingStorage): RecordingStorage

    @Binds
    @Singleton
    abstract fun bindElapsedClock(impl: SystemElapsedClock): ElapsedClock
}
