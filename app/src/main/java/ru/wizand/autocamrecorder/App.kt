package ru.wizand.autocamrecorder

import android.app.Application
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.HiltAndroidApp
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import ru.wizand.autocamrecorder.domain.usecase.ReconcileRecordingsUseCase
import ru.wizand.autocamrecorder.worker.maintenance.DbFileReconcileWorker
import timber.log.Timber

@HiltAndroidApp
class App : Application() {

    @Inject lateinit var reconcile: ReconcileRecordingsUseCase

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
        appScope.launch {
            runCatching { reconcile() }.onFailure { Timber.e(it, "Startup reconcile failed") }
        }
        scheduleMaintenance()
    }

    private fun scheduleMaintenance() {
        val request = PeriodicWorkRequestBuilder<DbFileReconcileWorker>(6, TimeUnit.HOURS).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            DbFileReconcileWorker.UNIQUE_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }
}
