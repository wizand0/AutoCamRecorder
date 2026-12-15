package ru.wizand.autocamrecorder.receiver.boot

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import ru.wizand.autocamrecorder.service.schedule.ScheduleManager
import timber.log.Timber

@AndroidEntryPoint
class BootCompletedReceiver : BroadcastReceiver() {

    @Inject lateinit var scheduleManager: ScheduleManager

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                // Только перерегистрация будильников: запуск camera FGS из BOOT_COMPLETED
                // запрещён с Android 14/15 (см. ARCHITECTURE.md §7).
                scheduleManager.rescheduleAll()
                Timber.i("Schedules restored after boot")
            } finally {
                pending.finish()
            }
        }
    }
}
