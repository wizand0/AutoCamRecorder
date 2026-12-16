package ru.wizand.autocamrecorder.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import ru.wizand.autocamrecorder.data.database.entity.RecordingFileEntity

@Dao
interface FileDao {
    @Query("SELECT * FROM recording_files WHERE sessionId = :sessionId ORDER BY segmentIndex ASC")
    fun observeBySession(sessionId: String): Flow<List<RecordingFileEntity>>

    @Query("SELECT * FROM recording_files WHERE sessionId = :sessionId ORDER BY segmentIndex ASC")
    suspend fun getBySession(sessionId: String): List<RecordingFileEntity>

    @Query("SELECT * FROM recording_files WHERE id = :id")
    suspend fun getById(id: String): RecordingFileEntity?

    @Query("SELECT * FROM recording_files WHERE status = 'WRITING'")
    suspend fun getWriting(): List<RecordingFileEntity>

    @Query("SELECT fileName FROM recording_files")
    suspend fun getAllFileNames(): List<String>

    @Query("SELECT uri FROM recording_files")
    suspend fun getAllFileUris(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: RecordingFileEntity)

    @Update
    suspend fun update(entity: RecordingFileEntity)

    @Query("DELETE FROM recording_files WHERE id = :id")
    suspend fun deleteById(id: String)
}
