package ru.wizand.autocamrecorder.domain.repository

import kotlinx.coroutines.flow.Flow
import ru.wizand.autocamrecorder.domain.model.RecordingSchedule

interface ScheduleRepository {
    fun observeAll(): Flow<List<RecordingSchedule>>
    suspend fun getById(id: String): RecordingSchedule?
    suspend fun getEnabled(): List<RecordingSchedule>
    suspend fun upsert(schedule: RecordingSchedule)
    suspend fun delete(id: String)
}
