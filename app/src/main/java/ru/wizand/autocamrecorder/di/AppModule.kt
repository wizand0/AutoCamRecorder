package ru.wizand.autocamrecorder.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import ru.wizand.autocamrecorder.data.repository.DataStoreSettingsRepository
import ru.wizand.autocamrecorder.data.repository.RoomRecordingRepository
import ru.wizand.autocamrecorder.data.storage.DefaultRecordingStorage
import ru.wizand.autocamrecorder.domain.repository.RecordingController
import ru.wizand.autocamrecorder.domain.repository.RecordingManager
import ru.wizand.autocamrecorder.domain.repository.RecordingRepository
import ru.wizand.autocamrecorder.domain.repository.RecordingStorage
import ru.wizand.autocamrecorder.domain.repository.SettingsRepository
import ru.wizand.autocamrecorder.service.recording.AndroidRecordingServiceIntentFactory
import ru.wizand.autocamrecorder.service.recording.CameraXRecordingManager
import ru.wizand.autocamrecorder.service.recording.RecordingServiceIntentFactory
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
    abstract fun bindRecordingStorage(impl: DefaultRecordingStorage): RecordingStorage

    @Binds
    @Singleton
    abstract fun bindRecordingRepository(impl: RoomRecordingRepository): RecordingRepository

    @Binds
    @Singleton
    abstract fun bindScheduleRepository(impl: ru.wizand.autocamrecorder.data.repository.RoomScheduleRepository): ru.wizand.autocamrecorder.domain.repository.ScheduleRepository

    @Binds
    @Singleton
    abstract fun bindErrorLogRepository(impl: ru.wizand.autocamrecorder.data.repository.RoomErrorLogRepository): ru.wizand.autocamrecorder.domain.repository.ErrorLogRepository

    @Binds
    @Singleton
    abstract fun bindElapsedClock(impl: SystemElapsedClock): ElapsedClock

    @Binds
    @Singleton
    abstract fun bindRecordingServiceIntentFactory(
        impl: AndroidRecordingServiceIntentFactory,
    ): RecordingServiceIntentFactory
}
