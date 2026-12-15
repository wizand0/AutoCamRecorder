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
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import ru.wizand.autocamrecorder.domain.model.CameraLens
import ru.wizand.autocamrecorder.domain.model.RecordingState
import ru.wizand.autocamrecorder.domain.model.VideoQuality
import ru.wizand.autocamrecorder.domain.repository.RecordingListener
import ru.wizand.autocamrecorder.domain.repository.RecordingManager
import ru.wizand.autocamrecorder.domain.repository.RecordingStorage
import ru.wizand.autocamrecorder.domain.repository.SegmentResult
import ru.wizand.autocamrecorder.domain.repository.SettingsRepository
import ru.wizand.autocamrecorder.service.notification.RecordingNotificationFactory
import ru.wizand.autocamrecorder.util.PermissionChecker
import timber.log.Timber

@AndroidEntryPoint
class RecordingService : android.app.Service(), LifecycleOwner {

    @Inject lateinit var manager: RecordingManager
    @Inject lateinit var stateBus: RecordingStateBus
    @Inject lateinit var storage: RecordingStorage
    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var permissionChecker: PermissionChecker
    @Inject lateinit var notificationFactory: RecordingNotificationFactory

    private val lifecycleRegistry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var wakeLock: PowerManager.WakeLock? = null
    private var limitJob: Job? = null

    private var isRecording = false
    private var stopping = false
    private var startedAtElapsed = 0L
    private var startedAtWall = 0L
    private var lastNotificationUpdate = 0L
    private var currentQuality = VideoQuality.HD_720
    private var currentLens = CameraLens.BACK

    private val listener = object : RecordingListener {
        override fun onStarted() {
            Timber.i("Recording started")
        }

        override fun onStatus(durationMs: Long, bytes: Long) {
            val current = stateBus.state.value
            if (current is RecordingState.Recording) {
                stateBus.update(current.copy(recordedBytes = bytes))
            }
            val now = SystemClock.elapsedRealtime()
            if (now - lastNotificationUpdate >= NOTIFICATION_THROTTLE_MS) {
                lastNotificationUpdate = now
                notifyRecording(bytes)
            }
        }

        override fun onFinalized(result: SegmentResult) {
            Timber.i(
                "Segment finalized: success=%s duration=%dms bytes=%d error=%s",
                result.success, result.durationMs, result.bytes, result.error,
            )
            scope.launch { finishSession(result) }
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
            ACTION_START -> startSession()
            ACTION_STOP -> stopSession()
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        limitJob?.cancel()
        releaseWakeLock()
        runCatching { manager.release() }
        if (isRecording) stateBus.update(RecordingState.Idle)
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        super.onDestroy()
    }

    private fun startSession() {
        if (isRecording) {
            Timber.w("Start ignored: session already active")
            return
        }
        scope.launch {
            val settings = settingsRepository.settings.first()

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
            val minFreeBytes = settings.minFreeSpaceMb.toLong() * 1024 * 1024
            if (storage.freeSpaceBytes() < minFreeBytes) {
                failSession("Not enough free space")
                return@launch
            }

            val actualQuality = runCatching { manager.resolveQuality(settings.lens, settings.quality) }
                .getOrElse {
                    failSession("Camera unavailable: ${it.message}")
                    return@launch
                }
            val timestamp = SESSION_TIMESTAMP.format(LocalDateTime.now())
            val segmentFile = storage.newSegmentFile(timestamp, 1).getOrElse {
                failSession("Cannot create file: ${it.message}")
                return@launch
            }

            acquireWakeLock()
            startedAtElapsed = SystemClock.elapsedRealtime()
            startedAtWall = System.currentTimeMillis()
            lastNotificationUpdate = 0L
            currentQuality = actualQuality
            currentLens = settings.lens
            isRecording = true
            stopping = false
            stateBus.update(
                RecordingState.Recording(startedAtElapsed, 1, 0, 0, actualQuality, settings.lens),
            )
            notifyRecording(0)

            manager.start(
                lifecycleOwner = this@RecordingService,
                lens = settings.lens,
                quality = actualQuality,
                audio = settings.audioEnabled,
                outputFile = segmentFile.file,
                listener = listener,
            ).onFailure {
                failSession("Camera error: ${it.message}")
                return@launch
            }

            if (settings.maxDurationMinutes > 0) {
                limitJob = scope.launch {
                    delay(settings.maxDurationMinutes.toLong() * 60_000)
                    Timber.i("Session duration limit reached")
                    stopSession()
                }
            }
        }
    }

    private fun stopSession() {
        if (!isRecording || stopping) return
        stopping = true
        limitJob?.cancel()
        manager.stop()
    }

    private fun finishSession(result: SegmentResult) {
        isRecording = false
        limitJob?.cancel()
        releaseWakeLock()
        runCatching { manager.release() }
        stateBus.update(
            if (result.success) RecordingState.Idle
            else RecordingState.Error(result.error ?: "Recording failed"),
        )
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun failSession(message: String) {
        Timber.e("Session failed: %s", message)
        isRecording = false
        limitJob?.cancel()
        releaseWakeLock()
        runCatching { manager.release() }
        stateBus.update(RecordingState.Error(message))
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun notifyRecording(sizeBytes: Long) {
        runCatching {
            getSystemService(NotificationManager::class.java)
                .notify(
                    RecordingNotificationFactory.NOTIFICATION_ID,
                    notificationFactory.buildRecording(startedAtWall, sizeBytes),
                )
        }.onFailure { Timber.w(it, "Notification update failed") }
    }

    private fun acquireWakeLock() {
        runCatching { wakeLock?.takeIf { !it.isHeld }?.acquire() }
            .onFailure { Timber.w(it, "WakeLock acquire failed") }
    }

    private fun releaseWakeLock() {
        runCatching { wakeLock?.takeIf { it.isHeld }?.release() }
            .onFailure { Timber.w(it, "WakeLock release failed") }
    }

    companion object {
        const val ACTION_START = "ru.wizand.autocamrecorder.action.START_RECORDING"
        const val ACTION_STOP = "ru.wizand.autocamrecorder.action.STOP_RECORDING"
        private const val WAKE_LOCK_TAG = "autocam:recording"
        private const val NOTIFICATION_THROTTLE_MS = 2_000L
        private val SESSION_TIMESTAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm")
    }
}
