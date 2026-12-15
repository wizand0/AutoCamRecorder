package ru.wizand.autocamrecorder.service.recording

import android.content.Context
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.wizand.autocamrecorder.domain.model.CameraLens
import ru.wizand.autocamrecorder.domain.model.RecordingState
import ru.wizand.autocamrecorder.domain.model.VideoQuality

@OptIn(ExperimentalCoroutinesApi::class)
class ServiceRecordingControllerTest {

    private val context = mockk<Context>(relaxed = true)
    private val bus = RecordingStateBus()
    private val controller = ServiceRecordingController(context, bus)

    @Test
    fun `start is rejected when already recording`() = runTest {
        bus.update(RecordingState.Recording(0L, 1, 0, 0, VideoQuality.HD_720, CameraLens.BACK))

        val result = controller.start()

        assertTrue(result.isFailure)
        verify(exactly = 0) { context.startService(any()) }
        verify(exactly = 0) { context.startForegroundService(any()) }
    }

    @Test
    fun `start launches foreground service when idle`() = runTest {
        bus.update(RecordingState.Idle)
        val intentSlot = slot<android.content.Intent>()

        val result = controller.start()

        assertTrue("start failed: ${result.exceptionOrNull()}", result.isSuccess)
        verify(exactly = 1) { context.startService(capture(intentSlot)) }
        assertTrue(intentSlot.captured.action == RecordingService.ACTION_START)
    }

    @Test
    fun `stop does nothing when not recording`() = runTest {
        bus.update(RecordingState.Idle)

        controller.stop()

        verify(exactly = 0) { context.startService(any()) }
        verify(exactly = 0) { context.startForegroundService(any()) }
    }
}
