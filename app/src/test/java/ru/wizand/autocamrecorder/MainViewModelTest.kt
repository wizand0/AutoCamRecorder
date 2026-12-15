package ru.wizand.autocamrecorder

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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.wizand.autocamrecorder.domain.model.CameraLens
import ru.wizand.autocamrecorder.domain.model.RecordingSettings
import ru.wizand.autocamrecorder.domain.model.RecordingState
import ru.wizand.autocamrecorder.domain.model.VideoQuality
import ru.wizand.autocamrecorder.domain.repository.RecordingController
import ru.wizand.autocamrecorder.domain.repository.SettingsRepository
import ru.wizand.autocamrecorder.util.ScreenStateBus

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val settings = MutableStateFlow(RecordingSettings())
    private val state = MutableStateFlow<RecordingState>(RecordingState.Idle)
    private val settingsRepository = mockk<SettingsRepository>()
    private val controller = mockk<RecordingController>()
    private val bus = ScreenStateBus()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        every { settingsRepository.settings } returns settings
        every { controller.state } returns state
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = MainViewModel(settingsRepository, controller, bus)

    private fun recording() = RecordingState.Recording(0L, 1, 0, 0, VideoQuality.HD_720, CameraLens.BACK)

    @Test
    fun `recording with keepScreenOn keeps screen on`() = runTest(dispatcher) {
        settings.value = RecordingSettings(keepScreenOn = true)
        state.value = recording()
        val vm = viewModel()
        backgroundScope.launch { vm.keepScreenOnActive.collect {} }
        assertTrue(vm.keepScreenOnActive.value)
    }

    @Test
    fun `recording without keepScreenOn does not keep screen on`() = runTest(dispatcher) {
        settings.value = RecordingSettings(keepScreenOn = false)
        state.value = recording()
        val vm = viewModel()
        backgroundScope.launch { vm.keepScreenOnActive.collect {} }
        assertFalse(vm.keepScreenOnActive.value)
    }

    @Test
    fun `eco mode keeps screen on regardless of recording`() = runTest(dispatcher) {
        state.value = RecordingState.Idle
        bus.setEcoActive(true)
        val vm = viewModel()
        backgroundScope.launch { vm.keepScreenOnActive.collect {} }
        assertTrue(vm.keepScreenOnActive.value)
    }

    @Test
    fun `idle without eco does not keep screen on`() = runTest(dispatcher) {
        state.value = RecordingState.Idle
        val vm = viewModel()
        backgroundScope.launch { vm.keepScreenOnActive.collect {} }
        assertFalse(vm.keepScreenOnActive.value)
    }
}
