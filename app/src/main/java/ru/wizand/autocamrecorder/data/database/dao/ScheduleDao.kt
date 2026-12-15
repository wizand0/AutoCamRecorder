package ru.wizand.autocamrecorder.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import ru.wizand.autocamrecorder.data.database.entity.RecordingScheduleEntity

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM recording_schedules ORDER BY nextRunAt ASC")
    fun observeAll(): Flow<List<RecordingScheduleEntity>>

    @Query("SELECT * FROM recording_schedules WHERE enabled = 1")
    suspend fun getEnabled(): List<RecordingScheduleEntity>

    @Query("SELECT * FROM recording_schedules WHERE id = :id")
    suspend fun getById(id: String): RecordingScheduleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: RecordingScheduleEntity)

    @Update
    suspend fun update(entity: RecordingScheduleEntity)

    @Query("DELETE FROM recording_schedules WHERE id = :id")
    suspend fun deleteById(id: String)
}
