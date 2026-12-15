package ru.wizand.autocamrecorder.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import ru.wizand.autocamrecorder.data.database.entity.ErrorLogEntity

@Dao
interface ErrorLogDao {
    @Query("SELECT * FROM error_log ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<ErrorLogEntity>>

    @Insert
    suspend fun insert(entity: ErrorLogEntity)

    @Query("DELETE FROM error_log WHERE timestamp < :before")
    suspend fun deleteOlderThan(before: Long)
}
