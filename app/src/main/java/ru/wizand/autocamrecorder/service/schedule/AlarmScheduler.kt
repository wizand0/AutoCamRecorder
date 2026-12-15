package ru.wizand.autocamrecorder.service.schedule

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import ru.wizand.autocamrecorder.receiver.schedule.ScheduleAlarmReceiver
import timber.log.Timber

@Singleton
class AlarmScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    fun canScheduleExact(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) alarmManager.canScheduleExactAlarms() else true

    fun schedule(scheduleId: String, triggerAtMillis: Long) {
        val pendingIntent = pendingIntent(scheduleId)
        runCatching {
            if (canScheduleExact()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
        }.onFailure { Timber.e(it, "Failed to schedule alarm for %s", scheduleId) }
    }

    fun cancel(scheduleId: String) {
        runCatching { alarmManager.cancel(pendingIntent(scheduleId)) }
    }

    private fun pendingIntent(scheduleId: String): PendingIntent {
        val intent = Intent(context, ScheduleAlarmReceiver::class.java)
            .putExtra(ScheduleAlarmReceiver.EXTRA_SCHEDULE_ID, scheduleId)
        return PendingIntent.getBroadcast(
            context,
            scheduleId.hashCode(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
