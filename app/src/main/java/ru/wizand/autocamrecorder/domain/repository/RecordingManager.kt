package ru.wizand.autocamrecorder.domain.repository

import androidx.lifecycle.LifecycleOwner
import ru.wizand.autocamrecorder.domain.model.CameraLens
import ru.wizand.autocamrecorder.domain.model.VideoQuality

interface RecordingManager {
    suspend fun availableLenses(): Set<CameraLens>
    suspend fun resolveQuality(lens: CameraLens, requested: VideoQuality): VideoQuality
    suspend fun start(
        lifecycleOwner: LifecycleOwner,
        lens: CameraLens,
        quality: VideoQuality,
        audio: Boolean,
        target: SegmentTarget,
        listener: RecordingListener,
    ): Result<Unit>

    fun stop()
    fun release()
}

interface RecordingListener {
    fun onStarted()
    fun onStatus(durationMs: Long, bytes: Long)
    fun onFinalized(result: SegmentResult)
}

data class SegmentResult(
    val uri: String,
    val fileName: String,
    val durationMs: Long,
    val bytes: Long,
    val success: Boolean,
    val error: String?,
)
