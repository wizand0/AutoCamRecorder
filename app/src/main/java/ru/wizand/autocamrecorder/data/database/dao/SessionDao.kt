package ru.wizand.autocamrecorder.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import ru.wizand.autocamrecorder.data.database.entity.RecordingSessionEntity

@Dao
interface SessionDao {
    @Query("SELECT * FROM recording_sessions ORDER BY startTime DESC")
    fun observeAll(): Flow<List<RecordingSessionEntity>>

    @Query("SELECT * FROM recording_sessions WHERE id = :id")
    fun observeById(id: String): Flow<RecordingSessionEntity?>

    @Query("SELECT * FROM recording_sessions WHERE id = :id")
    suspend fun getById(id: String): RecordingSessionEntity?

    @Query("SELECT * FROM recording_sessions WHERE status = 'RUNNING'")
    suspend fun getRunning(): List<RecordingSessionEntity>

    @Query("SELECT * FROM recording_sessions ORDER BY startTime DESC")
    suspend fun getAll(): List<RecordingSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: RecordingSessionEntity)

    @Update
    suspend fun update(entity: RecordingSessionEntity)

    @Query("DELETE FROM recording_sessions WHERE id = :id")
    suspend fun deleteById(id: String)
}
