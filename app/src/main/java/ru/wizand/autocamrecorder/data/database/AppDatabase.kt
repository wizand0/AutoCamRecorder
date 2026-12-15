package ru.wizand.autocamrecorder.data.database

import androidx.room.Database
import androidx.room.RoomDatabase
import ru.wizand.autocamrecorder.data.database.dao.ErrorLogDao
import ru.wizand.autocamrecorder.data.database.dao.FileDao
import ru.wizand.autocamrecorder.data.database.dao.ScheduleDao
import ru.wizand.autocamrecorder.data.database.dao.SessionDao
import ru.wizand.autocamrecorder.data.database.entity.ErrorLogEntity
import ru.wizand.autocamrecorder.data.database.entity.RecordingFileEntity
import ru.wizand.autocamrecorder.data.database.entity.RecordingScheduleEntity
import ru.wizand.autocamrecorder.data.database.entity.RecordingSessionEntity

@Database(
    entities = [
        RecordingSessionEntity::class,
        RecordingFileEntity::class,
        RecordingScheduleEntity::class,
        ErrorLogEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao
    abstract fun fileDao(): FileDao
    abstract fun scheduleDao(): ScheduleDao
    abstract fun errorLogDao(): ErrorLogDao

    companion object {
        const val NAME = "autocam.db"
    }
}
