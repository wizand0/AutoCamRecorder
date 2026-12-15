package ru.wizand.autocamrecorder.service.recording

import android.content.Context
import android.content.Intent
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.wizand.autocamrecorder.domain.model.CameraLens
import ru.wizand.autocamrecorder.domain.model.RecordingState
import ru.wizand.autocamrecorder.domain.model.VideoQuality

@OptIn(ExperimentalCoroutinesApi::class)
class ServiceRecordingControllerTest {

    private val context = mockk<Context>(relaxed = true)
    private val bus = RecordingStateBus()
    private val intent = mockk<Intent>(relaxed = true)
    private val intentFactory = mockk<RecordingServiceIntentFactory>()
    private val controller = ServiceRecordingController(context, bus, intentFactory)

    init {
        every { intentFactory.create(any()) } returns intent
    }

    @Test
    fun `start is rejected when already recording`() = runTest {
        bus.update(RecordingState.Recording(0L, 1, 0, 0, VideoQuality.HD_720, CameraLens.BACK))

        val result = controller.start()

        assertTrue(result.isFailure)
        verify(exactly = 0) { context.startService(any()) }
        verify(exactly = 0) { context.startForegroundService(any()) }
    }

    @Test
    fun `start dispatches service intent when idle`() = runTest {
        bus.update(RecordingState.Idle)

        val result = controller.start()

        assertTrue("start failed: ${result.exceptionOrNull()}", result.isSuccess)
        verify { intentFactory.create(RecordingService.ACTION_START) }
        verify(exactly = 1) { context.startService(intent) }
    }

    @Test
    fun `stop dispatches stop action when recording`() = runTest {
        bus.update(RecordingState.Recording(0L, 1, 0, 0, VideoQuality.HD_720, CameraLens.BACK))

        controller.stop()

        verify { intentFactory.create(RecordingService.ACTION_STOP) }
        verify(exactly = 1) { context.startService(intent) }
    }

    @Test
    fun `stop does nothing when not recording`() = runTest {
        bus.update(RecordingState.Idle)

        controller.stop()

        verify(exactly = 0) { context.startService(any()) }
        verify(exactly = 0) { context.startForegroundService(any()) }
    }

    @Test
    fun `start failure does not change state`() = runTest {
        bus.update(RecordingState.Idle)
        every { context.startService(any()) } throws IllegalStateException("blocked")

        val result = controller.start()

        assertTrue(result.isFailure)
        assertFalse(bus.state.value is RecordingState.Recording)
    }
}
