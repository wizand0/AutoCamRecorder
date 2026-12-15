package ru.wizand.autocamrecorder.data.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "recording_files",
    foreignKeys = [
        ForeignKey(
            entity = RecordingSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sessionId")],
)
data class RecordingFileEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val uri: String,
    val fileName: String,
    val fileSize: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val createdAt: Long,
    val segmentIndex: Int,
    val status: String,
)
