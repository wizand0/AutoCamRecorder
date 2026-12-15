package ru.wizand.autocamrecorder.data.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recording_sessions")
data class RecordingSessionEntity(
    @PrimaryKey val id: String,
    val startTime: Long,
    val endTime: Long?,
    val status: String,
    val quality: String,
    val lens: String,
    val segmentMinutes: Int,
    val maxDurationMinutes: Int,
    val audioEnabled: Boolean,
    val errorMessage: String?,
    val scheduleId: String?,
    val totalBytes: Long,
    val segmentCount: Int,
)
