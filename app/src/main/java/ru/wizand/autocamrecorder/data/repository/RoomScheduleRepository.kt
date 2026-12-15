package ru.wizand.autocamrecorder.data.repository

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import ru.wizand.autocamrecorder.data.database.dao.ScheduleDao
import ru.wizand.autocamrecorder.data.database.entity.RecordingScheduleEntity
import ru.wizand.autocamrecorder.domain.model.CameraLens
import ru.wizand.autocamrecorder.domain.model.RecordingSchedule
import ru.wizand.autocamrecorder.domain.model.ScheduleType
import ru.wizand.autocamrecorder.domain.model.VideoQuality
import ru.wizand.autocamrecorder.domain.repository.ScheduleRepository

@Singleton
class RoomScheduleRepository @Inject constructor(
    private val dao: ScheduleDao,
) : ScheduleRepository {

    override fun observeAll(): Flow<List<RecordingSchedule>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getById(id: String): RecordingSchedule? = dao.getById(id)?.toDomain()

    override suspend fun getEnabled(): List<RecordingSchedule> = dao.getEnabled().map { it.toDomain() }

    override suspend fun upsert(schedule: RecordingSchedule) = dao.insert(schedule.toEntity())

    override suspend fun delete(id: String) = dao.deleteById(id)

    private fun RecordingScheduleEntity.toDomain() = RecordingSchedule(
        id = id,
        name = name,
        type = runCatching { ScheduleType.valueOf(type) }.getOrDefault(ScheduleType.ONCE),
        startAt = startAt,
        startMinuteOfDay = startMinuteOfDay,
        durationMinutes = durationMinutes,
        daysMask = daysMask,
        enabled = enabled,
        quality = runCatching { VideoQuality.valueOf(quality) }.getOrDefault(VideoQuality.HD_720),
        lens = runCatching { CameraLens.valueOf(lens) }.getOrDefault(CameraLens.BACK),
        segmentMinutes = segmentMinutes,
        audioEnabled = audioEnabled,
        lastRunAt = lastRunAt,
        nextRunAt = nextRunAt,
    )

    private fun RecordingSchedule.toEntity() = RecordingScheduleEntity(
        id = id,
        name = name,
        type = type.name,
        startAt = startAt,
        startMinuteOfDay = startMinuteOfDay,
        durationMinutes = durationMinutes,
        daysMask = daysMask,
        enabled = enabled,
        quality = quality.name,
        lens = lens.name,
        segmentMinutes = segmentMinutes,
        audioEnabled = audioEnabled,
        lastRunAt = lastRunAt,
        nextRunAt = nextRunAt,
    )
}
