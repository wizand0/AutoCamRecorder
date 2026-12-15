package ru.wizand.autocamrecorder.domain.usecase

import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import ru.wizand.autocamrecorder.domain.model.RecordingState
import ru.wizand.autocamrecorder.domain.repository.RecordingController

class StartRecordingUseCase @Inject constructor(
    private val controller: RecordingController,
) {
    suspend operator fun invoke(): Result<Unit> = controller.start()
}

class StopRecordingUseCase @Inject constructor(
    private val controller: RecordingController,
) {
    suspend operator fun invoke() = controller.stop()
}

class ObserveRecordingStateUseCase @Inject constructor(
    private val controller: RecordingController,
) {
    operator fun invoke(): StateFlow<RecordingState> = controller.state
}
