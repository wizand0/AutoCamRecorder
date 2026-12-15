package ru.wizand.autocamrecorder.domain.model

enum class SessionStatus { RUNNING, COMPLETED, FAILED, INTERRUPTED }

enum class FileStatus { WRITING, OK, FAILED, MISSING }

data class RecordingSession(
    val id: String,
    val startTime: Long,
    val endTime: Long? = null,
    val status: SessionStatus = SessionStatus.RUNNING,
    val quality: VideoQuality = VideoQuality.HD_720,
    val lens: CameraLens = CameraLens.BACK,
    val segmentMinutes: Int = 10,
    val maxDurationMinutes: Int = 60,
    val audioEnabled: Boolean = true,
    val errorMessage: String? = null,
    val scheduleId: String? = null,
    val totalBytes: Long = 0L,
    val segmentCount: Int = 0,
)

data class RecordingFile(
    val id: String,
    val sessionId: String,
    val uri: String,
    val fileName: String,
    val fileSize: Long = 0L,
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val createdAt: Long = 0L,
    val segmentIndex: Int = 1,
    val status: FileStatus = FileStatus.WRITING,
)
