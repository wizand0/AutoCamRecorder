package ru.wizand.autocamrecorder.service.recording

import android.app.NotificationManager
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.ServiceCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import dagger.hilt.android.AndroidEntryPoint
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.wizand.autocamrecorder.data.storage.MediaProbe
import ru.wizand.autocamrecorder.domain.model.CameraLens
import ru.wizand.autocamrecorder.domain.model.FileStatus
import ru.wizand.autocamrecorder.domain.model.RecordingFile
import ru.wizand.autocamrecorder.domain.model.RecordingSession
import ru.wizand.autocamrecorder.domain.model.RecordingState
import ru.wizand.autocamrecorder.domain.model.SessionStatus
import ru.wizand.autocamrecorder.domain.model.VideoQuality
import ru.wizand.autocamrecorder.domain.repository.RecordingListener
import ru.wizand.autocamrecorder.domain.repository.RecordingManager
import ru.wizand.autocamrecorder.domain.repository.RecordingRepository
import ru.wizand.autocamrecorder.domain.repository.RecordingStorage
import ru.wizand.autocamrecorder.domain.repository.SegmentResult
import ru.wizand.autocamrecorder.domain.repository.SettingsRepository
import ru.wizand.autocamrecorder.domain.repository.SegmentTarget
import ru.wizand.autocamrecorder.domain.usecase.SegmentController
import ru.wizand.autocamrecorder.domain.usecase.SegmentDecision
import ru.wizand.autocamrecorder.domain.usecase.SegmentPlan
import ru.wizand.autocamrecorder.domain.usecase.SpaceWatcher
import ru.wizand.autocamrecorder.service.notification.RecordingNotificationFactory
import ru.wizand.autocamrecorder.util.PermissionChecker
import timber.log.Timber

@AndroidEntryPoint
class RecordingService : android.app.Service(), LifecycleOwner {

    @Inject lateinit var manager: RecordingManager
    @Inject lateinit var stateBus: RecordingStateBus
    @Inject lateinit var storage: RecordingStorage
    @Inject lateinit var mediaProbe: MediaProbe
    @Inject lateinit var repository: RecordingRepository
    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var scheduleRepository: ru.wizand.autocamrecorder.domain.repository.ScheduleRepository
    @Inject lateinit var errorLog: ru.wizand.autocamrecorder.domain.repository.ErrorLogRepository
    @Inject lateinit var permissionChecker: PermissionChecker
    @Inject lateinit var notificationFactory: RecordingNotificationFactory
    @Inject lateinit var segmentController: SegmentController
    @Inject lateinit var spaceWatcher: SpaceWatcher

    private val lifecycleRegistry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var wakeLock: PowerManager.WakeLock? = null
    private var sessionLimitJob: Job? = null
    private var segmentJob: Job? = null
    private var wakeLockJob: Job? = null
    private var spaceWatchJob: Job? = null

    private var isRecording = false
    private var stopping = false
    private var stopReason: String? = null
    private var startedAtElapsed = 0L
    private var startedAtWall = 0L
    private var segmentStartedAtElapsed = 0L
    private var lastNotificationUpdate = 0L
    private var lastWakeLockRenewal = 0L
    private var segmentIndex = 1
    private var completedSegments = 0
    private var totalBytes = 0L
    private var currentQuality = VideoQuality.HD_720
    private var currentLens = CameraLens.BACK
    private var sessionTimestamp = ""
    private var sessionId: String? = null
    private var currentFileId: String? = null
    private var currentFileUri: String? = null
    private var currentTarget: SegmentTarget? = null
    private lateinit var plan: SegmentPlan

    private val listener = object : RecordingListener {
        override fun onStarted() {
            Timber.i("Segment %d started", segmentIndex)
        }

        override fun onStatus(durationMs: Long, bytes: Long) {
            val current = stateBus.state.value
            if (current is RecordingState.Recording) {
                stateBus.update(
                    current.copy(
                        segmentIndex = segmentIndex,
                        completedSegments = completedSegments,
                        recordedBytes = totalBytes + bytes,
                    ),
                )
            }
            val now = SystemClock.elapsedRealtime()
            if (now - lastWakeLockRenewal >= WAKE_LOCK_RENEWAL_MS) {
                lastWakeLockRenewal = now
                renewWakeLock()
            }
            if (now - lastNotificationUpdate >= NOTIFICATION_THROTTLE_MS) {
                lastNotificationUpdate = now
                notifyRecording(totalBytes + bytes)
            }
        }

        override fun onFinalized(result: SegmentResult) {
            Timber.i(
                "Segment %d finalized: success=%s duration=%dms bytes=%d error=%s",
                segmentIndex, result.success, result.durationMs, result.bytes, result.error,
            )
            scope.launch { handleFinalized(result) }
        }
    }

