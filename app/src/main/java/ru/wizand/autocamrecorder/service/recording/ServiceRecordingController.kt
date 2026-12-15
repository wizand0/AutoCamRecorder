package ru.wizand.autocamrecorder.service.recording

import android.content.Context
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
    private val intentFactory: RecordingServiceIntentFactory,
) : RecordingController {

    override val state: StateFlow<RecordingState> = stateBus.state

    override suspend fun start(): Result<Unit> {
        if (stateBus.state.value is RecordingState.Recording) {
            Timber.w("Start ignored: recording already active")
            return Result.failure(IllegalStateException("Recording already active"))
        }
        return runCatching { dispatch(RecordingService.ACTION_START) }
            .onFailure { Timber.e(it, "Failed to start recording service") }
    }

    override suspend fun stop() {
        if (stateBus.state.value !is RecordingState.Recording) return
        runCatching { dispatch(RecordingService.ACTION_STOP) }
            .onFailure { Timber.e(it, "Failed to stop recording service") }
    }

    private fun dispatch(action: String) {
        val intent = intentFactory.create(action)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }
}
