package ru.wizand.autocamrecorder.service.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import ru.wizand.autocamrecorder.MainActivity
import ru.wizand.autocamrecorder.R
import ru.wizand.autocamrecorder.domain.model.RecordingSchedule
import ru.wizand.autocamrecorder.service.recording.RecordingService
import ru.wizand.autocamrecorder.util.Formatters

@Singleton
class ScheduleNotificationFactory @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_schedule),
                NotificationManager.IMPORTANCE_HIGH,
            )
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    fun notifyTapToStart(schedule: RecordingSchedule) {
        ensureChannel()
        val startIntent = Intent(context, RecordingService::class.java)
            .setAction(RecordingService.ACTION_START)
            .putExtra(RecordingService.EXTRA_SCHEDULE_ID, schedule.id)
        val pendingIntent = PendingIntent.getForegroundService(
            context,
            schedule.id.hashCode(),
            startIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(context.getString(R.string.notification_schedule_ready_title))
            .setContentText(context.getString(R.string.notification_schedule_ready_text, schedule.name))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .addAction(0, context.getString(R.string.notification_start_now), pendingIntent)
            .build()
        post(schedule.id.hashCode(), notification)
    }

    fun notifySkipped(schedule: RecordingSchedule) {
        ensureChannel()
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(context.getString(R.string.notification_schedule_skipped_title))
            .setContentText(context.getString(R.string.notification_schedule_skipped_text, schedule.name))
            .setAutoCancel(true)
            .setContentIntent(openAppIntent())
            .build()
        post(schedule.id.hashCode(), notification)
    }

    fun notifyMissingPermissions(schedule: RecordingSchedule) {
        ensureChannel()
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(context.getString(R.string.notification_schedule_permissions_title))
            .setContentText(context.getString(R.string.notification_schedule_permissions_text, schedule.name))
            .setAutoCancel(true)
            .setContentIntent(openAppIntent())
            .build()
        post(schedule.id.hashCode(), notification)
    }

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun post(id: Int, notification: android.app.Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS,
            ) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        runCatching { manager.notify(id, notification) }
    }

    companion object {
        const val CHANNEL_ID = "schedule"
    }
}
