package ru.wizand.autocamrecorder.service.recording

import android.content.Context
import android.content.Intent
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.StateFlow
import ru.wizand.autocamrecorder.domain.model.RecordingState
import ru.wizand.autocamrecorder.domain.repository.RecordingController
import timber.log.Timber

@Singleton
class ServiceRecordingController @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val stateBus: RecordingStateBus,
) : RecordingController {

    override val state: StateFlow<RecordingState> = stateBus.state

    override suspend fun start(): Result<Unit> {
        if (stateBus.state.value is RecordingState.Recording) {
            Timber.w("Start ignored: recording already active")
            return Result.failure(IllegalStateException("Recording already active"))
        }
        return runCatching {
            val intent = Intent(context, RecordingService::class.java)
                .setAction(RecordingService.ACTION_START)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
            Unit
        }.onFailure { Timber.e(it, "Failed to start recording service") }
    }

    override suspend fun stop() {
        if (stateBus.state.value !is RecordingState.Recording) return
        runCatching {
            val intent = Intent(context, RecordingService::class.java)
                .setAction(RecordingService.ACTION_STOP)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }.onFailure { Timber.e(it, "Failed to stop recording service") }
    }
}
