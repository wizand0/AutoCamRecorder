package ru.wizand.autocamrecorder.domain.model

sealed interface RecordingState {

    data object Idle : RecordingState

    data class Recording(
        val startedAtElapsedMs: Long,
        val segmentIndex: Int,
        val completedSegments: Int,
        val recordedBytes: Long,
        val quality: VideoQuality,
        val lens: CameraLens,
    ) : RecordingState

    data object WaitingSchedule : RecordingState

    data class Error(val message: String) : RecordingState

    data class NoPermissions(val missing: List<String>) : RecordingState
}
