package ru.wizand.autocamrecorder.data.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recording_schedules")
data class RecordingScheduleEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String,
    val startAt: Long?,
    val startMinuteOfDay: Int,
    val durationMinutes: Int,
    val daysMask: Int,
    val enabled: Boolean,
    val quality: String,
    val lens: String,
    val segmentMinutes: Int,
    val audioEnabled: Boolean,
    val lastRunAt: Long?,
    val nextRunAt: Long?,
)