    override fun onCreate() {
        super.onCreate()
        lifecycleRegistry.currentState = Lifecycle.State.STARTED
        notificationFactory.ensureChannel()
        val powerManager = getSystemService(PowerManager::class.java)
        wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG).apply {
            setReferenceCounted(false)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startSession(intent.getStringExtra(EXTRA_SCHEDULE_ID))
            ACTION_STOP -> stopSession()
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        cancelJobs()
        releaseWakeLock()
        runCatching { manager.release() }
        if (isRecording) {
            stateBus.update(RecordingState.Idle)
        }
        scope.cancel()
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        super.onDestroy()
    }

    private fun startSession(scheduleId: String? = null) {
        if (isRecording) {
            Timber.w("Start ignored: session already active")
            return
        }
        scope.launch {
            val baseSettings = settingsRepository.settings.first()
            val settings = if (scheduleId != null) {
                val schedule = scheduleRepository.getById(scheduleId)
                if (schedule != null) {
                    baseSettings.copy(
                        quality = schedule.quality,
                        lens = schedule.lens,
                        maxDurationMinutes = schedule.durationMinutes,
                        segmentMinutes = schedule.segmentMinutes,
                        audioEnabled = schedule.audioEnabled,
                    )
                } else {
                    baseSettings
                }
            } else {
                baseSettings
            }

            if (!permissionChecker.isCameraGranted()) {
                stateBus.update(RecordingState.NoPermissions(listOf(android.Manifest.permission.CAMERA)))
                stopSelf()
                return@launch
            }
            if (settings.audioEnabled && !permissionChecker.isAudioGranted()) {
                stateBus.update(RecordingState.NoPermissions(listOf(android.Manifest.permission.RECORD_AUDIO)))
                stopSelf()
                return@launch
            }
            if (!permissionChecker.isStorageGranted()) {
                stateBus.update(RecordingState.NoPermissions(listOf(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)))
                stopSelf()
                return@launch
            }

            val serviceType = if (settings.audioEnabled) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
            }
            try {
                ServiceCompat.startForeground(
                    this@RecordingService,
                    RecordingNotificationFactory.NOTIFICATION_ID,
                    notificationFactory.buildPreparing(),
                    serviceType,
                )
            } catch (e: Exception) {
                Timber.e(e, "Foreground service start blocked")
                stateBus.update(RecordingState.Error("Foreground start blocked: ${e.message}"))
                stopSelf()
                return@launch
            }
            lifecycleRegistry.currentState = Lifecycle.State.RESUMED

            storage.ensureReady().onFailure {
                failSession("Storage unavailable: ${it.message}")
                return@launch
            }
            val freeSpace = storage.freeSpace()
            if (freeSpace.bytes < 0) {
                Timber.w("Free space unknown, preflight check skipped")
            }
            if (spaceWatcher.shouldStop(freeSpace.bytes, settings.minFreeSpaceMb)) {
                failSession("Not enough free space")
                return@launch
            }

            plan = runCatching { segmentController.createPlan(settings.segmentMinutes, settings.maxDurationMinutes) }
                .getOrElse {
                    failSession("Invalid recording settings: ${it.message}")
                    return@launch
                }
            val actualQuality = runCatching { manager.resolveQuality(settings.lens, settings.quality) }
                .getOrElse {
                    failSession("Camera unavailable: ${it.message}")
                    return@launch
                }

            sessionTimestamp = SESSION_TIMESTAMP.format(LocalDateTime.now())
            startedAtElapsed = SystemClock.elapsedRealtime()
            startedAtWall = System.currentTimeMillis()
            segmentIndex = 1
            completedSegments = 0
            totalBytes = 0L
            lastNotificationUpdate = 0L
            lastWakeLockRenewal = startedAtElapsed
            currentQuality = actualQuality
            currentLens = settings.lens
            isRecording = true
            stopping = false
            stopReason = null

            val newSessionId = UUID.randomUUID().toString()
            sessionId = newSessionId
            runCatching {
                repository.createSession(
                    RecordingSession(
                        id = newSessionId,
                        startTime = startedAtWall,
                        status = SessionStatus.RUNNING,
                        quality = actualQuality,
                        lens = settings.lens,
                        segmentMinutes = settings.segmentMinutes,
                        maxDurationMinutes = settings.maxDurationMinutes,
                        audioEnabled = settings.audioEnabled,
                    ),
                )
            }.onFailure { Timber.e(it, "Failed to persist session") }

            acquireWakeLock()
            wakeLockJob = scope.launch {
                while (true) {
                    delay(WAKE_LOCK_RENEWAL_MS)
                    renewWakeLock()
                }
            }
            if (plan.hasSessionLimit) {
                sessionLimitJob = scope.launch {
                    delay(plan.sessionLimitMs())
                    Timber.i("Session duration limit reached")
                    stopSession()
                }
            }
            spaceWatchJob = scope.launch {
                spaceWatcher.watch(
                    minFreeSpaceMb = settings.minFreeSpaceMb,
                    freeSpace = { withContext(Dispatchers.IO) { storage.freeSpace() } },
                    onLowSpace = { space ->
                        Timber.w("Free space %d B below threshold %d MB", space.bytes, settings.minFreeSpaceMb)
                        runCatching {
                            errorLog.log(
                                "RecordingService",
                                "LOW_SPACE_STOP",
                                "Free space ${space.bytes} B below threshold ${settings.minFreeSpaceMb} MB",
                                sessionId = sessionId,
                            )
                        }
                        runCatching { notificationFactory.notifyLowSpaceStopped(space.bytes) }
                            .onFailure { Timber.w(it, "Low space notification failed") }
                        stopSession("Not enough free space, recording stopped")
                    },
                )
            }

            stateBus.update(
                RecordingState.Recording(startedAtElapsed, 1, 0, 0, actualQuality, settings.lens),
            )
            notifyRecording(0)
            startSegment(settings.lens, actualQuality, settings.audioEnabled)
        }
    }

    private fun startSegment(lens: CameraLens, quality: VideoQuality, audio: Boolean) {
        scope.launch {
            val target = storage.newSegment(sessionTimestamp, segmentIndex).getOrElse {
                failSession("Cannot create file: ${it.message}")
                return@launch
            }
            currentTarget = target
            segmentStartedAtElapsed = SystemClock.elapsedRealtime()
            val fileId = UUID.randomUUID().toString()
            currentFileId = fileId
            currentFileUri = if (target.output is SegmentTarget.Output.MediaStore) "" else target.uri.toString()
            runCatching {
                repository.addFile(
                    RecordingFile(
                        id = fileId,
                        sessionId = sessionId ?: "",
                        uri = currentFileUri!!,
                        fileName = target.name,
                        createdAt = System.currentTimeMillis(),
                        segmentIndex = segmentIndex,
                        status = FileStatus.WRITING,
                    ),
                )
            }.onFailure { Timber.e(it, "Failed to persist file record") }

            manager.start(
                lifecycleOwner = this@RecordingService,
                lens = lens,
                quality = quality,
                audio = audio,
                target = target,
                listener = listener,
            ).onFailure {
                storage.discardSegment(target)
                currentTarget = null
                failSession("Camera error: ${it.message}")
                return@launch
            }

            segmentJob = scope.launch {
                delay(plan.segmentMs())
                val elapsed = SystemClock.elapsedRealtime() - segmentStartedAtElapsed
                if (segmentController.shouldRotateSegment(elapsed, plan)) {
                    Timber.i("Segment %d time reached, stopping file", segmentIndex)
                    manager.stop()
                }
            }
        }
    }

    private suspend fun handleFinalized(result: SegmentResult) {
        segmentJob?.cancel()
        val target = currentTarget
        currentTarget = null
        val published = if (target != null) {
            storage.finalizeSegment(target, result).getOrElse {
                Timber.e(it, "Segment %d publish failed", segmentIndex)
                runCatching {
                    errorLog.log("RecordingService", "SEGMENT_PUBLISH_FAILED", it.message ?: "unknown", sessionId = sessionId)
                }
                result.copy(success = false, error = it.message ?: result.error)
            }
        } else {
            result
        }
        val probe = withContext(Dispatchers.IO) {
            if (published.uri.isNotEmpty()) {
                mediaProbe.probe(published.uri, published.bytes)
            } else {
                ru.wizand.autocamrecorder.data.storage.ProbeResult(false, 0, 0, 0, published.bytes, "No output uri")
            }
        }
        val valid = probe.valid && published.success
        val size = if (probe.valid) probe.bytes else published.bytes
        Timber.i("Segment %d probe: valid=%s duration=%dms reason=%s", segmentIndex, probe.valid, probe.durationMs, probe.reason)

        persistFileResult(published, probe, valid, size)

        if (valid) {
            completedSegments++
            totalBytes += size
        } else {
            Timber.e("Segment %d lost: %s", segmentIndex, probe.reason ?: published.error)
            runCatching {
                errorLog.log("RecordingService", "SEGMENT_LOST", probe.reason ?: published.error ?: "unknown", sessionId = sessionId)
            }
        }

        if (stopping) {
            finishSession(valid)
            return
        }
        val sessionElapsed = SystemClock.elapsedRealtime() - startedAtElapsed
        if (segmentController.shouldFinishSession(plan, sessionElapsed) == SegmentDecision.FinishSession) {
            Timber.i("Session limit reached after segment %d", segmentIndex)
            finishSession(valid)
            return
        }
        if (!valid) {
            Timber.w("Segment failed, stopping session to avoid error loop")
            finishSession(success = false, message = probe.reason ?: published.error)
            return
        }

        segmentIndex = segmentController.nextSegmentIndex(completedSegments)
        stateBus.update(
            RecordingState.Recording(
                startedAtElapsed, segmentIndex, completedSegments, totalBytes, currentQuality, currentLens,
            ),
        )
        val settings = settingsRepository.settings.first()
        startSegment(currentLens, currentQuality, settings.audioEnabled)
    }

    private suspend fun persistFileResult(
        result: SegmentResult,
        probe: ru.wizand.autocamrecorder.data.storage.ProbeResult,
        valid: Boolean,
        size: Long,
    ) {
        val fileId = currentFileId ?: return
        val sid = sessionId ?: return
        runCatching {
            repository.updateFile(
                RecordingFile(
                    id = fileId,
                    sessionId = sid,
                    uri = result.uri,
                    fileName = result.fileName,
                    fileSize = size,
                    durationMs = probe.durationMs,
                    width = probe.width,
                    height = probe.height,
                    createdAt = System.currentTimeMillis(),
                    segmentIndex = segmentIndex,
                    status = if (valid) FileStatus.OK else FileStatus.FAILED,
                ),
            )
        }.onFailure { Timber.e(it, "Failed to update file record") }
    }

    private fun stopSession(reason: String? = null) {
        if (!isRecording || stopping) return
        stopping = true
        if (reason != null) stopReason = reason
        sessionLimitJob?.cancel()
        segmentJob?.cancel()
        manager.stop()
    }

    private suspend fun finishSession(success: Boolean, message: String? = null) {
        isRecording = false
        cancelJobs()
        releaseWakeLock()
        runCatching { manager.release() }
        val reason = message ?: stopReason
        persistSessionEnd(if (success) SessionStatus.COMPLETED else SessionStatus.FAILED, reason)
        stateBus.update(
            when {
                !success -> RecordingState.Error(reason ?: "Recording failed")
                reason != null -> RecordingState.Error(reason)
                else -> RecordingState.Idle
            },
        )
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private suspend fun failSession(message: String) {
        Timber.e("Session failed: %s", message)
        runCatching { errorLog.log("RecordingService", "SESSION_FAILED", message, sessionId = sessionId) }
        finishSession(success = false, message = message)
    }

    private suspend fun persistSessionEnd(status: SessionStatus, message: String?) {
        val sid = sessionId ?: return
        runCatching {
            val existing = repository.getSession(sid) ?: return
            repository.updateSession(
                existing.copy(
                    endTime = System.currentTimeMillis(),
                    status = status,
                    errorMessage = message,
                    totalBytes = totalBytes,
                    segmentCount = completedSegments,
                ),
            )
        }.onFailure { Timber.e(it, "Failed to persist session end") }
    }

    private fun cancelJobs() {
        sessionLimitJob?.cancel()
        segmentJob?.cancel()
        wakeLockJob?.cancel()
        spaceWatchJob?.cancel()
    }

    private fun notifyRecording(sizeBytes: Long) {
        runCatching {
            getSystemService(NotificationManager::class.java)
                .notify(
                    RecordingNotificationFactory.NOTIFICATION_ID,
                    notificationFactory.buildRecording(startedAtWall, sizeBytes, segmentIndex),
                )
        }.onFailure { Timber.w(it, "Notification update failed") }
    }

    private fun acquireWakeLock() {
        runCatching { wakeLock?.acquire(WAKE_LOCK_TIMEOUT_MS) }
            .onFailure { Timber.w(it, "WakeLock acquire failed") }
    }

    private fun renewWakeLock() {
        runCatching { wakeLock?.takeIf { it.isHeld }?.acquire(WAKE_LOCK_TIMEOUT_MS) }
            .onFailure { Timber.w(it, "WakeLock renew failed") }
    }

    private fun releaseWakeLock() {
        runCatching { wakeLock?.takeIf { it.isHeld }?.release() }
            .onFailure { Timber.w(it, "WakeLock release failed") }
    }

    companion object {
        const val ACTION_START = "ru.wizand.autocamrecorder.action.START_RECORDING"
        const val ACTION_STOP = "ru.wizand.autocamrecorder.action.STOP_RECORDING"
        const val EXTRA_SCHEDULE_ID = "scheduleId"
        private const val WAKE_LOCK_TAG = "autocam:recording"
        private const val NOTIFICATION_THROTTLE_MS = 2_000L
        private const val WAKE_LOCK_TIMEOUT_MS = 10 * 60_000L
        private const val WAKE_LOCK_RENEWAL_MS = 5 * 60_000L
        private val SESSION_TIMESTAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm")
    }
}
