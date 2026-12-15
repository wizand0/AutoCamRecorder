package ru.wizand.autocamrecorder.worker.maintenance

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import ru.wizand.autocamrecorder.domain.usecase.ReconcileRecordingsUseCase
import timber.log.Timber

class DbFileReconcileWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            ReconcileEntryPoint::class.java,
        )
        return runCatching {
            entryPoint.reconcileUseCase().invoke()
            Result.success()
        }.getOrElse {
            Timber.e(it, "Reconcile worker failed")
            Result.retry()
        }
    }

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface ReconcileEntryPoint {
        fun reconcileUseCase(): ReconcileRecordingsUseCase
    }

    companion object {
        const val UNIQUE_NAME = "db_file_reconcile"
    }
}
