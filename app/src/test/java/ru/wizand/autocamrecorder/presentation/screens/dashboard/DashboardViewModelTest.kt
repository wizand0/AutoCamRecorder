package ru.wizand.autocamrecorder.presentation.screens.dashboard

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.wizand.autocamrecorder.domain.model.CameraLens
import ru.wizand.autocamrecorder.domain.model.RecordingSettings
import ru.wizand.autocamrecorder.domain.model.RecordingState
import ru.wizand.autocamrecorder.domain.model.VideoQuality
import ru.wizand.autocamrecorder.domain.repository.RecordingController
import ru.wizand.autocamrecorder.domain.repository.RecordingStorage
import ru.wizand.autocamrecorder.domain.repository.SettingsRepository
import ru.wizand.autocamrecorder.util.ElapsedClock

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val controller = mockk<RecordingController>(relaxed = true)
    private val storage = mockk<RecordingStorage>()
    private val clock = mockk<ElapsedClock>()
    private val settings = MutableStateFlow(RecordingSettings())
    private val settingsRepository = mockk<SettingsRepository>()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        every { settingsRepository.settings } returns settings
        io.mockk.coEvery { storage.freeSpace() } returns
            ru.wizand.autocamrecorder.domain.repository.FreeSpace(1_000_000_000L, approximate = false)
        every { clock.now() } returns 10_000L
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(state: MutableStateFlow<RecordingState>): DashboardViewModel {
        every { controller.state } returns state
        val scheduleManager = io.mockk.mockk<ru.wizand.autocamrecorder.service.schedule.ScheduleManager>(relaxed = true)
        io.mockk.every { scheduleManager.observeNextEvent() } returns kotlinx.coroutines.flow.MutableStateFlow(null)
        return DashboardViewModel(controller, storage, clock, settingsRepository, scheduleManager)
    }

    @Test
    fun `idle state enables start button`() = runTest(dispatcher) {
        val viewModel = viewModel(MutableStateFlow(RecordingState.Idle))
        backgroundScope.launch { viewModel.uiState.collect {} }

        assertTrue(viewModel.uiState.value.canStart)
        assertFalse(viewModel.uiState.value.isRecording)
    }

    @Test
    fun `recording state disables start and marks recording`() = runTest(dispatcher) {
        val recording = RecordingState.Recording(0L, 1, 0, 0, VideoQuality.HD_720, CameraLens.BACK)
        val viewModel = viewModel(MutableStateFlow(recording))
        backgroundScope.launch { viewModel.uiState.collect {} }

        assertTrue(viewModel.uiState.value.isRecording)
        assertFalse(viewModel.uiState.value.canStart)
        assertEquals(1_000_000_000L, viewModel.uiState.value.freeSpaceBytes)
    }

    @Test
    fun `start and stop delegate to controller`() = runTest(dispatcher) {
        coEvery { controller.start() } returns Result.success(Unit)
        val viewModel = viewModel(MutableStateFlow(RecordingState.Idle))

        viewModel.onStartClick()
        viewModel.onStopClick()

        coVerify(exactly = 1) { controller.start() }
        coVerify(exactly = 1) { controller.stop() }
    }
}
