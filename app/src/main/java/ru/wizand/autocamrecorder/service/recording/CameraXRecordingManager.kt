package ru.wizand.autocamrecorder.service.recording

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.camera.core.CameraSelector
import androidx.camera.core.DynamicRange
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileDescriptorOutputOptions
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.suspendCancellableCoroutine
import ru.wizand.autocamrecorder.domain.model.CameraLens
import ru.wizand.autocamrecorder.domain.model.VideoQuality
import ru.wizand.autocamrecorder.domain.repository.RecordingListener
import ru.wizand.autocamrecorder.domain.repository.RecordingManager
import ru.wizand.autocamrecorder.domain.repository.SegmentResult
import ru.wizand.autocamrecorder.domain.repository.SegmentTarget
import timber.log.Timber

@Singleton
class CameraXRecordingManager @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : RecordingManager {

    private var provider: ProcessCameraProvider? = null
    private var recording: Recording? = null
    private var currentPfd: ParcelFileDescriptor? = null

    override suspend fun availableLenses(): Set<CameraLens> {
        val cameraProvider = cameraProvider()
        val lenses = mutableSetOf<CameraLens>()
        if (cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) lenses.add(CameraLens.BACK)
        if (cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) lenses.add(CameraLens.FRONT)
        return lenses
    }

    override suspend fun supportedQualities(lens: CameraLens): Set<VideoQuality> {
        val cameraProvider = cameraProvider()
        if (!cameraProvider.hasCamera(selectorFor(lens))) return emptySet()
        val cameraInfo = cameraProvider.getCameraInfo(selectorFor(lens))
        val capabilities = Recorder.getVideoCapabilities(cameraInfo)
        return capabilities.getSupportedQualities(DynamicRange.SDR)
            .mapNotNull { it.toVideoQuality() }
            .toSet()
    }

    override suspend fun resolveQuality(lens: CameraLens, requested: VideoQuality): VideoQuality {
        val supported = supportedQualities(lens)
        return VideoQuality.nearestSupported(requested, supported) ?: VideoQuality.SD_480
    }

    @SuppressLint("RestrictedApi")
    override suspend fun qualityResolution(lens: CameraLens, quality: VideoQuality): Pair<Int, Int>? = runCatching {
        val cameraProvider = cameraProvider()
        if (!cameraProvider.hasCamera(selectorFor(lens))) return@runCatching null
        val cameraInfo = cameraProvider.getCameraInfo(selectorFor(lens))
        val capabilities = Recorder.getVideoCapabilities(cameraInfo)
        val size = capabilities.getResolution(quality.toCameraX(), DynamicRange.SDR)
        if (size != null && size.width > 0 && size.height > 0) size.width to size.height else null
    }.getOrNull()

    override suspend fun start(
        lifecycleOwner: LifecycleOwner,
        lens: CameraLens,
        quality: VideoQuality,
        audio: Boolean,
        target: SegmentTarget,
        listener: RecordingListener,
    ): Result<Unit> = runCatching {
        val cameraProvider = cameraProvider()
        val recorder = Recorder.Builder()
            .setQualitySelector(
                QualitySelector.from(
                    quality.toCameraX(),
                    FallbackStrategy.lowerQualityOrHigherThan(Quality.SD),
                ),
            )
            .build()
        val videoCapture = VideoCapture.withOutput(recorder)
        cameraProvider.unbindAll()
        cameraProvider.bindToLifecycle(lifecycleOwner, selectorFor(lens), videoCapture)

        var pending = when (val output = target.output) {
            is SegmentTarget.Output.Local ->
                recorder.prepareRecording(context, FileOutputOptions.Builder(output.file).build())
            is SegmentTarget.Output.Descriptor -> {
                currentPfd = output.pfd
                recorder.prepareRecording(context, FileDescriptorOutputOptions.Builder(output.pfd).build())
            }
            is SegmentTarget.Output.MediaStore -> {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, output.displayName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, output.relativePath)
                }
                val options = MediaStoreOutputOptions
                    .Builder(context.contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
                    .setContentValues(values)
                    .build()
                recorder.prepareRecording(context, options)
            }
        }
        if (audio) {
            check(ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED) { "RECORD_AUDIO permission is not granted" }
            pending = pending.withAudioEnabled()
        }

        recording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
            when (event) {
                is VideoRecordEvent.Start -> listener.onStarted()
                is VideoRecordEvent.Status -> listener.onStatus(
                    event.recordingStats.recordedDurationNanos / 1_000_000,
                    event.recordingStats.numBytesRecorded,
                )
                is VideoRecordEvent.Finalize -> {
                    val success = event.error == VideoRecordEvent.Finalize.ERROR_NONE
                    closePfd()
                    val outputUri = if (target.output is SegmentTarget.Output.MediaStore) {
                        event.outputResults.outputUri
                    } else {
                        target.uri
                    }
                    val outputName = if (target.output is SegmentTarget.Output.MediaStore) {
                        displayNameOf(outputUri) ?: target.name
                    } else {
                        target.name
                    }
                    listener.onFinalized(
                        SegmentResult(
                            uri = outputUri.toString(),
                            fileName = outputName,
                            durationMs = event.recordingStats.recordedDurationNanos / 1_000_000,
                            bytes = event.recordingStats.numBytesRecorded,
                            success = success,
                            error = if (success) null else "Finalize error code ${event.error}",
                        ),
                    )
                }
                else -> Unit
            }
        }
        provider = cameraProvider
    }.onFailure { Timber.e(it, "CameraX start failed") }

    override fun stop() {
        runCatching { recording?.stop() }.onFailure { Timber.e(it, "CameraX stop failed") }
    }

    override fun release() {
        runCatching { recording?.close() }
        runCatching { provider?.unbindAll() }
        closePfd()
        recording = null
        provider = null
    }

    private fun closePfd() {
        runCatching { currentPfd?.close() }
        currentPfd = null
    }

    private fun displayNameOf(uri: android.net.Uri): String? = runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(MediaStore.Video.Media.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()

    private suspend fun cameraProvider(): ProcessCameraProvider = suspendCancellableCoroutine { cont ->
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener(
            {
                try {
                    cont.resumeWith(Result.success(future.get()))
                } catch (e: Exception) {
                    cont.resumeWith(Result.failure(e))
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    private fun selectorFor(lens: CameraLens): CameraSelector = when (lens) {
        CameraLens.BACK -> CameraSelector.DEFAULT_BACK_CAMERA
        CameraLens.FRONT -> CameraSelector.DEFAULT_FRONT_CAMERA
    }

    private fun VideoQuality.toCameraX(): Quality = when (this) {
        VideoQuality.SD_480 -> Quality.SD
        VideoQuality.HD_720 -> Quality.HD
        VideoQuality.FHD_1080 -> Quality.FHD
        VideoQuality.QHD_1440 -> Quality.QHD
        VideoQuality.UHD_2160 -> Quality.UHD
    }

    private fun Quality.toVideoQuality(): VideoQuality? = when (this) {
        Quality.SD -> VideoQuality.SD_480
        Quality.HD -> VideoQuality.HD_720
        Quality.FHD -> VideoQuality.FHD_1080
        Quality.QHD -> VideoQuality.QHD_1440
        Quality.UHD -> VideoQuality.UHD_2160
        else -> null
    }
}