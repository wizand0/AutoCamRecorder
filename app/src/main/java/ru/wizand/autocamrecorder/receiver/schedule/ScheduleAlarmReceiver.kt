package ru.wizand.autocamrecorder.receiver.schedule

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import ru.wizand.autocamrecorder.domain.model.SessionStatus
import ru.wizand.autocamrecorder.domain.repository.RecordingRepository
import ru.wizand.autocamrecorder.service.notification.ScheduleNotificationFactory
import ru.wizand.autocamrecorder.service.recording.RecordingService
import ru.wizand.autocamrecorder.service.schedule.ScheduleManager
import ru.wizand.autocamrecorder.util.PermissionChecker
import timber.log.Timber

@AndroidEntryPoint
class ScheduleAlarmReceiver : BroadcastReceiver() {

    @Inject lateinit var scheduleManager: ScheduleManager
    @Inject lateinit var notifications: ScheduleNotificationFactory
    @Inject lateinit var permissions: PermissionChecker
    @Inject lateinit var recordingRepository: RecordingRepository

    override fun onReceive(context: Context, intent: Intent) {
        val scheduleId = intent.getStringExtra(EXTRA_SCHEDULE_ID) ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val schedule = scheduleManager.onTriggered(scheduleId)
                if (schedule == null) {
                    Timber.w("Alarm for unknown schedule %s", scheduleId)
                    return@launch
                }
                if (recordingRepository.getRunningSessions().any { it.status == SessionStatus.RUNNING }) {
                    Timber.i("Schedule %s skipped: recording already active", scheduleId)
                    notifications.notifySkipped(schedule)
                    return@launch
                }
                if (!permissions.isCameraGranted() || (schedule.audioEnabled && !permissions.isAudioGranted())) {
                    notifications.notifyMissingPermissions(schedule)
                    return@launch
                }

                val startIntent = Intent(context, RecordingService::class.java)
                    .setAction(RecordingService.ACTION_START)
                    .putExtra(RecordingService.EXTRA_SCHEDULE_ID, scheduleId)
                runCatching { context.startForegroundService(startIntent) }
                    .onFailure {
                        Timber.w(it, "Auto-start blocked by system (Android 14+ background camera restriction)")
                        notifications.notifyTapToStart(schedule)
                    }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val EXTRA_SCHEDULE_ID = "scheduleId"
    }
}
